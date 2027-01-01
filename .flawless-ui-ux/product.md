# Product Context — Cadence

## Product
- **Name**: Cadence (`com.cadence.music.m3e` / `.beta` debug & benchmark builds)
- **Repository**: `skray9403/cadence-music` (active branch `exp/v710-spec-pure`, verified at `2bd8eb2`)
- **Purpose**: Personal daily-driver native Android music player pairing a 1:1 Apple Music Android `v7.1.0` visual and fluid-motion interface (`v710ui/`) with a multi-source lossless streaming, cross-matching, and local playback engine.

## Audience & Core Tasks
- **Primary Audience**: Personal use (single-user daily driver; no public onboarding, marketing chrome, or multi-tenant bloat required).
- **Core Workflows**:
  - Browse `Home`, `New`, `Radio`, `Library`, and `Search` tabs and detail screens (`Artist`, `Album`, `Playlist`, `RecentlyPlayed`, `NewSectionDetail`, `RadioSchedule`, `LibraryCategory`, `SearchCategoryHub`).
  - Play, scrub, skip, queue, and favourite tracks with synced lyrics (`LRCLIB` / `Apple`) and frosted modal action sheets.
  - Resolve highest-quality audio across multiple lossless mirrors and route playback via `USB Direct Audio` or the audio output sheet.

## Platform & Technical Stack
- **Platform**: Native Android (`minSdk = 26`, `targetSdk = 37`, `compileSdk = 37.2`, JVM 17).
- **UI & Media**: Kotlin, Jetpack Compose, Jetpack Navigation 3, Jetpack Media3 (`ExoPlayer` + `MediaSessionService`), Coil 3, Kotlin Serialization.
- **Verification Gates**:
  - `composeStabilityAnalyzer` (`composeStabilityStrict = true`).
  - Roborazzi screenshot verification with normalized `(X, Y, W, H)` shared-grid bounding-box checks against real Apple Music `v7.1.0` captures before approving or installing builds.

## Capabilities & Architectural Constraints
- **Audio & Source Backend**:
  - Multi-source cross-match (`Apple Music Cross-Match`, `Tidal Lossless` FLAC/Hi-Res, `Qobuz Lossless` Studio Hi-Res, `JioSaavn 320kbps Upgrade`, YT Music `AAC` fallback).
  - Audiophile playback controls (`USB Direct Audio`, `Seamless Quality Upgrade`, `Wait for Best Source`, `Prefer Online Lossless Over Downloads`, `Skip Silence`, `Sleep Timer`, `Playback Speed`, `Lyrics Provider`, `Source Health`).
- **Hard Guardrails (`DO_NOT_TOUCH` & Policy)**:
  - Protected files/packages: `V710Tokens.kt`, `appleui/`, `MainActivity.kt`, `app/build.gradle.kts`.
  - Zero forbidden shader symbols (`RuntimeShader`, `liquidGlass`, `refractionShader`, `specularReflection`).
  - Zero C/C++/NDK/JNI.
  - No AutoMix.

## Brand & Product Commitments
- **Phase 1 — Strict Apple Music `v7.1.0` Parity First**: Match actual Apple Music Android `v7.1.0` layout geometry, typography hierarchy, chrome, and fluid spring motion 1:1 before introducing custom UI divergences.
- **Phase 2 — Selective Cadence Extensions**: Once 1:1 parity is locked, allow targeted Cadence-specific refinements while keeping the Apple Music `v7.1.0` aesthetic intact and housing audiophile/source controls cleanly in Apple-native inset sheets.

## Roadmap & Active Priority
- **Completed Baseline (`2bd8eb2`)**: `0.0%–0.3%` `(X, Y, W, H)` geometry parity on core Now Playing and Artist Detail landmarks plus `M1–M7` fluid spring/drag/choreography fixes.
- **Active Next Priority**: Shared-element mini-player-to-Now-Playing artwork morph and animated/living album artwork.
- **Deferred Follow-Ups**: Offline/unmapped artwork fallback cleanup (`Home`, `New`, `Library`, `Artist` Essential Albums) and stale fixture bio cleanup.

## Sources
- Repository inspection (`skray9403/cadence-music`, `exp/v710-spec-pure` @ `2bd8eb2`): `README.md`, `app/build.gradle.kts`, `v710ui/` (`V710Root.kt`, `V710Navigation.kt`, `V710Sheets.kt`).
- User confirmation round (2027-01-01): personal use, Apple Music `v7.1.0` parity first with selective Cadence changes later, next focus on shared-element Now Playing morph + animated artwork.
