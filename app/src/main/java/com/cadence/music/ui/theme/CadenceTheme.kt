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

private fun paletteLightScheme(key: String): ColorScheme = when (key) {
    "cobalt" -> lightColorScheme(
        primary = Color(0xFFE11D48),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9E2),
        onPrimaryContainer = Color(0xFF3E0016),
        secondary = Color(0xFF1E3A8A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDBEAFE),
        onSecondaryContainer = Color(0xFF0F172A),
        tertiary = Color(0xFF6366F1),
        surface = Color(0xFFF6F3EC),
        onSurface = Color(0xFF161310),
        surfaceVariant = Color(0xFFEAE4D9),
        onSurfaceVariant = Color(0xFF575049),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EDE4),
        surfaceContainer = Color(0xFFEBE6DC),
        surfaceContainerHigh = Color(0xFFE4DED3),
        surfaceContainerHighest = Color(0xFFDCD6C9)
    )
    "sage" -> lightColorScheme(
        primary = Color(0xFF059669),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD1FAE5),
        onPrimaryContainer = Color(0xFF022C22),
        secondary = Color(0xFF065F46),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFA7F3D0),
        onSecondaryContainer = Color(0xFF064E3B),
        tertiary = Color(0xFF0D9488),
        surface = Color(0xFFF6F3EC),
        onSurface = Color(0xFF161310),
        surfaceVariant = Color(0xFFE6E4DC),
        onSurfaceVariant = Color(0xFF51554D),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EDE4),
        surfaceContainer = Color(0xFFEBE6DC),
        surfaceContainerHigh = Color(0xFFE4DED3),
        surfaceContainerHighest = Color(0xFFDCD6C9)
    )
    "amber" -> lightColorScheme(
        primary = Color(0xFFD97706),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFEF3C7),
        onPrimaryContainer = Color(0xFF451A03),
        secondary = Color(0xFFB45309),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFDE68A),
        onSecondaryContainer = Color(0xFF451A03),
        tertiary = Color(0xFF92400E),
        surface = Color(0xFFF6F3EC),
        onSurface = Color(0xFF161310),
        surfaceVariant = Color(0xFFEDE4D7),
        onSurfaceVariant = Color(0xFF5A4E42),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EDE4),
        surfaceContainer = Color(0xFFEBE6DC),
        surfaceContainerHigh = Color(0xFFE4DED3),
        surfaceContainerHighest = Color(0xFFDCD6C9)
    )
    else -> lightColorScheme(
        primary = Color(0xFFC026D3),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFAE8FF),
        onPrimaryContainer = Color(0xFF4A044E),
        secondary = Color(0xFF6D28D9),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEDE9FE),
        onSecondaryContainer = Color(0xFF2E1065),
        tertiary = Color(0xFF7C3AED),
        surface = Color(0xFFF6F3EC),
        onSurface = Color(0xFF161310),
        surfaceVariant = Color(0xFFEBE3EB),
        onSurfaceVariant = Color(0xFF594E59),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1EDE4),
        surfaceContainer = Color(0xFFEBE6DC),
        surfaceContainerHigh = Color(0xFFE4DED3),
        surfaceContainerHighest = Color(0xFFDCD6C9)
    )
}

private fun paletteDarkScheme(key: String): ColorScheme = when (key) {
    "cobalt" -> darkColorScheme(
        primary = Color(0xFFFF375F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF4C0D1F),
        onPrimaryContainer = Color(0xFFFFD9E2),
        secondary = Color(0xFF60A5FA),
        secondaryContainer = Color(0xFF1E293B),
        onSecondaryContainer = Color(0xFFDBEAFE),
        surface = Color(0xFF050507),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = Color(0xFFA1A1AA),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF0D0D12),
        surfaceContainer = Color(0xFF14141B),
        surfaceContainerHigh = Color(0xFF1C1C26),
        surfaceContainerHighest = Color(0xFF262633)
    )
    "sage" -> darkColorScheme(
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF022C22),
        primaryContainer = Color(0xFF064E3B),
        onPrimaryContainer = Color(0xFFD1FAE5),
        secondary = Color(0xFF34D399),
        secondaryContainer = Color(0xFF122822),
        onSecondaryContainer = Color(0xFFA7F3D0),
        surface = Color(0xFF050507),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = Color(0xFFA1A1AA),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF0D110F),
        surfaceContainer = Color(0xFF131917),
        surfaceContainerHigh = Color(0xFF1B2421),
        surfaceContainerHighest = Color(0xFF25302C)
    )
    "amber" -> darkColorScheme(
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF1F1200),
        primaryContainer = Color(0xFF451A03),
        onPrimaryContainer = Color(0xFFFEF3C7),
        secondary = Color(0xFFFBBF24),
        secondaryContainer = Color(0xFF291D11),
        onSecondaryContainer = Color(0xFFFDE68A),
        surface = Color(0xFF050507),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = Color(0xFFA8A29E),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF110E0B),
        surfaceContainer = Color(0xFF191511),
        surfaceContainerHigh = Color(0xFF241E18),
        surfaceContainerHighest = Color(0xFF302820)
    )
    else -> darkColorScheme(
        primary = Color(0xFFE879F9),
        onPrimary = Color(0xFF2E0536),
        primaryContainer = Color(0xFF4A044E),
        onPrimaryContainer = Color(0xFFFAE8FF),
        secondary = Color(0xFFA78BFA),
        secondaryContainer = Color(0xFF231836),
        onSecondaryContainer = Color(0xFFEDE9FE),
        surface = Color(0xFF050507),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = Color(0xFFA1A1AA),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF100C14),
        surfaceContainer = Color(0xFF17121E),
        surfaceContainerHigh = Color(0xFF211A2B),
        surfaceContainerHighest = Color(0xFF2C2338)
    )
}

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val CadenceTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, fontFeatureSettings = "tnum")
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
        isDark -> paletteDarkScheme(paletteKey)
        else -> paletteLightScheme(paletteKey)
    }

    ProvideCadenceMotion(preset = motionPreset) {
        val motion = LocalCadenceMotion.current
        val effectsSpec = motion.defaultEffects<Color>()
        val animatedScheme = targetScheme.copy(
            primary = animateColorAsState(targetScheme.primary, effectsSpec, label = "primary").value,
            primaryContainer = animateColorAsState(targetScheme.primaryContainer, effectsSpec, label = "primaryCont").value,
            secondaryContainer = animateColorAsState(targetScheme.secondaryContainer, effectsSpec, label = "secCont").value,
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
