(() => {
  const cfg = window.PEAKRIFF_CONFIG;
  if (!cfg) return;

  // ---- 1. Hydrate Centralized Config Links ----
  function bindConfig() {
    document.querySelectorAll('[data-bind="repoUrl"]').forEach((el) => {
      el.setAttribute("href", cfg.repoUrl);
    });
    document.querySelectorAll('[data-bind="releasesUrl"]').forEach((el) => {
      el.setAttribute("href", cfg.releasesUrl);
    });
    document.querySelectorAll('[data-bind="versionTag"]').forEach((el) => {
      el.textContent = `v${cfg.version}`;
    });

    const dlMap = {
      android: cfg.downloads.android.url,
      windows: cfg.downloads.windows.url,
      windowsPortable: cfg.downloads.windows.portableUrl,
      ios: cfg.downloads.ios.url,
      macos: cfg.downloads.macos.url,
      linux: cfg.downloads.linux.url,
    };
    document.querySelectorAll("[data-dl]").forEach((el) => {
      const key = el.getAttribute("data-dl");
      if (key && dlMap[key]) {
        el.setAttribute("href", dlMap[key]);
      }
    });

    const repoDisplay = document.getElementById("repoUrlDisplay");
    if (repoDisplay) repoDisplay.textContent = cfg.sourceJsonUrl;

    const encodedSource = encodeURIComponent(cfg.sourceJsonUrl);
    const sidestoreLink = document.getElementById("sidestoreDeepLink");
    if (sidestoreLink) sidestoreLink.setAttribute("href", `sidestore://source?url=${encodedSource}`);
    const altstoreLink = document.getElementById("altstoreDeepLink");
    if (altstoreLink) altstoreLink.setAttribute("href", `altstore://source?url=${encodedSource}`);
  }

  // ---- 2. Detect Visitor OS & Highlight Relevant Platform ----
  function detectPlatform() {
    const ua = navigator.userAgent || "";
    const platform = (navigator.userAgentData && navigator.userAgentData.platform) || navigator.platform || "";
    const combined = `${ua} ${platform}`.toLowerCase();
    if (/iphone|ipad|ipod/.test(combined) || (/mac/.test(combined) && navigator.maxTouchPoints > 1)) {
      return "ios";
    }
    if (/android/.test(combined)) return "android";
    if (/win/.test(combined)) return "windows";
    if (/mac/.test(combined)) return "macos";
    if (/linux/.test(combined)) return "linux";
    return "android";
  }

  function applyDetectedPlatform(os) {
    const heroBtn = document.getElementById("heroPrimaryCta");
    const heroLabel = document.getElementById("heroPrimaryLabel");
    if (heroBtn && heroLabel) {
      if (os === "android") {
        heroLabel.textContent = "Download for Android";
        heroBtn.setAttribute("href", cfg.downloads.android.url);
      } else if (os === "windows") {
        heroLabel.textContent = "Download for Windows";
        heroBtn.setAttribute("href", cfg.downloads.windows.url);
      } else if (os === "ios") {
        heroLabel.textContent = "Install on iOS";
        heroBtn.setAttribute("href", "#guide");
      } else if (os === "macos") {
        heroLabel.textContent = "Download for macOS";
        heroBtn.setAttribute("href", cfg.downloads.macos.url);
      } else if (os === "linux") {
        heroLabel.textContent = "Download for Linux";
        heroBtn.setAttribute("href", cfg.downloads.linux.url);
      }
    }

    const cardKey = os === "macos" || os === "linux" ? "desktop-other" : os;
    const card = document.querySelector(`[data-platform-card="${cardKey}"]`);
    if (card) card.classList.add("is-detected");
  }

  // ---- 3. Auto-Hydrate Live GitHub Release Metadata (once public) ----
  async function hydrateLatestGitHubRelease() {
    try {
      const res = await fetch(
        `https://api.github.com/repos/${cfg.githubOwner}/${cfg.githubRepo}/releases/latest`,
        { headers: { Accept: "application/vnd.github+json" } }
      );
      if (!res.ok) return;
      const data = await res.json();
      if (data.tag_name) {
        const cleanTag = data.tag_name.startsWith("v") ? data.tag_name : `v${data.tag_name}`;
        document.querySelectorAll('[data-bind="versionTag"]').forEach((el) => {
          el.textContent = cleanTag;
        });
      }
      if (!Array.isArray(data.assets)) return;

      const formatMb = (bytes) => `${(bytes / (1024 * 1024)).toFixed(bytes < 20 * 1024 * 1024 ? 1 : 0)} MB`;
      const matchers = [
        { key: "android", ext: ".apk", prefix: "APK", labelReady: "Download APK", guide: "android" },
        { key: "windows", ext: ".msi", prefix: "MSI", labelReady: "Download MSI", guide: "windows" },
        { key: "windowsPortable", ext: "-portable.zip", prefix: null, labelReady: "Portable ZIP", guide: "windows" },
        { key: "ios", ext: ".ipa", prefix: "IPA", labelReady: "Download IPA", guide: "ios" },
        { key: "macos", ext: ".dmg", prefix: "DMG", labelReady: "macOS DMG", guide: "other" },
        { key: "linux", ext: ".deb", prefix: "DEB", labelReady: "Linux DEB", guide: "other" },
      ];
      const availableKeys = new Set();
      const desktopSizes = [];
      for (const m of matchers) {
        const asset = data.assets.find((a) => a.name && a.name.toLowerCase().endsWith(m.ext));
        if (asset && asset.browser_download_url) {
          availableKeys.add(m.key);
          document.querySelectorAll(`[data-dl="${m.key}"]`).forEach((el) => {
            el.setAttribute("href", asset.browser_download_url);
            el.removeAttribute("data-pending");
            if (m.key === "ios") {
              el.textContent = el.classList.contains("pill-primary") ? "Download IPA" : "Direct .ipa File";
            }
          });
          if (m.prefix && asset.size) {
            const formatted = formatMb(asset.size);
            if (m.key === "macos" || m.key === "linux") {
              desktopSizes.push(`${m.prefix} · ${formatted}`);
            } else {
              const badge = document.querySelector(`[data-size="${m.key}"]`);
              if (badge) badge.textContent = `${m.prefix} · ${formatted}`;
            }
          }
        } else {
          // Zero-404 guard: never leave a dead release download link clickable
          document.querySelectorAll(`[data-dl="${m.key}"]`).forEach((el) => {
            el.setAttribute("href", cfg.releasesUrl);
            el.setAttribute("target", "_blank");
            el.setAttribute("rel", "noopener");
            el.setAttribute("data-pending", m.key);
          });
          const badge = document.querySelector(`[data-size="${m.key}"]`);
          if (badge && m.prefix) {
            badge.textContent = `${m.prefix} · Coming Soon`;
          }
        }
      }
      if (desktopSizes.length) {
        const otherBadge = document.querySelector('[data-platform-card="desktop-other"] .chip-badge');
        if (otherBadge) otherBadge.textContent = desktopSizes.join(" / ");
      }
      // If visitor's detected OS package isn't uploaded yet, route hero CTA cleanly to #downloads
      const heroBtn = document.getElementById("heroPrimaryCta");
      const detectedOs = detectPlatform();
      if (heroBtn && detectedOs !== "ios" && !availableKeys.has(detectedOs)) {
        heroBtn.setAttribute("href", "#downloads");
      }
    } catch {
      // Silently fall back to static config while repository is private or offline
    }
  }

  // ---- 4. Install Guide Tabs & Jump Buttons ----
  function activateGuideTab(tabName) {
    document.querySelectorAll(".guide-tab").forEach((btn) => {
      const active = btn.getAttribute("data-tab") === tabName;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-selected", active ? "true" : "false");
    });
    document.querySelectorAll(".guide-panel").forEach((panel) => {
      const active = panel.getAttribute("data-panel") === tabName;
      panel.classList.toggle("is-active", active);
    });
  }

  function setupTabs() {
    document.querySelectorAll(".guide-tab").forEach((btn) => {
      btn.addEventListener("click", () => {
        const name = btn.getAttribute("data-tab");
        if (name) activateGuideTab(name);
      });
    });
    document.querySelectorAll("[data-jump-guide]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const name = btn.getAttribute("data-jump-guide");
        if (name) activateGuideTab(name);
        const guideEl = document.getElementById("guide");
        if (guideEl) guideEl.scrollIntoView({ behavior: "smooth", block: "start" });
      });
    });
  }

  // ---- 5. Copy Repo URL + Toast ----
  let toastTimer = null;
  function showToast(msg) {
    const toast = document.getElementById("copyToast");
    if (!toast) return;
    toast.textContent = msg;
    toast.classList.add("is-visible");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove("is-visible"), 2200);
  }

  async function copyRepoUrl() {
    try {
      await navigator.clipboard.writeText(cfg.sourceJsonUrl);
      showToast("iOS repository URL copied");
    } catch {
      const temp = document.createElement("textarea");
      temp.value = cfg.sourceJsonUrl;
      temp.style.position = "fixed";
      temp.style.opacity = "0";
      document.body.appendChild(temp);
      temp.select();
      document.execCommand("copy");
      temp.remove();
      showToast("iOS repository URL copied");
    }
  }

  function setupCopyButtons() {
    ["copyRepoBtn", "copyRepoCardBtn"].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.addEventListener("click", copyRepoUrl);
    });
  }

  // ---- 6. Mobile Menu Drawer & Scroll Active Nav ----
  function setupNavigation() {
    const menuBtn = document.getElementById("mobileMenuBtn");
    const drawer = document.getElementById("mobileDrawer");
    if (menuBtn && drawer) {
      menuBtn.addEventListener("click", () => {
        const open = drawer.classList.toggle("is-open");
        menuBtn.setAttribute("aria-expanded", open ? "true" : "false");
      });
      drawer.querySelectorAll("a").forEach((a) => {
        a.addEventListener("click", () => {
          drawer.classList.remove("is-open");
          menuBtn.setAttribute("aria-expanded", "false");
        });
      });
    }

    const sections = ["top", "downloads", "guide", "features", "faq"]
      .map((id) => document.getElementById(id))
      .filter(Boolean);
    const navLinks = Array.from(document.querySelectorAll(".nav-link[data-nav]"));
    if (sections.length && navLinks.length && "IntersectionObserver" in window) {
      const observer = new IntersectionObserver(
        (entries) => {
          for (const entry of entries) {
            if (!entry.isIntersecting) continue;
            const id = entry.target.id;
            navLinks.forEach((link) => {
              link.classList.toggle("is-active", link.getAttribute("data-nav") === id);
            });
          }
        },
        { rootMargin: "-30% 0px -55% 0px" }
      );
      sections.forEach((sec) => observer.observe(sec));
    }
  }

  // ---- 7. Live 60fps Word-Synced Kinetic Lyrics Preview ----
  function setupLyricsPreview() {
    const stage = document.getElementById("lyricsPreviewStage");
    const progressEl = document.getElementById("showcaseProgressFill");
    const toggleBtn = document.getElementById("previewPlayToggle");
    const toggleIcon = document.getElementById("previewPlayIcon");
    if (!stage) return;

    const demoLines = [
      { start: 0, end: 2700, words: ["Late", "night", "signal", "cutting", "through", "the", "rain"] },
      { start: 2700, end: 5600, words: ["Every", "line", "stays", "locked", "right", "on", "the", "beat"] },
      { start: 5600, end: 8500, words: ["Pure", "black", "glass", "and", "zero", "noise", "between"] },
      { start: 8500, end: 11400, words: ["Your", "music,", "offline,", "ready", "when", "you", "play"] },
    ];
    const loopMs = 11800;

    // Build DOM once (zero per-frame layout thrash)
    const lineEls = demoLines.map((line) => {
      const row = document.createElement("div");
      row.className = "lyric-line";
      const wordEls = line.words.map((w) => {
        const span = document.createElement("span");
        span.className = "lyric-word";
        span.textContent = w;
        row.appendChild(span);
        return span;
      });
      stage.appendChild(row);
      return { row, wordEls, line };
    });

    const reducedMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    let isPlaying = !reducedMotion;
    let elapsedMs = 800;
    let lastTs = performance.now();
    let lastActiveIdx = -1;

    function updateToggleUi() {
      if (!toggleBtn || !toggleIcon) return;
      toggleBtn.classList.toggle("is-paused", !isPlaying);
      toggleBtn.setAttribute("aria-label", isPlaying ? "Pause lyrics preview" : "Play lyrics preview");
      toggleIcon.innerHTML = isPlaying
        ? '<rect x="6" y="5" width="4" height="14" rx="1.2"/><rect x="14" y="5" width="4" height="14" rx="1.2"/>'
        : '<path d="M8 5.14v13.72a1 1 0 0 0 1.52.85l11.02-6.86a1 1 0 0 0 0-1.7L9.52 4.29A1 1 0 0 0 8 5.14Z"/>';
    }

    function render(now) {
      const dt = Math.min(64, Math.max(0, now - lastTs));
      lastTs = now;
      if (isPlaying) {
        elapsedMs = (elapsedMs + dt) % loopMs;
      }

      const activeIdx = demoLines.findIndex((l) => elapsedMs >= l.start && elapsedMs < l.end);
      const resolvedActive = activeIdx >= 0 ? activeIdx : demoLines.length - 1;

      if (resolvedActive !== lastActiveIdx) {
        lastActiveIdx = resolvedActive;
        lineEls.forEach(({ row, wordEls }, idx) => {
          row.classList.remove("is-past", "is-active", "is-next-1", "is-next-2", "is-next-3");
          if (idx < resolvedActive) {
            row.classList.add("is-past");
          } else if (idx === resolvedActive) {
            row.classList.add("is-active");
          } else {
            const dist = Math.min(3, idx - resolvedActive);
            row.classList.add(`is-next-${dist}`);
          }
          if (idx !== resolvedActive) {
            wordEls.forEach((span) => {
              span.style.setProperty("--p", idx < resolvedActive ? "100%" : "0%");
              span.style.setProperty("--lift", "0px");
              span.style.setProperty("--glow", "0");
            });
          }
        });
      }

      const active = lineEls[resolvedActive];
      if (active) {
        const lineDur = Math.max(1, active.line.end - active.line.start);
        const wordStep = lineDur / active.wordEls.length;
        active.wordEls.forEach((span, i) => {
          const wStart = active.line.start + i * wordStep;
          const p = Math.max(0, Math.min(1, (elapsedMs - wStart) / wordStep));
          const bell = p > 0.001 && p < 0.999 ? Math.sin(p * Math.PI) : 0;
          const lift = -(p * 0.9 + bell * 1.3);
          const glow = p <= 0.01 ? 0 : p >= 0.99 ? 0.22 : 0.22 * p + 0.32 * bell;
          span.style.setProperty("--p", `${(p * 100).toFixed(1)}%`);
          span.style.setProperty("--lift", `${lift.toFixed(2)}px`);
          span.style.setProperty("--glow", glow.toFixed(2));
        });
      }

      if (progressEl) {
        progressEl.style.width = `${((elapsedMs / loopMs) * 100).toFixed(2)}%`;
      }

      requestAnimationFrame(render);
    }

    if (toggleBtn) {
      toggleBtn.addEventListener("click", () => {
        isPlaying = !isPlaying;
        lastTs = performance.now();
        updateToggleUi();
      });
    }

    updateToggleUi();
    requestAnimationFrame(render);
  }

  bindConfig();
  applyDetectedPlatform(detectPlatform());
  setupTabs();
  setupCopyButtons();
  setupNavigation();
  setupLyricsPreview();
  hydrateLatestGitHubRelease();
})();
