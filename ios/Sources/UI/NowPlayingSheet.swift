import SwiftUI
import UIKit

struct NowPlayingSheet: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var downloader: OfflineDownloadManager
    @EnvironmentObject private var coordinator: AppCoordinator
    @Environment(\.dismiss) private var dismiss

    @State private var showLyrics: Bool = false
    @State private var showQueue: Bool = false
    @State private var showSleepTimer: Bool = false
    @State private var isScrubbing: Bool = false
    @State private var scrubFraction: Double = 0

    var body: some View {
        ZStack(alignment: .bottom) {
            AmbientBackdropView(palette: player.ambientPalette)

            if let track = player.currentTrack {
                VStack(spacing: 0) {
                    topBar(track: track)
                        .padding(.horizontal, 20)
                        .padding(.top, 10)
                        .padding(.bottom, 12)

                    if let errorText = player.errorBanner {
                        HStack(spacing: 10) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundStyle(.orange)
                            Text(errorText)
                                .font(PeakRiffFont.body(12.5, weight: .medium))
                                .foregroundStyle(.white)
                                .lineLimit(2)
                            Spacer()
                            Button("Retry") {
                                player.play(track: track, inQueue: player.queue)
                            }
                            .font(PeakRiffFont.body(12.5, weight: .bold))
                            .foregroundStyle(PeakRiffColors.accentMint)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(Color.black.opacity(0.45))
                        )
                        .padding(.horizontal, 20)
                        .padding(.bottom, 10)
                    }

                    if showLyrics {
                        // Compact now-playing strip above full kinetic lyrics
                        HStack(spacing: 12) {
                            TrackArtworkView(urlString: track.artworkUrl, size: 46, cornerRadius: 10)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(track.title)
                                    .font(PeakRiffFont.display(15, weight: .bold))
                                    .foregroundStyle(.white)
                                    .lineLimit(1)
                                Text(track.artist)
                                    .font(PeakRiffFont.body(12.5))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            favoriteButton(track: track)
                        }
                        .padding(.horizontal, 22)
                        .padding(.bottom, 6)

                        KineticLyricsView(
                            accentColor: player.ambientPalette.accentColor,
                            onTapSeek: { ms in player.seek(toMs: ms) }
                        )
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .transition(.opacity)
                    } else {
                        Spacer(minLength: 8)

                        // Large rounded OLED album art with gentle ambient shadow
                        GeometryReader { geo in
                            let side = min(geo.size.width - 48, min(geo.size.height, 340))
                            HStack {
                                Spacer()
                                TrackArtworkView(urlString: track.artworkUrl, size: max(180, side), cornerRadius: 24)
                                    .shadow(color: .black.opacity(0.65), radius: 28, y: 14)
                                    .scaleEffect(player.isPlaying ? 1.0 : 0.94)
                                    .animation(.spring(response: 0.42, dampingFraction: 0.78), value: player.isPlaying)
                                Spacer()
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        .frame(maxHeight: 360)

                        Spacer(minLength: 14)

                        // Title + Artist + Favorite
                        HStack(alignment: .center, spacing: 14) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(track.title)
                                    .font(PeakRiffFont.display(23, weight: .heavy))
                                    .tracking(-0.5)
                                    .foregroundStyle(.white)
                                    .lineLimit(1)

                                Text(track.album.isEmpty ? track.artist : "\(track.artist) · \(track.album)")
                                    .font(PeakRiffFont.body(14.5, weight: .medium))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                    .lineLimit(1)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)

                            favoriteButton(track: track)
                        }
                        .padding(.horizontal, 24)
                        .padding(.bottom, 18)
                    }

                    // Scrubber
                    seekBar
                        .padding(.horizontal, 24)
                        .padding(.bottom, 18)

                    // Primary Transport Controls
                    transportRow
                        .padding(.horizontal, 24)
                        .padding(.bottom, 20)

                    // Clean Borderless Secondary Action Row (soft tonal pill ONLY on active toggles)
                    secondaryActionRow(track: track)
                        .padding(.horizontal, 18)
                        .padding(.bottom, 18)
                }
            } else {
                VStack(spacing: 12) {
                    Text("Nothing playing")
                        .font(PeakRiffFont.display(18, weight: .bold))
                        .foregroundStyle(.white)
                    Button("Close") { dismiss() }
                        .font(PeakRiffFont.body(14, weight: .semibold))
                        .foregroundStyle(PeakRiffColors.accentMint)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }

            if let toast = coordinator.toastMessage {
                Text(toast)
                    .font(PeakRiffFont.body(13, weight: .semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(Color(hex: 0x1B1F2A)))
                    .shadow(color: .black.opacity(0.65), radius: 14, y: 6)
                    .padding(.bottom, 82)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .sheet(isPresented: $showQueue) {
            QueueSheet()
                .environmentObject(player)
                .environmentObject(store)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showSleepTimer) {
            SleepTimerSheet()
                .environmentObject(player)
                .environmentObject(coordinator)
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
        }
    }

    private func topBar(track: Track) -> some View {
        HStack {
            Button {
                dismiss()
            } label: {
                Image(systemName: "chevron.down")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundStyle(.white.opacity(0.88))
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.white.opacity(0.08)))
            }
            .buttonStyle(.plain)

            Spacer()

            HStack(spacing: 6) {
                Image(systemName: "waveform")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(PeakRiffColors.accentMint)
                Text(player.qualityBadge)
                    .font(PeakRiffFont.body(12, weight: .semibold))
                    .foregroundStyle(.white.opacity(0.92))
            }
            .padding(.horizontal, 13)
            .padding(.vertical, 7)
            .background(Capsule().fill(Color.white.opacity(0.08)))

            Spacer()

            Menu {
                Button("Add to Playlist", systemImage: "plus.rectangle.on.folder") {
                    coordinator.promptAddToPlaylist(track)
                }
                if store.isDownloaded(track.id) {
                    Button("Remove Offline Copy", systemImage: "trash", role: .destructive) {
                        store.removeOfflineDownload(trackId: track.id)
                        coordinator.showToast("Removed offline copy")
                    }
                } else {
                    Button("Download Offline", systemImage: "arrow.down.circle") {
                        coordinator.promptDownload(tracks: [track])
                    }
                }
                Button("Sleep Timer", systemImage: "moon.zzz") {
                    showSleepTimer = true
                }
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(.white.opacity(0.88))
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.white.opacity(0.08)))
            }
        }
    }

    private func favoriteButton(track: Track) -> some View {
        let fav = store.isFavorite(track.id)
        return Button {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            let added = store.toggleFavorite(track)
            coordinator.showToast(added ? "Added to Favorites" : "Removed from Favorites")
        } label: {
            Image(systemName: fav ? "heart.fill" : "heart")
                .font(.system(size: 21, weight: .semibold))
                .foregroundStyle(fav ? PeakRiffColors.accentMint : Color.white.opacity(0.80))
                .frame(width: 42, height: 42)
        }
        .buttonStyle(.plain)
    }

    private var seekBar: some View {
        let total = max(1, player.durationMs)
        let displayedFraction = isScrubbing
            ? scrubFraction
            : min(1.0, max(0.0, Double(player.positionMs) / Double(total)))
        let displayedMs = Int64((displayedFraction * Double(player.durationMs)).rounded())

        return VStack(spacing: 8) {
            GeometryReader { geo in
                let width = max(1, geo.size.width)
                ZStack(alignment: .leading) {
                    Capsule()
                        .fill(Color.white.opacity(0.16))
                        .frame(height: isScrubbing ? 6 : 4.5)

                    Capsule()
                        .fill(
                            LinearGradient(
                                colors: [player.ambientPalette.accentColor, PeakRiffColors.accentMint],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                        )
                        .frame(width: width * displayedFraction, height: isScrubbing ? 6 : 4.5)

                    Circle()
                        .fill(Color.white)
                        .frame(width: isScrubbing ? 16 : 11, height: isScrubbing ? 16 : 11)
                        .offset(x: max(0, min(width - (isScrubbing ? 16 : 11), width * displayedFraction - (isScrubbing ? 8 : 5.5))))
                        .shadow(color: .black.opacity(0.45), radius: 4, y: 1)
                }
                .frame(maxHeight: .infinity)
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            isScrubbing = true
                            scrubFraction = min(1.0, max(0.0, value.location.x / width))
                        }
                        .onEnded { value in
                            let finalFraction = min(1.0, max(0.0, value.location.x / width))
                            let targetMs = Int64((finalFraction * Double(player.durationMs)).rounded())
                            player.seek(toMs: targetMs)
                            isScrubbing = false
                        }
                )
            }
            .frame(height: 24)

            HStack {
                Text(DurationFormatting.format(ms: displayedMs))
                    .font(PeakRiffFont.body(12, weight: .medium))
                    .monospacedDigit()
                    .foregroundStyle(PeakRiffColors.textSecondary)
                Spacer()
                Text(DurationFormatting.format(ms: player.durationMs))
                    .font(PeakRiffFont.body(12, weight: .medium))
                    .monospacedDigit()
                    .foregroundStyle(PeakRiffColors.textSecondary)
            }
        }
    }

    private var transportRow: some View {
        HStack(spacing: 0) {
            Button {
                player.toggleShuffle()
            } label: {
                Image(systemName: "shuffle")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(player.shuffleEnabled ? PeakRiffColors.accentMint : Color.white.opacity(0.68))
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)

            Spacer()

            Button {
                player.skipPrevious()
            } label: {
                Image(systemName: "backward.fill")
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 52, height: 52)
            }
            .buttonStyle(.plain)

            Spacer()

            SquirclePlayButton(
                isPlaying: player.isPlaying,
                isBuffering: player.isBuffering,
                size: 68,
                accent: player.ambientPalette.accentColor
            ) {
                UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                player.togglePlayPause()
            }

            Spacer()

            Button {
                player.skipNext()
            } label: {
                Image(systemName: "forward.fill")
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: 52, height: 52)
            }
            .buttonStyle(.plain)

            Spacer()

            Button {
                player.cycleRepeatMode()
            } label: {
                let icon = player.repeatMode == .one ? "repeat.1" : "repeat"
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(player.repeatMode != .off ? PeakRiffColors.accentMint : Color.white.opacity(0.68))
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
        }
    }

    private func secondaryActionRow(track: Track) -> some View {
        let sleepActive = player.sleepTimerEndDate != nil || player.sleepStopAtTrackEnd
        let downloaded = store.isDownloaded(track.id)

        return HStack(spacing: 6) {
            borderlessAction(
                icon: "quote.bubble",
                title: "Lyrics",
                active: showLyrics
            ) {
                withAnimation(.easeInOut(duration: 0.22)) {
                    showLyrics.toggle()
                }
            }

            borderlessAction(
                icon: "list.bullet",
                title: "Queue (\(player.queue.count))",
                active: false
            ) {
                showQueue = true
            }

            borderlessAction(
                icon: "moon.zzz",
                title: sleepActive ? "Sleep On" : "Sleep",
                active: sleepActive
            ) {
                showSleepTimer = true
            }

            borderlessAction(
                icon: downloaded ? "checkmark.circle.fill" : "arrow.down.circle",
                title: downloaded ? "Saved" : "Save",
                active: downloaded
            ) {
                if downloaded {
                    coordinator.showToast("Saved for offline playback")
                } else {
                    coordinator.promptDownload(tracks: [track])
                }
            }

            borderlessAction(
                icon: "plus.rectangle.on.folder",
                title: "List",
                active: false
            ) {
                coordinator.promptAddToPlaylist(track)
            }
        }
    }

    private func borderlessAction(icon: String, title: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 5) {
                Image(systemName: icon)
                    .font(.system(size: 16, weight: .semibold))
                Text(title)
                    .font(PeakRiffFont.body(11, weight: .semibold))
                    .lineLimit(1)
            }
            .foregroundStyle(active ? PeakRiffColors.accentMint : Color.white.opacity(0.76))
            .frame(maxWidth: .infinity)
            .padding(.vertical, 9)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .fill(active ? Color.white.opacity(0.11) : Color.clear)
            )
        }
        .buttonStyle(.plain)
    }
}
