package com.cadence.music.appleui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.R

/**
 * 1:1 pixel-ruler calibrated measurements extracted from Pixel 8a (411.4dp wide)
 * Apple Music screenshots and iOS 26 morphing bottom chrome reference.
 */
object AppleRuler {
    val PlayerGutter = 32.dp
    val BrowseGutter = 20.dp

    // Now Playing standard artwork & framing
    val ArtworkSize = 308.dp
    val ArtworkRadius = 12.dp
    val CompactArtSize = 58.dp
    val CompactArtRadius = 8.dp
    val GrabberWidth = 36.dp
    val GrabberHeight = 5.dp

    // Title / Action circles
    val ActionCircleSize = 28.dp
    val ActionCircleGap = 16.dp
    val MarqueeFadeWidth = 16.dp

    // Pinned bottom dock (shared identically across Player, Lyrics, Up Next)
    val ScrubberHeight = 7.dp
    val ScrubberActiveHeight = 12.dp
    val LosslessWidth = 80.dp
    val LosslessHeight = 20.dp
    val LosslessRadius = 4.dp
    val TransportTouchTarget = 68.dp
    val TransportPlaySize = 39.dp
    val TransportSkipWidth = 45.dp
    val TransportSkipHeight = 25.dp
    val VolumeHeight = 6.dp
    val VolumeActiveHeight = 10.dp
    val ModeIconSize = 20.dp
    val ModePillWidth = 34.dp
    val ModePillHeight = 28.dp
    val ModePillRadius = 8.dp

    // Lyrics & Up Next
    val LyricFontSize = 32.sp
    val LyricLineHeight = 39.sp
    val SingPillWidth = 42.dp
    val UpNextPillHeight = 38.dp
    val UpNextPillGap = 12.dp
    val QueueArtSize = 48.dp
    val QueueArtRadius = 6.dp
    val QueueRowPitch = 60.dp

    // Solid non-glass morphing bottom chrome (Compact < 600dp)
    val NavPillHeight = 56.dp
    val MiniPlayerExpandedHeight = 54.dp
    val MiniPlayerRowGap = 8.dp
    val NavSearchGap = 10.dp
    val BottomScrimHeight = 140.dp
    val BrowseBottomPadding = 168.dp
}

object ApplePalette {
    val BrandRed = Color(0xFFFA233B)
    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF1C1C1E)
    val SolidPillDark = Color(0xFF242426)
    val SolidPillElevated = Color(0xFF2C2C2E)
    val SolidPillActiveCapsule = Color(0xFF3A3A3D)
    val SolidPillBorder = Color(0x1EFFFFFF)

    val VibrancyPrimary = Color(0xF0FFFFFF)   // 94%
    val VibrancySecondary = Color(0xA6FFFFFF) // 65%
    val VibrancyTertiary = Color(0x6BFFFFFF)  // 42%
    val VibrancyMuted = Color(0x52FFFFFF)     // 32%
    val VibrancyFaint = Color(0x38FFFFFF)     // 22%
    val VibrancyFill = Color(0x20FFFFFF)      // 12%
    val HairlineDark = Color(0x26FFFFFF)      // 15%
}

enum class AppleNavTab(val label: String) {
    Home("Home"),
    New("New"),
    Radio("Radio"),
    Library("Library")
}

enum class PlayerMode { ARTWORK, LYRICS, QUEUE }

enum class AppleRepeatMode { OFF, ALL, ONE }

enum class LayoutClass { COMPACT_PHONE, FOLDABLE_DUO, TABLET_IPAD, DESKTOP_MAC }

@Immutable
data class AppleLyricLine(
    val timeSec: Int,
    val words: List<String>
)

@Immutable
data class AppleTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumYear: String,
    val genre: String,
    val badgeLabel: String,
    val durationSec: Int,
    @DrawableRes val artRes: Int,
    @DrawableRes val blurBgRes: Int,
    val accentColor: Color,
    val warmPillTint: Color,
    val isFeaturedMotionPoster: Boolean,
    val editorialNote: String,
    val lyrics: List<AppleLyricLine>
)

object AppleCatalog {
    val tracks: List<AppleTrack> = listOf(
        AppleTrack(
            id = "solar_drift",
            title = "Solar Drift (From \"Golden Archways\")",
            artist = "Kairo Solis, Arijit Sen & Maya Rao",
            album = "Golden Archways — Single",
            albumYear = "2026",
            genre = "Cinematic Pop",
            badgeLabel = "Lossless",
            durationSec = 268,
            artRes = R.drawable.art_solar_drift,
            blurBgRes = R.drawable.bg_solar_drift,
            accentColor = Color(0xFFE09145),
            warmPillTint = Color(0xFFF6BCA5),
            isFeaturedMotionPoster = false,
            editorialNote = "Warm sandstone acoustics and soaring strings woven into a golden-hour love ballad.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("Golden", "light", "across", "the", "courtyard", "stone")),
                AppleLyricLine(12, listOf("Every", "shadow", "melts", "before", "your", "name")),
                AppleLyricLine(24, listOf("Hold", "the", "evening", "still", "inside", "our", "hands")),
                AppleLyricLine(36, listOf("Drifting", "slowly", "through", "the", "amber", "haze")),
                AppleLyricLine(48, listOf("Every", "quiet", "promise", "starts", "to", "glow")),
                AppleLyricLine(60, listOf("We", "are", "weightless", "where", "the", "archways", "meet"))
            )
        ),
        AppleTrack(
            id = "midnight_velvet",
            title = "Midnight Velvet",
            artist = "Clara Vance & The Echoes",
            album = "After Rain (Dolby Atmos Edition)",
            albumYear = "2026",
            genre = "Electronic",
            badgeLabel = "Dolby Atmos",
            durationSec = 233,
            artRes = R.drawable.art_midnight_velvet,
            blurBgRes = R.drawable.bg_midnight_velvet,
            accentColor = Color(0xFFD94FA8),
            warmPillTint = Color(0xFFF3B8DC),
            isFeaturedMotionPoster = true,
            editorialNote = "Rain-soaked analog synths and spatial vocal harmonies built for late-night drives.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("City", "lights", "dissolve", "into", "the", "rain")),
                AppleLyricLine(12, listOf("Silver", "reflections", "on", "the", "windowpane")),
                AppleLyricLine(24, listOf("Hold", "the", "frequency", "until", "the", "morning", "breaks")),
                AppleLyricLine(36, listOf("Every", "heartbeat", "echoing", "across", "the", "glass")),
                AppleLyricLine(48, listOf("Midnight", "velvet", "spinning", "in", "the", "quiet", "dark")),
                AppleLyricLine(60, listOf("We", "are", "weightless", "moving", "through", "the", "neon", "glow"))
            )
        ),
        AppleTrack(
            id = "azure_tide",
            title = "Azure Tide",
            artist = "Mina Kurosawa",
            album = "Volcanic Coast",
            albumYear = "2026",
            genre = "Ambient",
            badgeLabel = "Hi-Res Lossless",
            durationSec = 249,
            artRes = R.drawable.art_azure_tide,
            blurBgRes = R.drawable.bg_azure_tide,
            accentColor = Color(0xFF39B2C6),
            warmPillTint = Color(0xFFB5E6EE),
            isFeaturedMotionPoster = true,
            editorialNote = "Oceanic field recordings layered over crystalline Rhodes chords and sub-bass tides.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("Salt", "and", "horizon", "folding", "into", "blue")),
                AppleLyricLine(14, listOf("Basalt", "shorelines", "breathing", "with", "the", "swell")),
                AppleLyricLine(28, listOf("Let", "the", "current", "carry", "what", "we", "left")),
                AppleLyricLine(42, listOf("Open", "water", "shining", "in", "the", "mist"))
            )
        ),
        AppleTrack(
            id = "emerald_pulse",
            title = "Emerald Pulse",
            artist = "Nadia Osei",
            album = "Canopy Sessions",
            albumYear = "2025",
            genre = "Indie Folk",
            badgeLabel = "Lossless",
            durationSec = 214,
            artRes = R.drawable.art_emerald_pulse,
            blurBgRes = R.drawable.bg_emerald_pulse,
            accentColor = Color(0xFF6BBF7A),
            warmPillTint = Color(0xFFCDEBD1),
            isFeaturedMotionPoster = false,
            editorialNote = "Fingerpicked acoustic textures illuminated by warm tape reverb and intimate vocals.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("Morning", "mist", "between", "the", "cedar", "trees")),
                AppleLyricLine(13, listOf("Sunbeams", "falling", "softly", "on", "the", "moss")),
                AppleLyricLine(26, listOf("Listen", "closely", "to", "the", "quiet", "pulse")),
                AppleLyricLine(39, listOf("Every", "leaf", "remembers", "how", "to", "breathe"))
            )
        ),
        AppleTrack(
            id = "crimson_horizon",
            title = "Crimson Horizon",
            artist = "Soren Lind & Kora",
            album = "Dunes at Dusk",
            albumYear = "2025",
            genre = "Alternative",
            badgeLabel = "Dolby Atmos",
            durationSec = 256,
            artRes = R.drawable.art_crimson_horizon,
            blurBgRes = R.drawable.bg_crimson_horizon,
            accentColor = Color(0xFFD65E5E),
            warmPillTint = Color(0xFFF4C1BE),
            isFeaturedMotionPoster = true,
            editorialNote = "Widescreen desert guitars and crescent-moon percussion mixed for Spatial Audio.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("Red", "sand", "shifting", "under", "crescent", "skies")),
                AppleLyricLine(15, listOf("Footsteps", "fading", "on", "the", "distant", "ridge")),
                AppleLyricLine(30, listOf("Follow", "the", "horizon", "till", "the", "stars", "arrive"))
            )
        ),
        AppleTrack(
            id = "silver_echo",
            title = "Silver Echo",
            artist = "Lukas Lindholm",
            album = "Glacial Nocturnes",
            albumYear = "2025",
            genre = "Modern Classical",
            badgeLabel = "Hi-Res Lossless",
            durationSec = 281,
            artRes = R.drawable.art_silver_echo,
            blurBgRes = R.drawable.bg_silver_echo,
            accentColor = Color(0xFF6B8FB5),
            warmPillTint = Color(0xFFC5D8EC),
            isFeaturedMotionPoster = false,
            editorialNote = "Felt-piano motifs and cello harmonics recorded in an alpine concert hall.",
            lyrics = listOf(
                AppleLyricLine(0, listOf("Moonlight", "resting", "on", "the", "frozen", "lake")),
                AppleLyricLine(16, listOf("Still", "reflections", "of", "the", "silver", "peaks")),
                AppleLyricLine(32, listOf("Silence", "answering", "a", "single", "chord"))
            )
        )
    )
}

fun formatTimeSeconds(seconds: Int): String {
    val clamped = seconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}
