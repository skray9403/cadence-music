package com.cadence.music.v710ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.LyricsClock

/**
 * Full-Screen v7.1.0 Now Playing Sheet:
 * - music_player.xml geometry (24dp phone / 78dp tablet artwork margins, 32dp seekbar padding)
 * - Playing (1.0x, 15dp shadow) vs Paused (0.84x, 8dp shadow) artwork state
 * - Synced Lyrics mode: 0dp flat baseline, 26sp active / 22sp secondary, 32dp synced / 40dp static gaps,
 *   10dp / 6dp intro dots, and 30dp DstIn vertical fade masks
 * - Queue mode: Shuffle / Repeat / Autoplay pills + exact v7.1.0 Autoplay copy
 */
@Composable
fun V710NowPlayingSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val view = LocalView.current
    var mode by remember { mutableStateOf(V710PlayerMode.ARTWORK) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // 60fps smooth playback clock for scrubber + synced lyrics
    var livePositionMs by remember(track.id) { mutableLongStateOf(state.positionMsProvider()) }
    LaunchedEffect(track.id, state.isPlaying) {
        while (true) {
            withFrameNanos {
                livePositionMs = state.positionMsProvider()
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY.coerceAtLeast(0f)
            }
            .clip(RoundedCornerShape(topStart = V710Dimens.RadiusSheet, topEnd = V710Dimens.RadiusSheet))
            .background(Color(0xFF0E0E10)),
    ) {
        val isTablet = maxWidth >= 600.dp

        V710AmbientMeshBackdrop(
            primaryColor = track.accentColor,
            secondaryColor = track.warmPillTint,
            isPlaying = state.isPlaying,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag Handle (swipe down to dismiss)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (dragOffsetY > 180f) {
                                    V710Haptics.gestureEnd(view)
                                    onDismiss()
                                }
                                dragOffsetY = 0f
                            },
                            onDragCancel = { dragOffsetY = 0f },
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
                        livePositionMs = livePositionMs,
                        isTablet = isTablet,
                        actions = actions,
                        onOpenArtist = {
                            actions.onOpenArtistByTrack(track)
                            onDismiss()
                        },
                        onOpenSettings = onOpenSettings,
                    )

                    V710PlayerMode.LYRICS -> V710LyricsModeBody(
                        track = track,
                        state = state,
                        livePositionMs = livePositionMs,
                        actions = actions,
                        onOpenSettings = onOpenSettings,
                    )

                    V710PlayerMode.QUEUE -> V710QueueModeBody(
                        track = track,
                        state = state,
                        actions = actions,
                        onOpenSettings = onOpenSettings,
                    )
                }
            }

            // Bottom Mode Toggle Row (Lyrics, Audio/Settings, Queue; Sing hidden by default)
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
    livePositionMs: Long,
    isTablet: Boolean,
    actions: AppleBridgeActions,
    onOpenArtist: () -> Unit,
    onOpenSettings: () -> Unit,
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

        // Artwork Card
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

        // Metadata Row (Title, Artist, Favorite Star, More)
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
                        onOpenSettings()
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

        // Minimal v7.1.0 Scrubber (32dp horizontal padding)
        V710MinimalScrubber(
            positionMs = livePositionMs,
            durationMs = state.durationMsProvider(),
            onSeekFraction = actions::onSeekFraction,
            modifier = Modifier.padding(horizontal = V710Dimens.SeekbarPaddingHorizontal),
        )

        // Audio Quality Badge Pill
        if (state.audioBadge.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(V710Dimens.RadiusXs + 2.dp))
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
    livePositionMs: Long,
    actions: AppleBridgeActions,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    val lines = track.lyrics
    val listState = rememberLazyListState()
    val hasSynced = remember(lines) { lines.any { it.startMs > 0L } }
    val lineStartTimes = remember(lines) { lines.map { it.startMs } }
    val activeIdx = remember(lineStartTimes, livePositionMs, state.isPlaying) {
        if (lineStartTimes.isEmpty()) -1 else LyricsClock.resolveActiveLineIndex(lineStartTimes, livePositionMs, state.isPlaying)
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size) {
            listState.animateScrollToItem(index = activeIdx, scrollOffset = -180)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenSettings,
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

                    // Calm 0dp flat baseline (no vertical jump), crisp alpha & scale hierarchy
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(V710Dimens.RadiusSheet))
                            .clickable {
                                if (hasSynced && durationMs > 1L) {
                                    V710Haptics.scrubTick(view)
                                    actions.onSeekFraction((line.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                            .padding(vertical = 2.dp),
                    ) {
                        Text(
                            text = textLine,
                            style = if (isActive) V710Typography.LyricsActive else V710Typography.LyricsInactive,
                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.42f),
                        )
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

@Composable
private fun V710QueueModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenSettings,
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
                        "Autoplaying similar music"
                    } else {
                        "Similar music will keep playing"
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

        val upcoming = state.queue
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .v710VerticalFadeMask(topFeather = 12.dp, bottomFeather = V710Dimens.QueueBottomGradientHeight),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(upcoming, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(V710Dimens.TrackRowHeight)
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
                            color = if (item.id == track.id) Color(0xFFFF6B7A) else Color.White,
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
            .border(
                width = if (active) 0.dp else 0.dp,
                color = Color.Transparent,
                shape = RoundedCornerShape(V710Dimens.RadiusL),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.Black else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(24.dp),
        )
    }
}
