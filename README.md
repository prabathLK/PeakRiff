<div align="center">
  <img src="website/assets/peakriff-icon.svg" alt="PeakRiff logo" width="84" height="84" />
  <h1>PeakRiff</h1>
  <p>
    <strong>A fast, private, open-source music player for Android, Windows, macOS, Linux, and iOS.</strong>
  </p>
  <p>
    <a href="https://peakriff.prabath.top">Website &amp; Install Guide</a>
    &middot;
    <a href="https://github.com/prabathLK/PeakRiff/releases/latest">Latest Releases</a>
    &middot;
    <a href="https://peakriff.prabath.top/source.json">iOS Source Feed</a>
    &middot;
    <a href="https://peakriff.prabath.top/privacy.html">Privacy Policy</a>
    &middot;
    <a href="https://www.prabath.top">prabath.top</a>
  </p>
</div>

---

PeakRiff is an independent, privacy-first music player built in Kotlin (Jetpack Compose & Compose Multiplatform for Desktop) and native Swift / SwiftUI for iOS. It focuses on stable playback, 60–120fps word-synced kinetic lyrics without GPU blur lag, offline quality selection, local-only listening stats, and encrypted Wi-Fi pairing between phone and PC — with zero ads, zero telemetry, and no required account.

## Downloads

Pre-built packages are distributed directly through [GitHub Releases](https://github.com/prabathLK/PeakRiff/releases/latest) and documented on [peakriff.prabath.top](https://peakriff.prabath.top/#downloads):

| Platform | Package | Requirements |
| :--- | :--- | :--- |
| **Android** | `PeakRiff-android.apk` | Android 8.0 – 17 (API 26+) |
| **Windows** | `PeakRiff-windows.msi` / Portable `.zip` | Windows 10 / 11 (64-bit, bundled runtime) |
| **iOS** | `PeakRiff-ios-unsigned.ipa` + [`source.json`](https://peakriff.prabath.top/source.json) | iOS 16+ via Feather, SideStore + LiveContainer, AltStore, or ESign |
| **macOS / Linux** | `PeakRiff-macos.dmg` / `PeakRiff-linux.deb` | macOS 13+ · Debian / Ubuntu (x64) |

Step-by-step installation instructions (including all 4 iOS sideloading workflows and safety notes) are available at **[peakriff.prabath.top/#guide](https://peakriff.prabath.top/#guide)**.

## Highlights

- **60–120fps Kinetic Word-Synced Lyrics**: Official timed lyrics, word-level TTML, and track subtitles cross-checked against song duration to prevent mismatched lyrics. Rendered directly inside the draw phase using lightweight glow and opacity compositing — zero blur lag on mobile or Windows.
- **Tuned OLED Aesthetic & Typography**: Pure dark `#000000` / `#050507` surfaces, hue-clamped ambient album-art gradients with multi-stop falloff, floating pill navigation, squircle play/pause morphing, and **Plus Jakarta Sans** + **Inter** typography.
- **Encrypted Local LAN Pairing (Mobile &harr; PC)**: Pair PeakRiff Android with PeakRiff Desktop on the same Wi-Fi network using ephemeral **ECDH P-256** key exchange, mutual **HMAC-SHA256** 6-digit PIN verification, and **AES-256-GCM** encryption — zero cloud servers, no passwords, no manual cookie extraction.
- **Offline Downloads & Quality Picker**: Choose audio quality per track or download full playlists offline with a non-intrusive transfer indicator reporting real-time KB/MB progress and bounded disk/image caches.
- **100% Local Listening Statistics**: Daily, monthly, and lifetime play counts plus most-played rankings stay strictly on-device in Room / local storage and are never transmitted anywhere.
- **Built for Low-RAM Devices**: Automatic hardware tiering, isolated UI timers, stable audio playback recovery on stream drops, Bluetooth/headset lock-screen controls, native 10-band Audio FX, and custom sleep timer with smooth fade-out.
- **Safe Redacted Error Reports**: Desktop diagnostic reports automatically strip cookies, tokens, signed URL queries, IP addresses, emails, and local usernames before you choose to copy them.

## Architecture & Modules

PeakRiff is structured as a modular multi-platform workspace (`15` Gradle modules + native SwiftUI iOS target + static site):

```text
PeakRiff/
├── app/                   # Android entry point, Hilt root, adaptive navigation host
├── desktop/               # Compose Multiplatform Desktop client (Windows, macOS, Linux)
├── ios/                   # Native SwiftUI iOS app (AVPlayer, kinetic lyrics, offline AAC, XCTest)
├── core/
│   ├── common/            # Dispatchers, result helpers, shared utilities
│   ├── model/             # Immutable domain models (tracks, lyrics, playlists, stats)
│   ├── database/          # Room database, FTS4 instant search, DAOs & migrations
│   ├── datastore/         # Preferences + Android Keystore AES-256-GCM encrypted session store
│   ├── data/              # Repositories, local MediaStore scanner, downloader, ZIP/M3U backup
│   ├── player/            # AndroidX Media3 MediaSessionService, Audio FX, fade-out sleep timer
│   ├── designsystem/      # Color tokens, OLED ambient gradients, typography, tactile controls
│   ├── ui/                # Mini-player, Now Playing shell, draw-phase kinetic lyrics, sheets
│   └── stream/            # Catalog resolver, multi-source verified lyrics engine, SponsorBlock
├── feature/
│   ├── home/              # Personalized Home feed, quick picks, taste onboarding
│   ├── explore/           # Local FTS4 + online search, recent 5 searches, discovery
│   ├── library/           # Local files, favorites, playlists, offline downloads, local stats
│   └── settings/          # Appearance, playback, storage, LAN PC pairing, privacy & About
└── website/               # Static site & universal iOS source.json deployed at peakriff.prabath.top
```

## Tech Stack

- **Language & Async**: Kotlin 2.3, Coroutines & Flow, Kotlinx Serialization
- **Android**: Jetpack Compose (`compose-bom:2026.12.00`), Material 3 (`1.5.0`), AndroidX Media3 (`1.11.1`), Room (`2.8.5`), Hilt (`2.59.2`), Coil 3, OkHttp 5, Android Keystore (`AES-256-GCM`)
- **Desktop**: Compose Multiplatform (`1.10.3`), Skiko hardware-accelerated renderer, Lavaplayer (`2.2.7`), Java 21 `jpackage` native installers (`MSI`, `DMG`, `DEB`)
- **iOS**: Swift `5.9`, SwiftUI (`iOS 16+`), `AVFoundation` (`AVPlayer` hardware AAC/HLS decoding), `MediaPlayer` Lock Screen & AirPods controls, `XcodeGen`, `XCTest`

## Building from Source

### Prerequisites

- **JDK 21** (required for Gradle & Desktop `jpackage`)
- **Android SDK** (for `:app` builds — API 37 compileSdk, API 26 minSdk)
- Create a `local.properties` file in the project root (ignored by `.gitignore`):

```properties
sdk.dir=/path/to/Android/Sdk
```

### Common Gradle Commands

```bash
# Run Android & Desktop unit tests
./gradlew :app:testDebugUnitTest :desktop:test

# Build minified preview Android APK
./gradlew :app:assemblePreviewRelease

# Run Compose Desktop app directly
./gradlew :desktop:run

# Package native Windows MSI installer (with PeakRiff branded wizard)
./gradlew :desktop:packageMsi
```

> Never commit `local.properties`, keystores (`.jks`, `.keystore`), `.env` files, cookies, or exported session backups.

## Development & Code Review Transparency

PeakRiff was developed with assistance from **Gemini AI**, and the entire codebase — including architecture, UI/UX, playback stability, lyrics synchronization, security protocols, and release builds — was thoroughly reviewed, verified, and maintained by **Amila Prabath Kumara** ([prabath.top](https://www.prabath.top)).

## Privacy & Copyright Disclaimer

- **Privacy**: PeakRiff includes zero ads, zero analytics trackers, and zero developer backend servers. See the full [Privacy Policy](https://peakriff.prabath.top/privacy.html).
- **Disclaimer**: PeakRiff is an independent, open-source media player. It does not host, distribute, or own any copyrighted audio files, artwork, or lyrics. All local media and third-party content accessed through external providers remain the property of their respective copyright holders.

## License

PeakRiff is free software licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for details.

---

<p align="center">
  Crafted &amp; reviewed in Sri Lanka by <a href="https://www.prabath.top"><strong>Amila Prabath Kumara</strong></a>
</p>
