package com.cadence.music.v710ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Compose replica of Apple Music v7.1.0 FullWidthAlphaGradientFlexboxLayout
 * using CompositingStrategy.Offscreen + BlendMode.DstIn (zero AGSL / zero shaders).
 */
fun Modifier.v710VerticalFadeMask(
    topFeather: Dp = V710Dimens.LyricsFeatherHeight,
    bottomFeather: Dp = V710Dimens.LyricsFeatherHeight,
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val topPx = topFeather.toPx().coerceAtMost(size.height * 0.25f)
        val bottomPx = bottomFeather.toPx().coerceAtMost(size.height * 0.25f)
        if (topPx > 0f && size.height > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx,
                ),
                size = Size(size.width, topPx),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottomPx > 0f && size.height > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = size.height - bottomPx,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - bottomPx),
                size = Size(size.width, bottomPx),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * Apple Music style marquee text with feathered right/left edges (zero shaders).
 */
@Composable
fun V710FadingMarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var isOverflowing by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            isOverflowing = result.hasVisualOverflow
        },
        modifier = modifier
            .then(
                if (isOverflowing) {
                    Modifier
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val edgePx = 14.dp.toPx().coerceAtMost(size.width * 0.14f)
                            if (edgePx > 0f && size.width > edgePx * 2f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Black, Color.Transparent),
                                        startX = size.width - edgePx,
                                        endX = size.width,
                                    ),
                                    topLeft = Offset(size.width - edgePx, 0f),
                                    size = Size(edgePx, size.height),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 2200,
                            velocity = 34.dp,
                        )
                } else {
                    Modifier
                },
            ),
    )
}

/**
 * Downsampled artwork composable with Coil `.size()` cap (cuts GPU image surface memory ~50%)
 * and optional hairline stroke so dark album covers stay crisp on `#000000`.
 */
@Composable
fun V710Artwork(
    artUrl: String?,
    artRes: Int? = null,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = V710Dimens.RadiusM,
    placeholderBg: Color = Color(0xFF2C2C2E),
    shadowElevation: Dp = 0.dp,
    circle: Boolean = false,
    strokeColor: Color? = Color.White.copy(alpha = 0.08f),
    decodeSizePx: Int = 384,
    colorFilter: ColorFilter? = null,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(cornerRadius)
    val context = LocalContext.current
    val model: Any? = remember(artUrl, artRes, decodeSizePx) {
        when {
            !artUrl.isNullOrBlank() -> ImageRequest.Builder(context)
                .data(artUrl)
                .size(decodeSizePx)
                .crossfade(true)
                .build()
            artRes != null && artRes != 0 -> artRes
            else -> null
        }
    }

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.48f),
                        spotColor = Color.Black.copy(alpha = 0.56f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(placeholderBg)
            .then(
                if (strokeColor != null) {
                    Modifier.border(V710Dimens.MaterialStroke, strokeColor, shape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.24f),
            modifier = Modifier.size(20.dp),
        )
        if (model != null) {
            val fallbackPainter = if (artRes != null && artRes != 0) painterResource(artRes) else null
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                error = fallbackPainter,
                fallback = fallbackPainter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 3-bar dancing equalizer matching dancing_progress_bar_size (16dp) & space_width (1dp).
 * Reads animation State inside Canvas draw phase (zero composition-phase recomposition).
 */
@Composable
fun V710DancingBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    if (!isPlaying) {
        Canvas(modifier = modifier.size(V710Dimens.DancingBarSize)) {
            val gapPx = V710Dimens.DancingBarGap.toPx().coerceAtLeast(2f)
            val barWidth = ((size.width - gapPx * 2f) / 3f).coerceAtLeast(2f)
            val rest = floatArrayOf(0.28f, 0.44f, 0.24f)
            for (i in 0..2) {
                val h = size.height * rest[i]
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(i * (barWidth + gapPx), size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "v710_eq")
    val b1 = transition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1",
    )
    val b2 = transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2",
    )
    val b3 = transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(370, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3",
    )

    Canvas(modifier = modifier.size(V710Dimens.DancingBarSize)) {
        val gapPx = V710Dimens.DancingBarGap.toPx().coerceAtLeast(2f)
        val barWidth = ((size.width - gapPx * 2f) / 3f).coerceAtLeast(2f)
        val h0 = size.height * b1.value
        val h1 = size.height * b2.value
        val h2 = size.height * b3.value
        val cr = CornerRadius(barWidth / 2f, barWidth / 2f)
        drawRoundRect(color = tint, topLeft = Offset(0f, size.height - h0), size = Size(barWidth, h0), cornerRadius = cr)
        drawRoundRect(color = tint, topLeft = Offset(barWidth + gapPx, size.height - h1), size = Size(barWidth, h1), cornerRadius = cr)
        drawRoundRect(color = tint, topLeft = Offset((barWidth + gapPx) * 2f, size.height - h2), size = Size(barWidth, h2), cornerRadius = cr)
    }
}

/**
 * Compact Apple Music explicit badge (`E`) using `V710Dimens.RadiusXs` (3dp).
 */
@Composable
fun V710ExplicitBadge(
    colors: V710ColorScheme,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(14.dp)
            .clip(RoundedCornerShape(V710Dimens.RadiusXs))
            .background(colors.labelTertiary.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "E",
            fontFamily = V710Fonts.InterBold,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            color = colors.background,
        )
    }
}

/**
 * Spec-pure Track Row with:
 * - 55dp height (`TrackRowHeight`), 48dp artwork (`SmallListArtSize`) OR tabular album track number
 * - Popular star dot, Explicit badge, duration label, Apple SF-style `MoreVert` button
 * - Optional horizontal swipe action tray (`swipePlayNext`, `swipePlayLast`, `swipeDownload`, `swipeDelete`, `swipeNeutral`)
 */
@Composable
fun V710TrackRow(
    track: AppleTrack,
    colors: V710ColorScheme,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    onSwipePlayNext: (() -> Unit)? = null,
    onSwipeDownload: (() -> Unit)? = null,
    onSwipeDelete: (() -> Unit)? = null,
    trackNumber: Int? = null,
    isPopular: Boolean = false,
    showDuration: Boolean = false,
    showDivider: Boolean = true,
    artworkSize: Dp = V710Dimens.SmallListArtSize,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember { Animatable(0f) }
    var isDraggingSwipe by remember { mutableStateOf(false) }
    var liveSwipeX by remember { mutableFloatStateOf(0f) }
    val hasSwipe = onSwipePlayNext != null || onSwipeDownload != null || onSwipeDelete != null
    val isExplicit = remember(track.badgeLabel, track.title) {
        track.badgeLabel.contains("Explicit", ignoreCase = true)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(V710Dimens.TrackRowHeight)
                .background(colors.background),
        ) {
            // Swipe Reveal Tray (wires swipePlayNext, swipePlayLast, swipeDownload, swipeDelete, swipeNeutral)
            if (hasSwipe) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.swipeNeutral),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSwipePlayNext != null) {
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .fillMaxHeight()
                                .background(colors.swipePlayNext),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueuePlayNext,
                                contentDescription = "Play Next",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .fillMaxHeight()
                                .background(colors.swipePlayLast),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (onSwipeDownload != null) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .background(colors.swipeDownload),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (onSwipeDelete != null) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .fillMaxHeight()
                                .background(colors.swipeDelete),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = if (isDraggingSwipe) liveSwipeX else swipeOffset.value }
                    .background(colors.background)
                    .then(
                        if (hasSwipe) {
                            Modifier.pointerInput(track.id) {
                                var dragAccum = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        dragAccum = swipeOffset.value
                                        liveSwipeX = dragAccum
                                        isDraggingSwipe = true
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        // SwipeToRevealConfig (mvk.smali): 30 deg angle lock (tan(30 deg) ~= 0.577)
                                        val dy = abs(change.position.y - change.previousPosition.y)
                                        val dx = abs(dragAmount)
                                        if (dx > 2f && dy <= dx * 0.577f) {
                                            change.consume()
                                            dragAccum = (dragAccum + dragAmount).coerceIn(-160f, 160f)
                                            liveSwipeX = dragAccum
                                        }
                                    },
                                    onDragEnd = {
                                        val finalX = dragAccum
                                        // SwipeToRevealConfig: positionalThresholdRatio = 0.5f of 160f reveal width (80f)
                                        val commitThreshold = 160f * 0.5f
                                        when {
                                            finalX > commitThreshold && onSwipePlayNext != null -> {
                                                V710Haptics.confirm(view)
                                                onSwipePlayNext()
                                            }
                                            finalX < -commitThreshold && onSwipeDelete != null -> {
                                                V710Haptics.confirm(view)
                                                onSwipeDelete()
                                            }
                                            finalX < -commitThreshold && onSwipeDownload != null -> {
                                                V710Haptics.confirm(view)
                                                onSwipeDownload()
                                            }
                                        }
                                        scope.launch {
                                            swipeOffset.snapTo(finalX)
                                            isDraggingSwipe = false
                                            swipeOffset.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        val finalX = dragAccum
                                        scope.launch {
                                            swipeOffset.snapTo(finalX)
                                            isDraggingSwipe = false
                                            swipeOffset.animateTo(0f)
                                        }
                                    },
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
                    .clickable(onClick = onClick)
                    .padding(horizontal = V710Dimens.DefaultPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trackNumber != null) {
                    // Album track row: popular dot + tabular track number (or dancing bars when active)
                    Box(
                        modifier = Modifier.width(30.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (isCurrent) {
                            V710DancingBars(isPlaying = isPlaying, tint = colors.accentRed)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isPopular) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(colors.labelTertiary),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = trackNumber.toString(),
                                    style = V710Typography.RowSubtitle.copy(fontFeatureSettings = "tnum"),
                                    color = colors.labelSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                } else {
                    Box(
                        modifier = Modifier.size(artworkSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        V710Artwork(
                            artUrl = track.artUrl,
                            artRes = track.artRes,
                            contentDescription = track.title,
                            cornerRadius = V710Dimens.RadiusS,
                            placeholderBg = colors.tertiaryBackground,
                            decodeSizePx = 192,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(V710Dimens.RadiusS))
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                V710DancingBars(
                                    isPlaying = isPlaying,
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.title,
                            style = V710Typography.RowTitle,
                            color = if (isCurrent) colors.accentRed else colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isExplicit) {
                            Spacer(Modifier.width(6.dp))
                            V710ExplicitBadge(colors = colors)
                        }
                    }
                    if (trackNumber == null || track.artist.isNotBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = track.artist,
                            style = V710Typography.RowSubtitle,
                            color = colors.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (showDuration && track.durationSec > 0) {
                    Text(
                        text = formatV710Time(track.durationSec * 1000L),
                        style = V710Typography.Timestamp,
                        color = colors.labelTertiary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }

                if (isFavorite) {
                    Icon(
                        imageVector = AppleVectorIcons.StarFilled,
                        contentDescription = "Favorite",
                        tint = colors.accentRed,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(14.dp),
                    )
                }
                if (onMoreClick != null) {
                    IconButton(
                        onClick = {
                            V710Haptics.scrubTick(view)
                            onMoreClick()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = AppleVectorIcons.MoreVert,
                            contentDescription = "More options",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        if (showDivider) {
            val insetStart = if (trackNumber != null) {
                V710Dimens.DefaultPadding + 36.dp
            } else {
                V710Dimens.DefaultPadding + artworkSize + 12.dp
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = insetStart),
                thickness = V710Dimens.HairlineDivider,
                color = colors.separator.copy(alpha = 0.58f),
            )
        }
    }
}

@Composable
fun V710CollectionCard(
    collection: AppleCollectionSummary,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 156.dp,
    cornerRadius: Dp = V710Dimens.RadiusL,
) {
    val isArtist = collection.type.equals("ARTIST", ignoreCase = true)
    Column(
        modifier = modifier
            .width(cardWidth)
            .clickable(onClick = onClick),
    ) {
        V710Artwork(
            artUrl = collection.artUrl,
            contentDescription = collection.title,
            cornerRadius = cornerRadius,
            circle = isArtist,
            placeholderBg = colors.tertiaryBackground,
            strokeColor = colors.materialStroke.copy(alpha = 0.45f),
            decodeSizePx = 384,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(6.dp))
        val cleanTitle = remember(collection.title) {
            v710SanitizeProviderLabel(collection.title, fallback = "Album")
        }
        val cleanSubtitle = remember(collection.subtitle) {
            v710SanitizeProviderLabel(collection.subtitle, fallback = "")
        }
        Text(
            text = cleanTitle,
            style = V710Typography.CardTitle,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (cleanSubtitle.isNotBlank()) {
            Text(
                text = cleanSubtitle,
                style = V710Typography.CardSubtitle,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Deferred-read minimal v7.1.0 Scrubber:
 * - Reads `positionMsProvider()` inside Canvas draw phase (zero per-tick recomposition)
 * - Updates timestamp labels only when the displayed whole second changes
 * - Optional `centerBadge` slot right between elapsed and remaining timestamps (for LosslessWave pill)
 */
@Composable
fun V710MinimalScrubberDeferred(
    positionMsProvider: () -> Long,
    durationMsProvider: () -> Long,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White.copy(alpha = 0.68f),
    trackColor: Color = Color.White.copy(alpha = 0.20f),
    centerBadge: (@Composable () -> Unit)? = null,
) {
    val view = LocalView.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.5.dp,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "scrubber_height",
    )
    val fillAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1.0f else 0.72f,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "scrubber_fill_alpha",
    )

    // Only recomposes timestamps once per second (or while dragging)
    val displayedSecPair by remember {
        derivedStateOf {
            val dur = durationMsProvider().coerceAtLeast(1L)
            val pos = if (isDragging) {
                (dragFraction * dur).toLong()
            } else {
                positionMsProvider().coerceIn(0L, dur)
            }
            val elapsedSec = pos / 1000L
            val remainSec = ((dur - pos).coerceAtLeast(0L)) / 1000L
            elapsedSec to remainSec
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = (offset.x / widthPx).coerceIn(0f, 1f)
                        V710Haptics.scrubTick(view)
                        onSeekFraction(f)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            lastHapticBucket = (dragFraction * 20).roundToInt()
                            V710Haptics.scrubTick(view)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            val bucket = (dragFraction * 20).roundToInt()
                            if (bucket != lastHapticBucket) {
                                lastHapticBucket = bucket
                                V710Haptics.scrubTick(view)
                            }
                        },
                        onDragEnd = {
                            onSeekFraction(dragFraction)
                            isDragging = false
                            V710Haptics.gestureEnd(view)
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight),
            ) {
                val dur = durationMsProvider().coerceAtLeast(1L).toFloat()
                val frac = if (isDragging) {
                    dragFraction
                } else {
                    (positionMsProvider().toFloat() / dur).coerceIn(0f, 1f)
                }
                val radius = V710Dimens.MinimalSeekbarRadius.toPx().coerceAtMost(size.height / 2f)
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(radius, radius),
                )
                val fillW = (size.width * frac).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = fillAlpha),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatV710Time(displayedSecPair.first * 1000L),
                style = V710Typography.Timestamp,
                color = Color.White.copy(alpha = 0.62f),
            )
            if (centerBadge != null) {
                centerBadge()
            }
            Text(
                text = "-${formatV710Time(displayedSecPair.second * 1000L)}",
                style = V710Typography.Timestamp,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

/**
 * Tactile Apple Music Volume Bar using `StandardSeekbarHeight` (3dp) & `StandardSeekbarRadius` (1.5dp),
 * wired directly to Android `AudioManager.STREAM_MUSIC`.
 */
@Composable
fun V710VolumeBar(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVol = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var volumeFraction by remember(audioManager) {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVol / 2)
        mutableFloatStateOf((current.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f))
    }
    var isDragging by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 7.dp else V710Dimens.StandardSeekbarHeight,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "volume_bar_height",
    )

    fun applyVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        volumeFraction = clamped
        val target = (clamped * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching {
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.VolumeDown,
            contentDescription = "Lower volume",
            tint = Color.White.copy(alpha = 0.56f),
            modifier = Modifier
                .size(18.dp)
                .clickable {
                    V710Haptics.scrubTick(view)
                    applyVolume(volumeFraction - 0.1f)
                },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        V710Haptics.scrubTick(view)
                        applyVolume(offset.x / widthPx)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            applyVolume(offset.x / widthPx)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            applyVolume(change.position.x / widthPx)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight),
            ) {
                val radius = if (isDragging) {
                    size.height / 2f
                } else {
                    V710Dimens.StandardSeekbarRadius.toPx().coerceAtMost(size.height / 2f)
                }
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    cornerRadius = CornerRadius(radius, radius),
                )
                val fillW = (size.width * volumeFraction).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f),
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = "Raise volume",
            tint = Color.White.copy(alpha = 0.56f),
            modifier = Modifier
                .size(18.dp)
                .clickable {
                    V710Haptics.scrubTick(view)
                    applyVolume(volumeFraction + 0.1f)
                },
        )
    }
}

fun formatV710Time(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(java.util.Locale.ROOT, mins, secs)
}

/**
 * Pure Compose 3-lobe luminous ambient mesh backdrop:
 * - 1000ms palette crossfade with (0, 0, 0.30, 1) easing
 * - 120s / 90s / 70s non-harmonic orbital periods
 * - Stops vsync loop completely when paused (`!isPlaying`) to eliminate idle frame churn & high input latency
 * - Reads `phaseSec` strictly in Canvas draw phase (zero composition churn)
 * - Uses `lyricsBgDefault`, `lyricsBlackScrim`, and `lyricsWhiteScrim` tokens for rich legibility
 */
@Composable
fun V710AmbientMeshBackdrop(
    primaryColor: Color,
    secondaryColor: Color,
    isPlaying: Boolean,
    isLyricsMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animPrimary = animateColorAsState(
        targetValue = primaryColor,
        animationSpec = tween(V710Motion.PaletteCrossfadeMs, easing = V710Motion.PaletteCrossfadeEasing),
        label = "mesh_primary",
    )
    val animSecondary = animateColorAsState(
        targetValue = secondaryColor,
        animationSpec = tween(V710Motion.PaletteCrossfadeMs, easing = V710Motion.PaletteCrossfadeEasing),
        label = "mesh_secondary",
    )
    val phaseSec = remember { mutableFloatStateOf(0f) }

    // Full vsync only while playing; when paused, step lazily every 600ms (zero 120fps idle churn)
    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            while (true) {
                kotlinx.coroutines.delay(600L)
                phaseSec.floatValue += 0.6f / V710Motion.MeshPausedSlowdown
            }
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    phaseSec.floatValue += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    val boostedPrimary = remember(animPrimary.value) { v710BoostBackdropColor(animPrimary.value) }
    val boostedSecondary = remember(animSecondary.value) { v710BoostBackdropColor(animSecondary.value) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val baseColor = if (isLyricsMode) V710Colors.Dark.lyricsBgDefault else V710Colors.Dark.playerBackdropBase
                val baseWash = Brush.verticalGradient(
                    colors = listOf(
                        boostedPrimary.copy(alpha = 0.58f),
                        boostedSecondary.copy(alpha = 0.46f),
                        baseColor,
                    ),
                )
                val r1 = w * 1.12f
                val r2 = w * 1.02f
                val r3 = w * 0.92f
                val b1 = Brush.radialGradient(
                    colors = listOf(boostedPrimary.copy(alpha = 0.92f), boostedPrimary.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r1,
                )
                val b2 = Brush.radialGradient(
                    colors = listOf(boostedSecondary.copy(alpha = 0.84f), boostedSecondary.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r2,
                )
                val b3 = Brush.radialGradient(
                    colors = listOf(boostedPrimary.copy(alpha = 0.62f), Color.Transparent),
                    center = Offset.Zero,
                    radius = r3,
                )
                // Adaptive contrast ceiling: keep white foreground >= 4.5:1 on bright/pastel covers
                val peakLum = maxOf(boostedPrimary.luminance(), boostedSecondary.luminance())
                val scrimAlpha = when {
                    peakLum > 0.52f -> if (isLyricsMode) 0.48f else 0.44f
                    peakLum > 0.36f -> if (isLyricsMode) 0.38f else 0.34f
                    else -> if (isLyricsMode) 0.32f else 0.26f
                }
                val legibilityScrim = Brush.verticalGradient(
                    colors = listOf(
                        V710Colors.Dark.lyricsWhiteScrim.copy(alpha = 0.10f),
                        Color.Transparent,
                        V710Colors.Dark.lyricsBlackScrim.copy(alpha = scrimAlpha),
                    ),
                )
                onDrawBehind {
                    drawRect(baseColor)
                    drawRect(baseWash)
                    val twoPi = (2.0 * PI).toFloat()
                    val p = phaseSec.floatValue
                    val a1 = (p / V710Motion.MeshCyclePrimarySec) * twoPi
                    val a2 = (p / V710Motion.MeshCycleSecondarySec) * twoPi
                    val a3 = (p / V710Motion.MeshCycleTertiarySec) * twoPi

                    translate(left = w * (0.28f + 0.24f * cos(a1)), top = h * (0.24f + 0.18f * sin(a1))) {
                        drawCircle(brush = b1, radius = r1, center = Offset.Zero)
                    }
                    translate(left = w * (0.74f + 0.22f * cos(a2 + 1.8f)), top = h * (0.60f + 0.20f * sin(a2 + 1.8f))) {
                        drawCircle(brush = b2, radius = r2, center = Offset.Zero)
                    }
                    translate(left = w * (0.46f + 0.26f * cos(a3 + 3.6f)), top = h * (0.84f + 0.14f * sin(a3 + 3.6f))) {
                        drawCircle(brush = b3, radius = r3, center = Offset.Zero)
                    }
                    drawRect(legibilityScrim)
                }
            },
    )
}

internal fun v710SanitizeProviderLabel(raw: String, fallback: String): String {
    val trimmed = raw.trim()
    if (trimmed.equals("YouTube Music", ignoreCase = true) || trimmed.equals("YT Music", ignoreCase = true)) {
        return fallback
    }
    val cleaned = trimmed
        .removeSuffix(" - YouTube Music")
        .removeSuffix(" • YouTube Music")
        .removeSuffix(" - YT Music")
        .removeSuffix(" • YT Music")
        .trim()
    return cleaned.ifBlank { fallback }
}

private fun v710BoostBackdropColor(color: Color): Color {
    // Pure Kotlin HSL 2.5x saturation boost (matching Apple Music LyricsBackgroundLayerView) + luminance floor/ceiling
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    var l = (max + min) / 2f
    var s = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta) % 6f
        max == g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    val hue = if (h < 0f) h + 360f else h
    s = (s * 2.5f).coerceIn(0.28f, 0.92f)
    l = l.coerceIn(0.26f, 0.56f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
