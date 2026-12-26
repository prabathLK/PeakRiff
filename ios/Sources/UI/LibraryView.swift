import SwiftUI

private enum LibraryFilter: String, CaseIterable, Identifiable {
    case favorites = "Favorites"
    case offline = "Offline"
    case playlists = "Playlists"
    case stats = "Stats"

    var id: String { rawValue }
}

struct LibraryView: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator

    @State private var filter: LibraryFilter = .favorites
    @State private var showCreatePlaylist: Bool = false
    @State private var newPlaylistName: String = ""
    @State private var selectedPlaylist: UserPlaylist?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("Library")
                    .font(PeakRiffFont.display(26, weight: .heavy))
                    .tracking(-0.5)
                    .foregroundStyle(.white)
                Spacer()
                Button {
                    newPlaylistName = ""
                    showCreatePlaylist = true
                } label: {
                    Label("New", systemImage: "plus")
                        .font(PeakRiffFont.body(13, weight: .semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 13)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(PeakRiffColors.surfaceTonal))
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)

            // Clean borderless horizontal filter pills (native music app feel, zero AI dashboard boxes)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(LibraryFilter.allCases) { item in
                        let active = filter == item
                        Button {
                            withAnimation(.easeOut(duration: 0.18)) { filter = item }
                        } label: {
                            Text(pillTitle(for: item))
                                .font(PeakRiffFont.display(13.5, weight: .semibold))
                                .foregroundStyle(active ? .black : PeakRiffColors.textSecondary)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 9)
                                .background(
                                    Capsule()
                                        .fill(active ? Color.white : PeakRiffColors.surfaceTonal)
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 20)
            }

            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 14) {
                    switch filter {
                    case .favorites:
                        trackCollectionBody(
                            tracks: store.favoriteTracks,
                            emptyTitle: "No favorite songs yet",
                            emptySub: "Tap the heart icon on any track to save it here."
                        )
                    case .offline:
                        trackCollectionBody(
                            tracks: store.offlineTracks,
                            emptyTitle: "No offline downloads",
                            emptySub: "Download tracks or entire playlists in AAC / M4A for offline listening."
                        )
                    case .playlists:
                        playlistsBody
                    case .stats:
                        localStatsBody
                    }

                    Spacer(minLength: player.currentTrack != nil ? 170 : 100)
                }
                .padding(.horizontal, 20)
                .padding(.top, 4)
            }
        }
        .alert("New Playlist", isPresented: $showCreatePlaylist) {
            TextField("Playlist name", text: $newPlaylistName)
            Button("Cancel", role: .cancel) {}
            Button("Create") {
                _ = store.createPlaylist(name: newPlaylistName)
                coordinator.showToast("Playlist created")
            }
        }
        .sheet(item: $selectedPlaylist) { pl in
            PlaylistDetailSheet(playlistId: pl.id)
                .environmentObject(store)
                .environmentObject(player)
                .environmentObject(coordinator)
        }
    }

    private func pillTitle(for item: LibraryFilter) -> String {
        switch item {
        case .favorites: return "Favorites (\(store.favoriteTracks.count))"
        case .offline: return "Offline (\(store.offlineTracks.count))"
        case .playlists: return "Playlists (\(store.playlists.count))"
        case .stats: return "Local Stats"
        }
    }

    @ViewBuilder
    private func trackCollectionBody(tracks: [Track], emptyTitle: String, emptySub: String) -> some View {
        if tracks.isEmpty {
            VStack(spacing: 8) {
                Text(emptyTitle)
                    .font(PeakRiffFont.display(17, weight: .bold))
                    .foregroundStyle(.white)
                Text(emptySub)
                    .font(PeakRiffFont.body(13.5))
                    .foregroundStyle(PeakRiffColors.textSecondary)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 48)
        } else {
            HStack(spacing: 10) {
                Button {
                    if let first = tracks.first {
                        player.play(track: first, inQueue: tracks)
                    }
                } label: {
                    Label("Play All", systemImage: "play.fill")
                        .font(PeakRiffFont.display(14, weight: .bold))
                        .foregroundStyle(.black)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                        .background(Capsule().fill(PeakRiffColors.accentMint))
                }
                .buttonStyle(.plain)

                if filter != .offline {
                    Button {
                        coordinator.promptDownload(tracks: tracks)
                    } label: {
                        Label("Download All", systemImage: "arrow.down.circle")
                            .font(PeakRiffFont.body(13.5, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                            .background(Capsule().fill(PeakRiffColors.surfaceTonal))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.bottom, 4)

            LazyVStack(spacing: 6) {
                ForEach(tracks) { track in
                    PeakRiffTrackRow(track: track, queue: tracks)
                }
            }
        }
    }

    @ViewBuilder
    private var playlistsBody: some View {
        if store.playlists.isEmpty {
            VStack(spacing: 8) {
                Text("No playlists yet")
                    .font(PeakRiffFont.display(17, weight: .bold))
                    .foregroundStyle(.white)
                Text("Tap New above to organize your favorite mixes and download entire lists offline.")
                    .font(PeakRiffFont.body(13.5))
                    .foregroundStyle(PeakRiffColors.textSecondary)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 48)
        } else {
            LazyVStack(spacing: 8) {
                ForEach(store.playlists) { pl in
                    let tracks = store.tracks(in: pl)
                    Button {
                        selectedPlaylist = pl
                    } label: {
                        HStack(spacing: 14) {
                            TrackArtworkView(urlString: tracks.first?.artworkUrl, size: 54, cornerRadius: 13)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(pl.name)
                                    .font(PeakRiffFont.display(15.5, weight: .bold))
                                    .foregroundStyle(.white)
                                Text("\(tracks.count) \(tracks.count == 1 ? "song" : "songs")")
                                    .font(PeakRiffFont.body(12.5))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(PeakRiffColors.textMuted)
                        }
                        .padding(10)
                        .background(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(PeakRiffColors.surfaceTonal)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    private var localStatsBody: some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 14) {
                Text("100% On-Device Listening Stats")
                    .font(PeakRiffFont.display(16, weight: .bold))
                    .foregroundStyle(.white)

                HStack(spacing: 0) {
                    statMetric(value: "\(store.stats.todayPlays)", label: "Today")
                    statMetric(value: "\(store.stats.monthPlays)", label: "This Month")
                    statMetric(value: "\(store.stats.lifetimePlays)", label: "Lifetime")
                }
            }
            .padding(18)
            .background(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(PeakRiffColors.surfaceTonal)
            )

            if !store.stats.mostPlayed.isEmpty {
                Text("Top Played Tracks")
                    .font(PeakRiffFont.display(17, weight: .bold))
                    .foregroundStyle(.white)

                let allTop = store.stats.mostPlayed.map(\.track)
                ForEach(Array(store.stats.mostPlayed.enumerated()), id: \.element.track.id) { idx, entry in
                    HStack(spacing: 12) {
                        Text("\(idx + 1)")
                            .font(PeakRiffFont.display(14, weight: .bold))
                            .foregroundStyle(idx == 0 ? PeakRiffColors.accentMint : PeakRiffColors.textSecondary)
                            .frame(width: 24)
                        TrackArtworkView(urlString: entry.track.artworkUrl, size: 46, cornerRadius: 10)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(entry.track.title)
                                .font(PeakRiffFont.display(14.5, weight: .semibold))
                                .foregroundStyle(.white)
                                .lineLimit(1)
                            Text(entry.track.artist)
                                .font(PeakRiffFont.body(12.5))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                                .lineLimit(1)
                        }
                        Spacer()
                        Text("\(entry.count)×")
                            .font(PeakRiffFont.display(13.5, weight: .bold))
                            .foregroundStyle(PeakRiffColors.accentIndigo)
                    }
                    .padding(.vertical, 6)
                    .contentShape(Rectangle())
                    .onTapGesture {
                        player.play(track: entry.track, inQueue: allTop)
                    }
                }
            }
        }
    }

    private func statMetric(value: String, label: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(PeakRiffFont.display(26, weight: .heavy))
                .foregroundStyle(.white)
            Text(label)
                .font(PeakRiffFont.body(12))
                .foregroundStyle(PeakRiffColors.textSecondary)
        }
        .frame(maxWidth: .infinity)
    }
}

private struct PlaylistDetailSheet: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator
    @Environment(\.dismiss) private var dismiss

    let playlistId: String

    var body: some View {
        let playlist = store.playlists.first(where: { $0.id == playlistId })
        let tracks = playlist.map { store.tracks(in: $0) } ?? []

        NavigationStack {
            ZStack {
                PeakRiffColors.background.ignoresSafeArea()
                ScrollView(showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 14) {
                        if !tracks.isEmpty {
                            HStack(spacing: 10) {
                                Button {
                                    player.play(track: tracks[0], inQueue: tracks)
                                    dismiss()
                                } label: {
                                    Label("Play List", systemImage: "play.fill")
                                        .font(PeakRiffFont.display(14, weight: .bold))
                                        .foregroundStyle(.black)
                                        .padding(.horizontal, 18)
                                        .padding(.vertical, 10)
                                        .background(Capsule().fill(PeakRiffColors.accentMint))
                                }
                                .buttonStyle(.plain)

                                Button {
                                    coordinator.promptDownload(tracks: tracks)
                                } label: {
                                    Label("Download All", systemImage: "arrow.down.circle")
                                        .font(PeakRiffFont.body(13.5, weight: .semibold))
                                        .foregroundStyle(.white)
                                        .padding(.horizontal, 16)
                                        .padding(.vertical, 10)
                                        .background(Capsule().fill(PeakRiffColors.surfaceTonal))
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        ForEach(tracks) { track in
                            PeakRiffTrackRow(track: track, queue: tracks)
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle(playlist?.name ?? "Playlist")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Delete", role: .destructive) {
                        store.deletePlaylist(id: playlistId)
                        dismiss()
                    }
                    .foregroundStyle(.red)
                }
                ToolbarItem(placement: .topBarLeading) {
                    Button("Close") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}
