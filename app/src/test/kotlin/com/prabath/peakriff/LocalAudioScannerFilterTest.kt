package com.prabath.peakriff

import com.prabath.peakriff.core.data.scanner.LocalAudioScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAudioScannerFilterTest {

    @Test
    fun normalizesFolderPathsConsistently() {
        assertEquals("Music/Favorites", LocalAudioScanner.normalizeFolderPath(" Music\\Favorites/ "))
        assertEquals("music/favorites", LocalAudioScanner.normalizeFolderKey("Music/Favorites///"))
        assertEquals("Internal Storage", LocalAudioScanner.normalizeFolderPath("   "))
    }

    @Test
    fun defaultsToRealMusicFoldersOnly() {
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Music"))
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Music/Sinhala Classics"))
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Music/Vinyl Records"))
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Download"))
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Download/Music"))
        assertTrue(LocalAudioScanner.isDefaultIncludedFolder("Songs"))
    }

    @Test
    fun excludesRecordingsMessagingAndArbitraryFoldersByDefault() {
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Recordings"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Recordings/Call"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Call"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Voice Recorder"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Download/RandomApp"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Internal Storage"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Audio/Voice Notes"))
        assertFalse(LocalAudioScanner.isDefaultIncludedFolder("Music/.hidden"))
    }
}
