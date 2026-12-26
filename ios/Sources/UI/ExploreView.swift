import SwiftUI

struct ExploreView: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator

    @State private var query: String = ""
    @State private var results: [Track] = []
    @State private var isSearching: Bool = false
    @State private var errorMessage: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Explore")
                .font(PeakRiffFont.display(26, weight: .heavy))
                .tracking(-0.5)
                .foregroundStyle(.white)
                .padding(.horizontal, 20)
                .padding(.top, 12)

            // Search Pill Bar
            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(PeakRiffColors.textSecondary)

                TextField("Search songs, artists, phonk, albums…", text: $query)
                    .font(PeakRiffFont.body(15))
                    .foregroundStyle(.white)
                    .submitLabel(.search)
                    .autocorrectionDisabled()
                    .onSubmit {
                        runSearch(query)
                    }

                if !query.isEmpty {
                    Button {
                        query = ""
                        results = []
                        errorMessage = nil
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(PeakRiffColors.textMuted)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(Capsule().fill(PeakRiffColors.surfaceTonal))
            .padding(.horizontal, 20)

            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 20) {
                    if results.isEmpty && !isSearching {
                        // Last 5 Recent Searches (local only)
                        if !store.recentSearches.isEmpty {
                            VStack(alignment: .leading, spacing: 10) {
                                Text("Recent Searches")
                                    .font(PeakRiffFont.display(16, weight: .bold))
                                    .foregroundStyle(.white)

                                ForEach(store.recentSearches, id: \.self) { recent in
                                    HStack {
                                        Button {
                                            query = recent
                                            runSearch(recent)
                                        } label: {
                                            HStack(spacing: 10) {
                                                Image(systemName: "clock.arrow.circlepath")
                                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                                Text(recent)
                                                    .font(PeakRiffFont.body(14.5))
                                                    .foregroundStyle(.white)
                                                Spacer()
                                            }
                                            .contentShape(Rectangle())
                                        }
                                        .buttonStyle(.plain)

                                        Button {
                                            store.removeSearchQuery(recent)
                                        } label: {
                                            Image(systemName: "xmark")
                                                .font(.system(size: 12, weight: .semibold))
                                                .foregroundStyle(PeakRiffColors.textMuted)
                                                .frame(width: 28, height: 28)
                                        }
                                        .buttonStyle(.plain)
                                    }
                                    .padding(.vertical, 6)
                                }
                            }
                        }

                        // Genre Quick Discovery Chips
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Browse Genres")
                                .font(PeakRiffFont.display(16, weight: .bold))
                                .foregroundStyle(.white)

                            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) {
                                ForEach(TasteGenreOption.defaults) { genre in
                                    Button {
                                        query = genre.title
                                        runSearch(genre.searchQuery)
                                    } label: {
                                        HStack {
                                            Text(genre.title)
                                                .font(PeakRiffFont.display(14, weight: .semibold))
                                                .foregroundStyle(.white)
                                                .lineLimit(1)
                                            Spacer()
                                            Image(systemName: "arrow.up.right")
                                                .font(.system(size: 12, weight: .semibold))
                                                .foregroundStyle(PeakRiffColors.textMuted)
                                        }
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 14)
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

                    if isSearching {
                        HStack(spacing: 12) {
                            ProgressView().tint(PeakRiffColors.accentIndigo)
                            Text("Searching…")
                                .font(PeakRiffFont.body(14))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                        }
                        .padding(.top, 20)
                    }

                    if let errorMessage {
                        Text(errorMessage)
                            .font(PeakRiffFont.body(13.5))
                            .foregroundStyle(.orange)
                    }

                    if !results.isEmpty {
                        HStack {
                            Text("Results (\(results.count))")
                                .font(PeakRiffFont.display(16, weight: .bold))
                                .foregroundStyle(.white)
                            Spacer()
                            Button {
                                coordinator.promptDownload(tracks: results)
                            } label: {
                                Label("Download List", systemImage: "arrow.down.circle")
                                    .font(PeakRiffFont.body(12.5, weight: .semibold))
                                    .foregroundStyle(PeakRiffColors.accentMint)
                            }
                            .buttonStyle(.plain)
                        }

                        LazyVStack(spacing: 6) {
                            ForEach(results) { track in
                                PeakRiffTrackRow(track: track, queue: results)
                            }
                        }
                    }

                    Spacer(minLength: player.currentTrack != nil ? 170 : 100)
                }
                .padding(.horizontal, 20)
                .padding(.top, 4)
            }
        }
    }

    private func runSearch(_ text: String) {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        store.recordSearchQuery(trimmed)
        isSearching = true
        errorMessage = nil

        Task {
            do {
                let found = try await CatalogClient.shared.searchTracks(query: trimmed, limit: 28)
                results = found
                if found.isEmpty {
                    errorMessage = "No tracks found for \"\(trimmed)\""
                }
            } catch {
                errorMessage = error.localizedDescription
            }
            isSearching = false
        }
    }
}

struct PeakRiffTrackRow: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator

    let track: Track
    let queue: [Track]

    var body: some View {
        let isCurrent = player.currentTrack?.id == track.id
        HStack(spacing: 12) {
            TrackArtworkView(urlString: track.artworkUrl, size: 50, cornerRadius: 11)

            VStack(alignment: .leading, spacing: 3) {
                Text(track.title)
                    .font(PeakRiffFont.display(14.5, weight: .semibold))
                    .foregroundStyle(isCurrent ? PeakRiffColors.accentMint : .white)
                    .lineLimit(1)

                HStack(spacing: 6) {
                    if store.isDownloaded(track.id) {
                        Image(systemName: "arrow.down.circle.fill")
                            .font(.system(size: 11))
                            .foregroundStyle(PeakRiffColors.accentMint)
                    }
                    Text(track.artist)
                        .font(PeakRiffFont.body(12.5))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                        .lineLimit(1)
                    if track.durationMs > 0 {
                        Text("· \(DurationFormatting.format(ms: track.durationMs))")
                            .font(PeakRiffFont.body(12))
                            .foregroundStyle(PeakRiffColors.textMuted)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
            .onTapGesture {
                player.play(track: track, inQueue: queue)
            }

            Menu {
                Button("Play Next", systemImage: "text.insert") {
                    player.enqueueNext(track)
                    coordinator.showToast("Added to Up Next")
                }
                Button(store.isFavorite(track.id) ? "Remove Favorite" : "Add to Favorites", systemImage: store.isFavorite(track.id) ? "heart.slash" : "heart") {
                    let added = store.toggleFavorite(track)
                    coordinator.showToast(added ? "Added to Favorites" : "Removed from Favorites")
                }
                Button("Add to Playlist", systemImage: "plus.rectangle.on.folder") {
                    coordinator.promptAddToPlaylist(track)
                }
                if store.isDownloaded(track.id) {
                    Button("Remove Offline File", systemImage: "trash", role: .destructive) {
                        store.removeOfflineDownload(trackId: track.id)
                        coordinator.showToast("Removed offline copy")
                    }
                } else {
                    Button("Download Offline", systemImage: "arrow.down.circle") {
                        coordinator.promptDownload(tracks: [track])
                    }
                }
            } label: {
                Image(systemName: "ellipsis")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(PeakRiffColors.textSecondary)
                    .frame(width: 34, height: 34)
            }
        }
        .padding(.vertical, 6)
        .padding(.horizontal, 6)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(isCurrent ? Color.white.opacity(0.06) : Color.clear)
        )
    }
}
