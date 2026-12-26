package com.prabath.peakriff.core.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.prabath.peakriff.core.common.ApplicationScope
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.database.dao.DownloadDao
import com.prabath.peakriff.core.database.dao.TrackDao
import com.prabath.peakriff.core.database.entity.DownloadEntity
import com.prabath.peakriff.core.database.entity.toEntity
import com.prabath.peakriff.core.database.entity.toModel
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.DownloadRecord
import com.prabath.peakriff.core.model.DownloadStatus
import com.prabath.peakriff.core.model.StorageStats
import com.prabath.peakriff.core.model.StreamDescriptor
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.RangeUrlHelper
import com.prabath.peakriff.core.stream.StreamResolver
import com.prabath.peakriff.core.stream.StreamTrackIds
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class DownloadEnqueueResult {
    STARTED,
    BLOCKED_WIFI_ONLY,
    ALREADY_DOWNLOADED,
    UNAVAILABLE,
}

data class BatchDownloadResult(
    val started: Int = 0,
    val alreadyDownloaded: Int = 0,
    val skippedLocal: Int = 0,
    val blockedWifiOnly: Boolean = false,
)

@Singleton
class OfflineDownloadManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
    private val streamResolver: StreamResolver,
    private val downloadDao: DownloadDao,
    private val trackDao: TrackDao,
    private val preferencesRepository: UserPreferencesRepository,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val downloadsDir: File by lazy {
        File(context.filesDir, "downloads").apply { mkdirs() }
    }
    private val imageCacheDir: File by lazy {
        File(context.cacheDir, "peakriff_image_cache")
    }
    private val audioCacheDir: File by lazy {
        File(context.cacheDir, "peakriff_audio_cache")
    }
    private val semaphore = Semaphore(permits = 2)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun observeDownloads(): Flow<Map<String, DownloadRecord>> =
        downloadDao.observeAllWithTrack().map { list -> list.associate { it.trackId to it.toModel() } }

    suspend fun getCompletedFilePath(trackId: String): String? = withContext(ioDispatcher) {
        val record = downloadDao.getById(trackId) ?: return@withContext null
        val file = File(record.filePath)
        if (record.status == DownloadStatus.COMPLETED.name && file.isFile && file.length() > 0L) {
            record.filePath
        } else {
            null
        }
    }

    suspend fun enqueue(
        track: Track,
        qualityOverride: AudioQuality? = null,
    ): DownloadEnqueueResult = withContext(ioDispatcher) {
        if (track.source != TrackSource.ONLINE && track.source != TrackSource.OFFLINE_DOWNLOAD) {
            return@withContext DownloadEnqueueResult.UNAVAILABLE
        }
        val existing = downloadDao.getById(track.id)
        val existingFile = existing?.let { File(it.filePath) }
        if (existing?.status == DownloadStatus.COMPLETED.name && existingFile != null && existingFile.isFile && existingFile.length() > 0L) {
            return@withContext DownloadEnqueueResult.ALREADY_DOWNLOADED
        }
        val prefs = preferencesRepository.preferences.first()
        if (prefs.wifiOnlyDownloads && !isOnUnmeteredOrWifi()) {
            return@withContext DownloadEnqueueResult.BLOCKED_WIFI_ONLY
        }
        if (activeJobs[track.id]?.isActive == true) {
            return@withContext DownloadEnqueueResult.STARTED
        }

        val targetFile = File(downloadsDir, "${safeFileName(track.id)}.audio")
        if (trackDao.getById(track.id) == null) {
            trackDao.upsert(track.toEntity().copy(dateAddedEpochMs = System.currentTimeMillis()))
        }
        val estimatedTotal = if (track.durationMs > 0L) {
            val q = qualityOverride ?: prefs.audioQuality
            (track.durationMs / 1_000L) * (q.estimatedKbps * 125L)
        } else {
            0L
        }
        downloadDao.upsert(
            DownloadEntity(
                trackId = track.id,
                filePath = targetFile.absolutePath,
                bytesDownloaded = 0L,
                totalBytes = estimatedTotal,
                status = DownloadStatus.QUEUED.name,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )

        val job = appScope.launch(ioDispatcher) {
            try {
                semaphore.withPermit {
                    performDownload(track, targetFile, qualityOverride)
                }
            } finally {
                activeJobs.remove(track.id)
            }
        }
        activeJobs[track.id] = job
        DownloadEnqueueResult.STARTED
    }

    suspend fun enqueueBatch(
        tracks: List<Track>,
        quality: AudioQuality,
    ): BatchDownloadResult = withContext(ioDispatcher) {
        if (tracks.isEmpty()) return@withContext BatchDownloadResult()
        val prefs = preferencesRepository.preferences.first()
        if (prefs.wifiOnlyDownloads && !isOnUnmeteredOrWifi()) {
            return@withContext BatchDownloadResult(blockedWifiOnly = true)
        }
        var started = 0
        var already = 0
        var skipped = 0
        for (track in tracks.distinctBy { it.id }) {
            when (enqueue(track, qualityOverride = quality)) {
                DownloadEnqueueResult.STARTED -> started++
                DownloadEnqueueResult.ALREADY_DOWNLOADED -> already++
                DownloadEnqueueResult.BLOCKED_WIFI_ONLY -> {
                    return@withContext BatchDownloadResult(started, already, skipped, blockedWifiOnly = true)
                }
                DownloadEnqueueResult.UNAVAILABLE -> skipped++
            }
        }
        BatchDownloadResult(started = started, alreadyDownloaded = already, skippedLocal = skipped)
    }

    private suspend fun performDownload(
        track: Track,
        targetFile: File,
        qualityOverride: AudioQuality? = null,
    ) {
        val partFile = File(downloadsDir, "${safeFileName(track.id)}.part")
        try {
            val prefs = preferencesRepository.preferences.first()
            val quality = qualityOverride ?: prefs.audioQuality
            val descriptor = streamResolver.resolve(track.id, quality)
            val host = descriptor.url.toHttpUrlOrNull()?.host
            val knownTotal = descriptor.contentLength ?: RangeUrlHelper.extractContentLength(descriptor.url)
            val useChunks = RangeUrlHelper.isGoogleVideoHost(host) &&
                knownTotal != null &&
                knownTotal > RangeUrlHelper.DEFAULT_CHUNK_BYTES

            if (useChunks) {
                downloadChunked(track, targetFile, partFile, descriptor, knownTotal, quality)
            } else {
                downloadSingle(track, targetFile, partFile, descriptor)
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            val finalSize = targetFile.length()
            if (finalSize <= 0L) error("Empty download")
            downloadDao.upsert(
                DownloadEntity(
                    trackId = track.id,
                    filePath = targetFile.absolutePath,
                    bytesDownloaded = finalSize,
                    totalBytes = finalSize,
                    status = DownloadStatus.COMPLETED.name,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            trackDao.markOfflineDownload(track.id, targetFile.toURI().toString())
        } catch (cancel: CancellationException) {
            partFile.delete()
            throw cancel
        } catch (_: Throwable) {
            partFile.delete()
            downloadDao.upsert(
                DownloadEntity(
                    trackId = track.id,
                    filePath = targetFile.absolutePath,
                    bytesDownloaded = 0L,
                    totalBytes = 0L,
                    status = DownloadStatus.FAILED.name,
                    updatedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun downloadSingle(
        track: Track,
        targetFile: File,
        partFile: File,
        descriptor: StreamDescriptor,
    ) {
        val requestBuilder = Request.Builder().url(descriptor.url)
        if (descriptor.userAgent.isNotBlank()) {
            requestBuilder.header("User-Agent", descriptor.userAgent)
        }
        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body
            val total = body.contentLength().coerceAtLeast(0L)
            var downloaded = 0L
            var lastReportedAt = 0L
            reportProgress(track.id, targetFile, 0L, total)
            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (!appScope.isActive) throw CancellationException()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportedAt >= 260L) {
                            lastReportedAt = now
                            reportProgress(track.id, targetFile, downloaded, total)
                        }
                    }
                }
            }
        }
    }

    private suspend fun downloadChunked(
        track: Track,
        targetFile: File,
        partFile: File,
        initial: StreamDescriptor,
        totalBytes: Long,
        quality: AudioQuality,
    ) {
        var descriptor = initial
        var total = totalBytes
        var offset = 0L
        var refreshCount = 0
        var requestNumber = 0
        var transientRetries = 0
        var lastReportedAt = 0L
        reportProgress(track.id, targetFile, 0L, total)

        FileOutputStream(partFile).use { output ->
            val buffer = ByteArray(16 * 1024)
            while (offset < total) {
                if (!appScope.isActive) throw CancellationException()
                val end = RangeUrlHelper.nextChunkEnd(offset, total)
                val chunkUrl = RangeUrlHelper.withRange(descriptor.url, offset, end, requestNumber = requestNumber++)
                val reqBuilder = Request.Builder().url(chunkUrl)
                if (descriptor.userAgent.isNotBlank()) {
                    reqBuilder.header("User-Agent", descriptor.userAgent)
                }
                val code = try {
                    httpClient.newCall(reqBuilder.build()).execute().use { response ->
                        if (response.code == 403 || response.code == 410) {
                            return@use response.code
                        }
                        if (!response.isSuccessful) error("HTTP ${response.code}")
                        var chunkRead = 0L
                        response.body.byteStream().use { input ->
                            while (true) {
                                if (!appScope.isActive) throw CancellationException()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                chunkRead += read
                                offset += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportedAt >= 260L) {
                                    lastReportedAt = now
                                    reportProgress(track.id, targetFile, offset, total)
                                }
                            }
                        }
                        if (chunkRead == 0L) throw IOException("Unexpected EOF")
                        transientRetries = 0
                        200
                    }
                } catch (io: IOException) {
                    if (transientRetries >= 2) throw io
                    transientRetries++
                    delay(400L * transientRetries)
                    continue
                }
                if (code == 403 || code == 410) {
                    if (refreshCount >= 2) error("HTTP $code")
                    refreshCount++
                    descriptor = streamResolver.refresh(descriptor, quality)
                    requestNumber = 0
                    val refreshedTotal = descriptor.contentLength
                        ?: RangeUrlHelper.extractContentLength(descriptor.url)
                        ?: total
                    if (offset > 0L && refreshedTotal != total) {
                        error("Stream format changed during resume")
                    }
                    total = refreshedTotal
                }
            }
        }
    }

    private suspend fun reportProgress(trackId: String, targetFile: File, downloaded: Long, total: Long) {
        downloadDao.upsert(
            DownloadEntity(
                trackId = trackId,
                filePath = targetFile.absolutePath,
                bytesDownloaded = downloaded,
                totalBytes = total,
                status = DownloadStatus.DOWNLOADING.name,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun removeDownload(trackId: String) = withContext(ioDispatcher) {
        activeJobs.remove(trackId)?.cancel()
        downloadDao.getById(trackId)?.let { File(it.filePath).delete() }
        File(downloadsDir, "${safeFileName(trackId)}.part").delete()
        downloadDao.deleteById(trackId)
        val remoteId = StreamTrackIds.toRemoteId(trackId)
        if (remoteId != null) {
            trackDao.revertOfflineToOnline(trackId, StreamTrackIds.toStreamUri(remoteId))
        }
    }

    suspend fun deleteAllDownloads() = withContext(ioDispatcher) {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        val completed = downloadDao.getCompleted()
        downloadsDir.listFiles()?.forEach { it.delete() }
        downloadDao.clearAll()
        completed.forEach { entry ->
            val remoteId = StreamTrackIds.toRemoteId(entry.trackId)
            if (remoteId != null) {
                trackDao.revertOfflineToOnline(entry.trackId, StreamTrackIds.toStreamUri(remoteId))
            }
        }
    }

    suspend fun clearImageCache() = withContext(ioDispatcher) {
        imageCacheDir.deleteRecursively()
        imageCacheDir.mkdirs()
    }

    suspend fun getStorageStats(): StorageStats = withContext(ioDispatcher) {
        StorageStats(
            imageCacheBytes = directorySize(imageCacheDir),
            audioCacheBytes = directorySize(audioCacheDir),
            downloadsBytes = directorySize(downloadsDir),
            downloadCount = downloadDao.getCompleted().count { File(it.filePath).exists() },
        )
    }

    private fun isOnUnmeteredOrWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun safeFileName(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
