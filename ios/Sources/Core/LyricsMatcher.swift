import Foundation

struct NormalizedTrackQuery: Sendable {
    let rawTitle: String
    let title: String
    let coreTitle: String
    let artist: String
    let primaryArtist: String
    let artistTokens: Set<String>
    let album: String
    let durationMs: Int64
    let isSpeedVariant: Bool
}

struct LyricsCandidateMeta: Sendable {
    let title: String
    let artist: String
    let durationMs: Int64?
    let isInstrumental: Bool
    let hasWordSync: Bool
    let hasLineSync: Bool
    let hasPlain: Bool
}

struct MatchVerdict: Sendable {
    let accepted: Bool
    let allowSynced: Bool
    let score: Double
}

enum LyricsMatcher {
    private static let speedVariantPattern = #"\b(slowed|ultra\s+slowed|super\s+slowed|sped\s+up|speed\s+up|nightcore|8d|reverb|bass\s+boosted|chopped|screwed|perfect\s+loop|1\s*hour|mashup|remix|bootleg|edit|extended)\b"#
    private static let bracketNoisePattern = #"[\(\[]([^\)\]]*(official|music\s*video|lyric\s*video|lyrics|audio|visualizer|hd|4k|hq|mv|explicit|clean|full\s*song|topic|remaster(ed)?|radio\s*edit|video)[^\)\]]*)[\)\]]"#
    private static let bracketSpeedPattern = #"[\(\[]([^\)\]]*(slowed|sped\s+up|speed\s+up|nightcore|reverb|bass\s+boosted|8d|loop|extended|pitched|remix|edit)[^\)\]]*)[\)\]]"#
    private static let bracketFeatPattern = #"[\(\[](?:feat\.?|ft\.?|featuring|with)\s+[^\)\]]+[\)\]]"#
    private static let inlineFeatPattern = #"\s+(?:feat\.?|ft\.?|featuring)\s+.+$"#
    private static let artistJunkPattern = #"\s*-\s*topic$|\bofficial\s*(music|channel|artist)?\b|\s*vevo$"#
    private static let stopTokens: Set<String> = ["the", "a", "an", "of", "and", "in", "on", "to", "for", "feat", "ft"]

    static func normalizeQuery(title: String, artist: String, album: String = "", durationMs: Int64 = 0) -> NormalizedTrackQuery {
        let rawTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let isSpeedVariant = matches(rawTitle, pattern: speedVariantPattern)

        var cleanedArtist = cleanArtist(artist)
        var cleanedTitle = stripTitleNoise(rawTitle, stripSpeedMarkers: false)

        if let dashRange = cleanedTitle.range(of: " - ") {
            let left = String(cleanedTitle[..<dashRange.lowerBound]).trimmingCharacters(in: .whitespaces)
            let right = String(cleanedTitle[dashRange.upperBound...]).trimmingCharacters(in: .whitespaces)
            if !left.isEmpty && !right.isEmpty {
                let leftSim = tokenOverlap(tokenize(left), tokenize(cleanedArtist))
                if cleanedArtist.isEmpty || leftSim >= 0.45 {
                    cleanedTitle = right
                    if cleanedArtist.isEmpty { cleanedArtist = cleanArtist(left) }
                }
            }
        }

        var coreTitle = stripTitleNoise(cleanedTitle, stripSpeedMarkers: true)
        coreTitle = replace(coreTitle, pattern: bracketFeatPattern, with: "")
        coreTitle = replace(coreTitle, pattern: inlineFeatPattern, with: "")
        coreTitle = replace(coreTitle, pattern: #"\s+"#, with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
        if coreTitle.isEmpty { coreTitle = cleanedTitle }

        let artists = cleanedArtist
            .replacingOccurrences(of: "&", with: ",")
            .replacingOccurrences(of: " feat. ", with: ",", options: .caseInsensitive)
            .replacingOccurrences(of: " ft. ", with: ",", options: .caseInsensitive)
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        return NormalizedTrackQuery(
            rawTitle: rawTitle,
            title: cleanedTitle,
            coreTitle: coreTitle,
            artist: cleanedArtist,
            primaryArtist: artists.first ?? "",
            artistTokens: tokenize(cleanedArtist),
            album: album.trimmingCharacters(in: .whitespacesAndNewlines),
            durationMs: max(0, durationMs),
            isSpeedVariant: isSpeedVariant
        )
    }

    static func scoreCandidate(query: NormalizedTrackQuery, candidate: LyricsCandidateMeta) -> MatchVerdict {
        if candidate.isInstrumental || (!candidate.hasWordSync && !candidate.hasLineSync && !candidate.hasPlain) {
            return MatchVerdict(accepted: false, allowSynced: false, score: 0)
        }

        let candArtist = cleanArtist(candidate.artist)
        let candTitle = stripTitleNoise(candidate.title, stripSpeedMarkers: false)
        let candCore = stripTitleNoise(candTitle, stripSpeedMarkers: true)
        let candIsSpeed = matches(candidate.title, pattern: speedVariantPattern)

        let titleSim = max(
            textSimilarity(query.title, candTitle),
            textSimilarity(query.coreTitle, candCore)
        )
        guard titleSim >= 0.62 else {
            return MatchVerdict(accepted: false, allowSynced: false, score: 0)
        }

        let candArtistTokens = tokenize(candArtist)
        let artistSim: Double
        if query.artistTokens.isEmpty || candArtistTokens.isEmpty {
            artistSim = 0.55
        } else {
            artistSim = max(
                tokenOverlap(query.artistTokens, candArtistTokens),
                textSimilarity(query.primaryArtist, candArtist)
            )
        }
        guard artistSim >= 0.40 || titleSim >= 0.90 else {
            return MatchVerdict(accepted: false, allowSynced: false, score: 0)
        }

        var allowSynced = true
        var durationBonus = 0.0
        if query.isSpeedVariant != candIsSpeed {
            allowSynced = false
        }
        if query.durationMs > 0, let candDur = candidate.durationMs, candDur > 0 {
            let diff = abs(query.durationMs - candDur)
            if diff <= 3_500 {
                durationBonus = 0.22
            } else if diff <= 7_000 {
                durationBonus = 0.10
            } else if diff <= 12_000 {
                allowSynced = false
            } else {
                return MatchVerdict(accepted: false, allowSynced: false, score: 0)
            }
        }

        let syncBonus = allowSynced ? (candidate.hasWordSync ? 0.18 : (candidate.hasLineSync ? 0.10 : 0.0)) : 0.0
        let total = titleSim * 0.58 + artistSim * 0.30 + durationBonus + syncBonus
        return MatchVerdict(accepted: total >= 0.60, allowSynced: allowSynced, score: total)
    }

    static func cleanArtist(_ artist: String) -> String {
        let s = replace(artist, pattern: artistJunkPattern, with: "")
        return replace(s, pattern: #"\s+"#, with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    static func stripTitleNoise(_ title: String, stripSpeedMarkers: Bool) -> String {
        var s = replace(title, pattern: bracketNoisePattern, with: "")
        if stripSpeedMarkers {
            s = replace(s, pattern: bracketSpeedPattern, with: "")
            s = replace(s, pattern: speedVariantPattern, with: "")
        }
        s = replace(s, pattern: #"\s*[|｜]{1,2}\s*.+$"#, with: "")
        return replace(s, pattern: #"\s+"#, with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    static func tokenize(_ text: String) -> Set<String> {
        let folded = text.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: .current)
        let cleaned = replace(folded, pattern: #"[^\p{L}\p{N}]+"#, with: " ")
        let rawTokens = cleaned.split(separator: " ").map(String.init)
        let filtered = rawTokens.filter { $0.count >= 2 && !stopTokens.contains($0) }
        return Set(filtered.isEmpty ? rawTokens : filtered)
    }

    private static func tokenOverlap(_ a: Set<String>, _ b: Set<String>) -> Double {
        guard !a.isEmpty && !b.isEmpty else { return 0 }
        let inter = Double(a.intersection(b).count)
        return inter / Double(min(a.count, b.count))
    }

    private static func textSimilarity(_ a: String, _ b: String) -> Double {
        let ca = canonical(a)
        let cb = canonical(b)
        guard !ca.isEmpty && !cb.isEmpty else { return 0 }
        if ca == cb { return 1.0 }
        if ca.contains(cb) || cb.contains(ca) {
            return max(0.76, Double(min(ca.count, cb.count)) / Double(max(ca.count, cb.count)))
        }
        let tokSim = tokenOverlap(tokenize(a), tokenize(b))
        let levSim = 1.0 - (Double(levenshtein(ca, cb)) / Double(max(ca.count, cb.count)))
        return max(tokSim, levSim)
    }

    private static func canonical(_ text: String) -> String {
        let folded = text.folding(options: [.diacriticInsensitive, .caseInsensitive], locale: .current)
        return replace(folded, pattern: #"[^\p{L}\p{N}]+"#, with: "")
    }

    private static func levenshtein(_ a: String, _ b: String) -> Int {
        let ac = Array(a)
        let bc = Array(b)
        if ac.isEmpty { return bc.count }
        if bc.isEmpty { return ac.count }
        var prev = Array(0...bc.count)
        var curr = Array(repeating: 0, count: bc.count + 1)
        for i in 1...ac.count {
            curr[0] = i
            for j in 1...bc.count {
                let cost = ac[i - 1] == bc[j - 1] ? 0 : 1
                curr[j] = min(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            swap(&prev, &curr)
        }
        return prev[bc.count]
    }

    private static func matches(_ text: String, pattern: String) -> Bool {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { return false }
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: (text as NSString).length)) != nil
    }

    private static func replace(_ text: String, pattern: String, with template: String) -> String {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { return text }
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: (text as NSString).length), withTemplate: template)
    }
}
