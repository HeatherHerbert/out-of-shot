# Third-Party Dependencies Evaluation

Every Gradle dependency used in Out of Shot is vetted against `Third-party package evaluation.md`.
None of these libraries include Google Play Services, Firebase, Crashlytics, ads, or analytics SDKs.

| Dependency | Version | Purpose | Runtime/Dev | Risk / Notes |
|------------|---------|---------|-------------|--------------|
| `androidx.core:core-ktx` | `1.19.1` | Core Kotlin extensions for Android APIs | Runtime | First-party AndroidX, Apache 2.0, actively maintained |
| `androidx.activity:activity-compose` | `1.13.0` | Compose Activity & permission/SAF launchers | Runtime | First-party AndroidX, Apache 2.0 |
| `androidx.compose.*` (BOM) | `2026.11.01` | Jetpack Compose UI & Material 3 | Runtime | First-party AndroidX, Apache 2.0 |
| `androidx.lifecycle:*` | `2.11.1` | Lifecycle-aware Compose state & ViewModels | Runtime | First-party AndroidX, Apache 2.0 |
| `androidx.navigation:navigation-compose` | `2.10.2` | In-app screen navigation | Runtime | First-party AndroidX, Apache 2.0 |
| `com.google.dagger:hilt-android` | `2.60.1` | Dependency injection | Runtime | Google/Dagger, Apache 2.0, matches `transition-toolkit` |
| `androidx.hilt:hilt-navigation-compose` | `1.4.0` | Hilt integration for Compose Navigation | Runtime | First-party AndroidX, Apache 2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.11.0` | Structured concurrency | Runtime | JetBrains, Apache 2.0 |
| `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.13.0` | Schema-versioned project JSON persistence | Runtime | JetBrains, Apache 2.0 |
| `androidx.room:*` | `2.8.5` | Local drafts SQLite database | Runtime | First-party AndroidX, Apache 2.0 |
| `androidx.media3:*` (`exoplayer`, `transformer`, `effect`, `common`, `ui`) | `1.11.2` | Preview playback, GL effects, audio mixing, MP4 export | Runtime | First-party AndroidX, Apache 2.0, zero watermark/ads |
| `junit:junit` | `4.13.2` | Unit & regression tests | Dev/Test | EPL 1.0, industry standard |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.11.0` | Coroutine unit test dispatchers | Dev/Test | JetBrains, Apache 2.0 |
| `org.jlleitschuh.gradle.ktlint` | `14.2.0` | Kotlin style enforcement (`ktlint 1.8.0`) | Dev/Build | MIT, enforces `android_studio` style |

## Bundled Fonts (SIL Open Font License 1.1)
- **Fredoka** (`Regular`, `Medium`, `SemiBold`, `Bold`) — primary UI typeface
- **Nunito Sans** (variable weight) — secondary/body/timecode typeface
- **Bangers** (`Regular`) — optional video overlay typeface
