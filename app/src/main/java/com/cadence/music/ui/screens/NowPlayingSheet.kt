package com.cadence.music.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.ui.components.AgslFluidNowPlayingBackdrop
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.editorialAuraColors
import com.cadence.music.ui.theme.LocalCadenceMotion
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingSheet(
    uiState: PlayerUiState,
    isTabletop: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    BackHandler(enabled = true) { onDismiss() }
    val track = uiState.currentTrack ?: return
    val isFavorite = track.id in uiState.favoriteIds
    val motion = LocalCadenceMotion.current
    val haptics = LocalHapticFeedback.current

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    val (accentAura, _) = editorialAuraColors(track.paletteKey)
    val coverScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1.0f else 0.85f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "coverScale"
    )

    val dismissScale = (1f - (dragOffset / 2400f)).coerceIn(0.92f, 1f)
    val dismissCorner = (dragOffset / 18f).coerceIn(0f, 32f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffset.coerceAtLeast(0f)
                scaleX = dismissScale
                scaleY = dismissScale
                clip = dragOffset > 4f
                shape = RoundedCornerShape(dismissCorner)
            }
            .pointerInput(showLyrics) {
                if (!showLyrics) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffset > 150f) onDismiss()
                            dragOffset = 0f
                        },
                        onDragCancel = { dragOffset = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragOffset = (dragOffset + dragAmount).coerceAtLeast(0f)
                        }
                    )
                }
            }
    ) {
        // Real 120fps AGSL swirling album-color fluid mesh
        AgslFluidNowPlayingBackdrop(
            paletteKey = track.paletteKey,
            isPlaying = uiState.isPlaying
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Bare centered grabber only (matching Apple Music & Pear Music)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f))
                )
            }

            // Main content switches cleanly between Full-Screen Player and Full-Screen Lyrics Takeover
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "playerVsLyricsMode"
            ) { isLyricsMode ->
                if (!isLyricsMode) {
                    // === FULL-SCREEN PLAYER MODE ===
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Large centered artwork with shared-element morph + Play/Pause physical scale
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val artShape = RoundedCornerShape(16.dp)
                            val sharedMod = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                                with(sharedTransitionScope) {
                                    Modifier.sharedElement(
                                        sharedContentState = rememberSharedContentState(key = "art_${track.id}"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ ->
                                            spring(dampingRatio = 0.86f, stiffness = 360f)
                                        }
                                    )
                                }
                            } else {
                                Modifier
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.94f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = coverScale
                                        scaleY = coverScale
                                    }
                                    .then(sharedMod)
                                    .shadow(
                                        elevation = if (uiState.isPlaying) 32.dp else 10.dp,
                                        shape = artShape,
                                        ambientColor = accentAura,
                                        spotColor = Color.Black
                                    )
                                    .clip(artShape)
                            ) {
                                ArtworkThumb(
                                    artUri = track.artUri,
                                    paletteKey = track.paletteKey,
                                    contentDescription = track.title,
                                    shape = artShape,
                                    showHairlineBorder = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Inline Title/Artist + Favorite & More circular buttons (Apple/Pear style)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val titleShared = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                                    with(sharedTransitionScope) {
                                        Modifier.sharedBounds(
                                            sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            boundsTransform = { _, _ ->
                                                spring(dampingRatio = 0.86f, stiffness = 360f)
                                            }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = titleShared
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                                    color = Color.White.copy(alpha = 0.66f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFavorite(track.id)
                                },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = "Favorite",
                                        tint = if (isFavorite) Color.White else Color.White.copy(alpha = 0.86f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { showQueue = true },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "More & Queue",
                                        tint = Color.White.copy(alpha = 0.86f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Knobless flat expanding Apple/Pear scrubber
                        AppleFlatScrubber(
                            progress = uiState.progress,
                            onSeek = onSeek,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Timecodes with centered codec badge right between them (Pear Music signature)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatMillis(uiState.positionMs),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                color = Color.White.copy(alpha = 0.56f)
                            )

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (track.isLossless) "Lossless" else "320 kbps",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White.copy(alpha = 0.82f)
                                    )
                                }
                            }

                            val remaining = (uiState.durationMs - uiState.positionMs).coerceAtLeast(0L)
                            Text(
                                text = "-${formatMillis(remaining)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                color = Color.White.copy(alpha = 0.56f)
                            )
                        }

                        Spacer(modifier = Modifier.height(26.dp))

                        // Pure borderless 3-icon Apple/Pear transport row (no giant circle!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipPrevious()
                                },
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastRewind,
                                    contentDescription = "Previous",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTogglePlayPause()
                                },
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(54.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipNext()
                                },
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastForward,
                                    contentDescription = "Next",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))
                    }
                } else {
                    // === FULL-SCREEN LYRICS TAKEOVER MODE (Apple Music & Pear Music style) ===
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Compact Top Mini-Header (48dp cover + title/artist + quick actions)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 12.dp)
                                .clickable { showLyrics = false },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArtworkThumb(
                                artUri = track.artUri,
                                paletteKey = track.paletteKey,
                                contentDescription = track.title,
                                shape = RoundedCornerShape(10.dp),
                                showHairlineBorder = false,
                                modifier = Modifier.size(48.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFavorite(track.id)
                                },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = "Favorite",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Full-height Kinetic Lyrics with edge fades, graduated blur & word progression
                        KineticLyricsPanel(
                            lyrics = track.lyrics,
                            activeIndex = uiState.activeLyricIndex,
                            progress = uiState.progress,
                            onTapLine = { index ->
                                if (track.lyrics.isNotEmpty()) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSeek(index.toFloat() / track.lyrics.size.toFloat())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            // Minimal 3-Icon Footer (Lyrics · Output · Up Next) — no chunky pills!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (showLyrics) Color.White else Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLyrics = !showLyrics
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = "Lyrics",
                        tint = if (showLyrics) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.64f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cast,
                        contentDescription = "Audio Output",
                        tint = Color.White.copy(alpha = 0.64f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (showQueue) Color.White else Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showQueue = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Up Next",
                        tint = if (showQueue) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.64f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Up Next Queue Sheet (with Shuffle & Repeat controls tucked cleanly in its header)
        if (showQueue) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            ModalBottomSheet(
                onDismissRequest = { showQueue = false },
                sheetState = sheetState,
                containerColor = Color(0xFF141418),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Playing Next",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleShuffle()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (uiState.isShuffleEnabled) Color(0xFFFF2D55) else Color(0xFF24242A)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp).size(18.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCycleRepeat()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (uiState.repeatMode != RepeatMode.OFF) Color(0xFFFF2D55) else Color(0xFF24242A)
                            ) {
                                val icon = if (uiState.repeatMode == RepeatMode.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = "Repeat",
                                    tint = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp).size(18.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(uiState.upNextTracks, key = { "q_${it.id}" }) { queued ->
                            TrackListRow(
                                track = queued,
                                isCurrent = false,
                                isPlaying = false,
                                onClick = {
                                    onPlayTrack(queued)
                                    showQueue = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleFlatScrubber(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }
    val displayFraction = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 11.dp else 6.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "scrubberHeight"
    )

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        onSeek(dragFraction)
                        isDragging = false
                    },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                size = size,
                cornerRadius = radius
            )
            val fillWidth = (size.width * displayFraction).coerceAtLeast(size.height)
            drawRoundRect(
                color = Color.White.copy(alpha = if (isDragging) 1f else 0.86f),
                size = Size(fillWidth.coerceAtMost(size.width), size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun KineticLyricsPanel(
    lyrics: List<String>,
    activeIndex: Int,
    progress: Float,
    onTapLine: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
        }
    }

    if (lyrics.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Instrumental · No synced lyrics",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
        return
    }

    // Compute progress within the current line for Pear-style word highlight progression
    val lineFloat = progress.coerceIn(0f, 0.999f) * lyrics.size
    val withinLineFrac = (lineFloat - lineFloat.toInt()).coerceIn(0.15f, 1f)

    LazyColumn(
        state = listState,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.12f to Color.Black,
                        0.84f to Color.Black,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            },
        contentPadding = PaddingValues(top = 36.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        itemsIndexed(lyrics) { index, line ->
            val isActive = index == activeIndex
            val distance = abs(index - activeIndex).coerceAtMost(4)
            val scale by animateFloatAsState(
                targetValue = if (isActive) 1.02f else 0.96f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "lyricScale_$index"
            )
            // Graduated Apple Music blur: further lines blur slightly softer
            val blurMod = if (!isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur((1.2f + distance * 0.65f).dp)
            } else {
                Modifier
            }

            if (isActive) {
                val words = remember(line) { line.split(" ") }
                val litCount = (words.size * withinLineFrac).toInt().coerceIn(1, words.size)
                val styled = buildAnnotatedString {
                    words.forEachIndexed { wIdx, word ->
                        withStyle(
                            SpanStyle(
                                color = if (wIdx < litCount) Color.White else Color.White.copy(alpha = 0.45f)
                            )
                        ) {
                            append(word)
                            if (wIdx < words.lastIndex) append(" ")
                        }
                    }
                }
                Text(
                    text = styled,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        lineHeight = 35.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable { onTapLine(index) }
                )
            } else {
                Text(
                    text = line,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White.copy(alpha = (0.42f - distance * 0.06f).coerceAtLeast(0.18f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(blurMod)
                        .clickable { onTapLine(index) }
                )
            }
        }
    }
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
