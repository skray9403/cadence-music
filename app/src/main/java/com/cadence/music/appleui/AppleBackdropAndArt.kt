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

    var phaseRad by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(backgroundMotionEnabled, isPlaying) {
        if (!backgroundMotionEnabled || !isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    phaseRad = ArtworkMeshSampler.advancePhase(
                        currentPhaseRad = phaseRad,
                        deltaNanos = now - lastNanos,
                        speedRadPerSec = 0.24f,
                        isActive = true,
                    )
                }
                lastNanos = now
            }
        }
    }

    val scale = if (backgroundMotionEnabled) 1.09f + 0.05f * sin(phaseRad) else 1.04f
    val driftX = if (backgroundMotionEnabled) 18f * cos(phaseRad * 0.7f) else 0f
    val driftY = if (backgroundMotionEnabled) 14f * sin(phaseRad * 0.9f) else 0f

    val noiseBrush = remember {
        val noiseImg = ArtworkMeshSampler.buildNoiseBitmap().asImageBitmap()
        ShaderBrush(ImageShader(noiseImg, TileMode.Repeated, TileMode.Repeated))
    }

    val activeMesh = sampledMesh?.takeIf { it.first == track.artUrl }?.second

    Box(modifier = modifier.fillMaxSize().background(ApplePalette.BackdropBase)) {
        Crossfade(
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
                                scaleX = scale
                                scaleY = scale
                                translationX = driftX
                                translationY = driftY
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
                                scaleX = scale
                                scaleY = scale
                                translationX = driftX
                                translationY = driftY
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
 * Full-Bleed Motion Poster / Portrait Cover (Apple Music 1:1 top ~55% bleed):
 * Supports both live remote motionPosterUrl and bundled posterRes, extending edge-to-edge
 * behind the status bar and dissolving seamlessly into the cover-matched backdrop via BlendMode.DstIn.
 */
@Composable
fun PortraitFullBleedPoster(
    @DrawableRes posterRes: Int? = null,
    posterUrl: String? = null,
    backgroundMotionEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scale: Float
    if (backgroundMotionEnabled) {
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

    val targetKey: Any = posterUrl ?: posterRes ?: return

    Crossfade(
        targetState = targetKey,
        animationSpec = tween(durationMillis = 400),
        label = "portrait_poster_crossfade",
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                // Seamless vertical alpha dissolve into the cover-matched backdrop (top ~55% full-bleed)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.46f to Color.Black,
                        0.66f to Color.Transparent,
                        1.0f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) { key ->
        when (key) {
            is String -> {
                AsyncImage(
                    model = key,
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
            is Int -> {
                Image(
                    painter = painterResource(id = key),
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
    }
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
        overflow = TextOverflow.Clip,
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
                            val fadePx = AppleRuler.MarqueeFadeWidth.toPx().coerceAtMost(size.width * 0.16f)
                            if (fadePx > 1f) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        (fadePx / size.width).coerceIn(0.01f, 0.2f) to Color.Black,
                                        (1f - fadePx / size.width).coerceIn(0.8f, 0.99f) to Color.Black,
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
