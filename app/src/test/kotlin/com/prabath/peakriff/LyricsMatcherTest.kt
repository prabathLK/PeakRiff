package com.prabath.peakriff

import com.prabath.peakriff.core.stream.LrcParser
import com.prabath.peakriff.core.stream.LrclibClient
import com.prabath.peakriff.core.stream.LyricsCandidateMeta
import com.prabath.peakriff.core.stream.LyricsMatcher
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatcherTest {

    @Test
    fun normalizesDirtyStreamingTitlesAndSplitsEmbeddedArtist() {
        val q = LyricsMatcher.normalizeQuery(
            title = "Sabrina Carpenter - Espresso (Official Music Video) [4K]",
            artist = "SabrinaCarpenterVEVO",
            album = "Single",
            durationMs = 175_000L,
        )
        assertEquals("Espresso", q.coreTitle)
        assertEquals("Sabrina Carpenter", q.primaryArtist)
        assertEquals("", q.album)
        assertFalse(q.isSpeedVariant)

        val slowed = LyricsMatcher.normalizeQuery(
            title = "Raya (Super Slowed) | BEST PART — PERFECT LOOP",
            artist = "Phonk Krxpt & TREVØLX - Topic",
            album = "Raya (Super Slowed)",
            durationMs = 123_000L,
        )
        assertEquals("Raya", slowed.coreTitle)
        assertEquals("Phonk Krxpt", slowed.primaryArtist)
        assertTrue(slowed.isSpeedVariant)
    }

    @Test
    fun unpacksArtistPrefixInsideCandidateTitleFromLrclib() {
        // Real live LRCLIB pattern: trackName="Sabrina Carpenter - Espresso", artistName="Sabrina Carpenter"
        val mvQuery = LyricsMatcher.normalizeQuery(
            title = "Espresso",
            artist = "Sabrina Carpenter",
            durationMs = 201_000L,
        )
        val lrclibHit = LyricsMatcher.scoreCandidate(
            mvQuery,
            LyricsCandidateMeta(
                title = "Sabrina Carpenter - Espresso",
                artist = "Sabrina Carpenter",
                durationMs = 201_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertTrue(lrclibHit.accepted)
        assertTrue(lrclibHit.allowSynced)
    }

    @Test
    fun rejectsWrongSongAndWrongArtistAndDurationMismatch() {
        val query = LyricsMatcher.normalizeQuery(
            title = "Espresso",
            artist = "Sabrina Carpenter",
            durationMs = 175_000L,
        )

        val wrongTitle = LyricsMatcher.scoreCandidate(
            query,
            LyricsCandidateMeta(
                title = "Espresso Macchiato Love",
                artist = "Sabrina Carpenter",
                durationMs = 175_000L,
                hasLineSync = true,
            ),
        )
        assertFalse(wrongTitle.accepted)

        val wrongArtist = LyricsMatcher.scoreCandidate(
            query,
            LyricsCandidateMeta(
                title = "Espresso",
                artist = "Completely Different Band",
                durationMs = 175_000L,
                hasLineSync = true,
            ),
        )
        assertFalse(wrongArtist.accepted)

        val hugeDurationGap = LyricsMatcher.scoreCandidate(
            query,
            LyricsCandidateMeta(
                title = "Espresso",
                artist = "Sabrina Carpenter",
                durationMs = 290_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertFalse(hugeDurationGap.accepted)

        val instrumental = LyricsMatcher.scoreCandidate(
            query,
            LyricsCandidateMeta(
                title = "Espresso",
                artist = "Sabrina Carpenter",
                durationMs = 175_000L,
                isInstrumental = true,
                hasLineSync = true,
            ),
        )
        assertFalse(instrumental.accepted)
    }

    @Test
    fun enforcesTightSyncDurationAndBlocksNormalSpeedThirdPartyOnSlowedTracks() {
        val normal = LyricsMatcher.normalizeQuery(
            title = "Shut Up and Dance",
            artist = "WALK THE MOON",
            durationMs = 199_000L,
        )
        val exactGood = LyricsMatcher.scoreCandidate(
            normal,
            LyricsCandidateMeta(
                title = "Shut Up and Dance",
                artist = "Walk the Moon",
                durationMs = 195_000L, // 4s padding difference on normal track -> still synced!
                hasWordSync = true,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertTrue(exactGood.accepted)
        assertTrue(exactGood.allowSynced)

        // 11-second drift on normal track must NOT allow out-of-sync timestamps (plain only)
        val drifted = LyricsMatcher.scoreCandidate(
            normal,
            LyricsCandidateMeta(
                title = "Shut Up and Dance",
                artist = "Walk the Moon",
                durationMs = 210_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertTrue(drifted.accepted)
        assertFalse(drifted.allowSynced)

        // Slowed variant must reject normal-speed third-party lyrics completely (never drift!)
        val slowed = LyricsMatcher.normalizeQuery(
            title = "Shut Up and Dance (Ultra Slowed)",
            artist = "WALK THE MOON",
            durationMs = 248_000L,
        )
        val origSpeedCandidate = LyricsMatcher.scoreCandidate(
            slowed,
            LyricsCandidateMeta(
                title = "Shut Up and Dance",
                artist = "Walk the Moon",
                durationMs = 199_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertFalse(origSpeedCandidate.accepted)
        assertFalse(origSpeedCandidate.allowSynced)
    }

    @Test
    fun parsesStudioWordTtmlAndVerifiesDurationSanity() {
        val client = LrclibClient(OkHttpClient())
        val studioQuery = LyricsMatcher.normalizeQuery(
            title = "Espresso",
            artist = "Sabrina Carpenter",
            durationMs = 175_000L,
        )
        val sampleTtml = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <body><div>
                <p begin="8.835" end="12.339"><span begin="8.835" end="9.155">Now</span> <span begin="9.155" end="9.587">he's</span> <span begin="10.056" end="10.328">thinkin'</span></p>
                <p begin="165.000" end="171.200"><span begin="165.000" end="167.000">That's</span> <span begin="167.000" end="171.200">espresso</span></p>
              </div></body>
            </tt>
        """.trimIndent()

        val ok = client.parseStudioWordTtml(studioQuery, sampleTtml)
        assertNotNull(ok)
        assertTrue(ok!!.isWordSynced)
        assertEquals("Word Sync", ok.result.source)
        assertEquals(8_835L, ok.firstLineMs)

        // Reject studio TTML if track is a 215s music video with long intro/skit (>28s gap)
        val mvQuery = studioQuery.copy(durationMs = 215_000L)
        assertNull(client.parseStudioWordTtml(mvQuery, sampleTtml))
    }

    @Test
    fun parsesOfficialCatalogTimedRunsSkipsMusicNoteSymbolsAndHandlesUntimedFallback() {
        val client = LrclibClient(OkHttpClient())

        val nextJson = Json.parseToJsonElement(
            """
            {
              "contents": {
                "tabs": [
                  { "tabRenderer": { "endpoint": { "browseEndpoint": { "browseId": "MPLYt_FN2r5jrFXVm-7" } } } }
                ]
              }
            }
            """.trimIndent(),
        ).jsonObject
        assertEquals("MPLYt_FN2r5jrFXVm-7", client.findLyricsBrowseId(nextJson))

        val timedBrowse = Json.parseToJsonElement(
            """
            {
              "contents": {
                "timedLyricsModel": {
                  "lyricsData": {
                    "timedLyricsData": [
                      { "lyricLine": "♪", "cueRange": { "startTimeMilliseconds": "0", "endTimeMilliseconds": "8530" } },
                      { "lyricLine": "Now he's thinkin' 'bout me", "cueRange": { "startTimeMilliseconds": "8530", "endTimeMilliseconds": "12170" } },
                      { "lyricLine": "Is it that sweet? I guess so", "cueRange": { "startTimeMilliseconds": "12270", "endTimeMilliseconds": "14300" } }
                    ]
                  }
                }
              }
            }
            """.trimIndent(),
        ).jsonObject
        val timed = client.parseCatalogLyricsBrowse(timedBrowse)
        assertNotNull(timed)
        assertTrue(timed!!.isSynced)
        assertEquals("Official · Synced", timed.result.source)
        assertEquals(8_530L, timed.firstLineMs)
        val parsedLines = LrcParser.parseSynced(timed.result.syncedLrc)
        // Instrumental "♪" line skipped so intro dots play cleanly until 8530ms!
        assertEquals(2, parsedLines.size)
        assertEquals(8_530L, parsedLines[0].timeMs)

        // Untimed timedLyricsData (returned on Music Videos) falls back cleanly to Official · Plain
        val untimedBrowse = Json.parseToJsonElement(
            """
            {
              "contents": {
                "timedLyricsModel": {
                  "lyricsData": {
                    "timedLyricsData": [
                      { "lyricLine": "First untimed official line" },
                      { "lyricLine": "Second untimed official line" }
                    ]
                  }
                }
              }
            }
            """.trimIndent(),
        ).jsonObject
        val untimed = client.parseCatalogLyricsBrowse(untimedBrowse)
        assertNotNull(untimed)
        assertFalse(untimed!!.isSynced)
        assertEquals("Official · Plain", untimed.result.source)
        assertNull(untimed.result.syncedLrc)
        assertTrue(untimed.result.plainLyrics!!.contains("First untimed official line"))
    }

    @Test
    fun stripsNetEaseCreditHeadersAndRejectsInstrumentalPlaceholder() {
        assertTrue(LyricsMatcher.isPureInstrumentalPlaceholder("[00:00.00]纯音乐，请欣赏"))
        assertFalse(LyricsMatcher.isPureInstrumentalPlaceholder("[00:05.00]Hello world\n[00:10.00]Second line"))

        val client = LrclibClient(OkHttpClient())
        val raw = """
            [00:00.000] 作词 : Julian Bunetta
            [00:01.000] 作曲 : Sabrina Carpenter
            [00:02.000] 制作人 : Julian Bunetta
            [00:08.850] Now he's thinkin' 'bout me every night, oh
            [00:12.300] Is it that sweet? I guess so
        """.trimIndent()
        val cleaned = client.stripMetadataCreditLines(raw)
        val lines = LrcParser.parseSynced(cleaned)
        assertEquals(2, lines.size)
        assertEquals(8_850L, lines[0].timeMs)

        val decoded = client.decodeBase64Utf8("WzAwOjEwLjAwXUhlbGxvIHdvcmxk")
        assertEquals("[00:10.00]Hello world", decoded)
    }

    @Test
    fun acceptsExactDurationSlowedMatchAndTightMultiWordReupload() {
        val collabQuery = LyricsMatcher.normalizeQuery(
            title = "MONTAGEM ELDER (SUPER SLOWED)",
            artist = "DJ Samir, Multoes, John Bis T & RXXIXV6",
            durationMs = 111_000L,
        )
        val exactSlowedMatch = LyricsMatcher.scoreCandidate(
            collabQuery,
            LyricsCandidateMeta(
                title = "MONTAGEM ELDER (SUPER SLOWED)",
                artist = "RXXIXV6",
                durationMs = 111_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertTrue(exactSlowedMatch.accepted)
        assertTrue(exactSlowedMatch.allowSynced)

        val reuploadQuery = LyricsMatcher.normalizeQuery(
            title = "Ainsi Bas La Vida Funk",
            artist = "DR MØB & ZODIVK",
            durationMs = 100_000L,
        )
        val reuploadMatch = LyricsMatcher.scoreCandidate(
            reuploadQuery,
            LyricsCandidateMeta(
                title = "Ainsi Bas La Vida Funk",
                artist = "Different Channel",
                durationMs = 101_000L,
                hasLineSync = true,
                hasPlain = true,
            ),
        )
        assertTrue(reuploadMatch.accepted)
        assertTrue(reuploadMatch.allowSynced)
    }

    @Test
    fun parsesOfficialManualJson3WithWordOffsetsAndXmlSubtitleFallback() {
        val client = LrclibClient(OkHttpClient())
        val json3 = Json.parseToJsonElement(
            """
            {
              "events": [
                { "tStartMs": 1000, "segs": [{ "utf8": "[Music]" }] },
                { "tStartMs": 4200, "segs": [{ "utf8": "♪ ♪" }] },
                { "tStartMs": 8500, "segs": [{ "utf8": "First " }, { "utf8": "caption", "tOffsetMs": 450 }] },
                { "tStartMs": 12400, "segs": [{ "utf8": "Second " }, { "utf8": "line", "tOffsetMs": 320 }] },
                { "tStartMs": 16800, "segs": [{ "utf8": "Third caption line" }] }
              ]
            }
            """.trimIndent(),
        ).jsonObject

        val result = client.parseCaptionJson3(json3)
        assertNotNull(result)
        assertTrue(result!!.isSynced)
        assertTrue(result.isWordSynced)
        assertEquals("Subtitles · Synced", result.result.source)
        val parsed = LrcParser.parseSynced(result.result.syncedLrc)
        assertEquals(3, parsed.size)
        assertEquals(8_500L, parsed[0].timeMs)
        assertEquals(listOf("First", "caption"), parsed[0].words.map { it.text })
        assertEquals(8_950L, parsed[0].words[1].startMs)

        val xml = """
            <transcript>
                <text start="1.0" dur="2.0">[Music]</text>
                <text start="5.25" dur="3.0">Hello &amp; welcome</text>
                <text start="9.50" dur="2.5">Second xml line</text>
                <text start="13.0" dur="2.0">Third xml line</text>
            </transcript>
        """.trimIndent()
        val xmlRes = client.parseCaptionXml(xml)
        assertNotNull(xmlRes)
        assertTrue(xmlRes!!.isSynced)
        assertEquals("Subtitles · Synced", xmlRes.result.source)
        val xmlParsed = LrcParser.parseSynced(xmlRes.result.syncedLrc)
        assertEquals(3, xmlParsed.size)
        assertEquals(5_250L, xmlParsed[0].timeMs)
        assertEquals("Hello & welcome", xmlParsed[0].text)
    }
}
