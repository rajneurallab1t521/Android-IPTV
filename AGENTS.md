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
