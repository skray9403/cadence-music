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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.cadence.music.ui.components.AgslFluidNowPlayingBackdrop
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.TrimBlackBarsTransformation
import com.cadence.music.ui.components.rememberPearArtworkPalette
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
 * - Layers AgslFluidNowPlayingBackdrop with distinct 3-lobe colors (top, bottom, accent) and active
 *   motion on BOTH static and motion-poster tracks (no flat monochrome slab on isMotionHero).
 * - Overlays a one-time 64x64 anti-banding noise tile and localized bottom contrast vignette.
 */
@Composable
fun PreBlurredTrackBackdrop(
    track: AppleTrack,
    backgroundMotionEnabled: Boolean,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = rememberPearArtworkPalette(
        artUri = track.artUrl,
        paletteKey = track.id,
    )

    val data: Any = track.artUrl?.takeIf { it.isNotBlank() } ?: track.artRes
    val effectiveBackdropBlur = 0.068f
    val backdropRequest = remember(data, effectiveBackdropBlur) {
        ImageRequest.Builder(context)
            .data(data)
            .size(544)
            .transformations(
                TrimBlackBarsTransformation(),
                ProgressiveArtTransformation(CoverAspect, blurFraction = effectiveBackdropBlur),
            )
            .build()
    }
    var lastBgPainter by remember { mutableStateOf<Painter?>(null) }

    val isMotionHero = !track.motionPosterUrl.isNullOrBlank()
    val motionBgColor = remember(track.motionBgColorHex, track.motionPosterUrl) {
        if (isMotionHero) {
            AppleBackdropUtils.parseHexColorOrNull(track.motionBgColorHex)
                ?.let { Color(AppleBackdropUtils.clampBackdropForWhiteText(it)) }
        } else {
            null
        }
    }
    val effectiveBottomColor = if (isMotionHero && motionBgColor != null) motionBgColor else palette.bottom

    val noiseBrush = remember {
        val noiseImg = ArtworkMeshSampler.buildNoiseBitmap().asImageBitmap()
        ShaderBrush(ImageShader(noiseImg, TileMode.Repeated, TileMode.Repeated))
    }

    Box(modifier = modifier.fillMaxSize().background(effectiveBottomColor)) {
        if (!isMotionHero || motionBgColor == null) {
            AsyncImage(
                model = backdropRequest,
                contentDescription = null,
                placeholder = lastBgPainter,
                error = lastBgPainter,
                onSuccess = { lastBgPainter = it.painter },
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
            )
        }

        AgslFluidNowPlayingBackdrop(
            topColor = palette.top,
            bottomColor = effectiveBottomColor,
            accentColor = palette.tint,
            isPlaying = isPlaying,
            animateMotion = backgroundMotionEnabled,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (backgroundMotionEnabled) 0.76f else 0.48f
                },
        )

        // Subtle 64x64 anti-banding dither noise
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = noiseBrush)
        }

        // Subtle localized bottom contrast gradient behind transport controls only
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        0.86f to ApplePalette.VignetteLower,
                        1.0f to ApplePalette.VignetteBottom,
                    )
                )
        )
    }
}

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
    if (!track.artUrl.isNullOrBlank()) {
        val context = LocalContext.current
        val request = remember(context, track.artUrl) {
            ImageRequest.Builder(context)
                .data(track.artUrl)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = "${track.title} cover art",
            contentScale = ContentScale.Crop,
            modifier = artMod.background(ApplePalette.DarkSurface)
        )
    } else {
        Image(
            painter = painterResource(id = track.artRes),
            contentDescription = "${track.title} cover art",
            contentScale = ContentScale.Crop,
            modifier = artMod
        )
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
                            scaleX = scale
                            scaleY = scale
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
