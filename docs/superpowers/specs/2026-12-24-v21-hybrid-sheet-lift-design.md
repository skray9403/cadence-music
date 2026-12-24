# v2.1 Design Spec: Hybrid Pill-to-Sheet Lift & Motion/Contrast Polish

**Scope Size:** Small change (4 existing UI files + `AppleMotionTest.kt`, zero new dependencies, zero backend changes).

## Intent & Why
Eliminate every motion, gesture, interruptibility, and WCAG 2.2 AA contrast defect found in the v2 craft audit while combining the continuous iOS 18/26 mini-player pill morph with the depth separation and crisp tab-switch feel of *Sheet Lift*.

## Goals, Non-Goals & Anti-Goals
- **Goals:**
  - Keep mini-player pill-width/position morph + flying cover art, upgraded with measured landing bounds, paused-scale parity, and *Sheet Lift* receding depth (`0.94` scale, `16dp` corners, `36%` dim scrim).
  - Replace the accidental cross-tab horizontal slide with an `8dp` vertical micro-lift + fast fade (`180ms`), and fix swipe-back's double-pop flash.
  - Fix Lyrics/Up Next mid-pull upward reversal (`onPreScroll`), mini-player rubber-banding, tab-scrub release continuity (`Animatable`), `BackHandler` in-flight open guard, and Reduce Motion dissolve fallback.
  - Pass WCAG 2.2 AA contrast across active tab pills, timestamps/metadata, and upcoming lyrics.
- **Non-Goals:** Laya backend integration, real audio playback, or new screens (deferred to the next phase).
- **Anti-Goals:** No Haze/glass on bottom chrome, no stretching `1:1` art to full-bleed, no volume slider or top grabber pill, no inline `Color(0x...)` outside `AppleTokens.kt`.

## Approaches Considered
1. **Hybrid Pill-to-Sheet Lift (Selected):** Keeps the shared-container pill-to-player morph and flying artwork while adopting *Sheet Lift*'s receding dim scrim and `8dp` micro-lift tab switch. Best continuity with iOS 18/26 while solving the audit defects.
2. **Pure Full-Width Sheet Lift (Rejected):** Simpler full-width modal rise from the bottom edge with no pill-width morph, but loses the continuous pill-to-sheet transition the user explicitly wants to keep.

## Concrete Decisions
- **Receding Browse Layer (`AppleAdaptiveShell.kt`):** Scale `1.0f → 0.94f`, corner radius `0.dp → 16.dp`, and a `0f → 0.36f` black scrim (`ApplePalette.SheetBackdropScrim`) over the browse tree tied to `expansion.value`.
- **Artwork Handoff (`AppleNowPlayingSheet.kt`):** Measure the resting cover via `onGloballyPositioned { coords -> restingArtRect = coords.boundsInRoot() }` and apply the live `artScale` (`1.0f` playing / `0.88f` paused) to the flying cover so the `progress >= 0.98f` swap is seamless.
- **Route & Tab Transitions (`AppleAdaptiveShell.kt`):** Key `BrowseRouteHost` `AnimatedContent` on `(selectedTab, isSearchActive, routeStack.size, activeRoute)`:
  - Same tab + stack depth change: horizontal spring push/pop (`1.0f, 0.35s`) — suppressed to `EnterTransition.None togetherWith ExitTransition.None` when popped by interactive left-edge swipe (`poppedBySwipe`).
  - Cross-tab or Search toggle: `8.dp` vertical micro-lift + `180ms` fade-in / `140ms` fade-out.
- **Gestures & Interruptibility:**
  - `AppleNowPlayingSheet.kt`: Override `onPreScroll` in `sheetDismissNestedScroll` to push `expansion` back toward `1f` when `available.y < 0f && expansion.value < 0.999f`.
  - `AppleAdaptiveShell.kt`: Use `AppleMotion.rubberband` for mini-player upward overshoot (replacing `coerceIn(0f, 1.05f)`), and guard `BackHandler` on `expansion.value > 0.05f || expansion.targetValue > 0.5f`.
  - `AppleMorphingBottomChrome.kt`: Replace `animatedTabIndex` (`animateFloatAsState`) with an `Animatable` snapped during drag and spring-animated on release.
- **Reduce Motion (`AppleAdaptiveShell.kt`, `AppleNowPlayingSheet.kt`):** When `animatorDurationScale == 0f`, skip spatial scale/zoom/slide/flight and use a clean opacity cross-dissolve.
- **WCAG 2.2 AA Tokens (`AppleTokens.kt`):**
  - `SolidPillActiveCapsule = Color(0xFF303033)` + `BrandRedOnPill = Color(0xFFFF6174)` (`4.52:1` AA-Normal pass on active tab label & icon; `BrandRed` `#FA233B` remains unchanged on `#000000`).
  - `VibrancyTertiary = Color(0x80FFFFFF)` (`50%`, `4.98–5.32:1` AA-Normal pass).
  - `VibrancyMuted = Color(0x61FFFFFF)` (`38%`, `3.39–3.58:1` AA-Large pass for `32.sp` bold upcoming lyrics).

## Left to Implementation
Exact Compose modifier ordering, unit test assertions in `AppleMotionTest.kt`, CI build verification, and live install/smoke check on Pixel 8a.
