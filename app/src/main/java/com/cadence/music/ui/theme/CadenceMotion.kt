package com.cadence.music.ui.theme

import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Immutable
data class CadenceMotionTokens(
    val reducedMotion: Boolean,
) {
    fun <T> fastSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 4000f)
    } else {
        spring(dampingRatio = 0.62f, stiffness = 900f)
    }

    fun <T> defaultSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 3200f)
    } else {
        spring(dampingRatio = 0.86f, stiffness = 480f)
    }

    fun <T> slowSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 2400f)
    } else {
        spring(dampingRatio = 0.8f, stiffness = 220f)
    }

    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 3800f)
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)
}

val LocalCadenceMotion = staticCompositionLocalOf {
    CadenceMotionTokens(reducedMotion = false)
}

@Composable
fun ProvideCadenceMotion(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val tokens = remember(reducedMotion) {
        CadenceMotionTokens(reducedMotion = reducedMotion)
    }
    CompositionLocalProvider(LocalCadenceMotion provides tokens, content = content)
}

/**
 * Snappy tactile spring-scale press feedback for any interactive Compose element.
 */
fun Modifier.tactilePress(
    pressedScale: Float = 0.94f,
    enabled: Boolean = true,
): Modifier = composed {
    if (!enabled) return@composed this
    val motion = LocalCadenceMotion.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = motion.fastSpatial(),
        label = "tactileScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

/**
 * Material 3 Expressive shape-morphing container: morphs corner radius + spring-scales + fires haptic on every tap.
 * Circle -> Squircle on press/active, or Pill -> RoundedRect on press.
 */
@Composable
fun M3eMorphButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    restCorner: Dp = 24.dp,
    pressedCorner: Dp = 11.dp,
    activeCorner: Dp = 12.dp,
    containerColor: Color = Color.White.copy(alpha = 0.14f),
    pressedContainerColor: Color = Color.White.copy(alpha = 0.28f),
    activeContainerColor: Color = Color.White.copy(alpha = 0.26f),
    pressedScale: Float = 0.90f,
    content: @Composable BoxScope.() -> Unit,
) {
    val motion = LocalCadenceMotion.current
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> pressedCorner
            active -> activeCorner
            else -> restCorner
        },
        animationSpec = motion.fastSpatial(),
        label = "m3eCorner",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = motion.fastSpatial(),
        label = "m3eScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            pressed -> pressedContainerColor
            active -> activeContainerColor
            else -> containerColor
        },
        animationSpec = motion.fastEffects(),
        label = "m3eBg",
    )
    Box(
        modifier = modifier
            .semantics { role = Role.Button }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .pointerInput(enabled, onClick) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                        }
                    },
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * 1:1 Android Predictive Back container for full-screen overlays (Detail screens, Search, Settings).
 * Tracks back swipe edge + progress with smooth scale, shift, and rounded-corner peel before dismissing.
 */
@Composable
fun PredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var swipeDir by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxCornerPx = with(density) { 28.dp.toPx() }
    val maxShiftPx = with(density) { 24.dp.toPx() }

    PredictiveBackHandler(enabled = enabled) { backFlow ->
        try {
            backFlow.collect { event ->
                swipeDir = if (event.swipeEdge == 0) 1f else -1f
                progress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onBack()
            scope.launch { progress.snapTo(0f) }
        } catch (_: CancellationException) {
            progress.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                if (p > 0.001f) {
                    val s = 1f - p * 0.09f
                    scaleX = s
                    scaleY = s
                    translationX = swipeDir * p * maxShiftPx
                    shape = RoundedCornerShape(p * maxCornerPx)
                    clip = true
                }
            },
        content = content,
    )
}

/**
 * Material 3 Expressive segmented list item shape: larger outer corners on first/last items,
 * tight inner corners between adjacent items (zero runtime animation cost).
 */
fun m3eSegmentedItemShape(
    index: Int,
    count: Int,
    outer: Dp = 20.dp,
    inner: Dp = 6.dp,
): RoundedCornerShape {
    val top = if (index == 0) outer else inner
    val bottom = if (index >= count - 1) outer else inner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}
