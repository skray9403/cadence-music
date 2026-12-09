package com.cadence.music.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        when (dockStyle) {
            DockStyle.SCROLL_MORPH -> ScrollMorphDock(
                currentRoute = currentRoute,
                track = track,
                isPlaying = isPlaying,
                progress = progress,
                isMorphed = isScrollMorphed,
                onSelectRoute = onSelectRoute,
                onExpandNav = onToggleMorph,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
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

@Composable
private fun ScrollMorphDock(
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    isMorphed: Boolean,
    onSelectRoute: (NavKey) -> Unit,
    onExpandNav: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val motion = LocalCadenceMotion.current
    val navWeight by animateFloatAsState(
        targetValue = if (isMorphed) 0.22f else 0.78f,
        animationSpec = motion.defaultSpatial(),
        label = "navWeight"
    )
    val playerWeight by animateFloatAsState(
        targetValue = if (isMorphed) 0.78f else 0.22f,
        animationSpec = motion.defaultSpatial(),
        label = "playerWeight"
    )

    val discRotation = rememberSpinAngle(isPlaying = isPlaying && !motion.reducedMotion)
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 12.dp else 20.dp,
        animationSpec = motion.fastSpatial(),
        label = "playCorner"
    )
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(navWeight)
                .height(60.dp),
            shape = RoundedCornerShape(if (isMorphed) 20.dp else 30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            AnimatedContent(
                targetState = isMorphed,
                transitionSpec = { fadeIn(motion.fastEffects()) togetherWith fadeOut(motion.fastEffects()) },
                label = "navMorphContent"
            ) { collapsed ->
                if (collapsed) {
                    val activeDest = CADENCE_TOP_LEVEL_DESTINATIONS.firstOrNull { it.route == currentRoute }
                        ?: CADENCE_TOP_LEVEL_DESTINATIONS.first()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(role = Role.Button, onClick = onExpandNav)
                            .semantics { contentDescription = "Expand navigation bar" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = activeDest.icon,
                            contentDescription = activeDest.label,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = dest.route == currentRoute
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .clickable(role = Role.Tab) { onSelectRoute(dest.route) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val primaryColor = MaterialTheme.colorScheme.primary
        val trackTrackBg = MaterialTheme.colorScheme.surfaceVariant
        Surface(
            modifier = Modifier
                .weight(playerWeight)
                .height(60.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccum < -48f) onSkipNext()
                            else if (dragAccum > 48f) onSkipPrevious()
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount }
                    )
                },
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isMorphed) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .height(2.5.dp)
                    ) {
                        drawLine(
                            color = trackTrackBg,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = size.height,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = primaryColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width * progress.coerceIn(0f, 1f), size.height / 2f),
                            strokeWidth = size.height,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onOpenNowPlaying() }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isMorphed) Arrangement.spacedBy(10.dp) else Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ArtworkThumb(
                            artUri = track?.artUri,
                            paletteKey = track?.paletteKey ?: "terracotta",
                            shape = CircleShape,
                            modifier = Modifier
                                .size(44.dp)
                                .graphicsLayer { rotationZ = discRotation }
                        )
                        if (!isMorphed) {
                            Canvas(modifier = Modifier.size(48.dp)) {
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                    }

                    if (isMorphed) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title ?: "Not Playing",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track?.artist ?: "Tap a track to play",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(playCorner))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(role = Role.Button, onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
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
    val motion = LocalCadenceMotion.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.outlineVariant
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 12.dp else 20.dp,
        animationSpec = motion.fastSpatial(),
        label = "vinylPlayCorner"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Compact floating Now Playing track pill above the notch so title/artist are always visible
        if (track != null) {
            Surface(
                modifier = Modifier
                    .padding(start = 76.dp)
                    .clickable(onClick = onOpenNowPlaying),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "· ${track.artist}",
                        style = MaterialTheme.typography.labelSmall,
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
                .height(66.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 80.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                        val selected = dest.route == currentRoute
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(21.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .clickable(role = Role.Tab) { onSelectRoute(dest.route) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(playCorner))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(role = Role.Button, onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Peeking 62dp album sleeve with high-contrast rounded-rect progress collar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 3.dp)
                    .offset(x = (dragOffset * 0.25f).coerceIn(-18f, 18f).dp)
                    .size(62.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffset < -42f) onSkipNext()
                                else if (dragOffset > 42f) onSkipPrevious()
                                dragOffset = 0f
                            },
                            onDragCancel = { dragOffset = 0f },
                            onHorizontalDrag = { _, delta -> dragOffset += delta }
                        )
                    }
                    .clickable(onClick = onOpenNowPlaying),
                contentAlignment = Alignment.Center
            ) {
                ArtworkThumb(
                    artUri = track?.artUri,
                    paletteKey = track?.paletteKey ?: "terracotta",
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(54.dp)
                )
                val collarFullPath = remember { Path() }
                val collarSegmentPath = remember { Path() }
                val collarMeasure = remember { PathMeasure() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.dp.toPx()
                    val inset = stroke / 2f
                    val corner = 18.dp.toPx()
                    drawRoundRect(
                        color = trackBg.copy(alpha = 0.7f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = stroke)
                    )
                    collarFullPath.reset()
                    collarFullPath.addRoundRect(
                        RoundRect(
                            left = inset,
                            top = inset,
                            right = size.width - inset,
                            bottom = size.height - inset,
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    )
                    collarMeasure.setPath(collarFullPath, false)
                    collarSegmentPath.reset()
                    collarMeasure.getSegment(
                        startDistance = 0f,
                        stopDistance = collarMeasure.length * progress.coerceIn(0f, 1f),
                        destination = collarSegmentPath,
                        startWithMoveTo = true
                    )
                    drawPath(
                        path = collarSegmentPath,
                        color = primaryColor,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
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
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.height(58.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                    val selected = dest.route == currentRoute
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable(role = Role.Tab) { onSelectRoute(dest.route) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .height(58.dp),
            shape = RoundedCornerShape(29.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .height(2.5.dp)
                ) {
                    drawLine(
                        color = trackBg,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width * progress.coerceIn(0f, 1f), size.height / 2f),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onOpenNowPlaying)
                        .padding(start = 8.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArtworkThumb(
                        artUri = track?.artUri,
                        paletteKey = track?.paletteKey ?: "terracotta",
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(40.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: "Cadence",
                            style = MaterialTheme.typography.titleMedium,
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
                            contentDescription = if (isPlaying) "Pause" else "Play"
                        )
                    }
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberSpinAngle(isPlaying: Boolean): Float {
    if (!isPlaying) return 0f
    val infinite = rememberInfiniteTransition(label = "vinylSpin")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "discAngle"
    )
    return angle
}
