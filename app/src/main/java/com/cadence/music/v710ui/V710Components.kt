package com.cadence.music.v710ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleTrack
import kotlin.math.PI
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
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(cornerRadius)
    val context = LocalContext.current
    val model: Any? = when {
        !artUrl.isNullOrBlank() -> ImageRequest.Builder(context)
            .data(artUrl)
            .crossfade(true)
            .build()
        artRes != null && artRes != 0 -> artRes
        else -> null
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
            .background(placeholderBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.28f),
            modifier = Modifier.size(22.dp),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 3-bar dancing equalizer matching dancing_progress_bar_size (16dp) & space_width (1dp).
 */
@Composable
fun V710DancingBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val heights = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "v710_eq")
        val b1 by transition.animateFloat(
            initialValue = 0.22f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq1",
        )
        val b2 by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq2",
        )
        val b3 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(tween(370, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq3",
        )
        floatArrayOf(b1, b2, b3)
    } else {
        floatArrayOf(0.28f, 0.42f, 0.24f)
    }

    Canvas(modifier = modifier.size(V710Dimens.DancingBarSize)) {
        val gapPx = V710Dimens.DancingBarGap.toPx().coerceAtLeast(2f)
        val barWidth = ((size.width - gapPx * 2f) / 3f).coerceAtLeast(2f)
        for (i in 0..2) {
            val h = size.height * heights[i]
            drawRoundRect(
                color = tint,
                topLeft = Offset(i * (barWidth + gapPx), size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/**
 * Spec-pure Track Row: 55dp height (listview_item_track_height), 48dp artwork (small_list_image_height),
 * 0.5dp inset hairline divider (horizontal_divider_thickness).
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
    showDivider: Boolean = true,
    artworkSize: Dp = V710Dimens.SmallListArtSize,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(V710Dimens.TrackRowHeight)
                .clickable(onClick = onClick)
                .padding(horizontal = V710Dimens.DefaultPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = V710Typography.RowTitle,
                    color = if (isCurrent) colors.accentRed else colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = track.artist,
                    style = V710Typography.RowSubtitle,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Favorite",
                    tint = colors.accentRed,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(16.dp),
                )
            }
            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More options",
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = V710Dimens.DefaultPadding + artworkSize + 12.dp),
                thickness = V710Dimens.HairlineDivider,
                color = colors.separator.copy(alpha = 0.65f),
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
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = collection.title,
            style = V710Typography.CardTitle,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (collection.subtitle.isNotBlank()) {
            Text(
                text = collection.subtitle,
                style = V710Typography.CardSubtitle,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Minimal v7.1.0 Scrubber:
 * - Rest height: 7dp (minimal_seekbar_height), radius 3.5dp (minimal_seekbar_corner_radius)
 * - Pressed/dragging height: 10dp with CLOCK_TICK haptic feedback
 * - Timestamps below at 10dp vertical margin (minimal_seekbar_time_margin_vertical) with tabular numerals
 */
@Composable
fun V710MinimalScrubber(
    positionMs: Long,
    durationMs: Long,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.24f),
) {
    val view = LocalView.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticBucket by remember { mutableStateOf(-1) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val displayedPosMs = (displayFraction * safeDuration).toLong()
    val remainingMs = (safeDuration - displayedPosMs).coerceAtLeast(0L)

    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 10.dp else V710Dimens.MinimalSeekbarHeight,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "scrubber_height",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val f = (offset.x / widthPx).coerceIn(0f, 1f)
                        V710Haptics.scrubTick(view)
                        onSeekFraction(f)
                    }
                }
                .pointerInput(safeDuration) {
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
                val radius = V710Dimens.MinimalSeekbarRadius.toPx().coerceAtMost(size.height / 2f)
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(radius, radius),
                )
                val fillW = (size.width * displayFraction).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        }
        Spacer(Modifier.height(V710Dimens.MinimalSeekbarTimeMarginVertical))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatV710Time(displayedPosMs),
                style = V710Typography.Timestamp,
                color = Color.White.copy(alpha = 0.62f),
            )
            Text(
                text = "-${formatV710Time(remainingMs)}",
                style = V710Typography.Timestamp,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
    }
}

fun formatV710Time(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(java.util.Locale.ROOT, mins, secs)
}

/**
 * Deferred-read scrubber wrapper so playback ticks never trigger full Now Playing recompositions.
 */
@Composable
fun V710MinimalScrubberDeferred(
    positionMsProvider: () -> Long,
    durationMsProvider: () -> Long,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.24f),
) {
    V710MinimalScrubber(
        positionMs = positionMsProvider(),
        durationMs = durationMsProvider(),
        onSeekFraction = onSeekFraction,
        modifier = modifier,
        activeColor = activeColor,
        trackColor = trackColor,
    )
}


/**
 * Pure Compose 3-lobe non-harmonic ambient mesh backdrop:
 * - 1000ms palette crossfade with (0, 0, 0.30, 1) easing
 * - 120s / 90s / 70s orbital periods
 * - 2.1x slower breathing when paused (never hard-freezes)
 * - Zero AGSL / zero native code
 */
@Composable
fun V710AmbientMeshBackdrop(
    primaryColor: Color,
    secondaryColor: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val animPrimary by animateColorAsState(
        targetValue = primaryColor,
        animationSpec = tween(V710Motion.PaletteCrossfadeMs, easing = V710Motion.PaletteCrossfadeEasing),
        label = "mesh_primary",
    )
    val animSecondary by animateColorAsState(
        targetValue = secondaryColor,
        animationSpec = tween(V710Motion.PaletteCrossfadeMs, easing = V710Motion.PaletteCrossfadeEasing),
        label = "mesh_secondary",
    )
    var phaseSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
                    val speed = if (isPlaying) 1f else (1f / V710Motion.MeshPausedSlowdown)
                    phaseSec += dt * speed
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(V710Colors.Dark.playerBackdropBase)
        val w = size.width
        val h = size.height
        val twoPi = (2.0 * PI).toFloat()

        val a1 = (phaseSec / V710Motion.MeshCyclePrimarySec) * twoPi
        val a2 = (phaseSec / V710Motion.MeshCycleSecondarySec) * twoPi
        val a3 = (phaseSec / V710Motion.MeshCycleTertiarySec) * twoPi

        val c1 = Offset(w * (0.30f + 0.24f * cos(a1)), h * (0.28f + 0.18f * sin(a1)))
        val c2 = Offset(w * (0.72f + 0.22f * cos(a2 + 1.8f)), h * (0.64f + 0.20f * sin(a2 + 1.8f)))
        val c3 = Offset(w * (0.48f + 0.26f * cos(a3 + 3.6f)), h * (0.82f + 0.14f * sin(a3 + 3.6f)))

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animPrimary.copy(alpha = 0.72f), Color.Transparent),
                center = c1,
                radius = w * 0.92f,
            ),
            radius = w * 0.92f,
            center = c1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animSecondary.copy(alpha = 0.58f), Color.Transparent),
                center = c2,
                radius = w * 0.88f,
            ),
            radius = w * 0.88f,
            center = c2,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animPrimary.copy(alpha = 0.36f), Color.Transparent),
                center = c3,
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = c3,
        )
        // v7.1.0 dark scrim (lyrics_bg_layer_black_scrim_dark = 0x80000000, softened for artwork clarity)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.26f),
                    Color.Black.copy(alpha = 0.44f),
                    Color.Black.copy(alpha = 0.68f),
                ),
            ),
        )
    }
}
