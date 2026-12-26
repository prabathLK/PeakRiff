/**
 * PeakRiff Website & Release Configuration
 *
 * Update `githubOwner`, `githubRepo`, `version`, or `siteUrl` in one place.
 * Once the public repository at github.com/prabathLK/PeakRiff publishes releases,
 * the page automatically hydrates exact version tags, asset sizes, and release dates
 * from the GitHub Releases API while keeping these clean direct URLs as defaults.
 */
window.PEAKRIFF_CONFIG = {
  appName: "PeakRiff",
  version: "1.0.4",
  releaseDate: "2026-12-26",
  githubOwner: "prabathLK",
  githubRepo: "PeakRiff",
  portfolioUrl: "https://www.prabath.top",
  siteUrl: "https://peakriff.prabath.top",
  supportEmail: "support@prabath.top",

  get repoUrl() {
    return `https://github.com/${this.githubOwner}/${this.githubRepo}`;
  },
  get releasesUrl() {
    return `${this.repoUrl}/releases`;
  },
  get sourceJsonUrl() {
    return `${this.siteUrl}/source.json`;
  },

  downloads: {
    android: {
      id: "android",
      label: "Android",
      requirement: "Android 8.0 – 17",
      fileName: "PeakRiff-android.apk",
      url: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-android.apk",
      sizeFallback: "4.4 MB",
      format: "APK",
      status: "available",
    },
    windows: {
      id: "windows",
      label: "Windows",
      requirement: "Windows 10 / 11 (64-bit)",
      fileName: "PeakRiff-windows.msi",
      url: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-windows.msi",
      portableUrl: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-windows-portable.zip",
      sizeFallback: "137 MB",
      format: "MSI Installer",
      status: "available",
    },
    ios: {
      id: "ios",
      label: "iOS",
      requirement: "iOS 16 – 26 (Unsigned IPA)",
      fileName: "PeakRiff-ios-unsigned.ipa",
      url: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-ios-unsigned.ipa",
      sizeFallback: "IPA",
      format: "Unsigned IPA",
      status: "sideload",
    },
    macos: {
      id: "macos",
      label: "macOS",
      requirement: "macOS 13+ (Apple Silicon & Intel)",
      fileName: "PeakRiff-macos.dmg",
      url: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-macos.dmg",
      sizeFallback: "DMG",
      format: "DMG",
      status: "desktop",
    },
    linux: {
      id: "linux",
      label: "Linux",
      requirement: "Ubuntu / Debian / Arch (x64)",
      fileName: "PeakRiff-linux.deb",
      url: "https://github.com/prabathLK/PeakRiff/releases/latest/download/PeakRiff-linux.deb",
      sizeFallback: "DEB",
      format: "DEB Package",
      status: "desktop",
    },
  },
};
