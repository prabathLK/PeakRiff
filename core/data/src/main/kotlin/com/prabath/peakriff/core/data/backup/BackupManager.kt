package com.prabath.peakriff.core.data.backup

import android.content.Context
import android.net.Uri
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.database.dao.FolderFilterDao
import com.prabath.peakriff.core.database.dao.PlaylistDao
import com.prabath.peakriff.core.database.dao.TrackDao
import com.prabath.peakriff.core.database.entity.ExcludedFolderEntity
import com.prabath.peakriff.core.database.entity.PlaylistEntity
import com.prabath.peakriff.core.database.entity.PlaylistTrackCrossRef
import com.prabath.peakriff.core.database.entity.TrackEntity
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.BackupSummary
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.TrackSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class PeakRiffBackupPayload(
    val schemaVersion: Int = 1,
    val app: String = "PeakRiff",
    val exportedAtEpochMs: Long,
    val settings: BackupSettings,
    val excludedFolders: List<String> = emptyList(),
    val favoriteTrackIds: List<String> = emptyList(),
    val onlineTracks: List<BackupTrack> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
)

@Serializable
data class BackupSettings(
    val themeMode: String,
    val dynamicGradients: Boolean,
    val hapticsEnabled: Boolean,
    val incognitoMode: Boolean,
    val preferIpv4Dns: Boolean,
    val wifiOnlyDownloads: Boolean,
    val audioQuality: String,
    val skipSilence: Boolean,
    val ignoreAudioFocus: Boolean,
    val crossfadeSeconds: Int,
    val sponsorBlockEnabled: Boolean = false,
    val normalizeAudio: Boolean = false,
    val lyricsFontScale: Float = 1.0f,
    val maxImageCacheMb: Int = 16,
    val maxAudioCacheMb: Int = 32,
)

@Serializable
data class BackupTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long,
    val contentUri: String? = null,
    val artworkUri: String? = null,
    val primarySeed: Long = 0xFF5B6CFF,
    val secondarySeed: Long = 0xFF1EC8A5,
    val tertiarySeed: Long = 0xFF9333EA,
    val isFavorite: Boolean = false,
)

@Serializable
data class BackupPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
)

@Singleton
class BackupManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val folderFilterDao: FolderFilterDao,
    private val preferencesRepository: UserPreferencesRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportBackupZip(uri: Uri): BackupSummary = withContext(ioDispatcher) {
        val payload = buildPayload()
        val encoded = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("peakriff_backup.json"))
                zip.write(encoded)
                zip.closeEntry()
            }
        } ?: error("Cannot open output stream")

        BackupSummary(
            playlistsCount = payload.playlists.size,
            favoritesCount = payload.favoriteTrackIds.size,
            excludedFoldersCount = payload.excludedFolders.size,
        )
    }

    suspend fun importBackup(uri: Uri): BackupSummary = withContext(ioDispatcher) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Cannot open input stream")
        val jsonText = if (rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()) {
            extractJsonFromZip(rawBytes)
        } else {
            String(rawBytes, StandardCharsets.UTF_8)
        }
        val payload = json.decodeFromString<PeakRiffBackupPayload>(jsonText)
        restorePayload(payload)
    }

    suspend fun exportPlaylistM3u(playlistId: String, uri: Uri): Int = withContext(ioDispatcher) {
        val tracks = playlistDao.observePlaylistTracks(playlistId).first()
        context.contentResolver.openOutputStream(uri)?.bufferedWriter(StandardCharsets.UTF_8)?.use { writer ->
            writer.appendLine("#EXTM3U")
            for (track in tracks) {
                val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
                writer.appendLine("#EXTINF:$sec,${track.artist} - ${track.title}")
                writer.appendLine(track.contentUri.orEmpty().ifBlank { track.title })
            }
        } ?: error("Cannot open output stream")
        tracks.size
    }

    suspend fun importPlaylistM3u(name: String, uri: Uri): Int = withContext(ioDispatcher) {
        val lines = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).readLines()
        } ?: error("Cannot open M3U file")

        val allTracks = trackDao.getAllSnapshot()
        val matchedIds = mutableListOf<String>()
        var pendingExtInf: String? = null

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.equals("#EXTM3U", ignoreCase = true)) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                pendingExtInf = line.substringAfter(',', "").trim()
                continue
            }
            if (line.startsWith("#")) continue

            val byUri = allTracks.firstOrNull { it.contentUri.equals(line, ignoreCase = true) }
            val byFile = if (byUri == null) {
                val base = line.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').trim()
                allTracks.firstOrNull { it.title.equals(base, ignoreCase = true) }
            } else {
                byUri
            }
            val byExt = if (byFile == null && !pendingExtInf.isNullOrBlank()) {
                val titlePart = pendingExtInf.substringAfter(" - ", pendingExtInf).trim()
                allTracks.firstOrNull { it.title.equals(titlePart, ignoreCase = true) }
            } else {
                byFile
            }
            pendingExtInf = null
            if (byExt != null) matchedIds.add(byExt.id)
        }

        val now = System.currentTimeMillis()
        val playlistId = "pl_${UUID.randomUUID()}"
        playlistDao.upsertPlaylist(
            PlaylistEntity(
                id = playlistId,
                name = name.trim().ifBlank { "Imported Playlist" },
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        if (matchedIds.isNotEmpty()) {
            playlistDao.insertRefs(
                matchedIds.mapIndexed { idx, trackId ->
                    PlaylistTrackCrossRef(playlistId, trackId, idx, now)
                },
            )
        }
        matchedIds.size
    }

    private suspend fun buildPayload(): PeakRiffBackupPayload {
        val prefs = preferencesRepository.preferences.first()
        val allTracks = trackDao.getAllSnapshot()
        val excluded = folderFilterDao.observeExcludedFolders().first()
        val playlists = playlistDao.getAllPlaylists().map { pl ->
            val refs = playlistDao.getPlaylistRefs(pl.id)
            BackupPlaylist(id = pl.id, name = pl.name, trackIds = refs.map { it.trackId })
        }
        val online = allTracks.filter { it.source != TrackSource.LOCAL.name }.map { t ->
            BackupTrack(
                id = t.id,
                title = t.title,
                artist = t.artist,
                album = t.album,
                durationMs = t.durationMs,
                contentUri = t.contentUri,
                artworkUri = t.artworkUri,
                primarySeed = t.primarySeed,
                secondarySeed = t.secondarySeed,
                tertiarySeed = t.tertiarySeed,
                isFavorite = t.isFavorite,
            )
        }

        return PeakRiffBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            settings = BackupSettings(
                themeMode = prefs.themeMode.name,
                dynamicGradients = prefs.dynamicGradients,
                hapticsEnabled = prefs.hapticsEnabled,
                incognitoMode = prefs.incognitoMode,
                preferIpv4Dns = prefs.preferIpv4Dns,
                wifiOnlyDownloads = prefs.wifiOnlyDownloads,
                audioQuality = prefs.audioQuality.name,
                skipSilence = prefs.skipSilence,
                ignoreAudioFocus = prefs.ignoreAudioFocus,
                crossfadeSeconds = prefs.crossfadeSeconds,
                sponsorBlockEnabled = prefs.sponsorBlockEnabled,
                normalizeAudio = prefs.normalizeAudio,
                lyricsFontScale = prefs.lyricsFontScale,
                maxImageCacheMb = prefs.maxImageCacheMb,
                maxAudioCacheMb = prefs.maxAudioCacheMb,
            ),
            excludedFolders = excluded,
            favoriteTrackIds = allTracks.filter { it.isFavorite }.map { it.id },
            onlineTracks = online,
            playlists = playlists,
        )
    }

    private suspend fun restorePayload(payload: PeakRiffBackupPayload): BackupSummary {
        val s = payload.settings
        ThemeMode.entries.firstOrNull { it.name == s.themeMode }?.let { preferencesRepository.setThemeMode(it) }
        AudioQuality.entries.firstOrNull { it.name == s.audioQuality }?.let { preferencesRepository.setAudioQuality(it) }
        preferencesRepository.setDynamicGradients(s.dynamicGradients)
        preferencesRepository.setHapticsEnabled(s.hapticsEnabled)
        preferencesRepository.setIncognitoMode(s.incognitoMode)
        preferencesRepository.setPreferIpv4Dns(s.preferIpv4Dns)
        preferencesRepository.setWifiOnlyDownloads(s.wifiOnlyDownloads)
        preferencesRepository.setSkipSilence(s.skipSilence)
        preferencesRepository.setIgnoreAudioFocus(s.ignoreAudioFocus)
        preferencesRepository.setCrossfadeSeconds(s.crossfadeSeconds)
        preferencesRepository.setSponsorBlockEnabled(s.sponsorBlockEnabled)
        preferencesRepository.setNormalizeAudio(s.normalizeAudio)
        preferencesRepository.setLyricsFontScale(s.lyricsFontScale)
        preferencesRepository.setMaxImageCacheMb(s.maxImageCacheMb)
        preferencesRepository.setMaxAudioCacheMb(s.maxAudioCacheMb)

        payload.excludedFolders.forEach { folderFilterDao.exclude(ExcludedFolderEntity(it)) }

        val now = System.currentTimeMillis()
        payload.onlineTracks.forEach { t ->
            if (trackDao.getById(t.id) == null) {
                trackDao.upsert(
                    TrackEntity(
                        id = t.id,
                        title = t.title,
                        artist = t.artist,
                        album = t.album,
                        durationMs = t.durationMs,
                        contentUri = t.contentUri,
                        artworkUri = t.artworkUri,
                        folderPath = "",
                        mimeType = "",
                        bitrateKbps = 0,
                        primarySeed = t.primarySeed,
                        secondarySeed = t.secondarySeed,
                        tertiarySeed = t.tertiarySeed,
                        source = TrackSource.ONLINE.name,
                        isFavorite = t.isFavorite,
                        dateAddedEpochMs = now,
                        lastPlayedEpochMs = 0L,
                        playCount = 0,
                    ),
                )
            }
        }

        payload.favoriteTrackIds.chunked(400).forEach { chunk ->
            trackDao.markFavorites(chunk)
        }

        val existingIds = trackDao.getAllSnapshot().mapTo(HashSet()) { it.id }
        var matched = 0
        payload.playlists.forEach { pl ->
            playlistDao.upsertPlaylist(PlaylistEntity(pl.id, pl.name, now, now))
            val valid = pl.trackIds.filter { it in existingIds }
            matched += valid.size
            playlistDao.clearPlaylistRefs(pl.id)
            if (valid.isNotEmpty()) {
                playlistDao.insertRefs(
                    valid.mapIndexed { idx, id -> PlaylistTrackCrossRef(pl.id, id, idx, now) },
                )
            }
        }

        return BackupSummary(
            playlistsCount = payload.playlists.size,
            favoritesCount = payload.favoriteTrackIds.size,
            excludedFoldersCount = payload.excludedFolders.size,
            importedTracksMatched = matched,
        )
    }

    private fun extractJsonFromZip(bytes: ByteArray): String {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                    return String(zip.readBytes(), StandardCharsets.UTF_8)
                }
                entry = zip.nextEntry
            }
        }
        error("No backup JSON entry found inside archive")
    }
}
