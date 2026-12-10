package com.cadence.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.Track
import com.cadence.music.ui.navigation.AlbumsRoute
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.navigation.SearchRoute
import com.cadence.music.ui.navigation.SettingsRoute
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val MaterialTheme.colorScheme.primary = Color(0xFFFF2D55)
private val MaterialTheme.colorScheme.surfaceContainerHigh = Color(0xFF1C1C1E)
private val MaterialTheme.colorScheme.secondaryContainer = Color(0xFF2E2E32)

private val BarHeight = 66.dp
private val CompactHeight = 56.dp
private val MiniHeight = 60.dp
private val ChromeGap = 10.dp
private val ChromeMargin = 18.dp

private data class BarTab(
    val route: NavKey,
    val label: String,
    val icon: ImageVector,
)

private val BAR_TABS = listOf(
    BarTab(LibraryRoute, "Library", Icons.Rounded.LibraryMusic),
    BarTab(AlbumsRoute, "Albums", Icons.Rounded.Album),
    BarTab(SettingsRoute, "Settings", Icons.Rounded.Settings),
)

private val TapUp = Any()

/**
 * Ported directly from Pear Music's BottomChrome + MiniPlayer + TabRow magnifying lens,
 * using clean solid dark surfaces (zero glass borders) and hold-and-drag 2-layer scrubbing.
 */
@Composable
fun CadenceBottomDock(
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    @Suppress("UNUSED_PARAMETER") progress: Float,
    @Suppress("UNUSED_PARAMETER") isScrollMorphed: Boolean,
    onSelectRoute: (NavKey) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleMorph: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    miniModifier: Modifier = Modifier,
    miniArtModifier: Modifier = Modifier,
) {
    val hasSong = track != null
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val selectRoute by rememberUpdatedState(onSelectRoute)
    val latestRoute by rememberUpdatedState(currentRoute)

    // Hold-and-drag state lives outside the Crossfade so the gesture never cancels!
    var isScrubbing by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var hoveredIdx by remember { mutableIntStateOf(-1) }

    val minimized = !isScrubbing && hasSong
    val lift by animateFloatAsState(
        if (isScrubbing) 1f else 0f,
        spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "pearLift",
    )

    // Context-aware left circle: in Library -> shows Albums; in Albums/Search/Settings -> shows Library.
    val quickTargetTab = remember(currentRoute) {
        if (currentRoute == LibraryRoute) BAR_TABS[1] else BAR_TABS[0]
    }
    val currentTabIdx = remember(currentRoute) {
        BAR_TABS.indexOfFirst { it.route == currentRoute }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = ChromeMargin, end = ChromeMargin, bottom = 6.dp),
        ) {
            val width = maxWidth
            val animSpring = spring<Dp>(dampingRatio = 0.80f, stiffness = 420f)
            val expandedTabWidth = (width - BarHeight - ChromeGap).coerceAtLeast(160.dp)
            val expandedTabPx = with(density) { expandedTabWidth.toPx() }
            val count = BAR_TABS.size
            val itemPx = (expandedTabPx / count).coerceAtLeast(1f)

            val rowHeight by animateDpAsState(if (minimized) CompactHeight else BarHeight, animSpring, label = "rowH")
            val tabWidth by animateDpAsState(if (minimized) CompactHeight else expandedTabWidth, animSpring, label = "tabW")
            val miniX by animateDpAsState(if (minimized) CompactHeight + ChromeGap else 0.dp, animSpring, label = "miniX")
            val miniW by animateDpAsState(
                if (minimized) (width - (CompactHeight + ChromeGap) * 2).coerceAtLeast(120.dp) else width,
                animSpring,
                label = "miniW",
            )
            val miniH by animateDpAsState(if (minimized) CompactHeight else MiniHeight, animSpring, label = "miniH")
            val totalHeight = BarHeight + if (hasSong) MiniHeight + ChromeGap else 0.dp
            val miniY by animateDpAsState(if (minimized) totalHeight - CompactHeight else 0.dp, animSpring, label = "miniY")

            fun indexAt(x: Float): Int = (x / itemPx).toInt().coerceIn(0, count - 1)

            Box(Modifier.fillMaxWidth().height(totalHeight)) {
                // Layer 1 (Top when expanded, Center pill when minimized): Pear MiniPlayer
                AnimatedVisibility(
                    visible = hasSong,
                    enter = fadeIn() + scaleIn(initialScale = 0.9f),
                    exit = fadeOut() + scaleOut(targetScale = 0.9f),
                    modifier = Modifier.offset(x = miniX, y = miniY),
                ) {
                    if (track != null) {
                        PearMiniPlayer(
                            track = track,
                            isPlaying = isPlaying,
                            compact = minimized,
                            onExpand = onOpenNowPlaying,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            modifier = miniModifier.width(miniW).height(miniH),
                            artModifier = miniArtModifier,
                        )
                    }
                }

                // Layer 2 (Bottom-Left): Persistent gesture host — expands 56dp circle into 3-tab capsule on hold+drag!
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .width(tabWidth)
                        .height(rowHeight)
                        .graphicsLayer {
                            val s = 1f + 0.035f * lift
                            scaleX = s
                            scaleY = s
                        }
                        .shadow(
                            elevation = 24.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f),
                            clip = false,
                        )
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .pointerInput(count, itemPx, expandedTabPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val outcome = withTimeoutOrNull(165L) {
                                    awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: TapUp
                                }
                                if (outcome === TapUp) {
                                    // Quick tap: jump directly to context-aware alternate tab
                                    val target = if (latestRoute == LibraryRoute) AlbumsRoute else LibraryRoute
                                    selectRoute(target)
                                    return@awaitEachGesture
                                }

                                // Hold or drag -> expand to 2-layer stacked bars + Pear magnifying lens
                                isScrubbing = true
                                val clampedStart = down.position.x.coerceIn(itemPx / 2f, expandedTabPx - itemPx / 2f)
                                dragX = clampedStart
                                hoveredIdx = indexAt(down.position.x)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                                drag(down.id) { change ->
                                    change.consume()
                                    dragX = change.position.x.coerceIn(itemPx / 2f, expandedTabPx - itemPx / 2f)
                                    val idx = indexAt(change.position.x)
                                    if (idx != hoveredIdx) {
                                        hoveredIdx = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                val chosen = BAR_TABS.getOrNull(hoveredIdx)
                                isScrubbing = false
                                hoveredIdx = -1
                                if (chosen != null) {
                                    selectRoute(chosen.route)
                                }
                            }
                        },
                ) {
                    Crossfade(targetState = minimized, animationSpec = tween(160), label = "tabCompact") { isCompact ->
                        if (isCompact) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = quickTargetTab.icon,
                                    contentDescription = quickTargetTab.label,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        } else {
                            BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
                                val slotW = maxWidth / count
                                val slotPx = with(density) { slotW.toPx() }.coerceAtLeast(1f)
                                val restIdx = currentTabIdx.coerceAtLeast(0)
                                val center = if (isScrubbing) dragX else (restIdx + 0.5f) * slotPx

                                // Magnifying lens pill (solid dark-grey lift, zero glass border)
                                Box(
                                    Modifier
                                        .offset { IntOffset((center - slotPx / 2f).roundToInt(), 0) }
                                        .width(slotW)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            scaleX = 1f + 0.16f * lift
                                            scaleY = 1f + 0.22f * lift
                                        }
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                )

                                Row(Modifier.fillMaxSize()) {
                                    BAR_TABS.forEachIndexed { i, tab ->
                                        val itemCenter = (i + 0.5f) * slotPx
                                        val closeness = (1f - abs(center - itemCenter) / slotPx).coerceIn(0f, 1f)
                                        val selected = if (isScrubbing) i == hoveredIdx else currentRoute == tab.route
                                        val tint = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f)
                                        val magnify = 1f + 0.24f * lift * closeness

                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .graphicsLayer {
                                                    scaleX = magnify
                                                    scaleY = magnify
                                                },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(25.dp))
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                tab.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = tint,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom-Right: Search Circle Button
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(rowHeight)
                        .shadow(
                            elevation = 24.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f),
                        )
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { onSelectRoute(SearchRoute) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (currentRoute == SearchRoute) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(27.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PearMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    compact: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    artModifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val swipe = remember { Animatable(0f) }
    val swipeThreshold = with(LocalDensity.current) { 60.dp.toPx() }

    Box(
        modifier
            .shadow(
                elevation = 24.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onExpand)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -10f) onExpand()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val dx = swipe.value
                        scope.launch {
                            when {
                                dx < -swipeThreshold -> {
                                    swipe.animateTo(-size.width.toFloat() * 0.6f, tween(140))
                                    onSkipNext()
                                    swipe.snapTo(size.width * 0.4f)
                                }
                                dx > swipeThreshold -> {
                                    swipe.animateTo(size.width.toFloat() * 0.6f, tween(140))
                                    onSkipPrevious()
                                    swipe.snapTo(-size.width * 0.4f)
                                }
                            }
                            swipe.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    scope.launch { swipe.snapTo(swipe.value + dragAmount) }
                }
            }
            .padding(start = 9.dp, end = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.graphicsLayer {
                translationX = swipe.value
                alpha = 1f - (abs(swipe.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.7f)
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = track.title,
                shape = RoundedCornerShape(if (compact) 20.dp else 10.dp),
                modifier = artModifier.size(if (compact) 40.dp else 44.dp),
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.25).sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
            if (!compact) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSkipNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}
