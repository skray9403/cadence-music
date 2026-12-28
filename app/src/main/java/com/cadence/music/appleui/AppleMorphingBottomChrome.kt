package com.cadence.music.appleui

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import com.cadence.music.R

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.filled.House
import com.slapps.cupertino.icons.outlined.DotRadiowavesLeftAndRight
import com.slapps.cupertino.icons.outlined.Grid
import com.slapps.cupertino.icons.outlined.MagnifyingGlass
import com.slapps.cupertino.icons.outlined.MusicNoteList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val BOUNDS_EPSILON_PX = 1f
private const val SHEET_BOUNDS_FREEZE_PROGRESS = 0.01f
private const val MAX_SWIPE_FEEDBACK_PX = 24f

private enum class MiniDragAxis { UNDECIDED, HORIZONTAL, VERTICAL }

private fun Rect.isValidAnchor(): Boolean =
    this != Rect.Zero &&
        width > BOUNDS_EPSILON_PX &&
        height > BOUNDS_EPSILON_PX &&
        left.isFinite() &&
        top.isFinite() &&
        right.isFinite() &&
        bottom.isFinite()

private fun Rect.differsFrom(other: Rect?, epsilonPx: Float = BOUNDS_EPSILON_PX): Boolean {
    if (other == null) return true
    return abs(left - other.left) > epsilonPx ||
        abs(top - other.top) > epsilonPx ||
        abs(right - other.right) > epsilonPx ||
        abs(bottom - other.bottom) > epsilonPx
}

fun tabIcon(tab: AppleNavTab): ImageVector = when (tab) {
    AppleNavTab.Home -> CupertinoIcons.Filled.House
    AppleNavTab.New -> CupertinoIcons.Outlined.Grid
    AppleNavTab.Radio -> CupertinoIcons.Outlined.DotRadiowavesLeftAndRight
    AppleNavTab.Library -> CupertinoIcons.Outlined.MusicNoteList
}

/**
 * Elevated 2-row <-> 1-row 3-pill morphing bottom chrome (optional blur-only Haze, zero glass shaders):
 * - Zero per-frame composition reads: morph and tab capsule animations execute strictly in layout/draw phases
 * - Sliding active capsule inside the 4-tab pill with 1:1 press-and-drag scrubbing + haptic tick
 * - Axis-locked unified gesture handler for MiniPlayer horizontal swipe-to-skip and vertical drag-up-to-expand
 * - >= 48dp touch targets for Play/Pause and Next controls
 * - Jitter-free miniPillRect / miniArtRect reporting (> 1px delta, ignores Rect.Zero & expanding sheet)
 */
@Composable
fun AppleMorphingBottomChrome(
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    onSelectTab: (AppleNavTab) -> Unit,
    onSearchClick: () -> Unit,
    currentTrack: AppleTrack,
    isPlaying: Boolean,
    expansionProvider: () -> Float,
    reduceMotion: Boolean = false,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit = {},
    onExpandPlayer: () -> Unit,
    onMiniPlayerDragStart: () -> Unit,
    onMiniPlayerDragDelta: (Float) -> Unit,
    onMiniPlayerDragEnd: (Float) -> Unit,
    onMiniPillBoundsChanged: (Rect) -> Unit,
    onMiniArtBoundsChanged: (Rect) -> Unit,
    isCollapsed: Boolean,
    onRestoreTabs: () -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // Keep latest callbacks/state for long-lived pointerInput coroutines without restarting mid-gesture
    val latestSelectedTab by rememberUpdatedState(selectedTab)
    val latestIsSearchActive by rememberUpdatedState(isSearchActive)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrev by rememberUpdatedState(onSkipPrev)
    val latestOnMiniDragStart by rememberUpdatedState(onMiniPlayerDragStart)
    val latestOnMiniDragDelta by rememberUpdatedState(onMiniPlayerDragDelta)
    val latestOnMiniDragEnd by rememberUpdatedState(onMiniPlayerDragEnd)
    val latestExpansionProvider by rememberUpdatedState(expansionProvider)
    val latestOnMiniPillBoundsChanged by rememberUpdatedState(onMiniPillBoundsChanged)
    val latestOnMiniArtBoundsChanged by rememberUpdatedState(onMiniArtBoundsChanged)

    // Last-emitted anchor bounds refs (no State read/write -> zero recomposition)
    val lastPillBoundsRef = remember { arrayOfNulls<Rect>(1) }
    val lastArtBoundsRef = remember { arrayOfNulls<Rect>(1) }

    // Critically damped morph spring — keep as State<Float> so composition never reads per-frame values
    val morphState = animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(dampingRatio = 1.0f, responseSec = 0.36f),
        label = "bottom_chrome_morph"
    )

    // Derived threshold booleans recompose only once when crossing visibility cutoffs
    val showExpandedTabs by remember {
        derivedStateOf { (1f - morphState.value * 2.1f) > 0.01f }
    }
    val showCollapsedIcon by remember {
        derivedStateOf { ((morphState.value - 0.45f) * 2.1f) > 0.01f }
    }
    val showArtist by remember {
        derivedStateOf { morphState.value < 0.45f }
    }
    val showNextButton by remember {
        derivedStateOf { (1f - morphState.value * 2.2f) > 0.02f }
    }

    // Sliding tab capsule state: single Animatable snapped 1:1 during drag, sprung on release (layout phase only)
    val tabs = AppleNavTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    var isScrubbingTab by remember { mutableStateOf(false) }
    val tabCapsuleAnim = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, isScrubbingTab, reduceMotion) {
        if (!isScrubbingTab) {
            if (reduceMotion) {
                tabCapsuleAnim.snapTo(selectedIndex.toFloat())
            } else {
                tabCapsuleAnim.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = AppleMotion.springSpec(1.0f, 0.26f)
                )
            }
        }
    }
    val capsuleLiftScaleState = animateFloatAsState(
        targetValue = if (isScrubbingTab && !reduceMotion) 1.05f else 1f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
        label = "tab_capsule_lift"
    )

    // Subtle GPU-only swipe feedback offset for MiniPlayer horizontal skip
    val swipeFeedbackPx = remember { Animatable(0f) }

    Box(modifier = modifier.fillMaxWidth()) {
        // Bottom edge fade scrim eliminates scrolling list bleed behind floating pills
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(AppleRuler.BottomScrimHeight)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to ApplePalette.BottomScrimMid,
                        1.0f to ApplePalette.BottomScrimSolid
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(AppleRuler.NavPillHeight + AppleRuler.MiniPlayerExpandedHeight + AppleRuler.MiniPlayerRowGap)
        ) {
            val totalWidth = maxWidth
            val circleSize = AppleRuler.NavPillHeight // 56.dp
            val gap = AppleRuler.NavSearchGap // 10.dp
            val expandedTabWidth = (totalWidth - circleSize - gap).coerceAtLeast(circleSize)

            val totalWidthPx = with(density) { totalWidth.toPx() }
            val circleSizePx = with(density) { circleSize.toPx() }
            val gapPx = with(density) { gap.toPx() }
            val expandedTabWidthPx = with(density) { expandedTabWidth.toPx() }
            val miniExpandedHeightPx = with(density) { AppleRuler.MiniPlayerExpandedHeight.toPx() }
            val miniRowGapPx = with(density) { AppleRuler.MiniPlayerRowGap.toPx() }
            val miniExpandedArtPx = with(density) { 38.dp.toPx() }
            val miniCollapsedArtPx = with(density) { 34.dp.toPx() }
            val miniExpandedArtRadiusPx = with(density) { 7.dp.toPx() }
            val miniCollapsedArtRadiusPx = with(density) { 17.dp.toPx() }
            val nextButtonExpandedWidthPx = with(density) { 48.dp.toPx() }
            val miniCollapsedWidthPx = (totalWidthPx - (circleSizePx + gapPx) * 2f)
                .coerceAtLeast(with(density) { 120.dp.toPx() })

            val pillClipPath = remember { Path() }
            val artClipPath = remember { Path() }

            val chromeSlideDistancePx = circleSizePx + with(density) { 40.dp.toPx() }

            // 1. Left 4-Tab Pill (morphs from 4-tab capsule -> 56dp active-tab circle via GPU clip mask, zero relayout)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(expandedTabWidth)
                    .height(circleSize)
                    .graphicsLayer {
                        val exp = latestExpansionProvider()
                        translationY = AppleSheetMotion.computeBottomChromeSlideDownPx(
                            progress = exp,
                            chromeSlideDistancePx = chromeSlideDistancePx,
                            reduceMotion = reduceMotion,
                        )
                        alpha = (1f - exp / AppleSheetMotion.BOTTOM_CHROME_SLIDE_END_PROGRESS).coerceIn(0f, 1f)
                    }
                    .drawWithCache {
                        val borderStroke = Stroke(width = 1.dp.toPx())
                        val fallbackFill = ApplePalette.FloatingTranslucentBar
                        val borderColor = ApplePalette.SolidPillBorder
                        onDrawWithContent {
                            val m = morphState.value
                            val currentWidthPx = (expandedTabWidthPx + (circleSizePx - expandedTabWidthPx) * m)
                                .coerceIn(size.height, size.width)
                            val radiusPx = size.height * 0.5f
                            pillClipPath.rewind()
                            pillClipPath.addRoundRect(
                                RoundRect(
                                    left = 0f,
                                    top = 0f,
                                    right = currentWidthPx,
                                    bottom = size.height,
                                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                                )
                            )
                            clipPath(pillClipPath) {
                                if (hazeState == null) {
                                    drawRect(color = fallbackFill)
                                }
                                this@onDrawWithContent.drawContent()
                            }
                            drawRoundRect(
                                color = borderColor,
                                topLeft = Offset.Zero,
                                size = Size(currentWidthPx, size.height),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                style = borderStroke,
                            )
                        }
                    }
                    .clickable(enabled = isCollapsed) { if (latestExpansionProvider() <= 0.05f) onRestoreTabs() },
                contentAlignment = Alignment.CenterStart
            ) {
                if (hazeState != null) {
                    Box(
                        modifier = Modifier
                            .layout { measurable, _ ->
                                val m = morphState.value
                                val minW = circleSizePx.roundToInt().coerceAtLeast(1)
                                val maxW = expandedTabWidthPx.roundToInt().coerceAtLeast(minW)
                                val w = kotlin.math.ceil(
                                    expandedTabWidthPx + (circleSizePx - expandedTabWidthPx) * m
                                ).toInt().coerceIn(minW, maxW)
                                val h = kotlin.math.ceil(circleSizePx).toInt().coerceAtLeast(1)
                                val placeable = measurable.measure(Constraints.fixed(w, h))
                                layout(w, h) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .hazeEffect(state = hazeState, style = AppleChromePillHazeStyle)
                    )
                }
                // Expanded 4-tab row with sliding active capsule + 1:1 press-and-drag scrubbing
                if (showExpandedTabs) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                            .graphicsLayer {
                                alpha = (1f - morphState.value * 2.1f).coerceIn(0f, 1f)
                            }
                            .pointerInput(isCollapsed) {
                                if (isCollapsed) return@pointerInput
                                val tabCount = tabs.size
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isScrubbingTab = true
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val idxF = ((offset.x / w) * tabCount - 0.5f)
                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                        scope.launch { tabCapsuleAnim.snapTo(idxF) }
                                        val target = tabs[idxF.roundToInt().coerceIn(0, tabCount - 1)]
                                        if (target != latestSelectedTab || latestIsSearchActive) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSelectTab(target)
                                        }
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val idxF = ((change.position.x / w) * tabCount - 0.5f)
                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                        scope.launch { tabCapsuleAnim.snapTo(idxF) }
                                        val target = tabs[idxF.roundToInt().coerceIn(0, tabCount - 1)]
                                        if (target != latestSelectedTab || latestIsSearchActive) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnSelectTab(target)
                                        }
                                    },
                                    onDragEnd = { isScrubbingTab = false },
                                    onDragCancel = { isScrubbingTab = false }
                                )
                            }
                    ) {
                        val slotWidth = maxWidth / tabs.size
                        val slotWidthPx = with(density) { slotWidth.toPx() }

                        // Single sliding active capsule indicator (layout + draw phase only)
                        if (!isSearchActive) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset((tabCapsuleAnim.value * slotWidthPx).roundToInt(), 0) }
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        val s = capsuleLiftScaleState.value
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(CircleShape)
                                    .background(ApplePalette.SolidPillActiveCapsule)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabs.forEach { tab ->
                                val selected = !isSearchActive && tab == selectedTab
                                val interaction = remember { MutableInteractionSource() }
                                val pressed by interaction.collectIsPressedAsState()
                                val pressScaleState = animateFloatAsState(
                                    targetValue = if (pressed && !reduceMotion) 0.94f else 1f,
                                    animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
                                    label = "tab_press"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            val s = pressScaleState.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clip(CircleShape)
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null
                                        ) { onSelectTab(tab) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = tabIcon(tab),
                                            contentDescription = tab.label,
                                            tint = if (selected) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Text(
                                            text = tab.label,
                                            color = if (selected) ApplePalette.BrandRedOnPill else ApplePalette.VibrancySecondary,
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Collapsed single active-tab icon (centered in the left 56dp circle)
                if (showCollapsedIcon) {
                    Box(
                        modifier = Modifier.size(circleSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tabIcon(selectedTab),
                            contentDescription = "Expand navigation",
                            tint = ApplePalette.BrandRedOnPill,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    alpha = ((morphState.value - 0.45f) * 2.1f).coerceIn(0f, 1f)
                                }
                        )
                    }
                }
            }

            // 2. Right Detached Circular Search Pill (anchored)
            val searchInteraction = remember { MutableInteractionSource() }
            val searchPressed by searchInteraction.collectIsPressedAsState()
            val searchScaleState = animateFloatAsState(
                targetValue = if (searchPressed && !reduceMotion) 0.92f else 1f,
                animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
                label = "search_press"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(circleSize)
                    .graphicsLayer {
                        val s = searchScaleState.value
                        val exp = latestExpansionProvider()
                        scaleX = s
                        scaleY = s
                        translationY = AppleSheetMotion.computeBottomChromeSlideDownPx(
                            progress = exp,
                            chromeSlideDistancePx = chromeSlideDistancePx,
                            reduceMotion = reduceMotion,
                        )
                        alpha = (1f - exp / AppleSheetMotion.BOTTOM_CHROME_SLIDE_END_PROGRESS).coerceIn(0f, 1f)
                    }
                    .shadow(
                        14.dp,
                        CircleShape,
                        ambientColor = ApplePalette.ShadowAmbient,
                        spotColor = ApplePalette.ShadowAmbient
                    )
                    .clip(CircleShape)
                    .then(
                        if (hazeState != null && !isSearchActive) {
                            Modifier.hazeEffect(state = hazeState, style = AppleChromeSearchFabHazeStyle)
                        } else {
                            Modifier.background(
                                if (isSearchActive) ApplePalette.SolidPillActiveCapsule else ApplePalette.SolidPillDark
                            )
                        }
                    )
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null
                    ) { if (latestExpansionProvider() <= 0.05f) onSearchClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CupertinoIcons.Outlined.MagnifyingGlass,
                    contentDescription = "Search",
                    tint = if (isSearchActive) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }

            // 3. Solid Non-Glass Mini-Player Pill (drops from Row 1 into Row 2 center gap on scroll)
            val miniInteraction = remember { MutableInteractionSource() }
            val miniPressed by miniInteraction.collectIsPressedAsState()
            val miniScaleState = animateFloatAsState(
                targetValue = if (miniPressed && !reduceMotion) 0.98f else 1f,
                animationSpec = if (reduceMotion) snap() else AppleMotion.PressSpring,
                label = "mini_press"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    // Layout-phase position: zero recomposition per morph frame
                    .offset {
                        val m = morphState.value
                        val x = ((circleSizePx + gapPx) * m).roundToInt()
                        val y = (-(circleSizePx + miniRowGapPx) * (1f - m)).roundToInt()
                        IntOffset(x, y)
                    }
                    // Layout-phase sizing: zero recomposition per morph frame
                    .layout { measurable, _ ->
                        val m = morphState.value
                        val w = (totalWidthPx + (miniCollapsedWidthPx - totalWidthPx) * m)
                            .roundToInt()
                            .coerceAtLeast(0)
                        val h = (miniExpandedHeightPx + (circleSizePx - miniExpandedHeightPx) * m)
                            .roundToInt()
                            .coerceAtLeast(0)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(w, h) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .onGloballyPositioned { coords ->
                        if (latestExpansionProvider() > SHEET_BOUNDS_FREEZE_PROGRESS) return@onGloballyPositioned
                        val rect = coords.boundsInRoot()
                        if (rect.isValidAnchor() && rect.differsFrom(lastPillBoundsRef[0])) {
                            lastPillBoundsRef[0] = rect
                            latestOnMiniPillBoundsChanged(rect)
                        }
                    }
                    .graphicsLayer {
                        val s = miniScaleState.value
                        scaleX = s
                        scaleY = s
                        alpha = AppleSheetMotion.computeMiniPlayerHandoffAlpha(latestExpansionProvider())
                    }
                    .shadow(
                        16.dp,
                        CircleShape,
                        ambientColor = ApplePalette.ShadowElevated,
                        spotColor = ApplePalette.ShadowElevated
                    )
                    .clip(CircleShape)
                    .then(
                        if (hazeState != null) {
                            Modifier.hazeEffect(state = hazeState, style = AppleChromeMiniHazeStyle)
                        } else {
                            Modifier.background(ApplePalette.FloatingTranslucentMini)
                        }
                    )
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .semantics { contentDescription = "Open Now Playing" }
                    // Unified axis-locked drag gesture: zero race between vertical expand and horizontal swipe-to-skip
                    .pointerInput(Unit) {
                        val touchSlop = viewConfiguration.touchSlop
                        val swipeThresholdPx = AppleSheetMotion.SWIPE_SKIP_THRESHOLD_DP.dp.toPx()
                        val tracker = VelocityTracker()

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var axis = MiniDragAxis.UNDECIDED
                            var totalDx = 0f
                            var totalDy = 0f
                            var verticalStarted = false
                            tracker.resetTracking()
                            tracker.addPosition(down.uptimeMillis, down.position)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                                if (!change.pressed) {
                                    when (axis) {
                                        MiniDragAxis.VERTICAL -> {
                                            if (verticalStarted) {
                                                latestOnMiniDragEnd(tracker.calculateVelocity().y)
                                            }
                                        }
                                        MiniDragAxis.HORIZONTAL -> {
                                            val direction = AppleSheetMotion.resolveHorizontalSwipeSkip(
                                                totalDragX = totalDx,
                                                velocityX = tracker.calculateVelocity().x,
                                                thresholdPx = swipeThresholdPx,
                                            )
                                            when (direction) {
                                                AppleSheetMotion.SwipeSkipDirection.NEXT -> {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    latestOnSkipNext()
                                                }
                                                AppleSheetMotion.SwipeSkipDirection.PREVIOUS -> {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    latestOnSkipPrev()
                                                }
                                                AppleSheetMotion.SwipeSkipDirection.NONE -> Unit
                                            }
                                            if (swipeFeedbackPx.value != 0f) {
                                                scope.launch {
                                                    if (reduceMotion) {
                                                        swipeFeedbackPx.snapTo(0f)
                                                    } else {
                                                        swipeFeedbackPx.animateTo(
                                                            0f,
                                                            AppleMotion.springSpec(1.0f, 0.24f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        MiniDragAxis.UNDECIDED -> Unit
                                    }
                                    break
                                }

                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y
                                tracker.addPosition(change.uptimeMillis, change.position)

                                if (axis == MiniDragAxis.UNDECIDED) {
                                    if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                        axis = if (abs(totalDy) >= abs(totalDx)) {
                                            MiniDragAxis.VERTICAL
                                        } else {
                                            MiniDragAxis.HORIZONTAL
                                        }
                                        if (axis == MiniDragAxis.VERTICAL) {
                                            verticalStarted = true
                                            latestOnMiniDragStart()
                                            change.consume()
                                            latestOnMiniDragDelta(totalDy)
                                        } else {
                                            change.consume()
                                            if (!reduceMotion) {
                                                val visualDx = (totalDx * 0.28f)
                                                    .coerceIn(-MAX_SWIPE_FEEDBACK_PX, MAX_SWIPE_FEEDBACK_PX)
                                                scope.launch { swipeFeedbackPx.snapTo(visualDx) }
                                            }
                                        }
                                    }
                                } else if (axis == MiniDragAxis.VERTICAL) {
                                    if (change.isConsumed) {
                                        latestOnMiniDragEnd(0f)
                                        verticalStarted = false
                                        break
                                    }
                                    change.consume()
                                    latestOnMiniDragDelta(delta.y)
                                } else {
                                    if (change.isConsumed) {
                                        if (swipeFeedbackPx.value != 0f) {
                                            scope.launch { swipeFeedbackPx.snapTo(0f) }
                                        }
                                        break
                                    }
                                    change.consume()
                                    if (!reduceMotion) {
                                        val visualDx = (totalDx * 0.28f)
                                            .coerceIn(-MAX_SWIPE_FEEDBACK_PX, MAX_SWIPE_FEEDBACK_PX)
                                        scope.launch { swipeFeedbackPx.snapTo(visualDx) }
                                    }
                                }
                            }
                        }
                    }
                    .clickable(
                        interactionSource = miniInteraction,
                        indication = null
                    ) { onExpandPlayer() }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = swipeFeedbackPx.value
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Layout-phase sized + draw-phase corner-radius-morphed artwork (zero recomposition)
                    EditorialArtwork(
                        track = currentTrack,
                        cornerRadius = 0.dp,
                        modifier = Modifier
                            .layout { measurable, _ ->
                                val m = morphState.value
                                val artPx = (miniExpandedArtPx + (miniCollapsedArtPx - miniExpandedArtPx) * m)
                                    .roundToInt()
                                    .coerceAtLeast(0)
                                val placeable = measurable.measure(Constraints.fixed(artPx, artPx))
                                layout(artPx, artPx) {
                                    placeable.placeRelative(0, 0)
                                }
                            }
                            .drawWithCache {
                                val borderStroke = Stroke(width = 0.5.dp.toPx())
                                val borderColor = ApplePalette.SpecularBorder
                                onDrawWithContent {
                                    val m = morphState.value
                                    val r = miniExpandedArtRadiusPx +
                                        (miniCollapsedArtRadiusPx - miniExpandedArtRadiusPx) * m
                                    artClipPath.rewind()
                                    artClipPath.addRoundRect(
                                        RoundRect(
                                            left = 0f,
                                            top = 0f,
                                            right = size.width,
                                            bottom = size.height,
                                            cornerRadius = CornerRadius(r, r),
                                        )
                                    )
                                    clipPath(artClipPath) {
                                        this@onDrawWithContent.drawContent()
                                    }
                                    drawRoundRect(
                                        color = borderColor,
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = CornerRadius(r, r),
                                        style = borderStroke,
                                    )
                                }
                            }
                            .onGloballyPositioned { coords ->
                                if (latestExpansionProvider() > SHEET_BOUNDS_FREEZE_PROGRESS) return@onGloballyPositioned
                                val rect = coords.boundsInRoot()
                                if (rect.isValidAnchor() && rect.differsFrom(lastArtBoundsRef[0])) {
                                    lastArtBoundsRef[0] = rect
                                    latestOnMiniArtBoundsChanged(rect)
                                }
                            }
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showArtist) {
                            Text(
                                text = currentTrack.artist,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.graphicsLayer {
                                    alpha = (1f - morphState.value * 2.5f).coerceIn(0f, 1f)
                                }
                            )
                        }
                    }
                    // 48dp accessible hit target for Play/Pause
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTogglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (reduceMotion) {
                            Icon(
                                imageVector = if (isPlaying) AppleVectorIcons.Pause else AppleVectorIcons.Play,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            val miniAvd = AnimatedImageVector.animatedVectorResource(R.drawable.avd_play_to_pause)
                            val miniPainter = rememberAnimatedVectorPainter(miniAvd, atEnd = isPlaying)
                            Icon(
                                painter = miniPainter,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (showNextButton) {
                        Box(
                            modifier = Modifier
                                // Layout-phase width collapse to 48dp target when expanded
                                .layout { measurable, constraints ->
                                    val nextAlpha = (1f - morphState.value * 2.2f).coerceIn(0f, 1f)
                                    val w = (nextButtonExpandedWidthPx * nextAlpha)
                                        .roundToInt()
                                        .coerceAtLeast(0)
                                    val h = constraints.maxHeight
                                    val placeable = measurable.measure(Constraints.fixed(w, h))
                                    layout(w, h) {
                                        placeable.placeRelative(0, 0)
                                    }
                                }
                                .fillMaxHeight()
                                .graphicsLayer {
                                    val nextAlpha = (1f - morphState.value * 2.2f).coerceIn(0f, 1f)
                                    alpha = nextAlpha
                                    scaleX = 0.7f + 0.3f * nextAlpha
                                    scaleY = 0.7f + 0.3f * nextAlpha
                                }
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onSkipNext() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.Forward,
                                contentDescription = "Next",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(width = 24.dp, height = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private val AppleChromePillHazeStyle = HazeStyle(
    backgroundColor = ApplePalette.DarkBackground,
    tint = HazeTint(ApplePalette.DarkSurface.copy(alpha = 0.68f)),
    blurRadius = 22.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(ApplePalette.FloatingTranslucentBar),
)

private val AppleChromeSearchFabHazeStyle = HazeStyle(
    backgroundColor = ApplePalette.DarkBackground,
    tint = HazeTint(ApplePalette.SolidPillDark.copy(alpha = 0.72f)),
    blurRadius = 22.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(ApplePalette.SolidPillDark),
)

private val AppleChromeMiniHazeStyle = HazeStyle(
    backgroundColor = ApplePalette.DarkBackground,
    tint = HazeTint(ApplePalette.DarkSurface.copy(alpha = 0.72f)),
    blurRadius = 22.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(ApplePalette.FloatingTranslucentMini),
)
