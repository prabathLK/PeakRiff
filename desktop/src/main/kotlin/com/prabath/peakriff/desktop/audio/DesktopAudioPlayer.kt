package com.prabath.peakriff.desktop.audio

import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.EqPresets
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.RepeatMode
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.SponsorSegment
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.SponsorBlockClient
import com.sedmelluq.discord.lavaplayer.filter.equalizer.EqualizerFactory
import com.sedmelluq.discord.lavaplayer.format.StandardAudioDataFormats
import com.sedmelluq.discord.lavaplayer.player.AudioLoadResultHandler
import com.sedmelluq.discord.lavaplayer.player.AudioPlayer
import com.sedmelluq.discord.lavaplayer.player.DefaultAudioPlayerManager
import com.sedmelluq.discord.lavaplayer.player.event.AudioEventAdapter
import com.sedmelluq.discord.lavaplayer.source.http.HttpAudioSourceManager
import com.sedmelluq.discord.lavaplayer.source.local.LocalAudioSourceManager
import com.sedmelluq.discord.lavaplayer.tools.FriendlyException
import com.sedmelluq.discord.lavaplayer.track.AudioPlaylist
import com.sedmelluq.discord.lavaplayer.track.AudioTrack
import com.sedmelluq.discord.lavaplayer.track.AudioTrackEndReason
import com.sedmelluq.discord.lavaplayer.track.playback.MutableAudioFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import com.prabath.peakriff.desktop.data.ErrorCategory
import kotlin.math.sqrt

data class PlaybackErrorEvent(
    val category: ErrorCategory,
    val title: String,
    val summary: String,
    val throwable: Throwable? = null,
    val contextNote: String = "",
)

class DesktopAudioPlayer(
    private val streamProxy: DesktopStreamProxy,
    private val streamResolver: MultiClientStreamResolver,
    private val catalogProvider: CatalogProvider,
    private val sponsorBlockClient: SponsorBlockClient,
    private val offlineFileProvider: (String) -> String?,
    private val qualityProvider: () -> AudioQuality,
    private val autoplayProvider: () -> Boolean,
    private val sponsorBlockProvider: () -> Boolean,
    private val crossfadeProvider: () -> Int,
    private val onRecordPlay: (Track) -> Unit,
    private val onPersistQueue: (List<Track>, Int, Long) -> Unit,
) {
    private val scopeExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + scopeExceptionHandler)

    private val playerManager = DefaultAudioPlayerManager().apply {
        configuration.outputFormat = StandardAudioDataFormats.COMMON_PCM_S16_LE
        configuration.isFilterHotSwapEnabled = true
        registerSourceManager(LocalAudioSourceManager())
        val httpManager = HttpAudioSourceManager().apply {
            configureRequests { cfg ->
                org.apache.http.client.config.RequestConfig.copy(cfg)
                    .setConnectTimeout(15_000)
                    .setSocketTimeout(25_000)
                    .setConnectionRequestTimeout(15_000)
                    .build()
            }
        }
        registerSourceManager(httpManager)
    }
    private val audioPlayer: AudioPlayer = playerManager.createPlayer()
    private val equalizerFactory = EqualizerFactory()

    private val _playbackState = MutableStateFlow(PlaybackSnapshot())
    val playbackState: StateFlow<PlaybackSnapshot> = _playbackState.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _activeStreamInfo = MutableStateFlow<ActiveStreamInfo?>(null)
    val activeStreamInfo: StateFlow<ActiveStreamInfo?> = _activeStreamInfo.asStateFlow()

    private val _audioFxState = MutableStateFlow(AudioFxState())
    val audioFxState: StateFlow<AudioFxState> = _audioFxState.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _volume = MutableStateFlow(0.85f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _errors = MutableSharedFlow<PlaybackErrorEvent>(extraBufferCapacity = 8)
    val errors: SharedFlow<PlaybackErrorEvent> = _errors.asSharedFlow()

    @Volatile private var sleepVolumeScale: Float = 1f
    @Volatile private var crossfadeVolumeScale: Float = 1f
    @Volatile private var smoothedEnergy: Float = 0f
    @Volatile private var currentSegments: List<SponsorSegment> = emptyList()
    @Volatile private var lastRecordedTrackId: String? = null

    private val loadGeneration = AtomicLong(0L)
    private val running = AtomicBoolean(true)
    private val lineRef = AtomicReference<SourceDataLine?>(null)
    private val radioSeededIds = LinkedHashSet<String>()

    private var sleepTimerJob: Job? = null
    private var sleepEndEpochMs: Long = 0L
    private var resolveJob: Job? = null
    private var radioJob: Job? = null
    private var prefetchJob: Job? = null
    private var sponsorJob: Job? = null
    private var tickerJob: Job? = null
    private var pumpThread: Thread? = null
    private var pendingPlayAfterRadio: Boolean = false
    private var pendingSeekMs: Long = 0L

    init {
        audioPlayer.addListener(object : AudioEventAdapter() {
            override fun onTrackStart(player: AudioPlayer, track: AudioTrack) {
                if (pendingSeekMs > 0L && track.isSeekable) {
                    val seekTarget = pendingSeekMs.coerceIn(0L, track.duration.coerceAtLeast(1L))
                    pendingSeekMs = 0L
                    runCatching { track.position = seekTarget }
                }
                val dur = track.duration.takeIf { it > 0L && it != Long.MAX_VALUE }
                _playbackState.update { snap ->
                    val cur = snap.currentTrack
                    val updatedTrack = if (cur != null && dur != null && cur.durationMs != dur) {
                        cur.copy(durationMs = dur)
                    } else {
                        cur
                    }
                    val updatedQueue = if (updatedTrack != null && snap.currentIndex in snap.queue.indices) {
                        snap.queue.toMutableList().apply { this[snap.currentIndex] = updatedTrack }
                    } else {
                        snap.queue
                    }
                    snap.copy(
                        currentTrack = updatedTrack,
                        queue = updatedQueue,
                        isPlaying = !player.isPaused,
                        isBuffering = false,
                    )
                }
                val current = _playbackState.value.currentTrack
                if (current != null && !player.isPaused) {
                    if (lastRecordedTrackId != current.id) {
                        lastRecordedTrackId = current.id
                        onRecordPlay(current)
                    }
                    fetchSponsorSegments(current)
                    prefetchNextTrack()
                    maybeEnqueueRadio(playWhenAppended = false)
                }
            }

            override fun onTrackEnd(player: AudioPlayer, track: AudioTrack, endReason: AudioTrackEndReason) {
                smoothedEnergy = 0f
                crossfadeVolumeScale = 1f
                if (endReason == AudioTrackEndReason.FINISHED) {
                    if (consumeSleepEndOfTrack()) {
                        _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                        return
                    }
                    handleTrackFinished()
                } else if (endReason == AudioTrackEndReason.LOAD_FAILED) {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                }
            }

            override fun onTrackException(player: AudioPlayer, track: AudioTrack, exception: FriendlyException) {
                val cur = _playbackState.value.currentTrack
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                val rootCause = cur?.id?.let(streamProxy::consumeLastError) ?: exception
                val name = cur?.title?.ifBlank { "Track" } ?: "Track"
                _errors.tryEmit(
                    PlaybackErrorEvent(
                        category = if (cur?.source == TrackSource.ONLINE) ErrorCategory.STREAM else ErrorCategory.PLAYBACK,
                        title = "Playback failed",
                        summary = "Couldn't play \"$name\"",
                        throwable = rootCause,
                        contextNote = "Track: $name (${cur?.source?.name ?: "UNKNOWN"})",
                    ),
                )
            }
        })

        startAudioPump()
        startPositionTicker()
    }

    fun sampleAudioEnergy(): Float = smoothedEnergy

    fun updateStreamInfo(info: ActiveStreamInfo) {
        val currentId = _playbackState.value.currentTrack?.id
        if (currentId == null || currentId == info.trackId) {
            _activeStreamInfo.value = info
        }
    }

    fun restoreSavedQueue(tracks: List<Track>, index: Int, positionMs: Long) {
        if (tracks.isEmpty()) return
        val safeIdx = index.coerceIn(0, tracks.lastIndex)
        _playbackState.value = PlaybackSnapshot(
            currentTrack = tracks[safeIdx],
            queue = tracks,
            currentIndex = safeIdx,
            isPlaying = false,
            isBuffering = false,
        )
        _playbackPositionMs.value = positionMs.coerceAtLeast(0L)
        pendingSeekMs = positionMs.coerceAtLeast(0L)
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        val target = tracks.getOrNull(startIndex)
        val mappedStart = target?.let { t -> playable.indexOfFirst { it.id == t.id } }?.takeIf { it >= 0 } ?: 0
        val finalQueue = if (shuffle && playable.size > 1) {
            val first = playable[mappedStart]
            listOf(first) + playable.filterIndexed { i, _ -> i != mappedStart }.shuffled()
        } else {
            playable
        }
        val finalIndex = if (shuffle) 0 else mappedStart
        radioSeededIds.clear()
        pendingPlayAfterRadio = false
        pendingSeekMs = 0L
        lastRecordedTrackId = null
        _playbackState.update {
            it.copy(
                currentTrack = finalQueue[finalIndex],
                queue = finalQueue,
                currentIndex = finalIndex,
                isPlaying = false,
                isBuffering = true,
                shuffleEnabled = shuffle,
            )
        }
        _playbackPositionMs.value = 0L
        loadAndPlayIndex(finalIndex)
        persistNow()
    }

    fun playTrackAt(index: Int) {
        val q = _playbackState.value.queue
        if (index !in q.indices) return
        pendingSeekMs = 0L
        lastRecordedTrackId = null
        _playbackState.update {
            it.copy(
                currentTrack = q[index],
                currentIndex = index,
                isBuffering = true,
            )
        }
        _playbackPositionMs.value = 0L
        loadAndPlayIndex(index)
        persistNow()
    }

    fun playNext(track: Track) = playTracksNext(listOf(track))

    fun playTracksNext(tracks: List<Track>) {
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) {
            playTracks(playable, 0, false)
            return
        }
        val insertAt = (snap.currentIndex + 1).coerceIn(0, snap.queue.size)
        val updated = snap.queue.toMutableList().apply { addAll(insertAt, playable) }
        _playbackState.update { it.copy(queue = updated) }
        persistNow()
    }

    fun addToQueue(track: Track) = addTracksToQueue(listOf(track))

    fun addTracksToQueue(tracks: List<Track>) {
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) {
            playTracks(playable, 0, false)
            return
        }
        _playbackState.update { it.copy(queue = it.queue + playable) }
        persistNow()
    }

    fun removeFromQueue(index: Int) {
        val snap = _playbackState.value
        if (index !in snap.queue.indices) return
        val updated = snap.queue.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            audioPlayer.stopTrack()
            _playbackState.value = PlaybackSnapshot(shuffleEnabled = snap.shuffleEnabled, repeatMode = snap.repeatMode)
            _playbackPositionMs.value = 0L
            _activeStreamInfo.value = null
            persistNow()
            return
        }
        val wasCurrent = index == snap.currentIndex
        val newIndex = when {
            index < snap.currentIndex -> snap.currentIndex - 1
            index == snap.currentIndex -> index.coerceAtMost(updated.lastIndex)
            else -> snap.currentIndex
        }
        _playbackState.update {
            it.copy(queue = updated, currentIndex = newIndex, currentTrack = updated[newIndex])
        }
        if (wasCurrent) {
            loadAndPlayIndex(newIndex)
        }
        persistNow()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val snap = _playbackState.value
        if (fromIndex == toIndex || fromIndex !in snap.queue.indices || toIndex !in snap.queue.indices) return
        val updated = snap.queue.toMutableList()
        val item = updated.removeAt(fromIndex)
        updated.add(toIndex, item)
        val newCurrent = when (snap.currentIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> snap.currentIndex - 1
            in toIndex until fromIndex -> snap.currentIndex + 1
            else -> snap.currentIndex
        }
        _playbackState.update { it.copy(queue = updated, currentIndex = newCurrent) }
        persistNow()
    }

    fun clearUpcoming() {
        val snap = _playbackState.value
        if (snap.currentIndex !in snap.queue.indices) return
        val trimmed = snap.queue.take(snap.currentIndex + 1)
        _playbackState.update { it.copy(queue = trimmed) }
        persistNow()
    }

    fun togglePlayPause() {
        val snap = _playbackState.value
        val current = snap.currentTrack ?: return
        if (audioPlayer.playingTrack == null) {
            pendingSeekMs = _playbackPositionMs.value
            _playbackState.update { it.copy(isBuffering = true) }
            loadAndPlayIndex(snap.currentIndex)
            return
        }
        val nextPaused = !audioPlayer.isPaused
        audioPlayer.isPaused = nextPaused
        _playbackState.update { it.copy(isPlaying = !nextPaused, isBuffering = false) }
        if (nextPaused) {
            smoothedEnergy = 0f
            persistNow()
        } else if (lastRecordedTrackId != current.id) {
            lastRecordedTrackId = current.id
            onRecordPlay(current)
        }
    }

    fun skipNext() {
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) return
        val nextIdx = snap.currentIndex + 1
        when {
            nextIdx in snap.queue.indices -> playTrackAt(nextIdx)
            snap.repeatMode == RepeatMode.ALL -> playTrackAt(0)
            autoplayProvider() && snap.currentTrack != null -> {
                _playbackState.update { it.copy(isBuffering = true) }
                maybeEnqueueRadio(playWhenAppended = true)
            }
            else -> playTrackAt(0)
        }
    }

    fun skipPrevious() {
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) return
        if (_playbackPositionMs.value > 3_500L) {
            seekTo(0L)
            return
        }
        val prevIdx = snap.currentIndex - 1
        when {
            prevIdx in snap.queue.indices -> playTrackAt(prevIdx)
            snap.repeatMode == RepeatMode.ALL -> playTrackAt(snap.queue.lastIndex)
            else -> seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _playbackPositionMs.value = clamped
        val playing = audioPlayer.playingTrack
        if (playing != null && playing.isSeekable) {
            val dur = playing.duration.takeIf { it > 0L && it != Long.MAX_VALUE }
            playing.position = if (dur != null) clamped.coerceIn(0L, dur) else clamped
            crossfadeVolumeScale = 1f
        } else {
            pendingSeekMs = clamped
        }
    }

    fun seekToFraction(fraction: Float) {
        val duration = _playbackState.value.currentTrack?.durationMs ?: return
        if (duration <= 0L) return
        seekTo((fraction.coerceIn(0f, 1f) * duration).toLong())
    }

    fun toggleShuffle() {
        val snap = _playbackState.value
        val nextShuffle = !snap.shuffleEnabled
        if (nextShuffle && snap.queue.size > 2 && snap.currentIndex in snap.queue.indices) {
            val before = snap.queue.take(snap.currentIndex + 1)
            val after = snap.queue.drop(snap.currentIndex + 1).shuffled()
            _playbackState.update { it.copy(shuffleEnabled = true, queue = before + after) }
        } else {
            _playbackState.update { it.copy(shuffleEnabled = nextShuffle) }
        }
    }

    fun cycleRepeatMode() {
        _playbackState.update { snap ->
            val next = when (snap.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            snap.copy(repeatMode = next)
        }
    }

    fun setVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _volume.value = clamped
        if (clamped > 0f && _isMuted.value) {
            _isMuted.value = false
        }
    }

    fun toggleMute() {
        _isMuted.update { !it }
    }

    fun refreshFavoriteFlags(favoriteIds: Set<String>) {
        _playbackState.update { state ->
            if (state.queue.isEmpty() && state.currentTrack == null) return@update state
            state.copy(
                currentTrack = state.currentTrack?.let { it.copy(isFavorite = it.id in favoriteIds) },
                queue = state.queue.map { it.copy(isFavorite = it.id in favoriteIds) },
            )
        }
    }

    // ---- Audio FX (10-band EQ + Bass Boost) ----

    fun setFxEnabled(enabled: Boolean) {
        _audioFxState.update { it.copy(enabled = enabled) }
        applyEqualizer()
    }

    fun applyEqPreset(presetId: String) {
        val preset = EqPresets.all.firstOrNull { it.id == presetId } ?: return
        _audioFxState.update {
            it.copy(enabled = true, activePresetId = preset.id, eqBandsDb = preset.bandsDb, vibe = AudioVibePreset.NORMAL)
        }
        applyEqualizer()
    }

    fun setEqBandDb(index: Int, db: Float) {
        _audioFxState.update { state ->
            val bands = state.eqBandsDb.toMutableList()
            if (index in bands.indices) bands[index] = db.coerceIn(-12f, 12f)
            state.copy(enabled = true, activePresetId = "custom", eqBandsDb = bands)
        }
        applyEqualizer()
    }

    fun setBassBoost(fraction: Float) {
        _audioFxState.update { it.copy(enabled = true, bassBoost = fraction.coerceIn(0f, 1f)) }
        applyEqualizer()
    }

    fun applyVibe(vibe: AudioVibePreset) {
        val bands = when (vibe) {
            AudioVibePreset.NORMAL -> EqPresets.all.first().bandsDb
            AudioVibePreset.SLOWED_REVERB -> listOf(4.0f, 3.2f, 2.0f, 0.5f, -0.5f, -1.0f, -1.5f, -1.0f, 0.5f, 1.0f)
            AudioVibePreset.NIGHTCORE -> listOf(1.5f, 1.0f, 0.5f, 1.5f, 2.5f, 3.0f, 3.5f, 4.0f, 3.5f, 2.5f)
            AudioVibePreset.VOCAL -> EqPresets.all.first { it.id == "vocal" }.bandsDb
        }
        _audioFxState.update {
            it.copy(
                enabled = vibe != AudioVibePreset.NORMAL,
                vibe = vibe,
                activePresetId = if (vibe == AudioVibePreset.NORMAL) "flat" else "custom",
                eqBandsDb = bands,
            )
        }
        applyEqualizer()
    }

    fun resetFx() {
        _audioFxState.value = AudioFxState()
        applyEqualizer()
    }

    private fun applyEqualizer() {
        val fx = _audioFxState.value
        if (!fx.enabled) {
            audioPlayer.setFilterFactory(null)
            return
        }
        // Map 10 PeakRiff bands (31..16kHz) onto 15 Lavaplayer EQ bands (25..16kHz)
        val bandMap = intArrayOf(0, 0, 1, 2, 2, 3, 4, 4, 5, 6, 6, 7, 8, 9, 9)
        for (lavaBand in 0 until 15) {
            val peakBand = bandMap[lavaBand]
            val db = fx.eqBandsDb.getOrElse(peakBand) { 0f }
            val bassExtra = if (lavaBand <= 3) fx.bassBoost * (1f - lavaBand * 0.22f) * 6f else 0f
            val totalDb = (db + bassExtra).coerceIn(-12f, 12f)
            // Lavaplayer gain range: -0.25f (mute) to +1.0f (boost), 0.0f = neutral
            val gain = if (totalDb >= 0f) {
                (totalDb / 12f) * 0.45f
            } else {
                (totalDb / 12f) * 0.22f
            }
            equalizerFactory.setGain(lavaBand, gain.coerceIn(-0.25f, 0.65f))
        }
        audioPlayer.setFilterFactory(equalizerFactory)
    }

    // ---- Smart Sleep Timer (up to 12h 59m + End of Track + 15s fade-out) ----

    fun startSleepTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 779)
        sleepTimerJob?.cancel()
        val durationMs = clamped * 60_000L
        sleepEndEpochMs = System.currentTimeMillis() + durationMs
        sleepVolumeScale = 1f
        _sleepTimerState.value = SleepTimerState(isActive = true, remainingMs = durationMs, stopAtEndOfTrack = false)
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = (sleepEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _sleepTimerState.value = SleepTimerState(isActive = remaining > 0L, remainingMs = remaining, stopAtEndOfTrack = false)
                when {
                    remaining in 1L..SLEEP_FADE_WINDOW_MS -> {
                        sleepVolumeScale = (remaining.toFloat() / SLEEP_FADE_WINDOW_MS.toFloat()).coerceIn(0f, 1f)
                        delay(200L)
                    }
                    remaining == 0L -> {
                        sleepVolumeScale = 0f
                        audioPlayer.isPaused = true
                        _playbackState.update { it.copy(isPlaying = false) }
                        delay(150L)
                        sleepVolumeScale = 1f
                        persistNow()
                        return@launch
                    }
                    else -> delay(1_000L)
                }
            }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        sleepVolumeScale = 1f
        _sleepTimerState.value = SleepTimerState(isActive = true, remainingMs = 0L, stopAtEndOfTrack = true)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepVolumeScale = 1f
        _sleepTimerState.value = SleepTimerState()
    }

    private fun consumeSleepEndOfTrack(): Boolean {
        val cur = _sleepTimerState.value
        if (cur.isActive && cur.stopAtEndOfTrack) {
            _sleepTimerState.value = SleepTimerState()
            sleepVolumeScale = 1f
            return true
        }
        return false
    }

    // ---- Internal Loading, Radio, SponsorBlock, Pump ----

    private fun loadAndPlayIndex(index: Int, retryAttempt: Int = 0) {
        val track = _playbackState.value.queue.getOrNull(index) ?: return
        val gen = loadGeneration.incrementAndGet()
        resolveJob?.cancel()
        prefetchJob?.cancel()
        sponsorJob?.cancel()
        currentSegments = emptyList()
        crossfadeVolumeScale = 1f
        streamProxy.clearTrackLock(track.id)

        val offlinePath = offlineFileProvider(track.id)?.takeIf { File(it).isFile }
        if (offlinePath != null) {
            _activeStreamInfo.value = localFileStreamInfo(track.id, File(offlinePath), "Offline File")
            dispatchLoadToLavaplayer(track, index, offlinePath, gen, retryAttempt)
            return
        }
        if (track.source == TrackSource.LOCAL || track.source == TrackSource.OFFLINE_DOWNLOAD) {
            val path = track.contentUri?.removePrefix("file://").orEmpty()
            val file = File(path)
            if (!file.isFile) {
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                _errors.tryEmit(
                    PlaybackErrorEvent(
                        category = ErrorCategory.LIBRARY,
                        title = "Local audio file missing",
                        summary = "File not found: ${track.title}",
                        throwable = java.io.FileNotFoundException("Missing local file for ${track.title}"),
                        contextNote = "Track: ${track.title}",
                    ),
                )
                return
            }
            _activeStreamInfo.value = localFileStreamInfo(track.id, file, "Local PC")
            dispatchLoadToLavaplayer(track, index, file.absolutePath, gen, retryAttempt)
            return
        }

        val quality = qualityProvider()
        val proxyUrl = streamProxy.buildStreamUrl(track.id, quality)
        if (proxyUrl == null) {
            _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            _errors.tryEmit(
                PlaybackErrorEvent(
                    category = ErrorCategory.SYSTEM,
                    title = "Stream proxy offline",
                    summary = "Local audio proxy is not running",
                    contextNote = "Track: ${track.title}",
                ),
            )
            return
        }

        if (retryAttempt == 0 && streamProxy.hasCachedTrack(track.id, quality)) {
            _activeStreamInfo.value = null
            dispatchLoadToLavaplayer(track, index, proxyUrl, gen, retryAttempt)
            return
        }

        // Pre-resolve the stream descriptor on Dispatchers.IO BEFORE opening the localhost HTTP stream
        // so Lavaplayer never hits a socket read timeout waiting while fallback profiles are tried.
        _activeStreamInfo.value = null
        _playbackState.update { it.copy(isBuffering = true) }
        resolveJob = scope.launch(Dispatchers.IO) {
            try {
                kotlinx.coroutines.withTimeout(18_000L) {
                    if (retryAttempt > 0) {
                        streamResolver.resolveMatching(track.id, quality, forceFresh = true)
                            ?: streamResolver.resolve(track.id, quality)
                    } else {
                        streamResolver.resolve(track.id, quality)
                    }
                }
                if (loadGeneration.get() != gen) return@launch
                dispatchLoadToLavaplayer(track, index, proxyUrl, gen, retryAttempt)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (loadGeneration.get() != gen) return@launch
                if (retryAttempt < 1 && isTransientNetworkError(t)) {
                    delay(450L)
                    if (loadGeneration.get() == gen) {
                        loadAndPlayIndex(index, retryAttempt + 1)
                    }
                    return@launch
                }
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                _errors.tryEmit(
                    PlaybackErrorEvent(
                        category = ErrorCategory.STREAM,
                        title = "Stream resolution failed",
                        summary = "Couldn't load \"${track.title}\"",
                        throwable = t,
                        contextNote = "Track: ${track.title}",
                    ),
                )
            }
        }
    }

    private fun isTransientNetworkError(t: Throwable?): Boolean {
        val chain = generateSequence(t) { it.cause }.take(6).toList()
        return chain.any {
            it is java.net.SocketTimeoutException ||
                it is java.net.SocketException ||
                it is java.net.ConnectException ||
                it is kotlinx.coroutines.TimeoutCancellationException
        }
    }

    private fun dispatchLoadToLavaplayer(
        track: Track,
        index: Int,
        identifier: String,
        gen: Long,
        retryAttempt: Int,
    ) {
        audioPlayer.isPaused = false
        playerManager.loadItemOrdered(
            this,
            identifier,
            object : AudioLoadResultHandler {
                override fun trackLoaded(loadedTrack: AudioTrack) {
                    if (loadGeneration.get() != gen) return
                    audioPlayer.isPaused = false
                    audioPlayer.startTrack(loadedTrack, false)
                }

                override fun playlistLoaded(playlist: AudioPlaylist) {
                    if (loadGeneration.get() != gen) return
                    val first = playlist.selectedTrack ?: playlist.tracks.firstOrNull() ?: return
                    audioPlayer.isPaused = false
                    audioPlayer.startTrack(first, false)
                }

                override fun noMatches() {
                    if (loadGeneration.get() != gen) return
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    val proxyErr = streamProxy.consumeLastError(track.id)
                    _errors.tryEmit(
                        PlaybackErrorEvent(
                            category = if (proxyErr != null) ErrorCategory.STREAM else ErrorCategory.PLAYBACK,
                            title = if (proxyErr != null) "Stream load failed" else "Unsupported audio format",
                            summary = if (proxyErr != null) "Couldn't load \"${track.title}\"" else "Unsupported audio format: ${track.title}",
                            throwable = proxyErr ?: IllegalStateException("Decoder found no playable audio stream (${track.mimeType.ifBlank { "unknown format" }})"),
                            contextNote = "Track: ${track.title} · Format: ${track.formatLabel}",
                        ),
                    )
                }

                override fun loadFailed(exception: FriendlyException) {
                    if (loadGeneration.get() != gen) return
                    val proxyErr = streamProxy.consumeLastError(track.id)
                    val root = proxyErr ?: exception
                    if (retryAttempt < 1 && track.source == TrackSource.ONLINE && isTransientNetworkError(root)) {
                        scope.launch {
                            delay(450L)
                            if (loadGeneration.get() == gen) {
                                loadAndPlayIndex(index, retryAttempt + 1)
                            }
                        }
                        return
                    }
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                    _errors.tryEmit(
                        PlaybackErrorEvent(
                            category = if (proxyErr != null) ErrorCategory.STREAM else ErrorCategory.PLAYBACK,
                            title = "Playback error",
                            summary = "Couldn't play \"${track.title}\"",
                            throwable = root,
                            contextNote = "Track: ${track.title} · Severity: ${exception.severity}",
                        ),
                    )
                }
            },
        )
    }

    private fun handleTrackFinished() {
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) return
        when (snap.repeatMode) {
            RepeatMode.ONE -> playTrackAt(snap.currentIndex)
            RepeatMode.ALL -> {
                val next = (snap.currentIndex + 1) % snap.queue.size
                playTrackAt(next)
            }
            RepeatMode.OFF -> {
                val next = snap.currentIndex + 1
                if (next in snap.queue.indices) {
                    playTrackAt(next)
                } else if (autoplayProvider() && snap.currentTrack != null) {
                    _playbackState.update { it.copy(isBuffering = true) }
                    maybeEnqueueRadio(playWhenAppended = true)
                } else {
                    _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                }
            }
        }
    }

    private fun maybeEnqueueRadio(playWhenAppended: Boolean) {
        if (!autoplayProvider()) return
        val snap = _playbackState.value
        if (snap.queue.isEmpty()) return
        if (!playWhenAppended && snap.repeatMode != RepeatMode.OFF) return
        val remaining = snap.queue.lastIndex - snap.currentIndex
        if (!playWhenAppended && remaining > RADIO_PREFETCH_THRESHOLD) return
        if (radioJob?.isActive == true) {
            if (playWhenAppended) pendingPlayAfterRadio = true
            return
        }
        val seed = snap.queue.lastOrNull { it.source == TrackSource.ONLINE } ?: snap.currentTrack ?: return
        if (!playWhenAppended && seed.id in radioSeededIds) return
        radioSeededIds.add(seed.id)
        while (radioSeededIds.size > 24) {
            val oldest = radioSeededIds.firstOrNull() ?: break
            radioSeededIds.remove(oldest)
        }

        radioJob = scope.launch(Dispatchers.IO) {
            val related = runCatching { catalogProvider.fetchRelatedTracks(seed, limit = 14) }
                .getOrDefault(emptyList())
            val shouldPlay = playWhenAppended || pendingPlayAfterRadio
            pendingPlayAfterRadio = false
            if (related.isEmpty()) {
                radioSeededIds.remove(seed.id)
                if (shouldPlay) _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                return@launch
            }
            val currentSnap = _playbackState.value
            val existingIds = currentSnap.queue.mapTo(HashSet()) { it.id }
            val existingSigs = currentSnap.queue.mapTo(HashSet()) {
                "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}"
            }
            val batch = related.filter { cand ->
                val sig = "${cand.title.lowercase().trim()}|${cand.artist.lowercase().trim()}"
                cand.id !in existingIds && !cand.contentUri.isNullOrBlank() && existingSigs.add(sig)
            }.take(RADIO_BATCH_SIZE)

            if (batch.isEmpty()) {
                radioSeededIds.remove(seed.id)
                if (shouldPlay) _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
                return@launch
            }
            val insertStart = currentSnap.queue.size
            _playbackState.update { it.copy(queue = it.queue + batch) }
            prefetchNextTrack()
            if (shouldPlay) {
                playTrackAt(insertStart)
            } else {
                persistNow()
            }
        }
    }

    private fun prefetchNextTrack() {
        prefetchJob?.cancel()
        val snap = _playbackState.value
        val nextTrack = snap.queue.getOrNull(snap.currentIndex + 1) ?: return
        if (nextTrack.source != TrackSource.ONLINE) return
        prefetchJob = scope.launch(Dispatchers.IO) {
            delay(1_200L)
            if (offlineFileProvider(nextTrack.id) == null) {
                streamResolver.prefetch(nextTrack.id, qualityProvider())
            }
        }
    }

    private fun fetchSponsorSegments(track: Track) {
        sponsorJob?.cancel()
        if (!sponsorBlockProvider() || track.source != TrackSource.ONLINE) {
            currentSegments = emptyList()
            return
        }
        sponsorJob = scope.launch(Dispatchers.IO) {
            currentSegments = sponsorBlockClient.getSegments(track.id)
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val track = audioPlayer.playingTrack
                if (track != null && !audioPlayer.isPaused) {
                    val pos = track.position.coerceAtLeast(0L)
                    _playbackPositionMs.value = pos

                    if (sponsorBlockProvider() && currentSegments.isNotEmpty() && track.isSeekable) {
                        val hit = currentSegments.firstOrNull { pos in it.startMs until (it.endMs - 400L) }
                        if (hit != null) {
                            runCatching { track.position = hit.endMs }
                        }
                    }

                    val cfSec = crossfadeProvider().coerceIn(0, 12)
                    val dur = track.duration
                    if (cfSec > 0 && dur > 0L && dur != Long.MAX_VALUE) {
                        val fadeMs = (cfSec * 500L).coerceIn(400L, 6_000L)
                        val snap = _playbackState.value
                        val hasNext = snap.currentIndex < snap.queue.lastIndex || snap.repeatMode == RepeatMode.ALL
                        if (hasNext && dur > fadeMs * 3) {
                            val rem = dur - pos
                            crossfadeVolumeScale = if (rem in 1..fadeMs) {
                                (rem.toFloat() / fadeMs.toFloat()).coerceIn(0.10f, 1f)
                            } else {
                                1f
                            }
                        } else {
                            crossfadeVolumeScale = 1f
                        }
                    } else {
                        crossfadeVolumeScale = 1f
                    }
                }
                delay(50L)
            }
        }
    }

    private fun startAudioPump() {
        val thread = Thread({
            val fmt = StandardAudioDataFormats.COMMON_PCM_S16_LE
            val audioFormat = AudioFormat(fmt.sampleRate.toFloat(), 16, fmt.channelCount, true, false)
            val info = DataLine.Info(SourceDataLine::class.java, audioFormat)
            val line = try {
                (AudioSystem.getLine(info) as SourceDataLine).apply {
                    open(audioFormat, fmt.maximumChunkSize() * 5)
                    start()
                }
            } catch (e: Throwable) {
                _errors.tryEmit(
                    PlaybackErrorEvent(
                        category = ErrorCategory.PLAYBACK,
                        title = "Audio output unavailable",
                        summary = "Could not open system audio device",
                        throwable = e,
                        contextNote = "PCM ${fmt.sampleRate} Hz · ${fmt.channelCount}ch 16-bit LE",
                    ),
                )
                return@Thread
            }
            lineRef.set(line)

            val frame = MutableAudioFrame()
            val rawBuf = ByteBuffer.allocate(fmt.maximumChunkSize())
            frame.setBuffer(rawBuf)
            val scaled = ByteArray(fmt.maximumChunkSize())

            try {
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    rawBuf.clear()
                    if (!audioPlayer.isPaused && audioPlayer.provide(frame)) {
                        val len = frame.dataLength.coerceAtMost(scaled.size)
                        val bytes = rawBuf.array()
                        val gain = if (_isMuted.value) {
                            0f
                        } else {
                            (_volume.value * sleepVolumeScale * crossfadeVolumeScale).coerceIn(0f, 1f)
                        }
                        var sumSq = 0.0
                        var sampleCount = 0
                        var i = 0
                        while (i + 1 < len) {
                            val lo = bytes[i].toInt() and 0xFF
                            val hi = bytes[i + 1].toInt()
                            val sample = (hi shl 8) or lo
                            val norm = sample / 32768.0
                            sumSq += norm * norm
                            sampleCount++
                            val adj = (sample * gain).toInt().coerceIn(-32768, 32767)
                            scaled[i] = (adj and 0xFF).toByte()
                            scaled[i + 1] = ((adj ushr 8) and 0xFF).toByte()
                            i += 2
                        }
                        if (sampleCount > 0) {
                            val rms = sqrt(sumSq / sampleCount).toFloat()
                            val targetEnergy = (rms * 3.2f).coerceIn(0f, 1f)
                            smoothedEnergy = smoothedEnergy * 0.65f + targetEnergy * 0.35f
                        }
                        line.write(scaled, 0, len)
                    } else {
                        smoothedEnergy *= 0.80f
                        if (smoothedEnergy < 0.01f) smoothedEnergy = 0f
                        Thread.sleep(10L)
                    }
                }
            } catch (_: InterruptedException) {
                // Normal shutdown
            } finally {
                runCatching {
                    line.stop()
                    line.flush()
                    line.close()
                }
                lineRef.set(null)
            }
        }, "PeakRiff-AudioPump").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
        }
        pumpThread = thread
        thread.start()
    }

    private fun persistNow() {
        val snap = _playbackState.value
        onPersistQueue(snap.queue, snap.currentIndex.coerceAtLeast(0), _playbackPositionMs.value)
    }

    fun release() {
        persistNow()
        running.set(false)
        sleepTimerJob?.cancel()
        radioJob?.cancel()
        prefetchJob?.cancel()
        sponsorJob?.cancel()
        tickerJob?.cancel()
        runCatching { audioPlayer.destroy() }
        runCatching { playerManager.shutdown() }
        pumpThread?.interrupt()
        scope.cancel()
    }

    private companion object {
        const val SLEEP_FADE_WINDOW_MS = 15_000L
        const val RADIO_PREFETCH_THRESHOLD = 2
        const val RADIO_BATCH_SIZE = 7
    }
}
