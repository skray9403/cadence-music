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

@Immutable
data class CadenceMotionTokens(
    val reducedMotion: Boolean,
) {
    fun <T> fastSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 4000f)
    } else {
        spring(dampingRatio = 0.6f, stiffness = 800f)
    }

    fun <T> defaultSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 3200f)
    } else {
        spring(dampingRatio = 0.8f, stiffness = 380f)
    }

    fun <T> slowSpatial(): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = 1.0f, stiffness = 2400f)
    } else {
        spring(dampingRatio = 0.8f, stiffness = 200f)
    }

    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 3800f)
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)
}

val LocalCadenceMotion = staticCompositionLocalOf {
    CadenceMotionTokens(reducedMotion = false)
}

@Composable
fun ProvideCadenceMotion(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
    val tokens = remember(reducedMotion) {
        CadenceMotionTokens(reducedMotion = reducedMotion)
    }
    CompositionLocalProvider(LocalCadenceMotion provides tokens, content = content)
}
