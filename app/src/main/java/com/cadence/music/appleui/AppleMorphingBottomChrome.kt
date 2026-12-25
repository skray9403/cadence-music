package com.cadence.music.appleui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

fun tabIcon(tab: AppleNavTab): ImageVector = when (tab) {
    AppleNavTab.Home -> Icons.Rounded.Home
    AppleNavTab.New -> Icons.Rounded.GridView
    AppleNavTab.Radio -> Icons.Rounded.Podcasts
    AppleNavTab.Library -> Icons.Rounded.LibraryMusic
}

/**
 * Crisp solid elevated 2-row <-> 1-row 3-pill morphing bottom chrome (zero Haze/glass):
 * - Sliding active capsule inside the 4-tab pill with Apple-style 1:1 press-and-drag scrubbing + haptic tick
 * - Interruptible state-driven expand tap (enabled = isCollapsed)
 * - Continuous lerp artwork radius, graphicsLayer Next exit, 44dp hit targets
 * - Reports exact miniPillRect / miniArtRect for shared-geometry Now Playing morph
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
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // Critically damped morph spring (no unwarranted bounce on UI chrome)
    val morph by animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = AppleMotion.springSpec(dampingRatio = 1.0f, responseSec = 0.36f),
        label = "bottom_chrome_morph"
    )

    // Sliding tab capsule state: single Animatable snapped 1:1 during drag, sprung on release (zero jump)
    val tabs = AppleNavTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    var isScrubbingTab by remember { mutableStateOf(false) }
    val tabCapsuleAnim = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex, isScrubbingTab) {
        if (!isScrubbingTab) {
            tabCapsuleAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = AppleMotion.springSpec(1.0f, 0.26f)
            )
        }
    }
    val displayTabIndex = tabCapsuleAnim.value
    val capsuleLiftScale by animateFloatAsState(
        targetValue = if (isScrubbingTab) 1.05f else 1f,
        animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
        label = "tab_capsule_lift"
    )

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

            // 1. Left 4-Tab Pill (morphs from 4-tab capsule -> 56dp active-tab circle via GPU clip mask, zero relayout)
            val expandedTabWidth = (totalWidth - circleSize - gap).coerceAtLeast(circleSize)
            val circleSizePx = with(density) { circleSize.toPx() }
            val expandedTabWidthPx = with(density) { expandedTabWidth.toPx() }
            val pillClipPath = remember { Path() }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(expandedTabWidth)
                    .height(circleSize)
                    .graphicsLayer {
                        clip = false
                    }
                    .drawWithCache {
                        val borderStroke = Stroke(width = 1.dp.toPx())
                        val fillColor = ApplePalette.FloatingTranslucentBar
                        val borderColor = ApplePalette.SolidPillBorder
                        onDrawWithContent {
                            val currentWidthPx = expandedTabWidthPx + (circleSizePx - expandedTabWidthPx) * morph
                            val radiusPx = size.height * 0.5f
                            pillClipPath.rewind()
                            pillClipPath.addRoundRect(
                                RoundRect(
                                    left = 0f,
                                    top = 0f,
                                    right = currentWidthPx.coerceIn(size.height, size.width),
                                    bottom = size.height,
                                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                                )
                            )
                            clipPath(pillClipPath) {
                                drawRect(color = fillColor)
                                this@onDrawWithContent.drawContent()
                            }
                            drawRoundRect(
                                color = borderColor,
                                topLeft = Offset.Zero,
                                size = Size(currentWidthPx.coerceIn(size.height, size.width), size.height),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                style = borderStroke,
                            )
                        }
                    }
                    .clickable(enabled = isCollapsed) { onRestoreTabs() },
                contentAlignment = Alignment.CenterStart
            ) {
                // Expanded 4-tab row with sliding active capsule + 1:1 press-and-drag scrubbing
                val tabsAlpha = (1f - morph * 2.1f).coerceIn(0f, 1f)
                if (tabsAlpha > 0.01f) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                            .graphicsLayer { alpha = tabsAlpha }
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
                                        if (target != selectedTab) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(target)
                                        }
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val idxF = ((change.position.x / w) * tabCount - 0.5f)
                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                        scope.launch { tabCapsuleAnim.snapTo(idxF) }
                                        val target = tabs[idxF.roundToInt().coerceIn(0, tabCount - 1)]
                                        if (target != selectedTab || isSearchActive) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(target)
                                        }
                                    },
                                    onDragEnd = { isScrubbingTab = false },
                                    onDragCancel = { isScrubbingTab = false }
                                )
                            }
                    ) {
                        val slotWidth = maxWidth / tabs.size
                        val slotWidthPx = with(density) { slotWidth.toPx() }

                        // Single sliding active capsule indicator
                        if (!isSearchActive) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset((displayTabIndex * slotWidthPx).roundToInt(), 0) }
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = capsuleLiftScale
                                        scaleY = capsuleLiftScale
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
                                val pressScale by animateFloatAsState(
                                    targetValue = if (pressed) 0.94f else 1f,
                                    animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
                                    label = "tab_press"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            scaleX = pressScale
                                            scaleY = pressScale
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
                val iconAlpha = ((morph - 0.45f) * 2.1f).coerceIn(0f, 1f)
                if (iconAlpha > 0.01f) {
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
                                .graphicsLayer { alpha = iconAlpha }
                        )
                    }
                }
            }

            // 2. Right Detached Circular Search Pill (anchored)
            val searchInteraction = remember { MutableInteractionSource() }
            val searchPressed by searchInteraction.collectIsPressedAsState()
            val searchScale by animateFloatAsState(
                targetValue = if (searchPressed) 0.92f else 1f,
                animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
                label = "search_press"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(circleSize)
                    .graphicsLayer {
                        scaleX = searchScale
                        scaleY = searchScale
                    }
                    .shadow(14.dp, CircleShape, ambientColor = ApplePalette.ShadowAmbient, spotColor = ApplePalette.ShadowAmbient)
                    .clip(CircleShape)
                    .background(
                        if (isSearchActive) ApplePalette.SolidPillActiveCapsule else ApplePalette.SolidPillDark
                    )
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null
                    ) { onSearchClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (isSearchActive) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }

            // 3. Solid Non-Glass Mini-Player Pill (drops from Row 1 into Row 2 center gap on scroll)
            val miniStart = lerp(0.dp, circleSize + gap, morph)
            val miniWidth = lerp(totalWidth, (totalWidth - (circleSize + gap) * 2).coerceAtLeast(120.dp), morph)
            val miniHeight = lerp(AppleRuler.MiniPlayerExpandedHeight, circleSize, morph)
            val miniYOffsetDp = lerp(-(circleSize + AppleRuler.MiniPlayerRowGap), 0.dp, morph)
            val miniArtSize = lerp(38.dp, 34.dp, morph)
            val miniArtRadius = lerp(7.dp, 17.dp, morph)
            val nextButtonAlpha = (1f - morph * 2.2f).coerceIn(0f, 1f)

            val miniInteraction = remember { MutableInteractionSource() }
            val miniPressed by miniInteraction.collectIsPressedAsState()
            val miniScale by animateFloatAsState(
                targetValue = if (miniPressed && !reduceMotion) 0.98f else 1f,
                animationSpec = AppleMotion.PressSpring,
                label = "mini_press"
            )


            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(miniStart.roundToPx(), miniYOffsetDp.roundToPx()) }
                    .width(miniWidth)
                    .height(miniHeight)
                    .onGloballyPositioned { coords ->
                        onMiniPillBoundsChanged(coords.boundsInRoot())
                    }
                    .graphicsLayer {
                        scaleX = miniScale
                        scaleY = miniScale
                        alpha = AppleSheetMotion.computeMiniPlayerDissolveAlpha(expansionProvider())
                    }
                    .shadow(16.dp, CircleShape, ambientColor = ApplePalette.ShadowElevated, spotColor = ApplePalette.ShadowElevated)
                    .clip(CircleShape)
                    .background(ApplePalette.FloatingTranslucentMini)
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = {
                                tracker.resetTracking()
                                onMiniPlayerDragStart()
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                onMiniPlayerDragDelta(dragAmount)
                            },
                            onDragEnd = {
                                onMiniPlayerDragEnd(tracker.calculateVelocity().y)
                            },
                            onDragCancel = {
                                onMiniPlayerDragEnd(0f)
                            }
                        )
                    }
                    .pointerInput(currentTrack.id) {
                        val swipeThresholdPx = AppleSheetMotion.SWIPE_SKIP_THRESHOLD_DP.dp.toPx()
                        var totalDragX = 0f
                        val hTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDragX = 0f
                                hTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDragX += dragAmount
                                hTracker.addPosition(change.uptimeMillis, change.position)
                            },
                            onDragEnd = {
                                when (
                                    AppleSheetMotion.resolveHorizontalSwipeSkip(
                                        totalDragX = totalDragX,
                                        velocityX = hTracker.calculateVelocity().x,
                                        thresholdPx = swipeThresholdPx,
                                    )
                                ) {
                                    AppleSheetMotion.SwipeSkipDirection.NEXT -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipNext()
                                    }
                                    AppleSheetMotion.SwipeSkipDirection.PREVIOUS -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSkipPrev()
                                    }
                                    AppleSheetMotion.SwipeSkipDirection.NONE -> Unit
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = miniInteraction,
                        indication = null
                    ) { onExpandPlayer() }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialArtwork(
                        track = currentTrack,
                        cornerRadius = miniArtRadius,
                        modifier = Modifier
                            .size(miniArtSize)
                            .onGloballyPositioned { coords ->
                                onMiniArtBoundsChanged(coords.boundsInRoot())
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
                        if (morph < 0.45f) {
                            Text(
                                text = currentTrack.artist,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alpha((1f - morph * 2.5f).coerceIn(0f, 1f))
                            )
                        }
                    }
                    // 44dp hit target for Play/Pause
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTogglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) AppleVectorIcons.Pause else AppleVectorIcons.Play,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ApplePalette.VibrancyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (nextButtonAlpha > 0.02f) {
                        Box(
                            modifier = Modifier
                                .width(lerp(0.dp, 40.dp, nextButtonAlpha))
                                .fillMaxHeight()
                                .graphicsLayer {
                                    alpha = nextButtonAlpha
                                    scaleX = 0.7f + 0.3f * nextButtonAlpha
                                    scaleY = 0.7f + 0.3f * nextButtonAlpha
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
