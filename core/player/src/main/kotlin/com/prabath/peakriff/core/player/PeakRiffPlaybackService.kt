package com.prabath.peakriff.core.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.prabath.peakriff.core.data.download.OfflineDownloadManager
import com.prabath.peakriff.core.data.repository.MusicRepository
import com.prabath.peakriff.core.datastore.UserPreferencesRepository
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.SponsorSegment
import com.prabath.peakriff.core.stream.CatalogProvider
import com.prabath.peakriff.core.stream.MultiClientStreamResolver
import com.prabath.peakriff.core.stream.RangeUrlHelper
import com.prabath.peakriff.core.stream.SponsorBlockClient
import com.prabath.peakriff.core.stream.StreamTrackIds
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

@AndroidEntryPoint
class PeakRiffPlaybackService : MediaSessionService() {

    @Inject lateinit var preferencesRepository: UserPreferencesRepository
    @Inject lateinit var musicRepository: MusicRepository
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var streamResolver: MultiClientStreamResolver
    @Inject lateinit var catalogProvider: CatalogProvider
    @Inject lateinit var downloadManager: OfflineDownloadManager
    @Inject lateinit var sponsorBlockClient: SponsorBlockClient
    @Inject lateinit var audioFxController: AudioFxController
    @Inject lateinit var sleepTimerController: SleepTimerController
    @Inject lateinit var audioStreamCache: AudioStreamCache
    @Inject lateinit var playbackErrorBus: PlaybackErrorBus
    @Inject lateinit var audioEnergyMeter: AudioEnergyMeter
    @Inject lateinit var activeStreamInfoStore: ActiveStreamInfoStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var mediaButtonWakeLock: PowerManager.WakeLock? = null
    private val currentQuality = AtomicReference(AudioQuality.NORMAL)
    @Volatile private var crossfadeSeconds: Int = 0
    @Volatile private var sponsorBlockEnabled: Boolean = false
    @Volatile private var autoplayEnabled: Boolean = true
    @Volatile private var sleepVolumeScale: Float = 1f
    @Volatile private var crossfadeVolumeScale: Float = 1f
    @Volatile private var activeTrackId: String? = null

    private var watcherJob: Job? = null
    private var sponsorFetchJob: Job? = null
    private var prefetchJob: Job? = null
    private var pendingRetryJob: Job? = null
    private var radioFetchJob: Job? = null
    private var pendingPlayOnRadioAppend: Boolean = false
    private var pendingRestartOnRadioEmpty: Boolean = false
    private var currentSegments: List<SponsorSegment> = emptyList()
    private var lastRecordedTrackId: String? = null
    private var lastIgnoreFocus: Boolean? = null
    private var retryTrackId: String? = null
    private var retryCount: Int = 0
    private var transientRetryCount: Int = 0
    private var sameProfileHttpRetryCount: Int = 0
    private val activeFormatByTrack = ConcurrentHashMap<String, ActiveTrackFormat>()
    private val radioSeededIds = LinkedHashSet<String>()

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
        val chunkedHttpFactory = ChunkedRangeDataSource.Factory(
            upstreamFactory = okHttpFactory,
            streamRefresher = ::refreshStreamChunk,
        )
        val resolvingUpstream = ResolvingDataSource.Factory(chunkedHttpFactory) { dataSpec ->
            resolveRemoteDataSpec(dataSpec)
        }
        val maxAudioMb = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withTimeoutOrNull(300L) {
                preferencesRepository.preferences.first().maxAudioCacheMb
            }
        } ?: 32
        val cache = audioStreamCache.get(maxAudioMb.toLong() * 1024L * 1024L)
        val cacheSinkFactory = CacheDataSink.Factory()
            .setCache(cache)
            .setFragmentSize(RangeUrlHelper.DEFAULT_CHUNK_BYTES)
        val cachedStreamFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(resolvingUpstream)
            .setCacheWriteDataSinkFactory(cacheSinkFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val localFactory = DefaultDataSource.Factory(this, okHttpFactory)
        val routingFactory = PeakRiffRoutingDataSource.Factory(
            localFactory = localFactory,
            cachedStreamFactory = cachedStreamFactory,
            cacheKeyResolver = ::resolveCacheKeyForTrack,
            offlinePathLookup = { trackId ->
                runBlocking(Dispatchers.IO) { downloadManager.getCompletedFilePath(trackId) }
            },
        )
        val loadErrorHandlingPolicy = object : DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val error = loadErrorInfo.exception
                if (isFormatChangedCause(error)) return C.TIME_UNSET
                val httpCode = extractHttpStatusCode(error)
                if (httpCode == 403 || httpCode == 404 || httpCode == 410 || httpCode == 416) {
                    return C.TIME_UNSET
                }
                val base = super.getRetryDelayMsFor(loadErrorInfo)
                return if (base == C.TIME_UNSET) C.TIME_UNSET else minOf(base, 2_500L)
            }

            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 2
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(routingFactory)
            .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                45_000,
                240_000,
                1_000,
                2_000,
            )
            .setTargetBufferBytes(8 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(15_000, false)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(AudioEnergyProcessor(audioEnergyMeter)))
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
        }

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(playerListener)
        audioFxController.attach(player.audioSessionId)

        sleepTimerController.bindCallbacks(
            setVolume = { scale ->
                serviceScope.launch {
                    sleepVolumeScale = scale.coerceIn(0f, 1f)
                    applyCombinedVolume(player)
                }
            },
            pausePlayer = {
                serviceScope.launch {
                    player.pause()
                    sleepVolumeScale = 1f
                    crossfadeVolumeScale = 1f
                    applyCombinedVolume(player)
                }
            },
        )

        observePreferences(player)
        observeAudioFx(player)

        ensureNotificationChannel()
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.player_notification_channel_name)
            .build()
            .apply { setSmallIcon(R.drawable.ic_peakriff_notif) }
        setMediaNotificationProvider(notificationProvider)
        setShowNotificationForIdlePlayer(SHOW_NOTIFICATION_FOR_IDLE_PLAYER_AFTER_STOP_OR_ERROR)

        val bitmapLoader = CacheBitmapLoader(
            DataSourceBitmapLoader.Builder(this)
                .setDataSourceFactory(localFactory)
                .build(),
        )
        val sessionPlayer = SessionForwardingPlayer(player)
        val sessionBuilder = MediaSession.Builder(this, sessionPlayer)
            .setId(SESSION_ID)
            .setBitmapLoader(bitmapLoader)
            .setCallback(sessionCallback)
        buildSessionActivityPendingIntent()?.let { sessionBuilder.setSessionActivity(it) }
        mediaSession = sessionBuilder.build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.player_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.player_notification_channel_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    @OptIn(UnstableApi::class)
    private fun resolveCacheKeyForTrack(remoteId: String, trackId: String, position: Long): String {
        val quality = currentQuality.get()
        activeFormatByTrack[trackId]?.let { locked ->
            if (position > 0L || locked.quality == quality) {
                return locked.cacheKey
            }
        }
        audioStreamCache.findFullyCachedKey(remoteId, quality)?.let { cachedKey ->
            val (itag, clen) = AudioStreamCache.parseFormatFromKey(cachedKey) ?: (null to null)
            activeFormatByTrack[trackId] = ActiveTrackFormat(quality, itag, clen, cachedKey)
            return cachedKey
        }
        val descriptor = try {
            runBlocking(Dispatchers.IO) {
                streamResolver.resolve(trackId, quality)
            }
        } catch (io: IOException) {
            val fallbackKey = audioStreamCache.findCachedKeyCovering(remoteId, quality, position)
            if (fallbackKey != null) {
                val (itag, clen) = AudioStreamCache.parseFormatFromKey(fallbackKey) ?: (null to null)
                activeFormatByTrack[trackId] = ActiveTrackFormat(quality, itag, clen, fallbackKey)
                return fallbackKey
            }
            throw io
        }
        if (activeTrackId == null || activeTrackId == trackId) {
            activeStreamInfoStore.updateFromDescriptor(descriptor)
        }
        val key = AudioStreamCache.buildCacheKey(remoteId, quality, descriptor.itag, descriptor.contentLength)
        activeFormatByTrack[trackId] = ActiveTrackFormat(quality, descriptor.itag, descriptor.contentLength, key)
        return key
    }

    @OptIn(UnstableApi::class)
    private fun refreshStreamChunk(
        tag: StreamSourceTag,
        httpCode: Int?,
        preferSameProfile: Boolean,
    ): RefreshedStreamChunk? = runBlocking(Dispatchers.IO) {
        if (preferSameProfile) {
            streamResolver.invalidateForRefresh(tag.trackId, tag.profileId)
        } else {
            streamResolver.reportFailure(tag.trackId, tag.profileId, httpCode = httpCode)
        }
        val refreshed = try {
            streamResolver.resolveMatching(
                trackId = tag.trackId,
                quality = tag.quality,
                preferredItag = tag.itag,
                preferredContentLength = tag.contentLength,
                forceFresh = true,
                requireExactFormat = tag.itag != null,
                preferProfileId = if (preferSameProfile) tag.profileId else null,
            )
        } catch (_: IOException) {
            return@runBlocking null
        }
        if (refreshed == null) {
            if (!preferSameProfile && tag.itag != null && streamResolver.hasUntriedProfiles(tag.trackId)) {
                throw StreamFormatChangedException()
            }
            return@runBlocking null
        }
        if (activeTrackId == null || activeTrackId == tag.trackId) {
            activeStreamInfoStore.updateFromDescriptor(refreshed)
        }
        RefreshedStreamChunk(
            url = refreshed.url,
            userAgent = refreshed.userAgent,
            profileId = refreshed.clientProfileId,
        )
    }

    @OptIn(UnstableApi::class)
    private fun resolveRemoteDataSpec(dataSpec: DataSpec): DataSpec {
        if (dataSpec.uri.scheme != "peakriff") return dataSpec
        val remoteId = StreamTrackIds.toRemoteId(dataSpec.uri.toString())
            ?: throw IOException("Malformed stream URI")
        val trackId = StreamTrackIds.toTrackId(remoteId)
        val locked = activeFormatByTrack[trackId]
        val quality = locked?.quality ?: currentQuality.get()

        val descriptor = runBlocking(Dispatchers.IO) {
            if (locked?.itag != null) {
                streamResolver.resolveMatching(
                    trackId = trackId,
                    quality = quality,
                    preferredItag = locked.itag,
                    preferredContentLength = locked.contentLength,
                    requireExactFormat = true,
                ) ?: throw StreamFormatChangedException()
            } else {
                streamResolver.resolve(trackId, quality)
            }
        }
        if (activeTrackId == null || activeTrackId == trackId) {
            activeStreamInfoStore.updateFromDescriptor(descriptor)
        }
        val headers = HashMap(dataSpec.httpRequestHeaders)
        if (descriptor.userAgent.isNotBlank()) {
            headers["User-Agent"] = descriptor.userAgent
        }
        val tag = StreamSourceTag(
            trackId = trackId,
            quality = quality,
            itag = descriptor.itag,
            contentLength = descriptor.contentLength,
            profileId = descriptor.clientProfileId,
        )
        return dataSpec.buildUpon()
            .setUri(descriptor.url.toUri())
            .setHttpRequestHeaders(headers)
            .setCustomData(tag)
            .build()
    }

    private fun buildSessionActivityPendingIntent(): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launchIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        launchIntent.putExtra(EXTRA_OPEN_PLAYER, true)
        return PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @OptIn(UnstableApi::class)
    private fun observePreferences(player: ExoPlayer) {
        serviceScope.launch {
            preferencesRepository.preferences
                .map {
                    EnginePrefs(
                        skipSilence = it.skipSilence,
                        ignoreFocus = it.ignoreAudioFocus,
                        crossfadeSec = it.crossfadeSeconds,
                        quality = it.audioQuality,
                        sponsorBlock = it.sponsorBlockEnabled,
                        normalize = it.normalizeAudio,
                        autoplay = it.autoplayEnabled,
                    )
                }
                .distinctUntilChanged()
                .collect { prefs ->
                    player.skipSilenceEnabled = prefs.skipSilence
                    if (lastIgnoreFocus != prefs.ignoreFocus) {
                        lastIgnoreFocus = prefs.ignoreFocus
                        player.setAudioAttributes(audioAttributes, !prefs.ignoreFocus)
                    }
                    crossfadeSeconds = prefs.crossfadeSec.coerceIn(0, 12)
                    currentQuality.set(prefs.quality)
                    sponsorBlockEnabled = prefs.sponsorBlock
                    val autoplayTurnedOn = !autoplayEnabled && prefs.autoplay
                    autoplayEnabled = prefs.autoplay
                    audioFxController.setNormalize(prefs.normalize)
                    if (autoplayTurnedOn && player.mediaItemCount > 0) {
                        maybeEnqueueRadioTracks(player, playWhenAppended = false)
                    }
                    if (!sponsorBlockEnabled) {
                        currentSegments = emptyList()
                    } else if (player.isPlaying) {
                        fetchSponsorSegments(player.currentMediaItem)
                    }
                    if (crossfadeSeconds == 0) {
                        crossfadeVolumeScale = 1f
                        applyCombinedVolume(player)
                    }
                    updateWatcherState(player)
                }
        }
    }

    private fun observeAudioFx(player: ExoPlayer) {
        serviceScope.launch {
            audioFxController.state
                .map { it.speed to it.pitch }
                .distinctUntilChanged()
                .collect { (speed, pitch) ->
                    player.playbackParameters = PlaybackParameters(speed, pitch)
                }
        }
    }

    private fun applyCombinedVolume(player: Player) {
        player.volume = (sleepVolumeScale * crossfadeVolumeScale).coerceIn(0f, 1f)
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioFxController.attach(audioSessionId)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                pendingRetryJob?.cancel()
                pendingRetryJob = null
                pendingPlayOnRadioAppend = false
                pendingRestartOnRadioEmpty = false
            }
        }

        @OptIn(UnstableApi::class)
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val session = mediaSession ?: return
            val player = session.player
            if (isPlaying) {
                transientRetryCount = 0
                pendingRetryJob?.cancel()
                pendingRetryJob = null
                val current = player.currentMediaItem
                activeTrackId = current?.mediaId
                syncActiveStreamDescriptor(current)
                recordCurrentTrack(current)
                if (sponsorBlockEnabled) fetchSponsorSegments(current)
                prefetchNextTrack(player)
                maybeEnqueueRadioTracks(player, playWhenAppended = false)
                updateWatcherState(player)
                onUpdateNotification(session, true)
            } else {
                audioEnergyMeter.reset()
                watcherJob?.cancel()
                crossfadeVolumeScale = 1f
                if (!sleepTimerController.state.value.isActive) sleepVolumeScale = 1f
                applyCombinedVolume(player)
                persistBookmark(player)
                if (
                    player.mediaItemCount > 0 &&
                    player.playbackState != Player.STATE_IDLE &&
                    !shouldStayInForeground(player)
                ) {
                    onUpdateNotification(session, false)
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = mediaSession?.player ?: return
            pendingRetryJob?.cancel()
            pendingRetryJob = null
            currentSegments = emptyList()
            retryCount = 0
            transientRetryCount = 0
            sameProfileHttpRetryCount = 0
            retryTrackId = mediaItem?.mediaId
            activeTrackId = mediaItem?.mediaId
            activeFormatByTrack.keys.retainAll(setOfNotNull(activeTrackId))
            activeStreamInfoStore.clearIfDifferent(activeTrackId)
            syncActiveStreamDescriptor(mediaItem)
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && sleepTimerController.consumeEndOfTrackIfActive()) {
                player.pause()
                sleepVolumeScale = 1f
                crossfadeVolumeScale = 1f
                applyCombinedVolume(player)
                persistBookmark(player)
                return
            }
            if (mediaItem != null && player.playWhenReady) {
                recordCurrentTrack(mediaItem)
                if (sponsorBlockEnabled) fetchSponsorSegments(mediaItem)
            }
            crossfadeVolumeScale = 1f
            applyCombinedVolume(player)
            persistBookmark(player)
            if (mediaItem != null) {
                maybeEnqueueRadioTracks(player, playWhenAppended = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = mediaSession?.player ?: return
            if (
                playbackState == Player.STATE_ENDED &&
                autoplayEnabled &&
                player.repeatMode == Player.REPEAT_MODE_OFF &&
                player.currentMediaItem != null
            ) {
                maybeEnqueueRadioTracks(player, playWhenAppended = true)
            }
        }

        @OptIn(UnstableApi::class)
        override fun onTracksChanged(tracks: Tracks) {
            val player = mediaSession?.player ?: return
            val current = player.currentMediaItem ?: return
            val id = current.mediaId.takeIf { it.isNotBlank() } ?: return
            val audioGroup = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                ?: tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO }
                ?: return
            if (audioGroup.length <= 0) return
            val format = audioGroup.getTrackFormat(0)
            val scheme = current.localConfiguration?.uri?.scheme
            val delivery = when (scheme) {
                "peakriff" -> streamResolver.getLastDescriptor(id)?.profileLabel ?: "Cached Stream"
                "file" -> "Offline File"
                else -> "Local Device"
            }
            val fileSize = if (scheme == "file") {
                current.localConfiguration?.uri?.path?.let { java.io.File(it).takeIf { f -> f.isFile }?.length() }
            } else {
                null
            }
            activeStreamInfoStore.mergeFromExoFormat(id, format, fileSize, delivery)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                crossfadeVolumeScale = 1f
                mediaSession?.player?.let(::applyCombinedVolume)
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPlayerError(error: PlaybackException) {
            val player = mediaSession?.player ?: return
            crossfadeVolumeScale = 1f
            applyCombinedVolume(player)

            val current = player.currentMediaItem
            val savedIndex = player.currentMediaItemIndex
            val savedPosition = player.currentPosition.coerceAtLeast(0L)
            val shouldResume = player.playWhenReady
            val isOnline = current?.localConfiguration?.uri?.scheme == "peakriff"

            val httpCode = extractHttpStatusCode(error)
            val isFormatChanged = isFormatChangedCause(error)
            val isNetwork = httpCode == null && isNetworkCause(error)
            if (isOnline && current != null) {
                val id = current.mediaId
                if (retryTrackId != id) {
                    retryTrackId = id
                    retryCount = 0
                    transientRetryCount = 0
                    sameProfileHttpRetryCount = 0
                }
                if (isFormatChanged && retryCount < MAX_PROFILE_RETRIES) {
                    retryCount++
                    activeFormatByTrack.remove(id)
                    scheduleRecovery(id, savedIndex, savedPosition, shouldResume, delayMs = 100L)
                    return
                }
                if ((httpCode == 403 || httpCode == 410) && sameProfileHttpRetryCount < MAX_SAME_PROFILE_HTTP_RETRIES) {
                    sameProfileHttpRetryCount++
                    streamResolver.invalidateForRefresh(id)
                    scheduleRecovery(id, savedIndex, savedPosition, shouldResume, delayMs = 300L)
                    return
                }
                if (isNetwork && transientRetryCount < MAX_TRANSIENT_RETRIES) {
                    val delayMs = TRANSIENT_RETRY_DELAYS_MS.getOrElse(transientRetryCount) {
                        TRANSIENT_RETRY_DELAYS_MS.last()
                    }
                    transientRetryCount++
                    streamResolver.invalidate(id)
                    scheduleRecovery(id, savedIndex, savedPosition, shouldResume, delayMs = delayMs)
                    return
                }
                transientRetryCount = 0
                sameProfileHttpRetryCount = 0
                val removedFormat = activeFormatByTrack.remove(id)
                val cacheKeyToDrop = if (httpCode == null && !isNetwork) removedFormat?.cacheKey else null
                streamResolver.reportFailure(id, httpCode = httpCode)
                if (retryCount < MAX_PROFILE_RETRIES && streamResolver.hasUntriedProfiles(id)) {
                    retryCount++
                    scheduleRecovery(
                        trackId = id,
                        savedIndex = savedIndex,
                        savedPosition = savedPosition,
                        shouldResume = shouldResume,
                        delayMs = 250L,
                        dropCacheKey = cacheKeyToDrop,
                    )
                    return
                }
            }

            pendingRetryJob?.cancel()
            pendingRetryJob = null
            current?.mediaId?.let(activeFormatByTrack::remove)
            retryCount = 0
            transientRetryCount = 0
            sameProfileHttpRetryCount = 0
            player.pause()
            playbackErrorBus.emit(
                PlaybackFailure(
                    trackId = current?.mediaId.orEmpty(),
                    trackTitle = current?.mediaMetadata?.title?.toString().orEmpty(),
                    httpCode = httpCode,
                    isNetworkError = isNetwork,
                ),
            )
        }
    }

    private fun syncActiveStreamDescriptor(mediaItem: MediaItem?) {
        val id = mediaItem?.mediaId?.takeIf { it.isNotBlank() } ?: return
        if (mediaItem.localConfiguration?.uri?.scheme == "peakriff") {
            streamResolver.getLastDescriptor(id)?.let(activeStreamInfoStore::updateFromDescriptor)
        }
    }

    private fun prefetchNextTrack(player: Player) {
        prefetchJob?.cancel()
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex !in 0 until player.mediaItemCount) return
        val nextItem = player.getMediaItemAt(nextIndex)
        if (nextItem.localConfiguration?.uri?.scheme != "peakriff") return
        val nextId = nextItem.mediaId.takeIf { it.isNotBlank() } ?: return
        prefetchJob = serviceScope.launch {
            delay(1_200L)
            if (downloadManager.getCompletedFilePath(nextId) == null) {
                streamResolver.prefetch(nextId, currentQuality.get())
            }
        }
    }

    private fun maybeEnqueueRadioTracks(
        player: Player,
        playWhenAppended: Boolean,
        restartOnEmpty: Boolean = false,
    ) {
        if (!autoplayEnabled) return
        val count = player.mediaItemCount
        if (count == 0) return
        if (!playWhenAppended && (player.repeatMode == Player.REPEAT_MODE_ALL || player.repeatMode == Player.REPEAT_MODE_ONE)) {
            return
        }
        val currentIdx = player.currentMediaItemIndex.coerceAtLeast(0)
        val remaining = count - 1 - currentIdx
        if (!playWhenAppended && remaining > RADIO_PREFETCH_THRESHOLD) return
        if (playWhenAppended) acquireBriefWakeLock()
        if (radioFetchJob?.isActive == true) {
            if (playWhenAppended) pendingPlayOnRadioAppend = true
            if (restartOnEmpty) pendingRestartOnRadioEmpty = true
            return
        }

        val lastItem = player.getMediaItemAt(count - 1)
        val currentItem = player.currentMediaItem
        val seedItem = if (lastItem.localConfiguration?.uri?.scheme == "peakriff") {
            lastItem
        } else {
            currentItem ?: lastItem
        }
        val seedId = seedItem.mediaId.takeIf { it.isNotBlank() } ?: return
        if (count == 1) {
            radioSeededIds.clear()
        }
        if (!playWhenAppended && seedId in radioSeededIds) return
        radioSeededIds.add(seedId)
        while (radioSeededIds.size > 24) {
            val oldest = radioSeededIds.firstOrNull() ?: break
            radioSeededIds.remove(oldest)
        }

        val seedTrack = MediaItemMapper.fromMediaItem(seedItem)
        radioFetchJob = serviceScope.launch {
            val related = withContext(Dispatchers.IO) {
                runCatching { catalogProvider.fetchRelatedTracks(seedTrack, limit = 14) }
                    .getOrDefault(emptyList())
            }
            if (related.isEmpty()) {
                radioSeededIds.remove(seedId)
                val shouldRestart = restartOnEmpty || pendingRestartOnRadioEmpty
                pendingPlayOnRadioAppend = false
                pendingRestartOnRadioEmpty = false
                val activePlayer = mediaSession?.player
                if (shouldRestart && activePlayer != null && activePlayer.playbackState == Player.STATE_ENDED && activePlayer.mediaItemCount > 0) {
                    activePlayer.seekTo(0, 0L)
                    activePlayer.play()
                }
                return@launch
            }
            val shouldPlay = playWhenAppended || pendingPlayOnRadioAppend
            val shouldRestart = restartOnEmpty || pendingRestartOnRadioEmpty
            pendingPlayOnRadioAppend = false
            pendingRestartOnRadioEmpty = false
            val activePlayer = mediaSession?.player ?: return@launch
            if (!autoplayEnabled || activePlayer.mediaItemCount == 0) return@launch
            val existingIds = HashSet<String>(activePlayer.mediaItemCount)
            val existingTitles = HashSet<String>(activePlayer.mediaItemCount)
            for (i in 0 until activePlayer.mediaItemCount) {
                val item = activePlayer.getMediaItemAt(i)
                existingIds.add(item.mediaId)
                val t = item.mediaMetadata.title?.toString().orEmpty().lowercase().trim()
                val a = item.mediaMetadata.artist?.toString().orEmpty().lowercase().trim()
                if (t.isNotEmpty()) existingTitles.add("$t|$a")
            }
            val batch = related.filter { candidate ->
                val sig = "${candidate.title.lowercase().trim()}|${candidate.artist.lowercase().trim()}"
                candidate.id !in existingIds &&
                    !candidate.contentUri.isNullOrBlank() &&
                    existingTitles.add(sig)
            }.take(RADIO_BATCH_SIZE)
            if (batch.isEmpty()) {
                radioSeededIds.remove(seedId)
                if (shouldRestart && activePlayer.playbackState == Player.STATE_ENDED && activePlayer.mediaItemCount > 0) {
                    activePlayer.seekTo(0, 0L)
                    activePlayer.play()
                }
                return@launch
            }

            val insertStart = activePlayer.mediaItemCount
            activePlayer.addMediaItems(batch.map(MediaItemMapper::toMediaItem))
            prefetchNextTrack(activePlayer)
            if (shouldPlay && (activePlayer.currentMediaItemIndex == insertStart - 1 || activePlayer.playbackState == Player.STATE_ENDED)) {
                activePlayer.seekTo(insertStart, 0L)
                if (activePlayer.playbackState == Player.STATE_IDLE || activePlayer.playerError != null) {
                    activePlayer.prepare()
                }
                activePlayer.play()
            }
        }
    }

    private fun acquireBriefWakeLock() {
        runCatching {
            val lock = mediaButtonWakeLock ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PeakRiff:MediaButton")
                ?.apply { setReferenceCounted(false) }
                ?.also { mediaButtonWakeLock = it }
            lock?.acquire(MEDIA_BUTTON_WAKELOCK_MS)
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            }
            if (keyEvent?.action == KeyEvent.ACTION_DOWN) {
                acquireBriefWakeLock()
                if (keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_STOP) {
                    session.player.pause()
                    persistBookmark(session.player)
                    return true
                }
            }
            return super.onMediaButtonEvent(session, controllerInfo, intent)
        }

        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            acquireBriefWakeLock()
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                runCatching {
                    val saved = musicRepository.restoreQueue()
                    if (saved.tracks.isEmpty()) {
                        MediaSession.MediaItemsWithStartPosition(emptyList(), C.INDEX_UNSET, C.TIME_UNSET)
                    } else {
                        val items = saved.tracks.map(MediaItemMapper::toMediaItem)
                        val idx = saved.currentIndex.coerceIn(0, items.lastIndex)
                        val pos = saved.positionMs.coerceAtLeast(0L)
                        MediaSession.MediaItemsWithStartPosition(items, idx, pos)
                    }
                }.onSuccess { future.set(it) }
                    .onFailure { future.setException(it) }
            }
            return future
        }
    }

    @OptIn(UnstableApi::class)
    private inner class SessionForwardingPlayer(
        private val wrapped: ExoPlayer,
    ) : ForwardingPlayer(wrapped) {

        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands()
            if (wrapped.mediaItemCount == 0) return base
            return base.buildUpon()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    COMMAND_STOP,
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            if (
                wrapped.mediaItemCount > 0 && (
                    command == COMMAND_SEEK_TO_NEXT ||
                        command == COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                        command == COMMAND_SEEK_TO_PREVIOUS ||
                        command == COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                        command == COMMAND_PLAY_PAUSE ||
                        command == COMMAND_STOP
                    )
            ) {
                return true
            }
            return super.isCommandAvailable(command)
        }

        override fun play() {
            recoverIfNeeded(forceRefreshOnError = true)
            if (wrapped.playbackState == STATE_ENDED && wrapped.mediaItemCount > 0) {
                if (autoplayEnabled && wrapped.repeatMode == REPEAT_MODE_OFF) {
                    maybeEnqueueRadioTracks(wrapped, playWhenAppended = true, restartOnEmpty = true)
                    return
                }
                wrapped.seekTo(0, 0L)
            }
            super.play()
        }

        override fun seekToNext() = handleNext()

        override fun seekToNextMediaItem() = handleNext()

        private fun handleNext() {
            if (wrapped.mediaItemCount == 0) return
            if (wrapped.hasNextMediaItem()) {
                wrapped.seekToNextMediaItem()
                recoverIfNeeded(forceRefreshOnError = false)
                wrapped.play()
            } else if (wrapped.repeatMode == REPEAT_MODE_ALL) {
                wrapped.seekTo(0, 0L)
                recoverIfNeeded(forceRefreshOnError = false)
                wrapped.play()
            } else if (autoplayEnabled && wrapped.currentMediaItem != null) {
                maybeEnqueueRadioTracks(wrapped, playWhenAppended = true, restartOnEmpty = true)
            } else {
                wrapped.seekTo(0, 0L)
                recoverIfNeeded(forceRefreshOnError = false)
                wrapped.play()
            }
        }

        override fun seekToPrevious() = handlePrevious()

        override fun seekToPreviousMediaItem() = handlePrevious()

        private fun handlePrevious() {
            if (wrapped.mediaItemCount == 0) return
            if (wrapped.currentPosition > 3_500L) {
                wrapped.seekTo(0L)
            } else if (wrapped.hasPreviousMediaItem()) {
                wrapped.seekToPreviousMediaItem()
                recoverIfNeeded(forceRefreshOnError = false)
            } else if (wrapped.repeatMode == REPEAT_MODE_ALL) {
                wrapped.seekTo(wrapped.mediaItemCount - 1, 0L)
                recoverIfNeeded(forceRefreshOnError = false)
            } else {
                wrapped.seekTo(0L)
            }
        }

        private fun recoverIfNeeded(forceRefreshOnError: Boolean) {
            val hadError = wrapped.playerError != null
            if (wrapped.playbackState == STATE_IDLE || hadError) {
                wrapped.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
                    streamResolver.clearFailures(id)
                    if (hadError && forceRefreshOnError) {
                        streamResolver.invalidateForRefresh(id)
                    }
                }
                wrapped.prepare()
            }
        }
    }

    private fun fetchSponsorSegments(mediaItem: MediaItem?) {
        sponsorFetchJob?.cancel()
        val id = mediaItem?.mediaId ?: return
        if (mediaItem.localConfiguration?.uri?.scheme != "peakriff") {
            currentSegments = emptyList()
            return
        }
        sponsorFetchJob = serviceScope.launch {
            currentSegments = sponsorBlockClient.getSegments(id)
        }
    }

    private fun updateWatcherState(player: Player) {
        watcherJob?.cancel()
        if (!player.isPlaying) return
        if (crossfadeSeconds <= 0 && !sponsorBlockEnabled) return

        watcherJob = serviceScope.launch {
            while (isActive && player.isPlaying) {
                val pos = player.currentPosition
                if (sponsorBlockEnabled && currentSegments.isNotEmpty()) {
                    val hit = currentSegments.firstOrNull { pos in it.startMs until (it.endMs - 400L) }
                    if (hit != null) {
                        player.seekTo(hit.endMs)
                        delay(500L)
                        continue
                    }
                }
                if (crossfadeSeconds > 0) {
                    val duration = player.duration
                    val fadeOutMs = (crossfadeSeconds * 500L).coerceIn(400L, 6_000L)
                    if (duration != C.TIME_UNSET && duration > fadeOutMs * 3 && player.hasNextMediaItem()) {
                        val remaining = duration - pos
                        if (remaining in 1..fadeOutMs) {
                            crossfadeVolumeScale = (remaining.toFloat() / fadeOutMs.toFloat()).coerceIn(0.10f, 1f)
                            applyCombinedVolume(player)
                            delay(100L)
                            continue
                        } else if (crossfadeVolumeScale < 1f) {
                            crossfadeVolumeScale = 1f
                            applyCombinedVolume(player)
                        }
                    }
                }
                delay(400L)
            }
            crossfadeVolumeScale = 1f
            applyCombinedVolume(player)
        }
    }

    private fun recordCurrentTrack(mediaItem: MediaItem?) {
        val trackId = mediaItem?.mediaId?.takeIf { it.isNotBlank() } ?: return
        if (trackId == lastRecordedTrackId) return
        lastRecordedTrackId = trackId
        serviceScope.launch {
            val track = MediaItemMapper.fromMediaItem(mediaItem)
            musicRepository.ensureTrackStored(track)
            musicRepository.recordPlay(trackId)
        }
    }

    private fun persistBookmark(player: Player) {
        if (player.mediaItemCount == 0) return
        val index = player.currentMediaItemIndex.coerceAtLeast(0)
        val pos = player.currentPosition.coerceAtLeast(0L)
        serviceScope.launch {
            preferencesRepository.savePlaybackBookmark(index, pos)
        }
    }

    @OptIn(UnstableApi::class)
    private fun extractHttpStatusCode(error: Throwable?): Int? {
        var cursor = error
        var depth = 0
        while (cursor != null && depth < 12) {
            if (cursor is HttpDataSource.InvalidResponseCodeException) return cursor.responseCode
            cursor = cursor.cause
            depth++
        }
        return null
    }

    @OptIn(UnstableApi::class)
    private fun isNetworkCause(error: Throwable?): Boolean {
        var cursor = error
        var depth = 0
        while (cursor != null && depth < 12) {
            if (cursor is HttpDataSource.HttpDataSourceException || cursor is IOException) return true
            cursor = cursor.cause
            depth++
        }
        return false
    }

    private fun isFormatChangedCause(error: Throwable?): Boolean {
        var cursor = error
        var depth = 0
        while (cursor != null && depth < 12) {
            if (cursor is StreamFormatChangedException) return true
            cursor = cursor.cause
            depth++
        }
        return false
    }

    private fun scheduleRecovery(
        trackId: String,
        savedIndex: Int,
        savedPosition: Long,
        shouldResume: Boolean,
        delayMs: Long,
        dropCacheKey: String? = null,
    ) {
        pendingRetryJob?.cancel()
        pendingRetryJob = serviceScope.launch {
            if (delayMs > 0L) delay(delayMs)
            if (dropCacheKey != null) {
                withContext(Dispatchers.IO) { audioStreamCache.removeResource(dropCacheKey) }
            }
            val activePlayer = mediaSession?.player ?: return@launch
            if (activePlayer.currentMediaItem?.mediaId != trackId) return@launch
            if (savedIndex in 0 until activePlayer.mediaItemCount) {
                activePlayer.seekTo(savedIndex, savedPosition)
            }
            activePlayer.prepare()
            if (shouldResume) {
                activePlayer.play()
            }
        }
    }

    private fun shouldStayInForeground(player: Player): Boolean {
        if (player.mediaItemCount == 0) return false
        if (pendingRetryJob?.isActive == true && player.playWhenReady) return true
        return player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
    }

    @OptIn(UnstableApi::class)
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val keepForeground = startInForegroundRequired || shouldStayInForeground(session.player)
        try {
            super.onUpdateNotification(session, keepForeground)
        } catch (_: IllegalStateException) {
            if (keepForeground) {
                runCatching { super.onUpdateNotification(session, false) }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH_NOTIFICATION) {
            val session = mediaSession
            if (session != null && session.player.mediaItemCount > 0) {
                onUpdateNotification(session, shouldStayInForeground(session.player))
            }
            return START_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player != null) {
            persistBookmark(player)
            if (
                (!player.playWhenReady && pendingRetryJob?.isActive != true) ||
                player.mediaItemCount == 0 ||
                player.playbackState == Player.STATE_ENDED
            ) {
                stopSelf()
            }
        } else {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        watcherJob?.cancel()
        sponsorFetchJob?.cancel()
        prefetchJob?.cancel()
        pendingRetryJob?.cancel()
        radioFetchJob?.cancel()
        pendingPlayOnRadioAppend = false
        pendingRestartOnRadioEmpty = false
        runCatching {
            if (mediaButtonWakeLock?.isHeld == true) {
                mediaButtonWakeLock?.release()
            }
        }
        mediaButtonWakeLock = null
        activeFormatByTrack.clear()
        audioFxController.release()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private data class ActiveTrackFormat(
        val quality: AudioQuality,
        val itag: Int?,
        val contentLength: Long?,
        val cacheKey: String,
    )

    private data class EnginePrefs(
        val skipSilence: Boolean,
        val ignoreFocus: Boolean,
        val crossfadeSec: Int,
        val quality: AudioQuality,
        val sponsorBlock: Boolean,
        val normalize: Boolean,
        val autoplay: Boolean,
    )

    companion object {
        const val EXTRA_OPEN_PLAYER = "com.prabath.peakriff.extra.OPEN_PLAYER"
        private const val ACTION_REFRESH_NOTIFICATION = "com.prabath.peakriff.action.REFRESH_NOTIFICATION"
        private const val NOTIFICATION_CHANNEL_ID = "peakriff_playback"
        private const val SESSION_ID = "peakriff_session"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 2042
        private const val MAX_PROFILE_RETRIES = 6
        private const val MAX_TRANSIENT_RETRIES = 4
        private const val MAX_SAME_PROFILE_HTTP_RETRIES = 1
        private const val RADIO_PREFETCH_THRESHOLD = 2
        private const val RADIO_BATCH_SIZE = 7
        private const val MEDIA_BUTTON_WAKELOCK_MS = 8_000L
        private val TRANSIENT_RETRY_DELAYS_MS = longArrayOf(500L, 1_200L, 2_500L, 4_500L)

        fun requestNotificationRefresh(context: Context) {
            val intent = Intent(context, PeakRiffPlaybackService::class.java).apply {
                action = ACTION_REFRESH_NOTIFICATION
            }
            runCatching { context.startService(intent) }
        }
    }
}
