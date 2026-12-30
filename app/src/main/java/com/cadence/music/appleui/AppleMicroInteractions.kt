package com.cadence.music.appleui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Apple Music tactile spring press-scale micro-interaction:
 * - Zero ripple indication (iOS spring compression instead of Material ink)
 * - clickable() placed before graphicsLayer() so hit target never shrinks during press
 * - GPU-phase graphicsLayer reads (zero per-frame recompositions)
 * - Respects system Reduce Motion via snap() + subtle 0.88f alpha press feedback
 */
@Composable
internal fun Modifier.appleSpringPress(
    onClick: () -> Unit,
    pressedScale: Float = 0.96f,
    pressedAlpha: Float = 1f,
    reduceMotion: Boolean = false,
    enabled: Boolean = true,
    role: Role? = null,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectivePressedAlpha = if (reduceMotion && pressedAlpha == 1f) 0.88f else pressedAlpha
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) pressedScale else 1f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(0.82f, 0.24f),
        label = "apple_spring_press_scale",
    )
    val alphaState = animateFloatAsState(
        targetValue = if (isPressed && enabled) effectivePressedAlpha else 1f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
        label = "apple_spring_press_alpha",
    )
    return this
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            alpha = alphaState.value
        }
}

/**
 * Apple Music 4-bar animated Now Playing equalizer indicator:
 * - Runs rememberInfiniteTransition only when actively playing, visible (animate = true), and motion enabled
 * - Reads animated bar heights strictly inside Canvas draw phase (zero per-frame recompositions)
 * - Renders crisp resting capsule bars when paused, hidden behind sheet, or Reduce Motion is enabled
 */
@Composable
internal fun AppleNowPlayingEqualizer(
    isPlaying: Boolean,
    animate: Boolean = true,
    reduceMotion: Boolean = false,
    color: Color = ApplePalette.BrandRed,
    modifier: Modifier = Modifier.size(18.dp),
) {
    val description = if (isPlaying) "Playing" else "Paused"
    if (isPlaying && animate && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "apple_eq_transition")
        val bar0 = transition.animateFloat(
            initialValue = 0.24f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_0",
        )
        val bar1 = transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 0.22f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 660, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_1",
        )
        val bar2 = transition.animateFloat(
            initialValue = 0.36f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 440, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_2",
        )
        val bar3 = transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 590, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_3",
        )
        Canvas(
            modifier = modifier.semantics { contentDescription = description },
        ) {
            drawEqualizerBars(
                color = color,
                h0 = bar0.value,
                h1 = bar1.value,
                h2 = bar2.value,
                h3 = bar3.value,
            )
        }
    } else {
        Canvas(
            modifier = modifier.semantics { contentDescription = description },
        ) {
            if (isPlaying) {
                drawEqualizerBars(color = color, h0 = 0.34f, h1 = 0.82f, h2 = 0.52f, h3 = 0.68f)
            } else {
                drawEqualizerBars(color = color, h0 = 0.24f, h1 = 0.24f, h2 = 0.24f, h3 = 0.24f)
            }
        }
    }
}

private fun DrawScope.drawEqualizerBars(
    color: Color,
    h0: Float,
    h1: Float,
    h2: Float,
    h3: Float,
) {
    val barCount = 4
    val gapPx = size.width * 0.11f
    val barWidthPx = ((size.width - gapPx * (barCount - 1)) / barCount).coerceAtLeast(1f)
    val radius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
    val maxBarHeight = size.height * 0.84f
    val minBarHeight = barWidthPx.coerceAtMost(maxBarHeight)
    val baselineY = size.height * 0.92f
    val fractions = floatArrayOf(h0, h1, h2, h3)
    for (i in 0 until barCount) {
        val barHeight = (maxBarHeight * fractions[i].coerceIn(0.18f, 1f))
            .coerceIn(minBarHeight, maxBarHeight)
        val x = i * (barWidthPx + gapPx)
        drawRoundRect(
            color = color,
            topLeft = Offset(x, baselineY - barHeight),
            size = Size(barWidthPx, barHeight),
            cornerRadius = radius,
        )
    }
}

/**
 * Zero-permission iOS-style tactile haptics via Android View.performHapticFeedback.
 * Upgrades Cadence beyond Apple Music Android v7.1.0 (which ships zero custom haptics).
 */
internal object AppleHaptics {
    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    fun transportClick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun detent(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun dragPickup(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun dragSettle(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }
}
