package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.LyricLine
import com.prabath.peakriff.core.model.LyricWord

object LrcParser {

    private val lrcTagRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val enhancedWordTagRegex = Regex("<(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?>")
    private val ttmlLineRegex = Regex(
        "<p\\b([^>]*)>(.*?)</p>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val ttmlSpanRegex = Regex(
        "<span\\b([^>]*)>(.*?)</span>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val beginAttrRegex = Regex("\\bbegin\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    private val endAttrRegex = Regex("\\bend\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    private val xmlTagRegex = Regex("<[^>]+>")

    fun parseSynced(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val trimmed = raw.trim()
        return if (trimmed.contains("<p", ignoreCase = true) && trimmed.contains("begin=", ignoreCase = true)) {
            parseTtml(trimmed)
        } else {
            parseLrc(trimmed)
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        for (row in raw.lineSequence()) {
            val matches = lrcTagRegex.findAll(row).toList()
            if (matches.isEmpty()) continue
            val contentWithoutLineTags = row.replace(lrcTagRegex, "").trim()
            if (contentWithoutLineTags.isEmpty()) continue

            val enhancedMatches = enhancedWordTagRegex.findAll(contentWithoutLineTags).toList()
            val plainText = if (enhancedMatches.isEmpty()) {
                contentWithoutLineTags
            } else {
                contentWithoutLineTags.replace(enhancedWordTagRegex, "").replace(Regex("\\s+"), " ").trim()
            }
            if (plainText.isEmpty()) continue

            for (m in matches) {
                val timestamp = parseLrcTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues[3]) ?: continue
                val parsedWords = if (enhancedMatches.isNotEmpty() && matches.size == 1) {
                    parseEnhancedWordSegments(contentWithoutLineTags, enhancedMatches, timestamp)
                } else {
                    emptyList()
                }
                lines.add(LyricLine(timeMs = timestamp, text = plainText, words = parsedWords))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun parseEnhancedWordSegments(
        rawContent: String,
        tagMatches: List<MatchResult>,
        lineStartMs: Long,
    ): List<LyricWord> {
        val timedTokens = mutableListOf<Pair<Long, String>>()
        val prefixText = rawContent.substring(0, tagMatches.first().range.first).trim()
        if (prefixText.isNotEmpty()) {
            timedTokens.add(lineStartMs to prefixText)
        }
        for (i in tagMatches.indices) {
            val m = tagMatches[i]
            val ts = parseLrcTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues[3]) ?: continue
            val startIdx = m.range.last + 1
            val endIdx = if (i + 1 < tagMatches.size) tagMatches[i + 1].range.first else rawContent.length
            val chunk = rawContent.substring(startIdx, endIdx).trim()
            if (chunk.isNotEmpty()) {
                timedTokens.add(ts to chunk)
            }
        }
        if (timedTokens.size < 2) return emptyList()
        return timedTokens.mapIndexed { idx, (startMs, token) ->
            val nextStart = timedTokens.getOrNull(idx + 1)?.first
            val endMs = if (nextStart != null && nextStart > startMs) {
                nextStart
            } else {
                startMs + (token.length * 75L).coerceIn(220L, 900L)
            }
            LyricWord(startMs = startMs, endMs = endMs, text = token)
        }
    }

    private fun parseLrcTimestamp(minStr: String, secStr: String, fracRaw: String): Long? {
        val minutes = minStr.toLongOrNull() ?: return null
        val seconds = secStr.toLongOrNull() ?: return null
        val millis = when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }

    private fun parseTtml(raw: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        for (match in ttmlLineRegex.findAll(raw)) {
            val attrs = match.groupValues[1]
            val rawBody = match.groupValues[2]
            val beginStr = beginAttrRegex.find(attrs)?.groupValues?.getOrNull(1) ?: continue
            val beginMs = parseClockOrSeconds(beginStr) ?: continue
            val lineEndMs = endAttrRegex.find(attrs)?.groupValues?.getOrNull(1)?.let(::parseClockOrSeconds)

            val cleanBody = unwrapWrapperSpans(rawBody)
            val parsedWords = parseTtmlWordSpans(cleanBody, lineEndMs)
            val text = if (parsedWords.isNotEmpty()) {
                parsedWords.joinToString(" ") { it.text }
            } else {
                decodeXmlEntities(cleanBody.replace(xmlTagRegex, " "))
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            if (text.isNotEmpty() && !isPureSymbolLine(text)) {
                lines.add(LyricLine(timeMs = beginMs, text = text, words = parsedWords))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    /**
     * Unwraps outer container <span> tags that carry no `begin=` timing attribute (e.g. background
     * vocal wrapper spans `ttm:role="x-bg"`) so leaf timed `<span begin="..." end="...">` tags parse cleanly.
     */
    private fun unwrapWrapperSpans(body: String): String {
        if (!body.contains("<span", ignoreCase = true)) return body
        val openRegex = Regex("<span\\b([^>]*)>", RegexOption.IGNORE_CASE)
        val closeToken = "</span>"
        val out = StringBuilder(body.length)
        val stack = ArrayDeque<Boolean>() // true = kept timed span, false = unwrapped container span
        var i = 0
        while (i < body.length) {
            val nextOpen = body.indexOf("<span", i, ignoreCase = true)
            val nextClose = body.indexOf(closeToken, i, ignoreCase = true)
            val pickOpen = nextOpen >= 0 && (nextClose < 0 || nextOpen < nextClose)
            val pickClose = nextClose >= 0 && !pickOpen

            if (!pickOpen && !pickClose) {
                out.append(body, i, body.length)
                break
            }
            if (pickOpen) {
                out.append(body, i, nextOpen)
                val m = openRegex.matchAt(body, nextOpen)
                if (m != null) {
                    val attrs = m.groupValues[1]
                    val isSelfClosing = attrs.trimEnd().endsWith("/")
                    val hasBegin = beginAttrRegex.containsMatchIn(attrs)
                    if (isSelfClosing) {
                        // Drop empty self-closing span
                    } else if (hasBegin) {
                        stack.addLast(true)
                        out.append(m.value)
                    } else {
                        stack.addLast(false)
                        // Drop wrapper opening tag, keep inner timed spans
                    }
                    i = m.range.last + 1
                } else {
                    out.append(body[nextOpen])
                    i = nextOpen + 1
                }
            } else {
                out.append(body, i, nextClose)
                val keep = if (stack.isNotEmpty()) stack.removeLast() else true
                if (keep) {
                    out.append(body, nextClose, nextClose + closeToken.length)
                }
                i = nextClose + closeToken.length
            }
        }
        return out.toString()
    }

    private fun parseTtmlWordSpans(body: String, lineEndMs: Long?): List<LyricWord> {
        val spans = ttmlSpanRegex.findAll(body).toList()
        if (spans.isEmpty()) return emptyList()

        data class RawSpan(
            val startMs: Long,
            val endMs: Long?,
            val rawText: String,
            val separatedFromPrev: Boolean,
        )

        val rawSpans = mutableListOf<RawSpan>()
        var prevSpanEndIdx = -1
        var prevEndedWithSpace = true

        for (s in spans) {
            val attrs = s.groupValues[1]
            val startStr = beginAttrRegex.find(attrs)?.groupValues?.getOrNull(1) ?: continue
            val startMs = parseClockOrSeconds(startStr) ?: continue
            val endMs = endAttrRegex.find(attrs)?.groupValues?.getOrNull(1)?.let(::parseClockOrSeconds)
            val decoded = decodeXmlEntities(s.groupValues[2].replace(xmlTagRegex, ""))
            if (decoded.isBlank()) continue

            val gap = if (prevSpanEndIdx >= 0 && prevSpanEndIdx <= s.range.first) {
                body.substring(prevSpanEndIdx, s.range.first)
            } else {
                " "
            }
            val separated = prevSpanEndIdx < 0 ||
                prevEndedWithSpace ||
                decoded.first().isWhitespace() ||
                gap.any { it.isWhitespace() }

            rawSpans.add(RawSpan(startMs, endMs, decoded, separated))
            prevSpanEndIdx = s.range.last + 1
            prevEndedWithSpace = decoded.last().isWhitespace()
        }
        if (rawSpans.isEmpty()) return emptyList()

        // Merge contiguous syllable spans (no whitespace between them) into whole words
        data class MergedWord(val startMs: Long, var endMs: Long?, val text: StringBuilder)
        val merged = mutableListOf<MergedWord>()
        for (sp in rawSpans) {
            val trimmed = sp.rawText.trim()
            if (trimmed.isEmpty()) continue
            if (!sp.separatedFromPrev && merged.isNotEmpty()) {
                val last = merged.last()
                last.text.append(trimmed)
                if (sp.endMs != null && (last.endMs == null || sp.endMs > last.endMs!!)) {
                    last.endMs = sp.endMs
                }
            } else {
                merged.add(MergedWord(sp.startMs, sp.endMs, StringBuilder(trimmed)))
            }
        }
        if (merged.size < 2) return emptyList()

        return merged.mapIndexed { idx, mw ->
            val wordText = mw.text.toString()
            val nextStart = merged.getOrNull(idx + 1)?.startMs
            val endMs = when {
                mw.endMs != null && mw.endMs!! > mw.startMs -> mw.endMs!!
                nextStart != null && nextStart > mw.startMs -> nextStart
                lineEndMs != null && lineEndMs > mw.startMs -> lineEndMs
                else -> mw.startMs + (wordText.length * 75L).coerceIn(220L, 900L)
            }
            LyricWord(startMs = mw.startMs, endMs = endMs, text = wordText)
        }
    }

    private fun isPureSymbolLine(text: String): Boolean {
        val stripped = text.replace(Regex("[♪♫♩♬•·\\s]+"), "")
        return stripped.isEmpty()
    }

    private fun decodeXmlEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    fun parseClockOrSeconds(value: String): Long? {
        val v = value.trim()
        if (v.isEmpty()) return null
        // Supports both "12.5s" and plain decimal seconds "8.835" used by studio TTML
        if (!v.contains(":")) {
            val numeric = if (v.endsWith("s", ignoreCase = true)) v.dropLast(1) else v
            val sec = numeric.toDoubleOrNull() ?: return null
            return (sec * 1000.0).toLong().coerceAtLeast(0L)
        }
        val parts = v.split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val s = parts[1].toDoubleOrNull() ?: return null
                (m * 60_000L + (s * 1000.0).toLong()).coerceAtLeast(0L)
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val s = parts[2].toDoubleOrNull() ?: return null
                (h * 3_600_000L + m * 60_000L + (s * 1000.0).toLong()).coerceAtLeast(0L)
            }
            else -> null
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs + 60L) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }

    /**
     * Returns real word-level timestamps when the lyric line already carries them (Enhanced LRC or
     * TTML word spans), or synthesizes natural vocal-cadence word timings weighted by syllable/letter
     * density and punctuation breaths so line-synced LRC sweeps smoothly word by word.
     */
    fun resolveWordsForLine(lines: List<LyricLine>, index: Int): List<LyricWord> {
        val line = lines.getOrNull(index) ?: return emptyList()
        if (line.words.isNotEmpty()) return line.words

        val tokens = tokenizeLine(line.text)
        if (tokens.isEmpty()) return emptyList()

        val lineStart = line.timeMs
        val nextStart = lines.getOrNull(index + 1)?.timeMs
        val rawGapMs = if (nextStart != null && nextStart > lineStart) {
            nextStart - lineStart
        } else {
            (tokens.size * 440L).coerceIn(1_800L, 5_600L)
        }
        val maxNaturalVocalMs = (tokens.size * 680L + 900L).coerceIn(1_600L, 6_800L)
        val singDurationMs = if (nextStart != null) {
            (rawGapMs * 0.88f).toLong().coerceAtMost(maxNaturalVocalMs).coerceAtLeast(520L)
        } else {
            rawGapMs.coerceIn(1_400L, maxNaturalVocalMs)
        }

        val weights = tokens.map(::wordCadenceWeight)
        val totalWeight = weights.sum().coerceAtLeast(1f)
        var cursorWeight = 0f

        return tokens.mapIndexed { i, token ->
            val w = weights[i]
            val startFrac = cursorWeight / totalWeight
            cursorWeight += w
            val endFrac = (cursorWeight / totalWeight).coerceAtLeast(startFrac + 0.02f)
            val wStart = lineStart + (startFrac * singDurationMs).toLong()
            val wEnd = (lineStart + (endFrac * singDurationMs).toLong()).coerceAtLeast(wStart + 85L)
            LyricWord(startMs = wStart, endMs = wEnd, text = token)
        }
    }

    private fun tokenizeLine(text: String): List<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()
        val bySpace = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (bySpace.size > 1 || trimmed.length <= 6) return bySpace
        val hasWideScript = trimmed.any { ch ->
            val cp = ch.code
            cp in 0x3040..0x30FF || cp in 0x4E00..0x9FFF || cp in 0xAC00..0xD7AF
        }
        return if (hasWideScript) trimmed.chunked(2) else bySpace
    }

    private fun wordCadenceWeight(word: String): Float {
        var letters = 0
        var vowels = 0
        for (ch in word) {
            if (ch.isLetterOrDigit()) {
                letters++
                if (ch.lowercaseChar() in "aeiouy") vowels++
            }
        }
        val base = (letters * 0.82f + vowels * 0.55f).coerceAtLeast(2.2f)
        val pauseBonus = when {
            word.endsWith(",") || word.endsWith(";") || word.endsWith("—") -> 1.6f
            word.endsWith("?") || word.endsWith("!") || word.endsWith(".") -> 1.1f
            else -> 0f
        }
        return base + pauseBonus
    }
}
