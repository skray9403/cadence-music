package com.cadence.music.appleui

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Option 3 Background Blur: Pre-blurred artwork bitmap crossfading smoothly per track,
 * with an optional gentle breathing scale/drift controlled by [backgroundMotionEnabled].
 */
@Composable
fun PreBlurredTrackBackdrop(
    track: AppleTrack,
    backgroundMotionEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scale: Float
    val driftX: Float
    val driftY: Float

    if (backgroundMotionEnabled) {
        val infinite = rememberInfiniteTransition(label = "backdrop_breath")
        val s by infinite.animateFloat(
            initialValue = 1.05f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bg_scale"
        )
        val dx by infinite.animateFloat(
            initialValue = -18f,
            targetValue = 18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bg_dx"
        )
        val dy by infinite.animateFloat(
            initialValue = -14f,
            targetValue = 14f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 13000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bg_dy"
        )
        scale = s
        driftX = dx
        driftY = dy
    } else {
        scale = 1.04f
        driftX = 0f
        driftY = 0f
    }

    Box(modifier = modifier.fillMaxSize().background(ApplePalette.BackdropBase)) {
        Crossfade(
            targetState = track.blurBgRes,
            animationSpec = tween(durationMillis = 450),
            label = "blur_backdrop_crossfade"
        ) { bgRes ->
            Image(
                painter = painterResource(id = bgRes),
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ApplePalette.VignetteTop,
                        0.35f to ApplePalette.VignetteMid,
                        0.75f to ApplePalette.VignetteLower,
                        1.0f to ApplePalette.VignetteBottom
                    )
                )
        )
    }
}

/**
 * Crisp high-res bundled editorial cover art with Apple corner radius & subtle specular edge.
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
 * True 3:4 Portrait Full-Bleed Poster (Apple Album Motion contract):
 * Only rendered when a dedicated 3:4 portrait asset exists. Dissolves seamlessly into the
 * pre-blurred backdrop via BlendMode.DstIn alpha gradient so there is never a hard horizontal cut.
 */
@Composable
fun PortraitFullBleedPoster(
    @DrawableRes posterRes: Int,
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

    Crossfade(
        targetState = posterRes,
        animationSpec = tween(durationMillis = 400),
        label = "portrait_poster_crossfade",
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                // Seamless vertical alpha dissolve into the pre-blurred backdrop (zero hard edge)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.48f to Color.Black,
                        0.68f to Color.Transparent,
                        1.0f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) { resId ->
        Image(
            painter = painterResource(id = resId),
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
                                        (fadePx / size.width).coerceIn(0.01f, 0.18f) to Color.Black,
                                        (1f - fadePx / size.width).coerceIn(0.82f, 0.99f) to Color.Black,
                                        1f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 2400,
                            initialDelayMillis = 1600,
                            velocity = 32.dp
                        )
                } else {
                    Modifier
                }
            )
    )
}
