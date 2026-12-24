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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = AppleRuler.PlayerGutter, end = 24.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = AppleRuler.CompactArtRadius,
            elevation = 8.dp,
            modifier = Modifier
                .size(AppleRuler.CompactArtSize)
                .clickable { onTapArtwork() }
        )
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
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var tappedIndex by remember { mutableIntStateOf(-1) }
    var singExpanded by remember { mutableStateOf(false) }

    val hasWordSyncedLyrics = remember(track.id, track.lyrics) {
        track.lyrics.any { it.wordTimings.size == it.words.size && it.wordTimings.isNotEmpty() }
    }
    val polledTimeMs by rememberUpdatedState((currentTimeSec * 1000f).toLong())
    var displayedTimeMs by remember(track.id) { mutableLongStateOf(polledTimeMs) }

    // Only run the 60/120fps frame clock when real per-word timestamps exist (avoids 120Hz GC churn on line-synced LRC)
    LaunchedEffect(track.id, isPlaying, hasWordSyncedLyrics) {
        if (!isPlaying || !hasWordSyncedLyrics) {
            displayedTimeMs = polledTimeMs
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val deltaMs = if (lastFrameNanos == 0L) 16L else (frameNanos - lastFrameNanos) / 1_000_000L
                lastFrameNanos = frameNanos
                displayedTimeMs = LyricsClock.stepPositionMs(
                    displayedMs = displayedTimeMs,
                    polledMs = polledTimeMs,
                    frameDeltaMs = deltaMs,
                    isPlaying = true,
                )
            }
        }
    }

    val effectiveTimeMs = if (hasWordSyncedLyrics) displayedTimeMs else polledTimeMs
    val activeLineIndex = remember(track.id, effectiveTimeMs) {
        val idx = track.lyrics.indexOfLast { effectiveTimeMs >= it.startMs }
        idx.coerceAtLeast(0)
    }

    LaunchedEffect(activeLineIndex, reduceMotion) {
        if (track.lyrics.isNotEmpty()) {
            val targetIdx = activeLineIndex.coerceAtLeast(0)
            val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
            if (visibleItem != null && !reduceMotion) {
                val desiredOffset = 140
                val delta = (visibleItem.offset - desiredOffset).toFloat()
                if (abs(delta) > 4f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = AppleMotion.springSpec(1.0f, 0.36f),
                    )
                }
            } else {
                listState.animateScrollToItem(index = targetIdx, scrollOffset = -140)
            }
        }
    }

    LaunchedEffect(tappedIndex) {
        if (tappedIndex >= 0) {
            delay(280)
            tappedIndex = -1
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = AppleRuler.PlayerGutter,
                end = if (singExpanded) 68.dp else AppleRuler.PlayerGutter,
                top = 56.dp,
                bottom = 180.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.08f to Color.Black,
                            0.84f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            if (track.lyrics.isEmpty()) {
                item {
                    Text(
                        text = "Lyrics aren't available for this song yet.",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 48.dp)
                    )
                }
            }
            itemsIndexed(track.lyrics) { index, line ->
                val isActive = index == activeLineIndex
                val isPast = index < activeLineIndex
                val distance = abs(index - activeLineIndex)
                val lineHasWordTimings = line.wordTimings.size == line.words.size && line.wordTimings.isNotEmpty()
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
                            onSeekToSec(line.timeSec)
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
                        if (isActive && lineHasWordTimings) {
                            val annotated = buildAnnotatedString {
                                line.words.forEachIndexed { wIdx, word ->
                                    val rawFill = LyricsClock.computeWordFillProgress(
                                        displayedTimeMs = effectiveTimeMs,
                                        lineStartMs = line.startMs,
                                        lineEndMs = effectiveEndMs,
                                        words = line.words,
                                        wordIndex = wIdx,
                                        wordTimings = line.wordTimings,
                                    )
                                    val easedFill = FastOutSlowInEasing.transform(rawFill)
                                    val wordColor = lerp(ApplePalette.VibrancyTertiary, ApplePalette.VibrancyPrimary, easedFill)
                                    withStyle(SpanStyle(color = wordColor)) {
                                        append(word)
                                        if (!usesRawSyllableSpaces && wIdx < line.words.lastIndex) append(" ")
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                fontSize = AppleRuler.LyricFontSize,
                                lineHeight = AppleRuler.LyricLineHeight,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.56).sp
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

        // Floating right-edge Apple Music Sing vocal-slider pill (only when lyrics exist)
        if (track.lyrics.isNotEmpty()) Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp)
                .width(AppleRuler.SingPillWidth)
                .clip(RoundedCornerShape(21.dp))
                .background(ApplePalette.SingPillSurface)
                .border(0.75.dp, ApplePalette.SingPillBorder, RoundedCornerShape(21.dp))
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (singExpanded) ApplePalette.SingPillActiveBg else Color.Transparent)
                    .clickable { singExpanded = !singExpanded },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (vocalLevel > 0.05f) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    contentDescription = "Apple Music Sing",
                    tint = if (singExpanded) ApplePalette.SingPillActiveInk else ApplePalette.VibrancyPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (singExpanded) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(116.dp)
                        .clip(CircleShape)
                        .background(ApplePalette.VibrancyFaint)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { change, _ ->
                                change.consume()
                                val pct = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                onVocalLevelChange(pct)
                            }
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(vocalLevel.coerceIn(0.05f, 1f))
                            .clip(CircleShape)
                            .background(ApplePalette.VibrancyPrimary)
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = "Lyrics translation",
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Vocal level",
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(16.dp)
                )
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
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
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
                activeTint = currentTrack.warmPillTint,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = if (repeatMode == AppleRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                active = repeatMode != AppleRepeatMode.OFF,
                activeTint = currentTrack.warmPillTint,
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = Icons.Rounded.AllInclusive,
                contentDescription = "Autoplay",
                active = autoplayEnabled,
                activeTint = currentTrack.warmPillTint,
                onClick = onToggleAutoplay,
                modifier = Modifier.weight(1f)
            )
        }

        // History / Clear header row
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
                color = currentTrack.warmPillTint,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { onClearHistory() }
            )
        }

        // Continue Playing + subtitle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 4.dp)
        ) {
            Text(
                text = "Continue Playing",
                color = ApplePalette.VibrancyPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (autoplayEnabled) "Autoplaying similar music" else "Up next in queue",
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.height(6.dp))

        // Queue list with 48dp artwork on 60dp row pitch
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black,
                            0.88f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                },
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(queue, key = { _, t -> t.id }) { idx, track ->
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
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Reorder",
                        tint = ApplePalette.VibrancyTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (idx < queue.lastIndex) {
                    HorizontalDivider(
                        color = ApplePalette.HairlineDark,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = AppleRuler.PlayerGutter + 62.dp, end = AppleRuler.PlayerGutter)
                    )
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
