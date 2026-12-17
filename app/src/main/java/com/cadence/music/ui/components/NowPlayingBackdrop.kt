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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.cadence.music.ui.theme.LocalCadenceMotion
import kotlin.math.max
import kotlin.math.min

private const val FLUID_MESH_AGSL = """
uniform float2 uResolution;
uniform float uTime;
layout(color) uniform half4 uColor1;
layout(color) uniform half4 uColor2;
layout(color) uniform half4 uColor3;
layout(color) uniform half4 uBase;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0));
    float t = uTime;

    // Counter-clockwise primary orbit (~18s) blended with non-repeating harmonic lobes
    float2 p1 = float2(0.50 + 0.36 * cos(-t), 0.44 + 0.38 * sin(-t));
    float2 p2 = float2(0.52 + 0.34 * cos(t * 0.68 + 1.9), 0.50 + 0.36 * sin(t * 0.68 + 1.9));
    float2 p3 = float2(0.46 + 0.32 * sin(-t * 0.53 + 3.4), 0.62 + 0.30 * cos(-t * 0.53 + 2.2));
    float2 p4 = float2(0.54 + 0.30 * cos(t * 0.39 + 4.7), 0.32 + 0.28 * sin(t * 0.39 + 1.1));

    float d1 = exp(-2.9 * dot(uv - p1, uv - p1));
    float d2 = exp(-2.6 * dot(uv - p2, uv - p2));
    float d3 = exp(-2.8 * dot(uv - p3, uv - p3));
    float d4 = exp(-3.2 * dot(uv - p4, uv - p4));

    half3 col = uBase.rgb;
    col = mix(col, uColor1.rgb, clamp(d1 * 0.78, 0.0, 0.78));
    col = mix(col, uColor2.rgb, clamp(d2 * 0.68, 0.0, 0.68));
    col = mix(col, uColor3.rgb, clamp(d3 * 0.58, 0.0, 0.58));
    col = mix(col, uColor1.rgb * half3(0.85), clamp(d4 * 0.40, 0.0, 0.40));

    // Gentle Apple Music top/bottom framing without crushing the lower half to black
    float topVig = smoothstep(0.0, 0.14, uv.y);
    float botVig = smoothstep(0.45, 1.0, uv.y);
    col *= mix(0.90, 1.0, topVig);
    col *= mix(1.0, 0.84, botVig);
    return half4(col, 1.0);
}
"""

/**
 * Apple Music calibrated Now Playing lobe grading:
 * - Boosts chroma ~1.55x (preserving pure greys/neutrals)
 * - Clamps relative luminance Y <= targetMaxLum (L <= ~49% for bright covers)
 * - Gently lifts crushed near-black lobes so spatial color zones stay visible
 */
private fun gradeForAppleNowPlaying(color: Color, targetMaxLum: Float, minLum: Float = 0.035f): Color {
    val avg = (color.red + color.green + color.blue) / 3f
    val mx = max(color.red, max(color.green, color.blue))
    val mn = min(color.red, min(color.green, color.blue))
    val chroma = mx - mn
    val satBoost = if (chroma < 0.04f) 1.0f else 1.52f
    val boosted = Color(
        red = (avg + (color.red - avg) * satBoost).coerceIn(0f, 1f),
        green = (avg + (color.green - avg) * satBoost).coerceIn(0f, 1f),
        blue = (avg + (color.blue - avg) * satBoost).coerceIn(0f, 1f),
        alpha = 1f,
    )
    val lum = boosted.luminance()
    return when {
        lum > targetMaxLum -> {
            val scale = (targetMaxLum / lum.coerceAtLeast(0.01f)).coerceIn(0.42f, 0.92f)
            Color(
                red = (boosted.red * scale).coerceIn(0f, 0.72f),
                green = (boosted.green * scale).coerceIn(0f, 0.72f),
                blue = (boosted.blue * scale).coerceIn(0f, 0.72f),
                alpha = 1f,
            )
        }
        lum < minLum -> lerp(boosted, Color(0xFF3A2C34), 0.22f)
        else -> boosted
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
    val lobe1 = remember(topColor) { gradeForAppleNowPlaying(topColor, targetMaxLum = 0.21f) }
    val lobe2 = remember(bottomColor, accentColor) {
        gradeForAppleNowPlaying(lerp(bottomColor, accentColor, 0.40f), targetMaxLum = 0.19f)
    }
    val lobe3 = remember(bottomColor) { gradeForAppleNowPlaying(bottomColor, targetMaxLum = 0.17f) }
    val baseColor = remember(lobe1, lobe3) { lerp(lobe3, lobe1, 0.25f) }

    val c1State = animateColorAsState(lobe1, motion.defaultEffects(), label = "agslC1")
    val c2State = animateColorAsState(lobe2, motion.defaultEffects(), label = "agslC2")
    val c3State = animateColorAsState(lobe3, motion.defaultEffects(), label = "agslC3")
    val baseState = animateColorAsState(baseColor, motion.defaultEffects(), label = "agslBase")

    val timeState = if (animateMotion && !motion.reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "agslTime")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 62.83185f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 180_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "uTime",
        )
    } else {
        null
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
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    onDrawBehind {
                        val c1 = c1State.value
                        val c2 = c2State.value
                        val c3 = c3State.value
                        val base = baseState.value
                        val ok = runCatching {
                            shader.setFloatUniform("uTime", timeState?.value ?: 0.85f)
                            shader.setColorUniform("uColor1", android.graphics.Color.valueOf(c1.red, c1.green, c1.blue, 1f))
                            shader.setColorUniform("uColor2", android.graphics.Color.valueOf(c2.red, c2.green, c2.blue, 1f))
                            shader.setColorUniform("uColor3", android.graphics.Color.valueOf(c3.red, c3.green, c3.blue, 1f))
                            shader.setColorUniform("uBase", android.graphics.Color.valueOf(base.red, base.green, base.blue, 1f))
                            drawRect(brush = brush)
                        }.isSuccess
                        if (!ok) {
                            drawRect(brush = Brush.verticalGradient(listOf(c1, c2, base)))
                        }
                    }
                },
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    onDrawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(c1State.value, c2State.value, baseState.value),
                                center = Offset(260f, 320f),
                                radius = 1280f,
                            ),
                        )
                    }
                },
        )
    }
}
