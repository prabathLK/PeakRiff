import Foundation

actor LyricsClient {
    static let shared = LyricsClient()

    private var cache: [String: LyricsDocument] = [:]

    func fetchLyrics(for track: Track) async -> LyricsDocument? {
        if let cached = cache[track.id] { return cached }

        let query = LyricsMatcher.normalizeQuery(
            title: track.title,
            artist: track.artist,
            album: track.album,
            durationMs: track.durationMs
        )
        let remoteId = track.remoteId

        // Stage 1: Parallel Official ANDROID_MUSIC Synced Lyrics + Studio Word-Synced TTML
        async let officialTask = queryOfficialCatalogLyrics(remoteId: remoteId)
        async let ttmlTask: LyricsDocument? = (!query.coreTitle.isEmpty && !query.isSpeedVariant)
            ? queryStudioWordTTML(query: query)
            : nil

        let officialDoc = await officialTask
        let ttmlDoc = await ttmlTask

        // Cross-verify Studio Word-Sync TTML against Official first-line timing (±2.5s window)
        if let ttml = ttmlDoc, ttml.isWordSynced {
            let officialAnchor = officialDoc?.lines.first?.timeMs
            let ttmlAnchor = ttml.lines.first?.timeMs
            let aligned: Bool
            if let oa = officialAnchor, let ta = ttmlAnchor {
                aligned = abs(oa - ta) <= 2_500
            } else if officialDoc?.isSynced == true {
                aligned = false
            } else {
                aligned = true
            }
            if aligned {
                cache[track.id] = ttml
                return ttml
            }
        }

        if let official = officialDoc, official.isSynced {
            cache[track.id] = official
            return official
        }

        if let ttml = ttmlDoc, ttml.isSynced {
            cache[track.id] = ttml
            return ttml
        }

        // Stage 2: Verified LRCLIB synced fallback
        if !query.coreTitle.isEmpty, let lrclib = await queryLrclibStrict(query: query), lrclib.isSynced {
            cache[track.id] = lrclib
            return lrclib
        }

        if let plain = officialDoc, let text = plain.plainText, !text.isEmpty {
            cache[track.id] = plain
            return plain
        }
        return nil
    }

    private func queryOfficialCatalogLyrics(remoteId: String) async -> LyricsDocument? {
        guard !remoteId.isEmpty else { return nil }
        guard let nextRoot = try? await RemoteEndpoints.postJSON(
            profile: RemoteEndpoints.mobileAudioProfile,
            path: "next",
            payload: ["videoId": remoteId, "isAudioOnly": true],
            includeVisitorData: true,
            timeout: 9
        ) else { return nil }

        var tabs: [[String: Any]] = []
        JSONWalk.collectObjects(in: nextRoot, matchingKey: "tabRenderer", into: &tabs)
        let lyricsBrowseId = tabs.compactMap { tab -> String? in
            let endpoint = (tab["endpoint"] as? [String: Any])?["browseEndpoint"] as? [String: Any]
            let bid = endpoint?["browseId"] as? String
            return (bid?.hasPrefix("MPLYt") == true) ? bid : nil
        }.first

        guard let browseId = lyricsBrowseId else { return nil }

        guard let browseRoot = try? await RemoteEndpoints.postJSON(
            profile: RemoteEndpoints.mobileAudioProfile,
            path: "browse",
            payload: ["browseId": browseId],
            includeVisitorData: true,
            timeout: 10
        ) else { return nil }

        var timedModels: [[String: Any]] = []
        JSONWalk.collectObjects(in: browseRoot, matchingKey: "timedLyricsModel", into: &timedModels)
        var lines: [LyricLine] = []

        for model in timedModels {
            let lyricsData = model["lyricsData"] as? [[String: Any]] ?? []
            for entry in lyricsData {
                let text = (entry["lyricLine"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
                guard !text.isEmpty else { continue }
                if let cue = entry["cueRange"] as? [String: Any],
                   let startStr = (cue["startTimeMilliseconds"] as? String) ?? (cue["startTimeMilliseconds"] as? Int).map(String.init),
                   let startMs = Int64(startStr) {
                    lines.append(LyricLine(timeMs: startMs, text: text))
                }
            }
        }
        if lines.count >= 2 {
            let sorted = lines.sorted { $0.timeMs < $1.timeMs }
            return LyricsDocument(lines: sorted, plainText: sorted.map(\.text).joined(separator: "\n"), source: "Official Synced")
        }

        var shelfRenderers: [[String: Any]] = []
        JSONWalk.collectObjects(in: browseRoot, matchingKey: "musicDescriptionShelfRenderer", into: &shelfRenderers)
        for shelf in shelfRenderers {
            let plain = JSONWalk.extractRunsText(shelf["description"]).trimmingCharacters(in: .whitespacesAndNewlines)
            if plain.count >= 20 {
                return LyricsDocument(lines: [], plainText: plain, source: "Official Lyrics")
            }
        }
        return nil
    }

    private func queryStudioWordTTML(query: NormalizedTrackQuery) async -> LyricsDocument? {
        var comps = URLComponents(string: "https://lyrics-api.boidu.dev/getLyrics")
        var items = [URLQueryItem(name: "s", value: query.coreTitle)]
        if !query.primaryArtist.isEmpty { items.append(URLQueryItem(name: "a", value: query.primaryArtist)) }
        if query.durationMs > 0 { items.append(URLQueryItem(name: "d", value: String(query.durationMs / 1000))) }
        comps?.queryItems = items
        guard let url = comps?.url else { return nil }

        var req = URLRequest(url: url, timeoutInterval: 8)
        req.setValue("PeakRiff-iOS/1.0.4", forHTTPHeaderField: "User-Agent")

        guard let (data, resp) = try? await RemoteEndpoints.sharedSession.data(for: req),
              let http = resp as? HTTPURLResponse, (200..<300).contains(http.statusCode),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let ttml = (json["ttml"] as? String) ?? (json["lyrics"] as? String),
              !ttml.isEmpty else { return nil }

        let parsed = LrcParser.parseSynced(ttml)
        guard parsed.count >= 3 else { return nil }

        // Duration sanity gate against track duration
        if query.durationMs > 0, let lastLineMs = parsed.last?.timeMs {
            if lastLineMs > query.durationMs + 15_000 { return nil }
        }
        let isWord = parsed.contains { $0.hasWordTimings }
        return LyricsDocument(
            lines: parsed,
            plainText: parsed.map(\.text).joined(separator: "\n"),
            source: isWord ? "Word Synced" : "Synced Lyrics"
        )
    }

    private func queryLrclibStrict(query: NormalizedTrackQuery) async -> LyricsDocument? {
        var comps = URLComponents(string: "https://lrclib.net/api/search")
        let qText = query.primaryArtist.isEmpty ? query.coreTitle : "\(query.coreTitle) \(query.primaryArtist)"
        comps?.queryItems = [URLQueryItem(name: "q", value: qText)]
        guard let url = comps?.url else { return nil }

        var req = URLRequest(url: url, timeoutInterval: 8)
        req.setValue("PeakRiff-iOS/1.0.4 (https://peakriff.prabath.top)", forHTTPHeaderField: "User-Agent")

        guard let (data, resp) = try? await RemoteEndpoints.sharedSession.data(for: req),
              let http = resp as? HTTPURLResponse, (200..<300).contains(http.statusCode),
              let list = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
            return nil
        }

        var bestDoc: LyricsDocument?
        var bestScore = 0.0

        for entry in list.prefix(12) {
            let synced = entry["syncedLyrics"] as? String
            let plain = entry["plainLyrics"] as? String
            let title = entry["trackName"] as? String ?? ""
            let artist = entry["artistName"] as? String ?? ""
            let durSec = entry["duration"] as? Double
            let instrumental = entry["instrumental"] as? Bool ?? false

            let parsedLines = LrcParser.parseSynced(synced)
            let meta = LyricsCandidateMeta(
                title: title,
                artist: artist,
                durationMs: durSec.map { Int64(($0 * 1000.0).rounded()) },
                isInstrumental: instrumental,
                hasWordSync: parsedLines.contains { $0.hasWordTimings },
                hasLineSync: !parsedLines.isEmpty,
                hasPlain: !(plain ?? "").isEmpty
            )
            let verdict = LyricsMatcher.scoreCandidate(query: query, candidate: meta)
            if verdict.accepted && verdict.score > bestScore {
                bestScore = verdict.score
                bestDoc = LyricsDocument(
                    lines: verdict.allowSynced ? parsedLines : [],
                    plainText: plain ?? parsedLines.map(\.text).joined(separator: "\n"),
                    source: "LRCLIB"
                )
            }
        }
        return bestDoc
    }
}
