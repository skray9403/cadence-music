package com.cadence.music.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.cadence.music.model.MotionPreset

@Immutable
data class CadenceMotionTokens(
    val preset: MotionPreset,
    val reducedMotion: Boolean
) {
    fun <T> fastSpatial(): SpringSpec<T> = when {
        reducedMotion -> spring(dampingRatio = 1.0f, stiffness = 4000f)
        preset == MotionPreset.EXPRESSIVE -> spring(dampingRatio = 0.6f, stiffness = 800f)
        else -> spring(dampingRatio = 0.9f, stiffness = 1400f)
    }

    fun <T> defaultSpatial(): SpringSpec<T> = when {
        reducedMotion -> spring(dampingRatio = 1.0f, stiffness = 3200f)
        preset == MotionPreset.EXPRESSIVE -> spring(dampingRatio = 0.8f, stiffness = 380f)
        else -> spring(dampingRatio = 0.9f, stiffness = 700f)
    }

    fun <T> slowSpatial(): SpringSpec<T> = when {
        reducedMotion -> spring(dampingRatio = 1.0f, stiffness = 2400f)
        preset == MotionPreset.EXPRESSIVE -> spring(dampingRatio = 0.8f, stiffness = 200f)
        else -> spring(dampingRatio = 0.9f, stiffness = 300f)
    }

    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 3800f)
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)
}

val LocalCadenceMotion = staticCompositionLocalOf {
    CadenceMotionTokens(preset = MotionPreset.EXPRESSIVE, reducedMotion = false)
}

@Composable
fun ProvideCadenceMotion(
    preset: MotionPreset,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val tokens = remember(preset, reducedMotion) {
        CadenceMotionTokens(preset = preset, reducedMotion = reducedMotion)
    }
    CompositionLocalProvider(LocalCadenceMotion provides tokens, content = content)
}
