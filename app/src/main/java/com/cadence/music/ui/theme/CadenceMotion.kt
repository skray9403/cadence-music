package com.cadence.music.ui.theme

import androidx.compose.ui.node.DrawModifierNode

import androidx.compose.ui.node.DelegatableNode

import androidx.compose.ui.graphics.drawscope.scale

import androidx.compose.ui.graphics.drawscope.ContentDrawScope

import androidx.compose.foundation.interaction.PressInteraction

import androidx.compose.foundation.interaction.InteractionSource

import androidx.compose.foundation.IndicationNodeFactory

import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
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
import androidx.compose.ui.graphics.luminance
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Immutable
data class CadenceMotionTokens(
    val reducedMotion: Boolean,
) : MotionScheme {
    fun <T> expressiveSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 3400f)
    } else {
        spring(dampingRatio = 0.68f, stiffness = 380f)
    }

    fun <T> fastSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 4000f)
    } else {
        spring(dampingRatio = 0.78f, stiffness = 560f)
    }

    fun <T> defaultSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 3200f)
    } else {
        spring(dampingRatio = 0.80f, stiffness = 360f)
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
    fadeHeight: Dp = 88.dp,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (scrollableState.canScrollForward && size.height > 0f) {
            val fadePx = fadeHeight.toPx().coerceAtMost(size.height * 0.35f).coerceAtLeast(1f)
            val startY = (size.height - fadePx).coerceAtLeast(0f)
            drawRect(
                brush = smoothVerticalFade(
                    color = Color.Black,
                    startY = startY,
                    endY = size.height,
                    solidFraction = 0.22f,
                    reversed = false,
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
    val washProgress by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "m3eWash",
    )
    val mutedPressedBg = androidx.compose.ui.graphics.lerp(
        containerColor,
        pressedContainerColor,
        0.38f,
    )
    val bg by animateColorAsState(
        targetValue = when {
            pressed -> mutedPressedBg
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
    ) {
        if (washProgress > 0.005f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 0.62f + 0.40f * washProgress
                        scaleX = s
                        scaleY = s
                        alpha = washProgress * 0.14f
                    }
                    .background(Color.White),
            )
        }
        content()
    }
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
    val maxCornerPx = with(density) { CadenceTokens.PredictiveBackCorner.toPx() }
    val maxShiftPx = with(density) { CadenceTokens.PredictiveBackShift.toPx() }

    PredictiveBackHandler(enabled = enabled) { backFlow ->
        try {
            backFlow.collect { event ->
                swipeDir = if (event.swipeEdge == 0) 1f else -1f
                progress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onBack()
            progress.snapTo(0f)
        } catch (_: CancellationException) {
            progress.animateTo(0f, CadenceTokens.PredictiveBackCancelSpring)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                if (p > 0.001f) {
                    val s = 1f - p * CadenceTokens.PredictiveBackScaleDelta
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
    outer: Dp = CadenceTokens.SegmentedOuterCorner,
    inner: Dp = CadenceTokens.SegmentedInnerCorner,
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


private const val SMOOTH_FADE_STOPS = 12

/**
 * 12-stop Ken Perlin smootherStep vertical fade (zero slope at both ends so neither the opaque
 * edge nor the transparent edge leaves a Mach-band crease).
 */
fun smoothVerticalFade(
    color: Color,
    startY: Float = 0f,
    endY: Float,
    solidFraction: Float = 0f,
    reversed: Boolean = false,
): Brush {
    val clampedSolid = solidFraction.coerceIn(0f, 1f)
    val fadeSpan = 1f - clampedSolid
    val stops = ArrayList<Pair<Float, Color>>(SMOOTH_FADE_STOPS + 2)
    if (clampedSolid > 0f) {
        stops.add(0f to color)
    }
    for (step in 0..SMOOTH_FADE_STOPS) {
        val t = step / SMOOTH_FADE_STOPS.toFloat()
        val s = t * t * t * (t * (t * 6f - 15f) + 10f)
        stops.add((clampedSolid + t * fadeSpan) to color.copy(alpha = 1f - s))
    }
    val ordered = if (reversed) {
        stops.map { (pos, c) -> (1f - pos) to c }.asReversed()
    } else {
        stops
    }
    return Brush.verticalGradient(
        colorStops = ordered.toTypedArray(),
        startY = startY,
        endY = endY,
    )
}

/**
 * Edge-to-edge top fade for scrolling lists: dissolves scrolled content cleanly before it reaches
 * the status bar icons (zero overlap AND zero razor-cut clipping).
 */
fun Modifier.edgeToEdgeTopFade(
    scrollableState: ScrollableState,
    fadeHeight: Dp = 44.dp,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (scrollableState.canScrollBackward && size.height > 0f) {
            val fadePx = fadeHeight.toPx().coerceAtMost(size.height * 0.35f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.22f to Color.Black.copy(alpha = 0.14f),
                    0.50f to Color.Black.copy(alpha = 0.50f),
                    0.78f to Color.Black.copy(alpha = 0.86f),
                    1.00f to Color.Black,
                    startY = 0f,
                    endY = fadePx,
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, fadePx),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/**
 * Twine-style 8x downscaled ambient frosted backdrop modifier with 12-stop smootherStep bottom
 * scrim so there is zero hard line or crease where the blur meets the page surface.
 */
fun Modifier.cadenceAmbientBackdrop(
    surfaceColor: Color,
    luminosityTint: Color,
    blurEffect: RenderEffect?,
    scrollAlpha: Float,
    maxAlpha: Float = 0.44f,
): Modifier = this
    .graphicsLayer {
        val isDark = surfaceColor.luminance() < 0.5f
        val effectiveMax = if (isDark) minOf(maxAlpha, 0.44f) else maxOf(maxAlpha, 0.58f)
        alpha = (scrollAlpha * effectiveMax).coerceIn(0f, 1f)
    }
    .layout { measurable, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        if (w <= 0 || h <= 0) {
            val p = measurable.measure(Constraints.fixed(0, 0))
            layout(0, 0) { p.place(0, 0) }
        } else {
            val sw = (w / 8f).roundToInt().coerceAtLeast(1)
            val sh = (h / 8f).roundToInt().coerceAtLeast(1)
            val p = measurable.measure(Constraints.fixed(sw, sh))
            layout(w, h) {
                p.placeWithLayer(0, 0) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = w.toFloat() / sw.toFloat()
                    scaleY = h.toFloat() / sh.toFloat()
                    if (blurEffect != null) {
                        renderEffect = blurEffect
                    }
                }
            }
        }
    }
    .drawWithCache {
        val bottomScrim = smoothVerticalFade(
            color = Color.White,
            startY = size.height * 0.06f,
            endY = size.height.coerceAtLeast(1f),
            reversed = true,
        )
        val scrimFilter = ColorFilter.tint(surfaceColor)
        onDrawWithContent {
            drawContent()
            drawRect(
                color = luminosityTint,
                alpha = 0.92f,
                blendMode = BlendMode.Luminosity,
            )
            drawRect(brush = bottomScrim, colorFilter = scrimFilter)
        }
    }

fun ambientLightSaturationFilter(isDarkTheme: Boolean): ColorFilter =
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(if (isDarkTheme) 1.0f else 1.1f)
        }
    )


/**
 * Global M3 Expressive reactive indication: applies a subtle GPU spring-scale compression
 * and tonal press wash to every clickable element across the app without layout invalidation.
 */

/**
 * Central reusable design, list/card geometry, and motion tokens shared across all screens.
 */
object CadenceTokens {
    // List & M3 Expressive segmented card geometry
    val ListHorizontalInset: Dp = 16.dp
    val SegmentedOuterCorner: Dp = 20.dp
    val SegmentedInnerCorner: Dp = 6.dp
    val SegmentedGap: Dp = 2.dp
    val CompactRowVerticalPadding: Dp = 6.dp
    val CompactRowStartPadding: Dp = 14.dp
    val CompactRowEndPadding: Dp = 4.dp
    val CompactRowActionSize: Dp = 36.dp
    val AlbumCoverCorner: Dp = 12.dp
    val ArtistThumbSize: Dp = 42.dp
    val VideoCardCorner: Dp = 14.dp

    // Reactive press & spring motion
    const val PressScale: Float = 0.968f
    const val PressAlpha: Float = 0.09f
    val PressSpring: SpringSpec<Float> = spring(dampingRatio = 0.62f, stiffness = 920f)
    val ReducedSpring: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 4000f)
    val SheetNoBounceSpring: SpringSpec<Float> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
    val PredictiveBackCancelSpring: SpringSpec<Float> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)

    // Predictive back gesture transform tokens
    const val PredictiveBackScaleDelta: Float = 0.08f
    val PredictiveBackCorner: Dp = 28.dp
    val PredictiveBackShift: Dp = 24.dp

    // Horizontal immersive video + lyrics split
    const val ImmersiveVideoWidthFraction: Float = 0.62f
    const val ImmersiveLyricsWidthFraction: Float = 0.46f
}

object CadenceReactiveIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        CadenceReactiveIndicationNode(interactionSource)

    override fun hashCode(): Int = -1
    override fun equals(other: Any?): Boolean = other === this
}

private class CadenceReactiveIndicationNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private val pressScale = Animatable(1f)
    private val pressAlpha = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                val reduced = runCatching { currentValueOf(LocalCadenceMotion).reducedMotion }.getOrDefault(false)
                val scaleSpec: SpringSpec<Float> = if (reduced) {
                    CadenceTokens.ReducedSpring
                } else {
                    CadenceTokens.PressSpring
                }
                when (interaction) {
                    is PressInteraction.Press -> {
                        launch { pressScale.animateTo(CadenceTokens.PressScale, scaleSpec) }
                        launch { pressAlpha.animateTo(CadenceTokens.PressAlpha, spring(dampingRatio = 1f, stiffness = 1400f)) }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        launch { pressScale.animateTo(1f, scaleSpec) }
                        launch { pressAlpha.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f)) }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val s = pressScale.value
        val a = pressAlpha.value
        if (s != 1f) {
            scale(scaleX = s, scaleY = s) {
                this@draw.drawContent()
                if (a > 0.002f) {
                    drawRect(color = Color.White.copy(alpha = a))
                }
            }
        } else {
            drawContent()
            if (a > 0.002f) {
                drawRect(color = Color.White.copy(alpha = a))
            }
        }
    }
}
