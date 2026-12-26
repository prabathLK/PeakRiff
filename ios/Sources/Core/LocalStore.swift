import Foundation

private struct PersistedDatabase: Codable {
    var hasCompletedOnboarding: Bool = false
    var preferredQuality: AudioQuality = .high
    var autoplaySimilar: Bool = true
    var selectedGenreIds: [String] = ["phonk_funk"]
    var trackCatalog: [String: Track] = [:]
    var favoriteIds: [String] = []
    var recentTrackIds: [String] = []
    var recentSearches: [String] = []
    var playlists: [UserPlaylist] = []
    var offlineFiles: [String: String] = [:] // trackId -> filename in Downloads dir
    var playEventsEpochSec: [String: [TimeInterval]] = [:] // trackId -> local play timestamps
}

@MainActor
final class LocalStore: ObservableObject {
    static let shared = LocalStore()

    @Published private(set) var hasCompletedOnboarding: Bool = false
    @Published private(set) var preferredQuality: AudioQuality = .high
    @Published private(set) var autoplaySimilar: Bool = true
    @Published private(set) var selectedGenreIds: [String] = ["phonk_funk"]
    @Published private(set) var favoriteTracks: [Track] = []
    @Published private(set) var recentTracks: [Track] = []
    @Published private(set) var recentSearches: [String] = []
    @Published private(set) var playlists: [UserPlaylist] = []
    @Published private(set) var offlineTracks: [Track] = []
    @Published private(set) var stats: ListeningStatsSnapshot = ListeningStatsSnapshot(
        todayPlays: 0, monthPlays: 0, lifetimePlays: 0, mostPlayed: []
    )

    private var db = PersistedDatabase()
    private let fileURL: URL
    let downloadsDirectory: URL

    init(directory: URL? = nil) {
        let baseDir = directory ?? FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let appDir = baseDir.appendingPathComponent("PeakRiff", isDirectory: true)
        self.downloadsDirectory = appDir.appendingPathComponent("OfflineAudio", isDirectory: true)
        self.fileURL = appDir.appendingPathComponent("peakriff_local_store.json")
        try? FileManager.default.createDirectory(at: appDir, withIntermediateDirectories: true)
        try? FileManager.default.createDirectory(at: downloadsDirectory, withIntermediateDirectories: true)
        loadFromDisk()
    }

    func completeOnboarding(genreIds: [String], quality: AudioQuality) {
        db.selectedGenreIds = genreIds.isEmpty ? ["phonk_funk"] : Array(Set(genreIds))
        db.preferredQuality = quality
        db.hasCompletedOnboarding = true
        saveAndPublish()
    }

    func setPreferredQuality(_ quality: AudioQuality) {
        db.preferredQuality = quality
        saveAndPublish()
    }

    func setAutoplaySimilar(_ enabled: Bool) {
        db.autoplaySimilar = enabled
        saveAndPublish()
    }

    func setSelectedGenres(_ genreIds: [String]) {
        db.selectedGenreIds = genreIds.isEmpty ? ["phonk_funk"] : genreIds
        saveAndPublish()
    }

    func rememberTrack(_ track: Track) {
        db.trackCatalog[track.id] = track
    }

    func isFavorite(_ trackId: String) -> Bool {
        db.favoriteIds.contains(trackId)
    }

    @discardableResult
    func toggleFavorite(_ track: Track) -> Bool {
        db.trackCatalog[track.id] = track
        let nowFav: Bool
        if let idx = db.favoriteIds.firstIndex(of: track.id) {
            db.favoriteIds.remove(at: idx)
            nowFav = false
        } else {
            db.favoriteIds.insert(track.id, at: 0)
            nowFav = true
        }
        saveAndPublish()
        return nowFav
    }

    func recordPlay(_ track: Track, at date: Date = Date()) {
        db.trackCatalog[track.id] = track
        db.recentTrackIds.removeAll { $0 == track.id }
        db.recentTrackIds.insert(track.id, at: 0)
        if db.recentTrackIds.count > 40 {
            db.recentTrackIds = Array(db.recentTrackIds.prefix(40))
        }
        var timestamps = db.playEventsEpochSec[track.id] ?? []
        timestamps.append(date.timeIntervalSince1970)
        db.playEventsEpochSec[track.id] = timestamps
        saveAndPublish()
    }

    /// Saves strictly the last 5 recent search queries locally.
    func recordSearchQuery(_ raw: String) {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        db.recentSearches.removeAll { $0.caseInsensitiveCompare(trimmed) == .orderedSame }
        db.recentSearches.insert(trimmed, at: 0)
        if db.recentSearches.count > 5 {
            db.recentSearches = Array(db.recentSearches.prefix(5))
        }
        saveAndPublish()
    }

    func removeSearchQuery(_ query: String) {
        db.recentSearches.removeAll { $0 == query }
        saveAndPublish()
    }

    func createPlaylist(name: String, initialTrack: Track? = nil) -> UserPlaylist {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let finalName = trimmed.isEmpty ? "My Playlist" : trimmed
        var ids: [String] = []
        if let t = initialTrack {
            db.trackCatalog[t.id] = t
            ids = [t.id]
        }
        let pl = UserPlaylist(name: finalName, trackIds: ids)
        db.playlists.insert(pl, at: 0)
        saveAndPublish()
        return pl
    }

    func addTrack(_ track: Track, toPlaylist playlistId: String) {
        guard let idx = db.playlists.firstIndex(where: { $0.id == playlistId }) else { return }
        db.trackCatalog[track.id] = track
        if !db.playlists[idx].trackIds.contains(track.id) {
            db.playlists[idx].trackIds.append(track.id)
            saveAndPublish()
        }
    }

    func removeTrack(trackId: String, fromPlaylist playlistId: String) {
        guard let idx = db.playlists.firstIndex(where: { $0.id == playlistId }) else { return }
        db.playlists[idx].trackIds.removeAll { $0 == trackId }
        saveAndPublish()
    }

    func deletePlaylist(id: String) {
        db.playlists.removeAll { $0.id == id }
        saveAndPublish()
    }

    func tracks(in playlist: UserPlaylist) -> [Track] {
        playlist.trackIds.compactMap { db.trackCatalog[$0] }
    }

    func registerOfflineDownload(track: Track, fileName: String) {
        var updated = track
        updated = Track(
            id: track.id,
            title: track.title,
            artist: track.artist,
            album: track.album,
            durationMs: track.durationMs,
            artworkUrl: track.artworkUrl,
            localFileName: fileName
        )
        db.trackCatalog[track.id] = updated
        db.offlineFiles[track.id] = fileName
        saveAndPublish()
    }

    func offlineFileURL(for trackId: String) -> URL? {
        guard let fileName = db.offlineFiles[trackId] else { return nil }
        let url = downloadsDirectory.appendingPathComponent(fileName)
        return FileManager.default.fileExists(atPath: url.path) ? url : nil
    }

    func isDownloaded(_ trackId: String) -> Bool {
        offlineFileURL(for: trackId) != nil
    }

    func removeOfflineDownload(trackId: String) {
        if let fileName = db.offlineFiles.removeValue(forKey: trackId) {
            let url = downloadsDirectory.appendingPathComponent(fileName)
            try? FileManager.default.removeItem(at: url)
        }
        saveAndPublish()
    }

    func clearOfflineDownloads() {
        for fileName in db.offlineFiles.values {
            try? FileManager.default.removeItem(at: downloadsDirectory.appendingPathComponent(fileName))
        }
        db.offlineFiles.removeAll()
        saveAndPublish()
    }

    func offlineStorageBytes() -> Int64 {
        var total: Int64 = 0
        for fileName in db.offlineFiles.values {
            let url = downloadsDirectory.appendingPathComponent(fileName)
            if let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
               let size = attrs[.size] as? NSNumber {
                total += size.int64Value
            }
        }
        return total
    }

    func resetLocalStats() {
        db.playEventsEpochSec.removeAll()
        saveAndPublish()
    }

    private func loadFromDisk() {
        if let data = try? Data(contentsOf: fileURL),
           let decoded = try? JSONDecoder().decode(PersistedDatabase.self, from: data) {
            self.db = decoded
        }
        publishState()
    }

    private func saveAndPublish() {
        publishState()
        if let data = try? JSONEncoder().encode(db) {
            try? data.write(to: fileURL, options: [.atomic])
        }
    }

    private func publishState() {
        hasCompletedOnboarding = db.hasCompletedOnboarding
        preferredQuality = db.preferredQuality
        autoplaySimilar = db.autoplaySimilar
        selectedGenreIds = db.selectedGenreIds
        favoriteTracks = db.favoriteIds.compactMap { db.trackCatalog[$0] }
        recentTracks = db.recentTrackIds.compactMap { db.trackCatalog[$0] }
        recentSearches = db.recentSearches
        playlists = db.playlists
        offlineTracks = db.offlineFiles.keys.compactMap { id -> Track? in
            guard offlineFileURL(for: id) != nil else { return nil }
            return db.trackCatalog[id]
        }.sorted { $0.title.localizedCaseInsensitiveCompare($1.title) == .orderedAscending }
        stats = computeStats(now: Date())
    }

    private func computeStats(now: Date) -> ListeningStatsSnapshot {
        let calendar = Calendar.current
        let startOfDay = calendar.startOfDay(for: now).timeIntervalSince1970
        let startOfMonth = calendar.date(from: calendar.dateComponents([.year, .month], from: now))?.timeIntervalSince1970 ?? startOfDay

        var today = 0
        var month = 0
        var lifetime = 0
        var counts: [(Track, Int)] = []

        for (trackId, events) in db.playEventsEpochSec {
            lifetime += events.count
            for ts in events {
                if ts >= startOfDay { today += 1 }
                if ts >= startOfMonth { month += 1 }
            }
            if let track = db.trackCatalog[trackId], !events.isEmpty {
                counts.append((track, events.count))
            }
        }
        counts.sort { lhs, rhs in
            if lhs.1 != rhs.1 { return lhs.1 > rhs.1 }
            return lhs.0.title < rhs.0.title
        }
        return ListeningStatsSnapshot(
            todayPlays: today,
            monthPlays: month,
            lifetimePlays: lifetime,
            mostPlayed: Array(counts.prefix(12))
        )
    }
}
