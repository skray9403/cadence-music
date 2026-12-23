package com.cadence.music.appleui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
 * Zero third-party blur libraries; identical across API 26–37.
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

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF141212))) {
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
        // Subtle vertical contrast vignette matching Apple Music Pixel 8a legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x38000000),
                        0.35f to Color(0x14000000),
                        0.75f to Color(0x2E000000),
                        1.0f to Color(0x52000000)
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
    Image(
        painter = painterResource(id = track.artRes),
        contentDescription = "${track.title} cover art",
        contentScale = ContentScale.Crop,
        modifier = modifier
            .then(
                if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false) else Modifier
            )
            .clip(shape)
            .border(0.5.dp, Color(0x26FFFFFF), shape)
    )
}

/**
 * Full-bleed edge-to-edge motion poster for featured tracks, dissolving smoothly into
 * the pre-blurred backdrop behind player metadata and controls.
 */
@Composable
fun FullBleedMotionPoster(
    track: AppleTrack,
    backgroundMotionEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scale: Float
    if (backgroundMotionEnabled) {
        val infinite = rememberInfiniteTransition(label = "poster_ken_burns")
        val animated by infinite.animateFloat(
            initialValue = 1.01f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "poster_scale"
        )
        scale = animated
    } else {
        scale = 1.0f
    }

    Box(modifier = modifier) {
        Crossfade(
            targetState = track.artRes,
            animationSpec = tween(durationMillis = 380),
            label = "poster_crossfade"
        ) { artRes ->
            Image(
                painter = painterResource(id = artRes),
                contentDescription = "${track.title} motion poster",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
            )
        }
        // Layered vertical legibility scrim melting edge-to-edge poster into blurred backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x55000000),
                        0.18f to Color.Transparent,
                        0.55f to Color(0x18000000),
                        0.82f to Color(0xB8141010),
                        1.0f to Color(0xF0141010)
                    )
                )
        )
    }
}

/**
 * Apple Music horizontal marquee with soft left/right alpha edge fade (16dp)
 * matching Pixel 8a screenshots.
 */
@Composable
fun FadingMarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        modifier = modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fadePx = AppleRuler.MarqueeFadeWidth.toPx().coerceAtMost(size.width * 0.18f)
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
                repeatDelayMillis = 2200,
                initialDelayMillis = 1200,
                velocity = 34.dp
            )
    )
}
