package com.prabath.peakriff.core.data.lyrics

import android.content.Context
import androidx.core.net.toUri
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.database.dao.LyricsDao
import com.prabath.peakriff.core.database.entity.LyricsEntity
import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.LrcParser
import com.prabath.peakriff.core.stream.LrclibClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val lyricsDao: LyricsDao,
    private val lrclibClient: LrclibClient,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun getLyrics(track: Track, forceRefresh: Boolean = false): LyricsDocument = withContext(ioDispatcher) {
        var legacyCached: LyricsDocument? = null
        if (!forceRefresh) {
            lyricsDao.getById(track.id)?.let { cached ->
                val lines = LrcParser.parseSynced(cached.syncedLrc)
                if (lines.isNotEmpty() || !cached.plainLyrics.isNullOrBlank()) {
                    val doc = LyricsDocument(
                        trackId = track.id,
                        syncedLines = lines,
                        plainText = cached.plainLyrics.orEmpty(),
                        source = cached.source,
                        isCachedOffline = true,
                    )
                    // Re-check legacy pre-fix entries (including old plain-only "Official" cached while ANDROID_MUSIC auth failed)
                    val isCurrentVerified = cached.source in CURRENT_VERIFIED_SOURCES &&
                        (lines.isNotEmpty() || cached.source == "Official · Plain")
                    if (isCurrentVerified) {
                        return@withContext doc
                    }
                    legacyCached = doc
                }
            }
        }

        if (track.source == TrackSource.LOCAL && !track.contentUri.isNullOrBlank()) {
            val embedded = readEmbeddedLyrics(track.contentUri!!)
            if (!embedded.isNullOrBlank()) {
                val parsed = LrcParser.parseSynced(embedded)
                val syncedRaw = if (parsed.isNotEmpty()) embedded else null
                val plainRaw = if (parsed.isEmpty()) embedded else null
                lyricsDao.upsert(
                    LyricsEntity(
                        trackId = track.id,
                        syncedLrc = syncedRaw,
                        plainLyrics = plainRaw,
                        source = "Embedded",
                        updatedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
                return@withContext LyricsDocument(
                    trackId = track.id,
                    syncedLines = parsed,
                    plainText = plainRaw.orEmpty(),
                    source = "Embedded",
                    isCachedOffline = true,
                )
            }
        }

        val remote = lrclibClient.fetchLyrics(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            trackId = track.id,
        )
        if (remote != null) {
            val parsed = LrcParser.parseSynced(remote.syncedLrc)
            val plain = remote.plainLyrics.orEmpty()
            if (parsed.isNotEmpty() || plain.isNotBlank()) {
                lyricsDao.upsert(
                    LyricsEntity(
                        trackId = track.id,
                        syncedLrc = remote.syncedLrc,
                        plainLyrics = plain.takeIf { it.isNotBlank() },
                        source = remote.source,
                        updatedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
                return@withContext LyricsDocument(
                    trackId = track.id,
                    syncedLines = parsed,
                    plainText = plain,
                    source = remote.source,
                    isCachedOffline = false,
                )
            }
        }

        if (forceRefresh || (legacyCached != null && track.source == TrackSource.ONLINE)) {
            lyricsDao.deleteById(track.id)
            return@withContext LyricsDocument(trackId = track.id)
        }
        legacyCached ?: LyricsDocument(trackId = track.id)
    }

    private fun readEmbeddedLyrics(contentUri: String): String? = runCatching {
        val header = context.contentResolver.openInputStream(contentUri.toUri())?.use { input ->
            val buf = ByteArray(MAX_TAG_READ_BYTES)
            var total = 0
            while (total < buf.size) {
                val read = input.read(buf, total, buf.size - total)
                if (read <= 0) break
                total += read
            }
            buf.copyOf(total)
        } ?: return@runCatching null

        if (header.size >= 10 && header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
            parseId3v2Uslt(header)?.let { return@runCatching it }
        }
        parseVorbisLyrics(header)
    }.getOrNull()

    private fun parseId3v2Uslt(data: ByteArray): String? {
        val version = data[3].toInt() and 0xFF
        if (version < 3) return null
        val tagSize = syncSafeInt(data, 6)
        val limit = (10 + tagSize).coerceAtMost(data.size)
        var offset = 10
        while (offset + 10 <= limit) {
            val frameId = String(data, offset, 4, StandardCharsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (version == 4) syncSafeInt(data, offset + 4) else bigEndianInt(data, offset + 4)
            if (frameSize <= 4 || offset + 10 + frameSize > limit) break
            if (frameId == "USLT") {
                val start = offset + 10
                val encoding = data[start].toInt() and 0xFF
                val textStart = start + 4
                val charset = when (encoding) {
                    1 -> StandardCharsets.UTF_16
                    2 -> StandardCharsets.UTF_16BE
                    3 -> StandardCharsets.UTF_8
                    else -> StandardCharsets.ISO_8859_1
                }
                val body = String(data, textStart, frameSize - 4, charset)
                val cleaned = body.substringAfter('\u0000', body).replace("\u0000", "").trim()
                if (cleaned.isNotEmpty()) return cleaned
            }
            offset += 10 + frameSize
        }
        return null
    }

    private fun parseVorbisLyrics(data: ByteArray): String? {
        val text = String(data, StandardCharsets.ISO_8859_1)
        val markerIdx = text.indexOf("LYRICS=", ignoreCase = true)
        if (markerIdx < 4) return null
        val len = littleEndianInt(data, markerIdx - 4)
        if (len <= 7 || len > 100_000 || markerIdx + len > data.size) return null
        val raw = String(data, markerIdx, len, StandardCharsets.UTF_8)
        return raw.substringAfter('=', "").trim().takeIf { it.isNotEmpty() }
    }

    private fun syncSafeInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0x7F) shl 21) or
            ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or
            (b[o + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or
            ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or
            (b[o + 3].toInt() and 0xFF)

    private fun littleEndianInt(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or
            ((b[o + 3].toInt() and 0xFF) shl 24)

    private companion object {
        const val MAX_TAG_READ_BYTES = 256 * 1024
        val CURRENT_VERIFIED_SOURCES = setOf(
            "Embedded",
            "Word Sync",
            "Studio · Synced",
            "Official · Synced",
            "Official · Plain",
            "Subtitles · Synced",
            "LRCLIB · Synced",
            "NetEase · Synced",
            "KuGou · Synced",
        )
    }
}
