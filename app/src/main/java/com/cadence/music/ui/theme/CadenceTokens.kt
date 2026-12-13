package com.cadence.music.ui.theme

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for Cadence M3E spatial, curvature, and poster hierarchy.
 * Every list row, artwork box, and carousel across Home, Search, Library, and Detail
 * screens derives its dimensions and corner radii from these tiers.
 */
object CadenceTokens {
    // --- Layout rhythm ---
    val ScreenHorizontalPadding = 16.dp
    val TrackListHorizontalInset = 24.dp
    val SectionHeaderHorizontalPadding = 20.dp
    val CarouselSpacing = 12.dp
    val GroupedRowGap = 2.dp

    // --- Unified grouped list row hierarchy ---
    val TrackRowMinHeight = 48.dp
    val MediaRowMinHeight = 56.dp
    val RowOuterRadius = 18.dp
    val RowInnerRadius = 6.dp
    val RowThumbSize = 44.dp
    val RowThumbRadius = 10.dp

    // --- Defined poster box hierarchy (optical size -> curvature scale) ---
    // Tier 1: Large 1:1 square editorial hero poster (Top Picks for You)
    val HeroPosterWidth = 176.dp
    val HeroPosterHeight = 176.dp
    val HeroPosterRadius = 18.dp

    // Tier 2: Wide 16:9 live session / video poster
    val WidePosterWidth = 236.dp
    val WidePosterHeight = 133.dp
    val WidePosterRadius = 16.dp

    // Tier 3: Standard square album / playlist / artist poster
    val StandardPosterSize = 144.dp
    val StandardPosterRadius = 14.dp

    // Tier 4: Compact 2-row grid poster (Listen Again)
    val CompactPosterSize = 116.dp
    val CompactPosterRadius = 12.dp

    // Tier 5: Inline list & Quick Picks thumbnail
    val InlineThumbSize = 44.dp
    val InlineThumbRadius = 10.dp

    // --- Action button hierarchy ---
    val PrimaryPillHeight = 44.dp
    val SecondaryActionSize = 44.dp
    val RowIconButtonSize = 36.dp

    fun groupedRowShape(index: Int, total: Int): RoundedCornerShape = when {
        total <= 1 -> RoundedCornerShape(RowOuterRadius)
        index == 0 -> RoundedCornerShape(
            topStart = RowOuterRadius,
            topEnd = RowOuterRadius,
            bottomStart = RowInnerRadius,
            bottomEnd = RowInnerRadius,
        )
        index == total - 1 -> RoundedCornerShape(
            topStart = RowInnerRadius,
            topEnd = RowInnerRadius,
            bottomStart = RowOuterRadius,
            bottomEnd = RowOuterRadius,
        )
        else -> RoundedCornerShape(RowInnerRadius)
    }
}


/** iOS UIScrollView-inspired low-friction fling coasting shared across Home, Search, Lyrics & Queue. */
fun iosFlingBehavior(): FlingBehavior = object : FlingBehavior {
    private val decay = exponentialDecay<Float>(frictionMultiplier = 0.72f)
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (kotlin.math.abs(initialVelocity) <= 1f) return initialVelocity
        var velocityLeft = initialVelocity
        var lastValue = 0f
        AnimationState(
            initialValue = 0f,
            initialVelocity = initialVelocity,
        ).animateDecay(decay) {
            val delta = value - lastValue
            val consumed = scrollBy(delta)
            lastValue = value
            velocityLeft = velocity
            if (kotlin.math.abs(delta - consumed) > 0.5f) cancelAnimation()
        }
        return velocityLeft
    }
}
