package com.prabath.peakriff.core.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.prabath.peakriff.core.common.ApplicationScope
import com.prabath.peakriff.core.common.MainDispatcher
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.model.ActiveStreamInfo
import com.prabath.peakriff.core.model.AudioFxState
import com.prabath.peakriff.core.model.AudioVibePreset
import com.prabath.peakriff.core.model.PlaybackSnapshot
import com.prabath.peakriff.core.model.RepeatMode
import com.prabath.peakriff.core.model.SleepTimerState
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

interface PlaybackController {
    val playbackState: StateFlow<PlaybackSnapshot>
    val playbackPositionMs: StateFlow<Long>
    val playbackErrors: SharedFlow<PlaybackFailure>
    val activeStreamInfo: StateFlow<ActiveStreamInfo?>
    val audioFxState: StateFlow<AudioFxState>
    val sleepTimerState: StateFlow<SleepTimerState>

    fun sampleAudioEnergy(): Float

    fun connect()
    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false)
    fun playTrackAt(index: Int)
    fun playNext(track: Track)
    fun playTracksNext(tracks: List<Track>)
    fun addToQueue(track: Track)
    fun addTracksToQueue(tracks: List<Track>)
    fun removeFromQueue(index: Int)
    fun moveQueueItem(fromIndex: Int, toIndex: Int)
    fun clearUpcoming()
    fun clearQueue()
    fun togglePlayPause()
    fun skipNext()
    fun skipPrevious()
    fun seekTo(positionMs: Long)
    fun seekToFraction(fraction: Float)
    fun toggleShuffle()
    fun cycleRepeatMode()

    fun setFxEnabled(enabled: Boolean)
    fun setEqBandDb(index: Int, db: Float)
    fun applyEqPreset(presetId: String)
    fun setBassBoost(fraction: Float)
    fun setReverbPreset(preset: Int)
    fun setSpeed(speed: Float)
    fun setPitch(pitch: Float)
    fun applyVibe(vibe: AudioVibePreset)
    fun resetFx()

    fun startSleepTimerMinutes(minutes: Int)
    fun startSleepTimerEndOfTrack()
    fun cancelSleepTimer()
}

@Singleton
class Media3PlaybackController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val musicRepository: MusicRepository,
    private val audioFxController: AudioFxController,
    private val sleepTimerController: SleepTimerController,
    private val streamResolver: MultiClientStreamResolver,
    private val playbackErrorBus: PlaybackErrorBus,
    private val audioEnergyMeter: AudioEnergyMeter,
    private val activeStreamInfoStore: ActiveStreamInfoStore,
    @param:ApplicationScope private val appScope: CoroutineScope,
    @param:MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : PlaybackController {

    private val _playbackState = MutableStateFlow(PlaybackSnapshot())
    override val playbackState: StateFlow<PlaybackSnapshot> = _playbackState.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    override val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    override val playbackErrors: SharedFlow<PlaybackFailure> = playbackErrorBus.errors
    override val activeStreamInfo: StateFlow<ActiveStreamInfo?> = activeStreamInfoStore.current

    override val audioFxState: StateFlow<AudioFxState> = audioFxController.state
    override val sleepTimerState: StateFlow<SleepTimerState> = sleepTimerController.state

    override fun sampleAudioEnergy(): Float = audioEnergyMeter.sample()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()
    private var tickerJob: Job? = null
    private var favoriteIds: Set<String> = emptySet()
    private var restoredOnce: Boolean = false

    init {
        appScope.launch {
            musicRepository.observeFavorites()
                .map { list -> list.mapTo(HashSet(list.size)) { it.id } }
                .collect { ids ->
                    favoriteIds = ids
                    refreshFavoriteFlags()
                }
        }
    }

    override fun connect() {
        appScope.launch(mainDispatcher) {
            if (controller != null || controllerFuture != null) return@launch
            val token = SessionToken(context, ComponentName(context, PeakRiffPlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    val built = runCatching { future.get() }.getOrNull() ?: run {
                        controllerFuture = null
                        return@addListener
                    }
                    controller = built
                    built.addListener(controllerListener)
                    val actions = pendingActions.toList()
                    pendingActions.clear()
                    actions.forEach { it(built) }
                    if (built.mediaItemCount > 0) {
                        syncFromController(built)
                        if (built.isPlaying) startTicker()
                    } else if (!restoredOnce) {
                        restoredOnce = true
                        restoreSavedQueue(built)
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }
    }

    private fun restoreSavedQueue(ctrl: MediaController) {
        appScope.launch {
            val saved = musicRepository.restoreQueue()
            if (saved.tracks.isEmpty()) return@launch
            appScope.launch(mainDispatcher) {
                if (ctrl.mediaItemCount > 0) return@launch
                val items = saved.tracks.map(MediaItemMapper::toMediaItem)
                val index = saved.currentIndex.coerceIn(0, items.lastIndex)
                val duration = saved.tracks[index].durationMs
                val pos = if (duration > 0L) saved.positionMs.coerceIn(0L, duration) else 0L
                ctrl.setMediaItems(items, index, pos)
                ctrl.prepare()
                ctrl.pause()
                syncFromController(ctrl)
            }
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        appScope.launch(mainDispatcher) {
            val active = controller
            if (active != null) {
                action(active)
            } else {
                pendingActions.add(action)
                connect()
            }
        }
    }

    override fun playTracks(tracks: List<Track>, startIndex: Int, shuffle: Boolean) {
        if (tracks.isEmpty()) return
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        val targetTrack = tracks.getOrNull(startIndex)
        val mappedStart = targetTrack?.let { t -> playable.indexOfFirst { it.id == t.id } }
            ?.takeIf { it >= 0 } ?: 0
        val resolvedStart = if (shuffle && playable.size > 1) playable.indices.random() else mappedStart

        withController { ctrl ->
            playable.getOrNull(resolvedStart)?.id?.let(streamResolver::clearFailures)
            val items = playable.map(MediaItemMapper::toMediaItem)
            ctrl.shuffleModeEnabled = shuffle
            ctrl.setMediaItems(items, resolvedStart, 0L)
            ctrl.prepare()
            ctrl.play()
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun playTrackAt(index: Int) {
        withController { ctrl ->
            if (index !in 0 until ctrl.mediaItemCount) return@withController
            ctrl.getMediaItemAt(index).mediaId.takeIf { it.isNotBlank() }?.let(streamResolver::clearFailures)
            ctrl.seekToDefaultPosition(index)
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playerError != null) {
                ctrl.prepare()
            }
            ctrl.play()
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun playNext(track: Track) {
        if (track.source == TrackSource.PREVIEW || track.contentUri.isNullOrBlank()) return
        withController { ctrl ->
            val item = MediaItemMapper.toMediaItem(track)
            if (ctrl.mediaItemCount == 0) {
                ctrl.setMediaItem(item)
                ctrl.prepare()
                ctrl.play()
            } else {
                val insertAt = (ctrl.currentMediaItemIndex + 1).coerceIn(0, ctrl.mediaItemCount)
                ctrl.addMediaItem(insertAt, item)
            }
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun playTracksNext(tracks: List<Track>) {
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        withController { ctrl ->
            val items = playable.map(MediaItemMapper::toMediaItem)
            if (ctrl.mediaItemCount == 0) {
                ctrl.setMediaItems(items, 0, 0L)
                ctrl.prepare()
                ctrl.play()
            } else {
                val insertAt = (ctrl.currentMediaItemIndex + 1).coerceIn(0, ctrl.mediaItemCount)
                ctrl.addMediaItems(insertAt, items)
            }
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun addToQueue(track: Track) {
        if (track.source == TrackSource.PREVIEW || track.contentUri.isNullOrBlank()) return
        withController { ctrl ->
            val item = MediaItemMapper.toMediaItem(track)
            if (ctrl.mediaItemCount == 0) {
                ctrl.setMediaItem(item)
                ctrl.prepare()
                ctrl.play()
            } else {
                ctrl.addMediaItem(item)
            }
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun addTracksToQueue(tracks: List<Track>) {
        val playable = tracks.filter { it.source != TrackSource.PREVIEW && !it.contentUri.isNullOrBlank() }
        if (playable.isEmpty()) return
        withController { ctrl ->
            val items = playable.map(MediaItemMapper::toMediaItem)
            if (ctrl.mediaItemCount == 0) {
                ctrl.setMediaItems(items, 0, 0L)
                ctrl.prepare()
                ctrl.play()
            } else {
                ctrl.addMediaItems(items)
            }
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun removeFromQueue(index: Int) {
        withController { ctrl ->
            if (index !in 0 until ctrl.mediaItemCount) return@withController
            ctrl.removeMediaItem(index)
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        withController { ctrl ->
            if (fromIndex !in 0 until ctrl.mediaItemCount || toIndex !in 0 until ctrl.mediaItemCount) {
                return@withController
            }
            ctrl.moveMediaItem(fromIndex, toIndex)
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun clearUpcoming() {
        withController { ctrl ->
            val currentIdx = ctrl.currentMediaItemIndex
            if (currentIdx !in 0 until ctrl.mediaItemCount) return@withController
            val afterStart = currentIdx + 1
            if (afterStart < ctrl.mediaItemCount) {
                ctrl.removeMediaItems(afterStart, ctrl.mediaItemCount)
            }
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
    }

    override fun clearQueue() {
        withController { ctrl ->
            ctrl.stop()
            ctrl.clearMediaItems()
            syncFromController(ctrl)
            persistQueue(ctrl)
        }
        _playbackState.value = PlaybackSnapshot()
        _playbackPositionMs.value = 0L
    }

    override fun togglePlayPause() {
        withController { ctrl ->
            if (ctrl.mediaItemCount == 0) return@withController
            if (ctrl.isPlaying) {
                ctrl.pause()
            } else {
                if (ctrl.playbackState == Player.STATE_ENDED) ctrl.seekTo(0, 0L)
                if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playerError != null) {
                    val hadError = ctrl.playerError != null
                    ctrl.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
                        streamResolver.clearFailures(id)
                        if (hadError) streamResolver.invalidateForRefresh(id)
                    }
                    ctrl.prepare()
                }
                ctrl.play()
            }
            syncFromController(ctrl)
        }
    }

    override fun skipNext() {
        withController { ctrl ->
            if (ctrl.mediaItemCount == 0) return@withController
            if (ctrl.hasNextMediaItem()) {
                ctrl.seekToNextMediaItem()
                if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playerError != null) {
                    ctrl.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let(streamResolver::clearFailures)
                    ctrl.prepare()
                }
                ctrl.play()
            } else {
                ctrl.seekToNext()
            }
            syncFromController(ctrl)
        }
    }

    override fun skipPrevious() {
        withController { ctrl ->
            if (ctrl.mediaItemCount == 0) return@withController
            if (ctrl.currentPosition > 3_500L) {
                ctrl.seekTo(0L)
            } else if (ctrl.hasPreviousMediaItem()) {
                ctrl.seekToPreviousMediaItem()
            } else {
                ctrl.seekTo(ctrl.mediaItemCount - 1, 0L)
            }
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playerError != null) {
                ctrl.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let(streamResolver::clearFailures)
                ctrl.prepare()
            }
            syncFromController(ctrl)
        }
    }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _playbackPositionMs.value = clamped
        withController { ctrl -> ctrl.seekTo(clamped) }
    }

    override fun seekToFraction(fraction: Float) {
        val duration = _playbackState.value.currentTrack?.durationMs ?: return
        if (duration <= 0L) return
        seekTo((fraction.coerceIn(0f, 1f) * duration).toLong())
    }

    override fun toggleShuffle() {
        withController { ctrl ->
            ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
            syncFromController(ctrl)
        }
    }

    override fun cycleRepeatMode() {
        withController { ctrl ->
            ctrl.repeatMode = when (ctrl.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncFromController(ctrl)
        }
    }

    override fun setFxEnabled(enabled: Boolean) = audioFxController.setEnabled(enabled)
    override fun setEqBandDb(index: Int, db: Float) = audioFxController.setBandDb(index, db)
    override fun applyEqPreset(presetId: String) = audioFxController.applyEqPreset(presetId)
    override fun setBassBoost(fraction: Float) = audioFxController.setBassBoost(fraction)
    override fun setReverbPreset(preset: Int) = audioFxController.setReverbPreset(preset)
    override fun setSpeed(speed: Float) = audioFxController.setSpeed(speed)
    override fun setPitch(pitch: Float) = audioFxController.setPitch(pitch)
    override fun applyVibe(vibe: AudioVibePreset) = audioFxController.applyVibe(vibe)
    override fun resetFx() = audioFxController.reset()

    override fun startSleepTimerMinutes(minutes: Int) = sleepTimerController.startMinutes(minutes)
    override fun startSleepTimerEndOfTrack() = sleepTimerController.startEndOfTrack()
    override fun cancelSleepTimer() = sleepTimerController.cancel()

    private fun refreshFavoriteFlags() {
        val activeFavs = favoriteIds
        _playbackState.update { state ->
            if (state.queue.isEmpty() && state.currentTrack == null) return@update state
            state.copy(
                currentTrack = state.currentTrack?.let { it.copy(isFavorite = it.id in activeFavs) },
                queue = state.queue.map { it.copy(isFavorite = it.id in activeFavs) },
            )
        }
    }

    private val controllerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val ctrl = controller ?: return
            if (
                events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                )
            ) {
                syncFromController(ctrl)
            }
            if (events.contains(Player.EVENT_POSITION_DISCONTINUITY)) {
                _playbackPositionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
            }
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                if (ctrl.isPlaying) {
                    startTicker()
                } else {
                    stopTicker()
                    persistQueue(ctrl)
                }
            }
        }
    }

    private fun syncFromController(ctrl: MediaController) {
        val count = ctrl.mediaItemCount
        if (count == 0) {
            _playbackState.value = PlaybackSnapshot(
                shuffleEnabled = ctrl.shuffleModeEnabled,
                repeatMode = ctrl.repeatMode.toDomainRepeatMode(),
            )
            _playbackPositionMs.value = 0L
            return
        }
        val queue = List(count) { i ->
            MediaItemMapper.fromMediaItem(ctrl.getMediaItemAt(i), favoriteIds)
        }
        val index = ctrl.currentMediaItemIndex.coerceIn(0, queue.lastIndex)
        val rawDuration = ctrl.duration.takeIf { it > 0L } ?: queue[index].durationMs
        val current = queue[index].copy(durationMs = rawDuration)
        _playbackState.value = PlaybackSnapshot(
            currentTrack = current,
            queue = queue,
            currentIndex = index,
            isPlaying = ctrl.isPlaying,
            isBuffering = ctrl.playbackState == Player.STATE_BUFFERING,
            shuffleEnabled = ctrl.shuffleModeEnabled,
            repeatMode = ctrl.repeatMode.toDomainRepeatMode(),
        )
        _playbackPositionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
    }

    private fun persistQueue(ctrl: MediaController) {
        val count = ctrl.mediaItemCount
        val queue = List(count) { i ->
            MediaItemMapper.fromMediaItem(ctrl.getMediaItemAt(i), favoriteIds)
        }
        val index = ctrl.currentMediaItemIndex.coerceAtLeast(0)
        val position = ctrl.currentPosition.coerceAtLeast(0L)
        appScope.launch {
            musicRepository.saveQueue(queue, index, position)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = appScope.launch(mainDispatcher) {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    _playbackPositionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L }
                    val cur = _playbackState.value.currentTrack
                    if (dur != null && cur != null && cur.durationMs != dur) {
                        _playbackState.update { state ->
                            val active = state.currentTrack
                            if (active != null && active.durationMs != dur) {
                                state.copy(currentTrack = active.copy(durationMs = dur))
                            } else {
                                state
                            }
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }
}
