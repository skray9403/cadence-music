package com.cadence.music.ui.theme

import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Immutable
data class CadenceMotionTokens(
    val reducedMotion: Boolean,
) : MotionScheme {
    fun <T> fastSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 4000f)
    } else {
        spring(dampingRatio = 0.85f, stiffness = 800f)
    }

    fun <T> defaultSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 3200f)
    } else {
        spring(dampingRatio = 0.90f, stiffness = 420f)
    }

    fun <T> slowSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 2400f)
    } else {
        spring(dampingRatio = 0.94f, stiffness = 220f)
    }

    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 3200f)
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1400f)
    fun <T> slowEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 600f)

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = defaultSpatial()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastSpatial()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = slowSpatial()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = defaultEffects()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = fastEffects()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = slowEffects()
}

/**
 * Twine-inspired scroll-aware bottom edge fade so list content dissolves cleanly
 * behind floating mini-players and navigation docks instead of hard-clipping.
 */
fun Modifier.edgeToEdgeBottomFade(
    scrollableState: ScrollableState,
    fadeHeight: Dp = 44.dp,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (scrollableState.canScrollForward && size.height > 0f) {
            val fadePx = fadeHeight.toPx().coerceAtMost(size.height * 0.35f)
            val startY = (size.height - fadePx).coerceAtLeast(0f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black,
                    0.55f to Color.Black.copy(alpha = 0.72f),
                    1f to Color.Transparent,
                    startY = startY,
                    endY = size.height,
                ),
                topLeft = Offset(0f, startY),
                size = Size(size.width, fadePx),
                blendMode = BlendMode.DstIn,
            )
        }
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
): Modifier = if (!enabled) this else this then TactilePressElement(pressedScale)

private data class TactilePressElement(
    val pressedScale: Float,
) : ModifierNodeElement<TactilePressNode>() {
    override fun create(): TactilePressNode = TactilePressNode(pressedScale)

    override fun update(node: TactilePressNode) {
        node.pressedScale = pressedScale
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tactilePress"
        properties["pressedScale"] = pressedScale
    }
}

private class TactilePressNode(
    var pressedScale: Float,
) : Modifier.Node(),
    LayoutModifierNode,
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {

    private val scale = Animatable(1f)
    private var animJob: Job? = null

    private fun animateScaleTo(target: Float) {
        if (!isAttached) return
        val reduced = currentValueOf(LocalCadenceMotion).reducedMotion
        val spec: SpringSpec<Float> = if (reduced) {
            spring(dampingRatio = 1.0f, stiffness = 4000f)
        } else {
            spring(dampingRatio = 0.62f, stiffness = 900f)
        }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            scale.animateTo(target, spec)
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Main) return
        when (pointerEvent.type) {
            PointerEventType.Press -> animateScaleTo(pressedScale)
            PointerEventType.Release, PointerEventType.Exit -> animateScaleTo(1f)
        }
    }

    override fun onCancelPointerInput() {
        animateScaleTo(1f)
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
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
