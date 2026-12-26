import Foundation

enum LrcParser {
    private static let lrcTagRegex = try! NSRegularExpression(pattern: #"\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]"#)
    private static let enhancedWordRegex = try! NSRegularExpression(pattern: #"<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>"#)
    private static let ttmlLineRegex = try! NSRegularExpression(pattern: #"<p\b([^>]*)>(.*?)</p>"#, options: [.caseInsensitive, .dotMatchesLineSeparators])
    private static let ttmlSpanRegex = try! NSRegularExpression(pattern: #"<span\b([^>]*)>(.*?)</span>"#, options: [.caseInsensitive, .dotMatchesLineSeparators])
    private static let beginAttrRegex = try! NSRegularExpression(pattern: #"\bbegin\s*=\s*"([^"]+)""#, options: [.caseInsensitive])
    private static let endAttrRegex = try! NSRegularExpression(pattern: #"\bend\s*=\s*"([^"]+)""#, options: [.caseInsensitive])
    private static let xmlTagRegex = try! NSRegularExpression(pattern: #"<[^>]+>"#)

    static func parseSynced(_ raw: String?) -> [LyricLine] {
        guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return [] }
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.range(of: "<p", options: .caseInsensitive) != nil &&
            trimmed.range(of: "begin=", options: .caseInsensitive) != nil {
            return parseTTML(trimmed)
        }
        return parseLRC(trimmed)
    }

    static func parseLRC(_ raw: String) -> [LyricLine] {
        var lines: [LyricLine] = []
        for rowSub in raw.split(whereSeparator: \.isNewline) {
            let row = String(rowSub)
            let nsRow = row as NSString
            let matches = lrcTagRegex.matches(in: row, range: NSRange(location: 0, length: nsRow.length))
            guard !matches.isEmpty else { continue }

            let content = lrcTagRegex
                .stringByReplacingMatches(in: row, range: NSRange(location: 0, length: nsRow.length), withTemplate: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
            guard !content.isEmpty else { continue }

            let nsContent = content as NSString
            let wordMatches = enhancedWordRegex.matches(in: content, range: NSRange(location: 0, length: nsContent.length))
            let plainText: String
            if wordMatches.isEmpty {
                plainText = content
            } else {
                plainText = enhancedWordRegex
                    .stringByReplacingMatches(in: content, range: NSRange(location: 0, length: nsContent.length), withTemplate: "")
                    .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
                    .trimmingCharacters(in: .whitespacesAndNewlines)
            }
            guard !plainText.isEmpty, !isPureSymbolLine(plainText) else { continue }

            for m in matches {
                guard let ts = parseLrcTimestamp(row: nsRow, match: m) else { continue }
                let words: [LyricWord]
                if !wordMatches.isEmpty && matches.count == 1 {
                    words = parseEnhancedWords(content: nsContent, matches: wordMatches, lineStartMs: ts)
                } else {
                    words = []
                }
                lines.append(LyricLine(timeMs: ts, text: plainText, words: words))
            }
        }
        return lines.sorted { $0.timeMs < $1.timeMs }
    }

    static func parseTTML(_ raw: String) -> [LyricLine] {
        let nsRaw = raw as NSString
        let matches = ttmlLineRegex.matches(in: raw, range: NSRange(location: 0, length: nsRaw.length))
        var lines: [LyricLine] = []

        for m in matches {
            let attrs = nsRaw.substring(with: m.range(at: 1))
            let body = nsRaw.substring(with: m.range(at: 2))
            guard let beginStr = firstCapture(in: attrs, regex: beginAttrRegex),
                  let beginMs = parseClockOrSeconds(beginStr) else { continue }
            let lineEndMs = firstCapture(in: attrs, regex: endAttrRegex).flatMap(parseClockOrSeconds)

            let cleanBody = unwrapWrapperSpans(body)
            let words = parseTTMLWords(body: cleanBody, lineEndMs: lineEndMs)
            let text: String
            if !words.isEmpty {
                text = words.map(\.text).joined(separator: " ")
            } else {
                let stripped = xmlTagRegex.stringByReplacingMatches(
                    in: cleanBody,
                    range: NSRange(location: 0, length: (cleanBody as NSString).length),
                    withTemplate: " "
                )
                text = decodeXMLEntities(stripped)
                    .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
                    .trimmingCharacters(in: .whitespacesAndNewlines)
            }
            if !text.isEmpty && !isPureSymbolLine(text) {
                lines.append(LyricLine(timeMs: beginMs, text: text, words: words))
            }
        }
        return lines.sorted { $0.timeMs < $1.timeMs }
    }

    static func formatLrcTag(ms: Int64) -> String {
        let clamped = max(0, ms)
        let mins = clamped / 60_000
        let secs = (clamped % 60_000) / 1_000
        let centis = (clamped % 1_000) / 10
        return String(format: "[%02d:%02d.%02d]", mins, secs, centis)
    }

    private static func parseEnhancedWords(content: NSString, matches: [NSTextCheckingResult], lineStartMs: Int64) -> [LyricWord] {
        var tokens: [(Int64, String)] = []
        if let first = matches.first, first.range.location > 0 {
            let prefix = content.substring(to: first.range.location).trimmingCharacters(in: .whitespacesAndNewlines)
            if !prefix.isEmpty { tokens.append((lineStartMs, prefix)) }
        }
        for i in matches.indices {
            let m = matches[i]
            guard let ts = parseLrcTimestamp(row: content, match: m) else { continue }
            let startIdx = m.range.location + m.range.length
            let endIdx = (i + 1 < matches.count) ? matches[i + 1].range.location : content.length
            guard endIdx > startIdx else { continue }
            let chunk = content.substring(with: NSRange(location: startIdx, length: endIdx - startIdx))
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !chunk.isEmpty { tokens.append((ts, chunk)) }
        }
        guard tokens.count >= 2 else { return [] }
        return tokens.enumerated().map { idx, item in
            let nextStart = (idx + 1 < tokens.count) ? tokens[idx + 1].0 : nil
            let endMs: Int64
            if let ns = nextStart, ns > item.0 {
                endMs = ns
            } else {
                endMs = item.0 + Int64(min(900, max(220, item.1.count * 75)))
            }
            return LyricWord(startMs: item.0, endMs: endMs, text: item.1)
        }
    }

    private static func parseTTMLWords(body: String, lineEndMs: Int64?) -> [LyricWord] {
        let nsBody = body as NSString
        let matches = ttmlSpanRegex.matches(in: body, range: NSRange(location: 0, length: nsBody.length))
        var rawWords: [(Int64, Int64?, String)] = []

        for m in matches {
            let attrs = nsBody.substring(with: m.range(at: 1))
            let inner = nsBody.substring(with: m.range(at: 2))
            guard let beginStr = firstCapture(in: attrs, regex: beginAttrRegex),
                  let startMs = parseClockOrSeconds(beginStr) else { continue }
            let endMs = firstCapture(in: attrs, regex: endAttrRegex).flatMap(parseClockOrSeconds)
            let plain = decodeXMLEntities(
                xmlTagRegex.stringByReplacingMatches(in: inner, range: NSRange(location: 0, length: (inner as NSString).length), withTemplate: "")
            ).trimmingCharacters(in: .whitespacesAndNewlines)
            if !plain.isEmpty {
                rawWords.append((startMs, endMs, plain))
            }
        }
        guard rawWords.count >= 2 else { return [] }
        return rawWords.enumerated().map { idx, item in
            let nextStart = (idx + 1 < rawWords.count) ? rawWords[idx + 1].0 : lineEndMs
            let resolvedEnd: Int64
            if let explicit = item.1, explicit > item.0 {
                resolvedEnd = explicit
            } else if let ns = nextStart, ns > item.0 {
                resolvedEnd = ns
            } else {
                resolvedEnd = item.0 + Int64(min(900, max(220, item.2.count * 75)))
            }
            return LyricWord(startMs: item.0, endMs: resolvedEnd, text: item.2)
        }
    }

    private static func unwrapWrapperSpans(_ body: String) -> String {
        guard body.range(of: "<span", options: .caseInsensitive) != nil else { return body }
        guard let openRegex = try? NSRegularExpression(pattern: #"<span\b([^>]*)>"#, options: [.caseInsensitive]) else {
            return body
        }
        var output = ""
        var stack: [Bool] = []
        var cursor = body.startIndex
        let closeTag = "</span>"

        while cursor < body.endIndex {
            let openRange = body.range(of: "<span", options: .caseInsensitive, range: cursor..<body.endIndex)
            let closeRange = body.range(of: closeTag, options: .caseInsensitive, range: cursor..<body.endIndex)

            let pickOpen: Bool
            if let o = openRange, let c = closeRange {
                pickOpen = o.lowerBound < c.lowerBound
            } else {
                pickOpen = openRange != nil
            }

            if pickOpen, let o = openRange {
                output.append(contentsOf: body[cursor..<o.lowerBound])
                let nsRange = NSRange(o.lowerBound..<body.endIndex, in: body)
                if let match = openRegex.firstMatch(in: body, options: .anchored, range: nsRange),
                   let fullRange = Range(match.range, in: body),
                   let attrsRange = Range(match.range(at: 1), in: body) {
                    let attrs = String(body[attrsRange])
                    let selfClosing = attrs.trimmingCharacters(in: .whitespaces).hasSuffix("/")
                    let hasBegin = beginAttrRegex.firstMatch(in: attrs, range: NSRange(location: 0, length: (attrs as NSString).length)) != nil
                    if !selfClosing {
                        if hasBegin {
                            output.append(contentsOf: body[fullRange])
                            stack.append(true)
                        } else {
                            stack.append(false)
                        }
                    }
                    cursor = fullRange.upperBound
                } else {
                    output.append(contentsOf: body[o])
                    cursor = o.upperBound
                }
            } else if let c = closeRange {
                output.append(contentsOf: body[cursor..<c.lowerBound])
                let keep = stack.popLast() ?? true
                if keep {
                    output.append(contentsOf: body[c])
                }
                cursor = c.upperBound
            } else {
                output.append(contentsOf: body[cursor..<body.endIndex])
                break
            }
        }
        return output
    }

    private static func parseLrcTimestamp(row: NSString, match: NSTextCheckingResult) -> Int64? {
        guard let mins = Int64(row.substring(with: match.range(at: 1))),
              let secs = Int64(row.substring(with: match.range(at: 2))) else { return nil }
        var millis: Int64 = 0
        if match.range(at: 3).location != NSNotFound {
            let frac = row.substring(with: match.range(at: 3))
            switch frac.count {
            case 1: millis = (Int64(frac) ?? 0) * 100
            case 2: millis = (Int64(frac) ?? 0) * 10
            default: millis = Int64(frac.prefix(3)) ?? 0
            }
        }
        return mins * 60_000 + secs * 1_000 + millis
    }

    static func parseClockOrSeconds(_ raw: String) -> Int64? {
        let s = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if s.hasSuffix("ms"), let v = Double(s.dropLast(2)) { return Int64(v.rounded()) }
        if s.hasSuffix("s"), let v = Double(s.dropLast()) { return Int64((v * 1000.0).rounded()) }
        let parts = s.split(separator: ":")
        if parts.count == 1, let sec = Double(s) {
            return Int64((sec * 1000.0).rounded())
        }
        if parts.count == 2, let m = Int64(parts[0]), let sec = Double(parts[1]) {
            return m * 60_000 + Int64((sec * 1000.0).rounded())
        }
        if parts.count == 3, let h = Int64(parts[0]), let m = Int64(parts[1]), let sec = Double(parts[2]) {
            return h * 3_600_000 + m * 60_000 + Int64((sec * 1000.0).rounded())
        }
        return nil
    }

    private static func firstCapture(in text: String, regex: NSRegularExpression) -> String? {
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              m.numberOfRanges > 1,
              m.range(at: 1).location != NSNotFound else { return nil }
        return ns.substring(with: m.range(at: 1))
    }

    static func decodeXMLEntities(_ text: String) -> String {
        text
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: "&lt;", with: "<")
            .replacingOccurrences(of: "&gt;", with: ">")
            .replacingOccurrences(of: "&quot;", with: "\"")
            .replacingOccurrences(of: "&#39;", with: "'")
            .replacingOccurrences(of: "&apos;", with: "'")
    }

    private static func isPureSymbolLine(_ text: String) -> Bool {
        let cleaned = text.trimmingCharacters(in: CharacterSet.whitespacesAndNewlines.union(CharacterSet(charactersIn: "♪♫🎵🎶•·-—–_~*")))
        return cleaned.isEmpty
    }
}
