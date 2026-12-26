import SwiftUI

struct DownloadQualityPickerSheet: View {
    @Environment(\.dismiss) private var dismiss

    let tracks: [Track]
    let initialQuality: AudioQuality
    let onConfirm: (AudioQuality) -> Void

    @State private var selectedQuality: AudioQuality

    init(tracks: [Track], initialQuality: AudioQuality = .high, onConfirm: @escaping (AudioQuality) -> Void) {
        self.tracks = tracks
        self.initialQuality = initialQuality
        self.onConfirm = onConfirm
        _selectedQuality = State(initialValue: initialQuality)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                PeakRiffColors.background.ignoresSafeArea()
                VStack(alignment: .leading, spacing: 18) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(tracks.count == 1 ? "Download Offline" : "Download \(tracks.count) Tracks")
                            .font(PeakRiffFont.display(22, weight: .heavy))
                            .foregroundStyle(.white)
                        Text(tracks.count == 1
                             ? "Choose AAC / M4A audio quality for \(tracks[0].title)."
                             : "Choose audio quality before queueing this list for offline playback.")
                            .font(PeakRiffFont.body(13.5))
                            .foregroundStyle(PeakRiffColors.textSecondary)
                    }

                    VStack(spacing: 10) {
                        ForEach(AudioQuality.allCases) { quality in
                            let selected = selectedQuality == quality
                            Button {
                                selectedQuality = quality
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(quality.displayName)
                                            .font(PeakRiffFont.display(15.5, weight: .bold))
                                            .foregroundStyle(.white)
                                        Text(quality.targetKbpsDescription)
                                            .font(PeakRiffFont.body(12.5))
                                            .foregroundStyle(PeakRiffColors.textSecondary)
                                    }
                                    Spacer()
                                    Image(systemName: selected ? "checkmark.circle.fill" : "circle")
                                        .font(.system(size: 20))
                                        .foregroundStyle(selected ? PeakRiffColors.accentMint : PeakRiffColors.textMuted)
                                }
                                .padding(15)
                                .background(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .fill(selected ? PeakRiffColors.accentIndigo.opacity(0.26) : PeakRiffColors.surfaceTonal)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    Spacer()

                    Button {
                        onConfirm(selectedQuality)
                        dismiss()
                    } label: {
                        Text(tracks.count == 1 ? "Download Track" : "Download All (\(tracks.count))")
                            .font(PeakRiffFont.display(15, weight: .bold))
                            .foregroundStyle(.black)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 15)
                            .background(Capsule().fill(PeakRiffColors.accentMint))
                    }
                    .buttonStyle(.plain)
                }
                .padding(20)
            }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Cancel") { dismiss() }
                        .foregroundStyle(PeakRiffColors.textSecondary)
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

struct AddToPlaylistSheet: View {
    @EnvironmentObject private var store: LocalStore
    @EnvironmentObject private var coordinator: AppCoordinator
    @Environment(\.dismiss) private var dismiss

    let track: Track

    @State private var newName: String = ""

    var body: some View {
        NavigationStack {
            ZStack {
                PeakRiffColors.background.ignoresSafeArea()
                ScrollView(showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 18) {
                        HStack(spacing: 12) {
                            TrackArtworkView(urlString: track.artworkUrl, size: 48, cornerRadius: 10)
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
                        }

                        // Quick Create & Add
                        HStack(spacing: 10) {
                            TextField("New playlist name…", text: $newName)
                                .font(PeakRiffFont.body(14.5))
                                .foregroundStyle(.white)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 11)
                                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(PeakRiffColors.surfaceTonal))

                            Button {
                                let pl = store.createPlaylist(name: newName, initialTrack: track)
                                coordinator.showToast("Added to \(pl.name)")
                                dismiss()
                            } label: {
                                Text("Create")
                                    .font(PeakRiffFont.display(14, weight: .bold))
                                    .foregroundStyle(.black)
                                    .padding(.horizontal, 16)
                                    .padding(.vertical, 11)
                                    .background(Capsule().fill(PeakRiffColors.accentMint))
                            }
                            .buttonStyle(.plain)
                        }

                        if !store.playlists.isEmpty {
                            Text("Your Playlists")
                                .font(PeakRiffFont.display(14, weight: .bold))
                                .foregroundStyle(PeakRiffColors.textSecondary)

                            VStack(spacing: 8) {
                                ForEach(store.playlists) { pl in
                                    let alreadyIn = pl.trackIds.contains(track.id)
                                    Button {
                                        store.addTrack(track, toPlaylist: pl.id)
                                        coordinator.showToast(alreadyIn ? "Already in \(pl.name)" : "Added to \(pl.name)")
                                        dismiss()
                                    } label: {
                                        HStack {
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(pl.name)
                                                    .font(PeakRiffFont.display(15, weight: .semibold))
                                                    .foregroundStyle(.white)
                                                Text("\(pl.trackIds.count) tracks")
                                                    .font(PeakRiffFont.body(12))
                                                    .foregroundStyle(PeakRiffColors.textSecondary)
                                            }
                                            Spacer()
                                            Image(systemName: alreadyIn ? "checkmark.circle.fill" : "plus.circle")
                                                .foregroundStyle(alreadyIn ? PeakRiffColors.accentMint : PeakRiffColors.textSecondary)
                                        }
                                        .padding(14)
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
                    .padding(20)
                }
            }
            .navigationTitle("Add to Playlist")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

struct QueueSheet: View {
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var store: LocalStore
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ZStack {
                PeakRiffColors.background.ignoresSafeArea()
                if player.queue.isEmpty {
                    Text("Queue is empty")
                        .font(PeakRiffFont.body(14.5))
                        .foregroundStyle(PeakRiffColors.textSecondary)
                } else {
                    List {
                        ForEach(Array(player.queue.enumerated()), id: \.offset) { idx, track in
                            let isCurrent = idx == player.currentIndex
                            HStack(spacing: 12) {
                                TrackArtworkView(urlString: track.artworkUrl, size: 44, cornerRadius: 9)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(track.title)
                                        .font(PeakRiffFont.display(14, weight: .semibold))
                                        .foregroundStyle(isCurrent ? PeakRiffColors.accentMint : .white)
                                        .lineLimit(1)
                                    Text(track.artist)
                                        .font(PeakRiffFont.body(12))
                                        .foregroundStyle(PeakRiffColors.textSecondary)
                                        .lineLimit(1)
                                }
                                Spacer()
                                if isCurrent {
                                    Image(systemName: "waveform")
                                        .foregroundStyle(PeakRiffColors.accentMint)
                                }
                            }
                            .listRowBackground(isCurrent ? Color.white.opacity(0.08) : Color.clear)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                player.play(track: track, inQueue: player.queue)
                            }
                        }
                        .onDelete { offsets in
                            for idx in offsets.sorted(by: >) {
                                player.removeFromQueue(at: idx)
                            }
                        }
                    }
                    .listStyle(.plain)
                    .scrollContentBackground(.hidden)
                }
            }
            .navigationTitle("Up Next (\(player.queue.count))")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

struct SleepTimerSheet: View {
    @EnvironmentObject private var player: AudioPlayerController
    @EnvironmentObject private var coordinator: AppCoordinator
    @Environment(\.dismiss) private var dismiss

    @State private var customHours: Int = 0
    @State private var customMinutes: Int = 30

    private let presets: [Int] = [15, 30, 45, 60]

    var body: some View {
        NavigationStack {
            ZStack {
                PeakRiffColors.background.ignoresSafeArea()
                ScrollView(showsIndicators: false) {
                    VStack(alignment: .leading, spacing: 20) {
                        if let end = player.sleepTimerEndDate {
                            HStack {
                                Image(systemName: "moon.zzz.fill")
                                    .foregroundStyle(PeakRiffColors.accentMint)
                                Text("Stops at \(end.formatted(date: .omitted, time: .shortened))")
                                    .font(PeakRiffFont.display(14.5, weight: .bold))
                                    .foregroundStyle(.white)
                                Spacer()
                                Button("Off") {
                                    player.clearSleepTimer()
                                    coordinator.showToast("Sleep timer cleared")
                                }
                                .font(PeakRiffFont.body(13, weight: .bold))
                                .foregroundStyle(.orange)
                            }
                            .padding(14)
                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(PeakRiffColors.surfaceTonal))
                        }

                        // Quick presets
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Quick Presets")
                                .font(PeakRiffFont.display(14, weight: .bold))
                                .foregroundStyle(PeakRiffColors.textSecondary)

                            HStack(spacing: 8) {
                                ForEach(presets, id: \.self) { mins in
                                    Button {
                                        player.setSleepTimer(minutes: mins)
                                        coordinator.showToast("Sleep timer set for \(mins) min")
                                        dismiss()
                                    } label: {
                                        Text("\(mins)m")
                                            .font(PeakRiffFont.display(14.5, weight: .bold))
                                            .foregroundStyle(.white)
                                            .frame(maxWidth: .infinity)
                                            .padding(.vertical, 12)
                                            .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(PeakRiffColors.surfaceTonal))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        // End of current track
                        Toggle(isOn: Binding(
                            get: { player.sleepStopAtTrackEnd },
                            set: { enabled in
                                player.setSleepAtEndOfTrack(enabled)
                                coordinator.showToast(enabled ? "Will pause after current song" : "Sleep timer cleared")
                            }
                        )) {
                            Text("Stop at end of current song")
                                .font(PeakRiffFont.display(15, weight: .semibold))
                                .foregroundStyle(.white)
                        }
                        .tint(PeakRiffColors.accentMint)
                        .padding(14)
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(PeakRiffColors.surfaceTonal))

                        // Custom Hours & Minutes Picker
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Custom Duration")
                                .font(PeakRiffFont.display(14, weight: .bold))
                                .foregroundStyle(PeakRiffColors.textSecondary)

                            HStack(spacing: 12) {
                                VStack {
                                    Picker("Hours", selection: $customHours) {
                                        ForEach(0..<6, id: \.self) { h in
                                            Text("\(h) h").tag(h)
                                        }
                                    }
                                    .pickerStyle(.wheel)
                                    .frame(height: 110)
                                }
                                VStack {
                                    Picker("Minutes", selection: $customMinutes) {
                                        ForEach(0..<60, id: \.self) { m in
                                            Text("\(m) min").tag(m)
                                        }
                                    }
                                    .pickerStyle(.wheel)
                                    .frame(height: 110)
                                }
                            }
                            .padding(.horizontal, 8)
                            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(PeakRiffColors.surfaceTonal))

                            let totalMins = customHours * 60 + customMinutes
                            Button {
                                guard totalMins > 0 else { return }
                                player.setSleepTimer(minutes: totalMins)
                                coordinator.showToast("Sleep timer set for \(totalMins) min")
                                dismiss()
                            } label: {
                                Text(totalMins > 0 ? "Start Custom Timer (\(customHours)h \(customMinutes)m)" : "Pick at least 1 minute")
                                    .font(PeakRiffFont.display(14.5, weight: .bold))
                                    .foregroundStyle(totalMins > 0 ? .black : PeakRiffColors.textMuted)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 14)
                                    .background(Capsule().fill(totalMins > 0 ? PeakRiffColors.accentMint : PeakRiffColors.surfaceTonal))
                            }
                            .disabled(totalMins == 0)
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(20)
                }
            }
            .navigationTitle("Sleep Timer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}
