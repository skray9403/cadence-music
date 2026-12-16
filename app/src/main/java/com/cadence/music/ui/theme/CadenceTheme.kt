package com.cadence.music.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.AppThemeMode

private val CadenceExpressiveLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F2FA),
    surfaceContainer = Color(0xFFEEECF5),
    surfaceContainerHigh = Color(0xFFE8E5F0),
    surfaceContainerHighest = Color(0xFFE2DFEA),
)

private val CadenceExpressiveDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = Color(0xFF2B2930),
    onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    surfaceContainerHighest = Color(0xFF36343B),
)

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val CadenceTypography = Typography(
    displayLarge = TextStyle(fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.0).sp),
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp),
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.75).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontSize = 15.5.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp, fontFeatureSettings = "tnum"),
)

private val CadenceExpressiveAmoledColorScheme: ColorScheme = CadenceExpressiveDarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0E12),
    surfaceContainer = Color(0xFF141418),
    surfaceContainerHigh = Color(0xFF1C1C22),
    surfaceContainerHighest = Color(0xFF26262E),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CadenceTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentSeed: Color? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
        AppThemeMode.SYSTEM -> darkTheme
    }
    val dynamicBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (isDark) CadenceExpressiveDarkColorScheme else CadenceExpressiveLightColorScheme
    }
    val baseScheme = if (themeMode == AppThemeMode.AMOLED) {
        dynamicBase.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0E0E12),
            surfaceContainer = Color(0xFF141418),
            surfaceContainerHigh = Color(0xFF1C1C22),
            surfaceContainerHighest = Color(0xFF26262E),
        )
    } else dynamicBase

    // Twine-inspired full tonal dynamic color scheme derived from active artwork seed,
    // preserving pure-black AMOLED surfaces while tinting containers & outlines smoothly.
    val targetScheme = remember(baseScheme, accentSeed, isDark, themeMode) {
        if (accentSeed == null) {
            if (isDark) {
                baseScheme.copy(
                    onSurface = Color(0xFFF3F0F7),
                    onSurfaceVariant = Color(0xFFC7C2D0),
                )
            } else baseScheme
        } else {
            val isAmoled = themeMode == AppThemeMode.AMOLED
            val mutedSeed = lerp(accentSeed, Color(0xFF888692), 0.42f)
            val primary = if (isDark) {
                val lifted = lerp(mutedSeed, Color(0xFFF4F3F8), if (mutedSeed.luminance() < 0.28f) 0.56f else 0.40f)
                if (lifted.luminance() < 0.44f) lerp(lifted, Color.White, 0.25f) else lifted
            } else {
                val deepened = lerp(mutedSeed, Color(0xFF1A1822), if (mutedSeed.luminance() > 0.35f) 0.52f else 0.26f)
                if (deepened.luminance() > 0.28f) lerp(deepened, Color(0xFF121018), 0.30f) else deepened
            }
            val primaryContainer = if (isDark) {
                lerp(mutedSeed, Color(0xFF2E2D38), 0.50f)
            } else {
                lerp(mutedSeed, Color.White, 0.78f)
            }
            val secondary = if (isDark) {
                lerp(mutedSeed, Color(0xFFE0DCE8), 0.52f)
            } else {
                lerp(mutedSeed, Color(0xFF45404E), 0.48f)
            }
            val secondaryContainer = if (isDark) {
                lerp(mutedSeed, Color(0xFF25242E), 0.64f)
            } else {
                lerp(mutedSeed, Color.White, 0.85f)
            }
            val surfaceTintBase = if (isDark) Color(0xFF111116) else Color(0xFFFAF8FF)
            val surface = if (isAmoled) Color(0xFF000000) else lerp(surfaceTintBase, mutedSeed, if (isDark) 0.035f else 0.02f)
            val surfaceContainerLowest = when {
                isAmoled -> Color(0xFF000000)
                isDark -> lerp(Color(0xFF0B0B10), mutedSeed, 0.025f)
                else -> Color(0xFFFFFFFF)
            }
            val surfaceContainerLow = when {
                isAmoled -> lerp(Color(0xFF101016), mutedSeed, 0.05f)
                isDark -> lerp(Color(0xFF18181F), mutedSeed, 0.05f)
                else -> lerp(Color(0xFFF5F4F8), mutedSeed, 0.03f)
            }
            val surfaceContainer = when {
                isAmoled -> lerp(Color(0xFF17171F), mutedSeed, 0.065f)
                isDark -> lerp(Color(0xFF1F1F27), mutedSeed, 0.065f)
                else -> lerp(Color(0xFFEFEEF4), mutedSeed, 0.045f)
            }
            val surfaceContainerHigh = when {
                isAmoled -> lerp(Color(0xFF20202A), mutedSeed, 0.08f)
                isDark -> lerp(Color(0xFF282832), mutedSeed, 0.08f)
                else -> lerp(Color(0xFFE8E6EE), mutedSeed, 0.06f)
            }
            val surfaceContainerHighest = when {
                isAmoled -> lerp(Color(0xFF2A2A36), mutedSeed, 0.10f)
                isDark -> lerp(Color(0xFF32323E), mutedSeed, 0.10f)
                else -> lerp(Color(0xFFE1DFE8), mutedSeed, 0.075f)
            }
            val outlineVariant = lerp(if (isDark) Color(0xFF4C4956) else Color(0xFFCAC4D0), mutedSeed, 0.12f)
            baseScheme.copy(
                primary = primary,
                onPrimary = if (primary.luminance() > 0.34f) Color(0xFF14131A) else Color.White,
                primaryContainer = primaryContainer,
                onPrimaryContainer = if (primaryContainer.luminance() > 0.42f) Color(0xFF14131A) else Color(0xFFF6F4FC),
                secondary = secondary,
                onSecondary = if (secondary.luminance() > 0.34f) Color(0xFF14131A) else Color.White,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = if (secondaryContainer.luminance() > 0.42f) Color(0xFF14131A) else Color(0xFFF0EDF7),
                onSurface = if (isDark) Color(0xFFF3F0F7) else Color(0xFF1A1820),
                onSurfaceVariant = if (isDark) Color(0xFFC7C2D0) else Color(0xFF45414D),
                background = surface,
                surface = surface,
                surfaceContainerLowest = surfaceContainerLowest,
                surfaceContainerLow = surfaceContainerLow,
                surfaceContainer = surfaceContainer,
                surfaceContainerHigh = surfaceContainerHigh,
                surfaceContainerHighest = surfaceContainerHighest,
                outlineVariant = outlineVariant,
            )
        }
    }

    val colorAnimSpec = remember { tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing) }
    val animPrimary by animateColorAsState(targetScheme.primary, colorAnimSpec, label = "dynPrimary")
    val animPrimaryContainer by animateColorAsState(targetScheme.primaryContainer, colorAnimSpec, label = "dynPrimaryContainer")
    val animSecondary by animateColorAsState(targetScheme.secondary, colorAnimSpec, label = "dynSecondary")
    val animSecondaryContainer by animateColorAsState(targetScheme.secondaryContainer, colorAnimSpec, label = "dynSecondaryContainer")
    val animSurface by animateColorAsState(targetScheme.surface, colorAnimSpec, label = "dynSurface")
    val animSurfaceContainerLow by animateColorAsState(targetScheme.surfaceContainerLow, colorAnimSpec, label = "dynSurfaceLow")
    val animSurfaceContainer by animateColorAsState(targetScheme.surfaceContainer, colorAnimSpec, label = "dynSurfaceContainer")
    val animSurfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, colorAnimSpec, label = "dynSurfaceHigh")
    val animSurfaceContainerHighest by animateColorAsState(targetScheme.surfaceContainerHighest, colorAnimSpec, label = "dynSurfaceHighest")
    val animOutlineVariant by animateColorAsState(targetScheme.outlineVariant, colorAnimSpec, label = "dynOutlineVariant")

    val finalScheme = targetScheme.copy(
        primary = animPrimary,
        primaryContainer = animPrimaryContainer,
        secondary = animSecondary,
        secondaryContainer = animSecondaryContainer,
        background = animSurface,
        surface = animSurface,
        surfaceContainerLow = animSurfaceContainerLow,
        surfaceContainer = animSurfaceContainer,
        surfaceContainerHigh = animSurfaceContainerHigh,
        surfaceContainerHighest = animSurfaceContainerHighest,
        outlineVariant = animOutlineVariant,
    )

    ProvideCadenceMotion {
        val motionTokens = LocalCadenceMotion.current
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            motionScheme = motionTokens,
            shapes = CadenceShapes,
            typography = CadenceTypography,
        ) {
            CompositionLocalProvider(
                LocalIndication provides CadenceReactiveIndication,
                content = content,
            )
        }
    }
}
