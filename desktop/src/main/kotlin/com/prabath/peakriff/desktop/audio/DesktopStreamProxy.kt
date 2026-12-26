package com.prabath.peakriff.desktop.audio

import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.StreamDescriptor
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.RangeUrlHelper
import com.prabath.peakriff.core.stream.StreamTrackIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Localhost HTTP/1.1 range-streaming proxy that bridges [MultiClientStreamResolver] +
 * [RangeUrlHelper] chunked range fetching and on-disk caching to the desktop audio engine.
 * Prevents mid-song cutoffs by slicing upstream requests into 512 KB chunks, sending the exact
 * client User-Agent, and transparently refreshing expired URLs on HTTP 403/410.
 */
class DesktopStreamProxy(
    private val okHttpClient: OkHttpClient,
    private val streamResolver: MultiClientStreamResolver,
    private val cacheDir: File,
    private val maxCacheMbProvider: () -> Int,
    private val onStreamInfo: (ActiveStreamInfo) -> Unit,
) {
    private val exceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ ->
        // Loopback client disconnects on track skip/seek are expected and never fatal
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val lockedFormatByTrack = ConcurrentHashMap<String, LockedFormat>()
    private val lastErrorByTrack = ConcurrentHashMap<String, Throwable>()
    private val requestCounter = AtomicInteger(0)

    val port: Int
        get() = serverSocket?.localPort ?: 0

    fun start() {
        if (!running.compareAndSet(false, true)) return
        cacheDir.mkdirs()
        // Remove orphaned temporary cache parts from previous sessions and enforce compact cache limit immediately
        cacheDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.startsWith(".tmp_")) runCatching { f.delete() }
        }
        evictCacheIfNeeded()

        val socket = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        scope.launch {
            while (isActive && running.get()) {
                val client = try {
                    socket.accept()
                } catch (_: SocketException) {
                    break
                } catch (_: IOException) {
                    continue
                }
                launch {
                    try {
                        client.use { handleClient(it) }
                    } catch (_: kotlinx.coroutines.CancellationException) {
                        // Normal shutdown
                    } catch (_: SocketException) {
                        // Audio player closed loopback connection on seek/skip/probe
                    } catch (_: IOException) {
                        // Transient loopback stream abort
                    }
                }
            }
        }
    }

    fun hasCachedTrack(trackId: String, quality: AudioQuality): Boolean {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return false
        return findCachedFile(remoteId, quality) != null
    }

    fun buildStreamUrl(trackId: String, quality: AudioQuality): String? {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return null
        val p = port
        if (p <= 0) return null
        return "http://127.0.0.1:$p/stream/$remoteId?q=${quality.name}"
    }

    fun clearTrackLock(trackId: String) {
        lockedFormatByTrack.remove(trackId)
        lastErrorByTrack.remove(trackId)
    }

    fun consumeLastError(trackId: String): Throwable? = lastErrorByTrack.remove(trackId)

    fun cacheSizeBytes(): Long = cacheDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L

    fun clearCache() {
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        scope.cancel()
    }

    private suspend fun handleClient(socket: Socket) {
        socket.soTimeout = 30_000
        val reader = BufferedReader(InputStreamReader(BufferedInputStream(socket.getInputStream()), StandardCharsets.US_ASCII))
        val out = BufferedOutputStream(socket.getOutputStream(), 32 * 1024)

        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0].uppercase()
        if (method != "GET" && method != "HEAD") {
            writeError(out, 405, "Method Not Allowed")
            return
        }

        var rangeHeader: String? = null
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Range:", ignoreCase = true)) {
                rangeHeader = line.substringAfter(":").trim()
            }
        }

        val target = parts[1]
        val path = target.substringBefore("?")
        val query = target.substringAfter("?", "")
        val remoteId = path.removePrefix("/stream/").trim()
        if (remoteId.isBlank() || remoteId.contains('/') || remoteId.contains("..")) {
            writeError(out, 400, "Bad Request")
            return
        }

        val qualityName = query.split("&")
            .firstOrNull { it.startsWith("q=") }
            ?.substringAfter("=")
        val quality = AudioQuality.entries.firstOrNull { it.name == qualityName } ?: AudioQuality.NORMAL
        val trackId = StreamTrackIds.toTrackId(remoteId)

        val cachedFile = findCachedFile(remoteId, quality)
        if (cachedFile != null && cachedFile.isFile && cachedFile.length() > 0L) {
            val mime = guessMimeFromExt(cachedFile.extension)
            onStreamInfo(localFileStreamInfo(trackId, cachedFile, "Cached Stream"))
            serveLocalFile(out, cachedFile, mime, rangeHeader, method == "HEAD")
            return
        }

        val locked = lockedFormatByTrack[trackId]
        var descriptor = try {
            resolveDescriptor(trackId, quality, locked).also { lastErrorByTrack.remove(trackId) }
        } catch (t: Throwable) {
            lastErrorByTrack[trackId] = t
            writeError(out, 502, "Stream Resolve Failed")
            return
        }

        lockedFormatByTrack[trackId] = LockedFormat(
            quality = quality,
            itag = descriptor.itag,
            contentLength = descriptor.contentLength,
            mimeType = descriptor.mimeType,
        )
        onStreamInfo(descriptor.toActiveStreamInfo())

        val totalLength = descriptor.contentLength
        val contentType = descriptor.mimeType.substringBefore(';').trim().ifBlank { "audio/webm" }

        val parsedRange = parseRangeHeader(rangeHeader, totalLength)
        val rangeStart = parsedRange.first
        val rangeEnd = parsedRange.second

        if (totalLength != null && rangeStart >= totalLength) {
            writeError(out, 416, "Range Not Satisfiable")
            return
        }

        val effectiveEnd = when {
            rangeEnd != null && totalLength != null -> minOf(rangeEnd, totalLength - 1L)
            rangeEnd != null -> rangeEnd
            totalLength != null -> totalLength - 1L
            else -> null
        }

        val isPartial = rangeHeader != null && (rangeStart > 0L || (effectiveEnd != null && totalLength != null && effectiveEnd < totalLength - 1L))
        val responseLength = if (effectiveEnd != null) (effectiveEnd - rangeStart + 1L).coerceAtLeast(0L) else null

        val headerText = buildString {
            if (isPartial && effectiveEnd != null && totalLength != null) {
                append("HTTP/1.1 206 Partial Content\r\n")
                append("Content-Range: bytes ").append(rangeStart).append('-').append(effectiveEnd).append('/').append(totalLength).append("\r\n")
            } else {
                append("HTTP/1.1 200 OK\r\n")
            }
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (responseLength != null) {
                append("Content-Length: ").append(responseLength).append("\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        out.write(headerText.toByteArray(StandardCharsets.US_ASCII))
        out.flush()
        if (method == "HEAD") return

        // Cache regular tracks when streaming from byte 0 to EOF; skip huge mixes so compact disk limit stays low
        val cacheLimitBytes = maxCacheMbProvider().coerceIn(16, 512) * 1024L * 1024L
        val maxSingleFileBytes = minOf(14L * 1024L * 1024L, (cacheLimitBytes * 0.45).toLong())
        val shouldCache = rangeStart == 0L && totalLength != null && totalLength in 1L..maxSingleFileBytes &&
            (effectiveEnd == null || effectiveEnd == totalLength - 1L)
        val tempFile = if (shouldCache) {
            File(cacheDir, ".tmp_${remoteId}_${quality.name}_${System.nanoTime()}.part")
        } else {
            null
        }
        var cacheOut: BufferedOutputStream? = tempFile?.let { runCatching { BufferedOutputStream(FileOutputStream(it), 32 * 1024) }.getOrNull() }
        var totalWritten = 0L
        var streamCompletedCleanly = false

        try {
            var cursor = rangeStart
            val buffer = ByteArray(16 * 1024)
            var retriesLeft = 5

            while (effectiveEnd == null || cursor <= effectiveEnd) {
                val chunkEnd = RangeUrlHelper.nextChunkEnd(
                    start = cursor,
                    totalLength = totalLength,
                    requestLimitEndInclusive = effectiveEnd,
                    chunkBytes = RangeUrlHelper.DEFAULT_CHUNK_BYTES,
                )
                val upstreamUrl = if (isGoogleVideo(descriptor.url)) {
                    RangeUrlHelper.withRange(
                        url = descriptor.url,
                        start = cursor,
                        endInclusive = chunkEnd,
                        requestNumber = requestCounter.incrementAndGet(),
                    )
                } else {
                    descriptor.url
                }
                val reqBuilder = Request.Builder().url(upstreamUrl).get()
                if (!isGoogleVideo(descriptor.url)) {
                    reqBuilder.header("Range", "bytes=$cursor-$chunkEnd")
                }
                if (descriptor.userAgent.isNotBlank()) {
                    reqBuilder.header("User-Agent", descriptor.userAgent)
                }

                val response = try {
                    okHttpClient.newCall(reqBuilder.build()).execute()
                } catch (e: IOException) {
                    if (retriesLeft-- > 0) {
                        descriptor = refreshDescriptor(trackId, quality, descriptor, sameProfile = true) ?: run {
                            lastErrorByTrack[trackId] = e
                            break
                        }
                        continue
                    }
                    lastErrorByTrack[trackId] = e
                    break
                }

                val code = response.code
                if (code == 403 || code == 410) {
                    response.close()
                    if (retriesLeft-- > 0) {
                        val sameProfile = retriesLeft >= 3
                        descriptor = refreshDescriptor(trackId, quality, descriptor, sameProfile = sameProfile) ?: run {
                            lastErrorByTrack[trackId] = IOException("HTTP $code while streaming audio chunk (stream refresh failed)")
                            break
                        }
                        continue
                    }
                    lastErrorByTrack[trackId] = IOException("HTTP $code while streaming audio chunk (retries exhausted)")
                    break
                }
                if (!response.isSuccessful) {
                    response.close()
                    lastErrorByTrack[trackId] = IOException("HTTP $code from upstream audio host")
                    break
                }

                var chunkBytesRead = 0L
                val expectedChunk = chunkEnd - cursor + 1L
                response.use { resp ->
                    val input = resp.body.byteStream()
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        cacheOut?.write(buffer, 0, read)
                        cursor += read
                        chunkBytesRead += read
                        totalWritten += read
                        if (effectiveEnd != null && cursor > effectiveEnd) break
                    }
                    out.flush()
                }

                if (chunkBytesRead <= 0L) break
                if (effectiveEnd == null && chunkBytesRead < expectedChunk) {
                    streamCompletedCleanly = true
                    break
                }
                if (effectiveEnd != null && cursor > effectiveEnd) {
                    streamCompletedCleanly = true
                    break
                }
            }
        } catch (_: SocketException) {
            // Client closed connection (seek/skip)
        } catch (_: IOException) {
            // Stream interrupted
        } finally {
            runCatching { cacheOut?.flush(); cacheOut?.close() }
            cacheOut = null
            if (tempFile != null) {
                if (streamCompletedCleanly && totalLength != null && totalWritten == totalLength) {
                    val ext = extensionForMime(contentType)
                    val finalFile = File(cacheDir, "${remoteId}_${quality.name}_${descriptor.itag ?: 0}.$ext")
                    if (!tempFile.renameTo(finalFile)) {
                        runCatching { tempFile.copyTo(finalFile, overwrite = true) }
                        runCatching { tempFile.delete() }
                    }
                    evictCacheIfNeeded()
                } else {
                    runCatching { tempFile.delete() }
                }
            }
        }
    }

    private suspend fun resolveDescriptor(
        trackId: String,
        quality: AudioQuality,
        locked: LockedFormat?,
    ): StreamDescriptor {
        if (locked != null && locked.quality == quality && locked.itag != null) {
            streamResolver.resolveMatching(
                trackId = trackId,
                quality = quality,
                preferredItag = locked.itag,
                preferredContentLength = locked.contentLength,
                requireExactFormat = true,
            )?.let { return it }
        }
        return streamResolver.resolve(trackId, quality)
    }

    private suspend fun refreshDescriptor(
        trackId: String,
        quality: AudioQuality,
        current: StreamDescriptor,
        sameProfile: Boolean,
    ): StreamDescriptor? {
        if (sameProfile) {
            streamResolver.invalidateForRefresh(trackId, current.clientProfileId)
        } else {
            streamResolver.reportFailure(trackId, current.clientProfileId, httpCode = 403)
        }
        return runCatching {
            streamResolver.resolveMatching(
                trackId = trackId,
                quality = quality,
                preferredItag = current.itag,
                preferredContentLength = current.contentLength,
                forceFresh = true,
                requireExactFormat = current.itag != null,
                preferProfileId = if (sameProfile) current.clientProfileId else null,
            )
        }.getOrNull()
    }

    private fun serveLocalFile(
        out: OutputStream,
        file: File,
        mime: String,
        rangeHeader: String?,
        headOnly: Boolean,
    ) {
        val total = file.length()
        val (start, reqEnd) = parseRangeHeader(rangeHeader, total)
        if (start >= total) {
            writeError(out, 416, "Range Not Satisfiable")
            return
        }
        val end = (reqEnd ?: (total - 1L)).coerceAtMost(total - 1L)
        val length = (end - start + 1L).coerceAtLeast(0L)
        val partial = rangeHeader != null
        val header = buildString {
            if (partial) {
                append("HTTP/1.1 206 Partial Content\r\n")
                append("Content-Range: bytes ").append(start).append('-').append(end).append('/').append(total).append("\r\n")
            } else {
                append("HTTP/1.1 200 OK\r\n")
            }
            append("Content-Type: ").append(mime).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Content-Length: ").append(length).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(StandardCharsets.US_ASCII))
        out.flush()
        if (headOnly) return
        FileInputStream(file).use { fis ->
            if (start > 0L) fis.channel.position(start)
            var remaining = length
            val buf = ByteArray(16 * 1024)
            while (remaining > 0L) {
                val read = fis.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                if (read <= 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
            out.flush()
        }
    }

    private fun parseRangeHeader(header: String?, totalLength: Long?): Pair<Long, Long?> {
        if (header.isNullOrBlank() || !header.startsWith("bytes=", ignoreCase = true)) {
            return 0L to null
        }
        val spec = header.substringAfter("=").substringBefore(",").trim()
        val startStr = spec.substringBefore("-").trim()
        val endStr = spec.substringAfter("-", "").trim()
        if (startStr.isEmpty() && endStr.isNotEmpty() && totalLength != null) {
            val suffix = endStr.toLongOrNull() ?: return 0L to null
            val start = (totalLength - suffix).coerceAtLeast(0L)
            return start to (totalLength - 1L)
        }
        val start = startStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val end = endStr.toLongOrNull()?.takeIf { it >= start }
        return start to end
    }

    private fun findCachedFile(remoteId: String, quality: AudioQuality): File? {
        val prefix = "${remoteId}_${quality.name}_"
        return cacheDir.listFiles()?.firstOrNull { f ->
            f.isFile && !f.name.startsWith(".tmp_") && f.name.startsWith(prefix) && f.length() > 1024L
        }
    }

    fun evictCacheIfNeeded() {
        val limitBytes = maxCacheMbProvider().coerceIn(16, 512) * 1024L * 1024L
        val files = cacheDir.listFiles()?.filter { it.isFile && !it.name.startsWith(".tmp_") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return
        val target = (limitBytes * 0.75).toLong()
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= target) break
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    private fun isGoogleVideo(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrNull()
        return RangeUrlHelper.isGoogleVideoHost(host)
    }

    private fun extensionForMime(mime: String): String = when {
        mime.contains("webm", true) || mime.contains("opus", true) -> "webm"
        mime.contains("mp4", true) || mime.contains("m4a", true) || mime.contains("aac", true) -> "m4a"
        mime.contains("ogg", true) -> "ogg"
        mime.contains("flac", true) -> "flac"
        mime.contains("mpeg", true) || mime.contains("mp3", true) -> "mp3"
        else -> "audio"
    }

    private fun guessMimeFromExt(ext: String): String = when (ext.lowercase()) {
        "webm" -> "audio/webm"
        "m4a", "mp4" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "mp3" -> "audio/mpeg"
        else -> "application/octet-stream"
    }

    private fun writeError(out: OutputStream, code: Int, message: String) {
        runCatching {
            val resp = "HTTP/1.1 $code $message\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
            out.write(resp.toByteArray(StandardCharsets.US_ASCII))
            out.flush()
        }
    }

    private data class LockedFormat(
        val quality: AudioQuality,
        val itag: Int?,
        val contentLength: Long?,
        val mimeType: String,
    )
}
