package com.cadence.music

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ============================================================================
// SECTION: AppleMusicTokens.kt
// ============================================================================
/**
 * Exact design tokens extracted from Apple Music Android v7.1.0 (com.apple.android.music)
 * combined with Apple Liquid Glass / iOS 26 translucent material surfaces.
 */
@Immutable
data class AppleMusicColors(
    val isDark: Boolean,
    val brandRed: Color,
    val systemRed: Color,
    val keyBlue: Color,
    val systemGreen: Color,
    val systemYellow: Color,
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val backgroundTertiary: Color,
    val materialChrome: Color,
    val materialChromeThick: Color,
    val materialHairline: Color,
    val separator: Color,
    val separatorTranslucent: Color,
    val fillPrimary: Color,
    val fillSecondary: Color,
    val fillTertiary: Color,
    val fillQuaternary: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val labelQuaternary: Color,
    val navActiveIndicator: Color,
    // Now Playing vibrancy layers over full-bleed motion posters
    val playerVibrantPrimary: Color = Color(0xF0FFFFFF),     // white 94%
    val playerVibrantSecondary: Color = Color(0x73FFFFFF),   // white 45%
    val playerVibrantTertiary: Color = Color(0x2EFFFFFF),    // white 18%
    val playerVibrantQuaternary: Color = Color(0x14FFFFFF),  // white 8%
    val playerMotionBlackScrim: Color = Color(0x59000000),   // black 35%
    val playerMotionWhiteScrim: Color = Color(0x0AFFFFFF),   // white 4%
    val playerLegibilityBase: Color = Color(0xB3171717),     // #B3171717
    val lyricsBgBlackScrim: Color
)

val LightAppleMusicColors = AppleMusicColors(
    isDark = false,
    brandRed = Color(0xFFFA233B),
    systemRed = Color(0xFFFF3B30),
    keyBlue = Color(0xFF0088FF),
    systemGreen = Color(0xFF11D964),
    systemYellow = Color(0xFFFFCC00),
    backgroundPrimary = Color(0xFFFFFFFF),
    backgroundSecondary = Color(0xFFF2F2F7),
    backgroundTertiary = Color(0xFFFFFFFF),
    materialChrome = Color(0xDCF5F5F7),
    materialChromeThick = Color(0xBFF5F5F7),
    materialHairline = Color(0x1A000000),
    separator = Color(0xFFC6C6C8),
    separatorTranslucent = Color(0x4A3C3C43),
    fillPrimary = Color(0x33787880),
    fillSecondary = Color(0x29787880),
    fillTertiary = Color(0x1F767680),
    fillQuaternary = Color(0x14747480),
    labelPrimary = Color(0xFF000000),
    labelSecondary = Color(0x993C3C43),
    labelTertiary = Color(0x4D3C3C43),
    labelQuaternary = Color(0x2E3C3C43),
    navActiveIndicator = Color(0x1F767680),
    lyricsBgBlackScrim = Color(0x4D000000)
)

val DarkAppleMusicColors = AppleMusicColors(
    isDark = true,
    brandRed = Color(0xFFFA233B),
    systemRed = Color(0xFFFF453A),
    keyBlue = Color(0xFF0091FF),
    systemGreen = Color(0xFF11D964),
    systemYellow = Color(0xFFFFCC00),
    backgroundPrimary = Color(0xFF1C1C1E),
    backgroundSecondary = Color(0xFF1C1C1E),
    backgroundTertiary = Color(0xFF2C2C2E),
    materialChrome = Color(0xDC262628),
    materialChromeThick = Color(0xBF262628),
    materialHairline = Color(0x33FFFFFF),
    separator = Color(0xFF38383A),
    separatorTranslucent = Color(0xA6545458),
    fillPrimary = Color(0x5C787880),
    fillSecondary = Color(0x52787880),
    fillTertiary = Color(0x3D767680),
    fillQuaternary = Color(0x2E767680),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0x99EBEBF5),
    labelTertiary = Color(0x4DEBEBF5),
    labelQuaternary = Color(0x29EBEBF5),
    navActiveIndicator = Color(0x1FFFFFFF),
    lyricsBgBlackScrim = Color(0x80000000)
)

object AppleMusicRadii {
    val xs: Dp = 3.dp
    val s: Dp = 5.dp
    val m: Dp = 7.dp
    val l: Dp = 10.dp
    val xl: Dp = 14.dp
    val xxl: Dp = 24.dp
    val pill: Dp = 80.dp
    val playerSheet: Dp = 16.dp
    val actionSheet: Dp = 10.dp
    val lyricsRipple: Dp = 16.dp
}

object AppleMusicDimens {
    val headerExpandedHeight: Dp = 62.dp
    val miniPlayerCompactHeight: Dp = 56.dp
    val miniPlayerShrunkHeight: Dp = 44.dp
    val miniPlayerTabletHeight: Dp = 64.dp
    val miniPlayerDuoMaxWidth: Dp = 420.dp
    val miniPlayerTabletMaxWidth: Dp = 690.dp
    val miniPlayerThumbCompact: Dp = 38.dp
    val miniPlayerThumbShrunk: Dp = 30.dp
    val miniPlayerThumbTablet: Dp = 40.dp
    val miniPlayerToNavSpacing: Dp = 8.dp
    val navBarExpandedHeight: Dp = 64.dp
    val navBarShrunkHeight: Dp = 50.dp
    val macSidebarWidth: Dp = 240.dp
    val macTopBarHeight: Dp = 58.dp
    val macInspectorWidth: Dp = 360.dp
    val duoRailWidth: Dp = 84.dp
    val playButtonSize: Dp = 66.dp
    val skipButtonWidth: Dp = 68.dp
    val skipButtonHeight: Dp = 61.dp
    val seekBarHeight: Dp = 7.dp
    val seekBarActiveHeight: Dp = 11.dp
    val lyricsLineSpacing: Dp = 32.dp
    val vocalSliderHeightIdle: Dp = 78.dp
    val vocalSliderHeightDragging: Dp = 156.dp
    val vocalSliderWidthIdle: Dp = 48.dp
    val vocalSliderWidthDragging: Dp = 72.dp
}

/**
 * Swap [FontFamily.SansSerif] with a custom FontFamily loading
 * `sf_pro_android_ui.ttf` / `sf_pro_rounded_android_ui.ttf` from `res/font/`.
 */
object AppleMusicType {
    val displayFamily: FontFamily = FontFamily.SansSerif
    val roundedFamily: FontFamily = FontFamily.SansSerif

    val largeHeader = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.6).sp
    )

    val sectionTitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    )

    val pageTitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.25).sp
    )

    val toolbarTitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    )

    val subtitle = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp
    )

    val caption = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )

    val navLabel = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp
    )

    val tabularTimestamp = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )

    val syncedLyricCompact = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    )

    val syncedLyricLarge = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp
    )
}

val LocalAppleMusicColors = staticCompositionLocalOf { DarkAppleMusicColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

private fun Context.isSystemReducedMotion(): Boolean = runCatching {
    Settings.Global.getFloat(
        contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1.0f
    ) == 0f
}.getOrDefault(false)

@Composable
fun AppleMusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotionOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = reducedMotionOverride ?: remember(context) { context.isSystemReducedMotion() }
    val colors = if (darkTheme) DarkAppleMusicColors else LightAppleMusicColors

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.brandRed,
            background = colors.backgroundPrimary,
            surface = colors.backgroundTertiary,
            onPrimary = Color.White,
            onBackground = colors.labelPrimary,
            onSurface = colors.labelPrimary
        )
    } else {
        lightColorScheme(
            primary = colors.brandRed,
            background = colors.backgroundPrimary,
            surface = colors.backgroundSecondary,
            onPrimary = Color.White,
            onBackground = colors.labelPrimary,
            onSurface = colors.labelPrimary
        )
    }

    CompositionLocalProvider(
        LocalAppleMusicColors provides colors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = Typography(
                headlineLarge = AppleMusicType.largeHeader,
                titleLarge = AppleMusicType.sectionTitle,
                titleMedium = AppleMusicType.pageTitle,
                bodyMedium = AppleMusicType.subtitle,
                labelSmall = AppleMusicType.navLabel
            ),
            content = content
        )
    }
}


// ============================================================================
// SECTION: AppleFluidPhysics.kt
// ============================================================================
/**
 * Apple WWDC Fluid Interfaces & iOS 26 motion physics for Jetpack Compose.
 *
 * All transitions are driven by continuous spring physics with velocity handoff
 * and respect [LocalReducedMotion].
 */
object AppleFluidPhysics {

    /** Critically damped (~0.35s response) for UI state transitions, tabs, chrome. */
    fun <T> defaultUiSpring(reducedMotion: Boolean = false): AnimationSpec<T> =
        if (reducedMotion) tween(durationMillis = 150)
        else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)

    /** Slight tactile bounce (damping ~0.82) for gesture flicks and player expand/collapse. */
    fun <T> momentumFlickSpring(reducedMotion: Boolean = false): AnimationSpec<T> =
        if (reducedMotion) tween(durationMillis = 160)
        else spring(dampingRatio = 0.84f, stiffness = 340f)

    /** Snappy Liquid Glass pill morphing for bottom bar & mini-player shrinking. */
    fun <T> morphChromeSpring(reducedMotion: Boolean = false): AnimationSpec<T> =
        if (reducedMotion) tween(durationMillis = 140)
        else spring(dampingRatio = 0.86f, stiffness = 420f)

    /** Gentle settle for artwork elevation/scale when toggling Play <-> Pause. */
    fun <T> artworkSettleSpring(reducedMotion: Boolean = false): AnimationSpec<T> =
        if (reducedMotion) tween(durationMillis = 120)
        else spring(dampingRatio = 0.92f, stiffness = 260f)

    /**
     * WWDC 2018 momentum projection: predicts natural resting offset from release velocity.
     *
     * @param velocityPxPerSec Gesture velocity along the axis (px/s).
     * @param decelerationRate 0.998f matches UIScrollView normal deceleration; 0.990f fast.
     */
    fun projectMomentum(
        velocityPxPerSec: Float,
        decelerationRate: Float = 0.998f
    ): Float {
        return (velocityPxPerSec / 1000f) * decelerationRate / (1f - decelerationRate)
    }

    /**
     * Apple rubber-banding formula for overscrolling past a boundary.
     * Never hits a hard wall; resists smoothly as overshoot grows.
     */
    fun rubberBandOffset(
        overshoot: Float,
        dimension: Float,
        coefficient: Float = 0.55f
    ): Float {
        if (dimension <= 0f) return 0f
        val sign = if (overshoot < 0f) -1f else 1f
        val d = abs(overshoot)
        val clamped = (d * dimension * coefficient) / (dimension + coefficient * d)
        return sign * clamped
    }

    /**
     * Maps a master transition progress [0f..1f] into a staggered choreography window
     * [start..end] clamped to [0f..1f].
     */
    fun windowProgress(progress: Float, start: Float, end: Float): Float {
        if (end <= start) return if (progress >= end) 1f else 0f
        return ((progress - start) / (end - start)).coerceIn(0f, 1f)
    }

    fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction

    fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp =
        lerp(start, stop, fraction.coerceIn(0f, 1f))
}

/**
 * AGSL RuntimeShader source (Android 13+ / API 33+) producing an organic, slowly
 * breathing Apple Music color mesh derived from the track's 4-color palette.
 */
private const val APPLE_MESH_AGSL = """
    uniform float2 resolution;
    uniform float time;
    uniform float4 color0;
    uniform float4 color1;
    uniform float4 color2;
    uniform float4 color3;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0));
        float2 p1 = float2(0.28 + 0.18 * sin(time * 0.41), 0.25 + 0.16 * cos(time * 0.37));
        float2 p2 = float2(0.76 + 0.16 * cos(time * 0.33), 0.34 + 0.18 * sin(time * 0.29));
        float2 p3 = float2(0.45 + 0.22 * sin(time * 0.27 + 1.4), 0.78 + 0.14 * cos(time * 0.31));

        float w1 = exp(-3.4 * dot(uv - p1, uv - p1));
        float w2 = exp(-3.2 * dot(uv - p2, uv - p2));
        float w3 = exp(-2.8 * dot(uv - p3, uv - p3));
        float w0 = 0.45;

        float4 col = (color0 * w0 + color1 * w1 + color2 * w2 + color3 * w3) / (w0 + w1 + w2 + w3);
        return half4(col.rgb, 1.0);
    }
"""

/**
 * Dynamic ambient mesh background used behind Lyrics, Queue, and the lower transition
 * of the full-bleed motion poster. Uses AGSL on Android 13+ and graceful Canvas radial
 * gradients on Android 12 and below.
 */
@Composable
fun AppleMotionMeshBackground(
    palette: List<Color>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val c0 = palette.getOrElse(0) { Color(0xFF1A1423) }
    val c1 = palette.getOrElse(1) { Color(0xFF6B1D4E) }
    val c2 = palette.getOrElse(2) { Color(0xFF1F3B73) }
    val c3 = palette.getOrElse(3) { Color(0xFF121214) }

    val time = if (isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "meshTime")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 20.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "meshPhase"
        )
        animated
    } else {
        1.2f
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(APPLE_MESH_AGSL) }
        Canvas(modifier = modifier.fillMaxSize()) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("time", time)
            shader.setFloatUniform("color0", c0.red, c0.green, c0.blue, 1f)
            shader.setFloatUniform("color1", c1.red, c1.green, c1.blue, 1f)
            shader.setFloatUniform("color2", c2.red, c2.green, c2.blue, 1f)
            shader.setFloatUniform("color3", c3.red, c3.green, c3.blue, 1f)
            drawRect(brush = ShaderBrush(shader))
        }
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(color = c3)
            val cx1 = size.width * (0.28f + 0.16f * sin(time * 0.4f))
            val cy1 = size.height * (0.25f + 0.14f * cos(time * 0.35f))
            val cx2 = size.width * (0.75f + 0.14f * cos(time * 0.3f))
            val cy2 = size.height * (0.42f + 0.16f * sin(time * 0.25f))
            val cx3 = size.width * (0.45f + 0.18f * sin(time * 0.28f + 1.2f))
            val cy3 = size.height * (0.78f + 0.12f * cos(time * 0.32f))

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(cx1, cy1),
                    radius = size.maxDimension * 0.85f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = 0.80f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = size.maxDimension * 0.80f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(c0.copy(alpha = 0.72f), Color.Transparent),
                    center = Offset(cx3, cy3),
                    radius = size.maxDimension * 0.75f
                )
            )
        }
    }
}


// ============================================================================
// SECTION: AppleMusicModels.kt
// ============================================================================
@Immutable
data class AppleLyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

@Immutable
data class AppleLyricLine(
    val id: Int,
    val startMs: Long,
    val endMs: Long,
    val words: List<AppleLyricWord>,
    val isChorus: Boolean = false
) {
    val fullText: String get() = words.joinToString(" ") { it.text }
}

@Immutable
data class AppleTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val audioBadge: String, // "Lossless", "Dolby Atmos", "Hi-Res Lossless"
    val posterPalette: List<Color>,
    val accentColor: Color,
    val editorialTag: String,
    val lyrics: List<AppleLyricLine>
)

@Immutable
data class AppleEditorialShelf(
    val id: String,
    val title: String,
    val subtitle: String,
    val trackIds: List<String>
)

enum class AppleMusicTab(val label: String) {
    HOME("Home"),
    NEW("New"),
    RADIO("Radio"),
    LIBRARY("Library"),
    SEARCH("Search")
}

enum class PlayerViewMode {
    ARTWORK,
    LYRICS,
    QUEUE
}

/**
 * Adaptive layout classes mapping Android WindowSizeClass guidelines to
 * Apple Music's consistent cross-device form factors:
 * - [COMPACT_PHONE]: iPhone / Android phone (< 600dp)
 * - [MEDIUM_DUO]: Foldable / iPhone Duo (600dp - 839dp)
 * - [EXPANDED_IPAD]: Tablet / iPad (840dp - 1199dp)
 * - [DESKTOP_MAC]: Large Tablet / Desktop / Mac (>= 1200dp)
 */
enum class AdaptiveLayoutClass {
    COMPACT_PHONE,
    MEDIUM_DUO,
    EXPANDED_IPAD,
    DESKTOP_MAC;

    companion object {
        fun fromWidth(width: Dp): AdaptiveLayoutClass = when {
            width < 600.dp -> COMPACT_PHONE
            width < 840.dp -> MEDIUM_DUO
            width < 1200.dp -> EXPANDED_IPAD
            else -> DESKTOP_MAC
        }
    }
}

@Stable
class AppleMusicPlayerState(
    val catalog: List<AppleTrack> = SampleAppleMusicCatalog.tracks,
    val shelves: List<AppleEditorialShelf> = SampleAppleMusicCatalog.shelves
) {
    var selectedTab by mutableStateOf(AppleMusicTab.HOME)
    var currentIndex by mutableIntStateOf(0)
    var isPlaying by mutableStateOf(true)
    var positionMs by mutableLongStateOf(46_200L)
    var playerMode by mutableStateOf(PlayerViewMode.ARTWORK)
    var isShuffleEnabled by mutableStateOf(false)
    var isRepeatEnabled by mutableStateOf(false)
    var isAutoplayEnabled by mutableStateOf(true)
    var singEnabled by mutableStateOf(false)
    var vocalLevel by mutableFloatStateOf(0.85f)
    var volumeLevel by mutableFloatStateOf(0.72f)
    var isMacInspectorOpen by mutableStateOf(true)
    var isIpadSidebarOpen by mutableStateOf(false)
    var isFavorite by mutableStateOf(true)

    /**
     * Normalized expansion progress for the continuous Mini-Player <-> Full-Screen morph.
     * 0f = docked floating mini-player, 1f = full-bleed motion poster player.
     */
    val expandProgress = Animatable(0f)

    /** Exact window-space bounds of the mini-player for shared-geometry morph origin. */
    var miniPlayerBounds by mutableStateOf(Rect.Zero)

    val currentTrack: AppleTrack get() = catalog[currentIndex.coerceIn(catalog.indices)]

    val upNextTracks: List<AppleTrack>
        get() = catalog.indices
            .map { (currentIndex + it) % catalog.size }
            .map { catalog[it] }

    fun togglePlayPause() {
        isPlaying = !isPlaying
    }

    fun skipNext() {
        currentIndex = (currentIndex + 1) % catalog.size
        positionMs = 0L
        isPlaying = true
    }

    fun skipPrevious() {
        if (positionMs > 4_000L) {
            positionMs = 0L
        } else {
            currentIndex = (currentIndex - 1 + catalog.size) % catalog.size
            positionMs = 0L
        }
        isPlaying = true
    }

    fun selectTrack(track: AppleTrack) {
        val idx = catalog.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            currentIndex = idx
            positionMs = 0L
            isPlaying = true
        }
    }

    fun seekTo(ms: Long) {
        positionMs = ms.coerceIn(0L, currentTrack.durationMs)
    }

    fun tick(deltaMs: Long) {
        if (!isPlaying) return
        val next = positionMs + deltaMs
        if (next >= currentTrack.durationMs) {
            if (isRepeatEnabled) {
                positionMs = 0L
            } else {
                skipNext()
            }
        } else {
            positionMs = next
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

object SampleAppleMusicCatalog {

    private fun buildTimedLyrics(lines: List<Pair<Long, String>>): List<AppleLyricLine> {
        return lines.mapIndexed { index, (startMs, text) ->
            val endMs = lines.getOrNull(index + 1)?.first?.minus(150L) ?: (startMs + 5_000L)
            val tokens = text.split(" ").filter { it.isNotBlank() }
            val step = ((endMs - startMs).coerceAtLeast(600L)) / tokens.size.coerceAtLeast(1)
            val words = tokens.mapIndexed { wIdx, token ->
                AppleLyricWord(
                    text = token,
                    startMs = startMs + wIdx * step,
                    endMs = startMs + (wIdx + 1) * step
                )
            }
            AppleLyricLine(
                id = index,
                startMs = startMs,
                endMs = endMs,
                words = words,
                isChorus = index in 2..5
            )
        }
    }

    val tracks: List<AppleTrack> = listOf(
        AppleTrack(
            id = "midnight-velvet",
            title = "Midnight Velvet",
            artist = "Clara Vance & The Echoes",
            album = "Nocturne in Glass",
            durationMs = 234_000L,
            audioBadge = "Dolby Atmos",
            posterPalette = listOf(
                Color(0xFF1A0F2E),
                Color(0xFF8C1D56),
                Color(0xFF233A75),
                Color(0xFF0C0C12)
            ),
            accentColor = Color(0xFFFF4D79),
            editorialTag = "SPATIAL AUDIO PREMIERE",
            lyrics = buildTimedLyrics(
                listOf(
                    0L to "City lights dissolve into the rain",
                    6_000L to "Silver reflections on the windowpane",
                    12_500L to "Hold the frequency until the morning breaks",
                    19_000L to "Every heartbeat echoing across the glass",
                    26_000L to "Midnight velvet spinning in the quiet dark",
                    33_000L to "We are weightless moving through the neon spark",
                    40_000L to "Slow the tempo let the static fade away",
                    47_000L to "Stay right here inside the velvet afterglow",
                    55_000L to "Shadows lengthen as the skyline starts to glow",
                    63_000L to "Every note suspended in the undertow"
                )
            )
        ),
        AppleTrack(
            id = "solar-drift",
            title = "Solar Drift",
            artist = "Kairo Solis",
            album = "Horizon Telemetry",
            durationMs = 208_000L,
            audioBadge = "Hi-Res Lossless",
            posterPalette = listOf(
                Color(0xFF2B1307),
                Color(0xFFD4521E),
                Color(0xFF7A2848),
                Color(0xFF140D0B)
            ),
            accentColor = Color(0xFFFF8C42),
            editorialTag = "NEW ALBUM",
            lyrics = buildTimedLyrics(
                listOf(
                    0L to "Golden dust across the canyon floor",
                    7_000L to "Warm horizon pulling at the open door",
                    14_000L to "Solar drift carrying the afternoon",
                    21_500L to "Analog synthesizer hums in tune",
                    29_000L to "Chasing amber light beyond the coastal ridge",
                    37_000L to "Echoes dancing underneath the cedar bridge",
                    45_000L to "Let the signal shimmer in the summer heat",
                    53_000L to "Every mile unfolding to a steady beat"
                )
            )
        ),
        AppleTrack(
            id = "azure-tide",
            title = "Azure Tide",
            artist = "Mina Kurosawa",
            album = "Pacific Glass",
            durationMs = 252_000L,
            audioBadge = "Lossless",
            posterPalette = listOf(
                Color(0xFF071E26),
                Color(0xFF0E6B8A),
                Color(0xFF1A3A6E),
                Color(0xFF071117)
            ),
            accentColor = Color(0xFF38BDF8),
            editorialTag = "APPLE MUSIC SESSIONS",
            lyrics = buildTimedLyrics(
                listOf(
                    0L to "Salt air drifting over quiet piers",
                    7_500L to "Tide rolls in and washes out the years",
                    15_000L to "Azure shimmer underneath the harbor moon",
                    23_000L to "Distant ferries humming a familiar tune",
                    31_000L to "Deep cerulean currents pulling soft and slow",
                    39_000L to "Lanterns floating on the water down below",
                    47_000L to "Breathe the stillness of the midnight bay"
                )
            )
        ),
        AppleTrack(
            id = "emerald-pulse",
            title = "Emerald Pulse",
            artist = "Nadia Osei",
            album = "Botanical Synth",
            durationMs = 196_000L,
            audioBadge = "Dolby Atmos",
            posterPalette = listOf(
                Color(0xFF082218),
                Color(0xFF118A56),
                Color(0xFF1A4B4E),
                Color(0xFF08120F)
            ),
            accentColor = Color(0xFF34D399),
            editorialTag = "ESSENTIAL MIX",
            lyrics = buildTimedLyrics(
                listOf(
                    0L to "Raindrops tapping on the conservatory glass",
                    6_500L to "Greenhouse shadows shifting as the clouds drift past",
                    13_500L to "Emerald pulse beneath the mossy stone",
                    20_500L to "Warm arpeggios in a secret tone",
                    28_000L to "Roots and wires intertwined beneath the floor",
                    36_000L to "Growing louder than we ever heard before",
                    44_000L to "Every leaf vibrating with the bassline bloom"
                )
            )
        )
    )

    val shelves: List<AppleEditorialShelf> = listOf(
        AppleEditorialShelf(
            id = "top-picks",
            title = "Top Picks for You",
            subtitle = "Spatial Audio & Motion Artwork",
            trackIds = listOf("midnight-velvet", "solar-drift", "azure-tide", "emerald-pulse")
        ),
        AppleEditorialShelf(
            id = "recently-played",
            title = "Recently Played",
            subtitle = "Jump right back in",
            trackIds = listOf("azure-tide", "emerald-pulse", "midnight-velvet", "solar-drift")
        ),
        AppleEditorialShelf(
            id = "made-for-you",
            title = "New Releases in Atmos",
            subtitle = "Curated by Apple Music Editors",
            trackIds = listOf("solar-drift", "midnight-velvet", "emerald-pulse", "azure-tide")
        )
    )
}


// ============================================================================
// SECTION: CollapsingAppleHeader.kt
// ============================================================================
/**
 * Coordinates two linked scroll-driven behaviors across the app:
 * 1. Top Bar Header moves up and hides off-screen on scroll down, revealing on scroll up
 *    (matching actual Apple Music Android behavior).
 * 2. Bottom Liquid Glass tab bar & mini-player shrink smoothly on scroll down and expand on scroll up.
 */
@Stable
class AppleMusicScrollCoordinator(
    private val headerHeightPx: Float
) {
    /** Current vertical translation of the top header in [-headerHeightPx, 0f]. */
    var headerOffsetPx by mutableFloatStateOf(0f)
        private set

    /** True when the user is scrolling downward (triggers bottom bar & mini-player shrink). */
    var isChromeMinimized by mutableStateOf(false)
        private set

    /** Total scrolled distance used to fade in the translucent header material & hairline. */
    var totalScrollPx by mutableFloatStateOf(0f)
        private set

    private var downwardAccumulator = 0f
    private var upwardAccumulator = 0f

    val headerVisibleFraction: Float
        get() = if (headerHeightPx <= 0f) 1f
        else (1f + (headerOffsetPx / headerHeightPx)).coerceIn(0f, 1f)

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y // negative = scrolling down (content moves up)
            totalScrollPx = (totalScrollPx - dy).coerceAtLeast(0f)

            // 1:1 translate top header up and off-screen on scroll down, back down on scroll up
            val nextOffset = (headerOffsetPx + dy).coerceIn(-headerHeightPx, 0f)
            headerOffsetPx = nextOffset

            // Hysteresis threshold so tiny jitters never flicker the morphing bottom chrome
            if (dy < -1.5f) {
                downwardAccumulator += -dy
                upwardAccumulator = 0f
                if (downwardAccumulator > 42f && totalScrollPx > 64f) {
                    isChromeMinimized = true
                }
            } else if (dy > 1.5f) {
                upwardAccumulator += dy
                downwardAccumulator = 0f
                if (upwardAccumulator > 28f || totalScrollPx < 24f) {
                    isChromeMinimized = false
                }
            }
            return Offset.Zero
        }
    }

    fun reset() {
        headerOffsetPx = 0f
        totalScrollPx = 0f
        isChromeMinimized = false
        downwardAccumulator = 0f
        upwardAccumulator = 0f
    }
}

@Composable
fun rememberAppleMusicScrollCoordinator(): AppleMusicScrollCoordinator {
    val density = LocalDensity.current
    val headerPx = with(density) { (AppleMusicDimens.headerExpandedHeight + 36.dp).toPx() }
    return remember(headerPx) { AppleMusicScrollCoordinator(headerPx) }
}

/**
 * Collapsing Top Bar Header that physically translates upward and hides off-screen as the
 * user scrolls down, and slides back in with Apple translucent chrome when scrolling up.
 */
@Composable
fun CollapsingAppleHeader(
    title: String,
    coordinator: AppleMusicScrollCoordinator,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    showSidebarButton: Boolean = false,
    onSidebarClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val reducedMotion = LocalReducedMotion.current
    val chromeAlpha by animateFloatAsState(
        targetValue = if (coordinator.totalScrollPx > 12f) 1f else 0f,
        animationSpec = AppleFluidPhysics.defaultUiSpring(reducedMotion),
        label = "headerChromeAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = coordinator.headerOffsetPx
                alpha = AppleFluidPhysics.lerpFloat(0.25f, 1f, coordinator.headerVisibleFraction)
            }
            .background(colors.materialChrome.copy(alpha = colors.materialChrome.alpha * chromeAlpha))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppleMusicDimens.headerExpandedHeight)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSidebarButton) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.fillTertiary)
                            .clickable(onClick = onSidebarClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Toggle Sidebar",
                            tint = colors.brandRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Text(
                    text = title,
                    style = AppleMusicType.largeHeader,
                    color = colors.labelPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.fillTertiary)
                        .border(0.5.dp, colors.materialHairline, CircleShape)
                        .clickable(onClick = onToggleTheme),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle Theme",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.brandRed.copy(alpha = 0.16f))
                        .border(0.5.dp, colors.brandRed.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Profile",
                        tint = colors.brandRed,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Translucent hairline divider fades in only when scrolled past top
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(colors.separatorTranslucent.copy(alpha = colors.separatorTranslucent.alpha * chromeAlpha))
        )
    }
}


// ============================================================================
// SECTION: MorphingBottomChrome.kt
// ============================================================================
fun AppleMusicTab.icon(): ImageVector = when (this) {
    AppleMusicTab.HOME -> Icons.Rounded.Home
    AppleMusicTab.NEW -> Icons.Rounded.Widgets
    AppleMusicTab.RADIO -> Icons.Rounded.Radio
    AppleMusicTab.LIBRARY -> Icons.Rounded.LibraryMusic
    AppleMusicTab.SEARCH -> Icons.Rounded.Search
}

/**
 * Procedural full-bleed motion poster artwork that breathes gently when [animateMotion]
 * is true (Ken Burns + floating light orbs). Drop in `AsyncImage` / Coil inside this
 * composable to load real album cover URLs or animated video/Lottie posters.
 */
@Composable
fun MotionPosterArtwork(
    track: AppleTrack,
    animateMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val phase = if (animateMotion && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "posterMotion")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "posterPhase"
        )
        value
    } else {
        0.8f
    }

    val breatheScale by animateFloatAsState(
        targetValue = if (animateMotion && !reducedMotion) 1.055f else 1.0f,
        animationSpec = AppleFluidPhysics.artworkSettleSpring(reducedMotion),
        label = "posterBreathe"
    )

    val c0 = track.posterPalette.getOrElse(0) { Color(0xFF1A0F2E) }
    val c1 = track.posterPalette.getOrElse(1) { Color(0xFF8C1D56) }
    val c2 = track.posterPalette.getOrElse(2) { Color(0xFF233A75) }
    val c3 = track.posterPalette.getOrElse(3) { Color(0xFF0C0C12) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = breatheScale
                scaleY = breatheScale
                translationX = if (animateMotion && !reducedMotion) sin(phase) * 14f else 0f
                translationY = if (animateMotion && !reducedMotion) cos(phase * 0.7f) * 10f else 0f
            }
    ) {
        // Rich base vertical gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(c0, c1.copy(alpha = 0.92f), c2, c3)
            )
        )

        // Luminous floating glass orbs simulating editorial motion poster art
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(track.accentColor.copy(alpha = 0.82f), Color.Transparent),
                center = Offset(
                    x = w * (0.32f + 0.16f * sin(phase)),
                    y = h * (0.30f + 0.12f * cos(phase * 0.8f))
                ),
                radius = size.maxDimension * 0.62f
            ),
            radius = size.maxDimension * 0.62f,
            center = Offset(
                x = w * (0.32f + 0.16f * sin(phase)),
                y = h * (0.30f + 0.12f * cos(phase * 0.8f))
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.9f), Color.Transparent),
                center = Offset(
                    x = w * (0.74f + 0.14f * cos(phase * 0.9f)),
                    y = h * (0.48f + 0.14f * sin(phase * 0.7f))
                ),
                radius = size.maxDimension * 0.58f
            ),
            radius = size.maxDimension * 0.58f,
            center = Offset(
                x = w * (0.74f + 0.14f * cos(phase * 0.9f)),
                y = h * (0.48f + 0.14f * sin(phase * 0.7f))
            )
        )

        // Subtle glass prism ring accent in upper hero focal zone
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    track.accentColor.copy(alpha = 0.16f),
                    Color.Transparent
                )
            ),
            radius = size.minDimension * 0.34f,
            center = Offset(
                x = w * (0.5f + 0.05f * cos(phase)),
                y = h * (0.34f + 0.04f * sin(phase))
            )
        )
    }
}

/**
 * Compact Phone bottom chrome implementing the iOS 26 / Liquid Glass Apple Music
 * scroll-reactive morphing bottom bar + shrinking mini-player, adapted to Android
 * edge-to-edge NavigationBars insets.
 *
 * - At rest / scrolling up (`minimized = false`): Full floating mini-player (56dp) stacked
 *   above the full 5-tab Liquid Glass bottom navigation pill (64dp with labels).
 * - Scrolling down (`minimized = true`): Both bars morph smoothly with spring physics —
 *   the mini-player shrinks in height (56dp -> 44dp), thumbnail shrinks (38dp -> 30dp),
 *   subtitle & skip button crossfade out, and the bottom nav pill compacts (64dp -> 50dp,
 *   labels fade out) into a tight floating Liquid Glass dock.
 */
@Composable
fun MorphingPhoneBottomChrome(
    playerState: AppleMusicPlayerState,
    isMinimized: Boolean,
    onExpandPlayer: () -> Unit,
    onTabSelected: (AppleMusicTab) -> Unit,
    onMiniPlayerBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val reducedMotion = LocalReducedMotion.current
    val morphSpec = AppleFluidPhysics.morphChromeSpring<Float>(reducedMotion)
    val dpSpec = AppleFluidPhysics.morphChromeSpring<Dp>(reducedMotion)

    val minimizeFraction by animateFloatAsState(
        targetValue = if (isMinimized) 1f else 0f,
        animationSpec = morphSpec,
        label = "chromeMinimizeFraction"
    )

    val miniHeight by animateDpAsState(
        targetValue = if (isMinimized) AppleMusicDimens.miniPlayerShrunkHeight else AppleMusicDimens.miniPlayerCompactHeight,
        animationSpec = dpSpec,
        label = "miniHeight"
    )
    val miniHorizontalPadding by animateDpAsState(
        targetValue = if (isMinimized) 28.dp else 14.dp,
        animationSpec = dpSpec,
        label = "miniHorizontalPad"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isMinimized) AppleMusicDimens.miniPlayerThumbShrunk else AppleMusicDimens.miniPlayerThumbCompact,
        animationSpec = dpSpec,
        label = "miniThumbSize"
    )
    val navHeight by animateDpAsState(
        targetValue = if (isMinimized) AppleMusicDimens.navBarShrunkHeight else AppleMusicDimens.navBarExpandedHeight,
        animationSpec = dpSpec,
        label = "navHeight"
    )
    val navHorizontalPadding by animateDpAsState(
        targetValue = if (isMinimized) 32.dp else 14.dp,
        animationSpec = dpSpec,
        label = "navHorizontalPad"
    )

    // Hide underlying chrome cleanly as the shared-geometry player expands
    val overlayVisibility = (1f - AppleFluidPhysics.windowProgress(playerState.expandProgress.value, 0f, 0.18f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 10.dp)
            .graphicsLayer { alpha = overlayVisibility },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Shrinking Floating Liquid Glass Mini-Player
        val miniCorner = AppleFluidPhysics.lerpDp(AppleMusicRadii.playerSheet, 22.dp, minimizeFraction)
        val track = playerState.currentTrack
        val progress = (playerState.positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = miniHorizontalPadding)
                .height(miniHeight)
                .onGloballyPositioned { coords ->
                    onMiniPlayerBoundsChanged(coords.boundsInWindow())
                }
                .shadow(
                    elevation = AppleFluidPhysics.lerpDp(12.dp, 8.dp, minimizeFraction),
                    shape = RoundedCornerShape(miniCorner),
                    ambientColor = Color.Black.copy(alpha = 0.3f),
                    spotColor = Color.Black.copy(alpha = 0.3f)
                )
                .clip(RoundedCornerShape(miniCorner))
                .background(colors.materialChromeThick)
                .border(0.75.dp, colors.materialHairline, RoundedCornerShape(miniCorner))
                .clickable(onClick = onExpandPlayer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = AppleFluidPhysics.lerpDp(10.dp, 8.dp, minimizeFraction)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(RoundedCornerShape(AppleMusicRadii.m))
                ) {
                    MotionPosterArtwork(track = track, animateMotion = false)
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = track.title,
                        style = AppleMusicType.subtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (minimizeFraction < 0.85f) {
                        Text(
                            text = track.artist,
                            style = AppleMusicType.caption,
                            color = colors.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer {
                                alpha = (1f - minimizeFraction * 1.4f).coerceIn(0f, 1f)
                            }
                        )
                    }
                }

                // Play/Pause stays always accessible even when shrunk
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = playerState::togglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Skip Next gracefully collapses out when mini-player shrinks
                if (minimizeFraction < 0.85f) {
                    val skipAlpha = (1f - minimizeFraction * 1.4f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .size(AppleFluidPhysics.lerpDp(34.dp, 0.dp, minimizeFraction))
                            .graphicsLayer { alpha = skipAlpha }
                            .clip(CircleShape)
                            .clickable(onClick = playerState::skipNext),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Next AppleTrack",
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Thin live playback hairline along bottom edge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .background(colors.brandRed.copy(alpha = 0.85f))
            )
        }

        Spacer(modifier = Modifier.height(AppleFluidPhysics.lerpDp(AppleMusicDimens.miniPlayerToNavSpacing, 6.dp, minimizeFraction)))

        // 2. Morphing Liquid Glass Bottom Navigation Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = navHorizontalPadding)
                .height(navHeight)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(AppleMusicRadii.pill),
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(RoundedCornerShape(AppleMusicRadii.pill))
                .background(colors.materialChromeThick)
                .border(0.75.dp, colors.materialHairline, RoundedCornerShape(AppleMusicRadii.pill))
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppleMusicTab.entries.forEach { tab ->
                    val selected = tab == playerState.selectedTab
                    val tint = if (selected) colors.brandRed else colors.labelSecondary
                    val interaction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(AppleMusicRadii.pill))
                            .background(if (selected) colors.navActiveIndicator else Color.Transparent)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onTabSelected(tab) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(AppleFluidPhysics.lerpDp(24.dp, 22.dp, minimizeFraction))
                            )
                            if (minimizeFraction < 0.7f) {
                                Text(
                                    text = tab.label,
                                    style = AppleMusicType.navLabel,
                                    color = tint,
                                    maxLines = 1,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = (1f - minimizeFraction * 1.6f).coerceIn(0f, 1f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating dock mini-player used on Medium / Foldable Duo (`maxWidth = 420dp`)
 * and Expanded Tablet / iPad (`height = 64dp`, `maxWidth = 690dp`, `thumb = 40dp`).
 */
@Composable
fun AdaptiveDockMiniPlayer(
    playerState: AppleMusicPlayerState,
    isTabletSizing: Boolean,
    onExpandPlayer: () -> Unit,
    onMiniPlayerBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val height = if (isTabletSizing) AppleMusicDimens.miniPlayerTabletHeight else AppleMusicDimens.miniPlayerCompactHeight
    val maxWidth = if (isTabletSizing) AppleMusicDimens.miniPlayerTabletMaxWidth else AppleMusicDimens.miniPlayerDuoMaxWidth
    val thumbSize = if (isTabletSizing) AppleMusicDimens.miniPlayerThumbTablet else AppleMusicDimens.miniPlayerThumbCompact
    val track = playerState.currentTrack
    val progress = (playerState.positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val overlayVisibility = (1f - AppleFluidPhysics.windowProgress(playerState.expandProgress.value, 0f, 0.18f))

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .widthIn(max = maxWidth)
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { alpha = overlayVisibility }
            .onGloballyPositioned { coords ->
                onMiniPlayerBoundsChanged(coords.boundsInWindow())
            }
            .shadow(16.dp, RoundedCornerShape(AppleMusicRadii.xl))
            .clip(RoundedCornerShape(AppleMusicRadii.xl))
            .background(colors.materialChromeThick)
            .border(0.75.dp, colors.materialHairline, RoundedCornerShape(AppleMusicRadii.xl))
            .clickable(onClick = onExpandPlayer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(RoundedCornerShape(AppleMusicRadii.m))
            ) {
                MotionPosterArtwork(track = track, animateMotion = false)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = AppleMusicType.pageTitle,
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} — ${track.album}",
                    style = AppleMusicType.caption,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(if (isTabletSizing) 44.dp else 36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = playerState::togglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(if (isTabletSizing) 44.dp else 36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = playerState::skipNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = "Next",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress)
                .height(2.5.dp)
                .background(colors.brandRed)
        )
    }
}


// ============================================================================
// SECTION: LyricsAndQueueViews.kt
// ============================================================================
/**
 * Live syllable/word-synced karaoke lyrics view with Apple Music Sing morphing vocal
 * attenuation slider (78dp -> 156dp tall, 48dp -> 72dp wide, 12dp -> 24dp radius while dragging).
 */
@Composable
fun SyncedLyricsView(
    playerState: AppleMusicPlayerState,
    isLargeLayout: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val reducedMotion = LocalReducedMotion.current
    val track = playerState.currentTrack
    val lyrics = track.lyrics
    val listState = rememberLazyListState()

    val activeIndex = remember(playerState.positionMs, lyrics) {
        lyrics.indexOfLast { playerState.positionMs >= it.startMs }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIndex, track.id) {
        if (lyrics.isNotEmpty()) {
            listState.animateScrollToItem(
                index = (activeIndex - 1).coerceAtLeast(0)
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = if (isLargeLayout) 20.dp else 28.dp,
                end = if (playerState.singEnabled) 88.dp else 28.dp,
                top = 24.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(AppleMusicDimens.lyricsLineSpacing),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(lyrics, key = { _, line -> "${track.id}_${line.id}" }) { index, line ->
                val isActive = index == activeIndex
                val isPast = index < activeIndex
                LyricLineItem(
                    line = line,
                    positionMs = playerState.positionMs,
                    isActive = isActive,
                    isPast = isPast,
                    isLargeLayout = isLargeLayout,
                    reducedMotion = reducedMotion,
                    onSeekToLine = { playerState.seekTo(line.startMs) }
                )
            }
        }

        // Apple Music Sing Vocal Attenuation Morphing Slider (docked right)
        if (playerState.singEnabled) {
            AppleSingVocalSlider(
                vocalLevel = playerState.vocalLevel,
                onVocalLevelChange = { playerState.vocalLevel = it },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            )
        }
    }
}

@Composable
private fun LyricLineItem(
    line: AppleLyricLine,
    positionMs: Long,
    isActive: Boolean,
    isPast: Boolean,
    isLargeLayout: Boolean,
    reducedMotion: Boolean,
    onSeekToLine: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 0.96f,
        animationSpec = AppleFluidPhysics.defaultUiSpring(reducedMotion),
        label = "lyricScale"
    )
    val liftY by animateFloatAsState(
        targetValue = if (isActive) -4f else 0f,
        animationSpec = AppleFluidPhysics.defaultUiSpring(reducedMotion),
        label = "lyricLift"
    )

    val annotated = remember(line, positionMs, isActive, isPast) {
        buildAnnotatedString {
            line.words.forEachIndexed { idx, word ->
                val wordAlpha = when {
                    isPast -> 0.42f
                    !isActive -> 0.36f
                    positionMs >= word.endMs -> 0.96f
                    positionMs <= word.startMs -> 0.46f
                    else -> {
                        val frac = ((positionMs - word.startMs).toFloat() /
                            (word.endMs - word.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        AppleFluidPhysics.lerpFloat(0.46f, 0.98f, frac)
                    }
                }
                withStyle(SpanStyle(color = Color.White.copy(alpha = wordAlpha))) {
                    append(word.text)
                }
                if (idx < line.words.lastIndex) append(" ")
            }
        }
    }

    Text(
        text = annotated,
        style = if (isLargeLayout) AppleMusicType.syncedLyricLarge else AppleMusicType.syncedLyricCompact,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppleMusicRadii.lyricsRipple))
            .clickable(onClick = onSeekToLine)
            .padding(vertical = 4.dp, horizontal = 6.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY
                alpha = if (isActive) 1f else 0.85f
            }
    )
}

/**
 * Morphing vertical pill slider matching Apple Music v7.1.0 Sing vocal attenuation dimensions:
 * 48x78dp idle -> 72x156dp dragging, corner radius 12dp -> 24dp, with rubber-band stretch.
 */
@Composable
fun AppleSingVocalSlider(
    vocalLevel: Float,
    onVocalLevelChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var isDragging by remember { mutableStateOf(false) }
    var rubberOvershoot by remember { mutableFloatStateOf(0f) }

    val width by animateDpAsState(
        targetValue = if (isDragging) AppleMusicDimens.vocalSliderWidthDragging else AppleMusicDimens.vocalSliderWidthIdle,
        animationSpec = AppleFluidPhysics.morphChromeSpring<Dp>(reducedMotion),
        label = "singWidth"
    )
    val height by animateDpAsState(
        targetValue = if (isDragging) AppleMusicDimens.vocalSliderHeightDragging else AppleMusicDimens.vocalSliderHeightIdle,
        animationSpec = AppleFluidPhysics.morphChromeSpring<Dp>(reducedMotion),
        label = "singHeight"
    )
    val corner by animateDpAsState(
        targetValue = if (isDragging) 24.dp else 14.dp,
        animationSpec = AppleFluidPhysics.morphChromeSpring<Dp>(reducedMotion),
        label = "singCorner"
    )

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                translationY = AppleFluidPhysics.rubberBandOffset(rubberOvershoot, 90f)
            }
            .clip(RoundedCornerShape(corner))
            .background(Color.White.copy(alpha = 0.22f))
            .border(0.75.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(corner))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = {
                        isDragging = false
                        rubberOvershoot = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        rubberOvershoot = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        val delta = -dragAmount / size.height.coerceAtLeast(1)
                        val raw = vocalLevel + delta
                        if (raw < 0f || raw > 1f) {
                            rubberOvershoot += dragAmount * 0.4f
                        } else {
                            rubberOvershoot = 0f
                        }
                        onVocalLevelChange(raw.coerceIn(0f, 1f))
                    }
                )
            }
    ) {
        // Fill bar from bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(vocalLevel.coerceIn(0.08f, 1f))
                .background(Color.White.copy(alpha = 0.90f))
        )
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = "Sing Vocal Level",
            tint = if (vocalLevel > 0.45f) Color(0xFF1C1C1E) else Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .size(22.dp)
        )
    }
}

/**
 * Up Next Queue view with Shuffle / Repeat / Autoplay pill toggles and animated
 * 3-bar dancing equalizer indicator on the active track.
 */
@Composable
fun UpNextQueueView(
    playerState: AppleMusicPlayerState,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val queue = playerState.upNextTracks

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QueueModePill(
                icon = Icons.Rounded.Shuffle,
                label = "Shuffle",
                active = playerState.isShuffleEnabled,
                onClick = { playerState.isShuffleEnabled = !playerState.isShuffleEnabled },
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = Icons.Rounded.Repeat,
                label = "Repeat",
                active = playerState.isRepeatEnabled,
                onClick = { playerState.isRepeatEnabled = !playerState.isRepeatEnabled },
                modifier = Modifier.weight(1f)
            )
            QueueModePill(
                icon = Icons.Rounded.AllInclusive,
                label = "Autoplay",
                active = playerState.isAutoplayEnabled,
                onClick = { playerState.isAutoplayEnabled = !playerState.isAutoplayEnabled },
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "Playing Next",
            style = AppleMusicType.pageTitle,
            color = colors.playerVibrantPrimary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(queue, key = { _, t -> t.id }) { idx, track ->
                val isCurrent = idx == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppleMusicRadii.l))
                        .background(if (isCurrent) colors.playerVibrantQuaternary else Color.Transparent)
                        .clickable { playerState.selectTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(AppleMusicRadii.m))
                    ) {
                        MotionPosterArtwork(track = track, animateMotion = false)
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.42f)),
                                contentAlignment = Alignment.Center
                            ) {
                                DancingEqualizerBars(isPlaying = playerState.isPlaying)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = AppleMusicType.subtitle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.playerVibrantPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = AppleMusicType.caption,
                            color = colors.playerVibrantSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Reorder",
                        tint = colors.playerVibrantSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueModePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(AppleMusicRadii.l))
            .background(if (active) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFF1C1C1E) else Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Apple Music 3-bar dancing equalizer (`dancing_progress_bar_size = 16dp`,
 * `single_bar_width = 3dp`, `space_width = 1dp`).
 */
@Composable
fun DancingEqualizerBars(
    isPlaying: Boolean,
    color: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "eqBars")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    val heights = if (isPlaying && !reducedMotion) listOf(bar1, bar2, bar3) else listOf(0.35f, 0.55f, 0.35f)
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}


// ============================================================================
// SECTION: MotionPosterPlayer.kt
// ============================================================================
/**
 * Authentic Apple Music continuous shared-geometry Mini-Player <-> Full-Screen Motion Poster
 * overlay.
 *
 * Key motion mechanics (WWDC Fluid Interfaces):
 * - Container morphs directly from `playerState.miniPlayerBounds` (`16dp` rounded pill)
 *   to full screen (`0dp` corners), instead of a generic bottom sheet slide.
 * - Artwork flies and scales seamlessly from the 38dp mini-player thumbnail into the
 *   full-bleed edge-to-edge motion poster (`fillMaxSize()`).
 * - Mini-player controls crossfade out early (`0.0..0.24`), while full-bleed controls
 *   rise and fade in (`0.38..0.90`).
 * - Fully interruptible mid-flight with 1:1 vertical drag, WWDC momentum projection,
 *   and rubber-band resistance on overscroll.
 */
@Composable
fun AppleMusicPlayerOverlay(
    playerState: AppleMusicPlayerState,
    layoutClass: AdaptiveLayoutClass,
    modifier: Modifier = Modifier
) {
    val progress = playerState.expandProgress.value
    if (progress <= 0.002f) return

    val colors = LocalAppleMusicColors.current
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }

        // Fallback origin near bottom if bounds haven't been measured yet
        val originRect = remember(playerState.miniPlayerBounds, screenWidthPx, screenHeightPx) {
            if (playerState.miniPlayerBounds != Rect.Zero) {
                playerState.miniPlayerBounds
            } else {
                val pad = with(density) { 16.dp.toPx() }
                val h = with(density) { 56.dp.toPx() }
                val bottom = screenHeightPx - with(density) { 96.dp.toPx() }
                Rect(pad, bottom - h, screenWidthPx - pad, bottom)
            }
        }

        // Interpolated container geometry from mini-player bounds -> full screen
        val currentLeft = AppleFluidPhysics.lerpFloat(originRect.left, 0f, progress)
        val currentTop = AppleFluidPhysics.lerpFloat(originRect.top, 0f, progress)
        val currentWidthPx = AppleFluidPhysics.lerpFloat(originRect.width, screenWidthPx, progress)
        val currentHeightPx = AppleFluidPhysics.lerpFloat(originRect.height, screenHeightPx, progress)

        // Subtle rounded corners during drag-dismissal (like iOS/Apple Music sheet peel)
        val cornerDp = when {
            progress >= 0.995f -> 0.dp
            progress > 0.72f -> AppleFluidPhysics.lerpDp(28.dp, 0.dp, (progress - 0.72f) / 0.28f)
            else -> AppleFluidPhysics.lerpDp(AppleMusicRadii.playerSheet, 28.dp, progress / 0.72f)
        }

        // Scrim dimming behind the expanding container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (progress * 0.56f).coerceIn(0f, 0.56f)))
        )

        // Morphing Container
        val widthDp = with(density) { currentWidthPx.toDp() }
        val heightDp = with(density) { currentHeightPx.toDp() }
        val isSplitPane = layoutClass != AdaptiveLayoutClass.COMPACT_PHONE

        Box(
            modifier = Modifier
                .offset { IntOffset(currentLeft.roundToInt(), currentTop.roundToInt()) }
                .size(width = widthDp, height = heightDp)
                .shadow(
                    elevation = AppleFluidPhysics.lerpDp(12.dp, 24.dp, progress),
                    shape = RoundedCornerShape(cornerDp)
                )
                .clip(RoundedCornerShape(cornerDp))
                .background(Color(0xFF101012))
                .pointerInput(screenHeightPx, reducedMotion) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                            scope.launch { playerState.expandProgress.stop() }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val deltaProgress = -dragAmount / (screenHeightPx * 0.72f).coerceAtLeast(1f)
                            val raw = playerState.expandProgress.value + deltaProgress
                            val damped = when {
                                raw > 1f -> 1f + AppleFluidPhysics.rubberBandOffset(raw - 1f, 0.12f)
                                raw < 0f -> 0f
                                else -> raw
                            }
                            scope.launch { playerState.expandProgress.snapTo(damped) }
                        },
                        onDragEnd = {
                            val vy = velocityTracker.calculateVelocity().y // +down, -up
                            val projectedOffsetPx = AppleFluidPhysics.projectMomentum(vy, 0.994f)
                            val projectedProgress = playerState.expandProgress.value - (projectedOffsetPx / screenHeightPx)
                            val target = if (projectedProgress < 0.52f || vy > 1350f) 0f else 1f
                            val normalizedVelocity = (-vy / screenHeightPx).coerceIn(-6f, 6f)
                            scope.launch {
                                playerState.expandProgress.animateTo(
                                    targetValue = target,
                                    animationSpec = AppleFluidPhysics.momentumFlickSpring(reducedMotion),
                                    initialVelocity = normalizedVelocity
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                val target = if (playerState.expandProgress.value > 0.5f) 1f else 0f
                                playerState.expandProgress.animateTo(
                                    targetValue = target,
                                    animationSpec = AppleFluidPhysics.momentumFlickSpring(reducedMotion)
                                )
                            }
                        }
                    )
                }
        ) {
            // Layer 1: Dynamic AGSL / Radial Color Mesh (visible behind Lyrics, Queue, and lower scrim)
            AppleMotionMeshBackground(
                palette = playerState.currentTrack.posterPalette,
                isPlaying = playerState.isPlaying,
                modifier = Modifier.fillMaxSize()
            )

            // Layer 2: Full-Bleed Edge-to-Edge Motion Poster (flies from mini thumbnail -> full page)
            val posterAlpha by animateFloatAsState(
                targetValue = if (playerState.playerMode == PlayerViewMode.ARTWORK || isSplitPane) 1f else 0.14f,
                animationSpec = AppleFluidPhysics.defaultUiSpring(reducedMotion),
                label = "posterModeAlpha"
            )

            if (!isSplitPane) {
                // Compact Phone: Full-bleed edge-to-edge vertical motion poster
                FullBleedMotionPosterLayer(
                    playerState = playerState,
                    expandProgress = progress,
                    posterAlpha = posterAlpha
                )
            }

            // Layer 3: Early-fading mini-player ghost content (0.0 -> 0.24) for zero visual pop
            val miniFade = 1f - AppleFluidPhysics.windowProgress(progress, 0.0f, 0.24f)
            if (miniFade > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 10.dp)
                        .graphicsLayer { alpha = miniFade },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(AppleMusicRadii.m))
                    ) {
                        MotionPosterArtwork(track = playerState.currentTrack, animateMotion = false)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = playerState.currentTrack.title,
                        style = AppleMusicType.subtitle.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Layer 4: Full-Screen Player Chrome (staggered entrance 0.36 -> 0.92)
            val controlsProgress = AppleFluidPhysics.windowProgress(progress, 0.36f, 0.92f)
            if (controlsProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = controlsProgress
                            translationY = (1f - controlsProgress) * 44f
                        }
                ) {
                    if (isSplitPane) {
                        SplitPaneNowPlayingContent(
                            playerState = playerState,
                            onCollapse = {
                                scope.launch {
                                    playerState.expandProgress.animateTo(
                                        0f,
                                        AppleFluidPhysics.momentumFlickSpring(reducedMotion)
                                    )
                                }
                            }
                        )
                    } else {
                        CompactFullBleedNowPlayingContent(
                            playerState = playerState,
                            onCollapse = {
                                scope.launch {
                                    playerState.expandProgress.animateTo(
                                        0f,
                                        AppleFluidPhysics.momentumFlickSpring(reducedMotion)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-bleed edge-to-edge Motion Poster canvas with authentic Apple Music v7.1.0
 * vertical legibility scrims transitioning smoothly from crystal-clear poster hero
 * into the `#B3171717` / palette-tinted control dock.
 */
@Composable
private fun FullBleedMotionPosterLayer(
    playerState: AppleMusicPlayerState,
    expandProgress: Float,
    posterAlpha: Float
) {
    val colors = LocalAppleMusicColors.current
    val track = playerState.currentTrack

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = posterAlpha * AppleFluidPhysics.windowProgress(expandProgress, 0.06f, 0.55f)
            }
    ) {
        // Full-page edge-to-edge animated motion poster
        MotionPosterArtwork(
            track = track,
            animateMotion = playerState.isPlaying && playerState.playerMode == PlayerViewMode.ARTWORK,
            modifier = Modifier.fillMaxSize()
        )

        // Top subtle status-bar legibility scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent)
                    )
                )
        )

        // Bottom layered legibility scrim over lower 52% of full-bleed motion poster
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.28f to track.posterPalette.last().copy(alpha = 0.52f),
                        0.62f to colors.playerLegibilityBase.copy(alpha = 0.86f),
                        1.0f to track.posterPalette.last().copy(alpha = 0.96f)
                    )
                )
        )
    }
}

@Composable
private fun CompactFullBleedNowPlayingContent(
    playerState: AppleMusicPlayerState,
    onCollapse: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val track = playerState.currentTrack

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Grabber Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onCollapse)
                .padding(top = 8.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.42f))
            )
        }

        AnimatedContent(
            targetState = playerState.playerMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f),
            label = "playerModeContent"
        ) { mode ->
            when (mode) {
                PlayerViewMode.ARTWORK -> {
                    // Upper space showcases the unobstructed Full-Bleed Motion Poster!
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        TrackMetadataRow(playerState = playerState)
                        Spacer(modifier = Modifier.height(14.dp))
                        LiquidPillScrubber(playerState = playerState)
                        Spacer(modifier = Modifier.height(18.dp))
                        TransportControlsRow(playerState = playerState)
                        Spacer(modifier = Modifier.height(22.dp))
                        LiquidVolumeBar(playerState = playerState)
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                PlayerViewMode.LYRICS -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CompactHeaderBar(playerState = playerState, onCollapse = onCollapse)
                        SyncedLyricsView(
                            playerState = playerState,
                            isLargeLayout = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                PlayerViewMode.QUEUE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        CompactHeaderBar(playerState = playerState, onCollapse = onCollapse)
                        UpNextQueueView(
                            playerState = playerState,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Bottom Mode Dock: Lyrics | Sing (when in Lyrics) | Cast/AirPlay | Up Next Queue
        NowPlayingBottomDock(playerState = playerState)
    }
}

/**
 * Split-pane Now Playing used on Medium / Foldable Duo and Expanded Tablet / iPad:
 * Left pane = full-bleed framed Motion Poster + Metadata + Transport.
 * Right pane = Live Syllable-Synced Lyrics or Up Next Queue (always visible side-by-side).
 */
@Composable
private fun SplitPaneNowPlayingContent(
    playerState: AppleMusicPlayerState,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onCollapse),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize Player",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            NowPlayingBottomDock(playerState = playerState, compactInline = true)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Left Pane: Full-bleed Motion Poster card + Controls
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(AppleMusicRadii.xxl))
                        .border(0.75.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(AppleMusicRadii.xxl))
                ) {
                    MotionPosterArtwork(
                        track = playerState.currentTrack,
                        animateMotion = playerState.isPlaying,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 12.dp)
                    ) {
                        TrackMetadataRow(playerState = playerState)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                LiquidPillScrubber(playerState = playerState)
                Spacer(modifier = Modifier.height(14.dp))
                TransportControlsRow(playerState = playerState)
                Spacer(modifier = Modifier.height(14.dp))
                LiquidVolumeBar(playerState = playerState)
            }

            // Right Pane: Always-accessible Lyrics or Queue
            Box(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(AppleMusicRadii.xxl))
                    .background(Color.Black.copy(alpha = 0.24f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(AppleMusicRadii.xxl))
            ) {
                if (playerState.playerMode == PlayerViewMode.QUEUE) {
                    UpNextQueueView(playerState = playerState)
                } else {
                    SyncedLyricsView(playerState = playerState, isLargeLayout = true)
                }
            }
        }
    }
}

@Composable
private fun CompactHeaderBar(
    playerState: AppleMusicPlayerState,
    onCollapse: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val track = playerState.currentTrack
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(AppleMusicRadii.l))
                .clickable { playerState.playerMode = PlayerViewMode.ARTWORK }
        ) {
            MotionPosterArtwork(track = track, animateMotion = false)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AppleMusicType.pageTitle,
                color = colors.playerVibrantPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = AppleMusicType.subtitle,
                color = colors.playerVibrantSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.playerVibrantTertiary)
                .clickable(onClick = onCollapse),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TrackMetadataRow(playerState: AppleMusicPlayerState) {
    val colors = LocalAppleMusicColors.current
    val track = playerState.currentTrack
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AppleMusicType.sectionTitle,
                color = colors.playerVibrantPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = AppleMusicType.toolbarTitle.copy(fontWeight = FontWeight.Normal),
                color = colors.playerVibrantSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.playerVibrantTertiary)
                .clickable { playerState.isFavorite = !playerState.isFavorite },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playerState.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = "Favorite",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.playerVibrantTertiary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "More",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Apple Music liquid pill scrubber (`minimal_seekbar_height = 7dp`, expanding smoothly
 * to `11dp` while scrubbing with tabular timestamps & centered Lossless/Dolby Atmos badge).
 */
@Composable
fun LiquidPillScrubber(
    playerState: AppleMusicPlayerState,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    val reducedMotion = LocalReducedMotion.current
    val track = playerState.currentTrack
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = (playerState.positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val shownFraction = if (isScrubbing) scrubFraction else liveFraction

    val barHeight by animateDpAsState(
        targetValue = if (isScrubbing) AppleMusicDimens.seekBarActiveHeight else AppleMusicDimens.seekBarHeight,
        animationSpec = AppleFluidPhysics.morphChromeSpring(reducedMotion),
        label = "scrubberHeight"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(track.id) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        playerState.seekTo((frac * track.durationMs).toLong())
                    }
                }
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            scrubFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            playerState.seekTo((scrubFraction * track.durationMs).toLong())
                            isScrubbing = false
                        },
                        onDragCancel = { isScrubbing = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(colors.playerVibrantTertiary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(shownFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(if (isScrubbing) Color.White else colors.playerVibrantPrimary)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val currentMs = if (isScrubbing) (scrubFraction * track.durationMs).toLong() else playerState.positionMs
            val remainingMs = (track.durationMs - currentMs).coerceAtLeast(0L)

            Text(
                text = formatDurationMs(currentMs),
                style = AppleMusicType.tabularTimestamp,
                color = colors.playerVibrantSecondary
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.playerVibrantQuaternary)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = track.audioBadge,
                    style = AppleMusicType.navLabel.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.playerVibrantSecondary
                )
            }

            Text(
                text = "-${formatDurationMs(remainingMs)}",
                style = AppleMusicType.tabularTimestamp,
                color = colors.playerVibrantSecondary
            )
        }
    }
}

@Composable
private fun TransportControlsRow(playerState: AppleMusicPlayerState) {
    val colors = LocalAppleMusicColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = AppleMusicDimens.skipButtonWidth, height = AppleMusicDimens.skipButtonHeight)
                .clip(CircleShape)
                .clickable(onClick = playerState::skipPrevious),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FastRewind,
                contentDescription = "Previous",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(38.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(AppleMusicDimens.playButtonSize)
                .clip(CircleShape)
                .clickable(onClick = playerState::togglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(52.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(width = AppleMusicDimens.skipButtonWidth, height = AppleMusicDimens.skipButtonHeight)
                .clip(CircleShape)
                .clickable(onClick = playerState::skipNext),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = "Next",
                tint = colors.playerVibrantPrimary,
                modifier = Modifier.size(38.dp)
            )
        }
    }
}

@Composable
private fun LiquidVolumeBar(playerState: AppleMusicPlayerState) {
    val colors = LocalAppleMusicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VolumeDown,
            contentDescription = "Volume Down",
            tint = colors.playerVibrantSecondary,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        playerState.volumeLevel = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        playerState.volumeLevel = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.playerVibrantTertiary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(playerState.volumeLevel)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(colors.playerVibrantPrimary)
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = "Volume Up",
            tint = colors.playerVibrantSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun NowPlayingBottomDock(
    playerState: AppleMusicPlayerState,
    compactInline: Boolean = false
) {
    val colors = LocalAppleMusicColors.current
    Row(
        modifier = if (compactInline) {
            Modifier
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 42.dp, vertical = 12.dp)
        },
        horizontalArrangement = if (compactInline) Arrangement.spacedBy(12.dp) else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockToggleButton(
            icon = Icons.Rounded.FormatQuote,
            contentDescription = "Lyrics",
            active = playerState.playerMode == PlayerViewMode.LYRICS,
            onClick = {
                playerState.playerMode = if (playerState.playerMode == PlayerViewMode.LYRICS) {
                    PlayerViewMode.ARTWORK
                } else {
                    PlayerViewMode.LYRICS
                }
            }
        )

        if (playerState.playerMode == PlayerViewMode.LYRICS) {
            DockToggleButton(
                icon = Icons.Rounded.Mic,
                contentDescription = "Apple Music Sing",
                active = playerState.singEnabled,
                onClick = { playerState.singEnabled = !playerState.singEnabled }
            )
        }

        DockToggleButton(
            icon = Icons.Rounded.Cast,
            contentDescription = "Audio Output",
            active = false,
            onClick = {}
        )

        DockToggleButton(
            icon = Icons.Rounded.QueueMusic,
            contentDescription = "Up Next Queue",
            active = playerState.playerMode == PlayerViewMode.QUEUE,
            onClick = {
                playerState.playerMode = if (playerState.playerMode == PlayerViewMode.QUEUE) {
                    PlayerViewMode.ARTWORK
                } else {
                    PlayerViewMode.QUEUE
                }
            }
        )
    }
}

@Composable
private fun DockToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color.White.copy(alpha = 0.88f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF1C1C1E) else colors.playerVibrantSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}


// ============================================================================
// SECTION: AdaptiveAppleMusicApp.kt
// ============================================================================
/**
 * Root entry point for the adaptive Apple Music Jetpack Compose experience.
 *
 * Adapts automatically across Android WindowSizeClass breakpoints while keeping
 * tokens, playback state, and fluid motion physics 100% consistent:
 * - Compact Phone (< 600dp): Collapsing top bar + Morphing Liquid Glass bottom bar &
 *   shrinking mini-player + Full-bleed Motion Poster shared-geometry transition.
 * - Medium / Foldable Duo (600dp - 839dp): Translucent Navigation Rail + 2-column grid +
 *   420dp centered floating mini-player + split-pane Now Playing.
 * - Expanded Tablet / iPad (840dp - 1199dp): Floating iPad-style top tab pill + collapsible
 *   sidebar + 3-column editorial grid + 64dp floating dock mini-player (690dp max width).
 * - Large Desktop / Mac (>= 1200dp): Persistent 240dp left sidebar + unified top macOS
 *   transport/LCD bar + 4-column editorial grid + slide-over 360dp Lyrics/Queue inspector.
 */
@Composable
fun AdaptiveAppleMusicApp(
    modifier: Modifier = Modifier,
    initialDarkTheme: Boolean = true,
    playerState: AppleMusicPlayerState = remember { AppleMusicPlayerState() }
) {
    var darkTheme by remember { mutableStateOf(initialDarkTheme) }

    // Live playback ticker (100ms precision for smooth karaoke word sweep)
    LaunchedEffect(playerState.isPlaying, playerState.currentIndex) {
        while (playerState.isPlaying) {
            delay(100L)
            playerState.tick(100L)
        }
    }

    AppleMusicTheme(darkTheme = darkTheme) {
        val colors = LocalAppleMusicColors.current
        val reducedMotion = LocalReducedMotion.current
        val scope = rememberCoroutineScope()

        val expandPlayer: () -> Unit = {
            scope.launch {
                playerState.expandProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = AppleFluidPhysics.momentumFlickSpring(reducedMotion)
                )
            }
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
        ) {
            val layoutClass = AdaptiveLayoutClass.fromWidth(maxWidth)
            val expandProgress = playerState.expandProgress.value

            // Background app scales subtly (1.0 -> 0.94) & rounds corners behind expanding player
            val backgroundScale = AppleFluidPhysics.lerpFloat(1f, 0.94f, expandProgress)
            val backgroundCorner = AppleFluidPhysics.lerpDp(0.dp, 24.dp, expandProgress)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = backgroundScale
                        scaleY = backgroundScale
                    }
                    .clip(RoundedCornerShape(backgroundCorner))
            ) {
                when (layoutClass) {
                    AdaptiveLayoutClass.COMPACT_PHONE -> CompactPhoneLayout(
                        playerState = playerState,
                        isDarkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        onExpandPlayer = expandPlayer
                    )

                    AdaptiveLayoutClass.MEDIUM_DUO -> FoldableDuoLayout(
                        playerState = playerState,
                        isDarkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        onExpandPlayer = expandPlayer
                    )

                    AdaptiveLayoutClass.EXPANDED_IPAD -> TabletIpadLayout(
                        playerState = playerState,
                        isDarkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        onExpandPlayer = expandPlayer
                    )

                    AdaptiveLayoutClass.DESKTOP_MAC -> DesktopMacLayout(
                        playerState = playerState,
                        isDarkTheme = darkTheme,
                        onToggleTheme = { darkTheme = !darkTheme },
                        onExpandPlayer = expandPlayer
                    )
                }
            }

            // Continuous Shared-Geometry Full-Bleed Motion Poster Player Overlay
            AppleMusicPlayerOverlay(
                playerState = playerState,
                layoutClass = layoutClass
            )
        }
    }
}

// =============================================================================
// 1. COMPACT PHONE (< 600dp): Collapsing Top Bar + Morphing Bottom Chrome
// =============================================================================
@Composable
private fun CompactPhoneLayout(
    playerState: AppleMusicPlayerState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExpandPlayer: () -> Unit
) {
    val coordinator = rememberAppleMusicScrollCoordinator()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(coordinator.nestedScrollConnection)
    ) {
        EditorialCatalogFeed(
            playerState = playerState,
            columns = 1,
            topContentPadding = 104.dp,
            bottomContentPadding = 168.dp,
            onTrackClick = { track ->
                playerState.selectTrack(track)
                onExpandPlayer()
            }
        )

        CollapsingAppleHeader(
            title = playerState.selectedTab.label,
            coordinator = coordinator,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        MorphingPhoneBottomChrome(
            playerState = playerState,
            isMinimized = coordinator.isChromeMinimized,
            onExpandPlayer = onExpandPlayer,
            onTabSelected = { tab ->
                playerState.selectedTab = tab
                coordinator.reset()
            },
            onMiniPlayerBoundsChanged = { playerState.miniPlayerBounds = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

// =============================================================================
// 2. MEDIUM / FOLDABLE DUO (600dp - 839dp): Translucent Rail + 2-Col + 420dp Dock
// =============================================================================
@Composable
private fun FoldableDuoLayout(
    playerState: AppleMusicPlayerState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExpandPlayer: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val coordinator = rememberAppleMusicScrollCoordinator()

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Translucent Navigation Rail
        Column(
            modifier = Modifier
                .width(AppleMusicDimens.duoRailWidth)
                .fillMaxHeight()
                .background(colors.materialChrome)
                .border(0.5.dp, colors.separatorTranslucent)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppleMusicTab.entries.forEach { tab ->
                val selected = tab == playerState.selectedTab
                val tint = if (selected) colors.brandRed else colors.labelSecondary
                Column(
                    modifier = Modifier
                        .size(width = 64.dp, height = 56.dp)
                        .clip(RoundedCornerShape(AppleMusicRadii.xl))
                        .background(if (selected) colors.navActiveIndicator else Color.Transparent)
                        .clickable {
                            playerState.selectedTab = tab
                            coordinator.reset()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(tab.icon(), contentDescription = tab.label, tint = tint, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(tab.label, style = AppleMusicType.navLabel, color = tint, maxLines = 1)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .nestedScroll(coordinator.nestedScrollConnection)
        ) {
            EditorialCatalogFeed(
                playerState = playerState,
                columns = 2,
                topContentPadding = 104.dp,
                bottomContentPadding = 110.dp,
                onTrackClick = { track ->
                    playerState.selectTrack(track)
                    onExpandPlayer()
                }
            )

            CollapsingAppleHeader(
                title = playerState.selectedTab.label,
                coordinator = coordinator,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            AdaptiveDockMiniPlayer(
                playerState = playerState,
                isTabletSizing = false,
                onExpandPlayer = onExpandPlayer,
                onMiniPlayerBoundsChanged = { playerState.miniPlayerBounds = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

// =============================================================================
// 3. EXPANDED TABLET / iPAD (840dp - 1199dp): Floating Top Tab Pill + Collapsible Sidebar + 64dp Dock
// =============================================================================
@Composable
private fun TabletIpadLayout(
    playerState: AppleMusicPlayerState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExpandPlayer: () -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val coordinator = rememberAppleMusicScrollCoordinator()

    Row(modifier = Modifier.fillMaxSize()) {
        // Collapsible iPad Sidebar Drawer
        AnimatedVisibility(
            visible = playerState.isIpadSidebarOpen,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            AppleMusicSidebar(
                playerState = playerState,
                onTabSelected = {
                    playerState.selectedTab = it
                    coordinator.reset()
                }
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .nestedScroll(coordinator.nestedScrollConnection)
        ) {
            EditorialCatalogFeed(
                playerState = playerState,
                columns = 3,
                topContentPadding = 118.dp,
                bottomContentPadding = 118.dp,
                onTrackClick = { track ->
                    playerState.selectTrack(track)
                    onExpandPlayer()
                }
            )

            // iPad-style Floating Top Tab Pill (collapses smoothly on scroll down)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = coordinator.headerOffsetPx
                        alpha = AppleFluidPhysics.lerpFloat(0.2f, 1f, coordinator.headerVisibleFraction)
                    }
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colors.materialChromeThick)
                        .border(0.75.dp, colors.materialHairline, CircleShape)
                        .clickable { playerState.isIpadSidebarOpen = !playerState.isIpadSidebarOpen },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Sidebar", tint = colors.brandRed)
                }

                // Centered iPad Floating Capsule Tab Switcher
                Row(
                    modifier = Modifier
                        .shadow(12.dp, RoundedCornerShape(AppleMusicRadii.pill))
                        .clip(RoundedCornerShape(AppleMusicRadii.pill))
                        .background(colors.materialChromeThick)
                        .border(0.75.dp, colors.materialHairline, RoundedCornerShape(AppleMusicRadii.pill))
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppleMusicTab.entries.forEach { tab ->
                        val selected = tab == playerState.selectedTab
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppleMusicRadii.pill))
                                .background(if (selected) colors.navActiveIndicator else Color.Transparent)
                                .clickable {
                                    playerState.selectedTab = tab
                                    coordinator.reset()
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon(),
                                contentDescription = tab.label,
                                tint = if (selected) colors.brandRed else colors.labelSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label,
                                style = AppleMusicType.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) colors.brandRed else colors.labelPrimary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colors.materialChromeThick)
                        .border(0.75.dp, colors.materialHairline, CircleShape)
                        .clickable(onClick = onToggleTheme),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Theme",
                        tint = colors.labelPrimary
                    )
                }
            }

            // iPad 64dp Floating Dock Mini-Player (690dp max width)
            AdaptiveDockMiniPlayer(
                playerState = playerState,
                isTabletSizing = true,
                onExpandPlayer = onExpandPlayer,
                onMiniPlayerBoundsChanged = { playerState.miniPlayerBounds = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

// =============================================================================
// 4. LARGE DESKTOP / MAC (>= 1200dp): Persistent Sidebar + Top LCD Bar + Right Inspector
// =============================================================================
@Composable
private fun DesktopMacLayout(
    playerState: AppleMusicPlayerState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExpandPlayer: () -> Unit
) {
    val colors = LocalAppleMusicColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Unified macOS Apple Music Top Transport & LCD Now Playing Bar
        MacTopTransportBar(
            playerState = playerState,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onExpandPlayer = onExpandPlayer,
            onLcdBoundsChanged = { playerState.miniPlayerBounds = it }
        )

        Row(modifier = Modifier.weight(1f)) {
            // Persistent 240dp Translucent Sidebar
            AppleMusicSidebar(
                playerState = playerState,
                onTabSelected = { playerState.selectedTab = it }
            )

            // Main 4-column Editorial Content Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                EditorialCatalogFeed(
                    playerState = playerState,
                    columns = 4,
                    topContentPadding = 24.dp,
                    bottomContentPadding = 32.dp,
                    onTrackClick = { track -> playerState.selectTrack(track) }
                )
            }

            // Animated Slide-Over Right-Hand Lyrics / Up Next Inspector Drawer
            AnimatedVisibility(
                visible = playerState.isMacInspectorOpen,
                enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .width(AppleMusicDimens.macInspectorWidth)
                        .fillMaxHeight()
                        .border(0.5.dp, colors.separatorTranslucent)
                ) {
                    AppleMotionMeshBackground(
                        palette = playerState.currentTrack.posterPalette,
                        isPlaying = playerState.isPlaying
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.36f))
                    )
                    if (playerState.playerMode == PlayerViewMode.QUEUE) {
                        UpNextQueueView(playerState = playerState)
                    } else {
                        SyncedLyricsView(playerState = playerState, isLargeLayout = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun MacTopTransportBar(
    playerState: AppleMusicPlayerState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onExpandPlayer: () -> Unit,
    onLcdBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit
) {
    val colors = LocalAppleMusicColors.current
    val track = playerState.currentTrack
    val progress = (playerState.positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.materialChromeThick)
            .statusBarsPadding()
            .height(AppleMusicDimens.macTopBarHeight)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Transport Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FastRewind,
                contentDescription = "Previous",
                tint = colors.labelPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = playerState::skipPrevious)
                    .padding(3.dp)
            )
            Icon(
                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play Pause",
                tint = colors.labelPrimary,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = playerState::togglePlayPause)
                    .padding(3.dp)
            )
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = "Next",
                tint = colors.labelPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = playerState::skipNext)
                    .padding(3.dp)
            )
        }

        // Center: macOS LCD AppleTrack & Progress Pill (click to launch full-bleed Motion Poster)
        Box(
            modifier = Modifier
                .width(440.dp)
                .height(42.dp)
                .onGloballyPositioned { onLcdBoundsChanged(it.boundsInWindow()) }
                .clip(RoundedCornerShape(AppleMusicRadii.m))
                .background(colors.fillTertiary)
                .border(0.5.dp, colors.materialHairline, RoundedCornerShape(AppleMusicRadii.m))
                .clickable(onClick = onExpandPlayer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(AppleMusicRadii.s))
                ) {
                    MotionPosterArtwork(track = track, animateMotion = false)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = AppleMusicType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} — ${track.album}",
                        style = AppleMusicType.navLabel,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${formatDurationMs(playerState.positionMs)} / ${formatDurationMs(track.durationMs)}",
                    style = AppleMusicType.tabularTimestamp,
                    color = colors.labelSecondary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "Full-Screen Motion Poster",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .background(colors.brandRed)
            )
        }

        // Right: Volume, Lyrics/Queue Inspector Toggles, Theme Toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(colors.fillPrimary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(playerState.volumeLevel)
                        .fillMaxHeight()
                        .background(colors.labelPrimary)
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (playerState.isMacInspectorOpen && playerState.playerMode != PlayerViewMode.QUEUE)
                            colors.brandRed.copy(alpha = 0.2f) else Color.Transparent
                    )
                    .clickable {
                        if (playerState.isMacInspectorOpen && playerState.playerMode == PlayerViewMode.LYRICS) {
                            playerState.isMacInspectorOpen = false
                        } else {
                            playerState.playerMode = PlayerViewMode.LYRICS
                            playerState.isMacInspectorOpen = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.FormatQuote,
                    contentDescription = "Lyrics Inspector",
                    tint = if (playerState.isMacInspectorOpen && playerState.playerMode != PlayerViewMode.QUEUE)
                        colors.brandRed else colors.labelPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (playerState.isMacInspectorOpen && playerState.playerMode == PlayerViewMode.QUEUE)
                            colors.brandRed.copy(alpha = 0.2f) else Color.Transparent
                    )
                    .clickable {
                        if (playerState.isMacInspectorOpen && playerState.playerMode == PlayerViewMode.QUEUE) {
                            playerState.isMacInspectorOpen = false
                        } else {
                            playerState.playerMode = PlayerViewMode.QUEUE
                            playerState.isMacInspectorOpen = true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.QueueMusic,
                    contentDescription = "Queue Inspector",
                    tint = if (playerState.isMacInspectorOpen && playerState.playerMode == PlayerViewMode.QUEUE)
                        colors.brandRed else colors.labelPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.fillTertiary)
                    .clickable(onClick = onToggleTheme),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Theme",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun AppleMusicSidebar(
    playerState: AppleMusicPlayerState,
    onTabSelected: (AppleMusicTab) -> Unit
) {
    val colors = LocalAppleMusicColors.current
    Column(
        modifier = Modifier
            .width(AppleMusicDimens.macSidebarWidth)
            .fillMaxHeight()
            .background(colors.materialChrome)
            .border(0.5.dp, colors.separatorTranslucent)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Apple Music",
            style = AppleMusicType.caption.copy(fontWeight = FontWeight.Bold),
            color = colors.labelSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
        AppleMusicTab.entries.forEach { tab ->
            val selected = tab == playerState.selectedTab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppleMusicRadii.l))
                    .background(if (selected) colors.navActiveIndicator else Color.Transparent)
                    .clickable { onTabSelected(tab) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = tab.icon(),
                    contentDescription = tab.label,
                    tint = if (selected) colors.brandRed else colors.brandRed.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.label,
                    style = AppleMusicType.subtitle.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = colors.labelPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Playlists",
            style = AppleMusicType.caption.copy(fontWeight = FontWeight.Bold),
            color = colors.labelSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
        listOf("Spatial Audio Essentials", "Midnight Focus", "Lossless Reference", "Replay 2026").forEach { name ->
            Text(
                text = name,
                style = AppleMusicType.subtitle,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppleMusicRadii.m))
                    .clickable {}
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

// =============================================================================
// SHARED EDITORIAL CONTENT FEED (Adapts 1 -> 2 -> 3 -> 4 columns cleanly)
// =============================================================================
@Composable
private fun EditorialCatalogFeed(
    playerState: AppleMusicPlayerState,
    columns: Int,
    topContentPadding: androidx.compose.ui.unit.Dp,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    onTrackClick: (AppleTrack) -> Unit
) {
    val colors = LocalAppleMusicColors.current

    if (columns == 1) {
        LazyColumn(
            contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "hero-carousel") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Top Picks for You",
                        style = AppleMusicType.sectionTitle,
                        color = colors.labelPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(playerState.catalog, key = { it.id }) { track ->
                            EditorialHeroPosterCard(
                                track = track,
                                isPlayingCurrent = playerState.currentTrack.id == track.id && playerState.isPlaying,
                                onClick = { onTrackClick(track) },
                                modifier = Modifier.width(268.dp)
                            )
                        }
                    }
                }
            }

            items(playerState.shelves, key = { it.id }) { shelf ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            text = shelf.title,
                            style = AppleMusicType.sectionTitle,
                            color = colors.labelPrimary
                        )
                        Text(
                            text = shelf.subtitle,
                            style = AppleMusicType.caption,
                            color = colors.labelSecondary
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val tracks = shelf.trackIds.mapNotNull { id -> playerState.catalog.find { it.id == id } }
                        items(tracks, key = { "${shelf.id}_${it.id}" }) { track ->
                            AlbumSquareCard(
                                track = track,
                                isPlayingCurrent = playerState.currentTrack.id == track.id && playerState.isPlaying,
                                onClick = { onTrackClick(track) },
                                modifier = Modifier.width(156.dp)
                            )
                        }
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = topContentPadding,
                bottom = bottomContentPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "grid-hero-header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = playerState.selectedTab.label,
                        style = AppleMusicType.largeHeader,
                        color = colors.labelPrimary
                    )
                    Text(
                        text = "Spatial Audio & Full-Bleed Motion Artwork",
                        style = AppleMusicType.subtitle,
                        color = colors.labelSecondary
                    )
                }
            }

            items(playerState.catalog, key = { "grid_hero_${it.id}" }) { track ->
                EditorialHeroPosterCard(
                    track = track,
                    isPlayingCurrent = playerState.currentTrack.id == track.id && playerState.isPlaying,
                    onClick = { onTrackClick(track) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "grid-recent-header") {
                Text(
                    text = "Recently Played",
                    style = AppleMusicType.sectionTitle,
                    color = colors.labelPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            items(playerState.catalog.reversed(), key = { "grid_sq_${it.id}" }) { track ->
                AlbumSquareCard(
                    track = track,
                    isPlayingCurrent = playerState.currentTrack.id == track.id && playerState.isPlaying,
                    onClick = { onTrackClick(track) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EditorialHeroPosterCard(
    track: AppleTrack,
    isPlayingCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Text(
            text = track.editorialTag,
            style = AppleMusicType.navLabel.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
            color = LocalAppleMusicColors.current.labelSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.86f)
                .shadow(10.dp, RoundedCornerShape(AppleMusicRadii.xl))
                .clip(RoundedCornerShape(AppleMusicRadii.xl))
        ) {
            MotionPosterArtwork(track = track, animateMotion = isPlayingCurrent)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = track.title,
                    style = AppleMusicType.toolbarTitle,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.audioBadge}",
                    style = AppleMusicType.caption,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isPlayingCurrent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(8.dp)
                ) {
                    DancingEqualizerBars(isPlaying = true)
                }
            }
        }
    }
}

@Composable
private fun AlbumSquareCard(
    track: AppleTrack,
    isPlayingCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppleMusicColors.current
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(AppleMusicRadii.l))
        ) {
            MotionPosterArtwork(track = track, animateMotion = false)
            if (isPlayingCurrent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(6.dp)
                ) {
                    DancingEqualizerBars(isPlaying = true)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = track.title,
            style = AppleMusicType.subtitle.copy(fontWeight = FontWeight.Medium),
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = AppleMusicType.caption,
            color = colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// =============================================================================
// MULTI-DEVICE COMPOSE PREVIEWS (Phone, Foldable Duo, iPad Tablet, Mac Desktop)
// =============================================================================
@Preview(name = "1. Compact Phone", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun PreviewCompactPhone() {
    AdaptiveAppleMusicApp()
}

@Preview(name = "2. Foldable Duo", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun PreviewFoldableDuo() {
    AdaptiveAppleMusicApp()
}

@Preview(name = "3. Tablet iPad", widthDp = 1024, heightDp = 768, showBackground = true)
@Composable
private fun PreviewTabletIpad() {
    AdaptiveAppleMusicApp()
}

@Preview(name = "4. Desktop Mac", widthDp = 1366, heightDp = 860, showBackground = true)
@Composable
private fun PreviewDesktopMac() {
    AdaptiveAppleMusicApp()
}
