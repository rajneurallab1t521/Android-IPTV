# Android IPTV Player — Antigravity Development Blueprint

**Document version:** 1.0  
**Date:** 2 December 2026  
**Target:** Android phones and tablets (Android TV-ready architecture, TV UI later)  
**Development environment:** Google Antigravity + Android Studio  
**Product model:** IPTV player only — users provide their own authorized playlists and service credentials  
**Playlist inputs:** M3U/M3U8 and Xtream Codes API only  
**Additional capability:** Download eligible VOD streams for offline playback and, where supported, save/export completed files to a user-selected device location

---

## 1. Product definition

Build a polished native Android IPTV player with a premium OTT-style interface. Users connect their own content using only:

1. **M3U/M3U8** — remote playlist URL or locally imported `.m3u` / `.m3u8` file.
2. **Xtream Codes API** — server/base URL, username and password.

The app provides Live TV, Movies/VOD, Series, EPG/TV Guide, search, favorites, watch history, playback and a managed offline-download experience.

The app is a media player, not an IPTV service. It must not provide, sell, bundle, scrape, proxy, redistribute or promote channels or copyrighted media. Users must have the rights and provider permission to access and download content. Download functionality must not bypass DRM, access controls, provider restrictions, geo-restrictions or subscription rules.

### 1.1 Product goals

- Premium, intuitive Android phone and tablet experience.
- Reliable M3U parsing and Xtream account connection.
- Live TV, Movies/VOD and Series browsing.
- EPG when supplied by the playlist/provider or a configured XMLTV source.
- Fast search, favorites, history and resume playback.
- Stable playback with clear diagnostics.
- Secure credential handling.
- Download queue, pause/resume, progress, storage management and offline playback for eligible VOD.
- Optional export of completed, permitted downloads to a user-selected folder or public Downloads location.
- Free tier and optional premium features through Google Play Billing.
- Modular architecture that can later support Android TV without rewriting core domain/data/playback logic.

### 1.2 Version 1 non-goals

- iOS, web, desktop or Smart TV app.
- Supplying IPTV channels, subscriptions or content.
- Recording live television or time-shifting live streams.
- Downloading live channels or continuously recording streams.
- DRM circumvention, stream ripping, decryption or bypassing provider restrictions.
- VPN, proxy or geo-restriction bypass.
- Public playlist directory or playlist sharing.
- Provider billing/resale.
- Universal support for every codec, container, protocol or DRM system.
- Broad filesystem access using `MANAGE_EXTERNAL_STORAGE`.
- Cloud account system unless a later approved requirement demonstrates a need.

---

## 2. Product decisions and scope

| Area | Version 1 decision |
|---|---|
| Playlist inputs | M3U/M3U8 and Xtream Codes API only |
| M3U sources | Remote URL and local file import |
| Xtream input | Server URL, username, password |
| Content sections | Live TV, Movies, Series |
| EPG | XMLTV URL from metadata/provider and/or user-configured URL |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | Feature modules + MVVM/UDF + repository/use-case boundaries |
| Playback | AndroidX Media3 ExoPlayer |
| Offline downloads | Media3 DownloadService + DownloadManager + DownloadIndex for supported adaptive media; controlled downloader for eligible progressive files |
| Persistence | Room |
| Secrets | Android Keystore-backed encrypted storage; consider AndroidX Security Crypto status before choosing a library |
| Background work | Media3 DownloadService for media downloads; WorkManager for non-media refresh/scheduled maintenance |
| Networking | OkHttp + Kotlin Coroutines; Retrofit/Ktor may be used behind a repository abstraction |
| Images | Coil |
| Payments | Google Play Billing Library |
| Tests | JUnit, MockWebServer, Compose UI tests, instrumented tests |
| CI | GitHub Actions/GitLab CI with Android SDK |
| Design | Figma + Compose design system |
| Minimum Android | Choose after dependency/device review; baseline API 23 is a reasonable initial evaluation point for Media3 video playback |

### 2.1 Meaning of “M3U and Xtream only”

- M3U8 is treated as an M3U playlist variant, not a third provider type.
- XMLTV is an EPG data format, not a playlist/provider login type.
- Stream delivery protocols are determined by each media URL and tested playback engine capability.
- Do not claim universal “all formats” support.

### 2.2 Download product decision

The download feature is for **eligible on-demand content**, primarily Movies and Series episodes. It is not a live-TV recording feature.

A download is permitted only when:
- The user is authorized to access the content.
- The provider/content owner permits offline downloading.
- The stream is technically downloadable using a supported, lawful method.
- No DRM, token policy, contractual restriction or access control is bypassed.

If permission cannot be established, hide or disable the Download action and explain that offline download is unavailable for this item. Do not infer permission solely because a URL is visible in a playlist.

---

## 3. Market and product benchmarking

Use these products as research references, not as designs to copy:

- **TiviMate:** Android TV-oriented IPTV organization and guide workflows.
- **Sparkle TV:** live TV/EPG navigation and Android ecosystem interaction.
- **IPTV Smarters:** familiar M3U/Xtream onboarding and Live/VOD/Series organization.
- **OTT Navigator:** advanced catalogue and player configuration patterns.

Before design sign-off, conduct a fresh Google Play review of current US storefront versions. Record current features, pricing, screenshots, ratings, privacy disclosures, update dates and Android TV support in `docs/competitor-review.md`. Do not assume older feature or price information remains current.

### Product positioning

Aim for:
- Premium OTT visual quality with fast IPTV workflows.
- A clean, easy-to-understand download/offline library.
- Strong playback diagnostics and transparent format limitations.
- Phone/tablet-first navigation, with domain and playback layers ready for a later TV interface.

---

## 4. Recommended Android technology stack

| Layer | Recommendation | Notes |
|---|---|---|
| Language | Kotlin | Primary Android language |
| UI | Jetpack Compose + Material 3 | Responsive phone/tablet layouts |
| Architecture | MVVM + unidirectional data flow | StateFlow, immutable UI state |
| Dependency injection | Hilt or Koin | Choose one; document decision |
| Playback | AndroidX Media3 ExoPlayer | Primary playback engine |
| Adaptive offline | Media3 DownloadService / DownloadManager | HLS/DASH/SmoothStreaming where supported and permitted |
| Progressive downloads | Controlled OkHttp downloader or Media3 progressive download path | Resume only when server supports byte ranges |
| Networking | OkHttp; Retrofit or Ktor | Timeouts, cancellation, safe URL handling |
| Persistence | Room | Catalogue, EPG, history, download metadata |
| Preferences | DataStore | Non-secret app preferences |
| Secrets | Android Keystore-backed encryption | Store provider credentials securely |
| Images | Coil | Bounded image caching |
| Background tasks | Media3 DownloadService + WorkManager | Separate media downloads from maintenance work |
| Billing | Google Play Billing Library | Verify purchases and entitlements |
| Serialization | Kotlinx Serialization or Moshi | Choose one |
| Tests | JUnit, MockK, MockWebServer, Compose UI tests | Unit/integration/UI |
| Build | Gradle Kotlin DSL | Version catalog |
| CI | GitHub Actions or GitLab CI | Build, lint, test, bundle |
| Crash diagnostics | Privacy-minimal crash reporting | Redact all provider data and URLs |

### 4.1 Android project environment

Antigravity can help plan, edit and review code. Android Studio and the Android SDK are required for Gradle builds, emulator/device testing, signing and Play release preparation. A Windows development machine can run the Android toolchain; unlike native iOS builds, a Mac is not required.

Use a current stable Android Studio, JDK, Gradle, Android Gradle Plugin and Kotlin combination. Pin versions in the version catalog and update deliberately.

### 4.2 Playback-engine policy

1. Start with AndroidX Media3 ExoPlayer.
2. Build a real-device playback compatibility matrix using lawfully obtained sample streams and local test assets.
3. Validate container, codec, audio, subtitle, HLS/DASH, network and device-specific behavior.
4. Add another engine only after a documented compatibility spike, license review, security review and Play policy review.
5. Do not choose the engine based only on file extension.
6. Present a clear unsupported-stream message when no supported engine can play an item.
7. DRM playback is only in scope for a legitimate provider integration with the required licensing and license-server workflow. Never bypass DRM.

---

## 5. Functional requirements

Priority:
- **P0:** required for first usable release.
- **P1:** important follow-up.
- **P2:** optional enhancement.

### 5.1 Onboarding and playlist management — P0

Screens:
- Splash/launch.
- Welcome/getting started.
- Add playlist source.
- Add M3U URL.
- Import local M3U file.
- Add Xtream account.
- Connection/loading progress.
- Connection result/error details.
- Playlist manager.

M3U URL flow:
1. User enters a display name and URL.
2. Validate URL syntax and scheme; prefer HTTPS. If HTTP is supported, show a clear warning and require confirmation.
3. Fetch with OkHttp using timeouts, cancellation and response-size limits.
4. Validate status, content type where useful and body structure.
5. Parse safely and show catalogue summary before saving.
6. Store credential-bearing source URLs in encrypted secret storage.
7. Persist playlist metadata and parsed catalogue.
8. Allow refresh, rename, disable and delete.

Local M3U flow:
1. Use Android Storage Access Framework (`ACTION_OPEN_DOCUMENT`).
2. Accept `.m3u` and `.m3u8` text files.
3. Enforce file-size and parser limits.
4. Parse off the main thread.
5. Copy into app-private storage only if required; explain import behavior.
6. Never execute playlist directives or content.

Xtream flow:
- Playlist display name.
- Server/base URL.
- Username.
- Password.
- Validate URL and credentials using a safe API request.
- Fetch account/server information where available.
- Fetch Live categories/channels, VOD categories/items, Series categories/items and EPG data as supported.
- Handle provider-specific response variations defensively.
- Never log credentials or credential-bearing URLs.

Playlist manager:
- Add, edit, refresh and remove.
- Show last successful refresh.
- Status: Connected, Refreshing, Needs attention, Unavailable.
- Multiple playlists.
- User-defined ordering and default playlist.
- Test connection.
- Do not claim expiry unless provider response establishes it.

### 5.2 M3U parser — P0

Support:
- `#EXTM3U` header and attributes.
- `#EXTINF` duration and display name.
- `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `tvg-language`, `tvg-country`.
- `#EXTGRP` where encountered.
- Common metadata attributes and quoted values containing spaces.
- Stream URL on the following non-comment line.
- UTF-8 and BOM; defensively handle common encodings where practical.
- CRLF and LF line endings.
- Blank lines and comments.
- Missing/malformed optional attributes.
- Duplicate channels and duplicate IDs.
- Large playlists with incremental/background parsing.

Parser safety:
- Treat playlist content as untrusted.
- Never execute directives.
- Enforce maximum download size, line length, item count and parse duration.
- Reject dangerous schemes such as `javascript:` and `file:` for network playback.
- Allow only schemes explicitly supported and tested.
- Do not fetch every stream during playlist import.
- Keep parsing and database writes off the main thread.
- Retain original source only when necessary and with bounded storage.

### 5.3 Xtream integration — P0

Implement a provider adapter around Xtream-compatible API patterns. Provider behavior can vary, so isolate endpoint assumptions in one module and test against mock responses.

Typical capabilities to evaluate:
- Authentication/account information.
- Live categories and streams.
- VOD categories and streams.
- Series categories and series.
- Season/episode details.
- EPG/short EPG.
- XMLTV URL discovery where supplied.
- Catch-up metadata where provider-supported (do not add recording in MVP).

Requirements:
- Build URLs safely using `HttpUrl`/`Uri.Builder` or equivalent.
- Do not concatenate untrusted strings into URLs.
- Do not hard-code one provider hostname or endpoint variant.
- Add timeouts, cancellation and bounded retries.
- Avoid retrying authentication failures indefinitely.
- Decode JSON defensively.
- Handle empty categories, invalid IDs, unexpected types and partial results.
- Store credentials in encrypted storage.
- Redact passwords and tokens from logs, crash reports, analytics and support exports.
- Respect provider rate limits and terms.
- No credential brute forcing or automated password guessing.

### 5.4 Live TV — P0

- Browse by playlist and group/category.
- All channels.
- Favorites and recently watched.
- Search channels.
- Channel logo with fallback.
- Optional now/next EPG.
- Previous/next channel.
- Channel list while playback continues where supported.
- Landscape player and portrait browsing.
- Loading, buffering, reconnecting and error states.
- Channel number only if reliable source data exists.
- No Download or Record action for live streams in MVP.

### 5.5 Movies / VOD — P0

- Categories and all movies.
- Poster grid/list.
- Search and sort.
- Movie detail.
- Provider-supplied plot, year, genre, duration and artwork.
- Play/resume.
- Favorites and recently watched.
- Playback progress.
- Audio/subtitle selection where available.
- Download action only when item is eligible under the download policy.

### 5.6 Series — P0

- Series categories and listing.
- Series detail.
- Seasons and episodes.
- Episode title/artwork where supplied.
- Play/resume.
- Continue watching.
- Next episode prompt/autoplay setting.
- Favorites and search.
- Progress tracking.
- Per-episode download action when eligible.
- Optional season download queue as P1.

### 5.7 EPG / TV guide — P0 basic, P1 advanced

Data sources:
- XMLTV URL in M3U header metadata, if present.
- XMLTV URL supplied by Xtream/provider response, if available.
- Optional user-entered XMLTV URL.

Features:
- Now/Next.
- Current program details.
- Program description and schedule.
- Channel-to-EPG mapping.
- Manual mapping if automatic matching fails.
- Timezone normalization.
- Refresh status and configurable refresh interval.
- EPG cache and retention.

Advanced P1:
- Timeline grid.
- Multi-day schedule.
- Program search.
- Reminders.

Implementation:
- Parse XMLTV incrementally/streamingly where possible.
- Support gzip only if tested and needed.
- Match by `tvg-id` / XMLTV channel ID first; normalized name fallback.
- Store UTC timestamps and render local time.
- Handle daylight-saving transitions.
- Enforce download-size and XML parser safety limits.
- Disable external XML entity resolution.
- Do not block channel browsing during EPG refresh.

### 5.8 Universal search — P0

Search:
- Live channels.
- Movies.
- Series.
- Categories.

Requirements:
- Debounced input.
- Case-insensitive matching.
- Efficient local index for large catalogues.
- Recent searches optional.
- Loading/no-results/error states.
- Respect parental restrictions.

### 5.9 Favorites and history — P0

- Favorite channels, movies and series.
- Recently watched.
- Continue watching for VOD/episodes.
- Clear history and remove individual entries.
- Persist progress at sensible intervals and on playback exit.
- Do not claim precise live-TV resume if stream is not seekable.

### 5.10 Media player — P0

Core controls:
- Play/pause.
- Seek for seekable VOD.
- Full-screen.
- Aspect ratio/fit options.
- Audio track selection.
- Subtitle selection.
- Playback speed for supported VOD.
- System picture-in-picture where supported.
- System audio focus and headset/Bluetooth handling.
- Stream title and program details.
- Playback error/retry.
- Resume prompt for VOD.
- Optional external playback/cast integration only after separate scope and policy review.

Reliability:
- Observe Media3 player state and errors.
- Handle stalls, failed playback, network changes and app lifecycle.
- Bounded retry/backoff.
- Distinguish authentication, unavailable stream, unsupported format, network failure and provider error.
- Avoid infinite reconnect loops.
- Release player/listeners correctly.
- Test background/foreground and audio-focus behavior.
- Accessibility semantics, TalkBack and font scaling.

---

## 6. Offline download and local storage — P0/P1

### 6.1 Download feature scope

P0:
- Download eligible Movies and individual Series episodes.
- Download queue with queued/downloading/paused/completed/failed states.
- Progress percentage and downloaded/total bytes when known.
- Pause, resume, cancel and delete.
- Wi-Fi-only preference.
- Storage availability check and low-space handling.
- Offline library screen.
- Play completed downloads without network.
- Recover queue state after process death/reboot where supported.
- Clear error messages and retry controls.

P1:
- Download quality/track selection for adaptive media.
- Download entire season.
- Per-playlist download limits.
- Expiry/availability refresh if provider exposes valid metadata.
- Export completed files to user-selected folder.
- Storage usage dashboard and automatic cleanup rules.

### 6.2 Supported download types

The app must distinguish two download pathways.

**A. Adaptive streaming (HLS/DASH/SmoothStreaming):**
- Use AndroidX Media3 offline download APIs where the specific stream and selected tracks are supported.
- Use `DownloadService`, `DownloadManager`, `DownloadIndex`, `DownloadRequest` and a persistent media cache.
- Use `DownloadHelper` when track/quality selection is needed.
- Keep the media in the app-managed offline library for playback through Media3.
- Do not assume every `.m3u8` URL is an offline-downloadable HLS VOD asset. A live HLS playlist is not a VOD download.
- Confirm the playlist is finite/on-demand and provider terms permit offline use.
- DRM-protected offline downloads require a legitimate offline-license workflow and provider authorization. DRM bypass is prohibited.

**B. Progressive file streams (for example, a direct MP4 file):**
- Use a controlled downloader with streaming I/O; do not load the entire file into memory.
- Use HTTP Range requests only when the server supports them and validators/ETags are handled safely.
- Write to a temporary `.part` file, verify completion/length where possible, then atomically finalize.
- If the server does not support safe resume, restart from the beginning after interruption.
- Validate content type, size limits and final file signature where practical.
- Never treat an arbitrary URL extension as proof of format or permission.

Do not attempt to download:
- Live TV channels or live HLS playlists.
- Content whose provider forbids offline copies.
- DRM-protected content without the authorized offline-license implementation.
- Streams requiring circumvention of access controls, token rules or other restrictions.
- Content where permission/eligibility is unknown; show “Download unavailable”.

### 6.3 Download eligibility policy

Create a `DownloadEligibilityPolicy` service. It must return:
- `ELIGIBLE`
- `NOT_ON_DEMAND`
- `PROVIDER_RESTRICTED`
- `DRM_UNSUPPORTED`
- `FORMAT_UNSUPPORTED`
- `PERMISSION_UNKNOWN`
- `INSUFFICIENT_STORAGE`
- `NETWORK_POLICY_BLOCKED`

Eligibility must be based on verified product/provider capability or explicit user/provider authorization, not assumptions. Keep the decision and reason auditable in local diagnostics without recording secrets.

### 6.4 Download architecture

Suggested components:
- `DownloadCoordinator`: public application-level API.
- `DownloadEligibilityPolicy`: validates eligibility.
- `Media3DownloadService`: background adaptive download service.
- `Media3DownloadManagerProvider`: singleton manager configuration.
- `ProgressiveDownloadWorker` or dedicated downloader: direct-file downloads only, using bounded streaming I/O.
- `DownloadRepository`: domain-facing interface.
- `RoomDownloadIndex`: app metadata linking content, playlist and local media.
- Media3 `DownloadIndex`: authoritative state for Media3 managed downloads.
- `OfflineMediaResolver`: resolves a completed offline item to a playable MediaItem/data source.
- `StorageManager`: free-space checks, quotas, cleanup and file deletion.
- `ExportManager`: optional copy/export to a user-selected destination using Storage Access Framework.

Do not create two competing sources of truth for the same Media3 download state. Mirror only the app-specific metadata needed for UI and relationships.

### 6.5 Download lifecycle

1. User taps Download on an eligible VOD item.
2. App evaluates eligibility and confirms the destination/storage policy.
3. Show estimated size if reliable; otherwise say size is unknown.
4. User chooses quality/tracks if supported.
5. User confirms download.
6. Persist app metadata and enqueue download.
7. Download service handles background work and notifications according to Android foreground-service and notification requirements for the target OS.
8. Update progress in the UI.
9. Handle pause/resume/cancel/retry.
10. Verify completion and finalize metadata.
11. Show item in Downloads/Offline Library.
12. Playback resolves to the local offline source.
13. Delete removes media bytes and metadata consistently.

### 6.6 Storage destination strategy

Use two clearly separated storage choices:

**Option 1 — App-managed offline storage (recommended default):**
- Store downloaded media in app-specific external files or internal app storage.
- No broad storage permission required.
- Files are private to the app and normally removed when the app is uninstalled.
- Provide storage usage and delete controls.
- Use a configurable quota and low-space safeguards.

**Option 2 — User-visible export (optional P1):**
- Let the user explicitly select a folder with Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE`) or save an individual file with `ACTION_CREATE_DOCUMENT`.
- Persist URI permission only when the platform grants it.
- Copy/export only content that the provider permits the user to retain/export.
- Explain that exported copies may remain after app uninstall.
- Do not request `MANAGE_EXTERNAL_STORAGE` for this feature.
- For a public Downloads entry, use MediaStore/Downloads where appropriate and supported by the selected file type and Android version.

Do not promise that every adaptive HLS download can be exported as one MP4. Media3 offline HLS downloads may consist of multiple segments and a manifest/cache representation. Exporting to a single file requires a separate lawful remux/transcode workflow and is not part of MVP.

### 6.7 Download UX

Screens:
- Download action on eligible VOD detail/episode.
- Download options sheet.
- Download queue.
- Download details/progress.
- Offline Library.
- Storage management.
- Download settings.

UI states:
- Not downloaded.
- Queued.
- Waiting for Wi-Fi.
- Downloading.
- Paused.
- Completed.
- Failed.
- Expired/unavailable (only if reliably established).
- Removed.

Actions:
- Pause/resume.
- Cancel.
- Retry.
- Delete.
- Play offline.
- Export (P1, eligible files only).

### 6.8 Download settings

- Wi-Fi only (default configurable).
- Maximum concurrent downloads (start with 1–2; test device/network impact).
- Maximum offline storage quota.
- Ask before using mobile data.
- Low-storage warning threshold.
- Auto-delete watched downloads (off by default; user opt-in).
- Keep downloads until manually deleted (default).
- Export destination (P1).
- Clear completed/failed items.
- Never silently delete user downloads without an explicit setting and clear disclosure.

### 6.9 Download security and integrity

- Never log full media URLs, query tokens, usernames or passwords.
- Keep credential-bearing URLs out of notifications and exported metadata.
- Use HTTPS where provider supports it; warn for HTTP.
- Enforce redirect and host policy; do not forward credentials to a different host after redirects.
- Validate response status, content type, expected length and byte limits.
- Prevent path traversal in filenames; generate safe filenames.
- Avoid collisions using stable IDs and sanitized titles.
- Use temporary files and atomic finalization for progressive downloads.
- Clean orphaned temporary files after crashes.
- Ensure delete removes cache/media bytes as well as DB records.
- Treat playlist, metadata and provider responses as untrusted.
- Do not download arbitrary metadata URLs.
- No DRM bypass or decryption.
- No hidden/background downloads without user initiation and transparent status.

---

## 7. UX and visual design specification

### 7.1 Design direction

- Dark-first premium OTT interface with system/light theme support.
- Deep charcoal backgrounds rather than pure black everywhere.
- One distinctive accent color.
- Clear hierarchy and generous spacing.
- Rounded cards and subtle depth.
- High-quality poster and channel-logo presentation.
- Restrained transitions and animations.
- Consistent iconography.
- Material 3 components adapted to a media product.
- Responsive phone and tablet layouts.
- Download states visible but not intrusive.

Do not reproduce competitor screenshots, logos, icons or proprietary layouts.

### 7.2 Main navigation

Recommended bottom navigation:
1. Home
2. Live TV
3. Movies
4. Series
5. Downloads

Place Search as a top-level app-bar action. Place Settings and Playlist Manager in the profile/settings area. On tablets, use NavigationRail or adaptive navigation. Keep a route for Settings accessible from Home/app bar.

### 7.3 Screen inventory

| ID | Screen | Priority |
|---|---|---|
| UX-01 | Splash/launch | P0 |
| UX-02 | Welcome/onboarding | P0 |
| UX-03 | Add source selection | P0 |
| UX-04 | Add M3U URL | P0 |
| UX-05 | Import local M3U | P0 |
| UX-06 | Add Xtream credentials | P0 |
| UX-07 | Connecting/progress | P0 |
| UX-08 | Connection result | P0 |
| UX-09 | Playlist manager | P0 |
| UX-10 | Home dashboard | P0 |
| UX-11 | Live TV categories | P0 |
| UX-12 | Live channel list | P0 |
| UX-13 | Live player | P0 |
| UX-14 | EPG Now/Next | P0 |
| UX-15 | EPG details | P0 |
| UX-16 | Movies catalogue | P0 |
| UX-17 | Movie details | P0 |
| UX-18 | VOD player | P0 |
| UX-19 | Series catalogue | P0 |
| UX-20 | Series details | P0 |
| UX-21 | Season/episode list | P0 |
| UX-22 | Search | P0 |
| UX-23 | Favorites | P0 |
| UX-24 | Continue watching/history | P0 |
| UX-25 | Player track/settings sheet | P0 |
| UX-26 | Settings | P0 |
| UX-27 | Playlist settings | P0 |
| UX-28 | Downloads queue | P0 |
| UX-29 | Download options/progress | P0 |
| UX-30 | Offline Library | P0 |
| UX-31 | Storage management | P0 |
| UX-32 | Parental controls | P1 |
| UX-33 | Premium paywall | P1 |
| UX-34 | Purchase/restore state | P1 |
| UX-35 | Export destination | P1 |
| UX-36 | Diagnostics/support | P1 |

Every screen must include loading, empty, error and offline states where relevant, accessibility semantics, and phone/tablet layout rules.

### 7.4 Design deliverables

- Color, typography and spacing tokens.
- Buttons, cards, rows, tabs, sheets and navigation components.
- Poster/channel-logo components.
- Download status/progress components.
- Loading skeletons and empty/error states.
- Player control prototypes.
- Figma clickable prototype.
- Phone/tablet responsive rules.
- Accessibility review for TalkBack, contrast and font scaling.

---

## 8. Application architecture

Use a modular, feature-first architecture. Keep provider parsing, networking, persistence, downloads and playback independent of Compose screens.

```text
android-iptv-player/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   └── ...
├── core/
│   ├── common/
│   ├── designsystem/
│   ├── network/
│   ├── database/
│   ├── security/
│   ├── logging/
│   ├── diagnostics/
│   ├── storage/
│   └── testing/
├── domain/
│   ├── model/
│   ├── repository/
│   └── usecase/
├── data/
│   ├── m3u/
│   ├── xtream/
│   ├── epg/
│   ├── local/
│   ├── downloads/
│   └── mapper/
├── playback/
│   ├── api/
│   ├── media3/
│   ├── offline/
│   └── ui/
├── feature/
│   ├── onboarding/
│   ├── playlist/
│   ├── home/
│   ├── livetv/
│   ├── guide/
│   ├── movies/
│   ├── series/
│   ├── search/
│   ├── favorites/
│   ├── history/
│   ├── downloads/
│   ├── settings/
│   ├── parental/
│   └── subscription/
├── docs/
├── gradle/
└── build.gradle.kts
```

### 8.1 Dependency rules

- Compose screens depend on ViewModels and immutable UI state, not directly on network/database APIs.
- ViewModels call use cases.
- Use cases depend on repository interfaces.
- M3U and Xtream are separate adapters mapped to shared domain models.
- Playback features depend on a `PlaybackEngine` abstraction.
- Download features depend on `DownloadRepository` and `OfflineMediaResolver` abstractions.
- Media3 implementation details must not leak into unrelated feature modules.
- Secrets are isolated behind a credential-store interface.
- No secrets in domain display models, analytics or crash payloads.

### 8.2 Core domain models

Define stable provider-independent models:

- `Playlist`: id, displayName, sourceType (`m3u` or `xtream`), createdAt, updatedAt, lastRefreshAt, status.
- `Channel`: id, playlistId, providerId, name, streamURLReference, logoURL, groupId, tvgId, metadata.
- `Category`: id, playlistId, type, name, sortOrder.
- `Movie`: id, playlistId, providerId, name, streamURLReference, posterURL, metadata, downloadEligibility.
- `Series`: id, playlistId, providerId, name, posterURL, metadata.
- `Episode`: id, seriesId, seasonNumber, episodeNumber, streamURLReference, metadata, downloadEligibility.
- `EPGChannel`: id, displayName, iconURL.
- `EPGProgram`: id, channelId, startUTC, endUTC, title, description.
- `Favorite`: id, contentType, contentId, playlistId, createdAt.
- `WatchProgress`: contentId, positionMs, durationMs, updatedAt.
- `PlaybackHistory`: contentId, startedAt, endedAt, result.
- `PlaylistCredentialReference`: encrypted-store reference only.
- `DownloadItem`: id, contentId, playlistId, mediaType, downloadType, state, bytesDownloaded, totalBytes, localReference, createdAt, updatedAt, failureCode.
- `DownloadPolicyResult`: status and reason.
- `OfflineMediaReference`: downloadId, media3DownloadId or localFileUri, duration, mimeType, completedAt.

Use stable identifiers; do not rely only on channel/content names.

---

## 9. Data and storage design

### 9.1 Room database

Suggested entities:
- Playlists
- Categories
- Channels
- Movies
- Series
- Episodes
- EPGChannels
- EPGPrograms
- Favorites
- WatchProgress
- PlaybackHistory
- DownloadItems
- AppPreferences (or DataStore for preferences)

Use Room migrations and indexes for playlist IDs, provider IDs, normalized names, EPG times and download states.

### 9.2 Credential storage

- Store Xtream password, sensitive usernames, credential-bearing M3U URLs and tokens in encrypted secret storage.
- Use Android Keystore to protect encryption keys.
- Store only secret references in Room.
- Never store passwords in plain DataStore, SharedPreferences, logs, source files, test snapshots or crash reports.
- Evaluate the current maintenance/status of any AndroidX security encryption library before adoption; document the selected implementation.

### 9.3 Storage and cache

Separate:
1. HTTP/image cache.
2. EPG cache.
3. App-managed offline media.
4. Temporary/incomplete download files.
5. User-exported files outside app-private storage.

Requirements:
- Configurable cache/download quotas.
- User-controlled clear-cache and delete-download actions.
- Low-storage monitoring.
- No automatic deletion of completed downloads by default.
- Clean orphaned temp files.
- Preserve downloads across app updates.
- Explain that app-specific files may be removed on uninstall.
- Do not use broad all-files access for ordinary media download functionality.

### 9.4 Refresh strategy

- Manual refresh.
- Optional conservative automatic refresh.
- Avoid refresh on every tab switch.
- Cancellation and request deduplication.
- Preserve last known-good catalogue if refresh fails.
- Show last successful refresh timestamp.
- Incremental updates where practical.
- Do not refresh EPG and playlists in a tight loop.

---

## 10. Networking and provider reliability

### 10.1 Network layer

Shared network client:
- OkHttp with coroutine integration.
- Connect/read/write/call timeouts.
- Cancellation.
- Response-size limits.
- HTTP status and content-type validation.
- Safe URL construction.
- Redirect policy.
- Redacted structured logs.
- Bounded retry/backoff for transient failures.
- Rate-limit handling.
- Reachability hints without assuming a reachable network means provider availability.

### 10.2 Error taxonomy

- Invalid playlist URL.
- Playlist file not found.
- Unsupported playlist structure.
- Empty playlist.
- Authentication failed.
- Provider unavailable.
- Rate limited.
- Network timeout.
- Stream unavailable.
- Unsupported media.
- EPG unavailable.
- Parsing limit exceeded.
- Download not permitted.
- Download unsupported.
- Insufficient storage.
- Download interrupted.
- Export destination unavailable.

Show a useful action for each error.

### 10.3 User-supplied URL protections

- Allow only explicitly supported schemes.
- Reject executable and local-file schemes for network playback.
- Do not access loopback, link-local or private-network destinations unless a separately approved local-network feature requires it.
- Prevent redirects to prohibited schemes or unsafe destinations.
- Apply redirect and response limits.
- Do not forward credentials to a different host after redirects.
- Do not fetch URLs embedded in arbitrary metadata unless required.
- Treat logos, EPG URLs, stream URLs and download URLs as untrusted.

---

## 11. Security, privacy and legal readiness

- Store provider secrets using Keystore-backed encryption.
- Prefer HTTPS; warn when HTTP is required.
- Never log credentials, full authenticated URLs or stream tokens.
- Minimize analytics and diagnostics.
- Keep viewing history and downloaded catalogue metadata on-device in MVP.
- Provide privacy policy, terms, data deletion and cache/download clearing.
- Review third-party dependency licenses and notices.
- Use only authorized test streams and artwork.
- Do not bundle copyrighted channels, sample credentials or real provider playlists.
- Do not implement recording or downloads without the explicit rights/permission checks described in this plan.
- No DRM circumvention or access-control bypass.
- Prepare a demo mode using lawful sample content for Play review.
- Review current Google Play Developer Program Policies before each submission.
- Disclose foreground/background download behavior and notification use accurately.

---

## 12. Monetization

### 12.1 Suggested launch model

Free:
- One playlist.
- M3U and Xtream connection.
- Live TV, Movies and Series.
- Basic search and favorites.
- Basic EPG.
- Core playback controls.
- A limited offline-download allowance only if commercially and operationally appropriate.

Premium candidates:
- Multiple playlists.
- Advanced EPG.
- More offline download slots or storage-management controls (never override provider restrictions).
- Additional themes/layout customization.
- Advanced player preferences.
- iCloud is not relevant to Android; optional Google account/backup of non-secret preferences can be evaluated later.
- Enhanced playlist organization.

Do not paywall basic reliability or mislead users about provider subscriptions. Premium must never unlock a download that the provider has prohibited.

### 12.2 Google Play Billing

- Configure subscription products in Play Console.
- Use the current supported Play Billing Library.
- Verify purchases and entitlements.
- Implement purchase, acknowledgement, restore/query purchases and subscription state refresh.
- Handle cancellation, expiry, grace period and billing retry as applicable.
- Keep premium gating in a single entitlement service.
- Test with license testers and Play test tracks.
- Clearly disclose price, billing period and renewal terms.

---

## 13. Testing strategy and acceptance criteria

### 13.1 Unit tests

M3U:
- Minimal valid playlist.
- Multiple EXTINF attributes.
- Quoted values/spaces.
- Unicode/BOM.
- CRLF/LF.
- Missing optional fields.
- Duplicate channels.
- Invalid schemes.
- Malformed lines.
- Large playlist and configured limits.

Xtream:
- Successful account response.
- Invalid credentials.
- Empty categories.
- Missing optional JSON keys.
- Unexpected JSON types.
- Timeout.
- Rate limiting.
- Invalid server URL.
- Credential redaction.

EPG:
- Correct channel ID mapping.
- Fallback name matching.
- UTC/local conversion.
- Daylight-saving transition.
- Missing program fields.
- Malformed XML.
- XXE protection.
- Oversized document rejection.

Playback:
- Idle, buffering, ready, playing, paused, ended and failed states.
- Retry limit.
- Listener cleanup.
- App lifecycle.
- Audio focus and PiP where supported.

Downloads:
- Eligibility policy for Live vs VOD.
- Provider-restricted item rejected.
- Unsupported/DRM-protected item rejected unless approved workflow exists.
- Media3 HLS/DASH download state transitions using test assets.
- Progressive download with and without Range support.
- Pause/resume/cancel/retry.
- Process death/restart recovery.
- Low-storage and disk-full behavior.
- Partial file cleanup.
- Integrity/size validation.
- Offline playback after network is disabled.
- Delete removes both media and metadata.
- Export through SAF with user-granted URI.
- No credential leakage in notifications/logs.

### 13.2 Integration tests

Use MockWebServer and local lawful test assets. Do not depend on commercial IPTV accounts in automated CI.

- M3U URL import → parse → browse.
- Local M3U import → parse → browse.
- Xtream mock login → categories → catalogue.
- EPG import → mapping → Now/Next.
- Playlist refresh preserves last-good data.
- Encrypted credential save/load/delete.
- VOD download → complete → offline playback.
- Adaptive offline download → Media3 cache/index → offline playback.
- Progressive download interruption/resume.
- Storage deletion and DB consistency.
- Billing test purchase/restore.

### 13.3 UI tests

- First launch onboarding.
- Add M3U URL.
- Import local playlist.
- Add Xtream account.
- Switch playlists.
- Browse Live TV.
- Browse Movies and Series.
- Search/favorite.
- Player controls.
- Queue, pause, resume, cancel and delete a download.
- Play downloaded content offline.
- Storage warning.
- Error/empty states.
- Settings and parental controls.
- TalkBack semantics for important controls.

### 13.4 Device and network matrix

Test:
- Small and large Android phones.
- At least one tablet.
- Minimum supported API.
- Latest public Android version at release.
- At least two device manufacturers.
- Wi-Fi and cellular.
- Slow/intermittent/offline networks.
- Background/foreground and process recreation.
- Low storage.
- Battery saver/doze behavior.
- Bluetooth/headset and audio focus.
- PiP where supported.
- Android TV later as a separate UI/device milestone.

### 13.5 Release acceptance criteria

- Only M3U/M3U8 and Xtream source types are present.
- M3U URL and local-file import work.
- Xtream login and catalogue loading work.
- Live TV, Movies and Series work.
- EPG works when valid data is supplied.
- Search, favorites and history persist.
- Eligible VOD downloads complete and play offline.
- Live TV download/recording is not offered in MVP.
- Provider-restricted or unknown-eligibility content cannot be downloaded.
- Downloads recover correctly after app process recreation.
- Download deletion removes stored media.
- Storage quotas and low-space handling work.
- Credentials are not exposed.
- Large playlist import does not freeze UI.
- Invalid input cannot crash the app.
- Playback/download errors are understandable.
- Accessibility basics pass.
- Billing works if enabled.
- Privacy policy, terms, screenshots and Play listing are ready.

---

## 14. Delivery roadmap

A realistic first release for a small experienced team is approximately 14–20 weeks, depending on download complexity, provider variation and testing coverage. A solo developer should plan for longer.

| Sprint | Duration | Deliverables |
|---|---:|---|
| 0. Discovery | 1 week | Requirements, competitor review, legal/download policy, technical spikes |
| 1. UX and architecture | 1–2 weeks | Figma, design system, module boundaries |
| 2. Foundation | 1 week | Compose shell, networking, Room, security, logging |
| 3. M3U | 1–2 weeks | URL/file import, parser, playlist manager |
| 4. Xtream | 1–2 weeks | Login, account, Live/VOD/Series adapters |
| 5. Live TV | 1 week | Categories, channel list, Media3 playback |
| 6. VOD and Series | 1–2 weeks | Details, seasons, episodes, resume |
| 7. EPG | 1–2 weeks | XMLTV, mapping, Now/Next, guide UI |
| 8. Search/history | 1 week | Search, favorites, progress/history |
| 9. Download foundation | 1 week | Eligibility policy, storage manager, download repository |
| 10. Offline downloads | 2 weeks | Media3 adaptive downloads, progressive downloader, queue, offline player |
| 11. Download hardening | 1 week | Process recovery, storage limits, export P1 if approved |
| 12. Premium | 1 week | Play Billing and entitlement gating, if launch scope |
| 13. QA and release | 2 weeks | Regression, device testing, privacy, Play internal/closed testing |

### Milestone gates

- Gate A: Product scope and screen prototypes approved.
- Gate B: M3U parser fixture suite passes.
- Gate C: Xtream adapter mock integration passes.
- Gate D: Live TV and VOD playback work with lawful test streams.
- Gate E: EPG mapping/timezone tests pass.
- Gate F: Download eligibility policy and rights guardrails approved.
- Gate G: Offline download/playback passes on physical devices.
- Gate H: Security, privacy and storage review passes.
- Gate I: Internal/closed Play testing completed.
- Gate J: Play submission package complete.

---

## 15. Antigravity workspace setup

### 15.1 Create the project

1. Create a Git repository named `android-iptv-player`.
2. Open it as an Antigravity workspace.
3. Create the Android project in Android Studio using Kotlin and Jetpack Compose.
4. Add this blueprint as `docs/PROJECT_BLUEPRINT.md`.
5. Create `AGENTS.md` at repository root.
6. Create `docs/decisions/` for architecture decision records.
7. Ask Antigravity to inspect the workspace and produce an implementation plan before code changes.
8. Review each plan and diff; do not generate the entire application in one prompt.

Use a plan → review → implement → test → verify loop for each milestone.

### 15.2 Suggested repository structure

```text
android-iptv-player/
├── AGENTS.md
├── README.md
├── docs/
│   ├── PROJECT_BLUEPRINT.md
│   ├── PRODUCT_REQUIREMENTS.md
│   ├── ARCHITECTURE.md
│   ├── UI_UX_SPEC.md
│   ├── DATA_MODELS.md
│   ├── M3U_SPEC.md
│   ├── XTREAM_SPEC.md
│   ├── EPG_SPEC.md
│   ├── PLAYBACK_SPEC.md
│   ├── DOWNLOAD_SPEC.md
│   ├── STORAGE_SPEC.md
│   ├── SECURITY_PRIVACY.md
│   ├── TEST_PLAN.md
│   ├── RELEASE_CHECKLIST.md
│   └── decisions/
├── app/
├── core/
├── domain/
├── data/
├── playback/
├── feature/
├── gradle/
└── build.gradle.kts
```

### 15.3 Initial `AGENTS.md`

```markdown
# Android IPTV Player — Agent Instructions

## Product scope
- Build a native Android IPTV player using Kotlin and Jetpack Compose.
- Only M3U/M3U8 and Xtream Codes API are supported source types.
- M3U supports remote URL and local file import.
- Xtream supports server URL, username and password.
- Do not add XSPF, Stalker, MAG, Enigma2, Plex, Jellyfin, Emby, SMB, FTP or other provider integrations.
- The app does not supply or redistribute channels or media.
- Downloads are limited to eligible VOD content when the user is authorized and provider terms permit offline copies.
- No live TV recording, DRM bypass or access-control circumvention.

## Engineering rules
- Kotlin, Jetpack Compose, Material 3.
- Modular feature-first architecture with MVVM and unidirectional data flow.
- Keep networking, parsing, persistence, credentials, downloads and playback out of Composables.
- Use coroutines and cancellation for network/long-running work.
- Never block the main thread.
- Use Room for structured local data and DataStore for non-secret preferences.
- Use Keystore-backed encryption for provider secrets.
- Redact credentials/tokens/full authenticated URLs from logs, analytics, notifications and crash output.
- Treat playlists, XMLTV, provider JSON and all URLs as untrusted.
- Enforce size limits, timeouts, safe URL validation and defensive parsing.
- Media3 ExoPlayer is the default playback engine.
- Use Media3 DownloadService/DownloadManager for supported adaptive offline downloads.
- Use a bounded progressive downloader only for permitted direct-file VOD.
- Never offer downloads for live streams or content with unknown/restricted download eligibility.
- Do not bypass DRM or provider access controls.
- Use scoped storage and Storage Access Framework; do not request MANAGE_EXTERNAL_STORAGE for ordinary downloads.
- Never promise universal codec/protocol/DRM support.
- Support TalkBack, font scaling and responsive phone/tablet layouts.
- Do not copy competitor branding, assets or layouts.

## Agent workflow
1. Read AGENTS.md and relevant docs completely.
2. Inspect existing code before changing it.
3. Propose a concise plan and files affected.
4. Wait for approval for architecture changes, dependencies, credentials, signing, billing or destructive operations.
5. Implement one small milestone at a time.
6. Add/update tests with each feature.
7. Run tests and report exact results; never claim tests passed if they were not run.
8. Review diffs for security, accessibility, performance and scope creep.
9. Update documentation and task tracker.
10. Stop when requirements are ambiguous or licensing/security implications are unresolved.

## Quality bar
- No placeholder implementations presented as complete.
- No hard-coded credentials or production provider URLs.
- No secrets in screenshots or fixtures.
- No unbounded retries, downloads, caches or parsing.
- No unauthorized media or DRM circumvention.
- Explain limitations and unresolved issues explicitly.
```

---

## 16. Antigravity master prompt

Paste this into Antigravity after adding the blueprint and `AGENTS.md`:

```text
You are the principal Android architect and technical lead for this repository.

Read AGENTS.md and docs/PROJECT_BLUEPRINT.md completely before taking action.

PRODUCT:
Build a premium native Android IPTV player using Kotlin and Jetpack Compose. The only supported playlist input types are:
1. M3U/M3U8 via remote URL or local file.
2. Xtream Codes API via server URL, username and password.

Support Live TV, Movies/VOD, Series, EPG when supplied, search, favorites, history/resume, playlist management, secure credentials and premium OTT-style UI.

DOWNLOAD REQUIREMENT:
Add offline downloads for eligible Movies and Series episodes only. Use AndroidX Media3 offline download support for supported adaptive VOD streams and a controlled progressive downloader for eligible direct-file VOD. Provide queue, progress, pause, resume, cancel, retry, delete, storage management and offline playback. Use app-managed storage by default. Optional user export must use Storage Access Framework/MediaStore as appropriate.

STRICT DOWNLOAD POLICY:
Do not offer live TV recording/download. Do not download content when permission is unknown or provider terms prohibit it. Do not bypass DRM, access controls, token rules, geo-restrictions or subscription restrictions. Do not assume every HLS URL is downloadable VOD. Do not promise that adaptive segments can be exported as one MP4.

STRICT SCOPE:
Do not implement XSPF, Stalker Portal, MAG, Enigma2, Plex, Jellyfin, Emby, SMB, FTP or other provider integrations. Do not supply or redistribute media. Do not promise all codecs, protocols or universal DRM support.

TECHNICAL DIRECTION:
- Kotlin + Jetpack Compose + Material 3.
- Modular feature-first architecture.
- MVVM + unidirectional data flow.
- Coroutines and Flow.
- OkHttp; Retrofit/Ktor behind repository abstraction if needed.
- Room for structured local data.
- DataStore for non-secret preferences.
- Keystore-backed encrypted secret storage.
- AndroidX Media3 ExoPlayer.
- Media3 DownloadService/DownloadManager/DownloadIndex for supported adaptive offline media.
- SAF/MediaStore for user-selected export destinations.
- WorkManager for non-media background maintenance.
- Google Play Billing only after subscription milestone approval.
- JUnit, MockWebServer, Compose UI tests and instrumented tests.

IMPORTANT:
Do not generate the whole application immediately.
First analyze the repository and requirements. Produce:
1. Architecture proposal.
2. Feature/module breakdown.
3. Screen inventory.
4. Data model and Room schema proposal.
5. Playback and download architecture.
6. Download eligibility/rights policy.
7. Storage strategy and quota design.
8. Security/privacy threat review.
9. Test strategy.
10. Sprint/task plan with dependencies.
11. Exact files/folders to create first.

Then STOP and request approval.

After approval, implement in small milestones:
A. Gradle/project foundation and design system.
B. Domain models, Room, DataStore and encrypted credential storage.
C. M3U parser and fixture tests.
D. M3U remote URL and local file import.
E. Xtream adapter with mock fixtures.
F. Playlist manager and catalogue browsing.
G. Live TV and Media3 playback.
H. Movies and Series.
I. XMLTV EPG.
J. Search, favorites, history and resume.
K. Download eligibility policy and storage manager.
L. Media3 adaptive VOD downloads.
M. Progressive VOD download path with safe resume rules.
N. Download queue, offline library and offline playback.
O. Process recovery, storage quotas and optional SAF export.
P. Billing, if approved.
Q. Accessibility, security, performance, regression and Play release readiness.

For every milestone:
- State goal and acceptance criteria.
- Inspect existing code before editing.
- Make the smallest coherent set of changes.
- Add tests.
- Run tests when environment permits.
- Report commands and actual outcomes.
- Review diffs for secrets, unsafe URLs, main-thread work, memory leaks, download eligibility, storage cleanup and accessibility.
- Update docs and task status.
- Stop if a requirement or provider permission is ambiguous.

Never claim a build or test succeeded unless it actually ran successfully.
```

---

## 17. Step-by-step Antigravity execution prompts

Use one prompt at a time. Review the plan and diff before proceeding.

### Prompt 1 — Requirements and architecture

```text
Read AGENTS.md and docs/PROJECT_BLUEPRINT.md. Do not write application code yet. Produce an architecture decision record for modules, data flow, Room schema, credential storage, M3U/Xtream adapters, Media3 playback, offline download paths, download eligibility, storage quotas, SAF export, security risks and test strategy. List unresolved decisions and wait for approval.
```

### Prompt 2 — UX and design system

```text
Implement only the approved Compose design system and navigation shell. Create reusable color, typography, spacing, button, card, tab, loading, empty and error components. Build responsive phone and tablet layouts. Include download status/progress components and mock screens for Downloads and Offline Library. Use mock data only. Do not implement provider networking or playback. Add previews and Compose UI tests.
```

### Prompt 3 — Domain, Room and credentials

```text
Implement approved domain models, repository interfaces, Room entities/DAOs/database, migrations, DataStore preferences and encrypted credential-store abstraction. Add tests. Do not add provider API calls yet. Verify secrets are never stored in plaintext database/preferences or logs.
```

### Prompt 4 — M3U parser

```text
Implement a standalone defensive M3U/M3U8 parser using docs/M3U_SPEC.md. Support common EXTINF attributes, quoted values, Unicode/BOM, line-ending variants and malformed optional metadata. Treat input as untrusted. Add file-size, line-length, item-count and parse-time limits. Add comprehensive fixture-based tests. Do not implement Xtream in this task.
```

### Prompt 5 — M3U import

```text
Implement remote M3U URL import and local .m3u/.m3u8 import using OkHttp and Android Storage Access Framework. Add cancellation, timeouts, safe URL validation, response-size limits, clear errors and encrypted storage for credential-bearing URLs. Preserve the last successful catalogue if refresh fails. Add MockWebServer integration tests.
```

### Prompt 6 — Xtream adapter

```text
Implement the Xtream Codes adapter behind the approved repository interface. Build URLs safely. Add mock fixtures for account, Live categories/streams, VOD categories/items, Series categories/items and episode details where available. Handle provider variation, missing fields, timeouts, invalid credentials and rate limits. Redact credentials. Do not add other provider types.
```

### Prompt 7 — Live TV and player

```text
Implement Live TV browsing and Media3 playback. Add loading, buffering, retry and typed error states. Clean up player/listener resources correctly. Use lawful local/mock test streams only. Do not add recording or download controls to Live TV. Add player-state tests and a real-device compatibility matrix.
```

### Prompt 8 — VOD and Series

```text
Implement Movies and Series catalogue screens using shared domain models. Add details, categories, search integration, favorites, playback progress/resume and episode navigation. Show Download only when DownloadEligibilityPolicy returns ELIGIBLE. Handle missing artwork/metadata. Add unit and UI tests.
```

### Prompt 9 — EPG

```text
Implement XMLTV ingestion from an explicitly configured or provider-supplied EPG URL. Match by channel ID first, then safe normalized-name fallback. Parse with size limits and external entity resolution disabled. Normalize times to UTC and display local time. Add timezone and daylight-saving tests.
```

### Prompt 10 — Download eligibility and storage foundation

```text
Implement DownloadEligibilityPolicy, DownloadRepository contract, StorageManager, download metadata schema and storage quota rules. Reject Live TV, provider-restricted, unknown-permission, unsupported and unauthorized DRM cases. Do not implement actual downloading yet. Add comprehensive policy and storage tests.
```

### Prompt 11 — Media3 adaptive downloads

```text
Implement supported adaptive VOD offline downloads using AndroidX Media3 DownloadService, DownloadManager, DownloadIndex and persistent cache. Use DownloadHelper for track selection where appropriate. Support queue, progress, pause, resume, cancel, retry, completion and offline playback. Do not treat live HLS playlists as VOD. Add local test-asset integration tests and process-restart tests.
```

### Prompt 12 — Progressive downloads

```text
Implement progressive direct-file VOD downloads only when policy returns ELIGIBLE. Stream bytes to a temporary file; never buffer the full file in memory. Support HTTP Range resume only when the server supports it and validators/ETags are handled safely. Validate status, content type, length and size limits. Atomically finalize completed files. Add interruption, no-Range, disk-full, cancellation and cleanup tests.
```

### Prompt 13 — Downloads UI and SAF export

```text
Implement Download Queue, Download Details, Offline Library and Storage Management screens. Add pause/resume/cancel/retry/delete and offline playback. Implement optional user-initiated export using Storage Access Framework or MediaStore only for eligible completed files. Do not request MANAGE_EXTERNAL_STORAGE. Do not claim adaptive segment downloads can be exported as a single MP4. Add Compose UI tests.
```

### Prompt 14 — Release hardening

```text
Audit the implementation against docs/PROJECT_BLUEPRINT.md, docs/DOWNLOAD_SPEC.md and docs/RELEASE_CHECKLIST.md. Do not add features. Verify security, credential redaction, eligibility enforcement, parser limits, download recovery, storage cleanup, memory management, accessibility, error handling and performance. Run all available tests and report exact results, unresolved risks and anything requiring physical-device validation.
```

---

## 18. Definition of Done for every feature

A feature is complete only when:
- Requirements and acceptance criteria are documented.
- Loading, empty, error and success states exist.
- Accessibility has been considered.
- Unit tests cover core logic.
- Integration/UI tests are added where appropriate.
- No secrets are exposed.
- Long-running work is cancellable and off the main thread.
- Errors are actionable.
- Documentation is updated.
- Diff is reviewed.
- Build/test status is reported accurately.

For download features, additionally:
- Eligibility is enforced in the domain layer, not only hidden in the UI.
- Download bytes and metadata remain consistent.
- Pause/resume/cancel/delete work.
- Offline playback works without network.
- Storage quotas and low-space errors are handled.
- Temporary files are cleaned after interruption.
- Export requires explicit user action and provider permission.

---

## 19. Release checklist

### Product
- [ ] Only M3U/M3U8 and Xtream connection methods are present.
- [ ] M3U URL and local-file import work.
- [ ] Xtream login/catalogue loading work.
- [ ] Live TV, Movies and Series work.
- [ ] EPG works when valid data is supplied.
- [ ] Search, favorites and history work.
- [ ] Eligible VOD downloads work.
- [ ] No Live TV download/record action exists in MVP.
- [ ] Restricted/unknown-eligibility items cannot be downloaded.
- [ ] Offline Library plays completed content without network.

### Engineering and storage
- [ ] No main-thread parsing or blocking network work.
- [ ] Network requests have timeouts and cancellation.
- [ ] Parsing and response-size limits are enforced.
- [ ] Credentials use Keystore-backed encryption.
- [ ] Credentials are redacted from logs, notifications and diagnostics.
- [ ] Media3 download state survives process recreation.
- [ ] Progressive downloads use safe partial-file handling.
- [ ] Storage quotas and low-space handling work.
- [ ] Delete removes both media and metadata.
- [ ] No MANAGE_EXTERNAL_STORAGE permission is requested.
- [ ] Unit, integration and UI tests pass on release environment.

### Google Play release
- [ ] Release AAB builds and is signed.
- [ ] App icon and screenshots are final.
- [ ] Privacy policy and support URL are live.
- [ ] Data Safety disclosures are accurate.
- [ ] Notification/foreground download behavior is disclosed correctly.
- [ ] Billing metadata and restore/query flow are verified, if applicable.
- [ ] Review notes explain user-supplied playlist behavior and lawful demo mode.
- [ ] Current Play Developer Program Policies have been checked.
- [ ] Internal/closed testing feedback is resolved.

---

## 20. Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Xtream provider differences | Login/catalogue inconsistency | Adapter isolation, fixtures, defensive decoding |
| Malformed/huge playlists | Crashes/UI freeze | Parser limits, background parsing, tests |
| Unsupported codecs/protocols | Playback failure | Media3 compatibility matrix; clear errors |
| Poor provider stream quality | Buffering/complaints | Diagnostics; explain provider/network dependency |
| Credential leakage | Severe privacy issue | Keystore-backed encryption, redaction, tests |
| Incorrect EPG mapping | Wrong guide data | ID-first mapping and manual correction |
| Provider disallows downloads | Contract/legal exposure | Eligibility policy and explicit restriction handling |
| Live HLS mistaken for VOD | Unbounded/incorrect download | Require on-demand eligibility; reject live playlists |
| Adaptive download not a single file | User expectation mismatch | Keep in offline library; explain export limitations |
| Progressive server lacks Range | Resume unavailable | Restart safely or report non-resumable |
| Low storage | Failed downloads/device issues | Quotas, free-space checks, cleanup |
| Process killed/background limits | Interrupted download | Media3 DownloadService, recovery tests, notification handling |
| DRM/licensing | Compliance risk | No bypass; only authorized offline-license flow |
| Play policy rejection | Release delay | Policy review, accurate disclosures and demo mode |

---

## 21. Official references

Use these as authoritative starting points and re-check them during implementation:

- Android Developers — App architecture: https://developer.android.com/topic/architecture
- Android Developers — Jetpack Compose: https://developer.android.com/compose
- Android Developers — Media3: https://developer.android.com/media/media3
- Android Developers — ExoPlayer supported devices: https://developer.android.com/media/media3/exoplayer/supported-devices
- Android Developers — Downloading media: https://developer.android.com/media/media3/exoplayer/downloading-media
- AndroidX Media3 DownloadService API: https://developer.android.com/reference/androidx/media3/exoplayer/offline/DownloadService
- AndroidX Media3 DownloadManager API: https://developer.android.com/reference/androidx/media3/exoplayer/offline/DownloadManager
- Android Developers — Storage overview: https://developer.android.com/training/data-storage
- Android Developers — Shared media storage / MediaStore: https://developer.android.com/training/data-storage/shared/media
- Android Developers — Storage Access Framework: https://developer.android.com/training/data-storage/shared/documents-files
- Android Developers — WorkManager: https://developer.android.com/topic/libraries/architecture/workmanager
- Android Developers — Room: https://developer.android.com/training/data-storage/room
- Android Developers — DataStore: https://developer.android.com/topic/libraries/architecture/datastore
- Android Developers — Android Keystore: https://developer.android.com/privacy-and-security/keystore
- Google Play Billing: https://developer.android.com/google/play/billing
- Google Play Developer Program Policies: https://support.google.com/googleplay/android-developer/topic/9858052

---

## 22. Final implementation recommendation

Build in this order:

1. Lock M3U/Xtream-only scope and the download rights/eligibility policy.
2. Approve UX and design system.
3. Prove M3U parser and Xtream adapter with fixtures.
4. Prove Media3 playback with lawful sample streams.
5. Build Live TV, Movies and Series.
6. Add XMLTV EPG, search, favorites and history.
7. Implement download eligibility and storage management before the downloader.
8. Implement adaptive VOD offline downloads with Media3.
9. Implement progressive direct-file downloads only for eligible VOD.
10. Add queue, offline library, offline playback and optional SAF export.
11. Harden security, performance, storage recovery and accessibility.
12. Add Google Play Billing only after core functionality is stable.
13. Complete physical-device testing and Play release preparation.

**Do not ask Antigravity to “build the whole IPTV app” in one instruction.** Use the master prompt, approve its plan, and execute milestones individually. This keeps the project reviewable, testable and less likely to produce a visually polished but unreliable player.
