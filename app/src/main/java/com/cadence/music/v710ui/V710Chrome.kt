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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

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
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val pillShape = RoundedCornerShape(V710Dimens.RadiusPill)
    val glassSurfaceBrush = remember(colors.isDark, colors.materialBg) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xC42C2C2E),
                    Color(0xBF262628),
                    Color(0xC41E1E20),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xEBF7F7FA),
                    Color(0xE6F2F2F7),
                    Color(0xE4EBEBF0),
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
            // Zero bottom scrim behind floating Mini-Player and 5-tab pill (verified in Apple Music 7.1.0 captures)
            .background(Color.Transparent)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = V710Dimens.NavPaddingHorizontal)
            .padding(top = V710Dimens.NavItemPaddingTop, bottom = V710Dimens.NavItemPaddingBottom - 3.dp),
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
                Spacer(Modifier.height(V710Dimens.MiniPlayerGapToNav))
            }

            // Unified 5-Tab Floating Pill matching Apple Music 7.1.0 ([85,2174][995,2337] = 32dp side margins, 62dp height)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V710Dimens.NavPillExtraHorizontalInset)
                    .height(V710Dimens.NavPillHeight)
                    .shadow(
                        elevation = 10.dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = 0.34f),
                        spotColor = Color.Black.copy(alpha = 0.42f),
                    )
                    .clip(pillShape)
                    .background(glassSurfaceBrush)
                    .border(
                        width = V710Dimens.MaterialStroke,
                        brush = glassBorderBrush,
                        shape = pillShape,
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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

@Composable
private fun V710PillNavItem(
    tab: V710Tab,
    selected: Boolean,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint by animateColorAsState(
        targetValue = if (selected) colors.keyBlue else colors.labelSecondary,
        animationSpec = tween(V710Motion.TabIndicatorMs, easing = V710Motion.FastOutSlowInEasing),
        label = "nav_tint_${tab.name}",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) colors.navActiveIndicator else Color.Transparent,
        animationSpec = tween(V710Motion.TabIndicatorMs, easing = V710Motion.FastOutSlowInEasing),
        label = "nav_bg_${tab.name}",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
            .background(indicatorColor)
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
    surfaceBrush: Brush? = null,
    borderBrush: Brush? = null,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    // Active drag mutates float states directly (zero per-frame coroutine allocations); settle animates cleanly
    var liveDragX by remember { mutableFloatStateOf(0f) }
    var liveDragY by remember { mutableFloatStateOf(0f) }
    val settleX = remember { Animatable(0f) }
    val settleY = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var nextPressed by remember { mutableStateOf(false) }

    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "mini_play_scale",
    )
    val nextScale by animateFloatAsState(
        targetValue = if (nextPressed) 0.86f else 1.0f,
        animationSpec = tween(V710Motion.NextPressDurationMs, easing = V710Motion.NextPressEasing),
        label = "mini_next_scale",
    )

    val maxWidth = if (isTablet) V710Dimens.MiniPlayerMaxWidthTablet else V710Dimens.MiniPlayerMaxWidthPhone
    val pillShape = RoundedCornerShape(V710Dimens.RadiusPill)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = maxWidth)
            .height(V710Dimens.MiniPlayerHeight)
            .graphicsLayer {
                val dx = if (isDragging) liveDragX else settleX.value
                val dy = if (isDragging) liveDragY else settleY.value
                translationX = dx * 0.35f
                translationY = dy.coerceAtMost(0f) * 0.45f
            }
            .shadow(
                elevation = 8.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.32f),
                spotColor = Color.Black.copy(alpha = 0.40f),
            )
            .clip(pillShape)
            .then(
                if (surfaceBrush != null) Modifier.background(surfaceBrush)
                else Modifier.background(colors.materialBg),
            )
            .then(
                if (borderBrush != null) Modifier.border(V710Dimens.MaterialStroke, borderBrush, pillShape)
                else Modifier.border(V710Dimens.MaterialStroke, colors.materialStroke, pillShape),
            )
            .pointerInput(track.id) {
                var accumX = 0f
                var accumY = 0f
                detectDragGestures(
                    onDragStart = {
                        isDragging = true
                        accumX = 0f
                        accumY = 0f
                        liveDragX = 0f
                        liveDragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        if (abs(accumX) >= abs(accumY)) {
                            liveDragX = accumX.coerceIn(-160f, 160f)
                            liveDragY = 0f
                        } else {
                            liveDragY = accumY.coerceIn(-100f, 16f)
                            liveDragX = 0f
                        }
                    },
                    onDragEnd = {
                        val endX = liveDragX
                        val endY = liveDragY
                        isDragging = false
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
                    },
                    onDragCancel = {
                        val endX = liveDragX
                        val endY = liveDragY
                        isDragging = false
                        scope.launch {
                            settleX.snapTo(endX)
                            settleX.animateTo(0f, tween(V710Motion.MiniBarSweepDurationMs, easing = V710Motion.MiniBarSweepEasing))
                        }
                        scope.launch {
                            settleY.snapTo(endY)
                            settleY.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                        }
                    },
                )
            }
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusM,
            placeholderBg = colors.tertiaryBackground,
            decodeSizePx = 160,
            modifier = Modifier.size(V710Dimens.MiniPlayerThumbSize),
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
            onClick = {
                nextPressed = true
                onSkipNext()
                scope.launch {
                    delay(V710Motion.NextPressDurationMs.toLong())
                    nextPressed = false
                }
            },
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
