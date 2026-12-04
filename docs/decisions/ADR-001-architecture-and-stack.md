# ADR-001: Architecture and Technology Stack

**Date:** 2026-12-02  
**Status:** Accepted (Milestone A baseline)

## Context

We are building a native Android IPTV player supporting M3U/M3U8 and Xtream Codes API sources, Live TV, Movies/VOD, Series, XMLTV EPG, and offline downloads for eligible VOD content.

## Decisions

1. **SDK & Toolchain**
   - `minSdk = 24` (Android 7.0 — modern Keystore AES-GCM, Media3 video playback, and clean scoped-storage foundations).
   - `compileSdk = 35` and `targetSdk = 35` (Android 15).
   - JDK 17, Gradle 8.11.1, Kotlin 2.0.21, Android Gradle Plugin 8.7.3.

2. **UI & Navigation**
   - Jetpack Compose with Material 3 (`material3-adaptive` / `WindowWidthSizeClass` responsive navigation).
   - Dark-first OTT theme with deep charcoal surfaces (`#0E1117`, `#161B22`) and a distinct electric cyan/teal accent (`#00D4AA`), plus full light-theme support.
   - Bottom `NavigationBar` on compact screens; `NavigationRail` on medium/expanded screens (tablets).

3. **Dependency Injection**
   - **Hilt** (`dagger.hilt.android`) for compile-time DI across feature, data, playback, and core modules.

4. **Serialization & Networking**
   - **Kotlinx Serialization** (`kotlinx-serialization-json`) for JSON decoding (Xtream API, metadata) with `ignoreUnknownKeys = true` and `coerceInputValues = true` for defensive provider parsing.
   - **OkHttp** for HTTP calls with strict timeouts, response-size limits, safe URL validation, and credential redaction.

5. **Persistence & Secrets**
   - **Room** for structured catalogue, EPG, history, favorites, and download metadata.
   - **DataStore (Preferences)** for non-secret user preferences.
   - **Android Keystore (AES-256-GCM)** implemented directly in `:core:security` (avoiding deprecated `androidx.security:security-crypto` `EncryptedSharedPreferences`). Room stores only opaque credential reference IDs.

6. **Playback & Offline Downloads**
   - **AndroidX Media3** (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-exoplayer-dash`, `media3-ui`) for playback and adaptive offline downloads (`DownloadService`, `DownloadManager`, `DownloadIndex`).
   - Controlled streaming OkHttp downloader for eligible progressive VOD files with safe HTTP Range validation and `.part` atomic finalization.
   - `DownloadEligibilityPolicy` in `:domain` enforces rights/eligibility checks before any download is queued.

7. **Module Structure**
   - `:app` — Application entry point, Hilt setup, top-level navigation shell.
   - `:core:common` — Dispatchers, `Result`/`AppError` types, URL & log redaction helpers.
   - `:core:designsystem` — Theme, color/typography/spacing tokens, OTT components, download badges.
   - `:domain:model` — Provider-independent domain models and download policy types.
   - Additional modules (`:core:network`, `:core:database`, `:core:security`, `:core:storage`, `:data:*`, `:playback:*`, `:feature:*`) will be added incrementally per milestone.

## Consequences

- Clean separation between Compose UI, domain logic, provider adapters, and Media3/storage details.
- Easy to test domain models, parsers, and policies on the JVM without Android framework dependencies.
- Ready for a future Android TV UI module without rewriting `:domain`, `:data`, or `:playback`.
