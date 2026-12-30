package com.cadence.music.v710ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.LyricsClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Full-Screen v7.1.0 Now Playing Sheet (Hybrid Upgraded):
 * - Eliminates 60fps full-sheet recomposition stall (playback-gated clock + deferred lambda reads)
 * - Live artwork palette feeding 3-lobe ambient mesh backdrop
 * - Spring drag-to-dismiss with fling velocity inside graphicsLayer
 * - Word-by-word karaoke sweep lyrics (34sp phone / 24sp tablet, 0dp calm baseline, DstIn mask,
 *   manual-scroll override pausing auto-scroll for 4s)
 * - Drag-to-reorder queue via sh.calvin.reorderable + fixed Autoplay copy
 * - Proper Track Action Sheet on `...`
 */
@Composable
fun V710NowPlayingSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit = {},
    dynamicPrimary: Color? = null,
    dynamicSecondary: Color? = null,
    isExpandedWidth: Boolean = false,
    isTabletop: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(V710PlayerMode.ARTWORK) }
    val dragOffsetY = remember { Animatable(0f) }

    // Playback-gated clock (stops ticking when paused; read via deferred lambda to avoid recomposing sheet)
    val clockMs = remember(track.id) { mutableLongStateOf(state.positionMsProvider()) }
    LaunchedEffect(track.id, state.isPlaying, mode) {
        clockMs.longValue = state.positionMsProvider()
        if (!state.isPlaying) return@LaunchedEffect
        val intervalMs = if (mode == V710PlayerMode.LYRICS) 32L else 120L
        while (true) {
            clockMs.longValue = state.positionMsProvider()
            delay(intervalMs)
        }
    }

    val backdropPrimary = dynamicPrimary ?: track.accentColor
    val backdropSecondary = dynamicSecondary ?: track.warmPillTint

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY.value.coerceAtLeast(0f)
            }
            .clip(RoundedCornerShape(topStart = V710Dimens.RadiusSheet, topEnd = V710Dimens.RadiusSheet))
            .background(colors.playerBackdropBase),
    ) {
        val isTablet = isExpandedWidth || maxWidth >= 600.dp

        V710AmbientMeshBackdrop(
            primaryColor = backdropPrimary,
            secondaryColor = backdropSecondary,
            isPlaying = state.isPlaying,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag Handle (swipe down with fling velocity + spring settle)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        val velocityTracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { velocityTracker.resetTracking() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                val velocityY = velocityTracker.calculateVelocity().y
                                if (dragOffsetY.value > 220f || velocityY > 900f) {
                                    V710Haptics.gestureEnd(view)
                                    onDismiss()
                                    scope.launch { dragOffsetY.snapTo(0f) }
                                } else {
                                    scope.launch {
                                        dragOffsetY.animateTo(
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
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.85f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    .padding(top = 12.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f)),
                )
            }

            // Main Body: Artwork / Synced Lyrics / Queue
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(tween(V710Motion.SlideDurationMs)) togetherWith
                        fadeOut(tween(V710Motion.SheetSlideMs))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "v710_player_mode",
            ) { currentMode ->
                when (currentMode) {
                    V710PlayerMode.ARTWORK -> V710ArtworkModeBody(
                        track = track,
                        state = state,
                        positionMsProvider = { clockMs.longValue },
                        isTablet = isTablet && !isTabletop,
                        actions = actions,
                        onOpenArtist = {
                            actions.onOpenArtistByTrack(track)
                            onDismiss()
                        },
                        onOpenSettings = onOpenSettings,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )

                    V710PlayerMode.LYRICS -> V710LyricsModeBody(
                        track = track,
                        state = state,
                        positionMsProvider = { clockMs.longValue },
                        isTablet = isTablet,
                        actions = actions,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )

                    V710PlayerMode.QUEUE -> V710QueueModeBody(
                        track = track,
                        state = state,
                        colors = colors,
                        actions = actions,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )
                }
            }

            // Bottom Mode Toggle Row (Lyrics, Audio Settings, Queue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 44.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                V710ModeToggleIcon(
                    icon = Icons.Rounded.FormatQuote,
                    label = "Lyrics",
                    active = mode == V710PlayerMode.LYRICS,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        mode = if (mode == V710PlayerMode.LYRICS) V710PlayerMode.ARTWORK else V710PlayerMode.LYRICS
                    },
                )
                V710ModeToggleIcon(
                    icon = Icons.Rounded.Tune,
                    label = "Audio Settings",
                    active = false,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        onOpenSettings()
                    },
                )
                V710ModeToggleIcon(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Playing Next",
                    active = mode == V710PlayerMode.QUEUE,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        mode = if (mode == V710PlayerMode.QUEUE) V710PlayerMode.ARTWORK else V710PlayerMode.QUEUE
                    },
                )
            }
        }
    }
}

@Composable
private fun V710ArtworkModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    positionMsProvider: () -> Long,
    isTablet: Boolean,
    actions: AppleBridgeActions,
    onOpenArtist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.84f,
        animationSpec = tween(V710Motion.MiniExpandDurationMs, easing = V710Motion.MiniExpandEasing),
        label = "art_scale",
    )
    val artShadow by animateDpAsState(
        targetValue = if (state.isPlaying) V710Dimens.NowPlayingArtShadowPlaying else V710Dimens.NowPlayingArtShadowPaused,
        animationSpec = tween(V710Motion.MiniExpandDurationMs, easing = V710Motion.MiniExpandEasing),
        label = "art_shadow",
    )
    val artMargin = if (isTablet) V710Dimens.NowPlayingArtMarginTablet else V710Dimens.NowPlayingArtMarginPhone

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.5f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = artMargin),
            contentAlignment = Alignment.Center,
        ) {
            V710Artwork(
                artUrl = track.artUrl,
                artRes = track.artRes,
                contentDescription = track.title,
                cornerRadius = V710Dimens.RadiusL,
                shadowElevation = artShadow,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    },
            )
        }

        Spacer(Modifier.weight(0.6f))

        // Metadata Row (Title, Artist, Favorite Star, More -> Track Action Sheet)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = V710Dimens.SeekbarPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = V710Typography.PlayerTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = V710Typography.PlayerSubtitle,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onOpenArtist),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        V710Haptics.confirm(view)
                        actions.onToggleFavorite()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        V710Haptics.scrubTick(view)
                        onOpenTrackActions()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "More",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Deferred-read minimal v7.1.0 Scrubber (32dp horizontal padding)
        V710MinimalScrubberDeferred(
            positionMsProvider = positionMsProvider,
            durationMsProvider = state.durationMsProvider,
            onSeekFraction = actions::onSeekFraction,
            modifier = Modifier.padding(horizontal = V710Dimens.SeekbarPaddingHorizontal),
        )

        if (state.audioBadge.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(V710Dimens.RadiusS))
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = state.audioBadge,
                    style = V710Typography.NavLabel,
                    color = Color.White.copy(alpha = 0.86f),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Transport Controls (52dp Play/Pause inside 66dp touch target)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onSkipPrevious()
                },
                modifier = Modifier.size(V710Dimens.NowPlayingTransportTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }

            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onPlayPause()
                },
                modifier = Modifier.size(V710Dimens.NowPlayingTransportTouchTarget),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(V710Dimens.NowPlayingTransportPlaySize),
                )
            }

            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onSkipNext()
                },
                modifier = Modifier.size(V710Dimens.NowPlayingTransportTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }

        Spacer(Modifier.weight(0.4f))
    }
}

@Composable
private fun V710CompactHeader(
    track: AppleTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMore: () -> Unit,
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusM,
            modifier = Modifier.size(V710Dimens.NowPlayingCompactThumb),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = V710Typography.BodyLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = V710Typography.RowSubtitle,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = {
                V710Haptics.confirm(view)
                onToggleFavorite()
            },
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = "Favorite",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onMore,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun V710LyricsModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    positionMsProvider: () -> Long,
    isTablet: Boolean,
    actions: AppleBridgeActions,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val lines = track.lyrics
    val listState = rememberLazyListState()
    val hasSynced = remember(lines) { lines.any { it.startMs > 0L } }
    val lineStartTimes = remember(lines) { lines.map { it.startMs } }

    // Only recomposes when the active line index actually changes (not every frame!)
    val activeIdx by remember(lineStartTimes, state.isPlaying) {
        derivedStateOf {
            if (lineStartTimes.isEmpty()) -1
            else LyricsClock.resolveActiveLineIndex(lineStartTimes, positionMsProvider(), state.isPlaying)
        }
    }

    // Manual-scroll override: pause auto-scroll for 4s after user drags the list
    var userScrollingUntilMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start || interaction is DragInteraction.Stop) {
                userScrollingUntilMs = System.currentTimeMillis() + 4000L
            }
        }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size && System.currentTimeMillis() > userScrollingUntilMs) {
            listState.animateScrollToItem(index = activeIdx, scrollOffset = -180)
        }
    }

    val activeStyle = if (isTablet) V710Typography.LyricsActiveTablet else V710Typography.LyricsActive

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenTrackActions,
        )

        if (state.isLoadingLyrics) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Row(horizontalArrangement = Arrangement.spacedBy(V710Dimens.LyricsIntroDotGap)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(V710Dimens.LyricsIntroDotSize)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.72f)),
                        )
                    }
                }
            }
        } else if (lines.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Lyrics not available for this song.",
                    style = V710Typography.BodyLarge,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        } else {
            val spacing = if (hasSynced) V710Dimens.LyricsSyncedGap else V710Dimens.LyricsStaticGap
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .v710VerticalFadeMask(
                        topFeather = V710Dimens.LyricsFeatherHeight,
                        bottomFeather = V710Dimens.LyricsFeatherHeight,
                    ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                itemsIndexed(lines, key = { index, line -> "${index}_${line.startMs}" }) { index, line ->
                    val isActive = index == activeIdx
                    val textLine = remember(line.words) { line.words.joinToString(" ") }
                    val durationMs = state.durationMsProvider().coerceAtLeast(1L)
                    val lineAlpha by animateFloatAsState(
                        targetValue = if (isActive) 1.0f else 0.42f,
                        animationSpec = tween(V710Motion.SlideDurationMs),
                        label = "lyric_alpha_$index",
                    )

                    // Calm 0dp flat baseline (no vertical jump, no reflow on line change!)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(V710Dimens.RadiusSheet))
                            .clickable {
                                if (hasSynced && durationMs > 1L) {
                                    userScrollingUntilMs = 0L
                                    V710Haptics.scrubTick(view)
                                    actions.onSeekFraction((line.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                            .padding(vertical = 2.dp),
                    ) {
                        if (isActive && hasSynced) {
                            Text(
                                text = textLine,
                                style = activeStyle,
                                color = Color.White,
                                modifier = Modifier
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        val progress = resolveLineSweepProgress(line, positionMsProvider())
                                        val featherPx = V710Dimens.LyricsFeatherHeight.toPx().coerceAtLeast(24f)
                                        val edgeX = (size.width + featherPx) * progress
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.White,
                                                    Color.White.copy(alpha = 0.42f),
                                                ),
                                                startX = (edgeX - featherPx).coerceAtLeast(0f),
                                                endX = edgeX.coerceAtLeast(1f),
                                            ),
                                            blendMode = BlendMode.Modulate,
                                        )
                                    },
                            )
                        } else {
                            Text(
                                text = textLine,
                                style = activeStyle,
                                color = Color.White,
                                modifier = Modifier.graphicsLayer { alpha = lineAlpha },
                            )
                        }

                        if (!line.romanization.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = line.romanization,
                                style = V710Typography.BodyMedium,
                                color = Color.White.copy(alpha = if (isActive) 0.78f else 0.34f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveLineSweepProgress(line: AppleLyricLine, positionMs: Long): Float {
    val start = line.startMs
    val end = line.endMs.coerceAtLeast(start + 800L)
    if (positionMs <= start) return 0f
    if (positionMs >= end) return 1f
    val timings = line.wordTimings
    if (timings.size >= 2) {
        val lastIdx = timings.lastIndex
        val passed = timings.count { it.first <= positionMs }
        return (passed.toFloat() / (lastIdx + 1).toFloat()).coerceIn(0f, 1f)
    }
    return ((positionMs - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
}

@Composable
private fun V710QueueModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    colors: V710ColorScheme,
    actions: AppleBridgeActions,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val lazyListState = rememberLazyListState()
    val upcoming = remember(state.queue) { state.queue }
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (from.index in upcoming.indices && to.index in upcoming.indices) {
            V710Haptics.scrubTick(view)
            actions.onReorderUpcoming(from.index, to.index)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenTrackActions,
        )

        // Queue Controls Header (Continue Playing + Shuffle, Repeat, Autoplay)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = V710Dimens.QueueHeaderUpNextRightMargin,
                    top = V710Dimens.QueueHeaderUpNextVerticalMargin,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Continue Playing",
                    style = V710Typography.BodyLarge,
                    color = Color.White,
                )
                Text(
                    text = if (state.autoplayEnabled) {
                        "Similar music will keep playing"
                    } else {
                        "Autoplay is off"
                    },
                    style = V710Typography.CardSubtitle,
                    color = Color.White.copy(alpha = 0.64f),
                )
            }
            V710QueueTogglePill(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                active = state.shuffleEnabled,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onToggleShuffle()
                },
            )
            Spacer(Modifier.width(8.dp))
            V710QueueTogglePill(
                icon = if (state.repeatMode == AppleRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                active = state.repeatMode != AppleRepeatMode.OFF,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onCycleRepeat()
                },
            )
            Spacer(Modifier.width(8.dp))
            V710QueueTogglePill(
                icon = Icons.Rounded.AllInclusive,
                contentDescription = "Autoplay",
                active = state.autoplayEnabled,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onToggleAutoplay(!state.autoplayEnabled)
                },
            )
        }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .v710VerticalFadeMask(topFeather = 12.dp, bottomFeather = V710Dimens.QueueBottomGradientHeight),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(upcoming, key = { idx, item -> "${idx}_${item.id}" }) { idx, item ->
                ReorderableItem(reorderState, key = "${idx}_${item.id}") { isDragging ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(V710Dimens.TrackRowHeight)
                            .background(if (isDragging) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                V710Haptics.confirm(view)
                                actions.onSelectTrack(item)
                            }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        V710Artwork(
                            artUrl = item.artUrl,
                            artRes = item.artRes,
                            contentDescription = item.title,
                            cornerRadius = V710Dimens.RadiusS,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = V710Typography.RowTitle,
                                color = if (item.id == track.id) colors.nowPlayingHighlight else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = V710Typography.RowSubtitle,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Reorder",
                            tint = Color.White.copy(alpha = 0.48f),
                            modifier = Modifier
                                .size(24.dp)
                                .draggableHandle(
                                    onDragStarted = { V710Haptics.longPress(view) },
                                    onDragStopped = { V710Haptics.gestureEnd(view) },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V710QueueTogglePill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(V710Dimens.RadiusM))
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(V710Dimens.QueueTogglePadding),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.Black else Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun V710ModeToggleIcon(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(V710Dimens.RadiusL))
            .background(if (active) Color.White.copy(alpha = 0.88f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.Black else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp),
        )
    }
}
