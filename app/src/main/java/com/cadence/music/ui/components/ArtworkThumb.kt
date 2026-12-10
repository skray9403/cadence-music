package com.cadence.music.ui.components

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
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cadence.music.R
import com.cadence.music.ui.theme.LocalCadenceMotion

@DrawableRes
fun editorialCoverRes(paletteKey: String): Int = when (paletteKey) {
    "cobalt" -> R.drawable.cover_nocturne
    "amber" -> R.drawable.cover_amber
    "sage" -> R.drawable.cover_emerald
    else -> R.drawable.cover_eclipse
}

fun editorialAuraColors(paletteKey: String): Pair<Color, Color> = when (paletteKey) {
    "cobalt" -> Color(0xFFFF375F) to Color(0xFF2563EB)
    "amber" -> Color(0xFFF59E0B) to Color(0xFFB45309)
    "sage" -> Color(0xFF10B981) to Color(0xFF065F46)
    else -> Color(0xFFD946EF) to Color(0xFF4F46E5)
}

fun editorialBadgeLabel(paletteKey: String): String = when (paletteKey) {
    "cobalt" -> "SPATIAL AUDIO"
    "amber" -> "HI-RES MASTER"
    "sage" -> "ESSENTIAL MIX"
    else -> "EDITOR PICK"
}

@Composable
fun LivingAuraBackdrop(
    paletteKey: String,
    modifier: Modifier = Modifier
) {
    val (target1, target2) = editorialAuraColors(paletteKey)
    val motion = LocalCadenceMotion.current
    val aura1 by animateColorAsState(target1, motion.defaultEffects(), label = "aura1")
    val aura2 by animateColorAsState(target2, motion.defaultEffects(), label = "aura2")

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(aura1.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(180f, 80f),
                        radius = 780f
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(aura2.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(920f, 360f),
                        radius = 720f
                    )
                )
        )
    }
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
    val fallbackRes = editorialCoverRes(paletteKey)
    val borderMod = if (showHairlineBorder) {
        Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(borderMod)
    ) {
        if (artUri.isNullOrBlank()) {
            Image(
                painter = painterResource(id = fallbackRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val context = LocalContext.current
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(artUri)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Image(
                        painter = painterResource(id = fallbackRes),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                error = {
                    Image(
                        painter = painterResource(id = fallbackRes),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }
    }
}
