package com.prabath.peakriff

import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.player.AudioStreamCache
import com.prabath.peakriff.core.stream.RangeUrlHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RangeUrlHelperTest {

    @Test
    fun detectsGoogleVideoHosts() {
        assertTrue(RangeUrlHelper.isGoogleVideoHost("rr1---sn-abc.googlevideo.com"))
        assertTrue(RangeUrlHelper.isGoogleVideoHost("googlevideo.com"))
        assertTrue(RangeUrlHelper.isGoogleVideoHost("RR2.GOOGLEVIDEO.COM."))
        assertFalse(RangeUrlHelper.isGoogleVideoHost("example.com"))
        assertFalse(RangeUrlHelper.isGoogleVideoHost("evilgooglevideo.com"))
        assertFalse(RangeUrlHelper.isGoogleVideoHost(null))
    }

    @Test
    fun extractsContentLength() {
        assertEquals(4_694_428L, RangeUrlHelper.extractContentLength("https://rr1.googlevideo.com/vp?itag=251&clen=4694428&dur=274"))
        assertEquals(1024L, RangeUrlHelper.extractContentLength("https://rr1.googlevideo.com/vp?clen=1024"))
        assertNull(RangeUrlHelper.extractContentLength("https://rr1.googlevideo.com/vp?itag=251"))
        assertNull(RangeUrlHelper.extractContentLength("https://rr1.googlevideo.com/vp?clen=0"))
    }

    @Test
    fun appendsAndReplacesRangeQueryParam() {
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&range=0-524287",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?itag=251", 0L, 524_287L),
        )
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&dur=10&range=524288-1048575",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?itag=251&range=0-524287&dur=10", 524_288L, 1_048_575L),
        )
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&range=10-20",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?range=0-5&itag=251", 10L, 20L),
        )
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&range=100-200",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?itag=251&range=0-99", 100L, 200L),
        )
    }

    @Test
    fun appendsAndReplacesRequestNumberWhenProvided() {
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&range=0-524287&rn=0",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?itag=251", 0L, 524_287L, requestNumber = 0),
        )
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&dur=10&range=524288-1048575&rn=3",
            RangeUrlHelper.withRange(
                "https://rr1.googlevideo.com/vp?itag=251&rn=1&range=0-524287&dur=10",
                524_288L,
                1_048_575L,
                requestNumber = 3,
            ),
        )
        assertEquals(
            "https://rr1.googlevideo.com/vp?itag=251&range=0-9&rn=2",
            RangeUrlHelper.withRange("https://rr1.googlevideo.com/vp?rn=0&itag=251", 0L, 9L, requestNumber = 2),
        )
    }

    @Test
    fun buildsAndParsesFormatScopedCacheKeysWithUnderscores() {
        val key = AudioStreamCache.buildCacheKey("ab_cd-12_ef", AudioQuality.HIGH, 251, 4_694_428L)
        assertEquals("pr_ab_cd-12_ef_HIGH_251_4694428", key)
        assertEquals(251 to 4_694_428L, AudioStreamCache.parseFormatFromKey(key))

        val unknownKey = AudioStreamCache.buildCacheKey("xyz12345", AudioQuality.NORMAL, null, null)
        assertEquals("pr_xyz12345_NORMAL_0_0", unknownKey)
        assertEquals(null to null, AudioStreamCache.parseFormatFromKey(unknownKey))

        assertNull(AudioStreamCache.parseFormatFromKey("pr_xyz12345_NORMAL"))
    }

    @Test
    fun computesChunkEndsSafely() {
        assertEquals(524_287L, RangeUrlHelper.nextChunkEnd(0L, 4_694_428L))
        assertEquals(1_048_575L, RangeUrlHelper.nextChunkEnd(524_288L, 4_694_428L))
        assertEquals(1_199_999L, RangeUrlHelper.nextChunkEnd(1_048_576L, 1_200_000L))
        assertEquals(600_000L, RangeUrlHelper.nextChunkEnd(524_288L, 4_694_428L, requestLimitEndInclusive = 600_000L))
    }
}
