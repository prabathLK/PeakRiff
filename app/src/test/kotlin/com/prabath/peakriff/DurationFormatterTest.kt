package com.prabath.peakriff

import com.prabath.peakriff.core.common.estimateAudioBytes
import com.prabath.peakriff.core.common.formatByteProgress
import com.prabath.peakriff.core.common.formatBytes
import com.prabath.peakriff.core.common.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatterTest {

    @Test
    fun formatsZeroAndSubMinute() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("0:09", formatDuration(9_000L))
        assertEquals("0:59", formatDuration(59_900L))
    }

    @Test
    fun formatsMinutesAndHours() {
        assertEquals("3:54", formatDuration(234_000L))
        assertEquals("1:05:02", formatDuration(3_902_000L))
    }

    @Test
    fun formatsBytesAcrossUnits() {
        assertEquals("0 B", formatBytes(-10L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1 KB", formatBytes(1_024L))
        assertEquals("250 KB", formatBytes(250L * 1_024L))
        assertEquals("1.5 MB", formatBytes((1.5 * 1_024 * 1_024).toLong()))
        assertEquals("42 MB", formatBytes(42L * 1_024L * 1_024L))
    }

    @Test
    fun formatsByteProgressWithKbAndMb() {
        assertEquals("120 KB", formatByteProgress(120L * 1_024L, 0L))
        assertEquals("512 KB / 4.0 MB", formatByteProgress(512L * 1_024L, 4L * 1_024L * 1_024L))
        assertEquals("2.5 / 5.0 MB", formatByteProgress((2.5 * 1_024 * 1_024).toLong(), 5L * 1_024L * 1_024L))
        assertEquals("5.0 / 5.0 MB", formatByteProgress(9L * 1_024L * 1_024L, 5L * 1_024L * 1_024L))
    }

    @Test
    fun estimatesAudioBytes() {
        assertEquals(0L, estimateAudioBytes(0L, 128))
        assertEquals(0L, estimateAudioBytes(180_000L, 0))
        // 180 seconds * 128 kbps = 180 * 16,000 bytes = 2,880,000 bytes
        assertEquals(2_880_000L, estimateAudioBytes(180_000L, 128))
    }
}
