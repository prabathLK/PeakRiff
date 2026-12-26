import AVFoundation
import Foundation
import MediaPlayer
import SwiftUI
import UIKit

@MainActor
final class AudioPlayerController: ObservableObject {
    static let shared = AudioPlayerController()

    @Published private(set) var currentTrack: Track?
    @Published private(set) var queue: [Track] = []
    @Published private(set) var currentIndex: Int = -1
    @Published private(set) var isPlaying: Bool = false
    @Published private(set) var isBuffering: Bool = false
    @Published private(set) var positionMs: Int64 = 0
    @Published private(set) var durationMs: Int64 = 0
    @Published private(set) var qualityBadge: String = "AAC"
    @Published private(set) var shuffleEnabled: Bool = false
    @Published private(set) var repeatMode: RepeatMode = .off
    @Published private(set) var errorBanner: String?
    @Published private(set) var ambientPalette: AmbientPalette = .defaultPalette
    @Published private(set) var lyrics: LyricsDocument?
    @Published private(set) var isLoadingLyrics: Bool = false
    @Published private(set) var sleepTimerEndDate: Date?
    @Published private(set) var sleepStopAtTrackEnd: Bool = false

    private let player = AVPlayer()
    private var timeObserverToken: Any?
    private var itemEndObserver: NSObjectProtocol?
    private var itemFailObserver: NSObjectProtocol?
    private var sleepTimerTask: Task<Void, Never>?
    private var playTask: Task<Void, Never>?
    private var lyricsTask: Task<Void, Never>?
    private var artworkTask: Task<Void, Never>?
    private var currentDescriptor: StreamDescriptor?
    private var retryCountForCurrentTrack = 0
    private var lastReportedAnchorMs: Int64 = 0
    private var lastReportedAnchorTime: TimeInterval = CACurrentMediaTime()

    private init() {
        configureAudioSession()
        configureRemoteCommands()
        observePlaybackTime()
    }

    /// High-precision interpolated playback clock for 60–120fps draw-phase kinetic lyrics.
    func interpolatedPositionMs(at now: Date = Date()) -> Int64 {
        guard isPlaying, !isBuffering else { return positionMs }
        let elapsedSec = max(0, CACurrentMediaTime() - lastReportedAnchorTime)
        let extrapolated = lastReportedAnchorMs + Int64((elapsedSec * 1000.0).rounded())
        if durationMs > 0 {
            return min(durationMs, max(0, extrapolated))
        }
        return max(0, extrapolated)
    }

    func play(track: Track, inQueue newQueue: [Track]? = nil) {
        let store = LocalStore.shared
        store.rememberTrack(track)
        if let provided = newQueue, !provided.isEmpty {
            queue = provided
            currentIndex = provided.firstIndex(where: { $0.id == track.id }) ?? 0
        } else if let existingIdx = queue.firstIndex(where: { $0.id == track.id }) {
            currentIndex = existingIdx
        } else {
            queue.append(track)
            currentIndex = queue.count - 1
        }
        startTrackAtCurrentIndex(recordStats: true)
    }

    func enqueueNext(_ track: Track) {
        LocalStore.shared.rememberTrack(track)
        if queue.isEmpty {
            play(track: track)
            return
        }
        let insertIdx = min(queue.count, max(0, currentIndex + 1))
        queue.insert(track, at: insertIdx)
    }

    func removeFromQueue(at index: Int) {
        guard queue.indices.contains(index) else { return }
        if index == currentIndex {
            queue.remove(at: index)
            if queue.isEmpty {
                stop()
            } else {
                currentIndex = min(index, queue.count - 1)
                startTrackAtCurrentIndex(recordStats: true)
            }
        } else {
            queue.remove(at: index)
            if index < currentIndex {
                currentIndex -= 1
            }
        }
    }

    func togglePlayPause() {
        guard currentTrack != nil else { return }
        if isPlaying {
            player.pause()
            isPlaying = false
        } else {
            activateAudioSession()
            player.play()
            isPlaying = true
            lastReportedAnchorMs = positionMs
            lastReportedAnchorTime = CACurrentMediaTime()
        }
        updateNowPlayingInfo()
    }

    func seek(toMs targetMs: Int64) {
        let clamped = max(0, durationMs > 0 ? min(durationMs, targetMs) : targetMs)
        let cmTime = CMTime(value: clamped, timescale: 1000)
        positionMs = clamped
        lastReportedAnchorMs = clamped
        lastReportedAnchorTime = CACurrentMediaTime()
        player.seek(to: cmTime, toleranceBefore: .zero, toleranceAfter: .zero) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.updateNowPlayingInfo()
            }
        }
    }

    func skipNext() {
        guard !queue.isEmpty else { return }
        if shuffleEnabled && queue.count > 1 {
            var next = currentIndex
            while next == currentIndex {
                next = Int.random(in: 0..<queue.count)
            }
            currentIndex = next
            startTrackAtCurrentIndex(recordStats: true)
            return
        }
        if currentIndex + 1 < queue.count {
            currentIndex += 1
            startTrackAtCurrentIndex(recordStats: true)
        } else if repeatMode == .all {
            currentIndex = 0
            startTrackAtCurrentIndex(recordStats: true)
        } else if LocalStore.shared.autoplaySimilar, let cur = currentTrack {
            Task {
                let similar = await CatalogClient.shared.fetchSimilarTracks(for: cur, limit: 10)
                let existingIds = Set(queue.map(\.id))
                let fresh = similar.filter { !existingIds.contains($0.id) }
                if !fresh.isEmpty {
                    queue.append(contentsOf: fresh)
                    currentIndex += 1
                    startTrackAtCurrentIndex(recordStats: true)
                }
            }
        }
    }

    func skipPrevious() {
        guard !queue.isEmpty else { return }
        if positionMs > 3_500 {
            seek(toMs: 0)
            return
        }
        if currentIndex > 0 {
            currentIndex -= 1
            startTrackAtCurrentIndex(recordStats: true)
        } else if repeatMode == .all {
            currentIndex = queue.count - 1
            startTrackAtCurrentIndex(recordStats: true)
        } else {
            seek(toMs: 0)
        }
    }

    func toggleShuffle() {
        shuffleEnabled.toggle()
    }

    func cycleRepeatMode() {
        switch repeatMode {
        case .off: repeatMode = .all
        case .all: repeatMode = .one
        case .one: repeatMode = .off
        }
    }

    func stop() {
        playTask?.cancel()
        player.pause()
        player.replaceCurrentItem(with: nil)
        currentTrack = nil
        isPlaying = false
        isBuffering = false
        positionMs = 0
        durationMs = 0
        lyrics = nil
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
    }

    func setSleepTimer(minutes: Int) {
        sleepTimerTask?.cancel()
        sleepStopAtTrackEnd = false
        guard minutes > 0 else {
            sleepTimerEndDate = nil
            player.volume = 1.0
            return
        }
        let target = Date().addingTimeInterval(TimeInterval(minutes * 60))
        sleepTimerEndDate = target
        sleepTimerTask = Task { [weak self] in
            while !Task.isCancelled {
                guard let self, let end = self.sleepTimerEndDate else { return }
                let remaining = end.timeIntervalSinceNow
                if remaining <= 0 {
                    self.player.pause()
                    self.player.volume = 1.0
                    self.isPlaying = false
                    self.sleepTimerEndDate = nil
                    self.updateNowPlayingInfo()
                    return
                }
                if remaining <= 15.0 {
                    self.player.volume = Float(max(0.05, remaining / 15.0))
                } else {
                    self.player.volume = 1.0
                }
                try? await Task.sleep(nanoseconds: 500_000_000)
            }
        }
    }

    func setSleepAtEndOfTrack(_ enabled: Bool) {
        sleepTimerTask?.cancel()
        sleepTimerEndDate = nil
        player.volume = 1.0
        sleepStopAtTrackEnd = enabled
    }

    func clearSleepTimer() {
        sleepTimerTask?.cancel()
        sleepTimerEndDate = nil
        sleepStopAtTrackEnd = false
        player.volume = 1.0
    }

    private func startTrackAtCurrentIndex(recordStats: Bool) {
        guard queue.indices.contains(currentIndex) else { return }
        let track = queue[currentIndex]
        currentTrack = track
        errorBanner = nil
        isBuffering = true
        positionMs = 0
        durationMs = track.durationMs
        lastReportedAnchorMs = 0
        lastReportedAnchorTime = CACurrentMediaTime()
        retryCountForCurrentTrack = 0
        lyrics = nil
        isLoadingLyrics = true

        if recordStats {
            LocalStore.shared.recordPlay(track)
        }

        // Prefetch similar songs near end of queue when Autoplay is enabled
        if LocalStore.shared.autoplaySimilar && currentIndex >= queue.count - 2 {
            Task {
                let similar = await CatalogClient.shared.fetchSimilarTracks(for: track, limit: 8)
                let existing = Set(self.queue.map(\.id))
                let fresh = similar.filter { !existing.contains($0.id) }
                if !fresh.isEmpty {
                    self.queue.append(contentsOf: fresh)
                }
            }
        }

        // Load ambient gradient + Lock Screen artwork
        artworkTask?.cancel()
        artworkTask = Task { [weak self] in
            let palette = await AmbientColorExtractor.extract(from: track.artworkUrl)
            guard !Task.isCancelled, let self, self.currentTrack?.id == track.id else { return }
            withAnimation(.easeInOut(duration: 0.45)) {
                self.ambientPalette = palette
            }
            await self.updateNowPlayingArtwork(for: track)
        }

        // Load verified synced lyrics
        lyricsTask?.cancel()
        lyricsTask = Task { [weak self] in
            let doc = await LyricsClient.shared.fetchLyrics(for: track)
            guard !Task.isCancelled, let self, self.currentTrack?.id == track.id else { return }
            self.lyrics = doc
            self.isLoadingLyrics = false
        }

        // Resolve local offline file OR live stream
        playTask?.cancel()
        playTask = Task { [weak self] in
            await self?.loadAndPlay(track: track, forceFresh: false)
        }
    }

    private func loadAndPlay(track: Track, forceFresh: Bool) async {
        activateAudioSession()
        player.volume = 1.0

        // 1. Offline local M4A plays instantaneously with zero network traffic
        if let localURL = LocalStore.shared.offlineFileURL(for: track.id) {
            qualityBadge = "OFFLINE · M4A"
            currentDescriptor = nil
            attachPlayerItem(AVPlayerItem(url: localURL), track: track)
            return
        }

        // 2. Online multi-client Apple-compatible stream resolution
        do {
            let quality = LocalStore.shared.preferredQuality
            let descriptor = try await StreamResolver.shared.resolve(track: track, quality: quality, forceFresh: forceFresh)
            guard !Task.isCancelled, currentTrack?.id == track.id else { return }

            currentDescriptor = descriptor
            qualityBadge = descriptor.qualityBadge
            let asset = AVURLAsset(
                url: descriptor.url,
                options: [
                    "AVURLAssetHTTPHeaderFieldsKey": [
                        "User-Agent": descriptor.userAgent
                    ]
                ]
            )
            attachPlayerItem(AVPlayerItem(asset: asset), track: track)
        } catch {
            guard !Task.isCancelled, currentTrack?.id == track.id else { return }
            isBuffering = false
            isPlaying = false
            errorBanner = error.localizedDescription
        }
    }

    private func attachPlayerItem(_ item: AVPlayerItem, track: Track) {
        if let obs = itemEndObserver { NotificationCenter.default.removeObserver(obs) }
        if let obs = itemFailObserver { NotificationCenter.default.removeObserver(obs) }

        item.preferredForwardBufferDuration = 12
        player.automaticallyWaitsToMinimizeStalling = true
        player.replaceCurrentItem(with: item)
        player.play()
        isPlaying = true
        isBuffering = false

        itemEndObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.handleTrackEnded()
            }
        }

        itemFailObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemFailedToPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor [weak self] in
                await self?.recoverFromStreamError(track: track)
            }
        }

        updateNowPlayingInfo()
    }

    private func handleTrackEnded() {
        if sleepStopAtTrackEnd {
            sleepStopAtTrackEnd = false
            isPlaying = false
            player.pause()
            updateNowPlayingInfo()
            return
        }
        if repeatMode == .one {
            seek(toMs: 0)
            player.play()
            isPlaying = true
            return
        }
        skipNext()
    }

    private func recoverFromStreamError(track: Track) async {
        guard currentTrack?.id == track.id else { return }
        if retryCountForCurrentTrack < 2 {
            retryCountForCurrentTrack += 1
            if let desc = currentDescriptor {
                await StreamResolver.shared.reportFailure(trackId: track.id, profileId: desc.clientProfileId)
            }
            isBuffering = true
            await loadAndPlay(track: track, forceFresh: true)
        } else {
            isBuffering = false
            isPlaying = false
            errorBanner = "Playback interrupted — tap Play to retry"
        }
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [])
        try? session.setActive(true)
    }

    private func activateAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [])
        try? session.setActive(true)
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.isEnabled = true
        center.playCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self, !self.isPlaying else { return }
                self.togglePlayPause()
            }
            return .success
        }
        center.pauseCommand.isEnabled = true
        center.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self, self.isPlaying else { return }
                self.togglePlayPause()
            }
            return .success
        }
        center.togglePlayPauseCommand.isEnabled = true
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in self?.togglePlayPause() }
            return .success
        }
        center.nextTrackCommand.isEnabled = true
        center.nextTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in self?.skipNext() }
            return .success
        }
        center.previousTrackCommand.isEnabled = true
        center.previousTrackCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in self?.skipPrevious() }
            return .success
        }
        center.changePlaybackPositionCommand.isEnabled = true
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let posEvent = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            let targetMs = Int64((posEvent.positionTime * 1000.0).rounded())
            Task { @MainActor [weak self] in self?.seek(toMs: targetMs) }
            return .success
        }
    }

    private func observePlaybackTime() {
        let interval = CMTime(value: 1, timescale: 4) // 250ms sync anchor; lyrics interpolate smoothly at 60–120fps
        timeObserverToken = player.addPeriodicTimeObserver(forInterval: interval, queue: .main) { [weak self] time in
            Task { @MainActor [weak self] in
                guard let self else { return }
                let sec = CMTimeGetSeconds(time)
                if sec.isFinite && sec >= 0 {
                    let ms = Int64((sec * 1000.0).rounded())
                    self.positionMs = ms
                    self.lastReportedAnchorMs = ms
                    self.lastReportedAnchorTime = CACurrentMediaTime()
                }
                if let item = self.player.currentItem {
                    let durSec = CMTimeGetSeconds(item.duration)
                    if durSec.isFinite && durSec > 0 {
                        self.durationMs = Int64((durSec * 1000.0).rounded())
                    }
                    self.isBuffering = self.player.timeControlStatus == .waitingToPlayAtSpecifiedRate
                    self.isPlaying = self.player.timeControlStatus == .playing
                }
                self.updateNowPlayingInfo()
            }
        }
    }

    private func updateNowPlayingInfo() {
        guard let track = currentTrack else { return }
        var info = MPNowPlayingInfoCenter.default().nowPlayingInfo ?? [:]
        info[MPMediaItemPropertyTitle] = track.title
        info[MPMediaItemPropertyArtist] = track.artist
        if !track.album.isEmpty { info[MPMediaItemPropertyAlbumTitle] = track.album }
        info[MPMediaItemPropertyPlaybackDuration] = Double(max(1, durationMs)) / 1000.0
        info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = Double(positionMs) / 1000.0
        info[MPNowPlayingInfoPropertyPlaybackRate] = isPlaying ? 1.0 : 0.0
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    private func updateNowPlayingArtwork(for track: Track) async {
        guard let urlStr = track.artworkUrl, let url = URL(string: urlStr),
              let (data, _) = try? await RemoteEndpoints.sharedSession.data(from: url),
              let image = UIImage(data: data),
              currentTrack?.id == track.id else { return }
        let artwork = MPMediaItemArtwork(boundsSize: image.size) { _ in image }
        var info = MPNowPlayingInfoCenter.default().nowPlayingInfo ?? [:]
        info[MPMediaItemPropertyArtwork] = artwork
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }
}
