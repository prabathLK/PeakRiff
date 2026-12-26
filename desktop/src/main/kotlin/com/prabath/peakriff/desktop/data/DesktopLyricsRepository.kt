package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.LyricsDocument
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.stream.LrcParser
import com.prabath.peakriff.core.stream.LrclibClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class CachedLyrics(
    val trackId: String,
    val syncedLrc: String? = null,
    val plainLyrics: String = "",
    val source: String = "",
    val schemaVersion: Int = 1,
)

class DesktopLyricsRepository(
    private val lrclibClient: LrclibClient,
    private val cacheDir: File,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getLyrics(track: Track, forceRefresh: Boolean = false): LyricsDocument = withContext(Dispatchers.IO) {
        val safeId = track.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(cacheDir, "$safeId.json")
        var legacyCached: LyricsDocument? = null
        if (!forceRefresh && file.isFile) {
            runCatching {
                val cached = json.decodeFromString<CachedLyrics>(file.readText())
                val parsed = LrcParser.parseSynced(cached.syncedLrc)
                val doc = LyricsDocument(
                    trackId = track.id,
                    syncedLines = parsed,
                    plainText = cached.plainLyrics,
                    source = cached.source,
                    isCachedOffline = true,
                )
                if (!doc.isEmpty) {
                    if (cached.schemaVersion >= CURRENT_SCHEMA_VERSION) {
                        return@withContext doc
                    }
                    legacyCached = doc
                }
            }
        }

        val fetched = runCatching {
            lrclibClient.fetchLyrics(
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                trackId = track.id,
            )
        }.getOrNull()

        if (fetched == null) {
            if (forceRefresh || (legacyCached != null && track.source == com.prabath.peakriff.core.model.TrackSource.ONLINE)) {
                if (file.isFile) runCatching { file.delete() }
                return@withContext LyricsDocument(trackId = track.id)
            }
            return@withContext legacyCached ?: LyricsDocument(trackId = track.id)
        }

        val parsed = LrcParser.parseSynced(fetched.syncedLrc)
        val plain = fetched.plainLyrics.orEmpty()
        if (parsed.isNotEmpty() || plain.isNotBlank()) {
            runCatching {
                cacheDir.mkdirs()
                file.writeText(
                    json.encodeToString(
                        CachedLyrics(
                            trackId = track.id,
                            syncedLrc = fetched.syncedLrc,
                            plainLyrics = plain,
                            source = fetched.source,
                            schemaVersion = CURRENT_SCHEMA_VERSION,
                        ),
                    ),
                )
            }
        }
        LyricsDocument(
            trackId = track.id,
            syncedLines = parsed,
            plainText = plain,
            source = fetched.source,
            isCachedOffline = false,
        )
    }

    private companion object {
        const val CURRENT_SCHEMA_VERSION = 4
    }
}
