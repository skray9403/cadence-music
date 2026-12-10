package com.cadence.music.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.MotionPreset
import com.cadence.music.model.ThemePreference

val AppleCrimson = Color(0xFFFF2D55)

private fun solidEditorialDarkScheme(): ColorScheme = darkColorScheme(
    primary = AppleCrimson,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3A0C18),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFFF6B81),
    secondaryContainer = Color(0xFF24161A),
    onSecondaryContainer = Color(0xFFFFD9E2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF8E8E93),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111114),
    surfaceContainer = Color(0xFF18181C),
    surfaceContainerHigh = Color(0xFF222227),
    surfaceContainerHighest = Color(0xFF2C2C32)
)

private fun solidEditorialLightScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFFFA233B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9DE),
    onPrimaryContainer = Color(0xFF3E000E),
    secondary = Color(0xFF6B575B),
    secondaryContainer = Color(0xFFF4E4E7),
    onSecondaryContainer = Color(0xFF26181B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D0D0F),
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6E6E73),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7FA),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFE5E5EA),
    surfaceContainerHighest = Color(0xFFD1D1D6)
)

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val CadenceTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
    bodyMedium = TextStyle(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, fontFeatureSettings = "tnum")
)

@Composable
fun CadenceTheme(
    paletteKey: String,
    themePreference: ThemePreference,
    dynamicColor: Boolean,
    motionPreset: MotionPreset,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val context = LocalContext.current
    val targetScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> solidEditorialDarkScheme()
        else -> solidEditorialLightScheme()
    }

    ProvideCadenceMotion(preset = motionPreset) {
        val motion = LocalCadenceMotion.current
        val effectsSpec = motion.defaultEffects<Color>()
        val animatedScheme = targetScheme.copy(
            primary = animateColorAsState(targetScheme.primary, effectsSpec, label = "primary").value,
            surface = animateColorAsState(targetScheme.surface, effectsSpec, label = "surface").value,
            surfaceContainer = animateColorAsState(targetScheme.surfaceContainer, effectsSpec, label = "surfaceCont").value
        )

        MaterialTheme(
            colorScheme = animatedScheme,
            shapes = CadenceShapes,
            typography = CadenceTypography,
            content = content
        )
    }
}
