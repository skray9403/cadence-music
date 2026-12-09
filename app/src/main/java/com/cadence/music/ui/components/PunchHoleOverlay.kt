package com.cadence.music.ui.components

import android.graphics.Rect
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PunchHoleMode
import com.cadence.music.model.Track
import com.cadence.music.ui.theme.LocalCadenceMotion

@Composable
fun PunchHoleOverlay(
    mode: PunchHoleMode,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    lyricLine: String,
    onTogglePlayPause: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (mode == PunchHoleMode.BARE || track == null) return

    val view = LocalView.current
    val density = LocalDensity.current
    val motion = LocalCadenceMotion.current

    val cutoutRect: Rect? = remember(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cutout = view.rootWindowInsets?.displayCutout
            val topRect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cutout?.boundingRectTop
            } else {
                cutout?.boundingRects?.firstOrNull { it.top == 0 }
            }
            topRect?.takeIf { !it.isEmpty && it.width() < 260 }
        } else {
            null
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary

    Box(modifier = modifier.fillMaxSize()) {
        when (mode) {
            PunchHoleMode.HALO_RING -> {
                if (cutoutRect != null) {
                    val diameterPx = maxOf(cutoutRect.width(), cutoutRect.height()) + with(density) { 10.dp.roundToPx() }
                    val centerX = cutoutRect.centerX()
                    val centerY = cutoutRect.centerY()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(centerX - diameterPx / 2, centerY - diameterPx / 2) }
                            .size(with(density) { diameterPx.toDp() })
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onTogglePlayPause)
                            .semantics { contentDescription = "Punch-hole playback ring" }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 2.5.dp.toPx()
                            drawArc(
                                color = primaryColor.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(strokePx, strokePx),
                                size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                                style = Stroke(width = strokePx)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                useCenter = false,
                                topLeft = Offset(strokePx, strokePx),
                                size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }
                } else {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 4.dp)
                            .width(108.dp)
                            .height(3.dp)
                            .clickable(onClick = onTogglePlayPause)
                    ) {
                        drawLine(
                            color = primaryColor.copy(alpha = 0.24f),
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
            }

            PunchHoleMode.ACOUSTIC_PILL -> {
                val topOffsetDp = if (cutoutRect != null) {
                    with(density) { (cutoutRect.top + 2).coerceAtLeast(4).toDp() }
                } else {
                    8.dp
                }
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(motion.fastEffects()),
                    exit = fadeOut(motion.fastEffects()),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topOffsetDp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.Black)
                            .clickable(role = Role.Button, onClick = onTogglePlayPause)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArtworkThumb(
                            artUri = track.artUri,
                            paletteKey = track.paletteKey,
                            shape = CircleShape,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(22.dp))
                        MiniEqualizerBars(
                            isPlaying = isPlaying && !motion.reducedMotion,
                            color = primaryColor
                        )
                    }
                }
            }

            PunchHoleMode.LYRIC_TICKER -> {
                val topOffsetDp = if (cutoutRect != null) {
                    with(density) { (cutoutRect.top + 2).coerceAtLeast(4).toDp() }
                } else {
                    8.dp
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topOffsetDp)
                        .height(26.dp)
                        .widthIn(min = 148.dp, max = 250.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.Black)
                        .clickable(role = Role.Button, onClick = onOpenNowPlaying)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isPlaying) primaryColor else Color.Gray)
                    )
                    Text(
                        text = lyricLine.ifBlank { track.codecLabel },
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            PunchHoleMode.BARE -> Unit
        }
    }
}

@Composable
private fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color
) {
    val infinite = rememberInfiniteTransition(label = "eqBars")
    val bar1 by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )

    Canvas(modifier = Modifier.size(width = 14.dp, height = 12.dp)) {
        val heights = if (isPlaying) listOf(bar1, bar2, bar3) else listOf(0.35f, 0.35f, 0.35f)
        val barWidth = 2.5.dp.toPx()
        val gap = (size.width - barWidth * 3) / 2f
        heights.forEachIndexed { idx, frac ->
            val h = (size.height * frac).coerceAtLeast(barWidth)
            val x = idx * (barWidth + gap) + barWidth / 2f
            drawLine(
                color = color,
                start = Offset(x, size.height),
                end = Offset(x, size.height - h),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
