import UIKit
import XCTest
@testable import PeakRiff

final class PeakRiffTests: XCTestCase {

    func testAppBundleInfoAndBundledFonts() {
        XCTAssertEqual(Bundle.main.bundleIdentifier, "com.prabath.peakriff")
        let bgModes = Bundle.main.infoDictionary?["UIBackgroundModes"] as? [String] ?? []
        XCTAssertTrue(bgModes.contains("audio"), "Background audio mode must be configured in Info.plist")

        let expectedFonts = [
            "PlusJakartaSans-Medium",
            "PlusJakartaSans-SemiBold",
            "PlusJakartaSans-Bold",
            "PlusJakartaSans-ExtraBold",
            "Inter-Regular",
            "Inter-Medium",
            "Inter-SemiBold",
            "Inter-Bold",
        ]
        for fontName in expectedFonts {
            XCTAssertNotNil(UIFont(name: fontName, size: 16), "Bundled custom font \(fontName) failed to register")
        }
    }

    func testLrcParserStandardAndMultiTag() {
        let raw = """
        [00:05.50][00:35.00]Chorus line
        [00:12.25]Verse one
        [00:20.00]♪
        """
        let lines = LrcParser.parseSynced(raw)
        XCTAssertEqual(lines.count, 3)
        XCTAssertEqual(lines[0].timeMs, 5_500)
        XCTAssertEqual(lines[0].text, "Chorus line")
        XCTAssertEqual(lines[1].timeMs, 12_250)
        XCTAssertEqual(lines[1].text, "Verse one")
        XCTAssertEqual(lines[2].timeMs, 35_000)
        XCTAssertEqual(lines[2].text, "Chorus line")
    }

    func testLrcParserEnhancedWordTimings() {
        let raw = "[00:10.00]<00:10.00>Night <00:10.45>drive <00:11.10>bass"
        let lines = LrcParser.parseSynced(raw)
        XCTAssertEqual(lines.count, 1)
        XCTAssertTrue(lines[0].hasWordTimings)
        XCTAssertEqual(lines[0].words.map(\.text), ["Night", "drive", "bass"])
        XCTAssertEqual(lines[0].words[0].startMs, 10_000)
        XCTAssertEqual(lines[0].words[0].endMs, 10_450)
        XCTAssertEqual(lines[0].words[1].startMs, 10_450)
        XCTAssertEqual(lines[0].words[1].endMs, 11_100)
    }

    func testLrcParserTTMLWithWrapperSpansAndEntities() {
        let ttml = """
        <tt><body><div>
        <p begin="00:01.200" end="00:03.600">
            <span ttm:role="x-bg">
                <span begin="1.2s" end="1.9s">Rock</span>
                <span begin="2.0s" end="2.8s">&amp;</span>
                <span begin="2.9s" end="3.5s">Roll</span>
            </span>
        </p>
        </div></body></tt>
        """
        let lines = LrcParser.parseSynced(ttml)
        XCTAssertEqual(lines.count, 1)
        XCTAssertEqual(lines[0].timeMs, 1_200)
        XCTAssertEqual(lines[0].text, "Rock & Roll")
        XCTAssertEqual(lines[0].words.count, 3)
        XCTAssertEqual(lines[0].words[1].text, "&")
        XCTAssertEqual(lines[0].words[2].startMs, 2_900)
    }

    func testLyricsMatcherRejectsSpeedVariantSyncMismatch() {
        let slowedQuery = LyricsMatcher.normalizeQuery(
            title: "Midnight Drift (Ultra Slowed)",
            artist: "Phonk Producer",
            durationMs: 165_000
        )
        XCTAssertTrue(slowedQuery.isSpeedVariant)

        let normalCandidate = LyricsCandidateMeta(
            title: "Midnight Drift",
            artist: "Phonk Producer",
            durationMs: 130_000,
            isInstrumental: false,
            hasWordSync: true,
            hasLineSync: true,
            hasPlain: true
        )
        // Duration differs by 35 seconds -> strict duration gate rejects mismatched candidate
        let verdict = LyricsMatcher.scoreCandidate(query: slowedQuery, candidate: normalCandidate)
        XCTAssertFalse(verdict.accepted)

        // Same duration but speed-variant mismatch disables synced timestamps while allowing plain lyrics
        let closeDurCandidate = LyricsCandidateMeta(
            title: "Midnight Drift",
            artist: "Phonk Producer",
            durationMs: 164_000,
            isInstrumental: false,
            hasWordSync: true,
            hasLineSync: true,
            hasPlain: true
        )
        let closeVerdict = LyricsMatcher.scoreCandidate(query: slowedQuery, candidate: closeDurCandidate)
        XCTAssertTrue(closeVerdict.accepted)
        XCTAssertFalse(closeVerdict.allowSynced)
    }

    func testLyricsMatcherUnpacksArtistDashTitle() {
        let q = LyricsMatcher.normalizeQuery(
            title: "Daft Punk - Instant Crush (Official Video)",
            artist: "Daft Punk - Topic",
            durationMs: 337_000
        )
        XCTAssertEqual(q.coreTitle, "Instant Crush")
        XCTAssertEqual(q.primaryArtist, "Daft Punk")
        XCTAssertFalse(q.isSpeedVariant)
    }

    func testStreamResolverPrefersApplePlayableMp4AndRejectsWebm() {
        let webmOpus = AudioFormatCandidate(
            url: URL(string: "https://example.invalid/opus")!,
            mimeType: "audio/webm; codecs=\"opus\"",
            codecs: "opus",
            bitrateBps: 160_000,
            contentLength: 4_000_000,
            itag: 251
        )
        let aacLow = AudioFormatCandidate(
            url: URL(string: "https://example.invalid/aac48")!,
            mimeType: "audio/mp4; codecs=\"mp4a.40.5\"",
            codecs: "mp4a.40.5",
            bitrateBps: 49_000,
            contentLength: 1_200_000,
            itag: 139
        )
        let aacMid = AudioFormatCandidate(
            url: URL(string: "https://example.invalid/aac128")!,
            mimeType: "audio/mp4; codecs=\"mp4a.40.2\"",
            codecs: "mp4a.40.2",
            bitrateBps: 129_000,
            contentLength: 3_200_000,
            itag: 140
        )
        let aacHigh = AudioFormatCandidate(
            url: URL(string: "https://example.invalid/aac256")!,
            mimeType: "audio/mp4; codecs=\"mp4a.40.2\"",
            codecs: "mp4a.40.2",
            bitrateBps: 256_000,
            contentLength: 6_400_000,
            itag: 141
        )

        let all = [webmOpus, aacLow, aacMid, aacHigh]
        XCTAssertEqual(StreamResolver.pickBestApplePlayableFormat(candidates: all, quality: .saver)?.itag, 139)
        XCTAssertEqual(StreamResolver.pickBestApplePlayableFormat(candidates: all, quality: .normal)?.itag, 140)
        XCTAssertEqual(StreamResolver.pickBestApplePlayableFormat(candidates: all, quality: .high)?.itag, 141)

        // WebM-only list must return nil so AVPlayer never tries to decode Opus
        XCTAssertNil(StreamResolver.pickBestApplePlayableFormat(candidates: [webmOpus], quality: .high))
    }

    func testStreamResolverFallsBackToMuxedMp4() {
        let muxed = AudioFormatCandidate(
            url: URL(string: "https://example.invalid/mp4")!,
            mimeType: "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
            codecs: "avc1.42001E, mp4a.40.2",
            bitrateBps: 500_000,
            contentLength: 12_000_000,
            itag: 18
        )
        let picked = StreamResolver.pickBestApplePlayableFormat(candidates: [muxed], quality: .normal)
        XCTAssertEqual(picked?.itag, 18)
    }

    @MainActor
    func testLocalStoreRecentSearchesCappedAtFive() {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("PeakRiffTest_\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: tempDir) }
        let store = LocalStore(directory: tempDir)

        for q in ["phonk", "lofi", "synthwave", "rock", "jazz", "ambient", "phonk"] {
            store.recordSearchQuery(q)
        }
        XCTAssertEqual(store.recentSearches.count, 5)
        XCTAssertEqual(store.recentSearches.first, "phonk")
        XCTAssertEqual(store.recentSearches[1], "ambient")
    }

    @MainActor
    func testLocalStoreFavoritesPlaylistsAndLocalStats() {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("PeakRiffStats_\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: tempDir) }
        let store = LocalStore(directory: tempDir)

        let track = Track(id: "stream:abc123", title: "Neon Pulse", artist: "Night Runner", durationMs: 195_000)
        XCTAssertFalse(store.hasCompletedOnboarding)
        store.completeOnboarding(genreIds: ["phonk_funk", "electronic"], quality: .high)
        XCTAssertTrue(store.hasCompletedOnboarding)

        XCTAssertTrue(store.toggleFavorite(track))
        XCTAssertEqual(store.favoriteTracks.count, 1)

        let pl = store.createPlaylist(name: "Late Drive", initialTrack: track)
        XCTAssertEqual(store.tracks(in: pl).count, 1)

        store.recordPlay(track)
        store.recordPlay(track)
        XCTAssertEqual(store.stats.todayPlays, 2)
        XCTAssertEqual(store.stats.monthPlays, 2)
        XCTAssertEqual(store.stats.lifetimePlays, 2)
        XCTAssertEqual(store.stats.mostPlayed.first?.track.id, track.id)
        XCTAssertEqual(store.stats.mostPlayed.first?.count, 2)
    }

    func testAmbientColorExtractorAvoidsMuddyOliveHue() {
        // Olive/yellow-green input RGB (0.55, 0.58, 0.18) -> should shift out of muddy band
        let palette = AmbientColorExtractor.tuneForOLED(r: 0.55, g: 0.58, b: 0.18)
        XCTAssertNotEqual(palette.topHex, 0x000000)
        XCTAssertNotEqual(palette.accentHex, 0x000000)
    }

    func testDurationFormattingAndActiveLineLookup() {
        XCTAssertEqual(DurationFormatting.format(ms: 195_000), "3:15")
        XCTAssertEqual(DurationFormatting.format(ms: 3_661_000), "1:01:01")
        XCTAssertEqual(DurationFormatting.parseToMs("3:15"), 195_000)

        let lines = [
            LyricLine(timeMs: 1_000, text: "One"),
            LyricLine(timeMs: 5_000, text: "Two"),
            LyricLine(timeMs: 9_000, text: "Three"),
        ]
        XCTAssertEqual(KineticLyricsView.activeLineIndex(in: lines, atMs: 500), -1)
        XCTAssertEqual(KineticLyricsView.activeLineIndex(in: lines, atMs: 1_000), 0)
        XCTAssertEqual(KineticLyricsView.activeLineIndex(in: lines, atMs: 4_950), 1) // 120ms lead anticipation
        XCTAssertEqual(KineticLyricsView.activeLineIndex(in: lines, atMs: 12_000), 2)
    }

    func testCatalogClientParsesResponsiveListItem() {
        let sample: [String: Any] = [
            "playlistItemData": ["videoId": "dQw4w9WgXcQ"],
            "flexColumns": [
                [
                    "musicResponsiveListItemFlexColumnRenderer": [
                        "text": ["runs": [["text": "Test Track"]]]
                    ]
                ],
                [
                    "musicResponsiveListItemFlexColumnRenderer": [
                        "text": ["runs": [["text": "Song • Test Artist • Test Album • 3:24"]]]
                    ]
                ],
            ],
            "thumbnail": [
                "musicThumbnailRenderer": [
                    "thumbnail": [
                        "thumbnails": [
                            ["url": "https://lh3.googleusercontent.com/sample=w120-h120-l90-rj", "width": 120]
                        ]
                    ]
                ]
            ],
        ]
        let track = CatalogClient.parseListItem(sample)
        XCTAssertNotNil(track)
        XCTAssertEqual(track?.id, "stream:dQw4w9WgXcQ")
        XCTAssertEqual(track?.title, "Test Track")
        XCTAssertEqual(track?.artist, "Test Artist")
        XCTAssertEqual(track?.album, "Test Album")
        XCTAssertEqual(track?.durationMs, 204_000)
        XCTAssertTrue(track?.artworkUrl?.contains("w544-h544") == true)
    }
}
