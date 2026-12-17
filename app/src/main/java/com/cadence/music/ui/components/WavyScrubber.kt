package com.cadence.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.cadence.music.ui.theme.LocalCadenceMotion
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun WavyScrubber(
    progressProvider: () -> Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalCadenceMotion.current
    val primary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val wavePath = remember { Path() }

    val shouldAnimateWave = isPlaying && !motion.reducedMotion
    val phaseState = if (shouldAnimateWave) {
        val infiniteTransition = rememberInfiniteTransition(label = "wavePhase")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        )
    } else {
        null
    }
    val amplitudeState = animateFloatAsState(
        targetValue = if (shouldAnimateWave) 1f else 0f,
        animationSpec = motion.defaultSpatial(),
        label = "waveAmp"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = "Playback position"
                progressBarRangeInfo = ProgressBarRangeInfo(progressProvider().coerceIn(0f, 1f), 0f..1f)
                setProgress { target ->
                    onSeek(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
    ) {
        val midY = size.height / 2f
        val progress = progressProvider().coerceIn(0f, 1f)
        val activeX = (progress * size.width).coerceAtLeast(0f)
        val strokePx = 4.5.dp.toPx()

        drawLine(
            color = trackBg,
            start = Offset(activeX, midY),
            end = Offset(size.width, midY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        wavePath.rewind()
        val maxAmp = 5.5.dp.toPx() * amplitudeState.value
        val phase = phaseState?.value ?: 0f
        val wavelength = 24.dp.toPx()
        var x = 0f
        var first = true
        while (x <= activeX) {
            val y = midY + sin((x / wavelength) * 2f * PI.toFloat() - phase) * maxAmp
            if (first) {
                wavePath.moveTo(x, y)
                first = false
            } else {
                wavePath.lineTo(x, y)
            }
            x += 3f
        }
        if (activeX > 0f) {
            drawPath(
                path = wavePath,
                color = primary,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        val thumbR = 7.dp.toPx()
        drawCircle(
            color = primary,
            radius = thumbR,
            center = Offset(activeX.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR)), midY)
        )
    }
}
