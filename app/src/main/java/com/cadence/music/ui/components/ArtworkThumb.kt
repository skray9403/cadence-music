package com.cadence.music.ui.components
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.animateFloat

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.material.icons.rounded.MusicNote
import com.cadence.music.R
import com.cadence.music.ui.theme.LocalCadenceMotion

@DrawableRes
fun editorialCoverRes(paletteKey: String): Int = when (paletteKey) {
    "cobalt" -> R.drawable.cover_nocturne
    "amber" -> R.drawable.cover_amber
    "sage" -> R.drawable.cover_emerald
    else -> R.drawable.cover_eclipse
}

@Composable
fun ArtworkThumb(
    artUri: String?,
    paletteKey: String,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    showHairlineBorder: Boolean = false
) {
    val neutralSurface = Color(0xFF1D1D22)
    val borderMod = if (showHairlineBorder) {
        Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(neutralSurface)
            .then(borderMod),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (artUri.isNullOrBlank()) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.fillMaxSize(0.42f),
            )
        } else {
            val context = LocalContext.current
            val request = remember(artUri) {
                ImageRequest.Builder(context)
                    .data(artUri)
                    .size(384)
                    .crossfade(true)
                    .build()
            }
            var lastPainter by remember { mutableStateOf<Painter?>(null) }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                placeholder = lastPainter,
                error = lastPainter,
                onSuccess = { lastPainter = it.painter },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}


@androidx.compose.runtime.Composable
fun LiveEqualizerOverlay(
    isPlaying: Boolean,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "liveEqBars")
    val b1 = if (isPlaying) {
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.95f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(380),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "eq1",
        ).value
    } else 0.22f
    val b2 = if (isPlaying) {
        transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.20f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(460),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "eq2",
        ).value
    } else 0.22f
    val b3 = if (isPlaying) {
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.88f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(320),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "eq3",
        ).value
    } else 0.22f

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.48f)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.5.dp),
            verticalAlignment = androidx.compose.ui.Alignment.Bottom,
            modifier = androidx.compose.ui.Modifier.height(16.dp),
        ) {
            listOf(b1, b2, b3).forEach { frac ->
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .width(3.dp)
                        .height((16f * frac).dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(1.5.dp))
                        .background(androidx.compose.ui.graphics.Color.White),
                )
            }
        }
    }
}
