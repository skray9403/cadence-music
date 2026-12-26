package com.cadence.music.appleui

import androidx.compose.animation.core.SpringSpec

/**
 * Clean-room Jetpack Compose port of HeroTransitions/Hero (MIT, MotionBook) paired with
 * jtrivedi/Wave (MIT) retargetable springs for Main <-> Lyrics <-> Up Next shared-artwork transitions.
 */
object AppleModeTransitionMotion {
    const val HERO_ARTWORK_SIZE_DP: Float = 308f
    const val COMPACT_ARTWORK_SIZE_DP: Float = 60f
    const val HERO_CORNER_RADIUS_DP: Float = 14f
    const val COMPACT_CORNER_RADIUS_DP: Float = 8f

    const val MAIN_BODY_FADE_END: Float = 0.42f
    const val COMPACT_HEADER_FADE_START: Float = 0.68f
    const val SECONDARY_BODY_FADE_START: Float = 0.40f
    const val SECONDARY_BODY_SLIDE_DP: Float = 14f

    const val SPRING_STIFFNESS: Float = 260f
    const val SPRING_DAMPING_RATIO: Float = 0.92f

    /** Hero + Wave retargetable shared-element spring for Artwork <-> Lyrics/Queue morph. */
    val HeroArtworkSpring: SpringSpec<Float> =
        WaveSpring(dampingRatio = SPRING_DAMPING_RATIO, response = 0.39f).toSpringSpec()

    /** Wave interactive spring for Lyrics <-> Queue sequential crossfade. */
    val HeroSecondarySwitchSpring: SpringSpec<Float> =
        WaveSpring.DefaultInteractive.toSpringSpec()

    /** Apple Music play/pause artwork scale spring via Wave. */
    val HeroPlayScaleSpring: SpringSpec<Float> =
        WaveSpring(dampingRatio = 0.94f, response = 0.28f).toSpringSpec()

    /** Hero parabolic arc lift (dp) for shared-element artwork flight (0 at endpoints & reduceMotion). */
    fun computeHeroArcOffsetDp(
        progress: Float,
        arcHeightDp: Float = -10f,
        reduceMotion: Boolean = false,
    ): Float {
        if (reduceMotion) return 0f
        val p = progress.coerceIn(0f, 1f)
        return 4f * p * (1f - p) * arcHeightDp
    }

    const val SECONDARY_CROSSFADE_OUT_END: Float = 0.38f
    const val SECONDARY_CROSSFADE_IN_START: Float = 0.42f
    const val SECONDARY_LAYER_MOUNT_THRESHOLD: Float = 0.01f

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

    fun computeMainBodyAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (1f - (p / MAIN_BODY_FADE_END)).coerceIn(0f, 1f)
    }

    fun computeCompactHeaderContentAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - COMPACT_HEADER_FADE_START) / (1f - COMPACT_HEADER_FADE_START)).coerceIn(0f, 1f)
    }

    fun computeSecondaryBodyAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((p - SECONDARY_BODY_FADE_START) / (1f - SECONDARY_BODY_FADE_START)).coerceIn(0f, 1f)
    }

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
     * Natural 3:4 full-bleed portrait poster geometry capped at 72% viewport height so
     * RESIZE_MODE_FIXED_WIDTH fills edge-to-edge without cropping top typography or leaving
     * an oversized empty gap above the title row.
     */
    fun computePortraitPosterFrame(
        progress: Float,
        fullWidthDp: Float,
        fullHeightDp: Float,
        compactX: Float,
        compactY: Float,
    ): FullBleedArtworkFrame {
        val p = progress.coerceIn(0f, 1f)
        val naturalThreeByFour = fullWidthDp.coerceAtLeast(COMPACT_ARTWORK_SIZE_DP) * (4f / 3f)
        val startHeight = naturalThreeByFour
            .coerceAtMost(fullHeightDp * 0.72f)
            .coerceAtLeast(COMPACT_ARTWORK_SIZE_DP)
        return FullBleedArtworkFrame(
            widthDp = lerpFloat(fullWidthDp, COMPACT_ARTWORK_SIZE_DP, p),
            heightDp = lerpFloat(startHeight, COMPACT_ARTWORK_SIZE_DP, p),
            cornerRadiusDp = lerpFloat(0f, COMPACT_CORNER_RADIUS_DP, p),
            offsetXDp = lerpFloat(0f, compactX, p),
            offsetYDp = lerpFloat(0f, compactY, p),
            featherAlpha = (1f - p).coerceIn(0f, 1f),
        )
    }

    fun computeFullBleedFeatherStopAlpha(fractionY: Float): Float {
        val y = fractionY.coerceIn(0f, 1f)
        if (y <= FULL_BLEED_FEATHER_START) return 1f
        val t = ((y - FULL_BLEED_FEATHER_START) / (1f - FULL_BLEED_FEATHER_START)).coerceIn(0f, 1f)
        val smooth = t * t * (3f - 2f * t)
        return (1f - smooth).coerceIn(0f, 1f)
    }

    const val LYRICS_CONTROLS_AUTO_HIDE_MS: Long = 3_000L
    const val LYRICS_DOCK_FADE_DURATION_MS: Int = 450

    fun computeSequentialCrossfadeAlphas(transitionProgress: Float): Pair<Float, Float> {
        val p = transitionProgress.coerceIn(0f, 1f)
        val outgoing = (1f - (p / SECONDARY_CROSSFADE_OUT_END)).coerceIn(0f, 1f)
        val incoming = ((p - SECONDARY_CROSSFADE_IN_START) / (1f - SECONDARY_CROSSFADE_IN_START)).coerceIn(0f, 1f)
        return outgoing to incoming
    }

    fun isSecondaryLayerMounted(alpha: Float): Boolean =
        alpha > SECONDARY_LAYER_MOUNT_THRESHOLD

    fun resolveLyricsDockVisibility(
        isLyricsMode: Boolean,
        lyricsControlsVisible: Boolean,
    ): Float = if (!isLyricsMode || lyricsControlsVisible) 1f else 0f

    fun shouldAutoHideLyricsControls(
        mode: PlayerMode,
        isPlaying: Boolean,
        lyricsControlsVisible: Boolean,
    ): Boolean = mode == PlayerMode.LYRICS && isPlaying && lyricsControlsVisible

    private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}
