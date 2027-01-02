<div align="center">
  <img src="branding/telescreen-logo.svg" width="112" alt="TeleScreen logo">

  <h1>TeleScreen</h1>

  <p>
    <strong>YouTube-style streaming player for videos stored in your own Telegram chats and channels.</strong><br>
    Built for <strong>Android TV</strong> and <strong>Android phones</strong> in a single APK.
  </p>

  <p>
    <a href="https://github.com/putuwahyu29/awd-telescreen-android/actions/workflows/android-ci.yml"><img src="https://github.com/putuwahyu29/awd-telescreen-android/actions/workflows/android-ci.yml/badge.svg" alt="Android CI"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square" alt="MIT License"></a>
    <img src="https://img.shields.io/badge/Version-1.0.0-0ea5e9?style=flat-square" alt="Version 1.0.0">
    <img src="https://img.shields.io/badge/API-26%2B-3ddc84?style=flat-square&logo=android&logoColor=white" alt="Android API 26+">
    <img src="https://img.shields.io/badge/Kotlin-2.2.10-7f52ff?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.2.10">
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  </p>

  <p>
    <strong>English</strong> · <a href="README.id.md">Bahasa Indonesia</a>
  </p>
</div>

---

**TeleScreen** turns your own Telegram channels, groups, and chats into a clean, YouTube-like video library with instant streaming — no waiting for full downloads before playback starts. Pick a source first, then browse only that source's videos with search, continue watching, watch later, favorites, history, and an up-next queue.

One universal APK (`com.awd.telescreen`) supports **Android TV**, **tablets**, and **Android phones** (ARM 64-bit and 32-bit) running **Android 8.0 (API 26)** or newer.

> [!IMPORTANT]
> TeleScreen is an **unofficial, third-party app** and is **not affiliated with Telegram**. It connects directly to your own Telegram account using your own `api_id` and `api_hash`. No credentials are bundled, and there are no server recommendations, view counts, or likes because Telegram does not provide that data to this app.

## Screenshots

<table align="center">
  <tr>
    <td align="center"><img src="docs/screenshots/home.webp" width="190" alt="Home screen with source filters"><br><sub>Home &amp; Source Filters</sub></td>
    <td align="center"><img src="docs/screenshots/library.webp" width="190" alt="Library with favorites, watch later, and history"><br><sub>Library</sub></td>
    <td align="center"><img src="docs/screenshots/downloads.webp" width="190" alt="Offline downloads manager"><br><sub>Downloads &amp; Offline</sub></td>
    <td align="center"><img src="docs/screenshots/settings.webp" width="190" alt="Settings for language, theme, playback, and cache"><br><sub>Settings &amp; Cache</sub></td>
  </tr>
</table>

<sub>Chat names and avatars in the home screenshot are intentionally blurred for privacy.</sub>

## Features

### Core Experience
- **Source-first home** — filter by *Channels*, *Groups*, *Chats*, or *Favorites*, pick one source, and view only its videos. Videos from different chats are never mixed together by default.
- **Flexible sign-in** — QR code login (ideal for Android TV) or phone number + verification code + two-step verification (2FA).
- **Bring your own API credentials** — uses your own `api_id` / `api_hash` stored locally on-device (`api_hash` encrypted with AES-GCM via Android Keystore).
- **Instant offset streaming** — streams directly through TDLib so playback starts before the download finishes; seeking far ahead redirects the download window. Buffering and downloaded-percentage indicators are built in.
- **Global & in-chat search** — search videos across all chats or inside a single source, with sorting and filtering (streaming only, minimum resolution, unwatched).

### Video Player
- **Up-next queue & autoplay** — automatic next-video playback with previous/next controls and remote media button support.
- **Full playback controls** — ±10-second seek, playback speed, audio/subtitle track selection (remembered per video), external `.srt` subtitle files, fit/zoom/stretch aspect ratio, and sleep timer (15 / 30 / 45 / 60 min / end of video).
- **Phone-first conveniences** — picture-in-picture (PiP), touch lock, brightness/volume swipe gestures, double-tap seek, and fullscreen landscape playback.
- **Storage safety** — low-storage warning before streaming or downloading large videos.

### Library & Additional Media
- **Organized collections** — separate Favorites, Watch Later, Watch History, Continue Watching (saved positions, auto-marked watched past 90%), and Favorite Chats.
- **PIN-protected hidden chats** — hidden chats are excluded from the home list, search, library, and continue watching until unlocked.
- **Photos & audio** — fullscreen zoomable photo viewer and simple built-in audio player.
- **Quick actions** — save/forward to Saved Messages, copy message links, and open fully downloaded files in an external player.

### Downloads, Network & Account
- **Offline download manager** — track progress, cancel, retry, and delete downloaded videos.
- **Automatic cache limit** — configurable cache cap with automatic cleanup plus manual clearing.
- **Proxy support** — add, toggle, and remove MTProto and SOCKS5 proxies.
- **Account insights** — profile summary, active Telegram sessions, and simple watch statistics.

### Adaptive UI & Personalization
- **One APK, every screen** — wide navigation rail, overscan margin, and D-pad focus on Android TV; bottom navigation and single-column feed on portrait phones; compact rail and multi-column grid on tablets and landscape phones.
- **Themes & languages** — dark / light / system themes on phones (cinematic dark on TV), adjustable poster size, data-saver mode, and **English / Bahasa Indonesia** UI.

## Feature Comparison

Based on publicly documented features of similar apps — TeleTV (`glongzh`), TGTV/TelegramVideoTV (`aravindbuilds`), Tellygram (`bling0390`), and TMPlayer (`dracu-lah`) — as of December 2026. (`✓` = supported, `—` = absent/undocumented, `partial` = limited.)

| Feature | TeleScreen | TeleTV | TGTV | Tellygram | TMPlayer |
|---|:---:|:---:|:---:|:---:|:---:|
| TV + Phone in one APK | ✓ | TV | TV | TV | ✓ |
| QR login | ✓ | ✓ | ✓ | ✓ | ✓ |
| Phone + 2FA login | ✓ | partial | ✓ | partial | ✓ |
| User-owned `api_id`/`api_hash` | ✓ | ✓ | partial | — | partial |
| Offset seek streaming | ✓ | ✓ | ✓ | ✓ | ✓ |
| Continue watching | ✓ | ✓ | ✓ | ✓ | ✓ |
| Queue + autoplay next | ✓ | — | — | — | partial |
| Fullscreen photo viewer | ✓ | ✓ | — | ✓ | partial |
| Audio player | ✓ | — | — | — | partial |
| Favorites + watchlist + history | ✓ | partial | — | partial | partial |
| Hidden chats + app PIN | ✓ | — | — | — | — |
| Video sort & filters | ✓ | — | — | partial | partial |
| Global + in-chat search | ✓ | partial | — | partial | ✓ |
| Offline downloads manager | ✓ | — | — | — | partial |
| Automatic cache limit | ✓ | — | — | — | partial |
| External `.srt` subtitles | ✓ | — | — | — | — |
| Track selection + persistence | ✓ | partial | — | partial | ✓ |
| Sleep timer | ✓ | — | — | — | — |
| PiP + gestures + touch lock (phone) | ✓ | — | — | — | partial |
| MTProto / SOCKS5 proxy | ✓ | — | — | — | — |
| Active sessions + watch stats | ✓ | — | — | — | — |
| Light/dark theme + poster size | ✓ | — | — | partial | ✓ |
| Data-saver (alternate quality) | ✓ | — | — | — | — |
| Indonesian & English UI | ✓ | — | — | — | partial |

## Requirements

- **OS:** Android 8.0 (API 26) or newer (required by TDLib).
- **Architecture:** `arm64-v8a` or `armeabi-v7a` (phones, tablets, and Android TV boxes).
- **APK size:** ~48.2 MB (46.0 MiB), mostly bundled TDLib native libraries.
- **Account:** An active Telegram account plus your own free `api_id` and `api_hash`.

## Installation

Download `TeleScreen-v1.0.0.apk` from [GitHub Releases](https://github.com/putuwahyu29/awd-telescreen-android/releases/latest) (along with its `.sha256` checksum if you want to verify integrity).

### Android Phone / Tablet
1. Open the downloaded APK file.
2. Allow *Install unknown apps* for your browser or file manager if prompted.
3. Tap **Install**.

### Android TV
Choose whichever method fits your setup:
- **USB flash drive:** copy the APK to a drive, open it with your TV's file manager, allow unknown sources, and install.
- **Transfer app:** use *Send files to TV* or *Downloader*.
- **ADB:**
  ```bash
  adb connect <tv-ip>:5555
  adb install TeleScreen-v1.0.0.apk
  ```

After installation, TeleScreen appears in the Android TV leanback row with its own banner and in the phone app drawer.

> [!NOTE]
> Because the APK is distributed directly from GitHub rather than Google Play, Android may prompt for unknown-source installation permission and Play Protect may show a warning.

## Quick Start

### 1. Create your Telegram `api_id` and `api_hash` (once)
1. Open [my.telegram.org](https://my.telegram.org) in a browser.
2. Sign in with your Telegram phone number (the login code arrives in Telegram).
3. Select **API development tools**.
4. Enter an *App title* (e.g. `TeleScreen`) and *Short name* (e.g. `telescreen`), choose a platform, and create the app.
5. Copy your numeric **App api_id** and 32-character **App api_hash**. Never share your `api_hash`.

### 2. Sign in & stream
1. Open TeleScreen, enter your `api_id` and `api_hash`, and tap **Save & continue**.
2. Sign in using either method:
   - **QR code (best on TV):** in Telegram on your phone go to *Settings → Devices → Link Desktop Device* and scan the TV screen.
   - **Phone number:** enter your number in international format (e.g. `+6281234567890`), the verification code, and your 2FA password if enabled.
3. On **Home**, filter by *Channels / Groups / Chats / Favorites*, pick a source, and tap any video to start streaming.

## Security & Privacy

- **Local-only credentials:** your `api_id`, `api_hash`, and TDLib session never leave your device except to talk directly to Telegram (or a proxy you configure).
- **Encrypted secret storage:** `api_hash` is encrypted using AES-GCM backed by Android Keystore, and both `awd_telescreen_prefs.xml` and `tdlib/` are excluded from Android cloud backups and device transfers.
- **Zero tracking:** no analytics, no ads, no third-party telemetry, and `usesCleartextTraffic="false"`.
- **Hidden chats:** excluded from lists, search, library, and continue watching until unlocked with your app PIN. *(Note: the app PIN currently uses single-pass salted SHA-256 and is intended as a casual privacy barrier rather than hardened cryptographic protection.)*

See [SECURITY.md](SECURITY.md) to report vulnerabilities privately.

## Honest Limitations

- **Device codecs:** playback relies on your device's hardware/software decoders. Formats like certain HEVC 10-bit profiles, AV1 on older devices, or DTS audio may fail to play — download the file completely and try an external player.
- **Files without `supports_streaming`:** large video documents may store metadata (`moov` atom) at the end of the file, resulting in slower initial buffering and seeking.
- **Storage cache:** streamed and downloaded videos occupy device storage until the configured cache limit triggers cleanup or you clear cache manually (*Settings → Cache*).
- **Single download window:** TDLib downloads one contiguous range per file, so repeated far seeks on a slow connection can take a moment to reposition.
- **Protected chats:** Telegram's content-protection restrictions may block forwarding to Saved Messages or generating message links.
- **First login** requires an internet connection (and your phone Telegram app if signing in via QR).

## Tech Stack & Project Structure

| Layer | Technology |
|---|---|
| Language | Kotlin 2.2.10 |
| UI | Jetpack Compose, Material 3 |
| Media Playback | AndroidX Media3 / ExoPlayer 1.11.2 |
| Telegram Client | TDLib via `io.github.tdlib-android:core` 0.1.7 |
| QR Generation | ZXing Core 3.5.4 |
| Packaging | `minSdk 26`, `targetSdk/compileSdk 36`, 16 KB aligned `.so` |

```text
app/src/main/java/com/awd/telescreen/
├── MainActivity.kt          # Entry point, TV detection, PiP hook, edge-to-edge
├── data/                    # Models, Prefs (Keystore AES-GCM), CredentialsGate, LoginFlow
├── player/                  # TdDataSource (TDLib offset-streaming DataSource for Media3)
├── td/                      # TdManager (TDLib lifecycle, auth, chats, downloads, proxies)
├── ui/                      # Compose screens, responsive layout, themes, EN/ID strings
└── util/                    # Formatting and stream-window helpers
```

## Build & Test

Prerequisites: **JDK 17** and **Android SDK 36**.

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest --no-daemon

# Run Android Lint
./gradlew :app:lintDebug --no-daemon

# Build debug APK
./gradlew :app:assembleDebug --no-daemon

# Build release APK (falls back to debug signing if env vars are absent)
./gradlew :app:assembleRelease --no-daemon
```

Signed release builds (used by GitHub Actions on `v*` tags) require these environment variables/secrets:
- `ANDROID_KEYSTORE_PATH` (or `ANDROID_KEYSTORE_BASE64` in CI)
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The streaming logic, UI, and application architecture are original to this project; similar open-source apps were studied for patterns only, with no GPL-licensed code copied.

## Roadmap

- [ ] Multi-account Telegram support
- [ ] Chromecast support
- [ ] Online subtitles (OpenSubtitles — requires user API key)
- [ ] Scheduled / Wi-Fi-only downloads and completion notifications
- [ ] Separate profiles / kids mode

## Contributing & License

Contributions, bug reports, and feature ideas are welcome!
- [CONTRIBUTING.md](CONTRIBUTING.md) — guidelines & PR checklist
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — community standards (Contributor Covenant v2.1)
- [SECURITY.md](SECURITY.md) — private vulnerability reporting
- [CHANGELOG.md](CHANGELOG.md) — release history
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) — open-source attributions

Released under the [MIT License](LICENSE) · Copyright © 2026 Agus Wahyu Dupayana ([@putuwahyu29](https://github.com/putuwahyu29)).
