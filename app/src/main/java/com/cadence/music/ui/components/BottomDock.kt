package com.cadence.music.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.DockStyle
import com.cadence.music.model.Track
import com.cadence.music.ui.navigation.CADENCE_TOP_LEVEL_DESTINATIONS
import com.cadence.music.ui.theme.LocalCadenceMotion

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
    modifier: Modifier = Modifier
) {
    val motion = LocalCadenceMotion.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedContent(
            targetState = dockStyle,
            transitionSpec = { fadeIn(motion.fastEffects()) togetherWith fadeOut(motion.fastEffects()) },
            label = "dockStyleSwitch"
        ) { style ->
            when (style) {
                DockStyle.SCROLL_MORPH -> LiquidEditorialDock(
                    currentRoute = currentRoute,
                    track = track,
                    isPlaying = isPlaying,
                    progress = progress,
                    isCompact = isScrollMorphed,
                    onSelectRoute = onSelectRoute,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onOpenNowPlaying = onOpenNowPlaying
                )
                DockStyle.VINYL_NOTCH -> VinylNotchDock(
                    currentRoute = currentRoute,
                    track = track,
                    isPlaying = isPlaying,
                    progress = progress,
                    onSelectRoute = onSelectRoute,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious,
                    onOpenNowPlaying = onOpenNowPlaying
                )
                DockStyle.SPLIT_DECK -> SplitDeckDock(
                    currentRoute = currentRoute,
                    track = track,
                    isPlaying = isPlaying,
                    progress = progress,
                    onSelectRoute = onSelectRoute,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onOpenNowPlaying = onOpenNowPlaying
                )
            }
        }
    }
}

/**
 * Flagship Concept 01: Liquid Editorial stacked frosted-glass miniplayer + floating 3-tab capsule.
 * Smoothly tucks the tab capsule away on downward scroll so more music stays visible.
 */
@Composable
private fun LiquidEditorialDock(
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    isCompact: Boolean,
    onSelectRoute: (NavKey) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val glassBg = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f)
    val specularBorder = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.06f)
        )
    )
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating Liquid Glass Miniplayer
        if (track != null) {
            val miniShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(miniShape)
                    .background(glassBg)
                    .border(0.9.dp, specularBorder, miniShape)
                    .clickable(onClick = onOpenNowPlaying)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    ArtworkThumb(
                        artUri = track.artUri,
                        paletteKey = track.paletteKey,
                        contentDescription = track.title,
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.size(44.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Hairline live accent progress bar at bottom edge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
        }

        // Floating 3-Tab Glass Capsule
        AnimatedVisibility(
            visible = !isCompact,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val capsuleShape = RoundedCornerShape(29.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(capsuleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f))
                    .border(0.9.dp, specularBorder, capsuleShape)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val itemShape = RoundedCornerShape(24.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(itemShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)
                                else Color.Transparent
                            )
                            .clickable { onSelectRoute(dest.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.1.sp
                                ),
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylNotchDock(
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    onSelectRoute: (NavKey) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val fullPath = remember { Path() }
    val progressPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (track != null) {
            Surface(
                onClick = onOpenNowPlaying,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelMedium,
                        color = primaryColor
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(29.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CADENCE_TOP_LEVEL_DESTINATIONS.take(2).forEach { dest ->
                            val selected = currentRoute == dest.route
                            IconButton(onClick = { onSelectRoute(dest.route) }) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.label,
                                    tint = if (selected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(68.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val searchDest = CADENCE_TOP_LEVEL_DESTINATIONS.last()
                        val searchSelected = currentRoute == searchDest.route
                        IconButton(onClick = { onSelectRoute(searchDest.route) }) {
                            Icon(
                                imageVector = searchDest.icon,
                                contentDescription = searchDest.label,
                                tint = if (searchSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onTogglePlayPause) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(64.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragAccumulated < -40f) onSkipNext()
                                else if (dragAccumulated > 40f) onSkipPrevious()
                                dragAccumulated = 0f
                            },
                            onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
                        )
                    }
                    .clickable(onClick = onOpenNowPlaying),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 3.dp.toPx()
                    val inset = strokePx / 2f
                    val radius = 19.dp.toPx()
                    fullPath.reset()
                    fullPath.addRoundRect(
                        RoundRect(
                            left = inset,
                            top = inset,
                            right = size.width - inset,
                            bottom = size.height - inset,
                            cornerRadius = CornerRadius(radius, radius)
                        )
                    )
                    drawPath(path = fullPath, color = trackColor, style = Stroke(width = strokePx))
                    pathMeasure.setPath(fullPath, false)
                    progressPath.reset()
                    pathMeasure.getSegment(0f, pathMeasure.length * progress.coerceIn(0f, 1f), progressPath, true)
                    drawPath(
                        path = progressPath,
                        color = primaryColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                ArtworkThumb(
                    artUri = track?.artUri,
                    paletteKey = track?.paletteKey ?: "cobalt",
                    contentDescription = track?.title,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(54.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitDeckDock(
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    onSelectRoute: (NavKey) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.16f))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
            shape = RoundedCornerShape(31.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
            border = border,
            onClick = onOpenNowPlaying
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 7.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                ArtworkThumb(
                    artUri = track?.artUri,
                    paletteKey = track?.paletteKey ?: "cobalt",
                    contentDescription = track?.title,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(44.dp)
                        .border(1.5.dp, accent, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Cadence",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "Select a track",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(31.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
            border = border,
            modifier = Modifier.height(62.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                    val selected = currentRoute == dest.route
                    IconButton(
                        onClick = { onSelectRoute(dest.route) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
