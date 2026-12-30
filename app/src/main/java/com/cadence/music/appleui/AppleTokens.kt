package com.cadence.music.appleui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.R

/**
 * 1:1 pixel-ruler calibrated measurements extracted from Pixel 8a (411.4dp wide)
 * Apple Music screenshots (1000145678.png, 1000145671.png, 1000145670.png)
 * and iOS 26 morphing bottom chrome reference.
 */
object AppleRuler {
    val PlayerGutter = 28.dp
    val BrowseGutter = 20.dp

    // Now Playing standard artwork & framing (1000145678.png)
    val ArtworkSize = 308.dp
    val ArtworkRadius = 12.dp
    val ArtworkShadowPlaying = 15.dp
    val ArtworkShadowPaused = 8.dp
    val CompactArtSize = 60.dp
    val CompactArtRadius = 8.dp
    val DetailCoverSize = 220.dp

    // Browse cards & list geometry
    val HeroCardWidth = 236.dp
    val HeroCardHeight = 292.dp
    val AlbumCardSize = 165.dp
    val ArtistAvatarSize = 92.dp
    val ArtistAvatarColumnWidth = 96.dp
    val TrackRowArtSize = 52.dp
    val SearchFieldHeight = 56.dp
    val HairlineWidth = 0.5.dp

    // Title / Action circles (visual 32dp inside 44dp invisible touch target)
    val ActionCircleSize = 32.dp
    val ActionCircleTouchTarget = 44.dp
    val ActionCircleGap = 10.dp
    val MarqueeFadeWidth = 16.dp

    // Pinned bottom dock (identical across Player, Lyrics, Up Next — volume bar removed for 1:1 1000145678.png)
    val ScrubberHeight = 6.dp
    val ScrubberActiveHeight = 10.dp
    val ScrubberTouchHeight = 44.dp
    val DockBottomPadding = 24.dp
    val DockScrubberToTransportGap = 50.dp
    val DockTransportToModesGap = 48.dp
    val TitleToScrubberGap = 2.dp
    val LosslessWidth = 80.dp
    val LosslessHeight = 20.dp
    val LosslessRadius = 4.dp
    val TransportTouchTarget = 66.dp
    val TransportPlaySize = 52.dp
    val TransportSkipWidth = 46.dp
    val TransportSkipHeight = 26.dp
    val ModeIconSize = 24.dp
    val ModePillWidth = 34.dp
    val ModePillHeight = 28.dp
    val ModePillRadius = 8.dp
    val ModeTouchTarget = 56.dp

    // Lyrics & Up Next
    val LyricFontSize = 34.sp
    val LyricLineHeight = 40.sp
    val LyricSecondaryFontSize = 22.sp
    val LyricSyncedLineGap = 32.dp
    val LyricStaticLineGap = 40.dp
    val LyricInstrumentalDotSize = 10.dp
    val LyricInstrumentalDotGap = 6.dp
    val LyricKaraokeFeatherWidth = 30.dp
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
    val ScrollCollapseThreshold = 28.dp
    val ScrollExpandThreshold = 20.dp

    // Browse 1:1 parity geometry (Home, New, Radio, Library, Search)
    val HomeHeroCardWidth = 254.dp
    val HomeHeroCardHeight = 338.dp
    val HomeHeroRadius = 14.dp
    val NewHeroCardWidth = 332.dp
    val NewHeroCardHeight = 212.dp
    val TopBarCircleSize = 40.dp
    val TopBarTouchTarget = 48.dp
    val SearchPillHeight = 50.dp
    val SearchActivePillHeight = 48.dp
    val LibraryCategoryRowHeight = 50.dp

    // Detail 1:1 parity geometry + Ed Sheeran measured scroll-blur & stretch thresholds
    val ArtistHeroHeight = 510.dp
    val AlbumHeroHeight = 470.dp
    val ArtistHeroTitleTopSpacer = 340.dp
    val ArtistPlayCircleSize = 72.dp
    val ArtistSecondaryCircleSize = 48.dp
    val AlbumPlayPillWidth = 160.dp
    val AlbumPlayPillHeight = 48.dp
    val DetailHeroParallaxFactor = 0.41f
    val DetailHeroBlurStartDp = 175.dp
    val DetailHeroBlurPeakDp = 260.dp
    val DetailHeroBlurMaxRadius = 28.dp
    val DetailHeroDockStartDp = 220.dp
    val DetailHeroDockEndDp = 285.dp
    val ArtistHeroDockStartDp = 315.dp
    val ArtistHeroDockEndDp = 365.dp
    val DetailHeroMaxOverscrollDp = 160.dp
}

object ApplePalette {
    val BrandRed = Color(0xFFFA233B)
    val BrandRedOnPill = Color(0xFFFF6174)
    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF1C1C1E)
    val BackdropBase = Color(0xFF141212)
    val SolidPillDark = Color(0xFF262628)
    val SolidPillElevated = Color(0xFF2C2C2E)
    val SolidPillActiveCapsule = Color(0xFF303033)
    val SolidPillBorder = Color(0x33FFFFFF)

    val VibrancyPrimary = Color(0xF0FFFFFF)   // 94%
    val VibrancySecondary = Color(0xA6FFFFFF) // 65%
    val VibrancyTertiary = Color(0x80FFFFFF)  // 50% (WCAG AA Normal on dark surfaces)
    val VibrancyMuted = Color(0x61FFFFFF)     // 38% (WCAG AA Large for 32sp upcoming lyrics)
    val VibrancyFaint = Color(0x38FFFFFF)     // 22%
    val VibrancyFill = Color(0x1FFFFFFF)      // 12% (v7.1.0 active indicator)
    val PlayerVibrancySecondary = Color(0x73FFFFFF) // 45%
    val PlayerVibrancyTertiary = Color(0x2EFFFFFF)  // 18%
    val PlayerVibrancyQuaternary = Color(0x14FFFFFF) // 8%
    val LyricsScrimBlack = Color(0x80000000)        // 50%
    val LyricsScrimWhite = Color(0x0DFFFFFF)        // 5%
    val MotionLegibilityBase = Color(0xB3171717)
    val HairlineDark = Color(0x26FFFFFF)      // 15%
    val SpecularBorder = Color(0x26FFFFFF)

    // Scrims, shadows, and interactive overlays (zero inline Color(0x...) in UI files)
    val BottomScrimMid = Color(0xCC000000)
    val BottomScrimSolid = Color(0xFA000000)
    val ShadowAmbient = Color(0x99000000)
    val ShadowElevated = Color(0xAA000000)
    val VignetteTop = Color(0x38000000)
    val VignetteMid = Color(0x14000000)
    val VignetteLower = Color(0x2E000000)
    val VignetteBottom = Color(0x52000000)
    val TopNavScrim = Color(0xE6000000)
    val PushBackDim = Color(0x55000000)
    val SheetBackdropScrim = Color(0x5C000000)

    val TransportPressFill = Color(0x1FFFFFFF)
    val TapHighlightPill = Color(0x26FFFFFF)
    val ActiveModePillBg = Color(0x40FFFFFF)
    val ActiveModePillInk = Color(0xF0FFFFFF)
    val ScrubberActiveFill = Color(0xFFFFFFFF)
    val ScrubberIdleFill = Color(0xF5FFFFFF)
    val ScrubberTrack = Color(0x36FFFFFF)
    val SingPillSurface = Color(0x991C1C1E)
    val SingPillBorder = Color(0x26FFFFFF)
    val SingPillActiveBg = Color(0xE6FFFFFF)
    val SingPillActiveInk = Color(0xFF1C1C1E)
    val FocusedFieldBorder = Color(0x33FFFFFF)
    val ActionButtonBg = Color(0xFF2C2C2E)
    val ActionCircleFrostedBg = Color(0x38FFFFFF)
    val LosslessPillBg = Color(0x2EFFFFFF)
    val FloatingTranslucentBar = Color(0xBF262628)
    val FloatingTranslucentMini = Color(0xDE222224)
    val DetailHeroBackdropDark = Color(0xFF0B0D10)
    val DetailTopCircleBg = Color(0x7A1C1C1E)
    val DetailTopCircleBorder = Color(0x28FFFFFF)
    val DetailFrostedButtonBg = Color(0x3DFFFFFF)
    val DetailFrostedCardBg = Color(0x1CFFFFFF)
    val DetailFrostedCardBorder = Color(0x26FFFFFF)
    val DetailPlayInk = Color(0xFF141212)
    val SearchTabBlue = Color(0xFF0A84FF)
    val RadioCardWhite = Color(0xFFFFFFFF)
    val RadioWordmarkDark = Color(0xFF2C2C2E)
}

enum class AppleNavTab(val label: String) {
    Home("Home"),
    New("New"),
    Radio("Radio"),
    Library("Library")
}

enum class PlayerMode { ARTWORK, LYRICS, QUEUE }

enum class AppleRepeatMode { OFF, ALL, ONE }

enum class LayoutClass { COMPACT_PHONE, COMPACT_LANDSCAPE, FOLDABLE_DUO, TABLET_IPAD, DESKTOP_MAC }

sealed interface BrowseRoute {
    data object TabRoot : BrowseRoute
    data class AlbumDetail(val trackId: String) : BrowseRoute
    data class ArtistDetail(val artistName: String) : BrowseRoute
    data class CollectionDetail(
        val browseId: String,
        val fallbackTitle: String,
        val fallbackSubtitle: String = "",
        val fallbackArtUrl: String? = null,
        val isArtist: Boolean = false,
        val isApplePlaylist: Boolean = false,
    ) : BrowseRoute
    data class GenreHub(
        val genreName: String,
        val startColorArgb: Long = 0xFF7A56EC,
        val endColorArgb: Long = 0xFF4227A8,
    ) : BrowseRoute
}

@Immutable
data class AppleLyricLine(
    val timeSec: Int,
    val words: List<String>,
    val startMs: Long = timeSec * 1000L,
    val endMs: Long = (timeSec + 5) * 1000L,
    val romanization: String? = null,
    val wordTimings: List<Pair<Long, String>> = emptyList(),
)

@Immutable
data class AppleTrack(
    val id: String,
    val title: String,
    val artist: String,
    val primaryArtist: String,
    val album: String,
    val albumYear: String,
    val releaseDate: String,
    val copyright: String,
    val genre: String,
    val badgeLabel: String,
    val durationSec: Int,
    @DrawableRes val artRes: Int,
    @DrawableRes val blurBgRes: Int,
    @DrawableRes val posterRes: Int?,
    val accentColor: Color,
    val warmPillTint: Color,
    val editorialNote: String,
    val artistBio: String,
    val lyrics: List<AppleLyricLine>,
    val artUrl: String? = null,
    val motionPosterUrl: String? = null,
    val motionPreviewUrl: String? = null,
    val motionBgColorHex: String? = null,
    val motionIsTall: Boolean = true,
    val backendTrackId: Long? = null,
)

private val PlaceholderSourceLabels = setOf(
    "yt music",
    "youtube music",
    "youtube",
    "lossless",
    "hi-res lossless",
    "dolby atmos",
    "spatial audio",
    "motion artwork",
    "unknown",
    "unknown album",
    "unknown artist",
)

fun isPlaceholderSourceLabel(raw: String): Boolean {
    val normalized = raw.trim().lowercase()
    return normalized.isEmpty() || normalized in PlaceholderSourceLabels
}

val AppleTrack.displayAlbum: String
    get() = album.trim().takeUnless { isPlaceholderSourceLabel(it) } ?: title

val AppleTrack.displayGenre: String?
    get() = genre.trim().takeUnless { isPlaceholderSourceLabel(it) }

val AppleTrack.displayYear: String?
    get() = albumYear.trim().takeIf { it.length == 4 && it.all(Char::isDigit) }

val AppleTrack.displayBadgeLabel: String?
    get() = badgeLabel.trim().takeUnless { isPlaceholderSourceLabel(it) }

val AppleTrack.heroEyebrow: String?
    get() = displayGenre?.uppercase() ?: displayYear

val AppleTrack.trackSubtitle: String
    get() {
        val cleanArtist = artist.trim().takeUnless { isPlaceholderSourceLabel(it) }
            ?: primaryArtist.trim().takeUnless { isPlaceholderSourceLabel(it) }
            ?: "Unknown Artist"
        val cleanAlbum = displayAlbum.takeUnless { it.equals(title.trim(), ignoreCase = true) }
        return if (cleanAlbum != null) "$cleanArtist · $cleanAlbum" else cleanArtist
    }

val AppleTrack.detailMetaLine: String
    get() {
        val parts = mutableListOf<String>()
        displayGenre?.let { parts.add(it.uppercase()) }
        displayYear?.let { parts.add(it) }
        if (parts.isEmpty() && durationSec > 0) {
            parts.add(formatTimeSeconds(durationSec))
        }
        return parts.joinToString("  ·  ")
    }

val AppleTrack.albumGridSubtitle: String
    get() = listOfNotNull(displayYear, displayGenre)
        .joinToString(" · ")
        .ifBlank { primaryArtist.trim().ifBlank { "" } }

object AppleCatalog {
    val tracks: List<AppleTrack> = listOf(
        AppleTrack(
            id = "solar_drift",
            title = "Solar Drift (From \"Golden Archways\")",
            artist = "Kairo Solis, Arijit Sen & Maya Rao",
            primaryArtist = "Kairo Solis",
            album = "Golden Archways — Single",
            albumYear = "2026",
            releaseDate = "17 July 2026",
            copyright = "℗ 2026 Solis Studio Recordings Pvt. Ltd.",
            genre = "Cinematic Pop",
            badgeLabel = "",
            durationSec = 268,
            artRes = R.drawable.art_solar_drift,
            blurBgRes = R.drawable.bg_solar_drift,
            posterRes = null,
            accentColor = Color(0xFFE09145),
            warmPillTint = Color(0xFFF6BCA5),
            editorialNote = "Warm sandstone acoustics and soaring strings woven into a golden-hour love ballad.",
            artistBio = "Kairo Solis blends orchestral Indian acoustics with widescreen ambient pop, recording live string sessions across Mumbai and Lisbon.",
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
            primaryArtist = "Clara Vance",
            album = "After Rain",
            albumYear = "2026",
            releaseDate = "04 October 2026",
            copyright = "℗ 2026 Velvet Signal Records",
            genre = "Electronic",
            badgeLabel = "",
            durationSec = 233,
            artRes = R.drawable.art_midnight_velvet,
            blurBgRes = R.drawable.bg_midnight_velvet,
            posterRes = R.drawable.poster_midnight_velvet,
            accentColor = Color(0xFFD94FA8),
            warmPillTint = Color(0xFFF3B8DC),
            editorialNote = "Rain-soaked analog synths and spatial vocal harmonies built for late-night drives.",
            artistBio = "Clara Vance crafts nocturnal analog synth landscapes, pairing Juno arpeggios with intimate close-mic vocals.",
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
            primaryArtist = "Mina Kurosawa",
            album = "Volcanic Coast",
            albumYear = "2026",
            releaseDate = "12 May 2026",
            copyright = "℗ 2026 Pacific Tape Collective",
            genre = "Ambient",
            badgeLabel = "",
            durationSec = 249,
            artRes = R.drawable.art_azure_tide,
            blurBgRes = R.drawable.bg_azure_tide,
            posterRes = null,
            accentColor = Color(0xFF39B2C6),
            warmPillTint = Color(0xFFB5E6EE),
            editorialNote = "Oceanic field recordings layered over crystalline Rhodes chords and sub-bass tides.",
            artistBio = "Tokyo-born composer Mina Kurosawa captures coastal hydrophone recordings and weaves them into meditative electronic suites.",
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
            primaryArtist = "Nadia Osei",
            album = "Canopy Sessions",
            albumYear = "2025",
            releaseDate = "28 November 2025",
            copyright = "℗ 2025 Cedar & Tape Music",
            genre = "Indie Folk",
            badgeLabel = "",
            durationSec = 214,
            artRes = R.drawable.art_emerald_pulse,
            blurBgRes = R.drawable.bg_emerald_pulse,
            posterRes = null,
            accentColor = Color(0xFF6BBF7A),
            warmPillTint = Color(0xFFCDEBD1),
            editorialNote = "Fingerpicked acoustic textures illuminated by warm tape reverb and intimate vocals.",
            artistBio = "Songwriter Nadia Osei records live to quarter-inch tape in timber studios, foregrounding nylon guitar and hushed choral harmonies.",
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
            primaryArtist = "Soren Lind",
            album = "Dunes at Dusk",
            albumYear = "2025",
            releaseDate = "09 September 2025",
            copyright = "℗ 2025 Horizon Soundscapes",
            genre = "Alternative",
            badgeLabel = "",
            durationSec = 256,
            artRes = R.drawable.art_crimson_horizon,
            blurBgRes = R.drawable.bg_crimson_horizon,
            posterRes = R.drawable.poster_crimson_horizon,
            accentColor = Color(0xFFD65E5E),
            warmPillTint = Color(0xFFF4C1BE),
            editorialNote = "Widescreen desert guitars and crescent-moon percussion shaped for open-highway listening.",
            artistBio = "Copenhagen duo Soren Lind & Kora fuse baritone desert guitars with hypnotic percussion built for open-highway listening.",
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
            primaryArtist = "Lukas Lindholm",
            album = "Glacial Nocturnes",
            albumYear = "2025",
            releaseDate = "19 December 2025",
            copyright = "℗ 2025 Nordic Chamber Classics",
            genre = "Modern Classical",
            badgeLabel = "",
            durationSec = 281,
            artRes = R.drawable.art_silver_echo,
            blurBgRes = R.drawable.bg_silver_echo,
            posterRes = null,
            accentColor = Color(0xFF6B8FB5),
            warmPillTint = Color(0xFFC5D8EC),
            editorialNote = "Felt-piano motifs and cello harmonics recorded in an alpine concert hall.",
            artistBio = "Pianist and composer Lukas Lindholm writes minimalist felt-piano nocturnes recorded in natural alpine acoustics.",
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

/**
 * Clean-room Apple Music Android v7.1.0 motion curves (live MP4 curve fits + static durations)
 * and 120 Hz ambient lyrics backdrop math (non-harmonic 120s/90s/70s loops, 2.1x paused slowdown).
 */
object AppleAuditCurves {
    const val CardNavigateDurationMs = 130
    val CardNavigateEasing = CubicBezierEasing(0.30f, 0.00f, 0.40f, 1.05f)

    const val MiniPlayerExpandDurationMs = 428
    val MiniPlayerExpandEasing = CubicBezierEasing(0.10f, 0.10f, 0.25f, 1.05f)

    const val PlayPauseToggleDurationMs = 168
    val PlayPauseToggleEasing = CubicBezierEasing(0.55f, 0.00f, 0.35f, 1.05f)

    const val NextTrackPressDurationMs = 150
    val NextTrackPressEasing = CubicBezierEasing(0.55f, 0.45f, 0.25f, 0.85f)

    const val BottomSheetSlideDurationMs = 150
    const val PageSlideDurationMs = 250
    const val PageSlideDownDurationMs = 300
    const val ShareLyricsFadeInMs = 50

    // Ambient Lyrics & Now Playing Backdrop math
    const val BackdropCrossfadeDurationMs = 1000
    val BackdropCrossfadeEasing = CubicBezierEasing(0.0f, 0.0f, 0.3f, 1.0f)
    const val BackdropPausedSlowMultiplier = 2.1f
    const val BackdropLoop1Ratio = 1.0f          // 120s period
    const val BackdropLoop2Ratio = 120f / 90f    // 90s period
    const val BackdropLoop3Ratio = 120f / 70f    // 70s period
    const val BackdropLightScrimAlphaWcag = 0.54f
    const val BackdropDarkScrimAlpha = 0.50f
}
