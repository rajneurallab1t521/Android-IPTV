# Android IPTV Player

A native Android IPTV player built with Kotlin, Jetpack Compose, Material 3, and AndroidX Media3.

## Scope

- **Supported playlist sources:** M3U/M3U8 (remote URL and local file import) and Xtream Codes API (server URL, username, password).
- **Content sections:** Live TV, Movies (VOD), Series, EPG/TV Guide, Search, Favorites, Watch History, and Offline Downloads for eligible VOD.
- **Policy:** This application is a media player only. It does not supply, bundle, or redistribute channels or media.

## Documentation

- [Project Blueprint](Android_IPTV_Antigravity_Complete_Project_Plan.md)
- [ADR-001: Architecture and Tech Stack](docs/decisions/ADR-001-architecture-and-stack.md)
- [Agent Instructions](AGENTS.md)

## Building

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
