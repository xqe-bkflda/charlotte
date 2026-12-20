<div align="center">

# Charlotte

**One nickname. 31 platforms plus 2,000+ sites worldwide — including the Chinese ones sherlock can't reach.**

> Runs fully on device — nothing uploaded or logged. Signature-gated platforms work too: the platform's own JS signs the request, we just read the result.

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84.svg)](https://developer.android.com/)
[![Stars](https://img.shields.io/github/stars/xqe-bkflda/charlotte?style=social)](https://github.com/xqe-bkflda/charlotte/stargazers)
[![Downloads](https://img.shields.io/github/downloads/xqe-bkflda/charlotte/total?style=flat-square)](https://github.com/xqe-bkflda/charlotte/releases)
[![Version](https://img.shields.io/badge/version-3.0.6--android-58a6ff.svg)](https://github.com/xqe-bkflda/charlotte/releases/latest)
[![Build](https://img.shields.io/badge/build-aapt2%20%2B%20javac%20%2B%20d8-orange.svg)](build.sh)
[![Dependencies](https://img.shields.io/badge/dependencies-0-brightgreen.svg)](build.sh)

[![⬇ Download APK](https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD-APK-3.0.6--android-58a6ff?style=for-the-badge)](https://github.com/xqe-bkflda/charlotte/releases/latest/download/charlotte-android-latest.apk)

[Product page](https://xqe-bkflda.github.io/charlotte/) ·
[Sample report](https://xqe-bkflda.github.io/charlotte/demo/report-demo.html) ·
[中文](README.md)

</div>

---

## ✨ Why Charlotte

`sherlock` / `maigret` are great, but their site tables are almost entirely Western — no Douyin, Weibo, Heybox or TapTap. Even if you add them, a static `GET` gets nothing: Douyin needs `a_bogus`, Heybox needs `hkey` plus an AES-GCM `_rnd`, Kuro needs Geetest `gcaptcha4`, Kuaishou needs `sig4` — and those signing algorithms live inside the platforms' own obfuscated JS or `.so`.

Charlotte doesn't compute the signatures. **It opens a real WebView, lets the platform page run to completion, lets the platform's own JS sign and issue the request — then just reads the DOM.** Platforms that defeat static requests return results anyway.

| | sherlock | Charlotte |
|---|---|---|
| Needs Python / pip / terminal | Yes | No — install the APK and tap |
| Chinese platforms (Douyin, Weibo, Douban, TapTap…) | Static requests all fail | Real WebView — results come back |
| Global sites | static GETs | sherlock 400+ / maigret 6000+ site tables (individually switchable) |
| Data upload | Up to how you use it | **Fully local** — nothing uploaded or logged |
| Build | Python | No Gradle: aapt + javac + d8 + apksigner |
| Dependencies | Several pip packages | Zero third-party dependencies |

> The niche has traffic: sherlock has 123k⭐, maigret 42k⭐. Charlotte isn't bigger — it just covers the part they skipped.

## 🔍 Features

- **Search 31 platforms at once** — 22 direct APIs + 9 real WebView scrapes, all identities on one screen
- **Web-wide scan** — two independently switchable site tables:
  - **Sherlock (400+)** — [source](https://github.com/sherlock-project/sherlock), ~478 sites built in
  - **Maigret (6000+)** — [source](https://github.com/soxoj/maigret), 1,437 sites filtered from 6k+ that can be auto-verified by username

  More sites mean more data; most overseas sites are unreachable from mainland China, and heuristic matching yields false positives. Results are for reference only.
- **Signature-gated platforms work** — Douyin / Weibo / Heybox / TapTap / Youku / Tencent Video / Kuro and more, signed by the platform's own JS
- **Permission on tap** — tapping search prompts you to grant the overlay permission and jumps to settings; the search resumes automatically once granted. A 1×1-pixel, `alpha=0.01` overlay hosts the WebView so scraping continues in the background
- **Custom sites** — add a name + URL template (`{username}` placeholder) in settings and they join the scan instantly
- **Choose export format** — pick HTML report / TXT text / JSON data on export, saved to `/sdcard/Download/`
- **Auto cache clear** — each search clears the previous run's cache automatically; no manual button needed
- **Local & dependency-free** — no Gradle, no AndroidX, no uploads, ~130 KB single APK

## 📸 Screenshots

<p align="center">
  <img src="docs/img/06-search-result.jpg" width="220" alt="Search page and results">
  <img src="docs/img/05-global-scan.jpg" width="220" alt="Web-wide scan results">
  <img src="docs/img/08-scan-platforms.jpg" width="220" alt="Per-platform scan progress">
</p>
<p align="center">
  <img src="docs/img/04-export-format.jpg" width="220" alt="Export format picker">
  <img src="docs/img/07-overlay-progress.jpg" width="220" alt="Overlay progress toast">
  <img src="docs/img/09-html-report-mobile.jpg" width="220" alt="HTML report on phone">
</p>
<p align="center">
  <img src="docs/img/10-html-report-desktop.png" width="680" alt="Exported HTML report (browser screenshot)"><br>
  <sub>Exported HTML report, browser screenshot · <a href="docs/demo/sherlock-xqe-bkflda-20261218-165612.html">view raw report</a></sub>
</p>

## 🧩 Supported platforms

Built-in platforms by group (`Registry.java` is authoritative; the list evolves). **W** marks WebView scraping; the rest are direct API. Plus two independently switchable global site tables (sherlock 400+ / maigret 6000+) and any custom sources.

| Group | Platforms |
|---|---|
| Short video / social | Douyin **W** · Bilibili · Douyu · AcFun · Weibo **W** · Douban **W** · Toutiao **W** · Skland **W** · Kuro **W** · TapTap **W** · Youku **W** · Tencent Video **W** · NetEase Dashen · Moyushe |
| Music | NetEase Cloud Music · QQ Music · Kugou · Migu |
| Forums / communities | Tieba · miHoYo · Juejin · Heybox **W** |
| Developer | GitHub · Gitee |

> Kuaishou (`sig4`), Xiaohongshu (`x-s`/`x-t`) and Qishui Music (`X-Argus`) signing mechanisms are fully reverse-engineered in [`docs/FINDINGS.md`](docs/FINDINGS.md), but the recipes aren't wired into the app yet — so they don't work today.

## 📦 Install

Grab the APK from [Releases](https://github.com/xqe-bkflda/charlotte/releases):

**[⬇ Download latest APK](https://github.com/xqe-bkflda/charlotte/releases/latest/download/charlotte-android-latest.apk)**

```
Version 3.0.7-android (versionCode 307)
Minimum Android 7.0 (API 24)
Package com.sherlock.android
APK is about 130 KB
```

On first launch you'll be asked to accept the [disclaimer](DISCLAIMER.md). Tapping search prompts you to grant the overlay permission and jumps to settings; return after granting and the search starts automatically. With the permission granted, scraping can continue silently in the background.

## 🚀 Usage

1. Install, open, type a nickname and hit search.
2. The first time, you'll be prompted to grant the overlay permission and taken to settings; return after enabling it and the search starts automatically.
3. Direct platforms run in parallel; web platforms queue through WebView; results gather on one screen. Each search clears the previous run's cache.
4. Tap "Export results", then choose HTML / TXT / JSON in the dialog.

Settings → manage custom sources lets you add sites; `{username}` is the placeholder. Detection follows sherlock's idea: a 404 or "user does not exist"-style wording means "no"; a 2xx with a long enough body means "yes".

## 🏗 Architecture

```
charlotte/
├── AndroidManifest.xml        # permissions, components
├── src/com/sherlock/android/
│   ├── Registry.java          # platform registry; isolates init failures
│   ├── Platform.java          # platform interface
│   ├── WebExtract.java        # WebView scraping: BOOT/CALL scripts, real anchors
│   ├── Probes.java            # sherlock-style homepage probe rules
│   ├── Export.java            # export: HTML / TXT / JSON
│   ├── MaigretEngine.java     # sherlock / maigret concurrent dual-table scanning
│   ├── CustomSites.java       # user-defined sources
│   └── platform/*.java        # per-platform implementations
├── assets/sites.json.gz       # global sites (converted from sherlock data.json)
├── DISCLAIMER.md              # full disclaimer
├── res/                       # UI resources
└── build.sh                   # aapt2 → javac → d8 → zipalign → apksigner
```

**Two fetch paths.** Direct platforms (Bilibili, GitHub, Tieba…) have clean public APIs — one HTTP request, parallelizable. Web platforms each get a three-part recipe:

```java
PAGE  // URL to load
BOOT  // bootstrap script injected repeatedly until the page itself says "ready"
CALL  // script that actually retrieves the result
```

`BOOT` waits for a **real anchor**, not a duration: Youku waits for the "Users" tab class to become `tab-li_K6Ygg selected-key_1GXhq`; Heybox waits for at least two `Lv.N` rows. Hardcoded `sleep(5)` breaks on pages whose cold start is 10 seconds slower than a warm one.

**Background fetching.** A WebView with no visible window gets throttled (`getBoundingClientRect()` returns all zeros, the SPA won't render). Background scraping uses a 1×1-pixel, `alpha=0.01` `TYPE_APPLICATION_OVERLAY` window: an ordinary visible window to the system, invisible to the user.

**Build chain.** No Gradle: `aapt2` compiles and links resources → `javac` compiles → `d8` makes dex → `zipalign` aligns → `apksigner` signs. Resources are compiled with `aapt2` (API 35); Debian's older `aapt` / `aapt2` can't read the newer resource table, so the script prefers the SDK build-tools version. Tools are found on PATH first, then the SDK — no hardcoded x86 paths.

## 🔨 Build from source

```bash
# requires JDK 17, Android SDK (platform 34+ and build-tools 34+)
export ANDROID_HOME=/path/to/android-sdk
export KS=keys/app.bin KSPASS=your_password KSALIAS=appkey
./build.sh charlotte.apk
```

`KS` is the JKS/BKS keystore, `KSPASS` the store/key password, `KSALIAS` the alias (default `appkey`). Passwords never go into the script.

CI lives in `.github/workflows/release.yml`: pushing `main` builds and verifies; pushing a `v*` tag builds and attaches the APK to a Release. Signing prefers GitHub Secrets (`KS_B64` / `KSPASS` / `KSALIAS`); without them it falls back to a throwaway debug key — **the repository contains no real signing key**. See "Repository metadata" below and the workflow comments.

## 🤝 Contributing

All contributions welcome:

- **Bugs / feature requests** — use the [issue templates](https://github.com/xqe-bkflda/charlotte/issues/new/choose); for a broken platform include the platform name and a reproducible nickname (a test account is fine).
- **New platform recipes** — add an implementation under `src/com/sherlock/android/platform/` and register it in `Registry.java`; see `WebExtract.java` and existing platforms for the three-part pattern. Write the reverse-engineering notes into `docs/FINDINGS.md`.
- **Docs / translation** — edit the READMEs (keep both languages in sync) or the `docs/index.html` landing page.
- **Global site data** — update `assets/sites.json.gz` (converted from sherlock's `data.json`).

Flow: fork → branch → make sure `./build.sh` produces an APK locally → open a PR. CI builds on each push. Keep both READMEs in sync; call out any changes under `src/` explicitly.

## ⚠️ Disclaimer

This tool only retrieves **publicly visible** account information. It does not access non-public data, upload data or collect search history — every request originates on your device. Use it only to look up **your own accounts**, **explicitly authorized subjects**, or other lawful purposes. Harassment, stalking, doxxing and privacy invasion are strictly out of scope; you bear all consequences of how you use it.

Results are returned by the platforms themselves; accuracy is not guaranteed. Platform APIs and page structures change at any time, so some sources breaking is normal. The web-wide scan uses username-based heuristics, has a high false-positive rate, and most overseas sites are unreachable from mainland China. This project is not affiliated with any searched platform; all names and trademarks belong to their respective owners.

**Full terms: [DISCLAIMER.md](DISCLAIMER.md).**

## ☕ Sponsor

If Charlotte helped you, feel free to buy the author a coffee. The QR code is also in the app under "Settings → Sponsor".

<img src="assets/sponsor-qr.png" width="220" alt="Sponsor QR code">

> This code was generated by [Taocrypt/wxcode-studio](https://github.com/Taocrypt/wxcode-studio).

## 🙏 Acknowledgements

- [sherlock-project/sherlock](https://github.com/sherlock-project/sherlock) — source of site data and detection ideas
- [soxoj/maigret](https://github.com/soxoj/maigret) — source of the earlier site table

## 📄 License

[MIT](LICENSE)

---

<details>
<summary>🏷 Repository metadata (maintainers: set in GitHub repo settings, not in source)</summary>

- **Description**: `One nickname, 31 platforms at once — including the Chinese ones sherlock can't reach. Android APK, fully local, zero dependencies.`
- **Topics**: `android` `java` `osint` `username-search` `sherlock` `social-media` `privacy` `webview` `no-gradle` `chinese-platforms` `account-lookup`
- **Homepage**: `https://xqe-bkflda.github.io/charlotte/`

</details>
