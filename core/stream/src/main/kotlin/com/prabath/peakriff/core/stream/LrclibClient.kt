package com.prabath.peakriff.core.stream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class RawLyricsResult(
    val syncedLrc: String?,
    val plainLyrics: String?,
    val source: String,
)

/**
 * Official-first, millisecond-verified lyrics & subtitles engine (100% HTTPS, zero API keys):
 *
 * Stage 1 (Parallel Official Track-Exact + Cross-Verified Word-Sync):
 *   1. Official Music Service Synced Lyrics (`ANDROID_MUSIC` next -> browse `MPLYt`, anonymous so
 *      web browser cookies never cause HTTP 400 fallback to plain text!)
 *   2. Studio Word-Synced TTML (`lyrics-api.boidu.dev`, cross-checked against Official first-line
 *      timing AND track duration so word-by-word glow stays locked to this exact audio stream)
 *   3. Official Track Subtitles (`player` -> human-authored `json3` word-offset / XML captions)
 *
 * Stage 2 (Verified Synced Fallbacks whenever Stage 1 had no synced timing — e.g. Music Videos):
 *   4. LRCLIB (exact + multi-query search with `"Artist - Title"` unpacking & tight duration gate)
 *   5. NetEase (verified synced LRC with metadata credit headers stripped)
 *   6. KuGou (verified 2-step hash / keyword synced LRC)
 *
 * Plain text is returned ONLY as the final fallback when zero synced providers match.
 */
class LrclibClient(
    private val httpClient: OkHttpClient,
    private val sessionHeaders: SessionHeaderProvider? = null,
) {
    data class ScoredLyrics(
        val result: RawLyricsResult,
        val score: Double,
        val isWordSynced: Boolean,
        val isSynced: Boolean,
        val firstLineMs: Long? = null,
    )

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        trackId: String? = null,
    ): RawLyricsResult? = withContext(Dispatchers.IO) {
        val query = LyricsMatcher.normalizeQuery(
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
        )
        val remoteId = trackId?.let(StreamTrackIds::toRemoteId)

        // ---- STAGE 1: Official Track-Exact (ANDROID_MUSIC Synced + Subtitles) + Studio Word-Sync TTML ----
        val (officialRes, subtitlesRes, wordSyncRes) = coroutineScope {
            val officialDeferred = async {
                if (remoteId != null) runCatching { queryOfficialCatalogLyrics(remoteId) }.getOrNull() else null
            }
            val subtitlesDeferred = async {
                if (remoteId != null) runCatching { queryOfficialTrackSubtitles(remoteId) }.getOrNull() else null
            }
            val wordSyncDeferred = async {
                if (query.coreTitle.isNotBlank() && !query.isSpeedVariant) {
                    runCatching { queryStudioWordTtml(query) }.getOrNull()
                } else {
                    null
                }
            }
            Triple(officialDeferred.await(), subtitlesDeferred.await(), wordSyncDeferred.await())
        }

        // Cross-verify Studio Word-Sync TTML against Official synced first-line timing when both exist!
        if (wordSyncRes != null && wordSyncRes.isWordSynced) {
            val officialAnchor = officialRes?.takeIf { it.isSynced }?.firstLineMs
            val ttmlAnchor = wordSyncRes.firstLineMs
            val timingAligned = when {
                officialAnchor != null && ttmlAnchor != null -> abs(officialAnchor - ttmlAnchor) <= 2_500L
                officialRes != null && officialRes.isSynced -> false
                else -> true // Already duration-verified inside queryStudioWordTtml
            }
            if (timingAligned) {
                return@withContext wordSyncRes.result
            }
        }

        // Official track-exact synced lyrics win immediately (100% locked to this stream!)
        if (officialRes != null && officialRes.isSynced) {
            return@withContext officialRes.result
        }

        // Official human-authored track subtitles (exact sync for videos, regional, slowed, remix tracks!)
        if (subtitlesRes != null && subtitlesRes.isSynced) {
            return@withContext subtitlesRes.result
        }

        // Studio TTML (line-synced or word-synced when Official only had plain text)
        if (wordSyncRes != null && wordSyncRes.isSynced) {
            return@withContext wordSyncRes.result
        }

        val officialPlain = officialRes?.takeIf { !it.result.plainLyrics.isNullOrBlank() }

        if (query.coreTitle.isBlank()) return@withContext officialPlain?.result

        // ---- STAGE 2: Verified Synced Fallbacks (LRCLIB + NetEase + KuGou in parallel) ----
        val stage2 = coroutineScope {
            val lrclibDeferred = async { runCatching { queryLrclibStrict(query) }.getOrNull() }
            val neteaseDeferred = async { runCatching { queryNetEaseStrict(query) }.getOrNull() }
            val kugouDeferred = async { runCatching { queryKugouStrict(query) }.getOrNull() }
            listOfNotNull(lrclibDeferred.await(), neteaseDeferred.await(), kugouDeferred.await())
        }

        stage2.filter { it.isWordSynced }.maxByOrNull { it.score }?.let { return@withContext it.result }
        stage2.filter { it.isSynced }.maxByOrNull { it.score }?.let { return@withContext it.result }

        // Only fall back to plain text if NO synced source matched anywhere
        officialPlain?.result ?: stage2.maxByOrNull { it.score }?.result
    }

    // ---- Source 1: Official Track-Exact Catalog Lyrics (ANDROID_MUSIC anonymous = real synced!) ----

    private fun queryOfficialCatalogLyrics(remoteId: String): ScoredLyrics? {
        // IMPORTANT: Do NOT pass web browser sessionHeaders (Origin/Referer/SAPISIDHASH) to ANDROID_MUSIC,
        // otherwise signed-in users get HTTP 400 and silently fall back to WEB_REMIX plain text!
        val lyricsBrowseId = fetchLyricsBrowseId(remoteId, RemoteEndpoints.mobileAudioProfile, useAuth = false)
            ?: fetchLyricsBrowseId(remoteId, RemoteEndpoints.browseProfile, useAuth = true)
            ?: return null

        // Primary: ANDROID_MUSIC browse returns timedLyricsModel with millisecond cueRange timestamps!
        val mobileResult = runCatching {
            val root = RemoteEndpoints.postJson(
                client = httpClient,
                profile = RemoteEndpoints.mobileAudioProfile,
                path = "browse",
                payload = mapOf("browseId" to JsonPrimitive(lyricsBrowseId)),
                sessionHeaders = null,
                includeVisitorData = true,
                timeoutSeconds = 10L,
            )
            parseCatalogLyricsBrowse(root)
        }.getOrNull()
        if (mobileResult != null && mobileResult.isSynced) return mobileResult

        // Fallback: WEB_REMIX plain official lyrics if ANDROID_MUSIC yielded nothing
        if (mobileResult != null && !mobileResult.result.plainLyrics.isNullOrBlank()) {
            return mobileResult
        }
        return runCatching {
            val root = RemoteEndpoints.postJson(
                client = httpClient,
                profile = RemoteEndpoints.browseProfile,
                path = "browse",
                payload = mapOf("browseId" to JsonPrimitive(lyricsBrowseId)),
                sessionHeaders = sessionHeaders,
                includeVisitorData = true,
                timeoutSeconds = 8L,
            )
            parseCatalogLyricsBrowse(root)
        }.getOrNull()
    }

    private fun fetchLyricsBrowseId(
        remoteId: String,
        profile: ClientDescriptor,
        useAuth: Boolean,
    ): String? = runCatching {
        val nextRoot = RemoteEndpoints.postJson(
            client = httpClient,
            profile = profile,
            path = "next",
            payload = mapOf(
                "videoId" to JsonPrimitive(remoteId),
                "isAudioOnly" to JsonPrimitive(true),
            ),
            sessionHeaders = if (useAuth) sessionHeaders else null,
            includeVisitorData = true,
            timeoutSeconds = 9L,
        )
        findLyricsBrowseId(nextRoot)
    }.getOrNull()

    fun findLyricsBrowseId(nextRoot: JsonObject): String? {
        val tabs = mutableListOf<JsonObject>()
        collectObjectsByKey(nextRoot, "tabRenderer", tabs)
        for (tab in tabs) {
            val browseId = tab["endpoint"]
                ?.asObjectOrNull()
                ?.get("browseEndpoint")
                ?.asObjectOrNull()
                ?.get("browseId")
                .asStringOrNull()
            if (!browseId.isNullOrBlank() && browseId.startsWith("MPLYt")) {
                return browseId
            }
        }
        return null
    }

    fun parseCatalogLyricsBrowse(browseRoot: JsonObject): ScoredLyrics? {
        val lrcLines = mutableListOf<String>()
        val plainFromTimed = mutableListOf<String>()
        val untimedLines = mutableListOf<String>()
        var firstVocalMs: Long? = null

        // Shape 1: timedLyricsData[] / lyricsData[] with lyricLine + cueRange.startTimeMilliseconds
        val timedArrays = mutableListOf<JsonArray>()
        collectArraysByKey(browseRoot, "timedLyricsData", timedArrays)
        collectArraysByKey(browseRoot, "lyricsData", timedArrays)
        for (arr in timedArrays) {
            for (el in arr) {
                val obj = el.asObjectOrNull() ?: continue
                val line = obj["lyricLine"].asStringOrNull()?.trim()
                    ?: obj["lyricLine"]?.extractRunsText()?.trim()
                    ?: ""
                if (line.isBlank() || isPureSymbolText(line)) continue
                val startMs = obj["cueRange"]?.asObjectOrNull()?.get("startTimeMilliseconds")?.asLongOrNull()
                    ?: obj["startTimeMilliseconds"]?.asLongOrNull()
                if (startMs != null) {
                    if (firstVocalMs == null) firstVocalMs = startMs
                    lrcLines.add("${formatLrcTag(startMs, bracket = true)}$line")
                    plainFromTimed.add(line)
                } else {
                    untimedLines.add(line)
                }
            }
            if (lrcLines.size >= 2) break
        }

        // Shape 2: timedLyricsModel.timedLyricsContent.runs[]
        if (lrcLines.size < 2) {
            val contentNodes = mutableListOf<JsonObject>()
            collectObjectsByKey(browseRoot, "timedLyricsContent", contentNodes)
            for (node in contentNodes) {
                val runs = node["runs"].asArrayOrNull().orEmpty()
                for (r in runs) {
                    val obj = r.asObjectOrNull() ?: continue
                    val text = obj["text"].asStringOrNull()?.trim().orEmpty()
                    if (text.isBlank() || isPureSymbolText(text)) continue
                    val startMs = obj["startMs"]?.asLongOrNull()
                        ?: obj["startTimeMilliseconds"]?.asLongOrNull()
                        ?: obj["previousStartMs"]?.asLongOrNull()
                    if (startMs != null) {
                        if (firstVocalMs == null) firstVocalMs = startMs
                        lrcLines.add("${formatLrcTag(startMs, bracket = true)}$text")
                        plainFromTimed.add(text)
                    }
                }
                if (lrcLines.size >= 2) break
            }
        }

        // Shape 3: timedLyricsData object with events[]
        if (lrcLines.size < 2) {
            val timedDataNodes = mutableListOf<JsonObject>()
            collectObjectsByKey(browseRoot, "timedLyricsData", timedDataNodes)
            for (node in timedDataNodes) {
                val arr = node["events"].asArrayOrNull() ?: continue
                for (el in arr) {
                    val obj = el.asObjectOrNull() ?: continue
                    val line = obj["lyricLine"].asStringOrNull()?.trim()
                        ?: obj["lyricLine"]?.extractRunsText()?.trim()
                        ?: ""
                    if (line.isBlank() || isPureSymbolText(line)) continue
                    val startMs = obj["cueRange"]?.asObjectOrNull()?.get("startTimeMilliseconds")?.asLongOrNull()
                        ?: obj["startTimeMilliseconds"]?.asLongOrNull()
                    if (startMs != null) {
                        if (firstVocalMs == null) firstVocalMs = startMs
                        lrcLines.add("${formatLrcTag(startMs, bracket = true)}$line")
                        plainFromTimed.add(line)
                    }
                }
            }
        }

        if (lrcLines.size >= 2) {
            val plain = plainFromTimed.joinToString("\n").trim()
            if (!LyricsMatcher.isPureInstrumentalPlaceholder(plain)) {
                return ScoredLyrics(
                    result = RawLyricsResult(
                        syncedLrc = lrcLines.joinToString("\n"),
                        plainLyrics = plain,
                        source = "Official · Synced",
                    ),
                    score = 100.0,
                    isWordSynced = false,
                    isSynced = true,
                    firstLineMs = firstVocalMs,
                )
            }
        }

        // Official plain lyrics from untimed timedLyricsData (e.g. Music Videos) or musicDescriptionShelfRenderer
        val plainFromUntimed = untimedLines.joinToString("\n").trim()
        if (plainFromUntimed.length >= 20 && !LyricsMatcher.isPureInstrumentalPlaceholder(plainFromUntimed)) {
            return ScoredLyrics(
                result = RawLyricsResult(
                    syncedLrc = null,
                    plainLyrics = plainFromUntimed,
                    source = "Official · Plain",
                ),
                score = 92.0,
                isWordSynced = false,
                isSynced = false,
            )
        }

        val shelves = mutableListOf<JsonObject>()
        collectObjectsByKey(browseRoot, "musicDescriptionShelfRenderer", shelves)
        for (shelf in shelves) {
            val text = shelf["description"]?.extractRunsText()?.trim().orEmpty()
            if (text.length >= 20 && !LyricsMatcher.isPureInstrumentalPlaceholder(text)) {
                return ScoredLyrics(
                    result = RawLyricsResult(
                        syncedLrc = null,
                        plainLyrics = text,
                        source = "Official · Plain",
                    ),
                    score = 92.0,
                    isWordSynced = false,
                    isSynced = false,
                )
            }
        }
        return null
    }

    // ---- Source 2: Studio Word-Synced TTML (lyrics-api.boidu.dev, duration + anchor verified) ----

    private fun queryStudioWordTtml(query: NormalizedTrackQuery): ScoredLyrics? {
        if (query.primaryArtist.isBlank()) return null
        val durationSec = (query.durationMs / 1000L).takeIf { it > 10L }
        val url = buildString {
            append("https://lyrics-api.boidu.dev/getLyrics?s=").append(enc(query.coreTitle))
            append("&a=").append(enc(query.primaryArtist))
            if (durationSec != null) append("&d=").append(durationSec)
        }
        val root = runGetJson(url, timeoutSec = 5L)?.asObjectOrNull() ?: return null
        val ttml = root["ttml"].asStringOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return parseStudioWordTtml(query, ttml)
    }

    fun parseStudioWordTtml(query: NormalizedTrackQuery, ttml: String): ScoredLyrics? {
        val parsed = LrcParser.parseSynced(ttml)
        if (parsed.size < 2) return null

        val plain = parsed.joinToString("\n") { it.text }.trim()
        if (plain.isBlank() || LyricsMatcher.isPureInstrumentalPlaceholder(plain)) return null

        // Duration sanity check against track length: reject if TTML extends past the track or
        // finishes >20s early (which indicates a music video with an extended intro/skit!)
        if (query.durationMs > 15_000L) {
            val lastTimestampMs = maxOf(
                parsed.last().timeMs,
                parsed.last().words.lastOrNull()?.endMs ?: 0L,
            )
            if (lastTimestampMs > query.durationMs + 7_000L) return null
            if (query.durationMs - lastTimestampMs > 28_000L) return null
        }

        val wordLineCount = parsed.count { it.words.size >= 2 }
        val isWordSynced = wordLineCount >= 2
        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = ttml,
                plainLyrics = plain,
                source = if (isWordSynced) "Word Sync" else "Studio · Synced",
            ),
            score = if (isWordSynced) 104.0 else 95.0,
            isWordSynced = isWordSynced,
            isSynced = true,
            firstLineMs = parsed.first().timeMs,
        )
    }

    // ---- Source 3: Official Track-Exact Subtitles / Captions (json3 word-offsets + XML) ----

    private fun queryOfficialTrackSubtitles(remoteId: String): ScoredLyrics? {
        val profiles = listOf(RemoteEndpoints.vrNextProfile, RemoteEndpoints.mobileStandardProfile)
        var captionTracks: List<JsonObject> = emptyList()
        for (profile in profiles) {
            val playerRoot = runCatching {
                RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = profile,
                    path = "player",
                    payload = mapOf(
                        "videoId" to JsonPrimitive(remoteId),
                        "contentCheckOk" to JsonPrimitive(true),
                        "racyCheckOk" to JsonPrimitive(true),
                    ),
                    sessionHeaders = null,
                    includeVisitorData = true,
                    timeoutSeconds = 7L,
                )
            }.getOrNull() ?: continue

            val tracks = playerRoot["captions"]
                ?.asObjectOrNull()
                ?.get("playerCaptionsTracklistRenderer")
                ?.asObjectOrNull()
                ?.get("captionTracks")
                .asArrayOrNull()
                .orEmpty()
                .mapNotNull { it.asObjectOrNull() }
                .filter { !it["kind"].asStringOrNull().equals("asr", ignoreCase = true) }

            if (tracks.isNotEmpty()) {
                captionTracks = tracks
                break
            }
        }
        if (captionTracks.isEmpty()) return null

        val preferred = captionTracks.firstOrNull {
            it["name"]?.extractRunsText().orEmpty().contains("lyric", ignoreCase = true)
        } ?: captionTracks.firstOrNull {
            it["languageCode"].asStringOrNull().orEmpty().startsWith("en", ignoreCase = true)
        } ?: captionTracks.first()

        val rawBaseUrl = preferred["baseUrl"].asStringOrNull()?.takeIf { it.startsWith("https://") }
            ?: return null

        val json3Url = if (rawBaseUrl.contains("fmt=")) {
            rawBaseUrl.replace(Regex("fmt=[^&]+"), "fmt=json3")
        } else {
            "$rawBaseUrl&fmt=json3"
        }
        runGetJson(json3Url, timeoutSec = 6L)?.asObjectOrNull()?.let { obj ->
            parseCaptionJson3(obj)?.let { return it }
        }

        val xmlRaw = runGetText(rawBaseUrl, timeoutSec = 6L) ?: return null
        return parseCaptionXml(xmlRaw)
    }

    fun parseCaptionJson3(root: JsonObject): ScoredLyrics? {
        val events = root["events"].asArrayOrNull() ?: return null
        val lrcLines = mutableListOf<String>()
        val plainLines = mutableListOf<String>()
        var wordTimedLines = 0
        var prevPlain = ""
        var firstMs: Long? = null

        for (el in events) {
            val ev = el.asObjectOrNull() ?: continue
            val startMs = ev["tStartMs"]?.asLongOrNull()?.coerceAtLeast(0L) ?: continue
            val segs = ev["segs"].asArrayOrNull().orEmpty()
            if (segs.isEmpty()) continue

            val wordSegments = mutableListOf<Pair<Long, String>>()
            val rawBuf = StringBuilder()
            var hasOffsets = false

            for (s in segs) {
                val segObj = s.asObjectOrNull() ?: continue
                val chunk = segObj["utf8"].asStringOrNull()?.replace('\n', ' ') ?: continue
                rawBuf.append(chunk)
                val offsetMs = segObj["tOffsetMs"]?.asLongOrNull()
                if (offsetMs != null && offsetMs > 0L) hasOffsets = true
                val wordClean = chunk.trim()
                if (wordClean.isNotEmpty()) {
                    wordSegments.add((startMs + (offsetMs ?: 0L)) to wordClean)
                }
            }

            val fullText = rawBuf.toString().replace(Regex("\\s+"), " ").trim()
            if (fullText.isBlank() || isPureSymbolText(fullText) || isCaptionNoiseLine(fullText)) continue
            if (fullText == prevPlain) continue
            prevPlain = fullText
            if (firstMs == null) firstMs = startMs

            if (hasOffsets && wordSegments.size >= 2) {
                wordTimedLines++
                val enhanced = buildString {
                    append(formatLrcTag(startMs, bracket = true))
                    wordSegments.forEachIndexed { idx, (ts, w) ->
                        if (idx > 0) append(' ')
                        append(formatLrcTag(ts, bracket = false))
                        append(w)
                    }
                }
                lrcLines.add(enhanced)
            } else {
                lrcLines.add("${formatLrcTag(startMs, bracket = true)}$fullText")
            }
            plainLines.add(fullText)
        }

        if (lrcLines.size < 3) return null
        val plain = plainLines.joinToString("\n").trim()
        if (LyricsMatcher.isPureInstrumentalPlaceholder(plain)) return null

        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = lrcLines.joinToString("\n"),
                plainLyrics = plain,
                source = "Subtitles · Synced",
            ),
            score = 98.0,
            isWordSynced = wordTimedLines >= 2,
            isSynced = true,
            firstLineMs = firstMs,
        )
    }

    fun parseCaptionXml(rawXml: String): ScoredLyrics? {
        val textTagRegex = Regex(
            "<text\\b[^>]*\\bstart=\"([0-9.]+)\"[^>]*>(.*?)</text>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        val lrcLines = mutableListOf<String>()
        val plainLines = mutableListOf<String>()
        var prev = ""
        var firstMs: Long? = null

        for (m in textTagRegex.findAll(rawXml)) {
            val sec = m.groupValues[1].toDoubleOrNull() ?: continue
            val startMs = (sec * 1000.0).toLong().coerceAtLeast(0L)
            val text = decodeXmlEntities(m.groupValues[2].replace(Regex("<[^>]+>"), " "))
                .replace('\n', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
            if (text.isBlank() || isPureSymbolText(text) || isCaptionNoiseLine(text)) continue
            if (text == prev) continue
            prev = text
            if (firstMs == null) firstMs = startMs
            lrcLines.add("${formatLrcTag(startMs, bracket = true)}$text")
            plainLines.add(text)
        }

        if (lrcLines.size < 3) return null
        val plain = plainLines.joinToString("\n").trim()
        if (LyricsMatcher.isPureInstrumentalPlaceholder(plain)) return null

        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = lrcLines.joinToString("\n"),
                plainLyrics = plain,
                source = "Subtitles · Synced",
            ),
            score = 97.0,
            isWordSynced = false,
            isSynced = true,
            firstLineMs = firstMs,
        )
    }

    // ---- Stage 2 Fallback A: LRCLIB (Exact + Unpacked Candidate Search) ----

    private fun queryLrclibStrict(query: NormalizedTrackQuery): ScoredLyrics? {
        val durationSec = (query.durationMs / 1000L).takeIf { it > 10L }

        if (durationSec != null && query.artist.isNotBlank()) {
            val exactPairs = buildList {
                add(query.title to query.artist)
                if (!query.isSpeedVariant && (query.coreTitle != query.title || query.primaryArtist != query.artist)) {
                    add(query.coreTitle to query.primaryArtist)
                }
            }.distinct()
            for ((t, a) in exactPairs) {
                if (t.isBlank() || a.isBlank()) continue
                val url = "https://lrclib.net/api/get?track_name=${enc(t)}&artist_name=${enc(a)}&duration=$durationSec"
                runGetJson(url, timeoutSec = 5L)?.asObjectOrNull()?.let { obj ->
                    scoreLrclibObject(query, obj)?.let { if (it.isSynced) return it }
                }
            }
        }

        val candidates = mutableListOf<ScoredLyrics>()
        val seenIds = HashSet<String>()

        fun collectFromSearch(url: String) {
            runGetJson(url, timeoutSec = 5L)?.asArrayOrNull()?.forEach { el ->
                val obj = el.asObjectOrNull() ?: return@forEach
                val dedupeKey = obj["id"]?.asLongOrNull()?.toString()
                    ?: "${obj["trackName"].asStringOrNull()}|${obj["artistName"].asStringOrNull()}|${obj["duration"]}"
                if (seenIds.add(dedupeKey)) {
                    scoreLrclibObject(query, obj)?.let(candidates::add)
                }
            }
        }

        val searchTitle = if (query.isSpeedVariant) query.title else query.coreTitle
        val primaryQuery = "$searchTitle ${query.primaryArtist}".trim()
        collectFromSearch("https://lrclib.net/api/search?q=${enc(primaryQuery)}")

        if (candidates.none { it.isSynced }) {
            collectFromSearch("https://lrclib.net/api/search?q=${enc(searchTitle)}")
        }

        return candidates
            .sortedWith(compareByDescending<ScoredLyrics> { it.isSynced }.thenByDescending { it.score })
            .firstOrNull()
    }

    fun scoreLrclibObject(query: NormalizedTrackQuery, obj: JsonObject): ScoredLyrics? {
        val instrumental = obj["instrumental"]?.asBooleanOrNull() == true
        if (instrumental) return null

        val syncedRaw = obj["syncedLyrics"].asStringOrNull()?.takeIf { it.isNotBlank() }
        val plainRaw = obj["plainLyrics"].asStringOrNull()?.takeIf { it.isNotBlank() }
        if (syncedRaw == null && plainRaw == null) return null

        val parsedLines = syncedRaw?.let(LrcParser::parseSynced).orEmpty()
        val hasSynced = parsedLines.size >= 2
        val effectivePlain = plainRaw ?: parsedLines.joinToString("\n") { it.text }.takeIf { it.isNotBlank() }
        if (effectivePlain != null && LyricsMatcher.isPureInstrumentalPlaceholder(effectivePlain)) return null

        val candTitle = obj["trackName"].asStringOrNull() ?: obj["name"].asStringOrNull().orEmpty()
        val candArtist = obj["artistName"].asStringOrNull().orEmpty()
        val candDurMs = obj["duration"]?.asDoubleOrNull()?.let { (it * 1000.0).toLong() }

        val verdict = LyricsMatcher.scoreCandidate(
            query = query,
            candidate = LyricsCandidateMeta(
                title = candTitle,
                artist = candArtist,
                durationMs = candDurMs,
                isInstrumental = false,
                hasWordSync = parsedLines.any { it.words.isNotEmpty() },
                hasLineSync = hasSynced,
                hasPlain = !effectivePlain.isNullOrBlank(),
            ),
        )
        if (!verdict.accepted) return null

        val useSynced = verdict.allowSynced && hasSynced
        val finalSynced = if (useSynced) syncedRaw else null
        val finalPlain = effectivePlain.orEmpty()
        if (finalSynced == null && finalPlain.isBlank()) return null

        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = finalSynced,
                plainLyrics = finalPlain.takeIf { it.isNotBlank() },
                source = if (finalSynced != null) "LRCLIB · Synced" else "LRCLIB · Plain",
            ),
            score = verdict.score,
            isWordSynced = useSynced && parsedLines.any { it.words.isNotEmpty() },
            isSynced = finalSynced != null,
            firstLineMs = parsedLines.firstOrNull()?.timeMs,
        )
    }

    // ---- Stage 2 Fallback B: NetEase (Fast Verified Synced LRC, Credit Lines Stripped) ----

    private fun queryNetEaseStrict(query: NormalizedTrackQuery): ScoredLyrics? {
        if (query.durationMs <= 10_000L) return null
        val searchTitle = if (query.isSpeedVariant) query.title else query.coreTitle
        val qStr = "$searchTitle ${query.primaryArtist}".trim()
        val searchUrl = "https://music.163.com/api/search/get?s=${enc(qStr)}&type=1&limit=5"
        val headers = mapOf("Referer" to "https://music.163.com/")
        val root = runGetJson(searchUrl, timeoutSec = 4L, extraHeaders = headers)?.asObjectOrNull() ?: return null
        val songs = root["result"]?.asObjectOrNull()?.get("songs").asArrayOrNull().orEmpty()
        if (songs.isEmpty()) return null

        val bestSong = songs.mapNotNull { el ->
            val obj = el.asObjectOrNull() ?: return@mapNotNull null
            val id = obj["id"]?.asLongOrNull() ?: return@mapNotNull null
            val name = obj["name"].asStringOrNull().orEmpty()
            val artists = obj["artists"].asArrayOrNull().orEmpty()
                .mapNotNull { it.asObjectOrNull()?.get("name").asStringOrNull() }
                .joinToString(", ")
            val durMs = obj["duration"]?.asLongOrNull()
            val verdict = LyricsMatcher.scoreCandidate(
                query = query,
                candidate = LyricsCandidateMeta(
                    title = name,
                    artist = artists,
                    durationMs = durMs,
                    hasLineSync = true,
                    hasPlain = true,
                ),
            )
            if (!verdict.accepted || !verdict.allowSynced) return@mapNotNull null
            id to verdict
        }.maxByOrNull { it.second.score } ?: return null

        val lyricUrl = "https://music.163.com/api/song/lyric?id=${bestSong.first}&lv=1&tv=-1"
        val lyricRoot = runGetJson(lyricUrl, timeoutSec = 4L, extraHeaders = headers)?.asObjectOrNull() ?: return null
        val rawLrc = lyricRoot["lrc"]?.asObjectOrNull()?.get("lyric").asStringOrNull()?.trim().orEmpty()
        if (rawLrc.isBlank()) return null

        val cleanedLrc = stripMetadataCreditLines(rawLrc)
        val parsed = LrcParser.parseSynced(cleanedLrc)
        if (parsed.size < 2) return null

        val plain = parsed.joinToString("\n") { it.text }.trim()
        if (plain.isBlank() || LyricsMatcher.isPureInstrumentalPlaceholder(plain)) return null

        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = cleanedLrc,
                plainLyrics = plain,
                source = "NetEase · Synced",
            ),
            score = bestSong.second.score,
            isWordSynced = false,
            isSynced = true,
            firstLineMs = parsed.first().timeMs,
        )
    }

    fun stripMetadataCreditLines(rawLrc: String): String = rawLrc.lines()
        .filterNot { line ->
            val body = line.replace(Regex("^(\\[[^]]*])+"), "").trim()
            creditLineRegex.containsMatchIn(body)
        }
        .joinToString("\n")
        .trim()

    // ---- Stage 2 Fallback C: KuGou (2-Step MobileService Hash + Keyword Verified Synced LRC) ----

    private fun queryKugouStrict(query: NormalizedTrackQuery): ScoredLyrics? {
        if (query.durationMs <= 10_000L) return null
        val searchTitle = if (query.isSpeedVariant) query.title else query.coreTitle
        val songQuery = "$searchTitle ${query.primaryArtist}".trim()

        val songSearchUrl =
            "https://mobileservice.kugou.com/api/v3/search/song?version=9108&plat=0&pagesize=5&showtype=0&keyword=${enc(songQuery)}"
        val songList = runGetJson(songSearchUrl, timeoutSec = 4L)
            ?.asObjectOrNull()
            ?.get("data")
            ?.asObjectOrNull()
            ?.get("info")
            .asArrayOrNull()
            .orEmpty()

        val bestSong = songList.mapNotNull { el ->
            val obj = el.asObjectOrNull() ?: return@mapNotNull null
            val hash = obj["hash"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val songName = obj["songname"].asStringOrNull().orEmpty()
            val singerName = obj["singername"].asStringOrNull().orEmpty()
            val durMs = obj["duration"]?.asLongOrNull()?.let { if (it < 2_000L) it * 1000L else it }
            val verdict = LyricsMatcher.scoreCandidate(
                query = query,
                candidate = LyricsCandidateMeta(
                    title = songName,
                    artist = singerName,
                    durationMs = durMs,
                    hasLineSync = true,
                    hasPlain = true,
                ),
            )
            if (!verdict.accepted || !verdict.allowSynced) return@mapNotNull null
            Triple(hash, durMs ?: query.durationMs, verdict)
        }.maxByOrNull { it.third.score } ?: return null

        val hashSearchUrl =
            "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&hash=${enc(bestSong.first)}&duration=${bestSong.second}"
        val cand = runGetJson(hashSearchUrl, timeoutSec = 4L)
            ?.asObjectOrNull()
            ?.get("candidates")
            .asArrayOrNull()
            ?.firstOrNull()
            ?.asObjectOrNull() ?: return null

        val id = cand["id"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val key = cand["accesskey"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val downloadUrl =
            "https://lyrics.kugou.com/download?ver=1&client=pc&id=${enc(id)}&accesskey=${enc(key)}&fmt=lrc&charset=utf8"
        val dlRoot = runGetJson(downloadUrl, timeoutSec = 4L)?.asObjectOrNull() ?: return null
        val encoded = dlRoot["content"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val decodedLrc = decodeBase64Utf8(encoded) ?: return null
        val parsed = LrcParser.parseSynced(decodedLrc)
        if (parsed.size < 2) return null

        val plain = parsed.joinToString("\n") { it.text }.trim()
        if (LyricsMatcher.isPureInstrumentalPlaceholder(plain)) return null

        return ScoredLyrics(
            result = RawLyricsResult(
                syncedLrc = decodedLrc,
                plainLyrics = plain,
                source = "KuGou · Synced",
            ),
            score = bestSong.third.score,
            isWordSynced = parsed.any { it.words.isNotEmpty() },
            isSynced = true,
            firstLineMs = parsed.first().timeMs,
        )
    }

    // ---- Helpers ----

    private fun isPureSymbolText(text: String): Boolean =
        text.replace(Regex("[♪♫♩♬•·\\[\\]()\\s]+"), "").isEmpty()

    private fun isCaptionNoiseLine(text: String): Boolean {
        val lower = text.trim().lowercase()
        return lower == "[music]" || lower == "(music)" || lower == "[applause]" || lower == "[instrumental]"
    }

    private fun decodeXmlEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun runGetJson(
        url: String,
        timeoutSec: Long = 5L,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JsonElement? {
        val raw = runGetText(url, timeoutSec, extraHeaders) ?: return null
        return runCatching { RemoteEndpoints.json.parseToJsonElement(raw) }.getOrNull()
    }

    private fun runGetText(
        url: String,
        timeoutSec: Long = 5L,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String? = runCatching {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        val callClient = httpClient.newBuilder()
            .callTimeout(timeoutSec, TimeUnit.SECONDS)
            .build()
        callClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            response.body.string().takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    fun decodeBase64Utf8(encoded: String): String? = runCatching {
        val bytes = Base64.getMimeDecoder().decode(encoded.trim())
        String(bytes, StandardCharsets.UTF_8).trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun formatLrcTag(ms: Long, bracket: Boolean): String {
        val safe = ms.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe % 60_000L) / 1000L
        val centis = (safe % 1000L) / 10L
        val core = String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
        return if (bracket) "[$core]" else "<$core>"
    }

    private fun JsonElement?.asLongOrNull(): Long? =
        (this as? JsonPrimitive)?.let { it.longOrNull ?: it.content.toLongOrNull() }

    private fun JsonElement?.asDoubleOrNull(): Double? =
        (this as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }

    private fun JsonElement?.asBooleanOrNull(): Boolean? =
        (this as? JsonPrimitive)?.booleanOrNull

    private fun collectArraysByKey(root: JsonElement, key: String, out: MutableList<JsonArray>) {
        when (root) {
            is JsonObject -> {
                root[key]?.asArrayOrNull()?.let(out::add)
                for ((k, v) in root) {
                    if (k != key) collectArraysByKey(v, key, out)
                }
            }
            is JsonArray -> {
                for (item in root) collectArraysByKey(item, key, out)
            }
            else -> Unit
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private companion object {
        const val USER_AGENT = "PeakRiff/1.0.4 (https://prabath.top)"
        val creditLineRegex = Regex(
            "^(?:作词|作曲|编曲|制作人|混音|母带|监制|词|曲|演唱|歌手|lyricist|composer|arranger|producer|mixed\\s*by|mastered\\s*by)\\s*[:：]",
            RegexOption.IGNORE_CASE,
        )
    }
}
