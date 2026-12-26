package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.ArtistPlayStat
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.ListeningInsights
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.SavedQueueState
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executors

@Serializable
data class StoredPrefs(
    val themeMode: String = ThemeMode.DARK.name,
    val dynamicGradients: Boolean = true,
    val incognitoMode: Boolean = false,
    val preferIpv4Dns: Boolean = true,
    val audioQuality: String = AudioQuality.NORMAL.name,
    val crossfadeSeconds: Int = 0,
    val sponsorBlockEnabled: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
    val maxAudioCacheMb: Int = 40,
    val cacheDefaultsVersion: Int = 0,
    val onboardingCompleted: Boolean = false,
    val preferredGenres: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val musicFolders: List<String> = emptyList(),
    val lastAccountSyncEpochMs: Long = 0L,
)

@Serializable
data class StoredTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val contentUri: String? = null,
    val artworkUri: String? = null,
    val folderPath: String = "",
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val primarySeed: Long = 0xFF5B6CFFL,
    val secondarySeed: Long = 0xFF1EC8A5L,
    val tertiarySeed: Long = 0xFF9333EAL,
    val source: String = TrackSource.LOCAL.name,
    val isFavorite: Boolean = false,
    val dateAddedEpochMs: Long = 0L,
    val lastPlayedEpochMs: Long = 0L,
    val playCount: Int = 0,
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        contentUri = contentUri,
        artworkUri = artworkUri,
        folderPath = folderPath,
        mimeType = mimeType,
        bitrateKbps = bitrateKbps,
        primarySeed = primarySeed,
        secondarySeed = secondarySeed,
        tertiarySeed = tertiarySeed,
        source = TrackSource.entries.firstOrNull { it.name == source } ?: TrackSource.LOCAL,
        isFavorite = isFavorite,
        dateAddedEpochMs = dateAddedEpochMs,
        lastPlayedEpochMs = lastPlayedEpochMs,
        playCount = playCount,
    )

    companion object {
        fun fromDomain(t: Track) = StoredTrack(
            id = t.id,
            title = t.title,
            artist = t.artist,
            album = t.album,
            durationMs = t.durationMs,
            contentUri = t.contentUri,
            artworkUri = t.artworkUri,
            folderPath = t.folderPath,
            mimeType = t.mimeType,
            bitrateKbps = t.bitrateKbps,
            primarySeed = t.primarySeed,
            secondarySeed = t.secondarySeed,
            tertiarySeed = t.tertiarySeed,
            source = t.source.name,
            isFavorite = t.isFavorite,
            dateAddedEpochMs = t.dateAddedEpochMs,
            lastPlayedEpochMs = t.lastPlayedEpochMs,
            playCount = t.playCount,
        )
    }
}

@Serializable
data class StoredPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
    val coverArtworkUri: String? = null,
    val primarySeed: Long = 0xFF5B6CFFL,
    val secondarySeed: Long = 0xFF1EC8A5L,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class StoredPlayEvent(
    val trackId: String,
    val playedAtEpochMs: Long,
)

@Serializable
data class StoredQueue(
    val tracks: List<StoredTrack> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
)

class DesktopStorage(
    val rootDir: File = File(System.getProperty("user.home"), ".peakriff"),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }
    private val writeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PeakRiff-StorageWriter").apply { isDaemon = true }
    }

    val audioCacheDir: File = File(rootDir, "cache/audio")
    val imageCacheDir: File = File(rootDir, "cache/images")
    val downloadsDir: File = File(rootDir, "downloads")
    val lyricsCacheDir: File = File(rootDir, "cache/lyrics")

    private val prefsFile = File(rootDir, "preferences.json")
    private val tracksFile = File(rootDir, "tracks.json")
    private val playlistsFile = File(rootDir, "playlists.json")
    private val playEventsFile = File(rootDir, "play_events.json")
    private val queueFile = File(rootDir, "queue.json")

    private val _storedPrefs: MutableStateFlow<StoredPrefs>
    private val _preferences: MutableStateFlow<UserPreferences>
    val preferences: StateFlow<UserPreferences>

    private val _musicFolders: MutableStateFlow<List<String>>
    val musicFolders: StateFlow<List<String>>

    private val _tracksMap: MutableStateFlow<Map<String, Track>>
    private val _playlists: MutableStateFlow<List<StoredPlaylist>>
    private val _playEvents: MutableStateFlow<List<StoredPlayEvent>>

    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    private val _favorites = MutableStateFlow<List<Track>>(emptyList())
    val favorites: StateFlow<List<Track>> = _favorites.asStateFlow()

    private val _recentlyPlayed = MutableStateFlow<List<Track>>(emptyList())
    val recentlyPlayed: StateFlow<List<Track>> = _recentlyPlayed.asStateFlow()

    private val _mostPlayed = MutableStateFlow<List<Track>>(emptyList())
    val mostPlayed: StateFlow<List<Track>> = _mostPlayed.asStateFlow()

    private val _playlistSummaries = MutableStateFlow<List<PlaylistSummary>>(emptyList())
    val playlistSummaries: StateFlow<List<PlaylistSummary>> = _playlistSummaries.asStateFlow()

    private val _insights = MutableStateFlow(ListeningInsights())
    val insights: StateFlow<ListeningInsights> = _insights.asStateFlow()

    init {
        rootDir.mkdirs()
        audioCacheDir.mkdirs()
        downloadsDir.mkdirs()
        lyricsCacheDir.mkdirs()

        // Synchronous load before first frame so onboarding never flashes on returning users
        var migratedCache = false
        val initialStoredPrefs = readJson(prefsFile, StoredPrefs(cacheDefaultsVersion = 0)).let { loaded ->
            var cur = loaded
            if (cur.cacheDefaultsVersion < 1) {
                val nextMb = if (cur.maxAudioCacheMb >= 250) 40 else cur.maxAudioCacheMb.coerceIn(16, 512)
                cur = cur.copy(maxAudioCacheMb = nextMb, cacheDefaultsVersion = 1)
                migratedCache = true
            }
            if (cur.musicFolders.isEmpty()) {
                val defaultMusic = File(System.getProperty("user.home"), "Music")
                if (defaultMusic.isDirectory) {
                    cur.copy(musicFolders = listOf(defaultMusic.absolutePath))
                } else {
                    cur
                }
            } else {
                cur
            }
        }
        if (migratedCache && prefsFile.isFile) {
            saveAsync(prefsFile, initialStoredPrefs)
        }
        _storedPrefs = MutableStateFlow(initialStoredPrefs)
        _preferences = MutableStateFlow(initialStoredPrefs.toUserPreferences())
        preferences = _preferences.asStateFlow()
        _musicFolders = MutableStateFlow(initialStoredPrefs.musicFolders)
        musicFolders = _musicFolders.asStateFlow()

        val loadedTracks = readJson(tracksFile, emptyList<StoredTrack>())
            .associate { it.id to it.toDomain() }
        _tracksMap = MutableStateFlow(loadedTracks)

        val loadedPlaylists = readJson(playlistsFile, emptyList<StoredPlaylist>())
        _playlists = MutableStateFlow(loadedPlaylists)

        val loadedEvents = readJson(playEventsFile, emptyList<StoredPlayEvent>())
        _playEvents = MutableStateFlow(loadedEvents)

        recomputeDerived()
    }

    fun updatePreferences(transform: (StoredPrefs) -> StoredPrefs) {
        val next = transform(_storedPrefs.value)
        _storedPrefs.value = next
        _preferences.value = next.toUserPreferences()
        _musicFolders.value = next.musicFolders
        saveAsync(prefsFile, next)
    }

    fun addMusicFolder(path: String) {
        val clean = File(path).absolutePath
        updatePreferences { prefs ->
            if (prefs.musicFolders.any { it.equals(clean, ignoreCase = true) }) prefs
            else prefs.copy(musicFolders = prefs.musicFolders + clean)
        }
    }

    fun removeMusicFolder(path: String) {
        updatePreferences { prefs ->
            prefs.copy(musicFolders = prefs.musicFolders.filterNot { it.equals(path, ignoreCase = true) })
        }
    }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        updatePreferences { prefs ->
            val merged = (listOf(clean) + prefs.recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(5)
            prefs.copy(recentSearches = merged)
        }
    }

    fun removeRecentSearch(query: String) {
        updatePreferences { prefs ->
            prefs.copy(recentSearches = prefs.recentSearches.filterNot { it.equals(query, ignoreCase = true) })
        }
    }

    fun clearRecentSearches() {
        updatePreferences { it.copy(recentSearches = emptyList()) }
    }

    fun upsertLocalTracks(scanned: List<Track>) {
        _tracksMap.update { current ->
            val next = current.toMutableMap()
            val scannedIds = scanned.mapTo(HashSet()) { it.id }
            // Remove local files that no longer exist on disk
            val iterator = next.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.value.source == TrackSource.LOCAL && entry.key !in scannedIds) {
                    iterator.remove()
                }
            }
            for (t in scanned) {
                val existing = next[t.id]
                next[t.id] = if (existing != null) {
                    t.copy(
                        isFavorite = existing.isFavorite,
                        playCount = existing.playCount,
                        lastPlayedEpochMs = existing.lastPlayedEpochMs,
                        dateAddedEpochMs = existing.dateAddedEpochMs.takeIf { it > 0L } ?: t.dateAddedEpochMs,
                    )
                } else {
                    t
                }
            }
            next
        }
        persistTracksAndRecompute()
    }

    fun ensureTrackStored(track: Track) {
        _tracksMap.update { current ->
            val existing = current[track.id]
            val merged = if (existing != null) {
                existing.copy(
                    title = track.title.ifBlank { existing.title },
                    artist = track.artist.ifBlank { existing.artist },
                    album = track.album.ifBlank { existing.album },
                    durationMs = track.durationMs.takeIf { it > 0L } ?: existing.durationMs,
                    artworkUri = track.artworkUri ?: existing.artworkUri,
                    contentUri = track.contentUri ?: existing.contentUri,
                )
            } else {
                track.copy(dateAddedEpochMs = track.dateAddedEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis())
            }
            current + (track.id to merged)
        }
        persistTracksAndRecompute()
    }

    fun toggleFavorite(track: Track): Boolean {
        var nowFav = false
        _tracksMap.update { current ->
            val existing = current[track.id] ?: track
            nowFav = !existing.isFavorite
            current + (track.id to existing.copy(isFavorite = nowFav))
        }
        persistTracksAndRecompute()
        return nowFav
    }

    fun favoriteIds(): Set<String> = _tracksMap.value.values.asSequence().filter { it.isFavorite }.mapTo(HashSet()) { it.id }

    fun recordPlay(track: Track) {
        if (_preferences.value.incognitoMode) return
        val now = System.currentTimeMillis()
        _tracksMap.update { current ->
            val existing = current[track.id] ?: track
            current + (
                track.id to existing.copy(
                    playCount = existing.playCount + 1,
                    lastPlayedEpochMs = now,
                    artworkUri = existing.artworkUri ?: track.artworkUri,
                    durationMs = existing.durationMs.takeIf { it > 0L } ?: track.durationMs,
                )
            )
        }
        _playEvents.update { events ->
            (events + StoredPlayEvent(track.id, now)).takeLast(20_000)
        }
        saveAsync(playEventsFile, _playEvents.value)
        persistTracksAndRecompute()
    }

    fun trackById(id: String): Track? = _tracksMap.value[id]

    // ---- Playlists ----

    fun createPlaylist(name: String, initialTracks: List<Track> = emptyList()): PlaylistSummary {
        val clean = name.trim().ifBlank { "Untitled Playlist" }
        initialTracks.forEach(::ensureTrackStored)
        val first = initialTracks.firstOrNull()
        val stored = StoredPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            trackIds = initialTracks.map { it.id },
            coverArtworkUri = first?.artworkUri,
            primarySeed = first?.primarySeed ?: 0xFF5B6CFFL,
            secondarySeed = first?.secondarySeed ?: 0xFF1EC8A5L,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        _playlists.update { listOf(stored) + it }
        persistPlaylistsAndRecompute()
        return stored.toSummary()
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        _playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(name = clean, updatedAtEpochMs = System.currentTimeMillis()) else it }
        }
        persistPlaylistsAndRecompute()
    }

    fun deletePlaylist(playlistId: String) {
        _playlists.update { list -> list.filterNot { it.id == playlistId } }
        persistPlaylistsAndRecompute()
    }

    fun mergeTracksPreservingLocal(tracks: List<Track>, markFavorite: Boolean) {
        if (tracks.isEmpty()) return
        _tracksMap.update { current ->
            val next = current.toMutableMap()
            for (incoming in tracks.distinctBy { it.id }) {
                val existing = next[incoming.id]
                next[incoming.id] = if (existing == null) {
                    incoming.copy(
                        isFavorite = markFavorite || incoming.isFavorite,
                        dateAddedEpochMs = incoming.dateAddedEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    )
                } else {
                    existing.copy(
                        title = incoming.title.ifBlank { existing.title },
                        artist = incoming.artist.ifBlank { existing.artist },
                        album = incoming.album.ifBlank { existing.album },
                        artworkUri = incoming.artworkUri ?: existing.artworkUri,
                        durationMs = if (existing.durationMs > 0L) existing.durationMs else incoming.durationMs,
                        isFavorite = existing.isFavorite || markFavorite,
                    )
                }
            }
            next
        }
        persistTracksAndRecompute()
    }

    fun upsertRemotePlaylist(
        id: String,
        name: String,
        trackIds: List<String>,
        coverArtworkUri: String?,
        updatedAtMs: Long,
    ) {
        val clean = name.trim().ifBlank { "Synced Playlist" }
        _playlists.update { list ->
            val existingIdx = list.indexOfFirst { it.id == id }
            val updated = StoredPlaylist(
                id = id,
                name = clean,
                trackIds = trackIds,
                coverArtworkUri = coverArtworkUri,
                updatedAtEpochMs = updatedAtMs,
            )
            if (existingIdx >= 0) {
                list.toMutableList().apply { this[existingIdx] = updated }
            } else {
                list + updated
            }
        }
        persistPlaylistsAndRecompute()
    }

    fun remotePlaylistIds(): List<String> =
        _playlists.value.map { it.id }.filter { it.startsWith(PlaylistSummary.REMOTE_PLAYLIST_PREFIX) }

    fun deletePlaylistsWithPrefix(prefix: String) {
        _playlists.update { list -> list.filterNot { it.id.startsWith(prefix) } }
        persistPlaylistsAndRecompute()
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        ensureTrackStored(track)
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id != playlistId) pl
                else pl.copy(
                    trackIds = pl.trackIds + track.id,
                    coverArtworkUri = pl.coverArtworkUri ?: track.artworkUri,
                    updatedAtEpochMs = System.currentTimeMillis(),
                )
            }
        }
        persistPlaylistsAndRecompute()
    }

    fun removeTrackFromPlaylist(playlistId: String, index: Int) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id != playlistId || index !in pl.trackIds.indices) pl
                else {
                    val updated = pl.trackIds.toMutableList().apply { removeAt(index) }
                    pl.copy(trackIds = updated, updatedAtEpochMs = System.currentTimeMillis())
                }
            }
        }
        persistPlaylistsAndRecompute()
    }

    fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id != playlistId || fromIndex !in pl.trackIds.indices || toIndex !in pl.trackIds.indices) pl
                else {
                    val updated = pl.trackIds.toMutableList()
                    val item = updated.removeAt(fromIndex)
                    updated.add(toIndex, item)
                    pl.copy(trackIds = updated, updatedAtEpochMs = System.currentTimeMillis())
                }
            }
        }
        persistPlaylistsAndRecompute()
    }

    fun playlistTracks(playlistId: String): List<Track> {
        val pl = _playlists.value.firstOrNull { it.id == playlistId } ?: return emptyList()
        val map = _tracksMap.value
        return pl.trackIds.mapNotNull { map[it] }
    }

    fun playlistSummary(playlistId: String): PlaylistSummary? =
        _playlists.value.firstOrNull { it.id == playlistId }?.toSummary()

    fun exportPlaylistM3u(playlistId: String, targetFile: File): Int {
        val tracks = playlistTracks(playlistId)
        val content = buildString {
            appendLine("#EXTM3U")
            for (t in tracks) {
                val sec = (t.durationMs / 1000L).coerceAtLeast(-1L)
                appendLine("#EXTINF:$sec,${t.artist} - ${t.title}")
                appendLine(t.contentUri ?: t.id)
            }
        }
        targetFile.writeText(content)
        return tracks.size
    }

    fun importPlaylistM3u(file: File): Int {
        val lines = file.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val localByPath = _tracksMap.value.values.associateBy { it.contentUri?.removePrefix("file://").orEmpty().lowercase() }
        val matched = mutableListOf<Track>()
        for (line in lines) {
            val cleaned = line.removePrefix("file://")
            val byPath = localByPath[cleaned.lowercase()]
            if (byPath != null) {
                matched.add(byPath)
            } else {
                val f = File(cleaned)
                if (f.isFile) {
                    val t = DesktopLocalScanner.trackFromFile(f)
                    ensureTrackStored(t)
                    matched.add(t)
                }
            }
        }
        if (matched.isNotEmpty()) {
            createPlaylist(file.nameWithoutExtension.ifBlank { "Imported Playlist" }, matched)
        }
        return matched.size
    }

    // ---- Queue bookmark ----

    fun saveQueue(tracks: List<Track>, index: Int, positionMs: Long) {
        val stored = StoredQueue(
            tracks = tracks.take(120).map(StoredTrack::fromDomain),
            currentIndex = index.coerceAtLeast(0),
            positionMs = positionMs.coerceAtLeast(0L),
        )
        saveAsync(queueFile, stored)
    }

    fun restoreQueue(): SavedQueueState {
        val stored = readJson(queueFile, StoredQueue())
        val favIds = favoriteIds()
        return SavedQueueState(
            tracks = stored.tracks.map { it.toDomain().let { t -> t.copy(isFavorite = t.id in favIds) } },
            currentIndex = stored.currentIndex,
            positionMs = stored.positionMs,
        )
    }

    private fun persistTracksAndRecompute() {
        val list = _tracksMap.value.values.map(StoredTrack::fromDomain)
        saveAsync(tracksFile, list)
        recomputeDerived()
    }

    private fun persistPlaylistsAndRecompute() {
        saveAsync(playlistsFile, _playlists.value)
        recomputeDerived()
    }

    private fun recomputeDerived() {
        val all = _tracksMap.value.values.toList()
        _localTracks.value = all.filter { it.source == TrackSource.LOCAL }.sortedBy { it.title.lowercase() }
        _favorites.value = all.filter { it.isFavorite }.sortedByDescending { it.lastPlayedEpochMs }
        _recentlyPlayed.value = all.filter { it.lastPlayedEpochMs > 0L }.sortedByDescending { it.lastPlayedEpochMs }.take(24)
        _mostPlayed.value = all.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(24)
        _playlistSummaries.value = _playlists.value.map { it.toSummary() }

        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthStart = LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val events = _playEvents.value
        val todayPlays = events.count { it.playedAtEpochMs >= todayStart }
        val monthPlays = events.count { it.playedAtEpochMs >= monthStart }
        val sumPlays = all.sumOf { it.playCount }
        val lifetimePlays = maxOf(events.size, sumPlays, todayPlays, monthPlays)

        val playedTracks = all.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
        val topArtists = playedTracks
            .filter { it.artist.isNotBlank() && !it.artist.equals("Unknown Artist", true) }
            .groupBy { it.artist }
            .map { (artist, list) ->
                ArtistPlayStat(
                    artist = artist,
                    playCount = list.sumOf { it.playCount },
                    trackCount = list.size,
                )
            }
            .sortedByDescending { it.playCount }
            .take(8)

        val estimatedMinutes = playedTracks.sumOf { t ->
            val dur = if (t.durationMs > 0L) t.durationMs else 180_000L
            (dur * t.playCount) / 60_000L
        }

        _insights.value = ListeningInsights(
            totalPlays = lifetimePlays,
            todayPlays = todayPlays,
            monthPlays = monthPlays,
            lifetimePlays = lifetimePlays,
            totalTracksPlayed = playedTracks.size,
            estimatedMinutes = estimatedMinutes,
            topTrack = playedTracks.firstOrNull(),
            topTracks = playedTracks.take(10),
            topArtists = topArtists,
        )
    }

    private fun StoredPlaylist.toSummary(): PlaylistSummary {
        val firstTrack = trackIds.firstOrNull()?.let { _tracksMap.value[it] }
        return PlaylistSummary(
            id = id,
            name = name,
            trackCount = trackIds.size,
            coverArtworkUri = coverArtworkUri ?: firstTrack?.artworkUri,
            primarySeed = firstTrack?.primarySeed ?: primarySeed,
            secondarySeed = firstTrack?.secondarySeed ?: secondarySeed,
            updatedAtEpochMs = updatedAtEpochMs,
        )
    }

    private fun StoredPrefs.toUserPreferences(): UserPreferences = UserPreferences(
        themeMode = ThemeMode.entries.firstOrNull { it.name == themeMode } ?: ThemeMode.DARK,
        dynamicGradients = dynamicGradients,
        incognitoMode = incognitoMode,
        preferIpv4Dns = preferIpv4Dns,
        audioQuality = AudioQuality.entries.firstOrNull { it.name == audioQuality } ?: AudioQuality.NORMAL,
        crossfadeSeconds = crossfadeSeconds.coerceIn(0, 12),
        sponsorBlockEnabled = sponsorBlockEnabled,
        autoplayEnabled = autoplayEnabled,
        lyricsFontScale = lyricsFontScale.coerceIn(0.75f, 1.6f),
        maxAudioCacheMb = maxAudioCacheMb.coerceIn(16, 512),
        onboardingCompleted = onboardingCompleted,
        preferredGenres = preferredGenres,
        recentSearches = recentSearches.take(5),
        lastAccountSyncEpochMs = lastAccountSyncEpochMs,
    )

    private inline fun <reified T> readJson(file: File, fallback: T): T {
        if (!file.isFile) return fallback
        return runCatching { json.decodeFromString<T>(file.readText()) }.getOrDefault(fallback)
    }

    private inline fun <reified T> saveAsync(file: File, value: T) {
        val text = runCatching { json.encodeToString(value) }.getOrNull() ?: return
        writeExecutor.execute {
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    fun flush() {
        runCatching { writeExecutor.submit {}.get() }
    }
}
