package com.cadence.music.appleui

/**
 * Pure-Kotlin motion math for the R3 shared-artwork Main <-> Lyrics <-> Up Next mode transition.
 *
 * Progress convention:
 * - 0f = Main hero artwork mode (PlayerMode.ARTWORK)
 * - 1f = Compact header mode (PlayerMode.LYRICS / PlayerMode.QUEUE)
 */
object AppleModeTransitionMotion {
    const val HERO_ARTWORK_SIZE_DP: Float = 308f
    const val COMPACT_ARTWORK_SIZE_DP: Float = 60f
    const val HERO_CORNER_RADIUS_DP: Float = 14f
    const val COMPACT_CORNER_RADIUS_DP: Float = 8f

    const val MAIN_BODY_FADE_END: Float = 0.42f
    const val COMPACT_HEADER_FADE_START: Float = 0.50f
    const val SECONDARY_BODY_FADE_START: Float = 0.40f
    const val SECONDARY_BODY_SLIDE_DP: Float = 14f

    const val SPRING_STIFFNESS: Float = 260f
    const val SPRING_DAMPING_RATIO: Float = 0.92f

    data class ModeArtworkFrame(
        val sizeDp: Float,
        val cornerRadiusDp: Float,
        val offsetXDp: Float,
        val offsetYDp: Float,
    )

    fun resolveTargetProgress(mode: PlayerMode): Float =
        if (mode == PlayerMode.ARTWORK) 0f else 1f

    fun resolveProgress(
        animatedProgress: Float,
        targetProgress: Float,
        reduceMotion: Boolean,
        forcedProgress: Float? = null,
    ): Float {
        if (forcedProgress != null) return forcedProgress.coerceIn(0f, 1f)
        if (reduceMotion) return targetProgress.coerceIn(0f, 1f)
        return animatedProgress.coerceIn(0f, 1f)
    }

    fun interpolateArtworkSizeDp(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return lerpFloat(HERO_ARTWORK_SIZE_DP, COMPACT_ARTWORK_SIZE_DP, p)
    }

    fun interpolateArtworkCornerRadiusDp(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return lerpFloat(HERO_CORNER_RADIUS_DP, COMPACT_CORNER_RADIUS_DP, p)
    }

    fun interpolateArtworkOffset(
        progress: Float,
        heroX: Float,
        heroY: Float,
        compactX: Float,
        compactY: Float,
    ): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f)
        return lerpFloat(heroX, compactX, p) to lerpFloat(heroY, compactY, p)
    }

    fun computeArtworkFrame(
        progress: Float,
        heroX: Float,
        heroY: Float,
        compactX: Float,
        compactY: Float,
    ): ModeArtworkFrame {
        val (ox, oy) = interpolateArtworkOffset(progress, heroX, heroY, compactX, compactY)
        return ModeArtworkFrame(
            sizeDp = interpolateArtworkSizeDp(progress),
            cornerRadiusDp = interpolateArtworkCornerRadiusDp(progress),
            offsetXDp = ox,
            offsetYDp = oy,
        )
    }

    /**
     * Fades out Main hero metadata (title/artist/actions below hero art) over p = 0f..0.42f
     * so it clears completely before incoming Lyrics/Queue content or compact header text appears.
     */
    fun computeMainBodyAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (1f - (p / MAIN_BODY_FADE_END)).coerceIn(0f, 1f)
    }

    /**
     * Fades in compact header text and action circles over p = 0.50f..1.0f
     * so inline title/artist/star/more never collide with the shrinking artwork.
     */
    fun computeCompactHeaderContentAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - COMPACT_HEADER_FADE_START) / (1f - COMPACT_HEADER_FADE_START)).coerceIn(0f, 1f)
    }

    /**
     * Fades in Lyrics or Up Next body content over p = 0.40f..1.0f.
     */
    fun computeSecondaryBodyAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - SECONDARY_BODY_FADE_START) / (1f - SECONDARY_BODY_FADE_START)).coerceIn(0f, 1f)
    }

    /**
     * Subtle vertical slide from 16dp to 0dp as the secondary body settles in over p = 0.40f..1.0f.
     * Suppressed to 0dp when [reduceMotion] is true.
     */
    fun computeSecondaryBodyOffsetYDp(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 0f
        val reveal = computeSecondaryBodyAlpha(progress)
        return lerpFloat(SECONDARY_BODY_SLIDE_DP, 0f, reveal)
    }

    const val FULL_BLEED_HEIGHT_FRACTION: Float = 0.54f
    const val FULL_BLEED_FEATHER_START: Float = 0.60f

    data class FullBleedArtworkFrame(
        val widthDp: Float,
        val heightDp: Float,
        val cornerRadiusDp: Float,
        val offsetXDp: Float,
        val offsetYDp: Float,
        val featherAlpha: Float,
    )

    /**
     * Interpolates edge-to-edge full-bleed poster artwork (top ~54% height, 0dp radius,
     * featherAlpha = 1f) smoothly into the compact 48dp (8dp radius) header slot.
     */
    fun computeFullBleedArtworkFrame(
        progress: Float,
        fullWidthDp: Float,
        fullHeightDp: Float,
        compactX: Float,
        compactY: Float,
    ): FullBleedArtworkFrame {
        val p = progress.coerceIn(0f, 1f)
        val startHeight = (fullHeightDp * FULL_BLEED_HEIGHT_FRACTION).coerceAtLeast(COMPACT_ARTWORK_SIZE_DP)
        return FullBleedArtworkFrame(
            widthDp = lerpFloat(fullWidthDp, COMPACT_ARTWORK_SIZE_DP, p),
            heightDp = lerpFloat(startHeight, COMPACT_ARTWORK_SIZE_DP, p),
            cornerRadiusDp = lerpFloat(0f, COMPACT_CORNER_RADIUS_DP, p),
            offsetXDp = lerpFloat(0f, compactX, p),
            offsetYDp = lerpFloat(0f, compactY, p),
            featherAlpha = (1f - p).coerceIn(0f, 1f),
        )
    }

    /**
     * Pure-Kotlin vertical feathering mask alpha:
     * 100% opaque from 0f..0.60f, smooth eased fade to 0f by 1.0f.
     */
    fun computeFullBleedFeatherStopAlpha(fractionY: Float): Float {
        val y = fractionY.coerceIn(0f, 1f)
        if (y <= FULL_BLEED_FEATHER_START) return 1f
        val t = ((y - FULL_BLEED_FEATHER_START) / (1f - FULL_BLEED_FEATHER_START)).coerceIn(0f, 1f)
        // Smoothstep ease-out to 0
        val smooth = t * t * (3f - 2f * t)
        return (1f - smooth).coerceIn(0f, 1f)
    }

    const val LYRICS_CONTROLS_AUTO_HIDE_MS: Long = 3_000L
    const val LYRICS_DOCK_FADE_DURATION_MS: Int = 450

    /**
     * Staggered non-overlapping sequential crossfade for Lyrics <-> Queue:
     * outgoing view fades 1f -> 0f over progress [0.0f..0.38f],
     * incoming view fades 0f -> 1f over progress [0.42f..1.0f].
     */
    fun computeSequentialCrossfadeAlphas(transitionProgress: Float): Pair<Float, Float> {
        val p = transitionProgress.coerceIn(0f, 1f)
        val outgoing = (1f - (p / 0.38f)).coerceIn(0f, 1f)
        val incoming = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)
        return outgoing to incoming
    }

    /**
     * Target visibility (1f = visible, 0f = hidden) for the bottom scrubber/transport dock.
     */
    fun resolveLyricsDockVisibility(
        isLyricsMode: Boolean,
        lyricsControlsVisible: Boolean,
    ): Float = if (!isLyricsMode || lyricsControlsVisible) 1f else 0f

    /**
     * True when the 3-second idle auto-hide timer should run for the Lyrics transport dock.
     */
    fun shouldAutoHideLyricsControls(
        mode: PlayerMode,
        isPlaying: Boolean,
        lyricsControlsVisible: Boolean,
    ): Boolean = mode == PlayerMode.LYRICS && isPlaying && lyricsControlsVisible

    private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}
