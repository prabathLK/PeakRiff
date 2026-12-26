import Foundation

struct AudioFormatCandidate: Sendable {
    let url: URL
    let mimeType: String
    let codecs: String
    let bitrateBps: Int
    let contentLength: Int64?
    let itag: Int
}

actor StreamResolver {
    static let shared = StreamResolver()

    private var cache: [String: StreamDescriptor] = [:]
    private var lastWorkingProfileId: String?
    private var cooldownUntil: [String: Date] = [:]

    private let expiryMargin: TimeInterval = 5 * 60
    private let cooldownDuration: TimeInterval = 90

    func resolve(track: Track, quality: AudioQuality, forceFresh: Bool = false) async throws -> StreamDescriptor {
        let remoteId = track.remoteId
        let cacheKey = "\(remoteId)_\(quality.rawValue)"
        let now = Date()

        if !forceFresh, let cached = cache[cacheKey] {
            if let exp = cached.expiresAt, exp.addingTimeInterval(-expiryMargin) <= now {
                cache.removeValue(forKey: cacheKey)
            } else {
                return cached
            }
        }

        let orderedProfiles = buildProfileOrder(now: now)
        var lastError: Error?

        for profile in orderedProfiles {
            do {
                if let descriptor = try await tryProfile(remoteId: remoteId, quality: quality, profile: profile) {
                    cache[cacheKey] = descriptor
                    lastWorkingProfileId = profile.profileId
                    return descriptor
                }
            } catch {
                lastError = error
            }
        }

        throw lastError ?? RemoteError.unplayable("Unable to resolve an iOS-playable audio stream")
    }

    func reportFailure(trackId: String, profileId: String) {
        let remoteId = trackId.hasPrefix("stream:") ? String(trackId.dropFirst("stream:".count)) : trackId
        for q in AudioQuality.allCases {
            cache.removeValue(forKey: "\(remoteId)_\(q.rawValue)")
        }
        cooldownUntil[profileId] = Date().addingTimeInterval(cooldownDuration)
        if lastWorkingProfileId == profileId {
            lastWorkingProfileId = nil
        }
    }

    private func buildProfileOrder(now: Date) -> [ClientProfile] {
        var healthy: [ClientProfile] = []
        var cooled: [ClientProfile] = []
        for profile in RemoteEndpoints.playbackProfiles {
            if let until = cooldownUntil[profile.profileId], until > now {
                cooled.append(profile)
            } else {
                cooldownUntil.removeValue(forKey: profile.profileId)
                healthy.append(profile)
            }
        }
        var result: [ClientProfile] = []
        if let sticky = lastWorkingProfileId, let match = healthy.first(where: { $0.profileId == sticky }) {
            result.append(match)
        }
        for p in healthy where !result.contains(where: { $0.profileId == p.profileId }) {
            result.append(p)
        }
        for p in cooled where !result.contains(where: { $0.profileId == p.profileId }) {
            result.append(p)
        }
        return result
    }

    private func tryProfile(remoteId: String, quality: AudioQuality, profile: ClientProfile) async throws -> StreamDescriptor? {
        let root = try await RemoteEndpoints.postJSON(
            profile: profile,
            path: "player",
            payload: [
                "videoId": remoteId,
                "racyCheckOk": true,
                "contentCheckOk": true,
            ],
            includeVisitorData: true,
            timeout: 9
        )

        guard let playability = root["playabilityStatus"] as? [String: Any],
              (playability["status"] as? String) == "OK",
              let streamingData = root["streamingData"] as? [String: Any] else {
            return nil
        }

        let expiresInSec = (streamingData["expiresInSeconds"] as? String).flatMap(Double.init)
            ?? (streamingData["expiresInSeconds"] as? Double)
        let fallbackExpiry = expiresInSec.map { Date().addingTimeInterval($0) }

        let adaptive = streamingData["adaptiveFormats"] as? [[String: Any]] ?? []
        let progressive = streamingData["formats"] as? [[String: Any]] ?? []
        let candidates = (adaptive + progressive).compactMap(Self.parseCandidate)

        if let chosen = Self.pickBestApplePlayableFormat(candidates: candidates, quality: quality) {
            let urlExpiry = Self.parseExpireDate(from: chosen.url)
            return StreamDescriptor(
                trackId: "stream:\(remoteId)",
                url: chosen.url,
                mimeType: chosen.mimeType.components(separatedBy: ";").first ?? "audio/mp4",
                bitrateKbps: max(32, chosen.bitrateBps / 1000),
                codecs: chosen.codecs,
                contentLength: chosen.contentLength,
                expiresAt: urlExpiry ?? fallbackExpiry,
                clientProfileId: profile.profileId,
                userAgent: profile.userAgent,
                isHLS: false
            )
        }

        // Native iOS AVPlayer fallback: HLS manifest (.m3u8) plays smoothly with hardware AAC decoding.
        if let hlsStr = streamingData["hlsManifestUrl"] as? String,
           let hlsUrl = URL(string: hlsStr) {
            return StreamDescriptor(
                trackId: "stream:\(remoteId)",
                url: hlsUrl,
                mimeType: "application/vnd.apple.mpegurl",
                bitrateKbps: quality == .saver ? 64 : 128,
                codecs: "mp4a.40.2",
                contentLength: nil,
                expiresAt: Self.parseExpireDate(from: hlsUrl) ?? fallbackExpiry,
                clientProfileId: profile.profileId,
                userAgent: profile.userAgent,
                isHLS: true
            )
        }

        return nil
    }

    static func parseCandidate(_ raw: [String: Any]) -> AudioFormatCandidate? {
        guard let urlStr = raw["url"] as? String,
              let url = URL(string: urlStr),
              let mime = raw["mimeType"] as? String else {
            return nil
        }
        let bitrate = (raw["averageBitrate"] as? Int)
            ?? (raw["bitrate"] as? Int)
            ?? 128_000
        let contentLength: Int64? = (raw["contentLength"] as? String).flatMap(Int64.init)
            ?? (raw["contentLength"] as? Int64)
            ?? (raw["contentLength"] as? Int).map(Int64.init)
        let itag = raw["itag"] as? Int ?? 0
        let codecs = extractCodecs(from: mime)

        return AudioFormatCandidate(
            url: url,
            mimeType: mime,
            codecs: codecs,
            bitrateBps: bitrate,
            contentLength: contentLength,
            itag: itag
        )
    }

    /// Selects the best Apple AVPlayer-compatible audio stream (`audio/mp4` / AAC M4A).
    /// iOS AVPlayer natively hardware-decodes AAC/MP4 (itags 139, 140, 141) and cannot decode WebM/Opus.
    static func pickBestApplePlayableFormat(
        candidates: [AudioFormatCandidate],
        quality: AudioQuality
    ) -> AudioFormatCandidate? {
        let mp4Audio = candidates.filter { c in
            let lower = c.mimeType.lowercased()
            return lower.hasPrefix("audio/mp4") || lower.contains("mp4a")
        }
        let pool: [AudioFormatCandidate]
        if !mp4Audio.isEmpty {
            pool = mp4Audio
        } else {
            // Secondary fallback: muxed video/mp4 (e.g. itag 18) which AVPlayer also decodes cleanly.
            let mp4Muxed = candidates.filter { $0.mimeType.lowercased().hasPrefix("video/mp4") }
            guard !mp4Muxed.isEmpty else { return nil }
            pool = mp4Muxed
        }

        let sorted = pool.sorted { $0.bitrateBps < $1.bitrateBps }
        switch quality {
        case .saver:
            return sorted.first { $0.bitrateBps >= 40_000 } ?? sorted.first
        case .normal:
            let target = 132_000
            return sorted.min { abs($0.bitrateBps - target) < abs($1.bitrateBps - target) }
        case .high:
            return sorted.last
        }
    }

    private static func extractCodecs(from mime: String) -> String {
        guard let regex = try? NSRegularExpression(pattern: #"codecs="([^"]+)""#),
              let match = regex.firstMatch(in: mime, range: NSRange(mime.startIndex..., in: mime)),
              let range = Range(match.range(at: 1), in: mime) else {
            return ""
        }
        return String(mime[range])
    }

    private static func parseExpireDate(from url: URL) -> Date? {
        guard let components = URLComponents(url: url, resolvingAgainstBaseURL: false),
              let expItem = components.queryItems?.first(where: { $0.name == "expire" }),
              let value = expItem.value,
              let epoch = TimeInterval(value) else {
            return nil
        }
        return Date(timeIntervalSince1970: epoch)
    }
}
