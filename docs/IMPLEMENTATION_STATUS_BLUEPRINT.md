# NovaCast IPTV — Implementation Blueprint & Current Status

**App Name:** NovaCast IPTV (`com.iptv.player`)  
**Current Version:** `0.1.0` (`versionCode = 1`)  
**APK Output:** `app/build/outputs/apk/debug/NovaCast-IPTV-v0.1.0-debug.apk`  
**Last Updated:** 2026-12-03  

---

## 1. Toolchain & Stack Summary

| Layer | Implementation |
|---|---|
| Language & Build | Kotlin `2.0.21`, AGP `8.7.3`, Gradle `8.11.1` (Kotlin DSL + Version Catalog), KSP `2.0.21-1.0.28` |
| Android SDK | `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`, JDK 17 |
| UI & Navigation | Jetpack Compose (BOM `2024.11.00`), Material 3, responsive `NavigationBar` (compact) / `NavigationRail` (tablet) |
| Dependency Injection | Hilt `2.52` + `hilt-navigation-compose` `1.2.0` |
| Networking | OkHttp `4.12.0` (`SafeRedirectInterceptor`, coroutine cancellation) |
| Serialization | Kotlinx Serialization JSON `1.7.3` (lenient/streaming decoding) |
| Persistence | Room `2.6.1` (schema v2 with `MIGRATION_1_2`) + DataStore Preferences `1.1.1` |
| Secrets | Android Keystore AES-256-GCM (`KeystoreSecretCipher` + `EncryptedCredentialStore`) |
| Playback | AndroidX Media3 `1.5.0` (`ExoPlayer`, HLS, DASH, OkHttpDataSource, PlayerView) |
| Images | Coil 3 (`3.0.4`, `coil-compose` + `coil-network-okhttp`) |
| Testing | JUnit 4, `kotlinx-coroutines-test`, OkHttp `MockWebServer` |

---

## 2. Implemented Module Architecture (17 Modules)

```text
android-iptv-player/
├── app/                      # Application entry, MainActivity shell, icons, network security config
├── core/
│   ├── common/               # AppError taxonomy, UrlValidator, LogRedactor
│   ├── designsystem/         # Dark-first OTT Material 3 theme, tokens, state & download cards
│   ├── network/              # SafeHttpClientFactory, SafeRedirectInterceptor, awaitCancellable()
│   ├── security/             # KeystoreSecretCipher (AES-256-GCM), EncryptedCredentialStore
│   ├── database/             # Room v2 IptvDatabase, entities, DAOs, mappers, repository impls
│   └── preferences/          # DataStorePreferencesRepository (non-secret app settings)
├── domain/
│   ├── model/                # Playlist, Category, Channel, Movie, Series, Episode, EPG, Download models
│   └── repository/           # Repository & CredentialStore interfaces, AppPreferences
├── data/
│   ├── m3u/                  # Streaming defensive M3uParser, M3uPlaylistImporter (URL & SAF)
│   ├── xtream/               # XtreamDtos, XtreamApiClient, XtreamPlaylistImporter
│   └── downloads/            # DownloadEligibilityPolicy, StorageManager, ProgressiveVodDownloader, DownloadCoordinator
├── playback/
│   └── media3/               # ExoPlayer factory, PlaybackErrorClassifier, Media3PlayerDialog
└── feature/
    ├── playlist/             # PlaylistViewModel, PlaylistScreen (M3U URL/SAF, Xtream, VOD auth)
    ├── catalogue/            # CatalogueViewModel, LiveTvRoute, MoviesRoute, SeriesRoute
    ├── downloads/            # DownloadsViewModel, DownloadsRoute (Queue, Offline Library, playback)
    └── settings/             # SettingsViewModel, SettingsDialog (seek interval, storage path, Wi-Fi)
```

---

## 3. What Has Been Implemented

### A. Core, Security & Persistence
- **URL & Log Safety (`:core:common`, `:core:network`):**
  - `UrlValidator` allows only `http`/`https` for network sources and rejects `file://`, `javascript:`, `content://`, etc.
  - `LogRedactor` masks userinfo and sensitive query keys (`password`, `token`, `auth`, `key`, etc.).
  - `SafeRedirectInterceptor` caps redirects (5), blocks unsafe redirect schemes, and strips `Authorization` and `Cookie` headers on cross-origin redirects (host or port change).
  - `network_security_config.xml` permits cleartext HTTP on Android 9+ after explicit user confirmation in the UI.
- **Encrypted Credentials (`:core:security`):**
  - `KeystoreSecretCipher` uses Android Keystore AES-256-GCM.
  - `EncryptedCredentialStore` stores `M3uUrl`, `M3uLocal`, and `Xtream` secrets in app-private files with path-traversal validation; Room stores only opaque `PlaylistCredentialReference` IDs.
- **Room Database (`:core:database`):**
  - Tables for `playlists`, `categories`, `channels`, `movies`, `series`, `episodes`, `epg_channels`, `epg_programs`, `favorites`, `watch_progress`, `playback_history`, and `download_items`.
  - Schema v2 with `MIGRATION_1_2` adding `allowVodDownloads` to `playlists`.
- **Preferences (`:core:preferences`):**
  - DataStore stores `theme`, `wifiOnlyDownloads`, `seekIncrementSeconds` (`10`, `30`, `60`), `downloadStorageLocation` (`APP_INTERNAL`, `APP_EXTERNAL`, `CUSTOM_SAF_FOLDER`), and `customDownloadTreeUri`.

### B. Playlist Onboarding & Provider Adapters
- **M3U/M3U8 (`:data:m3u`):**
  - Streaming line-by-line `M3uParser` with UTF-8 BOM handling, CRLF/LF support, quoted `#EXTINF` attributes, `#EXTGRP`, `url-tvg`/`x-tvg-url` extraction, duplicate ID deduplication, and limits (`maxBytes`, `maxLineLength`, `maxItems`, `maxParseDurationMs`).
  - `M3uPlaylistImporter` supports remote URL import, local `.m3u`/`.m3u8` import via Storage Access Framework (`OpenDocument`), and refresh that preserves the last known-good catalogue on failure.
- **Xtream Codes API (`:data:xtream`):**
  - `XtreamApiClient` constructs endpoints safely with `HttpUrl.Builder`, streams JSON via `decodeFromStream` (64 MB limit), and decodes lists leniently across both JSON arrays and JSON object maps (`fetchList`).
  - `XtreamPlaylistImporter` syncs Live, VOD, and Series categories/items, loads Series episodes on demand (`fetchSeriesEpisodes`), surfaces VOD warnings if a subset fails, and preserves last known-good data on refresh failure.
- **Playlist Manager UI (`:feature:playlist`):**
  - Tabbed Add Source dialog (M3U URL, Local File, Xtream), unencrypted HTTP warning confirmation dialog, refresh/delete actions (cleaning up stored credentials), and per-playlist **Authorize Offline VOD Downloads** confirmation.

### C. Catalogue & Media3 Full-Screen Player
- **Catalogue UI (`:feature:catalogue`):**
  - `LiveTvRoute`, `MoviesRoute`, and `SeriesRoute` with category filter chips, live search filtering, Coil artwork with fallback icons, favorite toggles, Movie Detail dialog, and Series Season/Episode picker.
  - Live TV never exposes download or recording controls.
- **Media3 Player (`:playback:media3`):**
  - `Media3PlayerDialog` uses `ExoPlayer` + `OkHttpDataSource` (and `DefaultDataSource` for authorized local offline `file://` / `content://` playback).
  - Enters `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, hides system bars, extends into display cutouts (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`), and defaults to `RESIZE_MODE_ZOOM` with a Fit/Fill/Zoom toggle.
  - **Gestures:** Horizontal drag seeks in steps of `seekIncrementSeconds` (10s / 30s / 60s); left-side vertical drag adjusts brightness; right-side vertical drag adjusts media volume.
  - Saves VOD `WatchProgress` on player close and classifies `PlaybackException` into actionable error messages with bounded retry (up to 3).

### D. Offline VOD Downloads & Settings
- **Eligibility & Storage (`:data:downloads`):**
  - `DownloadEligibilityPolicy` enforces VOD-only downloads (blocks Live TV, unauthorized playlists, DRM, provider-restricted items, unsafe URLs, insufficient device space, and Wi-Fi-only policy).
  - `StorageManager` checks actual available device space (no artificial quota cap) and supports App Internal, App External, and Custom SAF Folder (`OpenDocumentTree` + `DocumentFile` export).
- **Downloader & Queue (`ProgressiveVodDownloader`, `DownloadCoordinator`):**
  - Probes `HEAD` for `Accept-Ranges: bytes` on fresh files ≥ 4 MB and uses **3 parallel HTTP Range connections** (falling back to single-stream if unsupported), with `128 KB` read / `256 KB` buffered write and throttled Room updates (`1 MB` / `500 ms`).
  - **Sequential FIFO queue:** Multiple initiated downloads wait in `QUEUED` state and run one at a time.
  - **Auto-retry on failure:** Retries failed downloads after **5 seconds**, stopping as `FAILED` after **3 consecutive failures**.
  - **Slow-speed connection refresh:** If 5 MB takes > 5 seconds on a range-capable server, pauses briefly (`500 ms`) and resumes on a fresh HTTP Range connection.
- **Downloads & Settings UI (`:feature:downloads`, `:feature:settings`):**
  - `DownloadsRoute` displays storage used, Wi-Fi-only switch, download queue/library with Pause, Resume/Retry, Delete (removes file + DB record), and Play Offline.
  - `SettingsDialog` configures Seek Interval (`10s`, `30s`, `60s`), Download Storage Location, and Wi-Fi Only Downloads.

### E. Branding & Packaging
- Custom cropped launcher icons (`ic_launcher.png` / `ic_launcher_round.png`) across `mdpi`–`xxxhdpi`.
- App name set to **NovaCast IPTV** and APK output configured as `NovaCast-IPTV-v0.1.0-debug.apk`.

---

## 4. Test Coverage Implemented

| Module | Test Suite | Verified Scenarios |
|---|---|---|
| `:core:common` | `CoreCommonTests` | Credential/query URL redaction, safe scheme validation |
| `:domain:model` | `DownloadItemTest` | Progress fraction calculation and clamping |
| `:core:security` | `EncryptedCredentialStoreTest` | AES-GCM roundtrip, no plaintext on disk, delete, path-traversal rejection |
| `:core:database` | `EntityMappersTest` | Playlist & Movie entity/domain roundtrip |
| `:core:preferences` | `DataStorePreferencesRepositoryTest` | Preference defaults, bounds, updates |
| `:core:network` | `SafeHttpClientTest` | Cross-origin `Authorization` stripping, unsafe redirect blocking |
| `:data:m3u` | `M3uParserTest`, `M3uPlaylistImporterTest` | BOM/CRLF, quoted attrs, duplicates, limits, `MockWebServer` import/refresh |
| `:data:xtream` | `XtreamAdapterTest` | Mixed JSON types, `auth: 0`, HTTP 429, unsafe URL rejection |
| `:data:downloads` | `DownloadModuleTests` | Eligibility policy, Range resume, 3-connection parallel Range, >5s/5MB refresh, sequential queue + 3x retry |
| `:playback:media3` | `PlaybackErrorClassifierTest` | Network, codec, and DRM error classification |
| `:feature:playlist` | `PlaylistViewModelTest` | HTTP warning gate, invalid URL error, credential cleanup on delete |

---

## 5. Remaining Roadmap (Not Yet Implemented)

1. **EPG / XMLTV Guide:** Streaming XXE-safe XMLTV parser, channel-to-EPG mapping, UTC/local timezone normalization, Now/Next on Live TV, and TV Guide screen.
2. **Universal Search, Favorites & History UI:** Dedicated top-bar Search screen, Favorites view, and Continue Watching / Playback History screen (repositories/DAOs already exist).
3. **VOD Resume Prompt & Track Selection:** Prompting to resume from saved `WatchProgress` and in-player audio/subtitle track picker sheet.
4. **Media3 Adaptive Offline Downloads:** `Media3DownloadService` + `DownloadManager` + `DownloadIndex` for adaptive HLS/DASH VOD streams and background foreground-service notifications.
5. **Release Hardening & Optional P1/P2:** Parental controls, Google Play Billing entitlements (if enabled), Compose UI tests, physical-device compatibility matrix, and Play Store release checklist.
