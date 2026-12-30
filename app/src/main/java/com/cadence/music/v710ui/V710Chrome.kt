package com.cadence.music.v710ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.music.appleui.AppleTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Floating v7.1.0 Bottom Chrome (exact resolved dimens, zero call-site arithmetic drift):
 * - 48dp Mini-Player pill (80dp corner radius, 0.5dp material stroke, 30dp artwork, 32dp buttons)
 * - 8dp spacing (miniplayer_to_navtabs_spacing)
 * - 4-tab floating pill (30dp icons, 11sp labels, 9dp top / 13dp bottom / 12dp horizontal padding)
 *   + companion circular Search FAB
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.background.copy(alpha = 0.84f),
                        colors.background.copy(alpha = 0.96f),
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = V710Dimens.NavPaddingHorizontal)
            .padding(top = 8.dp, bottom = 8.dp),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 4-Tab Floating Material Pill (80dp radius, 0.5dp stroke)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(V710Dimens.RadiusPill))
                        .background(colors.materialBg)
                        .border(
                            width = V710Dimens.MaterialStroke,
                            color = colors.materialStroke,
                            shape = RoundedCornerShape(V710Dimens.RadiusPill),
                        )
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val primaryTabs = listOf(V710Tab.HOME, V710Tab.NEW, V710Tab.RADIO, V710Tab.LIBRARY)
                    primaryTabs.forEach { tab ->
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

                // Companion Circular Search FAB
                val searchSelected = activeTab == V710Tab.SEARCH
                val searchBg by animateColorAsState(
                    targetValue = if (searchSelected) colors.accentRed else colors.materialBg,
                    animationSpec = tween(V710Motion.TabIndicatorMs),
                    label = "search_fab_bg",
                )
                val searchTint by animateColorAsState(
                    targetValue = if (searchSelected) Color.White else colors.labelPrimary,
                    animationSpec = tween(V710Motion.TabIndicatorMs),
                    label = "search_fab_tint",
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(searchBg)
                        .border(
                            width = V710Dimens.MaterialStroke,
                            color = if (searchSelected) Color.Transparent else colors.materialStroke,
                            shape = CircleShape,
                        )
                        .clickable {
                            V710Haptics.scrubTick(view)
                            onSelectTab(V710Tab.SEARCH)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = searchTint,
                        modifier = Modifier.size(26.dp),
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
        targetValue = if (selected) colors.accentRed else colors.labelSecondary,
        animationSpec = tween(V710Motion.TabIndicatorMs),
        label = "nav_tint_${tab.name}",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) colors.navActiveIndicator else Color.Transparent,
        animationSpec = tween(V710Motion.TabIndicatorMs),
        label = "nav_bg_${tab.name}",
    )

    Column(
        modifier = modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
            .background(indicatorColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(
                top = V710Dimens.NavItemPaddingTop,
                bottom = V710Dimens.NavItemPaddingBottom,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tabIcon(tab),
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(V710Dimens.NavIconSize),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = V710Typography.NavLabel,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Clip,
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
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    var nextPressed by remember { mutableStateOf(false) }

    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.96f,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "mini_play_scale",
    )
    val nextScale by animateFloatAsState(
        targetValue = if (nextPressed) 0.88f else 1.0f,
        animationSpec = tween(V710Motion.NextPressDurationMs, easing = V710Motion.NextPressEasing),
        label = "mini_next_scale",
    )

    val maxWidth = if (isTablet) V710Dimens.MiniPlayerMaxWidthTablet else V710Dimens.MiniPlayerMaxWidthPhone

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = maxWidth)
            .height(V710Dimens.MiniPlayerHeight)
            .graphicsLayer {
                translationX = dragX.value * 0.35f
                translationY = dragY.value.coerceAtMost(0f) * 0.45f
            }
            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
            .background(colors.materialBg)
            .border(
                width = V710Dimens.MaterialStroke,
                color = colors.materialStroke,
                shape = RoundedCornerShape(V710Dimens.RadiusPill),
            )
            // Single unified gesture detector with deferred GPU drag-follow + spring settle
            .pointerInput(track.id) {
                var accumX = 0f
                var accumY = 0f
                detectDragGestures(
                    onDragStart = {
                        accumX = 0f
                        accumY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        scope.launch {
                            if (abs(accumX) >= abs(accumY)) {
                                dragX.snapTo(accumX.coerceIn(-160f, 160f))
                                dragY.snapTo(0f)
                            } else {
                                dragY.snapTo(accumY.coerceIn(-100f, 16f))
                                dragX.snapTo(0f)
                            }
                        }
                    },
                    onDragEnd = {
                        when {
                            abs(accumY) > abs(accumX) && accumY < -44f -> onClick()
                            accumX < -84f -> onSkipNext()
                            accumX > 84f -> onSkipPrevious()
                        }
                        scope.launch {
                            dragX.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = V710Motion.MiniBarSweepDurationMs,
                                    easing = V710Motion.MiniBarSweepEasing,
                                ),
                            )
                        }
                        scope.launch {
                            dragY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragX.animateTo(0f, tween(V710Motion.MiniBarSweepDurationMs, easing = V710Motion.MiniBarSweepEasing)) }
                        scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) }
                    },
                )
            }
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusM,
            placeholderBg = colors.tertiaryBackground,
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
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = colors.labelPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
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
                imageVector = Icons.Rounded.FastForward,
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
            .width(220.dp)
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
                        horizontal = 22.dp,
                        vertical = V710Dimens.DrawerItemPaddingVertical,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = tab.label,
                    tint = if (selected) colors.accentRed else colors.labelSecondary,
                    modifier = Modifier.size(24.dp),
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

private fun tabIcon(tab: V710Tab): ImageVector = when (tab) {
    V710Tab.HOME -> Icons.Rounded.Home
    V710Tab.NEW -> Icons.Rounded.GridView
    V710Tab.RADIO -> Icons.Rounded.Radio
    V710Tab.LIBRARY -> Icons.Rounded.LibraryMusic
    V710Tab.SEARCH -> Icons.Rounded.Search
}
