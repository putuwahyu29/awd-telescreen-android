# Changelog

All notable changes to TeleScreen are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and versions follow [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-30

First public release of TeleScreen (`com.awd.telescreen`), a YouTube-style
streaming app for videos stored in your own Telegram chats and channels,
for Android TV and Android phones in a single APK.

### Fixed
- Phone-number sign-in no longer fails after the QR tab was shown:
  QR is only requested when its tab is selected (phone tab is the
  default on phones, QR on TV), and switching back to phone sign-in
  safely restarts the pre-login TDLib client and queues the number.

### Added
- Source-first home: filter Channels / Groups / Chats / Favorites and
  pick one source before its videos are shown,
  above a channel & chat list.
- QR and phone-number login with two-step verification; your own
  `api_id`/`api_hash`, with the api_hash encrypted via Android Keystore.
- Offset streaming through TDLib with seek redirection, buffering and
  downloaded-percentage indicators.
- Full player: up-next queue with autoplay, ±10 second seek, playback
  speed, audio/subtitle tracks, external `.srt` subtitles, aspect ratio,
  sleep timer, media remote buttons; picture-in-picture, touch lock, and
  gestures on phones.
- Favorites, watch later, watch history, continue watching, favorite
  chats, and PIN-protected hidden chats.
- Global and in-chat video search, sorting, and filters.
- Photo viewer and audio player tabs.
- Offline download manager, configurable cache limit, MTProto/SOCKS5
  proxy, active-session list, and watch statistics.
- Responsive layout: TV rail with overscan margin and D-pad focus, phone
  portrait bottom navigation, landscape/tablet multi-column grid.
- Dark/light/system themes, adjustable poster size, data-saver mode,
  Indonesian and English.
