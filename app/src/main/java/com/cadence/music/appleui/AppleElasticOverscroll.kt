package com.cadence.music.appleui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shared elastic overscroll state so pinned full-bleed heroes (Artist / Album Detail)
 * can read [overshootPx] inside [graphicsLayer] with zero recompositions while the
 * scrolling content translates 1:1 with the rubber-band pull.
 */
@Stable
class AppleElasticOverscrollState internal constructor() {
    internal val overshoot = Animatable(0f)
    val overshootPx: Float
        get() = overshoot.value
}

@Composable
fun rememberAppleElasticOverscrollState(): AppleElasticOverscrollState = remember {
    AppleElasticOverscrollState()
}

/**
 * Pure Jetpack Compose iOS-style vertical rubber-band overscroll modifier.
 * - Uses [AppleMotion.rubberband] exponential resistance so edges feel physical, never frozen
 * - Reads [overshoot] exclusively inside [graphicsLayer] (zero recompositions during drag/snap-back)
 * - Cancels any in-flight snapTo before spring release to prevent MutatorMutex races
 */
fun Modifier.appleVerticalElasticOverscroll(
    enabled: Boolean = true,
    maxStretchPx: Float = 160f,
    state: AppleElasticOverscrollState? = null,
    applyTranslation: Boolean = true,
): Modifier {
    if (!enabled) return this
    return composed {
        val scope = rememberCoroutineScope()
        val overshoot = state?.overshoot ?: remember { Animatable(0f) }
        val connection = remember(maxStretchPx, overshoot) {
            object : NestedScrollConnection {
                private var rawAccumulated = 0f
                private var snapJob: Job? = null

                private fun updateStretch(newRaw: Float) {
                    val maxRaw = maxStretchPx.coerceAtLeast(1f) * 2.4f
                    rawAccumulated = newRaw.coerceIn(-maxRaw, maxRaw)
                    val visual = AppleMotion.rubberband(
                        overshoot = rawAccumulated,
                        dimension = maxStretchPx.coerceAtLeast(1f),
                        constant = 0.55f,
                    ).coerceIn(-maxStretchPx, maxStretchPx)
                    snapJob?.cancel()
                    snapJob = scope.launch {
                        overshoot.snapTo(visual)
                    }
                }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || rawAccumulated == 0f) {
                        return Offset.Zero
                    }
                    val dy = available.y
                    // Pulling back toward rest consumes scroll before the list moves
                    if ((rawAccumulated > 0f && dy < 0f) || (rawAccumulated < 0f && dy > 0f)) {
                        val nextRaw = if (abs(dy) >= abs(rawAccumulated)) 0f else rawAccumulated + dy
                        val consumedY = nextRaw - rawAccumulated
                        updateStretch(nextRaw)
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput || available.y == 0f) {
                        return Offset.Zero
                    }
                    updateStretch(rawAccumulated + available.y)
                    return Offset(0f, available.y)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (rawAccumulated != 0f || abs(overshoot.value) > 0.5f) {
                        val outwardFling = (rawAccumulated > 0f && available.y > 0f) ||
                            (rawAccumulated < 0f && available.y < 0f)
                        rawAccumulated = 0f
                        snapJob?.cancel()
                        snapJob = scope.launch {
                            overshoot.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 1.0f, stiffness = 380f),
                            )
                        }
                        return if (outwardFling) available else Velocity.Zero
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (rawAccumulated != 0f || abs(overshoot.value) > 0.5f) {
                        rawAccumulated = 0f
                        snapJob?.cancel()
                        snapJob = scope.launch {
                            overshoot.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 1.0f, stiffness = 380f),
                            )
                        }
                    }
                    return Velocity.Zero
                }
            }
        }
        this
            .nestedScroll(connection)
            .then(
                if (applyTranslation) {
                    Modifier.graphicsLayer {
                        translationY = overshoot.value
                    }
                } else {
                    Modifier
                }
            )
    }
}
