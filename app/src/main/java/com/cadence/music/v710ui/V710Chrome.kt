package com.cadence.music.v710ui

import androidx.compose.animation.animateColorAsState
import com.cadence.music.R
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Floating v7.1.0 Bottom Chrome (Apple Music 7.1.0 matched proportions, pure Compose layered glass):
 * - 48dp Mini-Player pill (80dp radius, 0.5dp specular hairline stroke, 30dp artwork, SF-style buttons)
 * - 8dp spacing (`MiniPlayerGapToNav`)
 * - 58dp 4-tab floating pill (`Home`, `New`, `Radio`, `Library`) + height-matched 58dp circular Search FAB
 * - Zero AGSL / zero shaders / zero per-frame coroutine launches during drag
 */
@Composable
fun V710BottomChrome(
    currentTrack: AppleTrack?,
    isPlaying: Boolean,
    activeTab: V710Tab,
    colors: V710ColorScheme,
    onSelectTab: (V710Tab) -> Unit,
    onExpandPlayer: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    hazeState: HazeState? = null,
    landingDipPx: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val pillShape = RoundedCornerShape(V710Dimens.RadiusPill)
    val pillHazeStyle = remember(colors.isDark) {
        if (colors.isDark) {
            HazeStyle(
                backgroundColor = Color(0xFF121418),
                tint = HazeTint(Color(0x781C1E24)),
                blurRadius = 28.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xD81C1E24)),
            )
        } else {
            HazeStyle(
                backgroundColor = Color(0xFFF2F2F7),
                tint = HazeTint(Color(0x9EFFFFFF)),
                blurRadius = 28.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xE8F4F4F8)),
            )
        }
    }
    val glassSurfaceBrush = remember(colors.isDark, colors.materialBg) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xF02A2A2C),
                    Color(0xEB222224),
                    Color(0xF01A1A1C),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xF5F7F7FA),
                    Color(0xF2F2F2F7),
                    Color(0xF0EBEBF0),
                ),
            )
        }
    }
    val glassBorderBrush = remember(colors.isDark, colors.materialStroke) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.24f),
                    colors.materialStroke,
                    Color.White.copy(alpha = 0.08f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.90f),
                    colors.materialStroke,
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = landingDipPx() }
            // Zero bottom scrim behind floating Mini-Player and 5-tab pill (verified in Apple Music 7.1.0 captures)
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp)
            .padding(top = 6.dp, bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = V710Dimens.MiniPlayerMaxWidthPhone),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (currentTrack != null) {
                V710MiniPlayerPill(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    colors = colors,
                    hazeState = hazeState,
                    hazeStyle = pillHazeStyle,
                    surfaceBrush = glassSurfaceBrush,
                    borderBrush = glassBorderBrush,
                    onClick = {
                        V710Haptics.confirm(view)
                        onExpandPlayer()
                    },
                    onPlayPause = {
                        V710Haptics.transportClick(view)
                        onPlayPause()
                    },
                    onSkipNext = {
                        V710Haptics.transportClick(view)
                        onSkipNext()
                    },
                    onSkipPrevious = {
                        V710Haptics.transportClick(view)
                        onSkipPrevious()
                    },
                )
                Spacer(Modifier.height(8.dp))
            }

            // Unified 5-Tab Floating Live-Blur Pill matching Apple Music 7.1.0 (18dp side margins, 64dp height)
            // with fluid sliding frosted active capsule (GPU-phase graphicsLayer translation + subtle stretch)
            val activeIndex = activeTab.ordinal.toFloat()
            val animatedIndex by animateFloatAsState(
                targetValue = activeIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                label = "nav_pill_slide_index",
            )
            val tabMorph = LocalV710MorphCoordinator.current
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .graphicsLayer {
                        val p = tabMorph?.progressProvider()?.coerceIn(0f, 1f) ?: 0f
                        translationY = p * 110.dp.toPx()
                        alpha = (1f - (p / 0.45f)).coerceIn(0f, 1f)
                    }
                    .shadow(
                        elevation = 12.dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = 0.36f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    )
                    .clip(pillShape)
                    .then(
                        if (hazeState != null) {
                            Modifier.hazeEffect(state = hazeState, style = pillHazeStyle)
                        } else {
                            Modifier.background(glassSurfaceBrush)
                        },
                    )
                    .border(
                        width = V710Dimens.MaterialStroke,
                        brush = glassBorderBrush,
                        shape = pillShape,
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                val tabCount = V710Tab.entries.size.coerceAtLeast(1)
                val slotWidth = maxWidth / tabCount
                // Sliding frosted selection capsule behind the active tab
                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val travelDelta = abs(animatedIndex - activeIndex).coerceIn(0f, 1f)
                            translationX = animatedIndex * size.width
                            scaleX = 1f + (travelDelta * 0.14f)
                            scaleY = 1f - (travelDelta * 0.05f)
                        }
                        .clip(pillShape)
                        .background(if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.navActiveIndicator),
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    V710Tab.entries.forEach { tab ->
                        V710PillNavItem(
                            tab = tab,
                            selected = activeTab == tab,
                            colors = colors,
                            onClick = {
                                V710Haptics.scrubTick(view)
                                onSelectTab(tab)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V710PillNavItem(
    tab: V710Tab,
    selected: Boolean,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint by animateColorAsState(
        targetValue = if (selected) colors.accentRed else colors.labelPrimary,
        animationSpec = tween(V710Motion.TabIndicatorMs, easing = V710Motion.FastOutSlowInEasing),
        label = "nav_tint_${tab.name}",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(tabIconRes(tab)),
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(V710Dimens.NavIconSize - 6.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = V710Typography.NavLabel,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun V710MiniPlayerPill(
    track: AppleTrack,
    isPlaying: Boolean,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    isTablet: Boolean = false,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    surfaceBrush: Brush? = null,
    borderBrush: Brush? = null,
    modifier: Modifier = Modifier,
) {
    val resolvedHazeStyle = hazeStyle ?: remember(colors.isDark) {
        if (colors.isDark) {
            HazeStyle(
                backgroundColor = Color(0xFF121418),
                tint = HazeTint(Color(0x781C1E24)),
                blurRadius = 28.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xD81C1E24)),
            )
        } else {
            HazeStyle(
                backgroundColor = Color(0xFFF2F2F7),
                tint = HazeTint(Color(0x9EFFFFFF)),
                blurRadius = 28.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xE8F4F4F8)),
            )
        }
    }
    val scope = rememberCoroutineScope()
    // Active drag mutates float states directly (zero per-frame coroutine allocations); settle animates cleanly
    var liveDragX by remember { mutableFloatStateOf(0f) }
    var liveDragY by remember { mutableFloatStateOf(0f) }
    val settleX = remember { Animatable(0f) }
    val settleY = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val nextInteraction = remember { MutableInteractionSource() }
    val nextPressed by nextInteraction.collectIsPressedAsState()

    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 620f),
        label = "mini_play_scale",
    )
    val nextScale by animateFloatAsState(
        targetValue = if (nextPressed) 0.86f else 1.0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 750f),
        label = "mini_next_scale",
    )

    val maxWidth = if (isTablet) V710Dimens.MiniPlayerMaxWidthTablet else V710Dimens.MiniPlayerMaxWidthPhone
    val pillShape = RoundedCornerShape(V710Dimens.RadiusPill)

    val pillMorph = LocalV710MorphCoordinator.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = maxWidth)
            .height(56.dp)
            .onGloballyPositioned { coords ->
                if (pillMorph != null && !pillMorph.isContainerMorphActive()) {
                    pillMorph.miniPillRect = coords.boundsInRoot()
                }
            }
            .graphicsLayer {
                val dx = if (isDragging) liveDragX else settleX.value
                val dy = if (isDragging) liveDragY else settleY.value
                translationX = dx * 0.35f
                translationY = dy.coerceAtMost(0f) * 0.45f
                alpha = pillMorph?.miniPillAlpha() ?: 1f
            }
            .shadow(
                elevation = 8.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.32f),
                spotColor = Color.Black.copy(alpha = 0.40f),
            )
            .clip(pillShape)
            .then(
                when {
                    hazeState != null -> Modifier.hazeEffect(state = hazeState, style = resolvedHazeStyle)
                    surfaceBrush != null -> Modifier.background(surfaceBrush)
                    else -> Modifier.background(colors.materialBg)
                },
            )
            .then(
                if (borderBrush != null) Modifier.border(V710Dimens.MaterialStroke, borderBrush, pillShape)
                else Modifier.border(V710Dimens.MaterialStroke, colors.materialStroke, pillShape),
            )
            .pointerInput(track.id, pillMorph) {
                var accumX = 0f
                var accumY = 0f
                // 0 = unlocked, 1 = horizontal skip sweep, 2 = 1:1 vertical expand drag
                var axisLock = 0
                val velocityTracker = VelocityTracker()
                val slop = viewConfiguration.touchSlop.coerceAtLeast(8f)
                detectDragGestures(
                    onDragStart = {
                        isDragging = true
                        accumX = 0f
                        accumY = 0f
                        liveDragX = 0f
                        liveDragY = 0f
                        axisLock = 0
                        velocityTracker.resetTracking()
                    },
                    onDrag = { change, dragAmount ->
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        var lockedThisEvent = false
                        if (axisLock == 0 && hypot(accumX, accumY) >= slop) {
                            axisLock = when {
                                abs(accumX) >= abs(accumY) -> 1
                                accumY < 0f && pillMorph != null -> {
                                    pillMorph.onExpandDragStart()
                                    pillMorph.onExpandDragDelta(accumY)
                                    lockedThisEvent = true
                                    2
                                }
                                else -> 1
                            }
                        }
                        when (axisLock) {
                            2 -> {
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                if (!lockedThisEvent) {
                                    pillMorph?.onExpandDragDelta(dragAmount.y)
                                }
                            }
                            1 -> {
                                change.consume()
                                if (abs(accumX) >= abs(accumY)) {
                                    liveDragX = accumX.coerceIn(-160f, 160f)
                                    liveDragY = 0f
                                } else {
                                    liveDragY = accumY.coerceIn(0f, 16f)
                                    liveDragX = 0f
                                }
                            }
                            else -> {
                                change.consume()
                            }
                        }
                    },
                    onDragEnd = {
                        val endX = liveDragX
                        val endY = liveDragY
                        val lockedAxis = axisLock
                        isDragging = false
                        axisLock = 0
                        if (lockedAxis == 2 && pillMorph != null) {
                            val vy = velocityTracker.calculateVelocity().y
                            pillMorph.onExpandDragEnd(vy)
                        } else {
                            when {
                                abs(accumY) > abs(accumX) && accumY < -44f -> onClick()
                                accumX < -84f -> onSkipNext()
                                accumX > 84f -> onSkipPrevious()
                            }
                            scope.launch {
                                settleX.snapTo(endX)
                                settleX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = V710Motion.MiniBarSweepDurationMs,
                                        easing = V710Motion.MiniBarSweepEasing,
                                    ),
                                )
                            }
                            scope.launch {
                                settleY.snapTo(endY)
                                settleY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        val endX = liveDragX
                        val endY = liveDragY
                        val lockedAxis = axisLock
                        isDragging = false
                        axisLock = 0
                        if (lockedAxis == 2 && pillMorph != null) {
                            pillMorph.onExpandDragCancel()
                        } else {
                            scope.launch {
                                settleX.snapTo(endX)
                                settleX.animateTo(0f, tween(V710Motion.MiniBarSweepDurationMs, easing = V710Motion.MiniBarSweepEasing))
                            }
                            scope.launch {
                                settleY.snapTo(endY)
                                settleY.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    },
                )
            }
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val morph = LocalV710MorphCoordinator.current
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusM,
            placeholderBg = colors.tertiaryBackground,
            decodeSizePx = 160,
            modifier = Modifier
                .size(V710Dimens.MiniPlayerThumbSize + 8.dp)
                .onGloballyPositioned { coords ->
                    if (morph != null && !morph.isMorphActive()) {
                        morph.miniArtRect = coords.boundsInRoot()
                    }
                }
                .graphicsLayer {
                    alpha = morph?.miniArtAlpha() ?: 1f
                },
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = V710Typography.CardTitle,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = V710Typography.Timestamp,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onPlayPause,
            modifier = Modifier
                .padding(V710Dimens.MiniPlayerInsetButtonPadding)
                .size(V710Dimens.MiniPlayerButtonSize)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                },
        ) {
            Icon(
                painter = painterResource(if (isPlaying) R.drawable.v710_ic_nowplaying_mp_pause else R.drawable.v710_ic_nowplaying_mp_play),
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = colors.labelPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onSkipNext,
            interactionSource = nextInteraction,
            modifier = Modifier
                .padding(V710Dimens.MiniPlayerInsetButtonPadding)
                .size(V710Dimens.MiniPlayerButtonSize)
                .graphicsLayer {
                    scaleX = nextScale
                    scaleY = nextScale
                },
        ) {
            Icon(
                painter = painterResource(R.drawable.v710_ic_nowplaying_mp_fforward),
                contentDescription = "Next",
                tint = colors.labelPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Tablet w600dp Navigation Rail matching layout-w600dp/activity_main.xml:
 * drawer_navigation_item_padding_horizontal (34dp), vertical (17dp), thick material background.
 */
@Composable
fun V710TabletSideRail(
    activeTab: V710Tab,
    colors: V710ColorScheme,
    onSelectTab: (V710Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Column(
        modifier = modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(colors.materialBgThick)
            .padding(top = 48.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        V710Tab.entries.forEach { tab ->
            val selected = activeTab == tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(V710Dimens.RadiusL))
                    .background(if (selected) colors.navActiveIndicator else Color.Transparent)
                    .clickable {
                        V710Haptics.scrubTick(view)
                        onSelectTab(tab)
                    }
                    .padding(
                        horizontal = V710Dimens.DrawerItemPaddingHorizontal / 2f,
                        vertical = V710Dimens.DrawerItemPaddingVertical,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(tabIconRes(tab)),
                    contentDescription = tab.label,
                    tint = if (selected) colors.accentRed else colors.labelSecondary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(V710Dimens.DrawerAvatarMarginEnd))
                Text(
                    text = tab.label,
                    style = V710Typography.BodyLarge,
                    color = if (selected) colors.accentRed else colors.labelPrimary,
                )
            }
        }
    }
}

private fun tabIconRes(tab: V710Tab): Int = when (tab) {
    V710Tab.HOME -> R.drawable.v710_tabbar_home
    V710Tab.NEW -> R.drawable.v710_ic_uitabbar_browse
    V710Tab.RADIO -> R.drawable.v710_ic_uitabbar_radio
    V710Tab.LIBRARY -> R.drawable.v710_ic_uitabbar_library
    V710Tab.SEARCH -> R.drawable.v710_ic_uitabbar_search
}
