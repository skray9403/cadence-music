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
    const val COMPACT_ARTWORK_SIZE_DP: Float = 48f
    const val HERO_CORNER_RADIUS_DP: Float = 14f
    const val COMPACT_CORNER_RADIUS_DP: Float = 8f

    const val MAIN_BODY_FADE_END: Float = 0.42f
    const val COMPACT_HEADER_FADE_START: Float = 0.50f
    const val SECONDARY_BODY_FADE_START: Float = 0.62f
    const val SECONDARY_BODY_SLIDE_DP: Float = 24f

    const val SPRING_STIFFNESS: Float = 420f
    const val SPRING_DAMPING_RATIO: Float = 0.88f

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

    private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}
