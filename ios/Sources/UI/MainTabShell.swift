import SwiftUI

enum PeakRiffTab: Int, CaseIterable, Identifiable {
    case home = 0
    case explore = 1
    case library = 2
    case settings = 3

    var id: Int { rawValue }

    var title: String {
        switch self {
        case .home: return "Home"
        case .explore: return "Explore"
        case .library: return "Library"
        case .settings: return "Settings"
        }
    }

    var icon: String {
        switch self {
        case .home: return "house.fill"
        case .explore: return "magnifyingglass"
        case .library: return "music.note.list"
        case .settings: return "gearshape.fill"
        }
    }
}

struct MainTabShell: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var downloader: OfflineDownloadManager
    @EnvironmentObject private var coordinator: AppCoordinator

    @State private var selectedTab: PeakRiffTab = .home

    var body: some View {
        ZStack(alignment: .bottom) {
            AmbientBackdropView(palette: player.ambientPalette)

            // Keep all 4 tabs alive so Search / Home never refresh when switching tabs!
            ZStack {
                HomeView(onOpenSearch: { selectedTab = .explore })
                    .opacity(selectedTab == .home ? 1 : 0)
                    .allowsHitTesting(selectedTab == .home)

                ExploreView()
                    .opacity(selectedTab == .explore ? 1 : 0)
                    .allowsHitTesting(selectedTab == .explore)

                LibraryView()
                    .opacity(selectedTab == .library ? 1 : 0)
                    .allowsHitTesting(selectedTab == .library)

                SettingsView()
                    .opacity(selectedTab == .settings ? 1 : 0)
                    .allowsHitTesting(selectedTab == .settings)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            VStack(spacing: 10) {
                // Clean toast positioned above bottom controls (never overlapping buttons)
                if let toast = coordinator.toastMessage {
                    Text(toast)
                        .font(PeakRiffFont.body(13, weight: .semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(Capsule().fill(Color(hex: 0x1B1F2A)))
                        .shadow(color: .black.opacity(0.6), radius: 14, y: 6)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }

                // Non-intrusive side download progress pill showing live KB/MB
                if let active = downloader.activeDownloads.first {
                    HStack {
                        Spacer()
                        HStack(spacing: 10) {
                            if active.isCompleted {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundStyle(PeakRiffColors.accentMint)
                            } else if active.errorMessage != nil {
                                Image(systemName: "exclamationmark.triangle.fill")
                                    .foregroundStyle(.orange)
                            } else {
                                ProgressView()
                                    .scaleEffect(0.8)
                                    .tint(PeakRiffColors.accentMint)
                            }
                            VStack(alignment: .leading, spacing: 2) {
                                Text(active.track.title)
                                    .font(PeakRiffFont.display(12, weight: .semibold))
                                    .foregroundStyle(.white)
                                    .lineLimit(1)
                                Text(active.errorMessage ?? "\(active.statusText) · \(active.formattedTransfer)")
                                    .font(PeakRiffFont.body(11))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                    .lineLimit(1)
                            }
                            if downloader.activeCount > 1 {
                                Text("+\(downloader.activeCount - 1)")
                                    .font(PeakRiffFont.body(11, weight: .bold))
                                    .foregroundStyle(PeakRiffColors.accentMint)
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 9)
                        .frame(maxWidth: 260, alignment: .leading)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(Color(hex: 0x131620).opacity(0.96))
                        )
                        .shadow(color: .black.opacity(0.6), radius: 12, y: 4)
                    }
                    .padding(.horizontal, 16)
                    .transition(.move(edge: .trailing).combined(with: .opacity))
                }

                // Floating Mini-Player
                if let track = player.currentTrack {
                    FloatingMiniPlayerBar(track: track) {
                        coordinator.isNowPlayingPresented = true
                    }
                    .padding(.horizontal, 14)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                }

                // Floating Pill Navigation Bar
                floatingPillTabBar
                    .padding(.horizontal, 16)
                    .padding(.bottom, 6)
            }
        }
        .fullScreenCover(isPresented: $coordinator.isNowPlayingPresented) {
            NowPlayingSheet()
                .environmentObject(store)
                .environmentObject(player)
                .environmentObject(downloader)
                .environmentObject(coordinator)
        }
        .sheet(isPresented: Binding(
            get: { coordinator.pendingDownloadTracks != nil },
            set: { if !$0 { coordinator.pendingDownloadTracks = nil } }
        )) {
            if let tracks = coordinator.pendingDownloadTracks {
                DownloadQualityPickerSheet(tracks: tracks, initialQuality: store.preferredQuality) { quality in
                    downloader.enqueuePlaylist(tracks: tracks, quality: quality, store: store)
                    coordinator.pendingDownloadTracks = nil
                    coordinator.showToast(tracks.count == 1 ? "Downloading \(tracks[0].title)" : "Queued \(tracks.count) tracks for offline")
                }
                .presentationDetents([.medium])
                .presentationDragIndicator(.visible)
            }
        }
        .sheet(isPresented: Binding(
            get: { coordinator.pendingPlaylistTrack != nil },
            set: { if !$0 { coordinator.pendingPlaylistTrack = nil } }
        )) {
            if let track = coordinator.pendingPlaylistTrack {
                AddToPlaylistSheet(track: track)
                    .environmentObject(store)
                    .environmentObject(coordinator)
                    .presentationDetents([.medium, .large])
                    .presentationDragIndicator(.visible)
            }
        }
    }

    private var floatingPillTabBar: some View {
        HStack(spacing: 4) {
            ForEach(PeakRiffTab.allCases) { tab in
                let active = selectedTab == tab
                Button {
                    withAnimation(.spring(response: 0.28, dampingFraction: 0.82)) {
                        selectedTab = tab
                    }
                } label: {
                    VStack(spacing: 4) {
                        Image(systemName: tab.icon)
                            .font(.system(size: 17, weight: active ? .bold : .medium))
                        Text(tab.title)
                            .font(PeakRiffFont.body(10.5, weight: active ? .semibold : .medium))
                    }
                    .foregroundStyle(active ? .white : PeakRiffColors.textSecondary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 9)
                    .background(
                        Capsule()
                            .fill(active ? Color.white.opacity(0.11) : Color.clear)
                    )
                }
                .buttonStyle(.plain)
            }
        }
        .padding(6)
        .background(
            Capsule()
                .fill(Color(hex: 0x0E1017).opacity(0.96))
                .shadow(color: .black.opacity(0.85), radius: 20, y: 10)
        )
    }
}

private struct FloatingMiniPlayerBar: View {
    @EnvironmentObject private var player: AudioPlayerController

    let track: Track
    let onExpand: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                TrackArtworkView(urlString: track.artworkUrl, size: 44, cornerRadius: 11)

                VStack(alignment: .leading, spacing: 2) {
                    Text(track.title)
                        .font(PeakRiffFont.display(14, weight: .bold))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    Text("\(track.artist) · \(player.qualityBadge)")
                        .font(PeakRiffFont.body(12))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                        .lineLimit(1)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                SquirclePlayButton(
                    isPlaying: player.isPlaying,
                    isBuffering: player.isBuffering,
                    size: 40,
                    accent: player.ambientPalette.accentColor
                ) {
                    player.togglePlayPause()
                }

                Button {
                    player.skipNext()
                } label: {
                    Image(systemName: "forward.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.white.opacity(0.88))
                        .frame(width: 34, height: 34)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .contentShape(Rectangle())
            .onTapGesture(perform: onExpand)

            // Subtle progress bar along the bottom edge
            GeometryReader { geo in
                let fraction = player.durationMs > 0
                    ? min(1.0, max(0.0, Double(player.positionMs) / Double(player.durationMs)))
                    : 0.0
                ZStack(alignment: .leading) {
                    Rectangle().fill(Color.white.opacity(0.08))
                    Rectangle()
                        .fill(
                            LinearGradient(
                                colors: [player.ambientPalette.accentColor, PeakRiffColors.accentMint],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                        )
                        .frame(width: geo.size.width * fraction)
                }
            }
            .frame(height: 2.5)
        }
        .background(
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(Color(hex: 0x131620).opacity(0.96))
        )
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        .shadow(color: .black.opacity(0.75), radius: 18, y: 8)
    }
}
