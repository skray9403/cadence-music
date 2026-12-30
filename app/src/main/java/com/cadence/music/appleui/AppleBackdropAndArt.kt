package com.cadence.music.appleui

import android.view.LayoutInflater
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import coil3.request.crossfade
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.cadence.music.R
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.TrimBlackBarsTransformation
import androidx.compose.animation.animateColorAsState
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.cadence.music.ui.screens.CoverAspect

object AppleBackdropUtils {
    fun parseHexColorOrNull(hex: String?): Int? {
        val cleaned = hex?.trim()?.removePrefix("#")?.takeIf { it.length == 6 || it.length == 8 } ?: return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        return if (cleaned.length == 6) {
            (0xFF000000L or parsed).toInt()
        } else {
            parsed.toInt()
        }
    }

    fun clampBackdropForWhiteText(argb: Int, maxLuminance: Float = 0.28f): Int {
        val a = (argb ushr 24) and 0xFF
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        if (lum <= maxLuminance || lum <= 0.0001f) return argb
        val scale = (maxLuminance / lum).coerceIn(0f, 1f)
        val nr = (r * scale * 255f).toInt().coerceIn(0, 255)
        val ng = (g * scale * 255f).toInt().coerceIn(0, 255)
        val nb = (b * scale * 255f).toInt().coerceIn(0, 255)
        return (a shl 24) or (nr shl 16) or (ng shl 8) or nb
    }

    fun shouldShowFallbackPlaceholder(videoReady: Boolean): Boolean = !videoReady

    fun posterPlayerKey(trackId: String, url: String): String = "$trackId|$url"
}

/**
 * Cadence Beta Pear Fluid + Progressive Artwork Backdrop:
 * - Ports FullBleedArtwork's full-bleed blurred AsyncImage layer (TrimBlackBarsTransformation +
 *   ProgressiveArtTransformation(CoverAspect, blurFraction = 0.068f)) with lastBgPainter placeholder.
 * - Layers a pure-Compose 3-lobe luminous radial mesh driven by ArtworkMeshSampler.advancePhase() and
 *   motion on BOTH static and motion-poster tracks (no flat monochrome slab on isMotionHero).
 * - Overlays a one-time 64x64 anti-banding noise tile and localized bottom contrast vignette.
 */
private val AppleBackdropPaletteCache = object : LinkedHashMap<String, ArtworkMeshSampler.BackdropPalette>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkMeshSampler.BackdropPalette>?): Boolean =
        size > 32
}

internal data class AnimatedBackdropColors(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val accent: Color,
)

@Composable
internal fun rememberAppleChromaBackdropPalette(
    data: Any?,
    paletteKey: String,
): AnimatedBackdropColors {
    val context = LocalContext.current
    var target by remember {
        mutableStateOf(
            synchronized(AppleBackdropPaletteCache) {
                AppleBackdropPaletteCache[paletteKey]
            } ?: ArtworkMeshSampler.DEFAULT_BACKDROP_PALETTE
        )
    }

    LaunchedEffect(data, paletteKey) {
        val cached = synchronized(AppleBackdropPaletteCache) { AppleBackdropPaletteCache[paletteKey] }
        if (cached != null) {
            target = cached
            return@LaunchedEffect
        }
        if (data == null) {
            target = ArtworkMeshSampler.DEFAULT_BACKDROP_PALETTE
            return@LaunchedEffect
        }
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(data)
                    .size(64)
                    .allowHardware(false)
                    .build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        } ?: return@LaunchedEffect

        val extracted = withContext(Dispatchers.Default) {
            ArtworkMeshSampler.extractChromaWeightedPalette(bitmap)
        }
        synchronized(AppleBackdropPaletteCache) {
            AppleBackdropPaletteCache[paletteKey] = extracted
        }
        target = extracted
    }

    val spec = tween<Color>(durationMillis = AppleAuditCurves.BackdropCrossfadeDurationMs, easing = AppleAuditCurves.BackdropCrossfadeEasing)
    val top by animateColorAsState(Color(target.topArgb), spec, label = "appleBackdropTop")
    val mid by animateColorAsState(Color(target.midArgb), spec, label = "appleBackdropMid")
    val bottom by animateColorAsState(Color(target.bottomArgb), spec, label = "appleBackdropBottom")
    val accent by animateColorAsState(Color(target.accentArgb), spec, label = "appleBackdropAccent")
    return AnimatedBackdropColors(top = top, mid = mid, bottom = bottom, accent = accent)
}

@Composable
fun PreBlurredTrackBackdrop(
    track: AppleTrack,
    backgroundMotionEnabled: Boolean,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val data: Any? = track.artUrl?.takeIf { it.isNotBlank() }
        ?: track.artRes.takeIf { it != 0 }
    val palette = rememberAppleChromaBackdropPalette(
        data = data,
        paletteKey = "${track.id}|${track.artUrl.orEmpty()}|${track.artRes}",
    )

    val effectiveBackdropBlur = 0.068f
    val backdropRequest = remember(data, effectiveBackdropBlur) {
        data?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(544)
                .transformations(
                    TrimBlackBarsTransformation(),
                    ProgressiveArtTransformation(CoverAspect, blurFraction = effectiveBackdropBlur),
                )
                .build()
        }
    }
    var lastBgPainter by remember { mutableStateOf<Painter?>(null) }

    val isMotionHero = !track.motionPosterUrl.isNullOrBlank()
    val motionBgColor = remember(track.motionBgColorHex, track.motionPosterUrl) {
        if (isMotionHero) {
            AppleBackdropUtils.parseHexColorOrNull(track.motionBgColorHex)
                ?.let { Color(AppleBackdropUtils.clampBackdropForWhiteText(it, maxLuminance = 0.34f)) }
        } else {
            null
        }
    }
    val effectiveBottomColor = if (isMotionHero && motionBgColor != null) {
        lerp(palette.bottom, motionBgColor, 0.55f)
    } else {
        palette.bottom
    }

    // Pure-Kotlin pause-safe phase accumulator (100% Jetpack Compose Canvas)
    var meshPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(backgroundMotionEnabled, isPlaying) {
        if (!backgroundMotionEnabled) return@LaunchedEffect
        val effectiveSpeed = if (isPlaying) 0.20f else (0.20f / AppleAuditCurves.BackdropPausedSlowMultiplier)
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0L else frameNanos - lastNanos
                lastNanos = frameNanos
                meshPhase = ArtworkMeshSampler.advancePhase(
                    currentPhaseRad = meshPhase,
                    deltaNanos = dt,
                    speedRadPerSec = effectiveSpeed,
                    isActive = true,
                )
            }
        }
    }

    // Chroma-lifted lobes matched to Cadence Beta ProgressiveArtTransformation (zero 18% black crush)
    val topLobe = remember(palette.top) { lerp(palette.top, Color.White, 0.08f) }
    val accentLobe = remember(palette.accent) { lerp(palette.accent, Color.White, 0.10f) }
    val bottomLobe = effectiveBottomColor

    val noiseBrush = remember {
        val noiseImg = ArtworkMeshSampler.buildNoiseBitmap().asImageBitmap()
        ShaderBrush(ImageShader(noiseImg, TileMode.Repeated, TileMode.Repeated))
    }

    Box(modifier = modifier.fillMaxSize().background(bottomLobe)) {
        if (backdropRequest != null) {
            AsyncImage(
                model = backdropRequest,
                contentDescription = null,
                placeholder = lastBgPainter,
                error = lastBgPainter,
                onSuccess = { lastBgPainter = it.painter },
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.88f },
            )
        }

        // Pure-Compose multi-blob luminous ambient mesh (reads meshPhase strictly in Draw phase)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val p = meshPhase
            val meshAlpha = if (backgroundMotionEnabled) 0.48f else 0.34f

            val p1 = p * AppleAuditCurves.BackdropLoop1Ratio
            val p2 = p * AppleAuditCurves.BackdropLoop2Ratio
            val p3 = p * AppleAuditCurves.BackdropLoop3Ratio
            val c1 = Offset(
                x = w * (0.28f + 0.16f * cos(p1)),
                y = h * (0.22f + 0.10f * sin(p1 * 0.85f)),
            )
            val a1 = meshAlpha
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to topLobe.copy(alpha = a1),
                    0.30f to topLobe.copy(alpha = a1 * 0.62f),
                    0.62f to topLobe.copy(alpha = a1 * 0.24f),
                    0.85f to topLobe.copy(alpha = a1 * 0.06f),
                    1.00f to topLobe.copy(alpha = 0f),
                    center = c1,
                    radius = w * 0.95f,
                )
            )

            val c2 = Offset(
                x = w * (0.76f + 0.14f * sin(p2 * 0.75f + 1.4f)),
                y = h * (0.52f + 0.12f * cos(p2 * 0.65f + 0.8f)),
            )
            val a2 = meshAlpha * 0.82f
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to accentLobe.copy(alpha = a2),
                    0.30f to accentLobe.copy(alpha = a2 * 0.62f),
                    0.62f to accentLobe.copy(alpha = a2 * 0.24f),
                    0.85f to accentLobe.copy(alpha = a2 * 0.06f),
                    1.00f to accentLobe.copy(alpha = 0f),
                    center = c2,
                    radius = w * 0.90f,
                )
            )

            val c3 = Offset(
                x = w * (0.42f + 0.15f * cos(p3 * 0.6f + 2.8f)),
                y = h * (0.84f + 0.08f * sin(p3 * 0.9f + 2.1f)),
            )
            val a3 = meshAlpha * 0.85f
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to bottomLobe.copy(alpha = a3),
                    0.30f to bottomLobe.copy(alpha = a3 * 0.62f),
                    0.62f to bottomLobe.copy(alpha = a3 * 0.24f),
                    0.85f to bottomLobe.copy(alpha = a3 * 0.06f),
                    1.00f to bottomLobe.copy(alpha = 0f),
                    center = c3,
                    radius = w * 0.95f,
                )
            )

            // Gentle localized contrast scrim behind bottom transport controls (merged into Canvas to save an overdraw layer)
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.68f to Color.Transparent,
                    0.78f to Color(0x0D000000),
                    0.88f to Color(0x1E000000),
                    0.95f to Color(0x2E000000),
                    1.00f to Color(0x3D000000),
                )
            )

            // Subtle 64x64 anti-banding dither noise
            drawRect(brush = noiseBrush)
        }
    }
}

@Composable
internal fun NetworkArtworkBox(
    artUrl: String?,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    var loadFailed by remember(artUrl) { mutableStateOf(false) }
    var loaded by remember(artUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(ApplePalette.DarkSurface)
    ) {
        if (artUrl.isNullOrBlank() || loadFailed || !loaded) {
            MinimalArtworkPlaceholder(modifier = Modifier.fillMaxSize())
        }
        if (!artUrl.isNullOrBlank() && !loadFailed) {
            AsyncImage(
                model = artUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun MinimalArtworkPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(ApplePalette.DarkSurface),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = ApplePalette.VibrancyTertiary,
            modifier = Modifier.fillMaxSize(0.36f),
        )
    }
}

@Composable
fun EditorialArtwork(
    track: AppleTrack,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp,
    placeholderPainter: Painter? = null,
    onArtLoaded: ((Painter) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val artMod = modifier
        .then(
            if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier
        )
        .clip(shape)
        .border(0.5.dp, ApplePalette.SpecularBorder, shape)
    val artUrl = track.artUrl?.trim()?.takeIf { it.isNotEmpty() }
    if (artUrl != null) {
        val context = LocalContext.current
        var loadFailed by remember(artUrl) { mutableStateOf(false) }
        var loaded by remember(artUrl) { mutableStateOf(placeholderPainter != null) }
        val request = remember(context, artUrl, placeholderPainter != null) {
            ImageRequest.Builder(context)
                .data(artUrl)
                .memoryCacheKey(artUrl)
                .placeholderMemoryCacheKey(artUrl)
                .apply {
                    if (placeholderPainter != null) crossfade(false) else crossfade(180)
                }
                .build()
        }
        Box(modifier = artMod.background(ApplePalette.DarkSurface)) {
            if (!loaded || loadFailed) {
                MinimalArtworkPlaceholder(modifier = Modifier.fillMaxSize())
            }
            AsyncImage(
                model = request,
                contentDescription = "${track.title} cover art",
                placeholder = placeholderPainter,
                error = placeholderPainter,
                onSuccess = { state ->
                    loaded = true
                    loadFailed = false
                    onArtLoaded?.invoke(state.painter)
                },
                onError = { loadFailed = true },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else if (track.artRes != 0) {
        Image(
            painter = painterResource(id = track.artRes),
            contentDescription = "${track.title} cover art",
            contentScale = ContentScale.Crop,
            modifier = artMod
        )
    } else {
        MinimalArtworkPlaceholder(modifier = artMod)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PortraitFullBleedPoster(
    trackId: String = "",
    @DrawableRes posterRes: Int? = null,
    posterUrl: String? = null,
    fallbackArtUrl: String? = null,
    motionBgColorHex: String? = null,
    isPlaying: Boolean = true,
    backgroundMotionEnabled: Boolean,
    reduceMotion: Boolean = false,
    fillParentBounds: Boolean = false,
    featherAlpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    val scaleState = if (backgroundMotionEnabled && !reduceMotion && posterUrl.isNullOrBlank()) {
        val infinite = rememberInfiniteTransition(label = "poster_ken_burns")
        infinite.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "poster_scale"
        )
    } else {
        null
    }

    val clampedFeather = featherAlpha.coerceIn(0f, 1f)
    val trimmedPosterUrl = posterUrl?.trim()?.takeIf { it.isNotEmpty() }
    val targetKey: Any = trimmedPosterUrl ?: posterRes ?: return

    val sizedModifier = if (fillParentBounds) {
        modifier.fillMaxSize()
    } else {
        modifier
            .fillMaxWidth()
            .fillMaxHeight(0.66f)
    }

    val baseBoxMod = if (clampedFeather <= 0.01f) {
        sizedModifier
    } else {
        sizedModifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.66f to Color.Black,
                        0.82f to Color.Black.copy(alpha = 1f - clampedFeather * 0.55f),
                        0.96f to Color.Black.copy(alpha = 1f - clampedFeather),
                        1.0f to Color.Black.copy(alpha = 1f - clampedFeather),
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    }

    Box(modifier = baseBoxMod) {
        when (targetKey) {
            is String -> {
                val playerKey = AppleBackdropUtils.posterPlayerKey(trackId, targetKey)
                // F-14 fix: hold static placeholder until the 220ms video fade-in finishes (zero dark flash)
                var videoFadeComplete by remember(playerKey) { mutableStateOf(false) }

                Box(Modifier.fillMaxSize()) {
                    if (AppleBackdropUtils.shouldShowFallbackPlaceholder(videoFadeComplete)) {
                        val placeholderUrl = fallbackArtUrl?.takeIf { it.isNotBlank() }
                        if (placeholderUrl != null) {
                            val context = LocalContext.current
                            val placeholderReq = remember(context, placeholderUrl) {
                                ImageRequest.Builder(context)
                                    .data(placeholderUrl)
                                    .build()
                            }
                            AsyncImage(
                                model = placeholderReq,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (posterRes != null) {
                            Image(
                                painter = painterResource(id = posterRes),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    AppleMotionPosterVideo(
                        playerKey = playerKey,
                        url = targetKey,
                        isPlaying = isPlaying && backgroundMotionEnabled,
                        resizeMode = if (clampedFeather > 0.2f) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        },
                        onFadeInFinished = { videoFadeComplete = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            is Int -> {
                Image(
                    painter = painterResource(id = targetKey),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = scaleState?.value ?: 1.0f
                            scaleX = s
                            scaleY = s
                        }
                )
            }
        }

        if (clampedFeather > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.28f * clampedFeather), Color.Transparent)
                        )
                    )
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun SquareMotionArtwork(
    track: AppleTrack,
    isPlaying: Boolean,
    backgroundMotionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val motionUrl = track.motionPosterUrl?.trim()?.takeIf { it.isNotEmpty() }
    if (motionUrl == null || !backgroundMotionEnabled) {
        EditorialArtwork(track = track, cornerRadius = 0.dp, elevation = 0.dp, modifier = modifier)
        return
    }
    val playerKey = AppleBackdropUtils.posterPlayerKey(track.id, motionUrl)
    var videoFadeComplete by remember(playerKey) { mutableStateOf(false) }
    val previewUrl = track.motionPreviewUrl?.takeIf { it.isNotBlank() } ?: track.artUrl?.takeIf { it.isNotBlank() }

    Box(modifier = modifier.background(ApplePalette.DarkSurface)) {
        if (AppleBackdropUtils.shouldShowFallbackPlaceholder(videoFadeComplete) && previewUrl != null) {
            val context = LocalContext.current
            val previewReq = remember(context, previewUrl) {
                ImageRequest.Builder(context)
                    .data(previewUrl)
                    .build()
            }
            AsyncImage(
                model = previewReq,
                contentDescription = "${track.title} cover art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        AppleMotionPosterVideo(
            playerKey = playerKey,
            url = motionUrl,
            isPlaying = isPlaying,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            maxVideoDim = 1080,
            onFadeInFinished = { videoFadeComplete = true },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AppleMotionPosterVideo(
    playerKey: String,
    url: String,
    isPlaying: Boolean,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH,
    maxVideoDim: Int = 1920,
    onFadeInFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isLifecycleStarted = true
                Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var videoReady by remember(playerKey) { mutableStateOf(false) }
    var videoFailed by remember(playerKey) { mutableStateOf(false) }
    val videoAlphaState = animateFloatAsState(
        targetValue = if (videoReady && !videoFailed) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        finishedListener = { finalAlpha ->
            if (finalAlpha >= 0.99f && !videoFailed) onFadeInFinished()
        },
        label = "apple_motion_poster_alpha"
    )

    val exoPlayer = remember(playerKey) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(maxVideoDim, maxVideoDim))
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = isPlaying && isLifecycleStarted
                setMediaItem(MediaItem.fromUri(url))
                addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        videoReady = true
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        videoFailed = true
                        playWhenReady = false
                    }
                })
                prepare()
            }
    }

    LaunchedEffect(exoPlayer, isPlaying, isLifecycleStarted, videoFailed) {
        exoPlayer.playWhenReady = isPlaying && isLifecycleStarted && !videoFailed
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            runCatching {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                exoPlayer.release()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                useController = false
                this.resizeMode = resizeMode
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(false)
                visibility = android.view.View.VISIBLE
                alpha = 1f
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.resizeMode != resizeMode) {
                view.resizeMode = resizeMode
            }
            if (view.player !== exoPlayer) {
                view.player = null
                view.player = exoPlayer
            }
        },
        onRelease = { view ->
            view.player = null
        },
        modifier = modifier.graphicsLayer { alpha = videoAlphaState.value }
    )
}

@Composable
fun FadingMarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var overflows by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout ->
            overflows = layout.hasVisualOverflow
        },
        modifier = modifier
            .then(
                if (overflows) {
                    Modifier
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val fadePx = AppleRuler.MarqueeFadeWidth.toPx().coerceAtMost(size.width * 0.14f)
                            if (fadePx > 1f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Black,
                                        (1f - fadePx / size.width).coerceIn(0.82f, 0.99f) to Color.Black,
                                        1f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 2200,
                            velocity = 28.dp
                        )
                } else {
                    Modifier
                }
            )
    )
}
