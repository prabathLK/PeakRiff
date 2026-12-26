package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.RangeUrlHelper
import com.prabath.peakriff.core.stream.StreamTrackIds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class StoredDownload(
    val trackId: String,
    val filePath: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val updatedAtEpochMs: Long,
    val title: String = "",
    val artist: String = "",
)

class DesktopDownloadManager(
    private val okHttpClient: OkHttpClient,
    private val streamResolver: MultiClientStreamResolver,
    private val storage: DesktopStorage,
    private val onDownloadError: ((trackTitle: String, throwable: Throwable) -> Unit)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val metaFile = File(storage.rootDir, "downloads.json")
    private val semaphore = Semaphore(2)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow<Map<String, DownloadRecord>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadRecord>> = _downloads.asStateFlow()

    init {
        storage.downloadsDir.mkdirs()
        if (metaFile.isFile) {
            val loaded = runCatching { json.decodeFromString<List<StoredDownload>>(metaFile.readText()) }
                .getOrDefault(emptyList())
                .filter { File(it.filePath).isFile }
                .associate { d ->
                    d.trackId to DownloadRecord(
                        trackId = d.trackId,
                        filePath = d.filePath,
                        bytesDownloaded = d.bytesDownloaded,
                        totalBytes = d.totalBytes,
                        status = DownloadStatus.COMPLETED,
                        updatedAtEpochMs = d.updatedAtEpochMs,
                        title = d.title,
                        artist = d.artist,
                    )
                }
            _downloads.value = loaded
        }
    }

    fun getCompletedFilePath(trackId: String): String? {
        val rec = _downloads.value[trackId] ?: return null
        if (rec.status != DownloadStatus.COMPLETED) return null
        return rec.filePath.takeIf { File(it).isFile }
    }

    fun downloadedTracks(): List<Track> = _downloads.value.values
        .filter { it.status == DownloadStatus.COMPLETED && File(it.filePath).isFile }
        .sortedByDescending { it.updatedAtEpochMs }
        .mapNotNull { rec ->
            storage.trackById(rec.trackId)?.copy(source = TrackSource.OFFLINE_DOWNLOAD)
        }

    fun enqueue(track: Track, quality: AudioQuality): Boolean {
        if (track.source != TrackSource.ONLINE) return false
        if (getCompletedFilePath(track.id) != null) return false
        if (activeJobs[track.id]?.isActive == true) return false

        storage.ensureTrackStored(track)
        val initial = DownloadRecord(
            trackId = track.id,
            filePath = "",
            bytesDownloaded = 0L,
            totalBytes = 0L,
            status = DownloadStatus.QUEUED,
            updatedAtEpochMs = System.currentTimeMillis(),
            title = track.title,
            artist = track.artist,
        )
        _downloads.update { it + (track.id to initial) }

        val job = scope.launch {
            try {
                semaphore.withPermit {
                    performDownload(track, quality)
                }
            } catch (_: CancellationException) {
                _downloads.update { it - track.id }
            } catch (t: Throwable) {
                _downloads.update { map ->
                    val existing = map[track.id] ?: initial
                    map + (track.id to existing.copy(status = DownloadStatus.FAILED, updatedAtEpochMs = System.currentTimeMillis()))
                }
                onDownloadError?.invoke(track.title, t)
            } finally {
                activeJobs.remove(track.id)
            }
        }
        activeJobs[track.id] = job
        return true
    }

    fun cancel(trackId: String) {
        activeJobs.remove(trackId)?.cancel()
        _downloads.update { map ->
            val cur = map[trackId]
            if (cur != null && cur.status != DownloadStatus.COMPLETED) map - trackId else map
        }
    }

    fun removeDownload(trackId: String) {
        activeJobs.remove(trackId)?.cancel()
        val existing = _downloads.value[trackId]
        if (existing != null && existing.filePath.isNotBlank()) {
            runCatching { File(existing.filePath).delete() }
        }
        _downloads.update { it - trackId }
        persistMeta()
    }

    fun deleteAllDownloads() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        storage.downloadsDir.listFiles()?.forEach { runCatching { it.delete() } }
        _downloads.value = emptyMap()
        persistMeta()
    }

    fun totalSizeBytes(): Long = storage.downloadsDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L

    private suspend fun performDownload(track: Track, quality: AudioQuality) {
        val remoteId = StreamTrackIds.toRemoteId(track.id) ?: return
        var descriptor = streamResolver.resolve(track.id, quality)
        val totalBytes = descriptor.contentLength ?: 0L
        val ext = when {
            descriptor.mimeType.contains("webm", true) || descriptor.mimeType.contains("opus", true) -> "webm"
            descriptor.mimeType.contains("mp4", true) || descriptor.mimeType.contains("m4a", true) -> "m4a"
            descriptor.mimeType.contains("ogg", true) -> "ogg"
            else -> "m4a"
        }
        val safeTitle = track.title.replace(Regex("[^A-Za-z0-9._ -]+"), "").trim().take(48).ifBlank { remoteId }
        val finalFile = File(storage.downloadsDir, "${safeTitle}_${remoteId}.$ext")
        val partFile = File(storage.downloadsDir, ".part_${remoteId}.tmp")

        _downloads.update { map ->
            val cur = map[track.id] ?: return@update map
            map + (track.id to cur.copy(status = DownloadStatus.DOWNLOADING, totalBytes = totalBytes))
        }

        var cursor = 0L
        var reqNum = 0
        var lastEmitMs = 0L
        val isGv = RangeUrlHelper.isGoogleVideoHost(runCatching { java.net.URI(descriptor.url).host }.getOrNull())
        val buf = ByteArray(16 * 1024)

        try {
            BufferedOutputStream(FileOutputStream(partFile), 32 * 1024).use { out ->
                while (totalBytes <= 0L || cursor < totalBytes) {
                    val chunkEnd = RangeUrlHelper.nextChunkEnd(
                        start = cursor,
                        totalLength = totalBytes.takeIf { it > 0L },
                        chunkBytes = RangeUrlHelper.DEFAULT_CHUNK_BYTES,
                    )
                    val url = if (isGv) {
                        RangeUrlHelper.withRange(descriptor.url, cursor, chunkEnd, reqNum++)
                    } else {
                        descriptor.url
                    }
                    val reqBuilder = Request.Builder().url(url).get()
                    if (!isGv) reqBuilder.header("Range", "bytes=$cursor-$chunkEnd")
                    if (descriptor.userAgent.isNotBlank()) reqBuilder.header("User-Agent", descriptor.userAgent)

                    val response = okHttpClient.newCall(reqBuilder.build()).execute()
                    if (response.code == 403 || response.code == 410) {
                        response.close()
                        streamResolver.invalidateForRefresh(track.id, descriptor.clientProfileId)
                        descriptor = streamResolver.resolveMatching(
                            trackId = track.id,
                            quality = quality,
                            preferredItag = descriptor.itag,
                            preferredContentLength = descriptor.contentLength,
                            forceFresh = true,
                            requireExactFormat = descriptor.itag != null,
                        ) ?: throw IllegalStateException("Refresh failed")
                        continue
                    }
                    if (!response.isSuccessful) {
                        response.close()
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    var readThisChunk = 0L
                    response.use { resp ->
                        val input = resp.body.byteStream()
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            cursor += n
                            readThisChunk += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 160L) {
                                lastEmitMs = now
                                _downloads.update { map ->
                                    val cur = map[track.id] ?: return@update map
                                    map + (
                                        track.id to cur.copy(
                                            bytesDownloaded = cursor,
                                            totalBytes = maxOf(totalBytes, cursor),
                                            status = DownloadStatus.DOWNLOADING,
                                            updatedAtEpochMs = now,
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (readThisChunk <= 0L) break
                    if (totalBytes <= 0L && readThisChunk < RangeUrlHelper.DEFAULT_CHUNK_BYTES) break
                }
                out.flush()
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            val finalSize = finalFile.length()
            _downloads.update { map ->
                map + (
                    track.id to DownloadRecord(
                        trackId = track.id,
                        filePath = finalFile.absolutePath,
                        bytesDownloaded = finalSize,
                        totalBytes = finalSize,
                        status = DownloadStatus.COMPLETED,
                        updatedAtEpochMs = System.currentTimeMillis(),
                        title = track.title,
                        artist = track.artist,
                    )
                )
            }
            persistMeta()
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            throw t
        }
    }

    private fun persistMeta() {
        val completed = _downloads.value.values
            .filter { it.status == DownloadStatus.COMPLETED && it.filePath.isNotBlank() }
            .map {
                StoredDownload(
                    trackId = it.trackId,
                    filePath = it.filePath,
                    bytesDownloaded = it.bytesDownloaded,
                    totalBytes = it.totalBytes,
                    updatedAtEpochMs = it.updatedAtEpochMs,
                    title = it.title,
                    artist = it.artist,
                )
            }
        runCatching {
            val tmp = File(metaFile.parentFile, "${metaFile.name}.tmp")
            tmp.writeText(json.encodeToString(completed))
            if (!tmp.renameTo(metaFile)) {
                tmp.copyTo(metaFile, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun release() {
        activeJobs.values.forEach { it.cancel() }
        scope.cancel()
    }
}
