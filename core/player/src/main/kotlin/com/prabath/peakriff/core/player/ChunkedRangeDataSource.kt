package com.prabath.peakriff.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.stream.RangeUrlHelper
import com.prabath.peakriff.core.stream.StreamTrackIds
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackFailure(
    val trackId: String,
    val trackTitle: String,
    val httpCode: Int? = null,
    val isNetworkError: Boolean = false,
)

@Singleton
class PlaybackErrorBus @Inject constructor() {
    private val _errors = MutableSharedFlow<PlaybackFailure>(extraBufferCapacity = 4)
    val errors: SharedFlow<PlaybackFailure> = _errors.asSharedFlow()

    fun emit(failure: PlaybackFailure) {
        _errors.tryEmit(failure)
    }
}

@OptIn(UnstableApi::class)
@Singleton
class AudioStreamCache @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    @Volatile private var instance: SimpleCache? = null

    fun get(maxBytes: Long = DEFAULT_MAX_BYTES): SimpleCache {
        val clamped = maxBytes.coerceIn(MIN_BYTES, MAX_BYTES)
        val existing = instance
        if (existing != null) return existing
        return synchronized(this) {
            instance ?: run {
                val dir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                val evictor = LeastRecentlyUsedCacheEvictor(clamped)
                val dbProvider = StandaloneDatabaseProvider(context)
                SimpleCache(dir, evictor, dbProvider).also { created ->
                    instance = created
                    trimCacheEntries(created, clamped)
                }
            }
        }
    }

    fun trimToLimit(maxBytes: Long) {
        val clamped = maxBytes.coerceIn(MIN_BYTES, MAX_BYTES)
        val cache = instance
        if (cache != null) {
            trimCacheEntries(cache, clamped)
            return
        }
        // Only open SimpleCache if the on-disk folder is actually larger than the target limit
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!dir.isDirectory) return
        val currentSize = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        if (currentSize > clamped) {
            trimCacheEntries(get(clamped), clamped)
        }
    }

    fun clearAll() {
        val cache = instance
        if (cache != null) {
            runCatching {
                cache.keys.toList().forEach { key ->
                    runCatching { cache.removeResource(key) }
                }
            }
        } else {
            val dir = File(context.cacheDir, CACHE_DIR_NAME)
            runCatching {
                dir.deleteRecursively()
                dir.mkdirs()
            }
        }
    }

    private fun trimCacheEntries(cache: SimpleCache, maxBytes: Long) {
        runCatching {
            if (cache.cacheSpace <= maxBytes) return
            val target = (maxBytes * 0.80).toLong()
            val byAge = cache.keys.toList().map { key ->
                val lastTouch = cache.getCachedSpans(key).maxOfOrNull { it.lastTouchTimestamp } ?: 0L
                key to lastTouch
            }.sortedBy { it.second }
            for ((key, _) in byAge) {
                if (cache.cacheSpace <= target) break
                runCatching { cache.removeResource(key) }
            }
        }
    }

    fun removeResource(key: String) {
        val cache = instance ?: return
        runCatching { cache.removeResource(key) }
    }

    fun findFullyCachedKey(remoteId: String, quality: AudioQuality): String? {
        val cache = instance ?: return null
        val prefix = "pr_${remoteId}_${quality.name}_"
        return runCatching {
            cache.keys.firstOrNull { key ->
                if (!key.startsWith(prefix)) return@firstOrNull false
                val len = ContentMetadata.getContentLength(cache.getContentMetadata(key))
                len != C.LENGTH_UNSET.toLong() && len > 0L && cache.isCached(key, 0L, len)
            }
        }.getOrNull()
    }

    fun findCachedKeyCovering(remoteId: String, quality: AudioQuality, position: Long): String? {
        val cache = instance ?: return null
        val prefix = "pr_${remoteId}_${quality.name}_"
        val safePos = position.coerceAtLeast(0L)
        return runCatching {
            cache.keys.firstOrNull { key ->
                key.startsWith(prefix) && cache.isCached(key, safePos, 1L)
            }
        }.getOrNull()
    }

    companion object {
        private const val CACHE_DIR_NAME = "peakriff_audio_cache"
        private const val MIN_BYTES = 16L * 1024L * 1024L
        private const val DEFAULT_MAX_BYTES = 32L * 1024L * 1024L
        private const val MAX_BYTES = 512L * 1024L * 1024L

        fun buildCacheKey(
            remoteId: String,
            quality: AudioQuality,
            itag: Int?,
            contentLength: Long?,
        ): String = "pr_${remoteId}_${quality.name}_${itag ?: 0}_${contentLength ?: 0L}"

        fun parseFormatFromKey(key: String): Pair<Int?, Long?>? {
            val lastIdx = key.lastIndexOf('_')
            if (lastIdx <= 0) return null
            val clen = key.substring(lastIdx + 1).toLongOrNull() ?: return null
            val prevIdx = key.lastIndexOf('_', lastIdx - 1)
            if (prevIdx <= 0) return null
            val itag = key.substring(prevIdx + 1, lastIdx).toIntOrNull() ?: return null
            return itag.takeIf { it > 0 } to clen.takeIf { it > 0L }
        }
    }
}

internal class StreamFormatChangedException(
    message: String = "Resolved stream format differs from active playback format",
) : IOException(message)

internal data class StreamSourceTag(
    val trackId: String,
    val quality: AudioQuality,
    val itag: Int?,
    val contentLength: Long?,
    val profileId: String,
)

internal data class RefreshedStreamChunk(
    val url: String,
    val userAgent: String,
    val profileId: String,
)

internal fun interface StreamChunkRefresher {
    fun refresh(
        tag: StreamSourceTag,
        httpCode: Int?,
        preferSameProfile: Boolean,
    ): RefreshedStreamChunk?
}

@UnstableApi
internal class ChunkedRangeDataSource(
    private val upstream: DataSource,
    private val chunkBytes: Long = RangeUrlHelper.DEFAULT_CHUNK_BYTES,
    private val streamRefresher: StreamChunkRefresher? = null,
) : DataSource {

    private var passthrough = false
    private var baseUrl = ""
    private var baseHeaders: Map<String, String> = emptyMap()
    private var sourceTag: StreamSourceTag? = null
    private var totalLength = 0L
    private var currentPos = 0L
    private var requestLimitEnd: Long? = null
    private var remainingToDeliver = 0L
    private var bytesLeftInChunk = 0L
    private var requestNumber = 0
    private var refreshesUsed = 0
    private var upstreamOpen = false
    private var openedUri: Uri? = null

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        closeUpstreamSafely()
        val url = dataSpec.uri.toString()
        val tag = dataSpec.customData as? StreamSourceTag
        val clen = RangeUrlHelper.extractContentLength(url)
            ?: tag?.contentLength?.takeIf { it > 0L }
        if (!RangeUrlHelper.isGoogleVideoHost(dataSpec.uri.host) || clen == null || clen <= 0L) {
            passthrough = true
            sourceTag = null
            openedUri = dataSpec.uri
            val len = upstream.open(dataSpec)
            upstreamOpen = true
            return len
        }

        passthrough = false
        baseUrl = url
        baseHeaders = HashMap(dataSpec.httpRequestHeaders).apply {
            remove("Range")
            remove("range")
        }
        sourceTag = tag
        totalLength = clen
        openedUri = dataSpec.uri
        requestNumber = 0
        refreshesUsed = 0
        currentPos = dataSpec.position.coerceAtLeast(0L)
        if (currentPos >= totalLength) {
            remainingToDeliver = 0L
            return 0L
        }

        val maxAvailable = totalLength - currentPos
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            remainingToDeliver = dataSpec.length.coerceIn(0L, maxAvailable)
            requestLimitEnd = (currentPos + remainingToDeliver - 1L).coerceAtLeast(currentPos)
        } else {
            remainingToDeliver = maxAvailable
            requestLimitEnd = totalLength - 1L
        }

        if (remainingToDeliver == 0L) return 0L
        openChunkWithRetry()
        return remainingToDeliver
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (passthrough) return upstream.read(buffer, offset, length)
        if (remainingToDeliver <= 0L) return C.RESULT_END_OF_INPUT

        var transientAttempts = 0
        var eofAttempts = 0
        while (true) {
            if (!upstreamOpen || bytesLeftInChunk <= 0L) {
                openChunkWithRetry()
            }
            val toRead = minOf(length.toLong(), remainingToDeliver, bytesLeftInChunk).toInt()
            val read = try {
                upstream.read(buffer, offset, toRead)
            } catch (e: IOException) {
                closeUpstreamSafely()
                if (isCancellation(e) || transientAttempts >= MAX_CHUNK_RETRIES) throw e
                sleepBackoff(transientAttempts)
                transientAttempts++
                continue
            }

            if (read == C.RESULT_END_OF_INPUT) {
                closeUpstreamSafely()
                if (currentPos >= totalLength || remainingToDeliver <= 0L) {
                    return C.RESULT_END_OF_INPUT
                }
                eofAttempts++
                if (eofAttempts == 2 && tryRefreshStream(httpCode = null)) {
                    eofAttempts = 0
                    continue
                }
                if (eofAttempts <= MAX_PREMATURE_EOFS) {
                    continue
                }
                if (tryRefreshStream(httpCode = null)) {
                    eofAttempts = 0
                    continue
                }
                throw IOException("Unexpected premature EOF at $currentPos/$totalLength")
            }

            currentPos += read
            remainingToDeliver -= read
            bytesLeftInChunk -= read
            return read
        }
    }

    override fun getUri(): Uri? = if (upstreamOpen) upstream.uri ?: openedUri else openedUri

    override fun getResponseHeaders(): Map<String, List<String>> =
        if (upstreamOpen) upstream.responseHeaders else emptyMap()

    override fun close() {
        closeUpstreamSafely()
        passthrough = false
        sourceTag = null
        openedUri = null
        bytesLeftInChunk = 0L
        remainingToDeliver = 0L
        requestNumber = 0
        refreshesUsed = 0
    }

    private fun openChunkWithRetry() {
        var transientAttempts = 0
        while (true) {
            try {
                openNextChunk()
                return
            } catch (e: StreamFormatChangedException) {
                throw e
            } catch (e: HttpDataSource.InvalidResponseCodeException) {
                closeUpstreamSafely()
                val code = e.responseCode
                if ((code == 403 || code == 410) && tryRefreshStream(httpCode = code)) {
                    transientAttempts = 0
                    continue
                }
                if (code in RETRYABLE_HTTP_CODES && transientAttempts < MAX_CHUNK_RETRIES) {
                    sleepBackoff(transientAttempts)
                    transientAttempts++
                    continue
                }
                throw e
            } catch (e: EmptyChunkException) {
                closeUpstreamSafely()
                if (tryRefreshStream(httpCode = null)) {
                    transientAttempts = 0
                    continue
                }
                if (transientAttempts < MAX_CHUNK_RETRIES) {
                    sleepBackoff(transientAttempts)
                    transientAttempts++
                    continue
                }
                throw IOException("Empty chunk returned at $currentPos/$totalLength", e)
            } catch (e: IOException) {
                closeUpstreamSafely()
                if (isCancellation(e) || transientAttempts >= MAX_CHUNK_RETRIES) throw e
                sleepBackoff(transientAttempts)
                transientAttempts++
            }
        }
    }

    private fun tryRefreshStream(httpCode: Int?): Boolean {
        val refresher = streamRefresher ?: return false
        while (refreshesUsed < MAX_MIDSTREAM_REFRESHES) {
            val tag = sourceTag ?: return false
            val preferSame = refreshesUsed == 0
            refreshesUsed++
            val refreshed = refresher.refresh(tag, httpCode, preferSame) ?: continue
            if (refreshed.url == baseUrl && refreshed.profileId == tag.profileId) {
                continue
            }
            baseUrl = refreshed.url
            if (refreshed.userAgent.isNotBlank()) {
                baseHeaders = HashMap(baseHeaders).apply {
                    put("User-Agent", refreshed.userAgent)
                }
            }
            sourceTag = tag.copy(profileId = refreshed.profileId)
            requestNumber = 0
            return true
        }
        return false
    }

    private fun openNextChunk() {
        closeUpstreamSafely()
        val end = RangeUrlHelper.nextChunkEnd(currentPos, totalLength, requestLimitEnd, chunkBytes)
        if (end < currentPos) {
            throw IOException("Invalid chunk range $currentPos-$end")
        }
        val expectedBytes = end - currentPos + 1L
        val chunkUrl = RangeUrlHelper.withRange(baseUrl, currentPos, end, requestNumber = requestNumber++)
        val spec = DataSpec.Builder()
            .setUri(chunkUrl.toUri())
            .setHttpRequestHeaders(baseHeaders)
            .setPosition(0L)
            .setLength(C.LENGTH_UNSET.toLong())
            .build()
        val opened = upstream.open(spec)
        if (opened == 0L) {
            runCatching { upstream.close() }
            throw EmptyChunkException()
        }
        upstreamOpen = true
        bytesLeftInChunk = if (opened != C.LENGTH_UNSET.toLong() && opened > 0L) {
            minOf(expectedBytes, opened)
        } else {
            expectedBytes
        }
    }

    private fun closeUpstreamSafely() {
        if (upstreamOpen) {
            upstreamOpen = false
            runCatching { upstream.close() }
        }
    }

    private fun isCancellation(error: IOException): Boolean =
        error !is SocketTimeoutException &&
            (error is InterruptedIOException || Thread.currentThread().isInterrupted)

    private fun sleepBackoff(attempt: Int) {
        val delayMs = BACKOFF_MS.getOrElse(attempt) { BACKOFF_MS.last() }
        try {
            Thread.sleep(delayMs)
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Chunk retry interrupted").apply { initCause(ie) }
        }
    }

    private class EmptyChunkException : IOException("Empty upstream chunk")

    private companion object {
        const val MAX_CHUNK_RETRIES = 2
        const val MAX_PREMATURE_EOFS = 3
        const val MAX_MIDSTREAM_REFRESHES = 2
        val BACKOFF_MS = longArrayOf(250L, 650L, 1_400L)
        val RETRYABLE_HTTP_CODES = setOf(408, 429, 500, 502, 503, 504)
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val chunkBytes: Long = RangeUrlHelper.DEFAULT_CHUNK_BYTES,
        private val streamRefresher: StreamChunkRefresher? = null,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            ChunkedRangeDataSource(upstreamFactory.createDataSource(), chunkBytes, streamRefresher)
    }
}

@UnstableApi
internal class PeakRiffRoutingDataSource(
    private val localDataSource: DataSource,
    private val cachedStreamDataSource: DataSource,
    private val cacheKeyResolver: (remoteId: String, trackId: String, position: Long) -> String,
    private val offlinePathLookup: (String) -> String?,
) : DataSource {

    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        localDataSource.addTransferListener(transferListener)
        cachedStreamDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        if (dataSpec.uri.scheme != "peakriff") {
            active = localDataSource
            return localDataSource.open(dataSpec)
        }
        val remoteId = StreamTrackIds.toRemoteId(dataSpec.uri.toString())
            ?: throw IOException("Malformed stream URI")
        val trackId = StreamTrackIds.toTrackId(remoteId)
        val localPath = offlinePathLookup(trackId)
        if (localPath != null) {
            val file = File(localPath)
            if (file.isFile && file.length() > 0L) {
                active = localDataSource
                return localDataSource.open(
                    dataSpec.buildUpon()
                        .setUri(file.toURI().toString().toUri())
                        .build(),
                )
            }
        }
        val cacheKey = cacheKeyResolver(remoteId, trackId, dataSpec.position.coerceAtLeast(0L))
        active = cachedStreamDataSource
        return cachedStreamDataSource.open(
            dataSpec.buildUpon()
                .setKey(cacheKey)
                .build(),
        )
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        active?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        active?.responseHeaders ?: emptyMap()

    override fun close() {
        val current = active
        active = null
        current?.close()
    }

    class Factory(
        private val localFactory: DataSource.Factory,
        private val cachedStreamFactory: DataSource.Factory,
        private val cacheKeyResolver: (remoteId: String, trackId: String, position: Long) -> String,
        private val offlinePathLookup: (String) -> String?,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = PeakRiffRoutingDataSource(
            localDataSource = localFactory.createDataSource(),
            cachedStreamDataSource = cachedStreamFactory.createDataSource(),
            cacheKeyResolver = cacheKeyResolver,
            offlinePathLookup = offlinePathLookup,
        )
    }
}
