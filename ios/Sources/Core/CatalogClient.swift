import Foundation

actor CatalogClient {
    static let shared = CatalogClient()

    func loadHomeSections() async throws -> [CatalogSection] {
        let root = try await RemoteEndpoints.postJSON(
            profile: RemoteEndpoints.browseProfile,
            path: "browse",
            payload: ["browseId": "FEmusic_home"],
            includeVisitorData: true,
            timeout: 12
        )

        var shelves: [[String: Any]] = []
        JSONWalk.collectObjects(in: root, matchingKey: "musicCarouselShelfRenderer", into: &shelves)
        JSONWalk.collectObjects(in: root, matchingKey: "musicShelfRenderer", into: &shelves)

        var sections: [CatalogSection] = []
        var seenTitles = Set<String>()

        for (idx, shelf) in shelves.enumerated() {
            let header = (shelf["header"] as? [String: Any])?["musicCarouselShelfBasicHeaderRenderer"] as? [String: Any]
            let title = JSONWalk.extractRunsText(header?["title"] ?? shelf["title"])
                .trimmingCharacters(in: .whitespacesAndNewlines)
            guard !title.isEmpty else { continue }
            let lower = title.lowercased()
            if lower.contains("podcast") || lower.contains("episode") || lower.contains("concert") || lower.contains("merch") {
                continue
            }
            guard seenTitles.insert(lower).inserted else { continue }

            let contents = shelf["contents"] as? [[String: Any]] ?? []
            var tracks: [Track] = []
            var seenIds = Set<String>()

            for entry in contents {
                if let listItem = entry["musicResponsiveListItemRenderer"] as? [String: Any],
                   let t = Self.parseListItem(listItem),
                   seenIds.insert(t.id).inserted {
                    tracks.append(t)
                } else if let twoRow = entry["musicTwoRowItemRenderer"] as? [String: Any],
                          let t = Self.parseTwoRowItem(twoRow),
                          seenIds.insert(t.id).inserted {
                    tracks.append(t)
                }
            }

            if !tracks.isEmpty {
                let strapline = JSONWalk.extractRunsText(header?["strapline"]).trimmingCharacters(in: .whitespacesAndNewlines)
                sections.append(CatalogSection(
                    id: "home_\(idx)_\(lower)",
                    title: title,
                    subtitle: strapline,
                    tracks: Array(tracks.prefix(16))
                ))
            }
            if sections.count >= 8 { break }
        }
        return sections
    }

    func searchTracks(query: String, limit: Int = 24) async throws -> [Track] {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return [] }

        let root = try await RemoteEndpoints.postJSON(
            profile: RemoteEndpoints.browseProfile,
            path: "search",
            payload: [
                "query": trimmed,
                "params": "EgWKAQIIAWoMEAMQBBAJEAoQBRAV",
            ],
            includeVisitorData: true,
            timeout: 11
        )

        var items: [[String: Any]] = []
        JSONWalk.collectObjects(in: root, matchingKey: "musicResponsiveListItemRenderer", into: &items)

        var tracks: [Track] = []
        var seen = Set<String>()
        for item in items {
            if let t = Self.parseListItem(item), seen.insert(t.id).inserted {
                tracks.append(t)
                if tracks.count >= limit { break }
            }
        }

        // Broad fallback without songs-only filter if strict filter returned few results
        if tracks.count < 5 {
            if let broadRoot = try? await RemoteEndpoints.postJSON(
                profile: RemoteEndpoints.browseProfile,
                path: "search",
                payload: ["query": trimmed],
                includeVisitorData: true,
                timeout: 10
            ) {
                var broadItems: [[String: Any]] = []
                JSONWalk.collectObjects(in: broadRoot, matchingKey: "musicResponsiveListItemRenderer", into: &broadItems)
                for item in broadItems {
                    if let t = Self.parseListItem(item), seen.insert(t.id).inserted {
                        tracks.append(t)
                        if tracks.count >= limit { break }
                    }
                }
            }
        }
        return tracks
    }

    func fetchSimilarTracks(for track: Track, limit: Int = 12) async -> [Track] {
        guard let root = try? await RemoteEndpoints.postJSON(
            profile: RemoteEndpoints.browseProfile,
            path: "next",
            payload: [
                "videoId": track.remoteId,
                "playlistId": "RDAMVM\(track.remoteId)",
                "isAudioOnly": true,
            ],
            includeVisitorData: true,
            timeout: 9
        ) else {
            return []
        }

        var renderers: [[String: Any]] = []
        JSONWalk.collectObjects(in: root, matchingKey: "playlistPanelVideoRenderer", into: &renderers)
        var out: [Track] = []
        var seen: Set<String> = [track.id]

        for r in renderers {
            guard let vid = r["videoId"] as? String, !vid.isEmpty else { continue }
            let id = "stream:\(vid)"
            guard seen.insert(id).inserted else { continue }
            let title = JSONWalk.extractRunsText(r["title"]).trimmingCharacters(in: .whitespacesAndNewlines)
            guard !title.isEmpty else { continue }
            let byline = JSONWalk.extractRunsText(r["shortBylineText"] ?? r["longBylineText"])
            let artist = byline.components(separatedBy: " • ").first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? "Unknown Artist"
            let durText = JSONWalk.extractRunsText(r["lengthText"])
            let durMs = DurationFormatting.parseToMs(durText) ?? 0
            let art = JSONWalk.bestThumbnailURL(from: r["thumbnail"])
            out.append(Track(id: id, title: title, artist: artist, durationMs: durMs, artworkUrl: art))
            if out.count >= limit { break }
        }
        return out
    }

    static func parseListItem(_ item: [String: Any]) -> Track? {
        guard let videoId = extractVideoId(from: item), !videoId.isEmpty else { return nil }
        let columns = item["flexColumns"] as? [[String: Any]] ?? []
        guard !columns.isEmpty else { return nil }

        let title = extractFlexColumnText(columns[0]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { return nil }

        var artist = "Unknown Artist"
        var album = ""
        var durationMs: Int64 = 0

        if columns.count > 1 {
            let metaText = extractFlexColumnText(columns[1])
            let parts = metaText
                .components(separatedBy: " • ")
                .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                .filter { !$0.isEmpty }

            let filtered = parts.filter { part in
                let lower = part.lowercased()
                if lower == "song" || lower == "video" || lower == "single" || lower == "ep" {
                    return false
                }
                if let parsed = DurationFormatting.parseToMs(part) {
                    durationMs = parsed
                    return false
                }
                if lower.hasSuffix("plays") || lower.hasSuffix("views") {
                    return false
                }
                return true
            }
            if let first = filtered.first, !first.isEmpty {
                artist = first
            }
            if filtered.count > 1 {
                album = filtered[1]
            }
        }

        if durationMs == 0, let fixedCols = item["fixedColumns"] as? [[String: Any]] {
            for col in fixedCols {
                let text = extractFlexColumnText(col)
                if let parsed = DurationFormatting.parseToMs(text) {
                    durationMs = parsed
                    break
                }
            }
        }

        let art = JSONWalk.bestThumbnailURL(from: item["thumbnail"])
        return Track(
            id: "stream:\(videoId)",
            title: title,
            artist: artist,
            album: album,
            durationMs: durationMs,
            artworkUrl: art
        )
    }

    static func parseTwoRowItem(_ card: [String: Any]) -> Track? {
        guard let nav = card["navigationEndpoint"] as? [String: Any],
              let watch = nav["watchEndpoint"] as? [String: Any],
              let videoId = watch["videoId"] as? String,
              !videoId.isEmpty else {
            return nil
        }
        let title = JSONWalk.extractRunsText(card["title"]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { return nil }
        let subtitle = JSONWalk.extractRunsText(card["subtitle"])
        let parts = subtitle
            .components(separatedBy: " • ")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty && $0.lowercased() != "song" && $0.lowercased() != "video" }
        let artist = parts.first ?? "Unknown Artist"
        let art = JSONWalk.bestThumbnailURL(from: card["thumbnailRenderer"])
        return Track(
            id: "stream:\(videoId)",
            title: title,
            artist: artist,
            durationMs: 0,
            artworkUrl: art
        )
    }

    private static func extractVideoId(from item: [String: Any]) -> String? {
        if let playlistData = item["playlistItemData"] as? [String: Any],
           let vid = playlistData["videoId"] as? String, !vid.isEmpty {
            return vid
        }
        if let overlay = item["overlay"] as? [String: Any],
           let thumb = overlay["musicItemThumbnailOverlayRenderer"] as? [String: Any],
           let content = thumb["content"] as? [String: Any],
           let playBtn = content["musicPlayButtonRenderer"] as? [String: Any],
           let nav = playBtn["playNavigationEndpoint"] as? [String: Any],
           let watch = nav["watchEndpoint"] as? [String: Any],
           let vid = watch["videoId"] as? String, !vid.isEmpty {
            return vid
        }
        if let columns = item["flexColumns"] as? [[String: Any]] {
            for col in columns {
                if let renderer = col["musicResponsiveListItemFlexColumnRenderer"] as? [String: Any],
                   let text = renderer["text"] as? [String: Any],
                   let runs = text["runs"] as? [[String: Any]] {
                    for run in runs {
                        if let nav = run["navigationEndpoint"] as? [String: Any],
                           let watch = nav["watchEndpoint"] as? [String: Any],
                           let vid = watch["videoId"] as? String, !vid.isEmpty {
                            return vid
                        }
                    }
                }
            }
        }
        return nil
    }

    private static func extractFlexColumnText(_ col: [String: Any]) -> String {
        if let renderer = col["musicResponsiveListItemFlexColumnRenderer"] as? [String: Any] {
            return JSONWalk.extractRunsText(renderer["text"])
        }
        if let renderer = col["musicResponsiveListItemFixedColumnRenderer"] as? [String: Any] {
            return JSONWalk.extractRunsText(renderer["text"])
        }
        return ""
    }
}
