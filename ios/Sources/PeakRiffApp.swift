import SwiftUI

@MainActor
final class AppCoordinator: ObservableObject {
    @Published var isNowPlayingPresented: Bool = false
    @Published var toastMessage: String?
    @Published var pendingDownloadTracks: [Track]?
    @Published var pendingPlaylistTrack: Track?

    private var toastTask: Task<Void, Never>?

    func showToast(_ message: String) {
        toastTask?.cancel()
        withAnimation(.spring(response: 0.28, dampingFraction: 0.85)) {
            toastMessage = message
        }
        toastTask = Task {
            try? await Task.sleep(nanoseconds: 2_300_000_000)
            guard !Task.isCancelled else { return }
            withAnimation(.easeOut(duration: 0.2)) {
                toastMessage = nil
            }
        }
    }

    func promptDownload(tracks: [Track]) {
        guard !tracks.isEmpty else { return }
        pendingDownloadTracks = tracks
    }

    func promptAddToPlaylist(_ track: Track) {
        pendingPlaylistTrack = track
    }
}

@main
struct PeakRiffApp: App {
    @StateObject private var store = LocalStore.shared
    @StateObject private var player = AudioPlayerController.shared
    @StateObject private var downloader = OfflineDownloadManager.shared
    @StateObject private var coordinator = AppCoordinator()

    var body: some Scene {
        WindowGroup {
            Group {
                if store.hasCompletedOnboarding {
                    MainTabShell()
                } else {
                    OnboardingView()
                }
            }
            .environmentObject(store)
            .environmentObject(player)
            .environmentObject(downloader)
            .environmentObject(coordinator)
            .preferredColorScheme(.dark)
            .tint(PeakRiffColors.accentIndigo)
        }
    }
}
