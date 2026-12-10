package com.cadence.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.DockStyle
import com.cadence.music.model.Track
import com.cadence.music.ui.navigation.AlbumsRoute
import com.cadence.music.ui.navigation.CADENCE_TOP_LEVEL_DESTINATIONS
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.navigation.SearchRoute
import com.cadence.music.ui.theme.AppleCrimson
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CadenceBottomDock(
    dockStyle: DockStyle,
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    isScrollMorphed: Boolean,
    onSelectRoute: (NavKey) -> Unit,
    onToggleMorph: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentRouteState by rememberUpdatedState(currentRoute)
    val onSelectRouteState by rememberUpdatedState(onSelectRoute)

    var isScrubbingTabs by remember { mutableStateOf(false) }
    var hoveredTabIndex by remember { mutableIntStateOf(0) }
    var dockWidthPx by remember { mutableFloatStateOf(900f) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val leftZoneWidthPx = with(density) { 64.dp.toPx() }
    val islandFill = Color(0xFF1A1A1E)
    val flatEdge = Color(0xFF2A2A30)
    val accent = AppleCrimson
    val onSurface = Color.White
    val destinations = CADENCE_TOP_LEVEL_DESTINATIONS

    // Context-aware left circle: shows Albums while in Library, Library while in Albums/Search
    val leftQuickIcon = if (currentRoute == LibraryRoute) Icons.Rounded.Album else Icons.Rounded.LibraryMusic
    val leftQuickLabel = if (currentRoute == LibraryRoute) "Albums" else "Library"
    val isSearchActive = currentRoute == SearchRoute

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // LAYER 1 (Top): Lifted miniplayer pill while holding & scrubbing tabs
        AnimatedVisibility(
            visible = isScrubbingTabs,
            enter = expandVertically(spring(dampingRatio = 0.84f, stiffness = 460f)) + fadeIn(),
            exit = shrinkVertically(spring(dampingRatio = 0.90f, stiffness = 520f)) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(16.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(islandFill)
                    .border(0.75.dp, flatEdge, CircleShape)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    ArtworkThumb(
                        artUri = track?.artUri,
                        paletteKey = track?.paletteKey ?: "cobalt",
                        contentDescription = track?.title,
                        shape = CircleShape,
                        showHairlineBorder = false,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = track?.title ?: "Cadence",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = onSurface.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // LAYER 2 (Bottom): PERSISTENT Box owns pointerInput so hold-and-drag NEVER unmounts or cancels!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .onSizeChanged { dockWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(leftZoneWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Only intercept gestures starting on the left circle island
                        if (down.position.x > leftZoneWidthPx) return@awaitEachGesture
                        val downId = down.id
                        down.consume()

                        // Wait 200ms to distinguish quick tap vs hold-and-drag scrub
                        val releasedEarly = withTimeoutOrNull(200L) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == downId } ?: break
                                change.consume()
                                if (!change.pressed) {
                                    return@withTimeoutOrNull true
                                }
                            }
                            false
                        }

                        if (releasedEarly == true) {
                            val target = if (currentRouteState == LibraryRoute) AlbumsRoute else LibraryRoute
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectRouteState(target)
                            return@awaitEachGesture
                        }

                        // Hold triggered -> expand 2-layer stacked bars and track finger continuously!
                        val startIdx = destinations.indexOfFirst { it.route == currentRouteState }.coerceAtLeast(0)
                        hoveredTabIndex = startIdx
                        isScrubbingTabs = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == downId } ?: break
                                val xInDock = change.position.x.coerceIn(0f, dockWidthPx)
                                val tabIdx = ((xInDock / dockWidthPx) * destinations.size)
                                    .toInt()
                                    .coerceIn(0, destinations.lastIndex)
                                if (tabIdx != hoveredTabIndex) {
                                    hoveredTabIndex = tabIdx
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                change.consume()
                                if (!change.pressed) break
                            }
                            val chosen = destinations[hoveredTabIndex].route
                            onSelectRouteState(chosen)
                        } finally {
                            isScrubbingTabs = false
                        }
                    }
                }
        ) {
            if (isScrubbingTabs) {
                // Expanded floating 3-tab capsule while holding & dragging
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(18.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(CircleShape)
                        .background(islandFill)
                        .border(0.75.dp, flatEdge, CircleShape)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    destinations.forEachIndexed { idx, dest ->
                        val isHovered = idx == hoveredTabIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (isHovered) accent.copy(alpha = 0.22f) else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.label,
                                    tint = if (isHovered) accent else onSurface.copy(alpha = 0.72f),
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (isHovered) accent else onSurface.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            } else {
                // Collapsed 3-island single-row dock
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Island (visual only — persistent outer Box handles tap + hold-drag!)
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(CircleShape)
                            .background(islandFill)
                            .border(0.75.dp, flatEdge, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = leftQuickIcon,
                            contentDescription = leftQuickLabel,
                            tint = accent,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    // Center Island: Solid Miniplayer Pill
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .shadow(16.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(CircleShape)
                            .background(islandFill)
                            .border(0.75.dp, flatEdge, CircleShape)
                            .clickable(onClick = onOpenNowPlaying)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragAccumulated < -56f) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSkipNext()
                                        } else if (dragAccumulated > 56f) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSkipPrevious()
                                        }
                                        dragAccumulated = 0f
                                    },
                                    onDragCancel = { dragAccumulated = 0f },
                                    onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 8.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            val artMod = if (sharedTransitionScope != null && animatedVisibilityScope != null && track != null) {
                                with(sharedTransitionScope) {
                                    Modifier
                                        .size(42.dp)
                                        .sharedElement(
                                            sharedContentState = rememberSharedContentState(key = "art_${track.id}"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            boundsTransform = { _, _ ->
                                                spring(dampingRatio = 0.86f, stiffness = 360f)
                                            }
                                        )
                                }
                            } else {
                                Modifier.size(42.dp)
                            }

                            ArtworkThumb(
                                artUri = track?.artUri,
                                paletteKey = track?.paletteKey ?: "cobalt",
                                contentDescription = track?.title,
                                shape = CircleShape,
                                showHairlineBorder = false,
                                modifier = artMod
                            )

                            val titleMod = if (sharedTransitionScope != null && animatedVisibilityScope != null && track != null) {
                                with(sharedTransitionScope) {
                                    Modifier
                                        .weight(1f)
                                        .sharedBounds(
                                            sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            boundsTransform = { _, _ ->
                                                spring(dampingRatio = 0.86f, stiffness = 360f)
                                            }
                                        )
                                }
                            } else {
                                Modifier.weight(1f)
                            }

                            Text(
                                text = track?.title ?: "Cadence",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = titleMod
                            )

                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTogglePlayPause()
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    // Right Island: Search Circle
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(CircleShape)
                            .background(islandFill)
                            .border(0.75.dp, flatEdge, CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectRoute(if (isSearchActive) LibraryRoute else SearchRoute)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = if (isSearchActive) accent else onSurface,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}
