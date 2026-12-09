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
        primary = Color(0xFF235284),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD4E4FF),
        onPrimaryContainer = Color(0xFF001C39),
        secondary = Color(0xFF535F70),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD7E3F7),
        onSecondaryContainer = Color(0xFF101C2B),
        tertiary = Color(0xFF6B5778),
        surface = Color(0xFFF7F9FC),
        onSurface = Color(0xFF181C20),
        surfaceVariant = Color(0xFFE0E2EC),
        onSurfaceVariant = Color(0xFF43474E),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF1F4F9),
        surfaceContainer = Color(0xFFEBEEF3),
        surfaceContainerHigh = Color(0xFFE5E8ED),
        surfaceContainerHighest = Color(0xFFDFE2E7)
    )
    "sage" -> lightColorScheme(
        primary = Color(0xFF346941),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB7F1BE),
        onPrimaryContainer = Color(0xFF00210A),
        secondary = Color(0xFF516351),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD4E8D1),
        onSecondaryContainer = Color(0xFF0F1F11),
        tertiary = Color(0xFF39656C),
        surface = Color(0xFFF6FBF3),
        onSurface = Color(0xFF181D18),
        surfaceVariant = Color(0xFFDDE5DA),
        onSurfaceVariant = Color(0xFF424941),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F5ED),
        surfaceContainer = Color(0xFFEAEFE7),
        surfaceContainerHigh = Color(0xFFE5EAE2),
        surfaceContainerHighest = Color(0xFFDFE4DC)
    )
    "amber" -> lightColorScheme(
        primary = Color(0xFF8A5200),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDDB7),
        onPrimaryContainer = Color(0xFF2C1600),
        secondary = Color(0xFF725A42),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFEDDBE),
        onSecondaryContainer = Color(0xFF291806),
        tertiary = Color(0xFF57633A),
        surface = Color(0xFFFFF8F3),
        onSurface = Color(0xFF211A14),
        surfaceVariant = Color(0xFFF1E0D0),
        onSurfaceVariant = Color(0xFF50453A),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFBF2EA),
        surfaceContainer = Color(0xFFF5ECE3),
        surfaceContainerHigh = Color(0xFFEFE6DD),
        surfaceContainerHighest = Color(0xFFE9E0D7)
    )
    else -> lightColorScheme(
        primary = Color(0xFF9A4522),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBCD),
        onPrimaryContainer = Color(0xFF370E00),
        secondary = Color(0xFF77574B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFF8DFD4),
        onSecondaryContainer = Color(0xFF2C160D),
        tertiary = Color(0xFF695E2F),
        surface = Color(0xFFFBF9F6),
        onSurface = Color(0xFF201A17),
        surfaceVariant = Color(0xFFF5DED5),
        onSurfaceVariant = Color(0xFF53433D),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF5EFEA),
        surfaceContainer = Color(0xFFEFE8E1),
        surfaceContainerHigh = Color(0xFFE9E2DB),
        surfaceContainerHighest = Color(0xFFE3DCD5)
    )
}

private fun paletteDarkScheme(key: String): ColorScheme = when (key) {
    "cobalt" -> darkColorScheme(
        primary = Color(0xFFA5C9FF),
        onPrimary = Color(0xFF00315E),
        primaryContainer = Color(0xFF004884),
        onPrimaryContainer = Color(0xFFD4E4FF),
        secondary = Color(0xFFBBC7DB),
        secondaryContainer = Color(0xFF3C4858),
        onSecondaryContainer = Color(0xFFD7E3F7),
        surface = Color(0xFF101318),
        onSurface = Color(0xFFE1E2E8),
        onSurfaceVariant = Color(0xFFC3C6CF),
        surfaceContainerLowest = Color(0xFF0B0E13),
        surfaceContainerLow = Color(0xFF181C21),
        surfaceContainer = Color(0xFF1D2025),
        surfaceContainerHigh = Color(0xFF272A30),
        surfaceContainerHighest = Color(0xFF32353B)
    )
    "sage" -> darkColorScheme(
        primary = Color(0xFF9BD4A2),
        onPrimary = Color(0xFF003915),
        primaryContainer = Color(0xFF1A512B),
        onPrimaryContainer = Color(0xFFB7F1BE),
        secondary = Color(0xFFB8CCB5),
        secondaryContainer = Color(0xFF3A4B3A),
        onSecondaryContainer = Color(0xFFD4E8D1),
        surface = Color(0xFF101510),
        onSurface = Color(0xFFDFE4DC),
        onSurfaceVariant = Color(0xFFC1C9BF),
        surfaceContainerLowest = Color(0xFF0B0F0B),
        surfaceContainerLow = Color(0xFF181D18),
        surfaceContainer = Color(0xFF1C211C),
        surfaceContainerHigh = Color(0xFF262B26),
        surfaceContainerHighest = Color(0xFF313631)
    )
    "amber" -> darkColorScheme(
        primary = Color(0xFFFFB868),
        onPrimary = Color(0xFF492900),
        primaryContainer = Color(0xFF693D00),
        onPrimaryContainer = Color(0xFFFFDDB7),
        secondary = Color(0xFFE0C1A3),
        secondaryContainer = Color(0xFF58432C),
        onSecondaryContainer = Color(0xFFFEDDBE),
        surface = Color(0xFF17130E),
        onSurface = Color(0xFFEBE1D9),
        onSurfaceVariant = Color(0xFFD4C4B5),
        surfaceContainerLowest = Color(0xFF120E09),
        surfaceContainerLow = Color(0xFF201A14),
        surfaceContainer = Color(0xFF241E18),
        surfaceContainerHigh = Color(0xFF2F2922),
        surfaceContainerHighest = Color(0xFF3A332C)
    )
    else -> darkColorScheme(
        primary = Color(0xFFFFB599),
        onPrimary = Color(0xFF5A1D03),
        primaryContainer = Color(0xFF7B2F0E),
        onPrimaryContainer = Color(0xFFFFDBCD),
        secondary = Color(0xFFE7BDB0),
        secondaryContainer = Color(0xFF5D4035),
        onSecondaryContainer = Color(0xFFF8DFD4),
        surface = Color(0xFF171210),
        onSurface = Color(0xFFEDE0DB),
        onSurfaceVariant = Color(0xFFD8C2BA),
        surfaceContainerLowest = Color(0xFF120D0B),
        surfaceContainerLow = Color(0xFF201A17),
        surfaceContainer = Color(0xFF241E1B),
        surfaceContainerHigh = Color(0xFF2F2825),
        surfaceContainerHighest = Color(0xFF3A3330)
    )
}

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val CadenceTypography = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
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
