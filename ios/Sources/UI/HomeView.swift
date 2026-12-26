import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator

    let onOpenSearch: () -> Void

    @State private var homeSections: [CatalogSection] = []
    @State private var tasteMixTracks: [Track] = []
    @State private var isLoading: Bool = false
    @State private var hasLoadedOnce: Bool = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 26) {
                compactHeader

                // Recently Played quick 2-column pills
                if !store.recentTracks.isEmpty {
                    VStack(alignment: .leading, spacing: 12) {
                        sectionHeader(title: "Recently Played", subtitle: nil, tracks: Array(store.recentTracks.prefix(6)))
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                            ForEach(Array(store.recentTracks.prefix(6))) { track in
                                Button {
                                    player.play(track: track, inQueue: store.recentTracks)
                                } label: {
                                    HStack(spacing: 10) {
                                        TrackArtworkView(urlString: track.artworkUrl, size: 42, cornerRadius: 10)
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(track.title)
                                                .font(PeakRiffFont.display(13, weight: .semibold))
                                                .foregroundStyle(.white)
                                                .lineLimit(1)
                                            Text(track.artist)
                                                .font(PeakRiffFont.body(11.5))
                                                .foregroundStyle(PeakRiffColors.textSecondary)
                                                .lineLimit(1)
                                        }
                                        Spacer(minLength: 0)
                                    }
                                    .padding(8)
                                    .background(
                                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                                            .fill(PeakRiffColors.surfaceTonal)
                                    )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }

                // Personalized "You Like" shelf based on taste + listening history
                if !tasteMixTracks.isEmpty {
                    trackCarouselSection(
                        title: "You Like",
                        subtitle: "Tuned to your taste & plays",
                        tracks: tasteMixTracks
                    )
                }

                // Most Played on this device
                if !store.stats.mostPlayed.isEmpty {
                    let topTracks = store.stats.mostPlayed.map(\.track)
                    VStack(alignment: .leading, spacing: 12) {
                        sectionHeader(title: "Most Played", subtitle: "Your top songs on this device", tracks: topTracks)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 14) {
                                ForEach(Array(store.stats.mostPlayed.enumerated()), id: \.element.track.id) { idx, entry in
                                    Button {
                                        player.play(track: entry.track, inQueue: topTracks)
                                    } label: {
                                        VStack(alignment: .leading, spacing: 8) {
                                            ZStack(alignment: .topLeading) {
                                                TrackArtworkView(urlString: entry.track.artworkUrl, size: 144, cornerRadius: 18)
                                                Text("#\(idx + 1)")
                                                    .font(PeakRiffFont.display(11, weight: .bold))
                                                    .foregroundStyle(.white)
                                                    .padding(.horizontal, 8)
                                                    .padding(.vertical, 4)
                                                    .background(Capsule().fill(Color.black.opacity(0.72)))
                                                    .padding(8)
                                            }
                                            Text(entry.track.title)
                                                .font(PeakRiffFont.display(13.5, weight: .bold))
                                                .foregroundStyle(.white)
                                                .lineLimit(1)
                                                .frame(width: 144, alignment: .leading)
                                            Text("\(entry.count) \(entry.count == 1 ? "play" : "plays")")
                                                .font(PeakRiffFont.body(12))
                                                .foregroundStyle(PeakRiffColors.textSecondary)
                                        }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, 20)
                        }
                        .padding(.horizontal, -20)
                    }
                }

                // Live Catalog Shelves
                if isLoading && homeSections.isEmpty && tasteMixTracks.isEmpty {
                    HStack(spacing: 12) {
                        ProgressView().tint(PeakRiffColors.accentIndigo)
                        Text("Loading personalized mix…")
                            .font(PeakRiffFont.body(14))
                            .foregroundStyle(PeakRiffColors.textSecondary)
                    }
                    .padding(.vertical, 32)
                }

                ForEach(homeSections) { section in
                    trackCarouselSection(
                        title: section.title,
                        subtitle: section.subtitle.isEmpty ? nil : section.subtitle,
                        tracks: section.tracks
                    )
                }

                Spacer(minLength: player.currentTrack != nil ? 170 : 100)
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)
        }
        .refreshable {
            await refreshHome(force: true)
        }
        .task {
            if !hasLoadedOnce {
                await refreshHome(force: false)
            }
        }
    }

    private var compactHeader: some View {
        HStack(spacing: 12) {
            PeakRiffLogoGlyph(size: 34)

            VStack(alignment: .leading, spacing: 1) {
                Text("PeakRiff")
                    .font(PeakRiffFont.display(22, weight: .heavy))
                    .tracking(-0.5)
                    .foregroundStyle(.white)
                Text(dynamicGreeting)
                    .font(PeakRiffFont.body(12, weight: .medium))
                    .foregroundStyle(PeakRiffColors.textSecondary)
            }

            Spacer()

            Button {
                Task { await refreshHome(force: true) }
            } label: {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(.white.opacity(0.86))
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(PeakRiffColors.surfaceTonal))
            }
            .buttonStyle(.plain)

            Button(action: onOpenSearch) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(.white.opacity(0.86))
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(PeakRiffColors.surfaceTonal))
            }
            .buttonStyle(.plain)
        }
    }

    private var dynamicGreeting: String {
        let hour = Calendar.current.component(.hour, from: Date())
        switch hour {
        case 5..<12: return "Good morning"
        case 12..<17: return "Good afternoon"
        case 17..<22: return "Good evening"
        default: return "Night session"
        }
    }

    private func sectionHeader(title: String, subtitle: String?, tracks: [Track]) -> some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(PeakRiffFont.display(20, weight: .bold))
                    .tracking(-0.4)
                    .foregroundStyle(.white)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(PeakRiffFont.body(12.5))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                }
            }
            Spacer()
            if !tracks.isEmpty {
                Button {
                    coordinator.promptDownload(tracks: tracks)
                } label: {
                    Image(systemName: "arrow.down.circle")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                        .frame(width: 34, height: 34)
                }
                .buttonStyle(.plain)

                Button {
                    if let first = tracks.first {
                        player.play(track: first, inQueue: tracks)
                    }
                } label: {
                    Image(systemName: "play.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white)
                        .frame(width: 34, height: 34)
                        .background(Circle().fill(PeakRiffColors.surfaceTonal))
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func trackCarouselSection(title: String, subtitle: String?, tracks: [Track]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionHeader(title: title, subtitle: subtitle, tracks: tracks)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 14) {
                    ForEach(tracks) { track in
                        Button {
                            player.play(track: track, inQueue: tracks)
                        } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                TrackArtworkView(urlString: track.artworkUrl, size: 144, cornerRadius: 18)
                                Text(track.title)
                                    .font(PeakRiffFont.display(13.5, weight: .bold))
                                    .foregroundStyle(.white)
                                    .lineLimit(1)
                                    .frame(width: 144, alignment: .leading)
                                Text(track.artist)
                                    .font(PeakRiffFont.body(12))
                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                    .lineLimit(1)
                                    .frame(width: 144, alignment: .leading)
                            }
                        }
                        .buttonStyle(.plain)
                        .contextMenu {
                            Button("Play Next", systemImage: "text.insert") {
                                player.enqueueNext(track)
                                coordinator.showToast("Added to Up Next")
                            }
                            Button(store.isFavorite(track.id) ? "Remove Favorite" : "Add to Favorites", systemImage: "heart") {
                                let fav = store.toggleFavorite(track)
                                coordinator.showToast(fav ? "Added to Favorites" : "Removed from Favorites")
                            }
                            Button("Add to Playlist", systemImage: "plus.rectangle.on.folder") {
                                coordinator.promptAddToPlaylist(track)
                            }
                            Button("Download Offline", systemImage: "arrow.down.circle") {
                                coordinator.promptDownload(tracks: [track])
                            }
                        }
                    }
                }
                .padding(.horizontal, 20)
            }
            .padding(.horizontal, -20)
        }
    }

    private func refreshHome(force: Bool) async {
        if isLoading { return }
        isLoading = true
        defer {
            isLoading = false
            hasLoadedOnce = true
        }

        let primaryGenre = TasteGenreOption.defaults.first { store.selectedGenreIds.contains($0.id) }
            ?? TasteGenreOption.defaults[0]

        let tasteQuery: String
        if let top = store.stats.mostPlayed.first?.track {
            tasteQuery = "\(top.artist) \(primaryGenre.title)"
        } else {
            tasteQuery = primaryGenre.searchQuery
        }

        async let tasteTask = try? CatalogClient.shared.searchTracks(query: tasteQuery, limit: 14)
        async let homeTask = try? CatalogClient.shared.loadHomeSections()

        let fetchedTaste = await tasteTask ?? []
        let fetchedSections = await homeTask ?? []

        if !fetchedTaste.isEmpty {
            tasteMixTracks = fetchedTaste
        }
        if !fetchedSections.isEmpty {
            homeSections = fetchedSections
        }
    }
}
