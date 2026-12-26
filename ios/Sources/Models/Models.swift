import Foundation

enum AudioQuality: String, Codable, CaseIterable, Identifiable, Sendable {
    case saver = "SAVER"
    case normal = "NORMAL"
    case high = "HIGH"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .saver: return "Data Saver"
        case .normal: return "Normal"
        case .high: return "High"
        }
    }

    var targetKbpsDescription: String {
        switch self {
        case .saver: return "~48–64 kbps AAC"
        case .normal: return "~128 kbps AAC"
        case .high: return "Highest AAC / M4A"
        }
    }
}

enum RepeatMode: String, Codable, CaseIterable, Sendable {
    case off
    case all
    case one
}

struct Track: Identifiable, Codable, Hashable, Sendable {
    let id: String
    let title: String
    let artist: String
    let album: String
    let durationMs: Int64
    let artworkUrl: String?
    let localFileName: String?

    init(
        id: String,
        title: String,
        artist: String,
        album: String = "",
        durationMs: Int64 = 0,
        artworkUrl: String? = nil,
        localFileName: String? = nil
    ) {
        self.id = id
        self.title = title
        self.artist = artist
        self.album = album
        self.durationMs = max(0, durationMs)
        self.artworkUrl = artworkUrl
        self.localFileName = localFileName
    }

    var remoteId: String {
        if id.hasPrefix("stream:") {
            return String(id.dropFirst("stream:".count))
        }
        return id
    }
}

struct StreamDescriptor: Sendable {
    let trackId: String
    let url: URL
    let mimeType: String
    let bitrateKbps: Int
    let codecs: String
    let contentLength: Int64?
    let expiresAt: Date?
    let clientProfileId: String
    let userAgent: String
    let isHLS: Bool

    var qualityBadge: String {
        let codecLabel: String
        if isHLS {
            codecLabel = "HLS"
        } else if codecs.lowercased().contains("mp4a") || mimeType.contains("mp4") {
            codecLabel = "AAC"
        } else {
            codecLabel = "AUDIO"
        }
        if bitrateKbps > 0 {
            return "\(codecLabel) · \(bitrateKbps) kbps"
        }
        return codecLabel
    }
}

struct LyricWord: Identifiable, Codable, Hashable, Sendable {
    var id: String { "\(startMs)_\(endMs)_\(text)" }
    let startMs: Int64
    let endMs: Int64
    let text: String
}

struct LyricLine: Identifiable, Codable, Hashable, Sendable {
    var id: String { "\(timeMs)_\(text)" }
    let timeMs: Int64
    let text: String
    let words: [LyricWord]

    init(timeMs: Int64, text: String, words: [LyricWord] = []) {
        self.timeMs = timeMs
        self.text = text
        self.words = words
    }

    var hasWordTimings: Bool { !words.isEmpty }
}

struct LyricsDocument: Codable, Sendable {
    let lines: [LyricLine]
    let plainText: String?
    let source: String

    var isSynced: Bool { !lines.isEmpty }
    var isWordSynced: Bool { lines.contains { $0.hasWordTimings } }
}

struct UserPlaylist: Identifiable, Codable, Hashable, Sendable {
    let id: String
    var name: String
    var trackIds: [String]
    var createdAt: Date

    init(id: String = UUID().uuidString, name: String, trackIds: [String] = [], createdAt: Date = Date()) {
        self.id = id
        self.name = name
        self.trackIds = trackIds
        self.createdAt = createdAt
    }
}

struct CatalogSection: Identifiable, Sendable {
    let id: String
    let title: String
    let subtitle: String
    let tracks: [Track]
}

struct ListeningStatsSnapshot: Sendable {
    let todayPlays: Int
    let monthPlays: Int
    let lifetimePlays: Int
    let mostPlayed: [(track: Track, count: Int)]
}

struct DownloadTaskProgress: Identifiable, Sendable {
    let id: String
    let track: Track
    var receivedBytes: Int64
    var totalBytes: Int64
    var statusText: String
    var isCompleted: Bool
    var errorMessage: String?

    var fraction: Double {
        guard totalBytes > 0 else { return isCompleted ? 1.0 : 0.0 }
        return min(1.0, max(0.0, Double(receivedBytes) / Double(totalBytes)))
    }

    var formattedTransfer: String {
        let rec = ByteCountFormatter.string(fromByteCount: receivedBytes, countStyle: .file)
        if totalBytes > 0 {
            let tot = ByteCountFormatter.string(fromByteCount: totalBytes, countStyle: .file)
            return "\(rec) / \(tot)"
        }
        return rec
    }
}

struct TasteGenreOption: Identifiable, Hashable, Sendable {
    let id: String
    let title: String
    let searchQuery: String

    static let defaults: [TasteGenreOption] = [
        TasteGenreOption(id: "phonk_funk", title: "Phonk / Funk", searchQuery: "Brazilian Phonk Funk slowed"),
        TasteGenreOption(id: "pop", title: "Pop", searchQuery: "Top Pop Hits"),
        TasteGenreOption(id: "hiphop", title: "Hip-Hop", searchQuery: "Hip Hop Rap Hits"),
        TasteGenreOption(id: "electronic", title: "Electronic / EDM", searchQuery: "Electronic Dance Music"),
        TasteGenreOption(id: "lofi", title: "Lo-Fi & Chill", searchQuery: "Lofi Chill Beats"),
        TasteGenreOption(id: "sinhala", title: "Sinhala", searchQuery: "Sinhala Trending Songs"),
        TasteGenreOption(id: "bollywood", title: "Bollywood / Hindi", searchQuery: "Bollywood Trending Songs"),
        TasteGenreOption(id: "rock", title: "Rock & Indie", searchQuery: "Alternative Rock Indie"),
        TasteGenreOption(id: "rnb", title: "R&B / Soul", searchQuery: "R&B Soul Vibes"),
        TasteGenreOption(id: "anime", title: "Anime & J-Pop", searchQuery: "J-Pop Anime OST"),
    ]
}

enum DurationFormatting {
    static func format(ms: Int64) -> String {
        let totalSec = max(0, Int(ms / 1000))
        let hours = totalSec / 3600
        let mins = (totalSec % 3600) / 60
        let secs = totalSec % 60
        if hours > 0 {
            return String(format: "%d:%02d:%02d", hours, mins, secs)
        }
        return String(format: "%d:%02d", mins, secs)
    }

    static func parseToMs(_ text: String) -> Int64? {
        let parts = text.trimmingCharacters(in: .whitespacesAndNewlines).split(separator: ":")
        guard parts.count == 2 || parts.count == 3 else { return nil }
        let nums = parts.compactMap { Int64($0) }
        guard nums.count == parts.count else { return nil }
        let seconds: Int64 = nums.count == 2
            ? nums[0] * 60 + nums[1]
            : nums[0] * 3600 + nums[1] * 60 + nums[2]
        return seconds > 0 ? seconds * 1000 : nil
    }
}
