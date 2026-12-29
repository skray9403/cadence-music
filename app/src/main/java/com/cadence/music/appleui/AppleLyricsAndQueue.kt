package com.cadence.music.appleui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.CompositionLocalProvider
import com.slapps.cupertino.CupertinoSwipeBox
import com.slapps.cupertino.ExperimentalCupertinoApi
import com.slapps.cupertino.LocalContainerColor
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.filled.Mic
import com.slapps.cupertino.icons.filled.MicSlash
import com.slapps.cupertino.icons.filled.Play
import com.slapps.cupertino.icons.filled.Star
import com.slapps.cupertino.icons.outlined.Infinity
import com.slapps.cupertino.icons.outlined.Repeat
import com.slapps.cupertino.icons.outlined.Shuffle
import com.slapps.cupertino.icons.outlined.Star
import com.slapps.cupertino.swipebox.CupertinoSwipeBoxItem
import com.slapps.cupertino.swipebox.SwipeBoxStates
import com.slapps.cupertino.swipebox.rememberCupertinoSwipeBoxState
import kotlinx.coroutines.launch
import com.slapps.cupertino.theme.CupertinoTheme
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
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
            .padding(start = 24.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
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
                    fontWeight = FontWeight.SemiBold,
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
            icon = if (isFavorite) CupertinoIcons.Filled.Star else CupertinoIcons.Outlined.Star,
            contentDescription = "Favorite",
            tint = ApplePalette.VibrancyPrimary,
            onClick = onToggleFavorite
        )
        Spacer(Modifier.width(4.dp))
        PlayerActionCircle(
            icon = AppleVectorIcons.MoreVert,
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
 * - Externally hoistable [listState] so callers (AppleNowPlayingSheet) can unmount the inactive
 *   Lyrics layer without losing scroll position.
 * - Zero 120Hz Composition-phase reads: activeLineIndex is isolated inside derivedStateOf and
 *   live positionMsProvider ticks are read strictly inside ActiveKaraokeLyricLine's frame clock.
 * - Smoothly animated contentPadding and vertical alpha edge masks for the full-height overlay dock.
 * - Right-edge floating Sing vocal slider pill restoring vocalLevel control.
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
    dockAlphaProvider: (() -> Float)? = null,
    currentTimeMs: Long? = null,
    listState: LazyListState = rememberLazyListState(),
    isLyricsLoading: Boolean = false,
    dockHeightDp: Dp = 282.dp,
    bottomClearanceOverride: Dp? = null,
    showSingControl: Boolean = false,
    modifier: Modifier = Modifier
) {
    var tappedIndex by remember(track.id) { mutableIntStateOf(-1) }
    var singExpanded by remember { mutableStateOf(false) }
    var userScrollCooldownActive by remember(track.id) { mutableStateOf(false) }
    var lastAutoScrolledLine by remember(track.id) { mutableIntStateOf(-1) }
    var pendingSeekTargetIndex by remember(track.id) { mutableIntStateOf(-1) }
    var pendingSeekTick by remember(track.id) { mutableIntStateOf(0) }

    val latestCurrentTimeMs by rememberUpdatedState(currentTimeMs)
    val latestPositionMsProvider by rememberUpdatedState(positionMsProvider)
    val latestCurrentTimeSec by rememberUpdatedState(currentTimeSec)
    val latestIsPlaying by rememberUpdatedState(isPlaying)

    val lineStartTimesMs = remember(track.id, track.lyrics) {
        track.lyrics.map { it.startMs }
    }

    // Isolate live playback position reads inside derivedStateOf so AppleLyricsBody
    // only recomposes when the active line index actually changes.
    val activeLineIndex by remember(track.id, lineStartTimesMs) {
        derivedStateOf {
            val timeMs = latestCurrentTimeMs
                ?: latestPositionMsProvider?.invoke()
                ?: (latestCurrentTimeSec * 1000f).toLong().coerceAtLeast(0L)
            LyricsClock.resolveActiveLineIndex(
                lineStartTimesMs = lineStartTimesMs,
                polledTimeMs = timeMs,
                isPlaying = latestIsPlaying,
            )
        }
    }

    // Lambda passed into the active karaoke line so live ticks never invalidate parent composition.
    val resolveLivePositionMs = remember {
        {
            latestCurrentTimeMs
                ?: latestPositionMsProvider?.invoke()
                ?: (latestCurrentTimeSec * 1000f).toLong().coerceAtLeast(0L)
        }
    }

    // Grace window for live backend tracks so empty lyrics show Apple-style ••• instead of flashing "unavailable"
    var lyricsSettleExpired by remember(track.id) { mutableStateOf(track.backendTrackId == null) }
    var hasSeenLyricsLoading by remember(track.id) { mutableStateOf(false) }
    LaunchedEffect(track.id, track.lyrics.isEmpty(), isLyricsLoading) {
        if (track.lyrics.isNotEmpty()) {
            lyricsSettleExpired = true
        } else if (isLyricsLoading) {
            hasSeenLyricsLoading = true
            lyricsSettleExpired = false
        } else if (hasSeenLyricsLoading || track.backendTrackId == null) {
            lyricsSettleExpired = true
        } else {
            lyricsSettleExpired = false
            delay(1_200L)
            lyricsSettleExpired = true
        }
    }
    val showLyricsLoadingDots = track.lyrics.isEmpty() && (isLyricsLoading || !lyricsSettleExpired)

    val lyricsEntranceAlphaState = animateFloatAsState(
        targetValue = if (track.lyrics.isNotEmpty()) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.34f),
        label = "lyrics_entrance_alpha",
    )

    // Parent Box in AppleNowPlayingSheet already applies navigationBarsPadding().
    val effectiveDockHeight = dockHeightDp.coerceAtLeast(268.dp)
    val targetBottomPadding = bottomClearanceOverride ?: if (dockVisible) effectiveDockHeight + 8.dp else 64.dp
    val bottomPadding by animateDpAsState(
        targetValue = targetBottomPadding,
        animationSpec = if (reduceMotion) {
            spring(dampingRatio = 1.0f, stiffness = 10_000f)
        } else {
            AppleMotion.springSpec<Dp>(dampingRatio = 1.0f, responseSec = 0.24f)
        },
        label = "lyrics_bottom_padding",
    )

    val resolvedDockFadeClearance = (effectiveDockHeight - 16.dp).coerceAtLeast(248.dp)
    val bottomFadeClearanceDpState = animateDpAsState(
        targetValue = if (dockVisible) resolvedDockFadeClearance else 8.dp,
        animationSpec = if (reduceMotion) {
            spring(dampingRatio = 1.0f, stiffness = 10_000f)
        } else {
            AppleMotion.springSpec<Dp>(dampingRatio = 1.0f, responseSec = 0.24f)
        },
        label = "lyrics_bottom_fade_clearance",
    )

    // Pause auto-scroll ONLY during real finger drags (never programmatic animateScrollBy).
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                userScrollCooldownActive = true
                onUserScroll?.invoke()
            }
        }
    }
    LaunchedEffect(userScrollCooldownActive, listState.isScrollInProgress) {
        if (userScrollCooldownActive && !listState.isScrollInProgress) {
            delay(3500L)
            userScrollCooldownActive = false
        }
    }

    LaunchedEffect(pendingSeekTargetIndex, pendingSeekTick) {
        if (pendingSeekTargetIndex >= 0) {
            delay(900L)
            pendingSeekTargetIndex = -1
        }
    }

    LaunchedEffect(track.id, activeLineIndex, isPlaying, reduceMotion, userScrollCooldownActive, pendingSeekTargetIndex) {
        if (pendingSeekTargetIndex >= 0 && activeLineIndex == pendingSeekTargetIndex) {
            pendingSeekTargetIndex = -1
        }
        val awaitingSeek = pendingSeekTargetIndex >= 0 && activeLineIndex != pendingSeekTargetIndex
        val lineChanged = activeLineIndex != lastAutoScrolledLine
        if (
            track.lyrics.isNotEmpty() &&
            activeLineIndex >= 0 &&
            !userScrollCooldownActive &&
            !awaitingSeek &&
            (isPlaying || lineChanged)
        ) {
            lastAutoScrolledLine = activeLineIndex
            val targetIdx = activeLineIndex
            val viewportHeight = listState.layoutInfo.viewportSize.height
            // Apple Music Android (1000146867.mp4): pin active lyric right beneath header (~5% down)
            val desiredOffset = if (viewportHeight > 0) (viewportHeight * 0.05f).toInt() else 36
            val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
            if (reduceMotion) {
                listState.scrollToItem(index = targetIdx, scrollOffset = -desiredOffset)
            } else if (visibleItem != null) {
                val delta = (visibleItem.offset - desiredOffset).toFloat()
                if (abs(delta) > 4f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = spring(
                            dampingRatio = 1.0f,
                            stiffness = 260f,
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
                start = 12.dp,
                end = if (showSingControl && singExpanded) 60.dp else 12.dp,
                top = 8.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithCache {
                    val h = size.height.coerceAtLeast(1f)
                    var lastStart = -1f
                    var lastEnd = -1f
                    var cachedBrush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.06f to Color.Black,
                        0.60f to Color.Black,
                        0.95f to Color.Transparent,
                        1.0f to Color.Transparent,
                    )
                    onDrawWithContent {
                        val liveDockAlpha = dockAlphaProvider?.invoke()?.coerceIn(0f, 1f)
                        val clearanceDp = if (liveDockAlpha != null) {
                            8.dp + (resolvedDockFadeClearance - 8.dp) * liveDockAlpha
                        } else {
                            bottomFadeClearanceDpState.value
                        }
                        val clearancePx = clearanceDp.toPx()
                        val featherDp = if (liveDockAlpha != null) {
                            148.dp - 8.dp * liveDockAlpha
                        } else if (dockVisible) {
                            140.dp
                        } else {
                            148.dp
                        }
                        val featherPx = featherDp.toPx()
                        val fadeEndStop = ((h - clearancePx) / h).coerceIn(0.14f, 0.99f)
                        val fadeStartStop = ((h - clearancePx - featherPx) / h)
                            .coerceIn(0.06f, (fadeEndStop - 0.02f).coerceAtLeast(0.06f))
                        if (abs(fadeStartStop - lastStart) > 0.002f || abs(fadeEndStop - lastEnd) > 0.002f) {
                            lastStart = fadeStartStop
                            lastEnd = fadeEndStop
                            cachedBrush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.06f to Color.Black,
                                fadeStartStop to Color.Black,
                                fadeEndStop to Color.Transparent,
                                1.0f to Color.Transparent,
                            )
                        }
                        drawContent()
                        drawRect(brush = cachedBrush, blendMode = BlendMode.DstIn)
                    }
                }
        ) {
            if (track.lyrics.isEmpty()) {
                if (showLyricsLoadingDots) {
                    item(key = "lyrics_loading", contentType = "lyrics_loading") {
                        AppleLyricsIntroDots(
                            reduceMotion = reduceMotion,
                            modifier = Modifier.padding(start = 16.dp, top = 52.dp),
                        )
                    }
                } else {
                    item(key = "lyrics_empty", contentType = "lyrics_empty") {
                        Text(
                            text = "Lyrics aren't available for this song yet.",
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 48.dp)
                        )
                    }
                }
            }
            itemsIndexed(
                items = track.lyrics,
                key = { idx, line -> "${track.id}_${line.startMs}_$idx" },
                contentType = { _, line -> if (line.wordTimings.isNotEmpty()) "lyric_word" else "lyric_line" },
            ) { index, line ->
                val isActive = activeLineIndex >= 0 && index == activeLineIndex
                val isPreStartLead = activeLineIndex < 0 && index == 0
                val isHighlighted = isActive || isPreStartLead
                val isPast = activeLineIndex >= 0 && index < activeLineIndex
                val distance = if (activeLineIndex >= 0) abs(index - activeLineIndex) else index
                val nextStartMs = track.lyrics.getOrNull(index + 1)?.startMs
                    ?: line.endMs.coerceAtLeast(line.startMs + 4500L)
                val effectiveEndMs = minOf(line.endMs, nextStartMs).coerceAtLeast(line.startMs + 400L)

                val scaleState = animateFloatAsState(
                    targetValue = if (reduceMotion || isHighlighted) 1.0f else 0.96f,
                    animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.34f),
                    label = "lyric_scale"
                )
                val lineAlphaState = animateFloatAsState(
                    targetValue = when {
                        isHighlighted -> 1.0f
                        isPast -> 0.36f
                        distance == 1 -> 0.46f
                        distance == 2 -> 0.38f
                        distance == 3 -> 0.30f
                        else -> 0.22f
                    },
                    animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.34f),
                    label = "lyric_depth_alpha"
                )
                val highlightBgState = animateColorAsState(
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
                        .drawBehind {
                            val bg = highlightBgState.value
                            if (bg.alpha > 0.001f) {
                                val r = 12.dp.toPx()
                                drawRoundRect(color = bg, cornerRadius = CornerRadius(r, r))
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            tappedIndex = index
                            // Clear manual scroll cooldown & hold auto-scroll until seek lands on tapped line
                            userScrollCooldownActive = false
                            pendingSeekTargetIndex = index
                            pendingSeekTick++
                            if (onSeekToMs != null) {
                                onSeekToMs(line.startMs)
                            } else {
                                onSeekToSec(line.timeSec)
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 12.dp)
                        .graphicsLayer {
                            val combinedScale = scaleState.value * tapScaleState.value
                            scaleX = combinedScale
                            scaleY = combinedScale
                            val entrance = lyricsEntranceAlphaState.value
                            alpha = lineAlphaState.value * entrance
                            translationY = if (reduceMotion) 0f else (1f - entrance) * 16.dp.toPx()
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                ) {
                    Column {
                        if (isActive) {
                            ActiveKaraokeLyricLine(
                                trackId = track.id,
                                line = line,
                                lineEndMs = effectiveEndMs,
                                resolvePositionMs = resolveLivePositionMs,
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
                                letterSpacing = (-0.56).sp,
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

        // When player controls are hidden, tapping the lower ~26% wakes controls instead of seeking a bottom lyric
        if (!dockVisible && onCanvasTap != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.26f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCanvasTap,
                    )
            )
        }

        // Right-edge floating Apple Music Sing vocal slider pill (hidden by default for Apple Music Android parity)
        if (showSingControl && track.lyrics.isNotEmpty()) {
            val singTargetClearance = bottomClearanceOverride
                ?: if (dockVisible) effectiveDockHeight + 18.dp else 72.dp
            val singBottomClearance by animateDpAsState(
                targetValue = singTargetClearance,
                animationSpec = if (reduceMotion) {
                    spring(dampingRatio = 1.0f, stiffness = 10_000f)
                } else {
                    AppleMotion.springSpec<Dp>(dampingRatio = 1.0f, responseSec = 0.24f)
                },
                label = "sing_pill_clearance",
            )
            SingVocalSliderPill(
                expanded = singExpanded,
                vocalLevel = vocalLevel,
                onToggleExpanded = { singExpanded = !singExpanded },
                onVocalLevelChange = onVocalLevelChange,
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = singBottomClearance),
            )
        }
    }
}

/**
 * Right-edge floating Apple Music Sing vocal volume pill.
 * Collapsed: 42dp circle mic toggle. Expanded: 42x180dp vertical drag slider.
 */
@Composable
private fun SingVocalSliderPill(
    expanded: Boolean,
    vocalLevel: Float,
    onToggleExpanded: () -> Unit,
    onVocalLevelChange: (Float) -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val safeLevel = vocalLevel.coerceIn(0f, 1f)
    val latestLevel by rememberUpdatedState(safeLevel)
    val latestOnChange by rememberUpdatedState(onVocalLevelChange)
    var isDragging by remember { mutableStateOf(false) }
    var edgeOvershoot by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(expanded) {
        if (!expanded) {
            isDragging = false
            edgeOvershoot = 0f
        }
    }

    val pillHeight by animateDpAsState(
        targetValue = if (expanded) 180.dp else AppleRuler.SingPillWidth,
        animationSpec = if (reduceMotion) {
            spring(dampingRatio = 1.0f, stiffness = 10_000f)
        } else {
            AppleMotion.springSpec<Dp>(dampingRatio = 0.90f, responseSec = 0.30f)
        },
        label = "sing_pill_height",
    )
    val animatedOvershootState = animateFloatAsState(
        targetValue = if (isDragging && expanded && !reduceMotion) {
            edgeOvershoot.coerceIn(-0.035f, 0.035f)
        } else {
            0f
        },
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(0.86f, 0.20f),
        label = "sing_pill_overshoot_y",
    )
    val trackSwellState = animateFloatAsState(
        targetValue = if (isDragging && expanded && !reduceMotion) 1.25f else 1f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
        label = "sing_track_swell_x",
    )
    val activeBg by animateColorAsState(
        targetValue = if (expanded) ApplePalette.SingPillActiveBg else ApplePalette.SingPillSurface,
        label = "sing_pill_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (expanded) ApplePalette.SingPillActiveInk else ApplePalette.VibrancyPrimary,
        label = "sing_pill_ink",
    )

    Box(
        modifier = modifier
            .width(AppleRuler.SingPillWidth)
            .height(pillHeight)
            .graphicsLayer {
                val overshoot = animatedOvershootState.value
                scaleY = 1f + abs(overshoot).coerceIn(0f, 0.035f)
                transformOrigin = when {
                    overshoot > 0.0005f -> TransformOrigin(0.5f, 1f)
                    overshoot < -0.0005f -> TransformOrigin(0.5f, 0f)
                    else -> TransformOrigin.Center
                }
            }
            .clip(CircleShape)
            .background(activeBg)
            .border(1.dp, ApplePalette.SingPillBorder, CircleShape)
            .then(
                if (!expanded) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleExpanded,
                    )
                } else {
                    Modifier.pointerInput(Unit) {
                        var rawAccumulator = latestLevel
                        var hitBoundary = latestLevel <= 0.001f || latestLevel >= 0.999f
                        detectVerticalDragGestures(
                            onDragStart = {
                                isDragging = true
                                rawAccumulator = latestLevel
                                edgeOvershoot = 0f
                                hitBoundary = latestLevel <= 0.001f || latestLevel >= 0.999f
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onDragEnd = {
                                isDragging = false
                                edgeOvershoot = 0f
                            },
                            onDragCancel = {
                                isDragging = false
                                edgeOvershoot = 0f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val trackPx = (180.dp - 58.dp).toPx().coerceAtLeast(1f)
                                val maxOvershootRaw = 0.035f / 0.16f
                                rawAccumulator = (rawAccumulator - dragAmount / trackPx)
                                    .coerceIn(-maxOvershootRaw, 1f + maxOvershootRaw)
                                val clamped = rawAccumulator.coerceIn(0f, 1f)
                                edgeOvershoot = when {
                                    rawAccumulator > 1f -> ((rawAccumulator - 1f) * 0.16f).coerceIn(0f, 0.035f)
                                    rawAccumulator < 0f -> (rawAccumulator * 0.16f).coerceIn(-0.035f, 0f)
                                    else -> 0f
                                }
                                val atBoundary = clamped == 0f || clamped == 1f
                                if (atBoundary && !hitBoundary) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                hitBoundary = atBoundary
                                latestOnChange(clamped)
                            },
                        )
                    }
                }
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .padding(bottom = 44.dp, top = 14.dp)
                    .width(6.dp)
                    .fillMaxHeight()
                    .graphicsLayer { scaleX = trackSwellState.value }
                    .clip(CircleShape)
                    .background(ApplePalette.SingPillActiveInk.copy(alpha = 0.22f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(safeLevel)
                        .clip(CircleShape)
                        .background(ApplePalette.SingPillActiveInk)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(AppleRuler.SingPillWidth)
                .align(Alignment.BottomCenter)
                .then(
                    if (expanded) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleExpanded,
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (safeLevel <= 0.02f) CupertinoIcons.Filled.MicSlash else CupertinoIcons.Filled.Mic,
                contentDescription = if (expanded) "Collapse vocal slider" else "Apple Music Sing vocal control",
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * R2 Apple Music smooth continuous word-to-word karaoke sweep:
 * - Scopes the 60/120Hz withFrameNanos clock inside the active line only (zero parent LazyColumn churn)
 * - Reads live position via [resolvePositionMs] strictly inside the frame loop
 * - Groups contiguous syllable tokens into whole-word clusters inside a FlowRow (never splits words mid-glyph)
 * - Delegates per-word lift & feathered gradient sweep to [KaraokeWordCluster]
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveKaraokeLyricLine(
    trackId: String,
    line: AppleLyricLine,
    lineEndMs: Long,
    resolvePositionMs: () -> Long,
    isPlaying: Boolean,
    reduceMotion: Boolean,
) {
    val latestResolvePositionMs by rememberUpdatedState(resolvePositionMs)
    var displayedTimeMs by remember(trackId, line.startMs, lineEndMs, line.words, line.wordTimings) {
        val initial = resolvePositionMs().coerceAtLeast(0L).toDouble()
        mutableDoubleStateOf(if (!isPlaying && initial <= 0.0) 0.0 else initial)
    }

    LaunchedEffect(trackId, line.startMs, lineEndMs, line.words, line.wordTimings, isPlaying) {
        if (!isPlaying) {
            displayedTimeMs = latestResolvePositionMs().coerceAtLeast(0L).toDouble()
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val deltaMs = if (lastFrameNanos == 0L) 0.0 else (frameNanos - lastFrameNanos) / 1_000_000.0
                lastFrameNanos = frameNanos
                val polledMs = latestResolvePositionMs().coerceAtLeast(0L)
                displayedTimeMs = LyricsClock.stepPositionMsPrecise(
                    displayedMs = displayedTimeMs,
                    polledMs = polledMs,
                    frameDeltaMs = deltaMs,
                    isPlaying = true,
                )
            }
        }
    }

    val clusters = remember(trackId, line.words, line.wordTimings, line.startMs, lineEndMs) {
        LyricsClock.groupIntoWordClustersWithTimings(
            words = line.words,
            wordTimings = line.wordTimings,
            lineStartMs = line.startMs,
            lineEndMs = lineEndMs,
        )
    }

    val baseStyle = remember {
        TextStyle(
            fontSize = AppleRuler.LyricFontSize,
            lineHeight = AppleRuler.LyricLineHeight,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.56).sp,
            color = Color.White,
        )
    }

    val textMeasurer = rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val spaceWidthDp = remember(textMeasurer, baseStyle, density.fontScale, density.density) {
        val measured = textMeasurer.measure(" ", style = baseStyle).size.width
        with(density) { measured.toDp() }.coerceAtLeast(4.dp)
    }

    val displayedTimeMsProvider = remember(trackId, line.startMs, lineEndMs, line.words, line.wordTimings) {
        { displayedTimeMs }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spaceWidthDp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        clusters.forEach { cluster ->
            KaraokeWordCluster(
                cluster = cluster,
                displayedTimeMsProvider = displayedTimeMsProvider,
                baseStyle = baseStyle,
                reduceMotion = reduceMotion,
            )
        }
    }
}

/**
 * Individual word cluster for [ActiveKaraokeLyricLine].
 * Calm flat baseline (0dp lift, Apple Music Android parity), soft 0.42f feathered sweep
 * from 0.42f unsung white to 1.0f white, and Offscreen FBO scoped strictly to actively
 * sweeping words (0f < progress < 1f) to eliminate idle per-word GPU allocations.
 */
@Composable
private fun KaraokeWordCluster(
    cluster: LyricsClock.WordClusterTiming,
    displayedTimeMsProvider: () -> Double,
    baseStyle: TextStyle,
    reduceMotion: Boolean,
) {
    val activeWhite = Color.White
    val upcomingAlpha = 0.42f
    val upcomingWhite = Color.White.copy(alpha = upcomingAlpha)
    val featherWidth = LyricsClock.DEFAULT_FEATHER_WIDTH

    Text(
        text = cluster.text,
        style = baseStyle,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .drawBehind {
                if (!reduceMotion) {
                    val progress = LyricsClock.computeContinuousWordProgress(displayedTimeMsProvider(), cluster)
                    val glowAlpha = LyricsClock.computeActiveWordGlowAlpha(progress)
                    if (glowAlpha > 0.005f) {
                        val center = Offset(size.width * progress.coerceIn(0.15f, 0.85f), size.height * 0.5f)
                        val radius = (size.width * 0.55f).coerceAtLeast(size.height * 0.75f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = glowAlpha * 0.46f),
                                0.6f to Color.White.copy(alpha = glowAlpha * 0.14f),
                                1f to Color.Transparent,
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                            center = center,
                        )
                    }
                }
            }
            .graphicsLayer {
                val progress = LyricsClock.computeContinuousWordProgress(displayedTimeMsProvider(), cluster)
                val isSweeping = progress > 0f && progress < 1f
                compositingStrategy = if (isSweeping) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                alpha = if (progress <= 0f) upcomingAlpha else 1f
            }
            .drawWithContent {
                val progress = LyricsClock.computeContinuousWordProgress(displayedTimeMsProvider(), cluster)
                drawContent()
                if (progress > 0f && progress < 1f) {
                    val stops = LyricsClock.computeFeatheredStops(progress, featherWidth = featherWidth)
                    val featherEnd = stops.featherEnd.coerceAtLeast(0.02f)
                    val sweepBrush = if (stops.solidEnd <= 0.005f) {
                        val rawT = (progress / featherWidth).coerceIn(0f, 1f)
                        val smoothT = rawT * rawT * (3f - 2f * rawT)
                        val leadAlpha = upcomingAlpha + (1f - upcomingAlpha) * smoothT
                        Brush.horizontalGradient(
                            0f to Color.White.copy(alpha = leadAlpha),
                            featherEnd to upcomingWhite,
                            1f to upcomingWhite,
                        )
                    } else {
                        Brush.horizontalGradient(
                            0f to activeWhite,
                            stops.solidEnd to activeWhite,
                            featherEnd to upcomingWhite,
                            1f to upcomingWhite,
                        )
                    }
                    drawRect(
                        brush = sweepBrush,
                        blendMode = BlendMode.SrcIn,
                    )
                }
            },
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalCupertinoApi::class)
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
    dockVisible: Boolean = true,
    reduceMotion: Boolean = false,
    onReorderUpcoming: ((List<AppleTrack>) -> Unit)? = null,
    onMoveUpcomingItem: ((Int, Int) -> Unit)? = null,
    bottomContentPadding: Dp = if (dockVisible) 276.dp else 48.dp,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    // Apple Music Android (1000146867.mp4): active Queue mode pills use neutral translucent white,
    // never a static cobalt accent tint.
    val activePillTint = ApplePalette.ActiveModePillBg
    val upcomingQueue = remember(queue, currentTrack.id) {
        queue.filterNot { it.id == currentTrack.id }.distinctBy { it.id }
    }
    val upcomingIds = remember(upcomingQueue) { upcomingQueue.map { it.id } }
    var localUpcomingOrder by remember { mutableStateOf(upcomingQueue) }
    val hapticFeedback = LocalHapticFeedback.current
    val reorderableLazyListState = rememberReorderableLazyListState(
        lazyListState = listState,
        scrollThresholdPadding = PaddingValues(bottom = if (dockVisible) 256.dp else 0.dp),
    ) { from, to ->
        val fromIndex = localUpcomingOrder.indexOfFirst { it.id == from.key }
        val toIndex = localUpcomingOrder.indexOfFirst { it.id == to.key }
        if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            val updated = localUpcomingOrder.toMutableList().apply {
                add(toIndex, removeAt(fromIndex))
            }
            localUpcomingOrder = updated
            onReorderUpcoming?.invoke(updated)
            onMoveUpcomingItem?.invoke(fromIndex, toIndex)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(currentTrack.id, upcomingIds, reorderableLazyListState.isAnyItemDragging) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localUpcomingOrder = upcomingQueue
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(AppleRuler.UpNextPillGap)
        ) {
            QueueModePill(
                icon = CupertinoIcons.Outlined.Shuffle,
                contentDescription = "Shuffle",
                active = shuffleEnabled,
                activeTint = activePillTint,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = CupertinoIcons.Outlined.Repeat,
                contentDescription = if (repeatMode == AppleRepeatMode.ONE) "Repeat One" else "Repeat",
                active = repeatMode != AppleRepeatMode.OFF,
                activeTint = activePillTint,
                badgeText = if (repeatMode == AppleRepeatMode.ONE) "1" else null,
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = CupertinoIcons.Outlined.Infinity,
                contentDescription = "Autoplay",
                active = autoplayEnabled,
                activeTint = activePillTint,
                onClick = onToggleAutoplay,
                modifier = Modifier.weight(1f)
            )
        }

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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Continue Playing",
                color = ApplePalette.VibrancyPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (currentTrack.primaryArtist.isNotBlank()) {
                Text(
                    text = "From ${currentTrack.primaryArtist}",
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        val swipeCoroutineScope = rememberCoroutineScope()
        val sharedOpenSwipeBoxState = remember {
            mutableStateOf<AnchoredDraggableState<SwipeBoxStates>?>(null)
        }
        val queueClearanceDpState = animateDpAsState(
            targetValue = if (dockVisible) 256.dp else 8.dp,
            animationSpec = AppleMotion.springSpec<Dp>(dampingRatio = 1.0f, responseSec = 0.30f),
            label = "queue_bottom_fade_clearance",
        )
        CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
            CompositionLocalProvider(LocalContainerColor provides Color.Transparent) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithCache {
                            val h = size.height.coerceAtLeast(1f)
                            val clearancePx = queueClearanceDpState.value.toPx()
                            val featherPx = 72.dp.toPx()
                            val fadeEndStop = ((h - clearancePx) / h).coerceIn(0.15f, 0.99f)
                            val fadeStartStop = ((h - clearancePx - featherPx) / h)
                                .coerceIn(0.05f, (fadeEndStop - 0.02f).coerceAtLeast(0.05f))
                            val queueFadeBrush = Brush.verticalGradient(
                                0.0f to Color.Black,
                                fadeStartStop to Color.Black,
                                fadeEndStop to Color.Transparent,
                                1.0f to Color.Transparent,
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(brush = queueFadeBrush, blendMode = BlendMode.DstIn)
                            }
                        },
                    contentPadding = PaddingValues(bottom = bottomContentPadding)
                ) {
                    itemsIndexed(
                        items = localUpcomingOrder,
                        key = { _, t -> t.id },
                        contentType = { _, _ -> "queue_track_row" },
                    ) { _, track ->
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = track.id,
                        ) { isDragging ->
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging && !reduceMotion) 1.015f else 1f,
                                animationSpec = if (reduceMotion) {
                                    spring(dampingRatio = 1.0f, stiffness = 10_000f)
                                } else {
                                    AppleMotion.springSpec<Float>(
                                        dampingRatio = 0.90f,
                                        responseSec = 0.22f
                                    )
                                },
                                label = "queue_drag_scale",
                            )
                            val swipeState = rememberCupertinoSwipeBoxState(
                                key = track.id,
                                scrollableState = listState,
                                openSwipeBoxState = sharedOpenSwipeBoxState,
                            )
                            DisposableEffect(swipeState) {
                                onDispose {
                                    if (sharedOpenSwipeBoxState.value === swipeState) {
                                        sharedOpenSwipeBoxState.value = null
                                    }
                                }
                            }
                            CupertinoSwipeBox(
                                state = swipeState,
                                height = AppleRuler.QueueRowPitch,
                                startToEndFullSwipeEnabled = false,
                                endToStartFullSwipeEnabled = false,
                                actionItemBuilder = {
                                    start(key = "play_${track.id}") {
                                        CupertinoSwipeBoxItem(
                                            color = ApplePalette.BrandRed,
                                            icon = CupertinoIcons.Filled.Play,
                                            label = "Play",
                                            onClick = {
                                                if (sharedOpenSwipeBoxState.value === swipeState) {
                                                    sharedOpenSwipeBoxState.value = null
                                                }
                                                onSelectTrack(track)
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AppleRuler.QueueRowPitch)
                                    .graphicsLayer {
                                        scaleY = dragScale
                                    }
                                    .then(
                                        if (isDragging) {
                                            Modifier
                                                .padding(horizontal = 6.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(ApplePalette.VibrancyFill)
                                        } else {
                                            Modifier
                                        }
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable {
                                            val open = sharedOpenSwipeBoxState.value
                                            if (open != null && open.currentValue != SwipeBoxStates.Resting) {
                                                swipeCoroutineScope.launch {
                                                    open.animateTo(SwipeBoxStates.Resting)
                                                }
                                            } else {
                                                onSelectTrack(track)
                                            }
                                        }
                                        .padding(
                                            start = (AppleRuler.PlayerGutter - 18.dp).coerceAtLeast(0.dp),
                                            end = (AppleRuler.PlayerGutter - 13.dp).coerceAtLeast(0.dp),
                                        ),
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
                                    Spacer(Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {},
                                            )
                                            .draggableHandle(
                                                onDragStarted = {
                                                    val open = sharedOpenSwipeBoxState.value
                                                    if (open != null && open.currentValue != SwipeBoxStates.Resting) {
                                                        sharedOpenSwipeBoxState.value = null
                                                        swipeCoroutineScope.launch {
                                                            open.animateTo(SwipeBoxStates.Resting)
                                                        }
                                                    }
                                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            repeat(3) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(18.dp)
                                                        .height(1.8.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Color.White.copy(
                                                                alpha = if (isDragging) 0.72f else 0.32f
                                                            )
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
    badgeText: String? = null,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeTint else ApplePalette.VibrancyFill,
        label = "queue_pill_bg"
    )
    val ink = if (active) ApplePalette.ActiveModePillInk else ApplePalette.VibrancyPrimary
    Box(
        modifier = modifier
            .height(AppleRuler.UpNextPillHeight)
            .clip(CircleShape)
            .background(bg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = ink,
                modifier = Modifier.size(21.dp)
            )
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    color = ink,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp),
                )
            }
        }
    }
}


@Composable
private fun AppleLyricsIntroDots(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "apple_lyrics_intro_dots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 3) {
            val dotAlpha by transition.animateFloat(
                initialValue = 0.30f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 650, delayMillis = i * 180, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "lyrics_intro_dot_$i",
            )
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .graphicsLayer { alpha = if (reduceMotion) 0.65f else dotAlpha }
                    .clip(CircleShape)
                    .background(ApplePalette.VibrancyPrimary)
            )
        }
    }
}
