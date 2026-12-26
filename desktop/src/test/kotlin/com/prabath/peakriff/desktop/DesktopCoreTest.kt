package com.prabath.peakriff.desktop

import androidx.compose.ui.graphics.Color
import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.PlaylistSummary
import com.prabath.peakriff.core.model.StreamDescriptor
import com.prabath.peakriff.core.model.ThemeMode
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import com.prabath.peakriff.core.stream.LanPairingClient
import com.prabath.peakriff.core.stream.LanPairingProtocol
import com.prabath.peakriff.core.stream.LanPairingServer
import com.prabath.peakriff.desktop.audio.estimateAudioBytes
import com.prabath.peakriff.desktop.audio.formatByteProgress
import com.prabath.peakriff.desktop.audio.formatBytes
import com.prabath.peakriff.desktop.audio.formatDuration
import com.prabath.peakriff.desktop.audio.toActiveStreamInfo
import com.prabath.peakriff.desktop.data.CookieParseResult
import com.prabath.peakriff.desktop.data.DesktopErrorReporter
import com.prabath.peakriff.desktop.data.DesktopLocalScanner
import com.prabath.peakriff.desktop.data.DesktopSessionStore
import com.prabath.peakriff.desktop.data.DesktopStorage
import com.prabath.peakriff.desktop.data.ErrorCategory
import com.prabath.peakriff.desktop.data.ErrorSanitizer
import com.prabath.peakriff.desktop.data.SessionCookieParser
import com.prabath.peakriff.desktop.theme.DesktopPaletteEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.io.IOException
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DesktopCoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formatters_renderDurationBytesAndProgressAccurately() {
        assertEquals("0:00", formatDuration(-500L))
        assertEquals("3:05", formatDuration(185_000L))
        assertEquals("1:02:03", formatDuration(3_723_000L))

        assertEquals("512 B", formatBytes(512L))
        assertEquals("256 KB", formatBytes(256L * 1024L))
        assertEquals("3.5 MB", formatBytes((3.5 * 1024 * 1024).toLong()))

        assertEquals("256 KB / 2.0 MB", formatByteProgress(256L * 1024L, 2L * 1024L * 1024L))
        assertEquals("1.5 / 3.0 MB", formatByteProgress((1.5 * 1024 * 1024).toLong(), 3L * 1024L * 1024L))

        // 160 kbps for 120 seconds = 120 * 20_000 = 2_400_000 bytes
        assertEquals(2_400_000L, estimateAudioBytes(120_000L, 160))
    }

    @Test
    fun streamDescriptor_mapsToActiveStreamInfo() {
        val descriptor = StreamDescriptor(
            trackId = "yt_abc123",
            url = "https://example.invalid/audio.webm",
            mimeType = "audio/webm",
            bitrateKbps = 148,
            expiresAtEpochMs = null,
            clientProfileId = "desktop_test",
            codecs = "opus",
            sampleRateHz = 48_000,
            channels = 2,
            contentLength = 4_200_000L,
            itag = 251,
            profileLabel = "High",
        )
        val info = descriptor.toActiveStreamInfo()
        assertEquals("WebM", info.container)
        assertEquals("OPUS", info.codecLabel)
        assertEquals(148, info.bitrateKbps)
        assertEquals(48_000, info.sampleRateHz)
        assertEquals("High", info.deliveryLabel)
    }

    @Test
    fun localScanner_parsesArtistTitleAndFallback() {
        val dir = tempFolder.newFolder("PhonkMix")
        val named = File(dir, "Kordhell - Murder In My Mind.mp3").apply {
            writeBytes(ByteArray(64 * 1024))
        }
        val t1 = DesktopLocalScanner.trackFromFile(named)
        assertEquals("Kordhell", t1.artist)
        assertEquals("Murder In My Mind", t1.title)
        assertEquals("audio/mpeg", t1.mimeType)
        assertEquals(TrackSource.LOCAL, t1.source)

        val single = File(dir, "NightDriveInstrumental.flac").apply {
            writeBytes(ByteArray(64 * 1024))
        }
        val t2 = DesktopLocalScanner.trackFromFile(single)
        assertEquals("NightDriveInstrumental", t2.title)
        assertEquals("PhonkMix", t2.artist)
        assertEquals("audio/flac", t2.mimeType)
    }

    @Test
    fun desktopStorage_persistsPreferencesOnboardingAndRecentSearchesCap() {
        val root = tempFolder.newFolder("peakriff_prefs")
        val store = DesktopStorage(root)
        assertFalse(store.preferences.value.onboardingCompleted)

        store.updatePreferences {
            it.copy(
                themeMode = ThemeMode.DARK.name,
                audioQuality = AudioQuality.HIGH.name,
                onboardingCompleted = true,
                preferredGenres = listOf("Phonk / Funk", "Electronic"),
            )
        }
        listOf("one", "two", "three", "four", "five", "six").forEach { store.addRecentSearch(it) }
        store.flush()

        val reloaded = DesktopStorage(root)
        assertTrue(reloaded.preferences.value.onboardingCompleted)
        assertEquals(AudioQuality.HIGH, reloaded.preferences.value.audioQuality)
        assertEquals(listOf("Phonk / Funk", "Electronic"), reloaded.preferences.value.preferredGenres)
        assertEquals(5, reloaded.preferences.value.recentSearches.size)
        assertEquals("six", reloaded.preferences.value.recentSearches.first())
        assertEquals("two", reloaded.preferences.value.recentSearches.last())
    }

    @Test
    fun desktopStorage_recordsLocalListeningStatsAndRespectsIncognito() {
        val root = tempFolder.newFolder("peakriff_stats")
        val store = DesktopStorage(root)
        val t1 = sampleTrack("yt_1", "Velvet Phonk", "DJ Pulse", 180_000L)
        val t2 = sampleTrack("yt_2", "Midnight Drift", "Neon Kid", 120_000L)

        store.recordPlay(t1)
        store.recordPlay(t1)
        store.recordPlay(t2)

        val insights = store.insights.value
        assertEquals(3, insights.todayPlays)
        assertEquals(3, insights.monthPlays)
        assertEquals(3, insights.lifetimePlays)
        assertEquals("yt_1", insights.topTrack?.id)
        assertEquals("DJ Pulse", insights.topArtists.firstOrNull()?.artist)

        // Incognito must not record plays
        store.updatePreferences { it.copy(incognitoMode = true) }
        store.recordPlay(t2)
        assertEquals(3, store.insights.value.lifetimePlays)

        store.flush()
        val reloaded = DesktopStorage(root)
        assertEquals(3, reloaded.insights.value.lifetimePlays)
        assertEquals("yt_1", reloaded.insights.value.topTrack?.id)
    }

    @Test
    fun desktopStorage_playlistsCrudAndM3uRoundTrip() {
        val root = tempFolder.newFolder("peakriff_playlists")
        val audioDir = tempFolder.newFolder("music")
        val f1 = File(audioDir, "Artist One - Track Alpha.mp3").apply { writeBytes(ByteArray(32 * 1024)) }
        val f2 = File(audioDir, "Artist Two - Track Beta.mp3").apply { writeBytes(ByteArray(32 * 1024)) }
        val t1 = DesktopLocalScanner.trackFromFile(f1)
        val t2 = DesktopLocalScanner.trackFromFile(f2)

        val store = DesktopStorage(root)
        val pl = store.createPlaylist("Gym Phonk", listOf(t1))
        store.addTrackToPlaylist(pl.id, t2)
        assertEquals(listOf(t1.id, t2.id), store.playlistTracks(pl.id).map { it.id })

        store.movePlaylistTrack(pl.id, 1, 0)
        assertEquals(listOf(t2.id, t1.id), store.playlistTracks(pl.id).map { it.id })

        store.renamePlaylist(pl.id, "Late Night Phonk")
        assertEquals("Late Night Phonk", store.playlistSummary(pl.id)?.name)

        val m3uFile = File(root, "LateNight.m3u")
        val exportedCount = store.exportPlaylistM3u(pl.id, m3uFile)
        assertEquals(2, exportedCount)
        assertTrue(m3uFile.readText().contains("#EXTM3U"))

        val importedCount = store.importPlaylistM3u(m3uFile)
        assertEquals(2, importedCount)
        assertEquals(2, store.playlistSummaries.value.size)

        store.removeTrackFromPlaylist(pl.id, 0)
        assertEquals(1, store.playlistTracks(pl.id).size)

        store.deletePlaylist(pl.id)
        assertEquals(1, store.playlistSummaries.value.size)
    }

    @Test
    fun errorSanitizer_redactsSensitiveDataWhileKeepingRealReason() {
        val raw = "HTTP 403 calling https://music.example.com/v1/browse?key=DummyTestKey123456&ip=203.0.113.42&sig=abcdef1234567890 " +
            "Cookie: SAPISID=my_super_secret_token_999; __Secure-3PSID=top_secret_val " +
            "Authorization: SAPISIDHASH 1700000_deadbeefcafebabe " +
            "user@example.com from C:\\Users\\alice\\Documents\\song.mp3"
        val sanitized = ErrorSanitizer.sanitize(raw)

        assertTrue(sanitized.contains("HTTP 403"))
        assertTrue(sanitized.contains("https://music.example.com/v1/browse?<redacted>"))
        assertFalse(sanitized.contains("DummyTestKey"))
        assertFalse(sanitized.contains("203.0.113.42"))
        assertFalse(sanitized.contains("my_super_secret_token_999"))
        assertFalse(sanitized.contains("top_secret_val"))
        assertFalse(sanitized.contains("deadbeefcafebabe"))
        assertFalse(sanitized.contains("user@example.com"))
        assertFalse(sanitized.lowercase().contains("c:\\users\\alice"))

        val reporter = DesktopErrorReporter()
        val report = reporter.report(
            category = ErrorCategory.SYNC,
            title = "Sync failed",
            fallbackSummary = "Could not sync",
            throwable = IOException("HTTP 401 for browse (web)"),
        )
        assertTrue(report.summary.contains("401"))
        assertTrue(report.toCopyableText().contains("PeakRiff Desktop Error Report"))
        assertTrue(report.toCopyableText().contains("automatically redacted"))
    }

    @Test
    fun sessionCookieParser_handlesRawCurlFetchAndNetscapeFormats() {
        val raw = "SAPISID=1234567890abcdef/xyz; __Secure-3PAPISID=abcdef1234567890/uvw; SID=session_id_value"
        val r1 = SessionCookieParser.parse("Cookie: $raw")
        assertTrue(r1 is CookieParseResult.Valid)

        val curl = "curl 'https://music.youtube.com/youtubei/v1/browse' \\\n  -H 'cookie: $raw' \\\n  -H 'origin: https://music.youtube.com'"
        val r2 = SessionCookieParser.parse(curl)
        assertTrue(r2 is CookieParseResult.Valid)

        val cmdCurl = "curl ^\"https://music.youtube.com/youtubei/v1/browse^\" ^\r\n  -H ^\"cookie: $raw^\""
        val r3 = SessionCookieParser.parse(cmdCurl)
        assertTrue(r3 is CookieParseResult.Valid)

        val fetch = """fetch("https://music.youtube.com/youtubei/v1/browse", { "headers": { "cookie": "$raw" } });"""
        val r4 = SessionCookieParser.parse(fetch)
        assertTrue(r4 is CookieParseResult.Valid)

        val missing = SessionCookieParser.parse("PREF=tz=Asia.Colombo; YSC=abc")
        assertTrue(missing is CookieParseResult.Invalid)
    }

    @Test
    fun desktopSessionStore_encryptsRoundTripsSignsAndPurges() {
        val root = tempFolder.newFolder("peakriff_session")
        val cookie = "__Secure-3PAPISID=abcdef1234567890/token3p; SAPISID=1234567890abcdef/token; SID=sid_value_12345"
        val store = DesktopSessionStore(root)
        assertFalse(store.isSignedIn.value)
        assertTrue(store.saveSessionCookie(cookie))
        assertTrue(store.isSignedIn.value)

        // Encrypted file on disk must NOT contain plaintext cookie tokens
        val onDisk = File(root, ".session.enc").readText()
        assertFalse(onDisk.contains("abcdef1234567890"))
        assertFalse(onDisk.contains("sid_value_12345"))

        store.saveAccountProfile(AccountProfile("Prabath", "@prabath", "https://example.com/a.jpg"))

        val reloaded = DesktopSessionStore(root)
        assertTrue(reloaded.isSignedIn.value)
        assertEquals(cookie, reloaded.readSessionCookie())
        assertEquals("Prabath", reloaded.accountProfile.value?.displayName)

        // Auth headers only emitted for the allowed origin
        assertTrue(reloaded.headersForOrigin("https://evil.example.com").isEmpty())
        val headers = reloaded.headersForOrigin("https://music.youtube.com")
        assertNotNull(headers["Authorization"])
        assertTrue(headers["Authorization"]!!.contains("SAPISIDHASH "))
        assertTrue(headers["Authorization"]!!.contains("SAPISID3PHASH "))

        reloaded.purgeAllSessionData()
        assertFalse(reloaded.isSignedIn.value)
        assertNull(reloaded.readSessionCookie())
        assertFalse(File(root, ".session.enc").exists())
        assertFalse(File(root, ".session.key").exists())
    }

    @Test
    fun desktopStorage_mergesRemoteTracksAndReplacesSyncedPlaylists() {
        val root = tempFolder.newFolder("peakriff_sync_merge")
        val store = DesktopStorage(root)
        val existing = sampleTrack("online_1", "Drift", "DJ A", 150_000L)
        store.recordPlay(existing)

        store.mergeTracksPreservingLocal(
            listOf(sampleTrack("online_1", "Drift", "DJ A", 150_000L).copy(artworkUri = "https://img.example/1.jpg")),
            markFavorite = true,
        )
        val merged = store.trackById("online_1")!!
        assertTrue(merged.isFavorite)
        assertEquals(1, merged.playCount)
        assertEquals("https://img.example/1.jpg", merged.artworkUri)

        val remoteId = "${PlaylistSummary.REMOTE_PLAYLIST_PREFIX}VLPL123"
        store.upsertRemotePlaylist(remoteId, "Synced Phonk", listOf("online_1"), null, 1000L)
        assertEquals(1, store.remotePlaylistIds().size)
        store.deletePlaylistsWithPrefix(PlaylistSummary.REMOTE_PLAYLIST_PREFIX)
        assertEquals(0, store.remotePlaylistIds().size)
    }

    @Test
    fun desktopStorage_migratesLegacy500MbCacheDefaultToCompact40Mb() {
        val root = tempFolder.newFolder("peakriff_cache_migrate")
        // Simulate a legacy preferences.json written before cacheDefaultsVersion existed
        File(root, "preferences.json").writeText("""{"maxAudioCacheMb":500,"onboardingCompleted":true}""")
        val store = DesktopStorage(root)
        assertEquals(40, store.preferences.value.maxAudioCacheMb)
        assertTrue(store.preferences.value.onboardingCompleted)
        store.flush()

        // Explicit user override (e.g. 160 MB) after migration is preserved
        store.updatePreferences { it.copy(maxAudioCacheMb = 160) }
        store.flush()
        val reloaded = DesktopStorage(root)
        assertEquals(160, reloaded.preferences.value.maxAudioCacheMb)
    }

    @Test
    fun desktopSessionStore_overwritesHiddenProtectedFilesRepeatedlyOnWindows() {
        val root = tempFolder.newFolder("peakriff_win_hidden_overwrite")
        val cookie1 = "__Secure-3PAPISID=abcdef1234567890/token1; SAPISID=1234567890abcdef/t1"
        val cookie2 = "__Secure-3PAPISID=fedcba0987654321/token2; SAPISID=0987654321fedcba/t2"
        val store = DesktopSessionStore(root)

        assertTrue(store.saveSessionCookie(cookie1))
        store.saveAccountProfile(AccountProfile("SONIC-MUSIC-LK", "@sonic", "https://example.com/1.jpg"))

        // Second & third consecutive overwrites of already-hidden Windows files must NEVER throw FileNotFoundException
        assertTrue(store.saveSessionCookie(cookie2))
        store.saveAccountProfile(AccountProfile("SONIC-MUSIC-LK Updated", "@sonic2", "https://example.com/2.jpg"))
        store.saveAccountProfile(AccountProfile("SONIC-MUSIC-LK Final", "@sonic3", "https://example.com/3.jpg"))

        val reloaded = DesktopSessionStore(root)
        assertEquals(cookie2, reloaded.readSessionCookie())
        assertEquals("SONIC-MUSIC-LK Final", reloaded.accountProfile.value?.displayName)
        assertEquals("@sonic3", reloaded.accountProfile.value?.handle)
    }

    @Test
    fun lanPairing_abortsBeforeSendingCookieWhenRogueServerFailsProof() = runBlocking {
        var pairOpReceivedByRogue = false
        val rogueServer = java.net.ServerSocket(0)
        val port = rogueServer.localPort
        val rogueThread = Thread {
            rogueServer.use { srv ->
                srv.soTimeout = 5_000
                srv.accept().use { sock ->
                    val reader = java.io.BufferedReader(java.io.InputStreamReader(sock.getInputStream()))
                    val writer = java.io.BufferedWriter(java.io.OutputStreamWriter(sock.getOutputStream()))
                    // Read hello
                    reader.readLine()
                    val fakeKp = java.security.KeyPairGenerator.getInstance("EC").apply {
                        initialize(java.security.spec.ECGenParameterSpec("secp256r1"))
                    }.generateKeyPair()
                    val fakePub = java.util.Base64.getEncoder().encodeToString(fakeKp.public.encoded)
                    val fakeSalt = java.util.Base64.getEncoder().encodeToString(ByteArray(16) { 7 })
                    writer.write("""{"ok":true,"v":2,"name":"RoguePC","sessionId":"rogue123","salt":"$fakeSalt","serverPub":"$fakePub","expiresInSec":120}""" + "\n")
                    writer.flush()
                    // Read verify
                    reader.readLine()
                    // Rogue does NOT know the PIN, sends forged serverProof
                    val forgedProof = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 9 })
                    writer.write("""{"ok":true,"v":2,"name":"RoguePC","sessionId":"rogue123","serverProof":"$forgedProof"}""" + "\n")
                    writer.flush()
                    // Verify mobile NEVER sends a pair frame
                    val nextLine = runCatching { reader.readLine() }.getOrNull()
                    if (nextLine != null && nextLine.contains("pair")) {
                        pairOpReceivedByRogue = true
                    }
                }
            }
        }.apply { isDaemon = true; start() }

        val res = LanPairingClient.sendSessionToDesktop(
            host = "127.0.0.1",
            port = port,
            pin = "482917",
            payload = LanPairingProtocol.PairingPayload(cookie = "SAPISID=super_secret_never_leak"),
        )
        rogueThread.join(3_000)

        assertEquals(LanPairingProtocol.PairingSendResult.ServerVerificationFailed, res)
        assertFalse("Session cookie must NEVER be transmitted when server proof fails!", pairOpReceivedByRogue)
    }

    @Test
    fun lanPairing_encryptsAndTransfersSessionOverLoopbackAndRejectsWrongPin() = runBlocking {
        val samplePayload = LanPairingProtocol.PairingPayload(
            cookie = "__Secure-3PAPISID=abcdef1234567890/pairtok; SAPISID=1234567890abcdef/pairtok",
            displayName = "Prabath",
            handle = "@prabath",
            avatarUrl = "https://example.com/p.jpg",
        )
        var received: LanPairingProtocol.PairingPayload? = null
        val server = LanPairingServer(
            deviceName = "Test-PC",
            enableDiscovery = false,
            onPayloadDecrypted = { payload ->
                received = payload
                true
            },
        )
        try {
            val port = server.start()
            assertTrue(port in 1..65535)

            // Wrong PIN must be rejected with decremented attempts left
            val badPin = if (server.pin == "000000") "111111" else "000000"
            val wrongRes = LanPairingClient.sendSessionToDesktop("127.0.0.1", port, badPin, samplePayload)
            assertTrue(wrongRes is LanPairingProtocol.PairingSendResult.WrongPin)
            assertEquals(LanPairingProtocol.MAX_FAILED_ATTEMPTS - 1, (wrongRes as LanPairingProtocol.PairingSendResult.WrongPin).attemptsLeft)
            assertNull(received)

            // Correct PIN transfers session encrypted with AES-256-GCM and succeeds
            val okRes = LanPairingClient.sendSessionToDesktop("127.0.0.1", port, server.pin, samplePayload)
            assertTrue(okRes is LanPairingProtocol.PairingSendResult.Success)
            assertEquals("Test-PC", (okRes as LanPairingProtocol.PairingSendResult.Success).desktopName)
            assertEquals(samplePayload, received)
        } finally {
            server.close()
        }
    }

    @Test
    fun lanPairing_blocksPublicIpAndLocksAfterFiveFailedAttempts() = runBlocking {
        val payload = LanPairingProtocol.PairingPayload(cookie = "SAPISID=1234567890abcdef")
        // Security guard: public IPs must always be refused before opening any socket
        assertFalse(LanPairingProtocol.isPrivateOrLoopbackHost("8.8.8.8"))
        assertTrue(LanPairingProtocol.isPrivateOrLoopbackHost("192.168.1.42"))
        assertTrue(LanPairingProtocol.isPrivateOrLoopbackHost("10.0.0.5"))
        assertTrue(LanPairingProtocol.isPrivateOrLoopbackHost("127.0.0.1"))
        val blocked = LanPairingClient.sendSessionToDesktop("8.8.8.8", 45000, "123456", payload)
        assertEquals(LanPairingProtocol.PairingSendResult.NotLocalNetwork, blocked)

        // Brute-force lockout after 5 wrong PIN tries
        val server = LanPairingServer(
            deviceName = "Lockout-PC",
            enableDiscovery = false,
            onPayloadDecrypted = { true },
        )
        try {
            val port = server.start()
            val badPin = if (server.pin == "999999") "888888" else "999999"
            repeat(LanPairingProtocol.MAX_FAILED_ATTEMPTS - 1) {
                val r = LanPairingClient.sendSessionToDesktop("127.0.0.1", port, badPin, payload)
                assertTrue(r is LanPairingProtocol.PairingSendResult.WrongPin)
            }
            val finalAttempt = LanPairingClient.sendSessionToDesktop("127.0.0.1", port, badPin, payload)
            assertEquals(LanPairingProtocol.PairingSendResult.Locked, finalAttempt)
        } finally {
            server.close()
        }
    }

    @Test
    fun desktopPaletteEngine_steersMuddyOliveYellowGreenAwayFromBileZone() {
        // Muddy olive yellow-green seed (~76 deg HSL) should be steered to rich atmospheric emerald in dark mode
        val muddyOlive = Color(0xFF8A9A2B)
        val palette = DesktopPaletteEngine.fromSeedColors(
            primary = muddyOlive,
            secondary = Color(0xFF7B8030),
            isDark = true,
        )
        // Green should clearly dominate red in the refined atmospheric emerald accent (not murky olive)
        assertTrue(
            "Expected steered emerald glow (G > R) rather than muddy olive, got ${palette.accent}",
            palette.accent.green > palette.accent.red * 1.15f,
        )
        // Warm ochre/mustard (~54 deg HSL) should steer toward rich warm amber/copper (R clearly > G)
        val muddyOchre = Color(0xFF9C8824)
        val warmPalette = DesktopPaletteEngine.fromSeedColors(
            primary = muddyOchre,
            secondary = Color(0xFF8C7A20),
            isDark = true,
        )
        assertTrue(
            "Expected steered warm amber (R > G * 1.12) rather than murky brown-yellow, got ${warmPalette.accent}",
            warmPalette.accent.red > warmPalette.accent.green * 1.12f,
        )
    }

    private fun sampleTrack(id: String, title: String, artist: String, durationMs: Long) = Track(
        id = id,
        title = title,
        artist = artist,
        album = "Single",
        durationMs = durationMs,
        contentUri = null,
        artworkUri = null,
        folderPath = "",
        mimeType = "audio/webm",
        bitrateKbps = 160,
        primarySeed = 0xFF5B6CFFL,
        secondarySeed = 0xFF1EC8A5L,
        tertiarySeed = 0xFF9333EAL,
        source = TrackSource.ONLINE,
    )
}
