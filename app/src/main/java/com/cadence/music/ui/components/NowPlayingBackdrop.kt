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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
    float t = uTime * 0.24;

    float2 p1 = float2(0.18 + 0.16 * sin(t * 0.9), 0.16 + 0.14 * cos(t * 0.7));
    float2 p2 = float2(0.84 + 0.14 * cos(t * 0.8), 0.34 + 0.18 * sin(t * 1.0));
    float2 p3 = float2(0.32 + 0.20 * sin(t * 0.6 + 2.1), 0.74 + 0.14 * cos(t * 0.85));
    float2 p4 = float2(0.76 + 0.16 * cos(t * 0.7 + 1.1), 0.82 + 0.12 * sin(t * 0.65));

    float d1 = exp(-4.2 * dot(uv - p1, uv - p1));
    float d2 = exp(-3.8 * dot(uv - p2, uv - p2));
    float d3 = exp(-3.5 * dot(uv - p3, uv - p3));
    float d4 = exp(-4.4 * dot(uv - p4, uv - p4));

    half3 col = uBase.rgb;
    col = mix(col, uColor1.rgb, clamp(d1 * 0.82, 0.0, 0.82));
    col = mix(col, uColor2.rgb, clamp(d2 * 0.72, 0.0, 0.74));
    col = mix(col, uColor3.rgb, clamp(d3 * 0.56, 0.0, 0.60));
    col = mix(col, uColor1.rgb * half3(0.65), clamp(d4 * 0.42, 0.0, 0.45));

    // Apple Music deep contrast curve + bottom control vignette
    float topVig = smoothstep(0.0, 0.18, uv.y);
    float botVig = smoothstep(0.38, 1.0, uv.y);
    col *= mix(0.82, 1.0, topVig);
    col *= mix(1.0, 0.44, botVig);
    return half4(col, 1.0);
}
"""

private fun deepenForMood(color: Color, targetMaxLum: Float): Color {
    val lum = color.luminance()
    return if (lum > targetMaxLum) {
        val ratio = ((lum - targetMaxLum) / lum.coerceAtLeast(0.01f)).coerceIn(0.28f, 0.72f)
        lerp(color, Color(0xFF0A0808), ratio)
    } else {
        lerp(color, Color(0xFF070607), 0.24f)
    }
}

@Composable
fun AgslFluidNowPlayingBackdrop(
    topColor: Color,
    bottomColor: Color,
    accentColor: Color,
    isPlaying: Boolean,
    animateMotion: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val motion = LocalCadenceMotion.current
    val deepTop = remember(topColor) { deepenForMood(topColor, 0.18f) }
    val deepMid = remember(bottomColor, accentColor) { deepenForMood(lerp(bottomColor, accentColor, 0.35f), 0.14f) }
    val deepLow = remember(bottomColor) { deepenForMood(bottomColor, 0.09f) }
    val baseColor = remember(deepLow) { lerp(deepLow, Color(0xFF060507), 0.62f) }

    val c1 by animateColorAsState(deepTop, motion.defaultEffects(), label = "agslC1")
    val c2 by animateColorAsState(deepMid, motion.defaultEffects(), label = "agslC2")
    val c3 by animateColorAsState(deepLow, motion.defaultEffects(), label = "agslC3")
    val base by animateColorAsState(baseColor, motion.defaultEffects(), label = "agslBase")

    val time = if (animateMotion && isPlaying && !motion.reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "agslTime")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 62.8318f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 42_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "uTime",
        ).value
    } else {
        1.2f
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
                shader.setColorUniform("uBase", android.graphics.Color.valueOf(base.red, base.green, base.blue, 1f))
                drawRect(brush = brush)
            }.isSuccess
            if (!ok) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(c1, c2, base)),
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(c1, c2, base),
                        center = Offset(260f, 320f),
                        radius = 1280f,
                    ),
                ),
        )
    }
}
