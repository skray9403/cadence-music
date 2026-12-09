package com.cadence.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

@Composable
fun ArtworkThumb(
    artUri: String?,
    paletteKey: String,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val (bgA, bgB, accent) = when (paletteKey) {
        "cobalt" -> Triple(Color(0xFF102A43), Color(0xFF235284), Color(0xFFA5C9FF))
        "sage" -> Triple(Color(0xFF1F3B27), Color(0xFF3E724C), Color(0xFFB7F1BE))
        "amber" -> Triple(Color(0xFF422708), Color(0xFF9A5B13), Color(0xFFFFDDB7))
        else -> Triple(Color(0xFF5E2612), Color(0xFFB45A36), Color(0xFFFFDBCD))
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(bgA, bgB))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = 0.24f),
                radius = size.minDimension * 0.44f,
                center = Offset(size.width * 0.78f, size.height * 0.24f)
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.18f),
                radius = size.minDimension * 0.36f,
                center = Offset(size.width * 0.20f, size.height * 0.84f)
            )
            drawCircle(
                color = accent.copy(alpha = 0.12f),
                radius = size.minDimension * 0.18f,
                center = Offset(size.width * 0.5f, size.height * 0.5f)
            )
        }
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = accent.copy(alpha = 0.9f),
            modifier = Modifier.fillMaxSize(0.32f)
        )
        if (!artUri.isNullOrBlank()) {
            AsyncImage(
                model = artUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
