package com.cadence.music.appleui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import android.view.LayoutInflater
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cadence.music.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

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

    /**
     * Clamps overly bright motion-poster background colors (e.g. #FFFFFF snow covers) down to a
     * legibility-safe mid-dark tone (luminance <= 0.28) so white typography & controls stay crisp
     * and the poster bottom feather matches the backdrop with zero horizontal seam.
     */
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
 * Cover-sampled pre-blurred mesh backdrop:
 * - Samples track.artUrl off-thread via ArtworkMeshSampler (6x6 seam-flip + 3-pass box blur + CIE L* clamp)
 * - Overlays a one-time 64x64 anti-banding noise tile
 * - Uses pause-safe phase accumulation (zero jump when pausing/resuming playback)
 */
@Composable
fun PreBlurredTrackBackdrop(
    track: AppleTrack,
    backgroundMotionEnabled: Boolean,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sampledMesh by remember { mutableStateOf<Pair<String, ImageBitmap>?>(null) }

    LaunchedEffect(track.artUrl) {
        val url = track.artUrl
        if (url.isNullOrBlank()) {
            sampledMesh = null
            return@LaunchedEffect
        }
        val bitmap: Bitmap? = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .size(96)
                    .build()
                val result = SingletonImageLoader.get(context).execute(request)
                (result as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        }
        if (bitmap != null) {
            val mesh = withContext(Dispatchers.Default) {
                ArtworkMeshSampler.buildBlurredMeshBitmap(bitmap).asImageBitmap()
            }
            sampledMesh = url to mesh
        }
    }

    val phaseRadState = remember { mutableFloatStateOf(0f) }

    val noiseBrush = remember {
        val noiseImg = ArtworkMeshSampler.buildNoiseBitmap().asImageBitmap()
        ShaderBrush(ImageShader(noiseImg, TileMode.Repeated, TileMode.Repeated))
    }

    val activeMesh = sampledMesh?.takeIf { it.first == track.artUrl }?.second
    val motionBgArgb = remember(track.motionBgColorHex, track.motionPosterUrl) {
        if (!track.motionPosterUrl.isNullOrBlank()) {
            AppleBackdropUtils.parseHexColorOrNull(track.motionBgColorHex)
                ?.let { AppleBackdropUtils.clampBackdropForWhiteText(it) }
        } else {
            null
        }
    }
    val effectiveBackdropBase = motionBgArgb?.let { Color(it) } ?: ApplePalette.BackdropBase

    LaunchedEffect(backgroundMotionEnabled, isPlaying, motionBgArgb == null) {
        if (!backgroundMotionEnabled || !isPlaying || motionBgArgb != null) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    phaseRadState.floatValue = ArtworkMeshSampler.advancePhase(
                        currentPhaseRad = phaseRadState.floatValue,
                        deltaNanos = now - lastNanos,
                        speedRadPerSec = 0.24f,
                        isActive = true,
                    )
                }
                lastNanos = now
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(effectiveBackdropBase)) {
        if (motionBgArgb == null) Crossfade(
            targetState = activeMesh ?: track.blurBgRes,
            animationSpec = tween(durationMillis = 500),
            label = "blur_backdrop_crossfade"
        ) { target ->
            when (target) {
                is ImageBitmap -> {
                    Image(
                        bitmap = target,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val phase = phaseRadState.floatValue
                                val sc = if (backgroundMotionEnabled) 1.09f + 0.05f * sin(phase) else 1.04f
                                scaleX = sc
                                scaleY = sc
                                translationX = if (backgroundMotionEnabled) 18f * cos(phase * 0.7f) else 0f
                                translationY = if (backgroundMotionEnabled) 14f * sin(phase * 0.9f) else 0f
                            }
                    )
                }
                is Int -> {
                    Image(
                        painter = painterResource(id = target),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val phase = phaseRadState.floatValue
                                val sc = if (backgroundMotionEnabled) 1.09f + 0.05f * sin(phase) else 1.04f
                                scaleX = sc
                                scaleY = sc
                                translationX = if (backgroundMotionEnabled) 18f * cos(phase * 0.7f) else 0f
                                translationY = if (backgroundMotionEnabled) 14f * sin(phase * 0.9f) else 0f
                            }
                    )
                }
            }
        }

        // Subtle 64x64 anti-banding dither noise
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = noiseBrush)
        }

        // Contrast-preserving vertical vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ApplePalette.VignetteTop,
                        0.38f to ApplePalette.VignetteMid,
                        0.76f to ApplePalette.VignetteLower,
                        1.0f to ApplePalette.VignetteBottom
                    )
                )
        )
    }
}

/**
 * Crisp high-res editorial cover art with Apple corner radius & subtle specular edge.
 */
@Composable
fun EditorialArtwork(
    track: AppleTrack,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    val artMod = modifier
        .then(
            if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier
        )
        .clip(shape)
        .border(0.5.dp, ApplePalette.SpecularBorder, shape)
    val fallbackPainter = painterResource(id = track.artRes)
    if (!track.artUrl.isNullOrBlank()) {
        AsyncImage(
            model = track.artUrl,
            contentDescription = "${track.title} cover art",
            placeholder = fallbackPainter,
            error = fallbackPainter,
            contentScale = ContentScale.Crop,
            modifier = artMod
        )
    } else {
        Image(
            painter = fallbackPainter,
            contentDescription = "${track.title} cover art",
            contentScale = ContentScale.Crop,
            modifier = artMod
        )
    }
}

/**
 * Full-Bleed Motion Poster / Portrait Cover (Apple Music 1:1 top ~56% full-bleed):
 * Plays real Media3 looping video when [posterUrl] is present, unmounting the static placeholder
 * as soon as the first video frame renders (preventing double-thumbnail ghosting) and fading
 * seamlessly into the resolved backdrop color via a GPU gradient overlay.
 */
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
    fillParentBounds: Boolean = false,
    featherAlpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    val scale: Float
    if (backgroundMotionEnabled && posterUrl.isNullOrBlank()) {
        val infinite = rememberInfiniteTransition(label = "poster_ken_burns")
        val animated by infinite.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "poster_scale"
        )
        scale = animated
    } else {
        scale = 1.0f
    }

    val clampedFeather = featherAlpha.coerceIn(0f, 1f)
    val trimmedPosterUrl = posterUrl?.trim()?.takeIf { it.isNotEmpty() }
    val targetKey: Any = trimmedPosterUrl ?: posterRes ?: return
    val fadeBaseColor = remember(motionBgColorHex) {
        AppleBackdropUtils.parseHexColorOrNull(motionBgColorHex)
            ?.let { Color(AppleBackdropUtils.clampBackdropForWhiteText(it)) }
    }

    val sizedModifier = if (fillParentBounds) {
        modifier.fillMaxSize()
    } else {
        modifier
            .fillMaxWidth()
            .fillMaxHeight(0.66f)
    }

    val baseBoxMod = if (fadeBaseColor != null || clampedFeather <= 0.01f) {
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
                        0.82f to Color.Black.copy(alpha = 1f - clampedFeather * 0.58f),
                        0.93f to Color.Black.copy(alpha = 1f - clampedFeather * 0.92f),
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
                var videoReady by remember(playerKey) { mutableStateOf(false) }

                Box(Modifier.fillMaxSize()) {
                    if (AppleBackdropUtils.shouldShowFallbackPlaceholder(videoReady)) {
                        val placeholderUrl = fallbackArtUrl?.takeIf { it.isNotBlank() }
                        if (placeholderUrl != null) {
                            AsyncImage(
                                model = placeholderUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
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
                        isPlaying = isPlaying,
                        onFirstFrameRendered = { videoReady = true },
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
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
        }

        // Seamless legibility-clamped bottom feather into the backdrop (zero razor-sharp cutoff behind title)
        if (fadeBaseColor != null && clampedFeather > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.56f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.32f to fadeBaseColor.copy(alpha = 0.48f * clampedFeather),
                            0.66f to fadeBaseColor.copy(alpha = 0.88f * clampedFeather),
                            1.0f to fadeBaseColor.copy(alpha = clampedFeather),
                        )
                    )
            )
        }

        // Soft top scrim so white status-bar icons stay readable over bright/white covers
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
private fun AppleMotionPosterVideo(
    playerKey: String,
    url: String,
    isPlaying: Boolean,
    onFirstFrameRendered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoReady by remember(playerKey) { mutableStateOf(false) }
    val videoAlphaState = animateFloatAsState(
        targetValue = if (videoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "apple_motion_poster_alpha"
    )

    val exoPlayer = remember(playerKey) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(1920, 1080))
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = isPlaying
                setMediaItem(MediaItem.fromUri(url))
                addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        videoReady = true
                        onFirstFrameRendered()
                    }
                })
                prepare()
            }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        exoPlayer.playWhenReady = isPlaying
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
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(false)
                visibility = android.view.View.VISIBLE
                alpha = 1f
                player = exoPlayer
            }
        },
        update = { view ->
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

/**
 * Apple Music horizontal marquee that ONLY fades edges when text actually overflows,
 * preventing premature left-edge clipping on short or resting titles.
 */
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
