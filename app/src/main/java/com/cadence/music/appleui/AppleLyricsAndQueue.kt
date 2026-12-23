package com.cadence.music.appleui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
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
 * Shared compact top bar used identically in Lyrics (1000145671.png) and Up Next (1000145670.png):
 * 58dp rounded-square art, fading marquee Title/Artist, 28dp Star & More circles (no down-chevron).
 */
@Composable
fun CompactPlayerTopHeader(
    track: AppleTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenMore: () -> Unit,
    onTapArtwork: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.PlayerGutter, vertical = 8.dp),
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
                color = ApplePalette.VibrancySecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        PlayerActionCircle(
            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = "Favorite",
            tint = if (isFavorite) ApplePalette.VibrancyPrimary else ApplePalette.VibrancyPrimary,
            onClick = onToggleFavorite
        )
        Spacer(Modifier.width(AppleRuler.ActionCircleGap))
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(AppleRuler.ActionCircleSize)
            .clip(CircleShape)
            .background(ApplePalette.VibrancyFill)
            .clickable { onClick() },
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

/**
 * 1:1 Lyrics screen matching 1000145671.png & vid3 #5-#9:
 * 32sp Bold word-by-word glow, tap-to-seek translucent highlight pill,
 * vertical alpha edge masks, and right-edge floating Sing vocal slider pill.
 */
@Composable
fun AppleLyricsBody(
    track: AppleTrack,
    currentTimeSec: Float,
    vocalLevel: Float,
    onVocalLevelChange: (Float) -> Unit,
    onSeekToSec: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var tappedIndex by remember { mutableIntStateOf(-1) }
    var singExpanded by remember { mutableStateOf(false) }

    val activeLineIndex = remember(track.id, currentTimeSec) {
        val idx = track.lyrics.indexOfLast { currentTimeSec >= it.timeSec }
        idx.coerceAtLeast(0)
    }

    LaunchedEffect(activeLineIndex) {
        if (track.lyrics.isNotEmpty()) {
            listState.animateScrollToItem(activeLineIndex.coerceAtLeast(0))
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
                top = 20.dp,
                bottom = 84.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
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
            itemsIndexed(track.lyrics) { index, line ->
                val isActive = index == activeLineIndex
                val isPast = index < activeLineIndex
                val nextStart = track.lyrics.getOrNull(index + 1)?.timeSec?.toFloat()
                    ?: (line.timeSec + 12f)
                val lineProgress = if (isActive) {
                    ((currentTimeSec - line.timeSec) / (nextStart - line.timeSec).coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
                } else if (isPast) 1f else 0f

                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.0f else 0.96f,
                    animationSpec = AppleMotion.springSpec(1.0f, 0.30f),
                    label = "lyric_scale"
                )
                val highlightBg by animateColorAsState(
                    targetValue = if (tappedIndex == index) Color(0x26FFFFFF) else Color.Transparent,
                    label = "lyric_tap_pill"
                )

                val annotated = buildAnnotatedString {
                    val wordCount = line.words.size.coerceAtLeast(1)
                    line.words.forEachIndexed { wIdx, word ->
                        val wordThreshold = wIdx.toFloat() / wordCount
                        val wordColor = when {
                            isActive && lineProgress >= wordThreshold -> ApplePalette.VibrancyPrimary
                            isActive -> ApplePalette.VibrancyTertiary
                            isPast -> ApplePalette.VibrancyFaint
                            else -> ApplePalette.VibrancyMuted
                        }
                        withStyle(SpanStyle(color = wordColor)) {
                            append(word)
                            if (wIdx < line.words.lastIndex) append(" ")
                        }
                    }
                }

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
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                ) {
                    Text(
                        text = annotated,
                        fontSize = AppleRuler.LyricFontSize,
                        lineHeight = AppleRuler.LyricLineHeight,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.64).sp
                    )
                }
            }
        }

        // Floating right-edge Apple Music Sing vocal-slider pill (vid3 #7-#8)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .width(AppleRuler.SingPillWidth)
                .clip(RoundedCornerShape(21.dp))
                .background(Color(0x991C1C1E))
                .border(0.75.dp, Color(0x26FFFFFF), RoundedCornerShape(21.dp))
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (singExpanded) Color(0xE6FFFFFF) else Color.Transparent)
                    .clickable { singExpanded = !singExpanded },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (vocalLevel > 0.05f) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    contentDescription = "Apple Music Sing",
                    tint = if (singExpanded) Color(0xFF1C1C1E) else ApplePalette.VibrancyPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (singExpanded) {
                // Interactive vertical vocal level track
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(108.dp)
                        .pointerInput(vocalLevel) {
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                val next = (vocalLevel - dragAmount / size.height.toFloat()).coerceIn(0f, 1f)
                                onVocalLevelChange(next)
                            }
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Color(0x38FFFFFF))
                    )
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxHeight(vocalLevel.coerceIn(0.08f, 1f))
                            .clip(CircleShape)
                            .background(ApplePalette.VibrancyPrimary)
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = "Pronunciation",
                tint = ApplePalette.VibrancySecondary,
                modifier = Modifier.size(17.dp)
            )
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Vocal mix",
                tint = ApplePalette.VibrancySecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * 1:1 Up Next / Queue body matching 1000145670.png:
 * 3 equal-width 38dp capsule pills (Shuffle, Repeat, Autoplay), History / Clear,
 * Continue Playing ("Autoplaying similar music"), and 48dp artwork rows on 60dp pitch.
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
        // 3 equal-width capsule pills (38dp height, 12dp gap, 32dp outer gutters)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter, vertical = 12.dp),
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

        // History / Clear row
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
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Clear",
                color = ApplePalette.VibrancySecondary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { onClearHistory() }
            )
        }

        // Continue Playing header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppleRuler.PlayerGutter)
                .padding(top = 6.dp, bottom = 10.dp)
        ) {
            Text(
                text = "Continue Playing",
                color = ApplePalette.VibrancyPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (autoplayEnabled) "Autoplaying similar music" else "Playing from your queue",
                color = ApplePalette.VibrancySecondary,
                fontSize = 14.sp
            )
        }

        // Queue list with 48dp artwork on 60dp pitch and bottom fade mask
        LazyColumn(
            contentPadding = PaddingValues(bottom = 28.dp),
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
                }
        ) {
            itemsIndexed(queue, key = { _, item -> item.id }) { idx, track ->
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
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Reorder",
                        tint = ApplePalette.VibrancyMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (idx < queue.lastIndex) {
                    HorizontalDivider(
                        color = Color(0x14FFFFFF),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = AppleRuler.PlayerGutter + AppleRuler.QueueArtSize + 14.dp, end = AppleRuler.PlayerGutter)
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueModePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    val fg by animateColorAsState(
        targetValue = if (active) Color(0xFF2B1B14) else ApplePalette.VibrancyPrimary,
        label = "queue_pill_fg"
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
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
    }
}
