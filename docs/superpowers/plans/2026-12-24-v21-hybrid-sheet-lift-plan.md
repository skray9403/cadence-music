# v2.1 Hybrid Pill-to-Sheet Lift & Motion/Contrast Polish Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the Hybrid Pill-to-Sheet Lift transition and resolve all six motion, gesture, interruptibility, and WCAG 2.2 AA contrast findings from the v2 craft audit.

**Architecture:** Extract pure, unit-testable transition classification, rubber-band overshoot, back-interception, and Reduce Motion helpers into `AppleMotion.kt`; update WCAG 2.2 AA color tokens in `AppleTokens.kt`; wire the receding depth scrim, micro-lift cross-tab switch, swipe-back pop suppression, measured artwork flight, `onPreScroll` pull-to-dismiss reversal, and `Animatable` tab scrub across the three Compose UI files.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit 4 (`AppleMotionTest`), GitHub Actions CI + Pixel 8a ADB verification.

**Spec:** `docs/superpowers/specs/2026-12-24-v21-hybrid-sheet-lift-design.md` (staged locally at `artifacts/apple_ui_build/docs/2026-12-24-v21-hybrid-sheet-lift-design.md`).

## Global Constraints

- Zero third-party blur/Haze dependencies and zero glass styling on the bottom nav bar or mini-player.
- Zero inline `Color(0x...)` outside `AppleTokens.kt`.
- Preserve `308.dp` `1:1` rounded-square artwork card for square covers and true `3:4` full-bleed posters only for portrait poster assets; no volume bar and no top grabber pill in Now Playing.
- `slop_lint.py` must remain **Grade A (0.0 findings / 1k lines)**.
- All modified text/UI color pairs must pass WCAG 2.2 AA (`≥ 4.5:1` normal text, `≥ 3.0:1` large text `≥ 18.66sp bold` / UI).

## Review Focus

- **Cross-tab from deep detail route**: Switching from Tab A at depth 2 (`AlbumDetail`) to Tab B at depth 1 (`TabRoot`) must trigger `TAB_MICRO_LIFT`, never `POP`, and switching back must trigger `TAB_MICRO_LIFT`, never `PUSH`.
- **Swipe-back completion**: Popping a detail screen via left-edge swipe must produce `SWIPE_POP_NONE` so `AnimatedContent` never plays a second slide-out animation.
- **In-flight Back press within 16ms**: Pressing Back right after tapping the mini-player (`expansion.value <= 0.05f` while `expansion.targetValue == 1f`) must collapse Now Playing instead of popping the browse stack.
- **Mid-pull upward reversal in Lyrics/Up Next**: Pulling the sheet down to `expansion = 0.7f` and dragging upward without lifting must push `expansion` back to `1.0f` before the `LazyColumn` scrolls.
- **Paused track expansion handoff**: Opening Now Playing while `isPlaying == false` must scale the flying cover to `0.88f` and land on the measured `restingArtRect` with zero vertical or scale pop at `progress == 0.98f`.

---

### Task 1: Pure Motion/Transition Helpers & WCAG 2.2 AA Tokens

**Files:**
- Modify: `artifacts/apple_ui_build/src/AppleMotion.kt`
- Modify: `artifacts/apple_ui_build/src/AppleTokens.kt`
- Modify: `artifacts/apple_ui_build/test/AppleMotionTest.kt`

**Interfaces:**
- Produces in `AppleMotion.kt`:
  - `enum class BrowseTransitionKind { PUSH, POP, SWIPE_POP_NONE, TAB_MICRO_LIFT, CROSSFADE }`
  - `AppleMotion.applySheetOvershootRubberband(rawProgress: Float, dimension: Float = 0.25f): Float`
  - `AppleMotion.classifyBrowseTransition(prevTab: AppleNavTab, nextTab: AppleNavTab, prevSearch: Boolean, nextSearch: Boolean, prevDepth: Int, nextDepth: Int, poppedBySwipe: Boolean): BrowseTransitionKind`
  - `AppleMotion.shouldInterceptBack(expansionValue: Float, expansionTarget: Float, stackDepth: Int, isSearchActive: Boolean): Boolean`
  - `AppleMotion.isReduceMotionEnabled(animatorDurationScale: Float): Boolean`
- Produces in `AppleTokens.kt` (`ApplePalette`):
  - `BrandRedOnPill = Color(0xFFFF6174)`
  - `SolidPillActiveCapsule = Color(0xFF303033)`
  - `SheetBackdropScrim = Color(0x5C000000)` (`36%` black)
  - `VibrancyTertiary = Color(0x80FFFFFF)` (`50%`)
  - `VibrancyMuted = Color(0x61FFFFFF)` (`38%`)

- [ ] **Step 1: Add unit tests to `AppleMotionTest.kt`**
  Add tests asserting:
  - `applySheetOvershootRubberband_preservesInRangeAndResistsBothEnds` (`0.5f -> 0.5f`, `1.2f` in `(1.0f, 1.15f)`, `-0.2f` in `(-0.15f, 0.0f)`).
  - `classifyBrowseTransition_crossTabNeverSlidesEvenWhenDepthChanges` (`Home` depth 2 → `Library` depth 1 returns `TAB_MICRO_LIFT`; `Library` depth 1 → `Home` depth 2 returns `TAB_MICRO_LIFT`; Search toggle returns `TAB_MICRO_LIFT`).
  - `classifyBrowseTransition_sameTabPushPopAndSwipeSuppression` (same tab 1→2 returns `PUSH`, 2→1 with `poppedBySwipe=false` returns `POP`, 2→1 with `poppedBySwipe=true` returns `SWIPE_POP_NONE`).
  - `shouldInterceptBack_catchesInFlightOpeningSheet` (`expansionValue = 0.01f, expansionTarget = 1.0f, stackDepth = 1, isSearchActive = false` returns `true`; all idle returns `false`).
  - `isReduceMotionEnabled_trueOnlyWhenScaleZeroOrNegative` (`0f -> true`, `1f -> false`).

- [ ] **Step 2: Implement helpers in `AppleMotion.kt` and update tokens in `AppleTokens.kt`**
  Implement the four pure functions in `AppleMotion` and update the five `ApplePalette` values in `AppleTokens.kt`.

- [ ] **Step 3: Verify contrast math & syntax**
  Run the WCAG 2.2 AA contrast Python check confirming `BrandRedOnPill` on `SolidPillActiveCapsule` ≥ `4.5:1`, `VibrancyTertiary` on dark surfaces ≥ `4.5:1`, and `VibrancyMuted` on `#000000`/`BackdropBase` ≥ `3.0:1`.

---

### Task 2: Bottom Chrome `Animatable` Tab Scrub & Pill Accent Contrast

**Files:**
- Modify: `artifacts/apple_ui_build/src/AppleMorphingBottomChrome.kt`

**Interfaces:**
- Consumes: `ApplePalette.BrandRedOnPill`, `ApplePalette.SolidPillActiveCapsule` from Task 1.
- Produces: Continuous `Animatable`-backed `tabCapsuleAnimatable` with zero release jump on fast flicks.

- [ ] **Step 1: Replace `animateFloatAsState` tab index with `Animatable`**
  In `AppleMorphingBottomChrome`:
  - Replace `animatedTabIndex` / `displayTabIndex` with `val tabCapsuleIndex = remember { Animatable(selectedIndex.toFloat()) }`.
  - Add `LaunchedEffect(selectedIndex, isScrubbingTab)` that animates `tabCapsuleIndex.animateTo(selectedIndex.toFloat(), AppleMotion.springSpec(1.0f, 0.26f))` when `!isScrubbingTab`.
  - Inside `onDragStart` and `onHorizontalDrag`, call `scope.launch { tabCapsuleIndex.snapTo(idxF) }` (using `rememberCoroutineScope()`).
  - Read `tabCapsuleIndex.value` in `.offset { IntOffset((tabCapsuleIndex.value * slotWidthPx).roundToInt(), 0) }`.

- [ ] **Step 2: Apply `ApplePalette.BrandRedOnPill` on pill-hosted active icons & labels**
  Update active tab icon tint, active tab `10.sp` label color, collapsed active-tab icon tint, and active Search pill icon tint to `ApplePalette.BrandRedOnPill`.

---

### Task 3: Receding Browse Depth, Micro-Lift Cross-Tab Switch, Swipe-Back Fix & Mini-Player Rubber-Band

**Files:**
- Modify: `artifacts/apple_ui_build/src/AppleAdaptiveShell.kt`

**Interfaces:**
- Consumes: `AppleMotion.applySheetOvershootRubberband`, `AppleMotion.classifyBrowseTransition`, `AppleMotion.shouldInterceptBack`, `AppleMotion.isReduceMotionEnabled`, `ApplePalette.SheetBackdropScrim` from Task 1.
- Passes `reduceMotion: Boolean` to `AppleNowPlayingOverlay` (consumed in Task 4).

- [ ] **Step 1: Wire `reduceMotion`, receding depth scrim, mini-player rubber-band, and `BackHandler`**
  - Compute `val reduceMotion = AppleMotion.isReduceMotionEnabled(animatorDurationScale)`.
  - On `COMPACT_PHONE` browse shell container:
    - When `!reduceMotion`: `bgScale = 1f - 0.06f * clamped`, `bgCorner = (clamped * 16f).dp`.
    - When `reduceMotion`: `bgScale = 1f`, `bgCorner = 0.dp`.
    - Overlay a non-clickable `Box` with `ApplePalette.SheetBackdropScrim.copy(alpha = 0.36f * clamped)` when `clamped > 0.004f`.
  - In `onMiniPlayerDragDelta`: replace `(expansion.value - dragY / fullHeightPx).coerceIn(0f, 1.05f)` with `AppleMotion.applySheetOvershootRubberband(expansion.value - dragY / fullHeightPx)`.
  - In `BackHandler`: gate `enabled` with `AppleMotion.shouldInterceptBack(expansion.value, expansion.targetValue, activeStack.size, isSearchActive)`, and collapse sheet when `expansion.value > 0.05f || expansion.targetValue > 0.5f`.
  - Pass `reduceMotion = reduceMotion` to `AppleNowPlayingOverlay` and `BrowseRouteHost`.

- [ ] **Step 2: Fix `BrowseRouteHost` cross-tab transition & swipe-back double-pop**
  - Define private `data class BrowseTransitionKey(val tab: AppleNavTab, val isSearchActive: Boolean, val depth: Int, val route: BrowseRoute)`.
  - Maintain `var poppedBySwipe by remember { mutableStateOf(false) }`.
  - In swipe-back `onDragEnd` when `shouldPop`: set `poppedBySwipe = true`, call `onPopRoute()`, snap `swipeOffsetX` to `0f`. Reset `poppedBySwipe = false` in `LaunchedEffect(routeStack.size, activeRoute, selectedTab, isSearchActive)`.
  - Key `AnimatedContent` on `BrowseTransitionKey(selectedTab, isSearchActive, routeStack.size, if (isSearchActive) BrowseRoute.TabRoot else activeRoute)`.
  - Classify transition via `AppleMotion.classifyBrowseTransition(...)`:
    - `SWIPE_POP_NONE` → `EnterTransition.None togetherWith ExitTransition.None`.
    - `PUSH` / `POP` → horizontal spring slide (`1.0f, 0.35s`) when `!reduceMotion`, else `fadeIn(tween(180)) togetherWith fadeOut(tween(140))`.
    - `TAB_MICRO_LIFT` → `(fadeIn(tween(180)) + slideInVertically(tween(180)) { with(density) { 8.dp.roundToPx() } }) togetherWith fadeOut(tween(140))` when `!reduceMotion`, else pure fade.
    - `CROSSFADE` → `fadeIn(tween(160)) togetherWith fadeOut(tween(120))`.

---

### Task 4: Measured Artwork Handoff, `onPreScroll` Reversal & Reduce Motion in Now Playing

**Files:**
- Modify: `artifacts/apple_ui_build/src/AppleNowPlayingSheet.kt`

**Interfaces:**
- Consumes: `reduceMotion: Boolean` parameter from Task 3 and `AppleMotion.applySheetOvershootRubberband` from Task 1.

- [ ] **Step 1: Add `reduceMotion: Boolean = false` to `AppleNowPlayingOverlay` and handle dissolve fallback**
  - When `reduceMotion` is true: position container at full viewport (`0, 0`, `fullWidthPx × fullHeightPx`, `0.dp` corners) with `.alpha(progress)`, skip flying artwork, and render resting artwork at `alpha = 1f`.

- [ ] **Step 2: Measure resting artwork `boundsInRoot()` & match paused `artScale`**
  - Hold `var restingArtRect by remember { mutableStateOf(Rect.Zero) }`.
  - Compute `artScale` at the overlay level (`animateFloatAsState(if (isPlaying) 1.0f else 0.88f, AppleMotion.springSpec(0.84f, 0.38f))`) so both resting and flying artwork share the exact scale.
  - Attach `.onGloballyPositioned { coords -> restingArtRect = coords.boundsInRoot() }` to the resting artwork `EditorialArtwork`.
  - In the flying artwork block (`!reduceMotion && hasMeasuredMini && miniArtRect != Rect.Zero && progress < 0.98f && mode == PlayerMode.ARTWORK && !hasPortraitPoster`):
    - Use `restingArtRect` when non-zero for `targetLeft`, `targetTop`, `targetWidth`, `targetHeight` (fallback to centered `adaptiveArtSize` at `126.dp` if `Rect.Zero`).
    - Apply `artScale` to the target dimensions (or `lerp(1f, artScale, progress)` via `graphicsLayer`) so the `progress == 0.98f` swap is pixel-identical whether playing or paused.

- [ ] **Step 3: Override `onPreScroll` in `sheetDismissNestedScroll` & reuse rubber-band helper**
  - In `sheetDismissNestedScroll`: override `onPreScroll(available: Offset, source: NestedScrollSource): Offset`:
    - When `available.y < 0f && source == NestedScrollSource.UserInput && expansion.value < 0.999f`: compute `next = (expansion.value - available.y / fullHeightPx).coerceAtMost(1f)`, `scope.launch { expansion.snapTo(next) }`, and return `Offset(0f, available.y)`.
  - In sheet `onVerticalDrag`: replace inline `when` block with `AppleMotion.applySheetOvershootRubberband(expansion.value + deltaProgress)`.

---

### Task 5: Audit, Commit to `feat/apple-music-fluid-ui`, CI & Pixel 8a Verification

**Files:**
- Verify all modified files in `artifacts/apple_ui_build/src/` and `artifacts/apple_ui_build/test/`.

- [ ] **Step 1: Run static verification in VM**
  - Run `python3 skills/user/no-slop-design/scripts/slop_lint.py artifacts/apple_ui_build/src/` → expect `SLOP GRADE: A (0.0)`.
  - Verify zero inline `Color(0x...)` outside `AppleTokens.kt`.
  - Verify WCAG 2.2 AA contrast script passes all modified token pairs.

- [ ] **Step 2: Commit & push via Android Termux MCP (or GitHub CI)**
  - Sync updated Kotlin files + design/plan docs to `feat/apple-music-fluid-ui`, commit, push, wait for GitHub Actions CI (`AppleMotionTest` + Debug APK) to pass green.

- [ ] **Step 3: Install & verify on Pixel 8a**
  - Install updated `app-debug.apk` on Pixel 8a, launch `MainActivity`, verify zero crashes and clean process health.
