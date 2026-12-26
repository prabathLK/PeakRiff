package com.prabath.peakriff

import com.prabath.peakriff.core.model.LyricLine
import com.prabath.peakriff.core.stream.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesStandardLrcCentisecondsAndMillis() {
        val raw = """
            [ti:Sample Track]
            [ar:Artist]
            [00:05.25]First line
            [01:02.5]Second line
            [02:10.345]Third line
            [02:15]Fourth line
        """.trimIndent()

        val result = LrcParser.parseSynced(raw)
        assertEquals(4, result.size)
        assertEquals(LyricLine(5_250L, "First line"), result[0])
        assertEquals(LyricLine(62_500L, "Second line"), result[1])
        assertEquals(LyricLine(130_345L, "Third line"), result[2])
        assertEquals(LyricLine(135_000L, "Fourth line"), result[3])
    }

    @Test
    fun parsesAndSortsMultiTimestampLrc() {
        val raw = """
            [00:30.00][01:00.00]Chorus hook
            [00:10.00]Verse one
            [00:45.00]   
        """.trimIndent()

        val result = LrcParser.parseSynced(raw)
        assertEquals(
            listOf(
                LyricLine(10_000L, "Verse one"),
                LyricLine(30_000L, "Chorus hook"),
                LyricLine(60_000L, "Chorus hook"),
            ),
            result,
        )
    }

    @Test
    fun parsesTtmlClockAndSecondsFormats() {
        val raw = """
            <tt><body><div>
                <p begin="00:01:23.450" end="00:01:28.000"><span>Hello</span> &amp; world</p>
                <p begin="12.5s">Intro line</p>
                <p begin="00:45.10">Mid line</p>
            </div></body></tt>
        """.trimIndent()

        val result = LrcParser.parseSynced(raw)
        assertEquals(
            listOf(
                LyricLine(12_500L, "Intro line"),
                LyricLine(45_100L, "Mid line"),
                LyricLine(83_450L, "Hello & world"),
            ),
            result,
        )
    }

    @Test
    fun returnsEmptyForBlankOrPlainText() {
        assertTrue(LrcParser.parseSynced(null).isEmpty())
        assertTrue(LrcParser.parseSynced("   \n  ").isEmpty())
        assertTrue(LrcParser.parseSynced("Plain unsynced lyrics line").isEmpty())
    }

    @Test
    fun findsActiveLineIndexWithBinarySearch() {
        val lines = listOf(
            LyricLine(10_000L, "A"),
            LyricLine(20_000L, "B"),
            LyricLine(30_000L, "C"),
        )
        assertEquals(-1, LrcParser.findActiveLineIndex(emptyList(), 5_000L))
        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 10_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 19_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 20_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 45_000L))
    }

    @Test
    fun parsesEnhancedLrcWordTimestampsAndPreservesPlainText() {
        val raw = "[00:19.00]<00:19.00>Cut <00:19.35>my <00:19.70>heart <00:20.20>out"
        val result = LrcParser.parseSynced(raw)
        assertEquals(1, result.size)
        assertEquals("Cut my heart out", result[0].text)
        assertEquals(4, result[0].words.size)
        assertEquals(19_000L, result[0].words[0].startMs)
        assertEquals(19_350L, result[0].words[0].endMs)
        assertEquals("heart", result[0].words[2].text)
        assertEquals(19_700L, result[0].words[2].startMs)
        assertEquals(20_200L, result[0].words[2].endMs)
    }

    @Test
    fun parsesTtmlWordLevelSpans() {
        val raw = """
            <tt><body><div>
                <p begin="00:22.50" end="00:25.80">
                    <span begin="00:22.50" end="00:23.00">Tearing</span>
                    <span begin="00:23.00" end="00:23.40">off</span>
                    <span begin="00:23.40" end="00:24.10">my</span>
                </p>
            </div></body></tt>
        """.trimIndent()
        val result = LrcParser.parseSynced(raw)
        assertEquals(1, result.size)
        assertEquals("Tearing off my", result[0].text)
        assertEquals(3, result[0].words.size)
        assertEquals("Tearing", result[0].words[0].text)
        assertEquals(22_500L, result[0].words[0].startMs)
        assertEquals(23_000L, result[0].words[0].endMs)
    }

    @Test
    fun synthesizesNaturalCadenceWordsForStandardLineSyncedLrc() {
        val lines = listOf(
            LyricLine(10_000L, "Cut my heart right out"),
            LyricLine(14_000L, "Next line"),
            LyricLine(40_000L, "After long instrumental"),
        )
        val words0 = LrcParser.resolveWordsForLine(lines, 0)
        assertEquals(listOf("Cut", "my", "heart", "right", "out"), words0.map { it.text })
        assertEquals(10_000L, words0.first().startMs)
        // Monotonically increasing and finishes cleanly before next line starts
        for (i in 0 until words0.lastIndex) {
            assertTrue(words0[i].endMs > words0[i].startMs)
            assertTrue(words0[i + 1].startMs >= words0[i].startMs)
        }
        assertTrue(words0.last().endMs <= 14_000L)

        // Long 26-second gap must cap vocal duration cleanly rather than dragging 2 words across 26s
        val words1 = LrcParser.resolveWordsForLine(lines, 1)
        assertEquals(2, words1.size)
        assertTrue("Expected vocal cap <= 4s for 2-word line, got ${words1.last().endMs - 14_000L}ms", words1.last().endMs - 14_000L <= 4_000L)
    }

    @Test
    fun parsesPlainDecimalSecondTtmlWordSpansSyllableMergesAndNestedBgSpans() {
        val raw = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <body><div>
                <p begin="8.835" end="12.339">
                  <span begin="8.835" end="9.155">Now</span> <span begin="9.155" end="9.587">he's</span> <span begin="10.056" end="10.200">thin</span><span begin="10.200" end="10.328">kin'</span>
                </p>
                <p begin="12.339" end="14.476">
                  <span begin="12.339" end="12.600">Sweet</span> <span ttm:role="x-bg">(<span begin="13.000" end="13.500">oh</span> <span begin="13.500" end="14.000">yeah</span>)</span>
                </p>
              </div></body>
            </tt>
        """.trimIndent()

        val result = LrcParser.parseSynced(raw)
        assertEquals(2, result.size)
        assertEquals(8_835L, result[0].timeMs)
        assertEquals(listOf("Now", "he's", "thinkin'"), result[0].words.map { it.text })
        assertEquals(10_056L, result[0].words[2].startMs)
        assertEquals(10_328L, result[0].words[2].endMs)

        // Nested x-bg wrapper span is unwrapped cleanly without corrupting words
        assertEquals(12_339L, result[1].timeMs)
        assertEquals(listOf("Sweet", "oh", "yeah"), result[1].words.map { it.text })
    }
}
