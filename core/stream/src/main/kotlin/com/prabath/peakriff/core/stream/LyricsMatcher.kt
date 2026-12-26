package com.prabath.peakriff.core.stream

import java.text.Normalizer
import kotlin.math.abs

data class NormalizedTrackQuery(
    val rawTitle: String,
    val title: String,
    val coreTitle: String,
    val artist: String,
    val primaryArtist: String,
    val allArtists: List<String>,
    val artistTokens: Set<String>,
    val album: String,
    val durationMs: Long,
    val isSpeedVariant: Boolean,
)

data class LyricsCandidateMeta(
    val title: String,
    val artist: String,
    val durationMs: Long?,
    val isInstrumental: Boolean = false,
    val hasWordSync: Boolean = false,
    val hasLineSync: Boolean = false,
    val hasPlain: Boolean = false,
)

data class MatchVerdict(
    val accepted: Boolean,
    val allowSynced: Boolean,
    val score: Double,
)

/**
 * Normalizes track and candidate metadata (including `"Artist - Title"` packed titles) and verifies
 * lyric candidates tightly on title, artist, and audio duration so synced timing stays locked to the song.
 */
object LyricsMatcher {

    private val speedVariantRegex = Regex(
        "\\b(slowed|ultra\\s+slowed|super\\s+slowed|sped\\s+up|speed\\s+up|nightcore|8d|reverb|bass\\s+boosted|chopped|screwed|perfect\\s+loop|1\\s*hour|mashup|remix|bootleg|edit|extended)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val bracketNoiseRegex = Regex(
        "[(\\[]([^)\\]]*(official|music\\s*video|lyric\\s*video|lyrics|audio|visualizer|visualiser|hd|4k|hq|mv|explicit|clean|full\\s*song|topic|remaster(ed)?|radio\\s*edit|video)[^)\\]]*)[)\\]]",
        RegexOption.IGNORE_CASE,
    )
    private val bracketSpeedRegex = Regex(
        "[(\\[]([^)\\]]*(slowed|sped\\s*up|speed\\s+up|nightcore|reverb|bass\\s+boosted|8d|loop|extended|pitched|remix|edit)[^)\\]]*)[)\\]]",
        RegexOption.IGNORE_CASE,
    )
    private val bracketFeatRegex = Regex(
        "[(\\[](?:feat\\.?|ft\\.?|featuring|with)\\s+[^)\\]]+[)\\]]",
        RegexOption.IGNORE_CASE,
    )
    private val inlineFeatRegex = Regex(
        "\\s+(?:feat\\.?|ft\\.?|featuring)\\s+.+$",
        RegexOption.IGNORE_CASE,
    )
    private val trailingPipeRegex = Regex("\\s*[|｜]{1,2}\\s*.+$")
    private val trailingDashNoiseRegex = Regex(
        "\\s+[—–-]\\s*(official|lyric|audio|music\\s*video|visualizer|perfect\\s*loop|best\\s*part).*$",
        RegexOption.IGNORE_CASE,
    )
    private val artistSplitRegex = Regex(
        "\\s*(?:,|&|\\+|/|\\bx\\b|×|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)\\s*",
        RegexOption.IGNORE_CASE,
    )
    private val artistJunkRegex = Regex(
        "\\s*-\\s*topic$|\\bofficial\\s*(music|channel|artist)?\\b|\\s*vevo$",
        RegexOption.IGNORE_CASE,
    )
    private val diacriticsRegex = Regex("\\p{Mn}+")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}]+")
    private val stopTokens = setOf("the", "a", "an", "of", "and", "in", "on", "to", "for", "feat", "ft")

    fun normalizeQuery(
        title: String,
        artist: String,
        album: String = "",
        durationMs: Long = 0L,
    ): NormalizedTrackQuery {
        val rawTitle = title.trim()
        val isSpeedVariant = speedVariantRegex.containsMatchIn(rawTitle)

        var cleanedArtist = cleanArtist(artist)
        var cleanedTitle = stripTitleNoise(rawTitle, stripSpeedMarkers = false)

        val split = stripEmbeddedArtistPrefix(cleanedTitle, cleanedArtist)
        cleanedTitle = split.first
        if (cleanedArtist.isBlank() || (!cleanedArtist.contains(' ') && split.second.contains(' '))) {
            if (split.second.isNotBlank()) cleanedArtist = cleanArtist(split.second)
        }

        val coreTitle = stripTitleNoise(cleanedTitle, stripSpeedMarkers = true)
            .replace(bracketFeatRegex, "")
            .replace(inlineFeatRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { cleanedTitle }

        val allArtists = cleanedArtist
            .split(artistSplitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val primaryArtist = allArtists.firstOrNull().orEmpty()
        val artistTokens = tokenize(cleanedArtist)

        val cleanAlbum = album.trim().takeUnless {
            it.isBlank() ||
                it.equals("Unknown Album", true) ||
                it.equals("Single", true) ||
                canonicalText(it) == canonicalText(coreTitle)
        }.orEmpty()

        return NormalizedTrackQuery(
            rawTitle = rawTitle,
            title = cleanedTitle,
            coreTitle = coreTitle,
            artist = cleanedArtist,
            primaryArtist = primaryArtist,
            allArtists = allArtists,
            artistTokens = artistTokens,
            album = cleanAlbum,
            durationMs = durationMs.coerceAtLeast(0L),
            isSpeedVariant = isSpeedVariant,
        )
    }

    fun scoreCandidate(
        query: NormalizedTrackQuery,
        candidate: LyricsCandidateMeta,
    ): MatchVerdict {
        if (candidate.isInstrumental) return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
        if (!candidate.hasWordSync && !candidate.hasLineSync && !candidate.hasPlain) {
            return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
        }

        val candCleanArtist = cleanArtist(candidate.artist)
        val candRawCleaned = stripTitleNoise(candidate.title, stripSpeedMarkers = false)
        // Strip packed "Artist - Song Title" from candidate title too (very common in LRCLIB!)
        val candTitleUnpacked = stripEmbeddedArtistPrefix(
            title = candRawCleaned,
            knownArtist = listOf(candCleanArtist, query.artist).filter { it.isNotBlank() }.joinToString(", "),
        ).first
        val candCoreTitle = stripTitleNoise(candTitleUnpacked, stripSpeedMarkers = true)
            .replace(bracketFeatRegex, "")
            .replace(inlineFeatRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { candTitleUnpacked }
        val candIsSpeedVariant = speedVariantRegex.containsMatchIn(candidate.title)

        val exactTitleSim = maxOf(
            textSimilarity(query.title, candRawCleaned),
            textSimilarity(query.title, candTitleUnpacked),
        )
        val coreTitleSim = textSimilarity(query.coreTitle, candCoreTitle)
        val titleSim = maxOf(exactTitleSim, coreTitleSim, textSimilarity(query.coreTitle, candTitleUnpacked))

        val queryTitleTokens = meaningfulTokens(query.coreTitle)
        val minTitleThreshold = if (queryTitleTokens.size <= 1) 0.78 else 0.60
        if (titleSim < minTitleThreshold) {
            return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
        }

        val hasQueryArtist = query.artistTokens.isNotEmpty()
        val candArtistTokens = tokenize(candCleanArtist)
        val artistSim = when {
            !hasQueryArtist || candArtistTokens.isEmpty() -> 0.55
            else -> artistSimilarity(query.artist, candCleanArtist)
        }

        val candDurationMs = candidate.durationMs?.takeIf { it > 10_000L }
        val queryDurationMs = query.durationMs.takeIf { it > 10_000L }
        val durationDiffMs = if (queryDurationMs != null && candDurationMs != null) {
            abs(queryDurationMs - candDurationMs)
        } else {
            null
        }

        // Strict artist verification gate: prevents unrelated artists with similar song names
        if (hasQueryArtist && candArtistTokens.isNotEmpty() && artistSim < 0.42) {
            val exactDurationMultiWord =
                titleSim >= 0.88 &&
                    queryTitleTokens.size >= 2 &&
                    canonicalText(query.coreTitle).length >= 10 &&
                    durationDiffMs != null &&
                    durationDiffMs <= 3_500L
            if (!exactDurationMultiWord) {
                return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
            }
        }

        // Tight sync gate:
        // - Normal songs: <= 6.0s difference (handles small YouTube padding/fade while blocking wrong versions)
        // - Speed/remix variants: <= 3.0s AND candidate must match the speed variant (never normal-speed drift!)
        var allowSynced = candidate.hasWordSync || candidate.hasLineSync
        if (durationDiffMs != null && queryDurationMs != null) {
            val syncLimitMs = if (query.isSpeedVariant) 3_000L else 6_000L
            val syncOk = durationDiffMs <= syncLimitMs &&
                (!query.isSpeedVariant || candIsSpeedVariant || exactTitleSim >= 0.86)
            val plainLimitMs = if (query.isSpeedVariant) 0L else 18_000L
            val plainOk = !query.isSpeedVariant && durationDiffMs <= plainLimitMs && artistSim >= 0.45

            if (!syncOk && !plainOk) {
                return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
            }
            if (!syncOk) {
                allowSynced = false
            }
        } else {
            if (query.isSpeedVariant) {
                return MatchVerdict(accepted = false, allowSynced = false, score = 0.0)
            }
            allowSynced = false
        }

        val durationBonus = when {
            durationDiffMs == null -> 0.0
            durationDiffMs <= 1_500L -> 24.0
            durationDiffMs <= 3_500L -> 19.0
            durationDiffMs <= 6_000L -> 14.0
            durationDiffMs <= 12_000L -> 6.0
            else -> 0.0
        }
        val syncBonus = when {
            allowSynced && candidate.hasWordSync -> 18.0
            allowSynced && candidate.hasLineSync -> 12.0
            else -> 0.0
        }
        val totalScore = titleSim * 44.0 + artistSim * 32.0 + durationBonus + syncBonus
        return MatchVerdict(accepted = true, allowSynced = allowSynced, score = totalScore)
    }

    fun isPureInstrumentalPlaceholder(lyrics: String): Boolean {
        val cleaned = lyrics.lines()
            .map { it.replace(Regex("\\[[^]]*]"), "").trim() }
            .filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return true
        if (cleaned.size <= 2) {
            val joined = cleaned.joinToString(" ").lowercase()
            if (
                joined.contains("纯音乐") ||
                joined.contains("instrumental") ||
                joined.contains("no lyrics") ||
                joined.contains("music only")
            ) {
                return true
            }
        }
        return false
    }

    private fun stripEmbeddedArtistPrefix(title: String, knownArtist: String): Pair<String, String> {
        val dashIdx = title.indexOf(" - ")
        if (dashIdx !in 2..(title.length - 4)) return title to ""
        val left = title.substring(0, dashIdx).trim()
        val right = title.substring(dashIdx + 3).trim()
        if (right.isBlank()) return title to ""
        val compactLeft = canonicalText(left).replace(" ", "")
        val compactArtist = canonicalText(knownArtist).replace(" ", "")
        val matchesArtist = knownArtist.isBlank() ||
            tokensOverlap(left, knownArtist) >= 0.5 ||
            artistSimilarity(left, knownArtist) >= 0.65 ||
            (compactLeft.length >= 4 && compactArtist.isNotEmpty() &&
                (compactLeft == compactArtist || compactArtist.contains(compactLeft) || compactLeft.contains(compactArtist)))
        return if (matchesArtist) right to left else title to ""
    }

    internal fun stripTitleNoise(raw: String, stripSpeedMarkers: Boolean): String {
        var s = raw
            .replace(bracketNoiseRegex, "")
            .replace(trailingPipeRegex, "")
            .replace(trailingDashNoiseRegex, "")
        if (stripSpeedMarkers) {
            s = s.replace(bracketSpeedRegex, "")
                .replace(speedVariantRegex, "")
        }
        return s.replace(Regex("\\(\\s*\\)|\\[\\s*]"), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', '–', '—', '|', '/')
    }

    internal fun cleanArtist(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.equals("Unknown Artist", true) || trimmed.equals("Various Artists", true)) {
            return ""
        }
        return trimmed
            .replace(artistJunkRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', ',')
    }

    internal fun canonicalText(raw: String): String {
        val replaced = raw
            .replace('ø', 'o').replace('Ø', 'o')
            .replace('æ', 'a').replace('Æ', 'a')
            .replace('ß', 's')
            .replace('ł', 'l').replace('Ł', 'l')
        val decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFKD)
        return diacriticsRegex.replace(decomposed, "")
            .lowercase()
            .replace(nonWordRegex, " ")
            .trim()
    }

    internal fun tokenize(raw: String): Set<String> =
        canonicalText(raw).split(' ').filter { it.isNotEmpty() }.toSet()

    private fun meaningfulTokens(raw: String): Set<String> {
        val all = tokenize(raw)
        val filtered = all.filterNot { it in stopTokens }.toSet()
        return filtered.ifEmpty { all }
    }

    private fun tokensOverlap(a: String, b: String): Double {
        val ta = tokenize(a)
        val tb = tokenize(b)
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val inter = ta.intersect(tb).size.toDouble()
        return inter / minOf(ta.size, tb.size).toDouble()
    }

    internal fun textSimilarity(a: String, b: String): Double {
        val ca = canonicalText(a)
        val cb = canonicalText(b)
        if (ca.isEmpty() || cb.isEmpty()) return 0.0
        if (ca == cb) return 1.0

        val ta = meaningfulTokens(a)
        val tb = meaningfulTokens(b)
        val f1 = if (ta.isNotEmpty() && tb.isNotEmpty()) {
            (2.0 * ta.intersect(tb).size.toDouble()) / (ta.size + tb.size).toDouble()
        } else {
            0.0
        }

        val compactA = ca.replace(" ", "")
        val compactB = cb.replace(" ", "")
        val charContained = if (compactA.length >= 4 && compactB.length >= 4 &&
            (compactA.contains(compactB) || compactB.contains(compactA))
        ) {
            minOf(compactA.length, compactB.length).toDouble() / maxOf(compactA.length, compactB.length).toDouble()
        } else {
            0.0
        }

        val maxLen = maxOf(compactA.length, compactB.length)
        val levSim = if (maxLen in 3..64) {
            1.0 - (levenshtein(compactA, compactB).toDouble() / maxLen.toDouble())
        } else {
            0.0
        }
        return maxOf(f1, charContained, levSim)
    }

    internal fun artistSimilarity(queryArtist: String, candArtist: String): Double {
        val qa = canonicalText(queryArtist)
        val ca = canonicalText(candArtist)
        if (qa.isEmpty() || ca.isEmpty()) return 0.0
        if (qa == ca) return 1.0

        val qParts = queryArtist.split(artistSplitRegex).map(::canonicalText).filter { it.isNotBlank() }
        val cParts = candArtist.split(artistSplitRegex).map(::canonicalText).filter { it.isNotBlank() }
        var bestPart = 0.0
        for (qp in qParts) {
            for (cp in cParts) {
                if (qp == cp) return 1.0
                val qCompact = qp.replace(" ", "")
                val cCompact = cp.replace(" ", "")
                if (qCompact.length >= 3 && cCompact.length >= 3) {
                    if (qCompact == cCompact) return 0.96
                    if (qCompact.contains(cCompact) || cCompact.contains(qCompact)) {
                        val ratio = minOf(qCompact.length, cCompact.length).toDouble() / maxOf(qCompact.length, cCompact.length).toDouble()
                        if (ratio >= 0.60) bestPart = maxOf(bestPart, 0.88)
                    } else if (maxOf(qCompact.length, cCompact.length) <= 28) {
                        val lev = 1.0 - (levenshtein(qCompact, cCompact).toDouble() / maxOf(qCompact.length, cCompact.length).toDouble())
                        if (lev >= 0.78) bestPart = maxOf(bestPart, lev)
                    }
                }
            }
        }
        if (bestPart > 0.0) return bestPart

        val qt = tokenize(queryArtist)
        val ct = tokenize(candArtist)
        if (qt.isEmpty() || ct.isEmpty()) return 0.0
        val inter = qt.intersect(ct).size.toDouble()
        return inter / minOf(qt.size, ct.size).toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(
                    curr[j] + 1,
                    prev[j + 1] + 1,
                    prev[j] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
