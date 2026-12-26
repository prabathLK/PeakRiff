import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator

    @State private var showResetConfirm: Bool = false

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: 22) {
                Text("Settings")
                    .font(PeakRiffFont.display(26, weight: .heavy))
                    .tracking(-0.5)
                    .foregroundStyle(.white)

                // Audio & Playback
                settingsGroup(title: "Playback & Quality") {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Streaming & Download Quality")
                            .font(PeakRiffFont.display(14.5, weight: .semibold))
                            .foregroundStyle(.white)

                        HStack(spacing: 8) {
                            ForEach(AudioQuality.allCases) { q in
                                let active = store.preferredQuality == q
                                Button {
                                    store.setPreferredQuality(q)
                                    coordinator.showToast("Quality set to \(q.displayName)")
                                } label: {
                                    Text(q.displayName)
                                        .font(PeakRiffFont.body(13, weight: .semibold))
                                        .foregroundStyle(active ? .black : PeakRiffColors.textSecondary)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                        .background(
                                            Capsule().fill(active ? PeakRiffColors.accentMint : Color.white.opacity(0.06))
                                        )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    Divider().overlay(Color.white.opacity(0.08))

                    Toggle(isOn: Binding(
                        get: { store.autoplaySimilar },
                        set: { store.setAutoplaySimilar($0) }
                    )) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Autoplay similar songs")
                                .font(PeakRiffFont.display(14.5, weight: .semibold))
                                .foregroundStyle(.white)
                            Text("Keep queueing matching tracks automatically when your list finishes.")
                                .font(PeakRiffFont.body(12.5))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                        }
                    }
                    .tint(PeakRiffColors.accentIndigo)
                }

                // Taste Genres
                settingsGroup(title: "Music Taste") {
                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                        ForEach(TasteGenreOption.defaults) { genre in
                            let selected = store.selectedGenreIds.contains(genre.id)
                            Button {
                                var current = Set(store.selectedGenreIds)
                                if selected && current.count > 1 {
                                    current.remove(genre.id)
                                } else {
                                    current.insert(genre.id)
                                }
                                store.setSelectedGenres(Array(current))
                            } label: {
                                HStack {
                                    Text(genre.title)
                                        .font(PeakRiffFont.body(13, weight: .semibold))
                                        .foregroundStyle(selected ? .white : PeakRiffColors.textSecondary)
                                        .lineLimit(1)
                                    Spacer()
                                    if selected {
                                        Image(systemName: "checkmark")
                                            .font(.system(size: 11, weight: .bold))
                                            .foregroundStyle(PeakRiffColors.accentMint)
                                    }
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 10)
                                .background(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .fill(selected ? PeakRiffColors.accentIndigo.opacity(0.28) : Color.white.opacity(0.05))
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                // Storage & Local Privacy
                settingsGroup(title: "Storage & Local Privacy") {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Offline Audio Storage")
                                .font(PeakRiffFont.display(14.5, weight: .semibold))
                                .foregroundStyle(.white)
                            Text(ByteCountFormatter.string(fromByteCount: store.offlineStorageBytes(), countStyle: .file))
                                .font(PeakRiffFont.body(12.5))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                        }
                        Spacer()
                        Button("Clear Offline") {
                            store.clearOfflineDownloads()
                            coordinator.showToast("Offline audio cleared")
                        }
                        .font(PeakRiffFont.body(13, weight: .semibold))
                        .foregroundStyle(.orange)
                    }

                    Divider().overlay(Color.white.opacity(0.08))

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Reset Local Stats")
                                .font(PeakRiffFont.display(14.5, weight: .semibold))
                                .foregroundStyle(.white)
                            Text("All stats are stored strictly on-device (\(store.stats.lifetimePlays) plays).")
                                .font(PeakRiffFont.body(12.5))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                        }
                        Spacer()
                        Button("Reset") {
                            showResetConfirm = true
                        }
                        .font(PeakRiffFont.body(13, weight: .semibold))
                        .foregroundStyle(.red)
                    }
                }

                // About PeakRiff
                settingsGroup(title: "About PeakRiff") {
                    HStack(spacing: 14) {
                        PeakRiffLogoGlyph(size: 50)
                        VStack(alignment: .leading, spacing: 3) {
                            Text("PeakRiff for iOS")
                                .font(PeakRiffFont.display(16, weight: .bold))
                                .foregroundStyle(.white)
                            Text("Version 1.0.4 · Open Source (GPLv3)")
                                .font(PeakRiffFont.body(12.5))
                                .foregroundStyle(PeakRiffColors.textSecondary)
                        }
                    }

                    Text("Built with assistance from Gemini AI; full codebase reviewed and verified by Amila Prabath Kumara in Sri Lanka. Zero ads, zero tracking, 100% local stats.")
                        .font(PeakRiffFont.body(13))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                        .lineSpacing(3)

                    HStack(spacing: 10) {
                        if let siteURL = URL(string: "https://peakriff.prabath.top") {
                            Link(destination: siteURL) {
                                Text("peakriff.prabath.top")
                                    .font(PeakRiffFont.body(13, weight: .semibold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 9)
                                    .background(Capsule().fill(Color.white.opacity(0.08)))
                            }
                        }
                        if let repoURL = URL(string: "https://github.com/prabathLK/PeakRiff") {
                            Link(destination: repoURL) {
                                Text("GitHub")
                                    .font(PeakRiffFont.body(13, weight: .semibold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 9)
                                    .background(Capsule().fill(Color.white.opacity(0.08)))
                            }
                        }
                    }
                }

                Spacer(minLength: player.currentTrack != nil ? 170 : 100)
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)
        }
        .alert("Reset Local Stats?", isPresented: $showResetConfirm) {
            Button("Cancel", role: .cancel) {}
            Button("Reset", role: .destructive) {
                store.resetLocalStats()
                coordinator.showToast("Local stats cleared")
            }
        } message: {
            Text("This clears your on-device daily, monthly, and lifetime play counters.")
        }
    }

    private func settingsGroup<Content: View>(title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(PeakRiffFont.display(13, weight: .bold))
                .textCase(.uppercase)
                .tracking(0.6)
                .foregroundStyle(PeakRiffColors.textMuted)

            VStack(alignment: .leading, spacing: 14) {
                content()
            }
            .padding(16)
            .background(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(PeakRiffColors.surfaceTonal)
            )
        }
    }
}
