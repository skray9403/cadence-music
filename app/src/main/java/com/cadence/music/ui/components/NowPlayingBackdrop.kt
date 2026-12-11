package com.cadence.music.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.cadence.music.ui.theme.LocalCadenceMotion

private const val FLUID_MESH_AGSL = """
uniform float2 uResolution;
uniform float uTime;
layout(color) uniform half4 uColor1;
layout(color) uniform half4 uColor2;
layout(color) uniform half4 uColor3;
layout(color) uniform half4 uBase;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0));
    float t = uTime * 0.22;

    float2 p1 = float2(0.28 + 0.22 * sin(t * 1.1), 0.24 + 0.18 * cos(t * 0.9));
    float2 p2 = float2(0.76 + 0.18 * cos(t * 0.8), 0.44 + 0.22 * sin(t * 1.2));
    float2 p3 = float2(0.45 + 0.24 * sin(t * 0.7 + 1.8), 0.78 + 0.16 * cos(t * 1.0));

    float d1 = exp(-3.4 * dot(uv - p1, uv - p1));
    float d2 = exp(-3.2 * dot(uv - p2, uv - p2));
    float d3 = exp(-3.0 * dot(uv - p3, uv - p3));

    half3 col = uBase.rgb;
    col = mix(col, uColor1.rgb, clamp(d1 * 0.82, 0.0, 0.85));
    col = mix(col, uColor2.rgb, clamp(d2 * 0.74, 0.0, 0.80));
    col = mix(col, uColor3.rgb, clamp(d3 * 0.58, 0.0, 0.65));

    float vig = smoothstep(0.0, 0.95, uv.y);
    col *= mix(1.0, 0.50, vig);
    return half4(col, 1.0);
}
"""

fun fluidPaletteColors(paletteKey: String): Triple<Color, Color, Color> = when (paletteKey) {
    "cobalt" -> Triple(Color(0xFFB91C47), Color(0xFF1E3A8A), Color(0xFF311042))
    "amber" -> Triple(Color(0xFFB45309), Color(0xFF7C2D12), Color(0xFF3B1D0A))
    "sage" -> Triple(Color(0xFF065F46), Color(0xFF0F766E), Color(0xFF062C24))
    else -> Triple(Color(0xFF86198F), Color(0xFF3730A3), Color(0xFF1E1035))
}

@Composable
fun AgslFluidNowPlayingBackdrop(
    paletteKey: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val (raw1, raw2, raw3) = fluidPaletteColors(paletteKey)
    val motion = LocalCadenceMotion.current
    val c1 by animateColorAsState(raw1, motion.defaultEffects(), label = "agslC1")
    val c2 by animateColorAsState(raw2, motion.defaultEffects(), label = "agslC2")
    val c3 by animateColorAsState(raw3, motion.defaultEffects(), label = "agslC3")

    val time = if (isPlaying && !motion.reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "agslTime")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 62.8318f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "uTime"
        ).value
    } else {
        0f
    }

    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FLUID_MESH_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val brush = remember(shader) { ShaderBrush(shader) }
        Canvas(modifier = modifier.fillMaxSize()) {
            val ok = runCatching {
                shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                shader.setFloatUniform("uTime", time)
                shader.setColorUniform("uColor1", android.graphics.Color.valueOf(c1.red, c1.green, c1.blue, 1f))
                shader.setColorUniform("uColor2", android.graphics.Color.valueOf(c2.red, c2.green, c2.blue, 1f))
                shader.setColorUniform("uColor3", android.graphics.Color.valueOf(c3.red, c3.green, c3.blue, 1f))
                shader.setColorUniform("uBase", android.graphics.Color.valueOf(0.03f, 0.03f, 0.04f, 1f))
                drawRect(brush = brush)
            }.isSuccess
            if (!ok) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(c1.copy(alpha = 0.7f), c2.copy(alpha = 0.5f), Color(0xFF060609)))
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = 0.72f), c2.copy(alpha = 0.45f), Color(0xFF060609)),
                        center = Offset(300f, 360f),
                        radius = 1200f
                    )
                )
        )
    }
}
