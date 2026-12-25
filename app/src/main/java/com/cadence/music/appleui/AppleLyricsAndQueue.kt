package com.cadence.music.appleui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.os.Build
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Shared compact top bar hoisted statically across Lyrics (1000145671.png) and Up Next (1000145670.png):
 * 58dp rounded-square art, overflow-gated marquee Title/Artist, 28dp Star & More circles inside 44dp hitboxes.
 */
@Composable
fun CompactPlayerTopHeader(
    track: AppleTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenMore: () -> Unit,
    onTapArtwork: () -> Unit,
    onTapArtist: () -> Unit = {},
    showArtwork: Boolean = true,
    artworkSize: Dp = AppleRuler.CompactArtSize,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showArtwork) {
            EditorialArtwork(
                track = track,
                cornerRadius = AppleRuler.CompactArtRadius,
                elevation = 8.dp,
                modifier = Modifier
                    .size(artworkSize)
                    .clickable { onTapArtwork() }
            )
        } else {
            Spacer(
                modifier = Modifier
                    .size(artworkSize)
                    .clickable { onTapArtwork() }
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            FadingMarqueeText(
                text = track.title,
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = ApplePalette.VibrancyPrimary
            )
            Spacer(Modifier.height(2.dp))
            FadingMarqueeText(
                text = track.artist,
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.1).sp
                ),
                color = ApplePalette.VibrancySecondary,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onTapArtist() }
            )
        }
        Spacer(Modifier.width(4.dp))
        PlayerActionCircle(
            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = "Favorite",
            tint = ApplePalette.VibrancyPrimary,
            onClick = onToggleFavorite
        )
        PlayerActionCircle(
            icon = Icons.Rounded.MoreVert,
            contentDescription = "More options",
            tint = ApplePalette.VibrancyPrimary,
            onClick = onOpenMore
        )
    }
}

@Composable
fun PlayerActionCircle(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = AppleMotion.PressSpring,
        label = "action_circle_press"
    )
    // 44dp invisible touch hitbox around 28dp visual circle
    Box(
        modifier = Modifier
            .size(AppleRuler.ActionCircleTouchTarget)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(AppleRuler.ActionCircleSize)
                .graphicsLayer {
                    val sc = pressScaleState.value
                    scaleX = sc
                    scaleY = sc
                }
                .clip(CircleShape)
                .background(ApplePalette.ActionCircleFrostedBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * 1:1 Lyrics screen matching 1000145671.png & vid3 #5-#9:
 * 32sp Bold word-by-word glow, tap-to-seek highlight pill, vertical alpha edge masks,
 * and right-edge floating Sing vocal slider pill.
 */
@Composable
fun AppleLyricsBody(
    track: AppleTrack,
    currentTimeSec: Float,
    isPlaying: Boolean = true,
    reduceMotion: Boolean = false,
    vocalLevel: Float,
    onVocalLevelChange: (Float) -> Unit,
    onSeekToSec: (Int) -> Unit,
    onCanvasTap: (() -> Unit)? = null,
    onUserScroll: (() -> Unit)? = null,
    onSeekToMs: ((Long) -> Unit)? = null,
    positionMsProvider: (() -> Long)? = null,
    dockVisible: Boolean = true,
    currentTimeMs: Long? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var tappedIndex by remember { mutableIntStateOf(-1) }
    var singExpanded by remember { mutableStateOf(false) }
    var userScrollCooldownActive by remember { mutableStateOf(false) }

    val polledTimeMs = currentTimeMs ?: positionMsProvider?.invoke() ?: (currentTimeSec * 1000f).toLong().coerceAtLeast(0L)
    val activeLineIndex = remember(track.id, track.lyrics, polledTimeMs, isPlaying) {
        LyricsClock.resolveActiveLineIndex(
            lineStartTimesMs = track.lyrics.map { it.startMs },
            polledTimeMs = polledTimeMs,
            isPlaying = isPlaying,
        )
    }

    // Pause auto-scroll during manual drag and for 3.5s after scrolling ends.
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userScrollCooldownActive = true
            onUserScroll?.invoke()
        } else if (userScrollCooldownActive) {
            delay(3500L)
            userScrollCooldownActive = false
        }
    }

    LaunchedEffect(activeLineIndex, reduceMotion, userScrollCooldownActive) {
        if (track.lyrics.isNotEmpty() && activeLineIndex >= 0 && !userScrollCooldownActive) {
            val targetIdx = activeLineIndex
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val desiredOffset = if (viewportHeight > 0) (viewportHeight * 0.20f).toInt() else 140
            val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
            if (visibleItem != null && !reduceMotion) {
                val delta = (visibleItem.offset - desiredOffset).toFloat()
                if (abs(delta) > 4f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = 1.0f,
                            stiffness = 220f,
                        ),
                    )
                }
            } else {
                listState.animateScrollToItem(index = targetIdx, scrollOffset = -desiredOffset)
            }
        }
    }

    LaunchedEffect(tappedIndex) {
        if (tappedIndex >= 0) {
            delay(280)
            tappedIndex = -1
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (onCanvasTap != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCanvasTap,
                    )
                } else {
                    Modifier
                }
            )
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = AppleRuler.PlayerGutter,
                end = if (singExpanded) 68.dp else AppleRuler.PlayerGutter,
                top = 56.dp,
                bottom = if (dockVisible) 220.dp else 48.dp
            ),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithCache {
                    val fadeBrush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.08f to Color.Black,
                        (if (dockVisible) 0.70f else 0.90f) to Color.Black,
                        1.0f to Color.Transparent,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                    }
                }
        ) {
            if (track.lyrics.isEmpty()) {
                item(key = "lyrics_empty", contentType = "lyrics_empty") {
                    Text(
                        text = "Lyrics aren't available for this song yet.",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 48.dp)
                    )
                }
            }
            itemsIndexed(
                items = track.lyrics,
                key = { idx, line -> "${line.startMs}_$idx" },
                contentType = { _, line -> if (line.wordTimings.isNotEmpty()) "lyric_word" else "lyric_line" },
            ) { index, line ->
                val isActive = activeLineIndex >= 0 && index == activeLineIndex
                val isPast = activeLineIndex >= 0 && index < activeLineIndex
                val distance = if (activeLineIndex >= 0) abs(index - activeLineIndex) else index + 1
                val nextStartMs = track.lyrics.getOrNull(index + 1)?.startMs ?: (line.endMs.coerceAtLeast(line.startMs + 4500L))
                val effectiveEndMs = minOf(line.endMs, nextStartMs).coerceAtLeast(line.startMs + 400L)

                val scale by animateFloatAsState(
                    targetValue = if (reduceMotion || isActive) 1.0f else 0.96f,
                    animationSpec = AppleMotion.springSpec(1.0f, 0.30f),
                    label = "lyric_scale"
                )
                val lineAlphaState = animateFloatAsState(
                    targetValue = when {
                        isActive -> 1.0f
                        isPast -> 0.42f
                        distance == 1 -> 0.64f
                        distance == 2 -> 0.48f
                        else -> 0.36f
                    },
                    animationSpec = AppleMotion.springSpec(1.0f, 0.30f),
                    label = "lyric_depth_alpha"
                )
                val highlightBg by animateColorAsState(
                    targetValue = if (tappedIndex == index) ApplePalette.TapHighlightPill else Color.Transparent,
                    label = "lyric_tap_pill"
                )

                val usesRawSyllableSpaces = remember(line.words) {
                    line.words.any { it.endsWith(" ") }
                }
                val lineText = remember(line.words, usesRawSyllableSpaces) {
                    if (usesRawSyllableSpaces) line.words.joinToString("").trim() else line.words.joinToString(" ")
                }
                val tapScaleState = animateFloatAsState(
                    targetValue = if (tappedIndex == index && !reduceMotion) 0.97f else 1f,
                    animationSpec = AppleMotion.springSpec(1.0f, 0.14f),
                    label = "lyric_tap_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(highlightBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            tappedIndex = index
                            if (onSeekToMs != null) {
                                onSeekToMs(line.startMs)
                            } else {
                                onSeekToSec(line.timeSec)
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .graphicsLayer {
                            val combinedScale = scale * tapScaleState.value
                            scaleX = combinedScale
                            scaleY = combinedScale
                            alpha = lineAlphaState.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                ) {
                    Column {
                        if (isActive) {
                            ActiveKaraokeLyricLine(
                                line = line,
                                lineEndMs = effectiveEndMs,
                                polledTimeMs = polledTimeMs,
                                isPlaying = isPlaying,
                                reduceMotion = reduceMotion,
                            )
                        } else {
                            Text(
                                text = lineText,
                                color = ApplePalette.VibrancyPrimary,
                                fontSize = AppleRuler.LyricFontSize,
                                lineHeight = AppleRuler.LyricLineHeight,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.56).sp
                            )
                        }
                        if (!line.romanization.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = line.romanization,
                                color = if (isActive) ApplePalette.VibrancySecondary else ApplePalette.VibrancyTertiary,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 1:1 Up Next / Queue screen matching 1000145670.png:
 * 3 equal-width 38dp capsule pills (Shuffle, Repeat, Autoplay), History / Clear row,
 * Continue Playing subtitle, 48dp artwork rows on 60dp pitch with drag handles.
 */
@Composable
fun AppleQueueBody(
    currentTrack: AppleTrack,
    queue: List<AppleTrack>,
    shuffleEnabled: Boolean,
    repeatMode: AppleRepeatMode,
    autoplayEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onClearHistory: () -> Unit,
    onSelectTrack: (AppleTrack) -> Unit,
    history: List<AppleTrack> = emptyList(),
    modifier: Modifier = Modifier
) {
    val activePillTint = remember(currentTrack.id, currentTrack.accentColor) {
        lerp(currentTrack.accentColor, Color.White, 0.56f)
    }
    val upcomingQueue = remember(queue, currentTrack.id) {
        queue.filterNot { it.id == currentTrack.id }
    }
    Column(modifier = modifier.fillMaxSize()) {
        Spacer(Modifier.height(16.dp))
        // 3 equal-width 38dp capsule pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(AppleRuler.UpNextPillGap)
        ) {
            QueueModePill(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                active = shuffleEnabled,
                activeTint = activePillTint,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = if (repeatMode == AppleRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                active = repeatMode != AppleRepeatMode.OFF,
                activeTint = activePillTint,
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = Icons.Rounded.AllInclusive,
                contentDescription = "Autoplay",
                active = autoplayEnabled,
                activeTint = activePillTint,
                onClick = onToggleAutoplay,
                modifier = Modifier.weight(1f)
            )
        }

        // History / Clear header row — hidden unless history is non-empty
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppleRuler.PlayerGutter, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "History",
                    color = ApplePalette.VibrancyPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Clear",
                    color = activePillTint,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onClearHistory() }
                )
            }
        }

        // Continue Playing header (no fake AI subtitle)
        Text(
            text = "Continue Playing",
            color = ApplePalette.VibrancyPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 8.dp)
        )

        Spacer(Modifier.height(4.dp))

        // Queue list with 48dp artwork on 60dp row pitch
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithCache {
                    val queueFadeBrush = Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.84f to Color.Black,
                        1.0f to Color.Transparent,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = queueFadeBrush, blendMode = BlendMode.DstIn)
                    }
                },
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            itemsIndexed(
                items = upcomingQueue,
                key = { _, t -> t.id },
                contentType = { _, _ -> "queue_track_row" },
            ) { _, track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppleRuler.QueueRowPitch)
                        .clickable { onSelectTrack(track) }
                        .padding(horizontal = AppleRuler.PlayerGutter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialArtwork(
                        track = track,
                        cornerRadius = AppleRuler.QueueArtRadius,
                        modifier = Modifier.size(AppleRuler.QueueArtSize)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    // Subtle 3-bar drag handle (~32% white) matching Apple Music Android
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(1.8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.32f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueModePill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    activeTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeTint else ApplePalette.VibrancyFill,
        label = "queue_pill_bg"
    )
    Box(
        modifier = modifier
            .height(AppleRuler.UpNextPillHeight)
            .clip(CircleShape)
            .background(bg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) ApplePalette.ActiveModePillInk else ApplePalette.VibrancyPrimary,
            modifier = Modifier.size(21.dp)
        )
    }
}

/**
 * R2 Apple Music smooth continuous word-to-word karaoke sweep:
 * - Scopes the 60/120Hz withFrameNanos clock inside the active line only (zero parent LazyColumn churn)
 * - Groups contiguous syllable tokens into whole-word clusters inside a FlowRow (never splits words mid-glyph)
 * - Renders completed words pure white (1.0f), upcoming words clean dim white (0.38f, unblurred),
 *   and the sweeping word with a ~18% feathered left-to-right Brush.horizontalGradient, subtle glow, and -2dp lift.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveKaraokeLyricLine(
    line: AppleLyricLine,
    lineEndMs: Long,
    polledTimeMs: Long,
    isPlaying: Boolean,
    reduceMotion: Boolean,
) {
    val latestPolledMs by rememberUpdatedState(polledTimeMs)
    var displayedTimeMs by remember(line.startMs, line.words) {
        mutableLongStateOf(if (!isPlaying && polledTimeMs <= 0L) 0L else polledTimeMs)
    }

    LaunchedEffect(line.startMs, isPlaying) {
        if (!isPlaying) {
            displayedTimeMs = latestPolledMs.coerceAtLeast(0L)
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val deltaMs = if (lastFrameNanos == 0L) 16L else (frameNanos - lastFrameNanos) / 1_000_000L
                lastFrameNanos = frameNanos
                displayedTimeMs = LyricsClock.stepPositionMs(
                    displayedMs = displayedTimeMs,
                    polledMs = latestPolledMs,
                    frameDeltaMs = deltaMs,
                    isPlaying = true,
                )
            }
        }
    }

    // Snap immediately when user seeks or playback pauses
    LaunchedEffect(polledTimeMs, isPlaying) {
        if (!isPlaying || abs(polledTimeMs - displayedTimeMs) > LyricsClock.SEEK_JUMP_THRESHOLD_MS) {
            displayedTimeMs = polledTimeMs
        }
    }

    val clusters = remember(line.words, line.wordTimings, line.startMs, lineEndMs) {
        LyricsClock.groupIntoWordClustersWithTimings(
            words = line.words,
            wordTimings = line.wordTimings,
            lineStartMs = line.startMs,
            lineEndMs = lineEndMs,
        )
    }

    val activeWhite = Color.White
    val upcomingWhite = Color.White.copy(alpha = 0.38f)
    val baseStyle = remember {
        TextStyle(
            fontSize = AppleRuler.LyricFontSize,
            lineHeight = AppleRuler.LyricLineHeight,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.56).sp,
            color = activeWhite,
        )
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        clusters.forEach { cluster ->
            val progress = LyricsClock.computeClusterWordProgress(displayedTimeMs, cluster)
            val liftDp = if (progress > 0f) LyricsClock.computeActiveWordLiftDp(progress, reduceMotion) else 0f

            Text(
                text = cluster.text,
                style = baseStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = liftDp.dp.toPx()
                        compositingStrategy = if (progress > 0f && progress < 1f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        when {
                            progress >= 1f -> Unit
                            progress <= 0f -> {
                                drawRect(
                                    color = upcomingWhite,
                                    blendMode = BlendMode.SrcIn,
                                )
                            }
                            else -> {
                                val stops = LyricsClock.computeFeatheredStops(progress)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to activeWhite,
                                        stops.solidEnd to activeWhite,
                                        stops.featherEnd to upcomingWhite,
                                        1f to upcomingWhite,
                                    ),
                                    blendMode = BlendMode.SrcIn,
                                )
                            }
                        }
                    },
            )
        }
    }
}

