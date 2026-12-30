package com.cadence.music.appleui


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import com.cadence.music.R
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.filled.Star
import com.slapps.cupertino.CupertinoBottomSheetDefaults
import com.slapps.cupertino.ExperimentalCupertinoApi
import com.slapps.cupertino.icons.outlined.ChevronForward
import com.slapps.cupertino.icons.outlined.ListBullet
import com.slapps.cupertino.section.SectionItem
import com.slapps.cupertino.theme.CupertinoTheme
import com.slapps.cupertino.icons.outlined.Star
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 1:1 Pixel 8a Now Playing overlay matching 1000145678.png:
 * - No volume bar, no top grabber pill
 * - GPU pill-to-fullscreen clipPath morph + flying artwork handoff (Agent 2)
 * - Full-viewport Box with overlaid PinnedPlayerBottomDock + zero-relayout GPU artwork morph (Agent 3)
 * - Hoisted scroll states & touch-isolated secondary crossfade (Agent 5)
 * - P1/P2 polish: dead state removed, zero Composition-phase press delegates, consistent collapse damping (Agent 9)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleNowPlayingOverlay(
    expansion: Animatable<Float, AnimationVector1D>,
    miniPillRect: Rect,
    miniArtRect: Rect,
    track: AppleTrack,
    queue: List<AppleTrack>,
    isPlaying: Boolean,
    progressFraction: Float,
    mode: PlayerMode,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: AppleRepeatMode,
    autoplayEnabled: Boolean,
    vocalLevel: Float,
    backgroundMotionEnabled: Boolean,
    fullBleedPosterEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onHoldPlay: () -> Unit = {},
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onVocalLevelChange: (Float) -> Unit,
    onToggleBackgroundMotion: (Boolean) -> Unit,
    onToggleFullBleedPoster: (Boolean) -> Unit,
    onSelectTrack: (AppleTrack) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenSources: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onMoveUpcomingItem: ((Int, Int) -> Unit)? = null,
    reduceMotion: Boolean = false,
    forcedModeHeaderProgress: Float? = null,
    fullBleedPoster: Boolean = false,
    positionMsProvider: (() -> Long)? = null,
    durationMsProvider: (() -> Long)? = null,
    isLyricsLoadingProvider: () -> Boolean = { false },
    modifier: Modifier = Modifier
) {
    val isSheetMounted by remember {
        derivedStateOf { expansion.value > 0.004f || expansion.targetValue > 0.004f }
    }
    if (!isSheetMounted) return

    val isClosingPassthrough by remember {
        derivedStateOf { expansion.targetValue == 0f && expansion.value < 0.05f }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var showMoreSheet by rememberSaveable { mutableStateOf(false) }
    var lyricsControlsVisible by rememberSaveable { mutableStateOf(true) }
    var lyricsControlsInteractionTick by remember { mutableIntStateOf(0) }
    var measuredDockHeightDp by remember { mutableStateOf(282.dp) }

    // Agent 5 / F-18: Hoist LazyListStates and secondary crossfade ABOVE if (showSecondaryLayer)
    // so scroll position and transition state survive Artwork <-> Lyrics/Queue round-trips.
    val lyricsListState = rememberLazyListState()
    val queueListState = rememberLazyListState()
    var lastSecondaryMode by remember { mutableStateOf(PlayerMode.LYRICS) }
    if (mode != PlayerMode.ARTWORK) {
        lastSecondaryMode = mode
    }
    val lyricsSelected = lastSecondaryMode == PlayerMode.LYRICS
    val secondarySwitchState = animateFloatAsState(
        targetValue = if (lyricsSelected) 0f else 1f,
        animationSpec = AppleModeTransitionMotion.HeroSecondarySwitchSpring,
        label = "secondary_mode_switch",
    )
    val secondarySwitchProgressProvider: () -> Float = {
        if (reduceMotion) (if (lyricsSelected) 0f else 1f) else secondarySwitchState.value
    }
    val showLyricsLayer by remember(reduceMotion, lyricsSelected) {
        derivedStateOf {
            val (lyricsAlpha, _) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(
                secondarySwitchProgressProvider()
            )
            lyricsAlpha > 0.01f
        }
    }
    val showQueueLayer by remember(reduceMotion, lyricsSelected) {
        derivedStateOf {
            val (_, queueAlpha) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(
                secondarySwitchProgressProvider()
            )
            queueAlpha > 0.01f
        }
    }

    LaunchedEffect(mode) {
        if (mode != PlayerMode.LYRICS) {
            lyricsControlsVisible = true
        }
    }
    LaunchedEffect(mode, isPlaying, lyricsControlsVisible, lyricsControlsInteractionTick) {
        if (AppleModeTransitionMotion.shouldAutoHideLyricsControls(mode, isPlaying, lyricsControlsVisible)) {
            delay(AppleModeTransitionMotion.LYRICS_CONTROLS_AUTO_HIDE_MS)
            lyricsControlsVisible = false
        }
    }

    val targetLyricsDockVisibility = AppleModeTransitionMotion.resolveLyricsDockVisibility(
        isLyricsMode = mode == PlayerMode.LYRICS,
        lyricsControlsVisible = lyricsControlsVisible,
    )
    val animatedLyricsDockState = animateFloatAsState(
        targetValue = targetLyricsDockVisibility,
        animationSpec = tween(
            durationMillis = AppleModeTransitionMotion.LYRICS_DOCK_FADE_DURATION_MS,
            easing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f),
        ),
        label = "lyrics_dock_visibility"
    )
    val dockAlphaProvider: () -> Float = remember(reduceMotion, targetLyricsDockVisibility, animatedLyricsDockState) {
        { if (reduceMotion) targetLyricsDockVisibility else animatedLyricsDockState.value }
    }
    val isDockInteractive by remember(mode, lyricsControlsVisible, reduceMotion, targetLyricsDockVisibility) {
        derivedStateOf {
            (mode != PlayerMode.LYRICS || lyricsControlsVisible) && dockAlphaProvider() >= 0.05f
        }
    }

    var cachedHeroPainter by remember(track.id, track.artUrl) { mutableStateOf<Painter?>(null) }
    val hasTallMotionPoster = !track.motionPosterUrl.isNullOrBlank() && track.motionIsTall
    val hasSquareMotionArt = !track.motionPosterUrl.isNullOrBlank() && !track.motionIsTall
    val hasPortraitPoster = (track.posterRes != null || hasTallMotionPoster) && fullBleedPosterEnabled
    val targetModeHeaderProgress = AppleModeTransitionMotion.resolveTargetProgress(mode)
    val animatedHeaderMorphState = animateFloatAsState(
        targetValue = targetModeHeaderProgress,
        animationSpec = AppleModeTransitionMotion.HeroArtworkSpring,
        label = "header_morph"
    )
    val modeHeaderProgressProvider: () -> Float = {
        AppleModeTransitionMotion.resolveProgress(
            animatedProgress = animatedHeaderMorphState.value,
            targetProgress = targetModeHeaderProgress,
            reduceMotion = reduceMotion,
            forcedProgress = forcedModeHeaderProgress,
        )
    }
    val artScaleState = animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.84f,
        animationSpec = if (reduceMotion) snap() else AppleModeTransitionMotion.HeroPlayScaleSpring,
        label = "art_play_scale"
    )
    val showPosterLayer = hasPortraitPoster
    val posterRevealAlphaState = animateFloatAsState(
        targetValue = if (hasPortraitPoster) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "portrait_poster_reveal_alpha",
    )
    val keepSquareDuringPosterReveal by remember(hasPortraitPoster) {
        derivedStateOf { !hasPortraitPoster || posterRevealAlphaState.value < 0.99f }
    }
    val showArtworkLayer by remember(reduceMotion, targetModeHeaderProgress, forcedModeHeaderProgress) {
        derivedStateOf { modeHeaderProgressProvider() < 0.99f }
    }
    val showSecondaryLayer by remember(reduceMotion, targetModeHeaderProgress, forcedModeHeaderProgress) {
        derivedStateOf { modeHeaderProgressProvider() > 0.01f }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val viewportWidthDp = maxWidth
        val viewportHeightDp = maxHeight
        val isCompactLandscape = viewportWidthDp >= 600.dp && viewportHeightDp < 500.dp
        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
        val statusBarTopPx = with(density) { statusBarTopDp.dp.toPx() }
        val innerUpperHeightDp = (viewportHeightDp - statusBarTopDp.dp - navBarBottomDp.dp).coerceAtLeast(240.dp)
        val unifiedTitleBandReserveDp = 88.dp
        val maxAvailableHeroHeightDp = (innerUpperHeightDp - measuredDockHeightDp - unifiedTitleBandReserveDp - 24.dp)
            .coerceAtLeast(180.dp)
        val unifiedAdaptiveArtSize = minOf(
            (viewportWidthDp - 40.dp).coerceAtLeast(220.dp),
            372.dp,
            maxAvailableHeroHeightDp,
        )
        val hasMeasuredMiniArt = miniArtRect != Rect.Zero && miniArtRect.width > 10f && miniArtRect.height > 10f
        val anchorRect = if (hasMeasuredMiniArt) miniArtRect else miniPillRect

        val densityScale = density.density
        // SPStorkController scroll-to-dismiss handoff with race-free snap Job & self-clearing pendingProgress
        val sheetDismissNestedScroll = remember(fullHeightPx, densityScale, reduceMotion) {
            object : NestedScrollConnection {
                private var pendingProgress: Float = Float.NaN
                private var snapGen: Int = 0
                private var snapJob: Job? = null

                private fun currentProgress(): Float =
                    if (pendingProgress.isNaN()) expansion.value else pendingProgress

                private fun enqueueSnap(target: Float) {
                    pendingProgress = target
                    val gen = ++snapGen
                    snapJob?.cancel()
                    snapJob = scope.launch {
                        expansion.snapTo(target)
                        if (snapGen == gen) {
                            pendingProgress = Float.NaN
                        }
                    }
                }

                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    val cur = currentProgress()
                    if (available.y < 0f && source == NestedScrollSource.UserInput && cur < 0.999f) {
                        val (nextProgress, consumedY) = AppleMotion.consumePreScrollToFull(
                            currentProgress = cur,
                            availableY = available.y,
                            fullTravelPx = fullHeightPx
                        )
                        enqueueSnap(nextProgress)
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    val cur = currentProgress()
                    if (available.y > 0f && source == NestedScrollSource.UserInput && cur > 0f) {
                        val nextProgress = (cur - available.y / fullHeightPx).coerceIn(0f, 1f)
                        enqueueSnap(nextProgress)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    val settledProgress = currentProgress()
                    // Cancel any queued snapTo so it can never interrupt animateTo via MutatorMutex
                    snapGen++
                    snapJob?.cancel()
                    snapJob = null
                    pendingProgress = Float.NaN
                    if (settledProgress < 0.995f) {
                        val target = AppleSheetMotion.resolveStorkDismissTarget(
                            currentProgress = settledProgress,
                            velocityPxPerSec = available.y,
                            fullTravelPx = fullHeightPx,
                            densityScale = densityScale,
                        )
                        val damping = if (target == 0f) {
                            AppleSheetMotion.collapseDampingFor(settledProgress, available.y)
                        } else {
                            androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                        }
                        expansion.animateTo(
                            targetValue = target,
                            animationSpec = if (reduceMotion) snap() else AppleSheetMotion.sheetSpring(dampingRatio = damping),
                            initialVelocity = -available.y / fullHeightPx
                        )
                    }
                    return Velocity.Zero
                }
            }
        }

        val latestFullHeightPx by rememberUpdatedState(fullHeightPx)
        val latestDensityScale by rememberUpdatedState(densityScale)
        val latestReduceMotion by rememberUpdatedState(reduceMotion)
        var isDraggingSheet by remember { mutableStateOf(false) }
        val dragModifier = if (!isClosingPassthrough) {
            Modifier.pointerInput(Unit) {
                val tracker = VelocityTracker()
                var rawProgress = 1f
                var adjustedProgress = 1f
                var dragSnapJob: Job? = null
                try {
                    detectVerticalDragGestures(
                        onDragStart = {
                            isDraggingSheet = true
                            tracker.resetTracking()
                            rawProgress = expansion.value
                            adjustedProgress = rawProgress
                            dragSnapJob?.cancel()
                            dragSnapJob = scope.launch { expansion.stop() }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val travelPx = latestFullHeightPx.coerceAtLeast(1f)
                            rawProgress -= dragAmount / travelPx
                            adjustedProgress = AppleMotion.applySheetOvershootRubberband(rawProgress)
                            val snapTarget = adjustedProgress
                            dragSnapJob?.cancel()
                            dragSnapJob = scope.launch { expansion.snapTo(snapTarget) }
                        },
                        onDragEnd = {
                            isDraggingSheet = false
                            dragSnapJob?.cancel()
                            val travelPx = latestFullHeightPx.coerceAtLeast(1f)
                            val vY = tracker.calculateVelocity().y
                            val target = AppleSheetMotion.resolveStorkDismissTarget(
                                currentProgress = adjustedProgress,
                                velocityPxPerSec = vY,
                                fullTravelPx = travelPx,
                                densityScale = latestDensityScale,
                            )
                            val damping = if (target == 0f) {
                                AppleSheetMotion.collapseDampingFor(adjustedProgress, vY)
                            } else {
                                androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                            }
                            dragSnapJob = scope.launch {
                                expansion.animateTo(
                                    targetValue = target,
                                    animationSpec = if (latestReduceMotion) snap() else AppleSheetMotion.sheetSpring(dampingRatio = damping),
                                    initialVelocity = -vY / travelPx
                                )
                            }
                        },
                        onDragCancel = {
                            isDraggingSheet = false
                            dragSnapJob?.cancel()
                            val target = if (adjustedProgress >= 0.5f) 1f else 0f
                            val damping = if (target == 0f) {
                                AppleSheetMotion.collapseDampingFor(adjustedProgress, 0f)
                            } else {
                                androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                            }
                            dragSnapJob = scope.launch {
                                expansion.animateTo(
                                    targetValue = target,
                                    animationSpec = if (latestReduceMotion) snap() else AppleSheetMotion.sheetSpring(dampingRatio = damping),
                                )
                            }
                        }
                    )
                } finally {
                    if (isDraggingSheet) {
                        val target = if (adjustedProgress >= 0.5f) 1f else 0f
                        scope.launch {
                            expansion.animateTo(
                                targetValue = target,
                                animationSpec = if (latestReduceMotion) snap() else AppleSheetMotion.sheetSpring(),
                            )
                        }
                    }
                }
            }
        } else {
            Modifier
        }

        val isArtworkMorphMode = mode == PlayerMode.ARTWORK && !isCompactLandscape

        // Real Apple Music 4-layer morph (measured from frames 1000148554 -> 1000148562):
        // - Layer 1: Full-width rising sheet backdrop (translationY = sheetTop, rounded top 28dp -> 0dp, alpha 0 -> 1 over p=0.10..0.55)
        // - Layer 2: Unclipped flush-top expanding Portrait Poster / Full-Bleed Artwork (reaches full width by p=0.58, glued to sheetTop)
        // - Layer 3: Full-width rising 1.0x controls (Title, Scrubber, Transport, Footer) moving rigidly with sheetTop (zero staggered pop-in)
        // - Layer 4: Unclipped expanding Square Artwork flying cleanly from miniArtRect -> (restingX, sheetTop + restingY * p)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(dragModifier)
        ) {
            // Layer 1: Full-width rising tinted backdrop sheet (never clipped to a narrow vertical tube)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expansion.value.coerceIn(0f, 1f)
                        if (reduceMotion) {
                            translationY = 0f
                            alpha = p
                            shape = RectangleShape
                            clip = false
                            shadowElevation = 0f
                        } else if (isArtworkMorphMode) {
                            translationY = AppleSheetMotion.computeSheetContentTranslationY(
                                progress = p,
                                miniRect = anchorRect,
                                fullHeightPx = size.height,
                                reduceMotion = false,
                            )
                            alpha = if (isDraggingSheet) 1f else AppleSheetMotion.computeRisingSheetAlpha(p, reduceMotion = false)
                            val cornerDp = AppleSheetMotion.computeRisingSheetTopCornerDp(p, reduceMotion = false)
                            if (cornerDp > 0.1f) {
                                shape = RoundedCornerShape(topStart = cornerDp.dp, topEnd = cornerDp.dp)
                                clip = true
                                shadowElevation = (20f * (1f - p)).dp.toPx()
                            } else {
                                shape = RectangleShape
                                clip = false
                                shadowElevation = 0f
                            }
                        } else {
                            translationY = AppleSheetMotion.computeSheetTranslationY(
                                progress = p,
                                fullHeightPx = size.height,
                                reduceMotion = false,
                            )
                            // Apple Music Android 1:1: 100% opaque during finger drag (1000148602-03),
                            // smooth translucent 0->1 fade during tap-open/release-close (1000148605-07)
                            alpha = if (isDraggingSheet) 1f else AppleSheetMotion.computeContainerBackdropAlpha(p, reduceMotion = false)
                            val cornerDp = AppleSheetMotion.computeRisingSheetTopCornerDp(p, reduceMotion = false)
                            if (cornerDp > 0.1f) {
                                shape = RoundedCornerShape(topStart = cornerDp.dp, topEnd = cornerDp.dp)
                                clip = true
                                shadowElevation = (16f * (1f - p)).dp.toPx()
                            } else {
                                shape = RectangleShape
                                clip = false
                                shadowElevation = 0f
                            }
                        }
                    }
            ) {
                PreBlurredTrackBackdrop(
                    track = track,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    isPlaying = isPlaying,
                )
            }

            // Full-bleed motion poster / portrait cover morphing directly into the 60dp compact header slot
            if (!isCompactLandscape && showPosterLayer && hasPortraitPoster) {
                val fullWidthDp = this@BoxWithConstraints.maxWidth.value
                val fullHeightDp = this@BoxWithConstraints.maxHeight.value
                val compactX = 24f
                val compactY = statusBarTopDp + 26f
                val fbFrame = AppleModeTransitionMotion.computePortraitPosterFrame(
                    progress = modeHeaderProgressProvider(),
                    fullWidthDp = fullWidthDp,
                    fullHeightDp = fullHeightDp,
                    compactX = compactX,
                    compactY = compactY,
                )
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = fbFrame.offsetXDp.dp.roundToPx(),
                                y = fbFrame.offsetYDp.dp.roundToPx(),
                            )
                        }
                        .size(width = fbFrame.widthDp.dp, height = fbFrame.heightDp.dp)
                        .graphicsLayer {
                            val p = expansion.value.coerceIn(0f, 1f)
                            if (reduceMotion) {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = 0f
                                alpha = posterRevealAlphaState.value * p
                                shape = RoundedCornerShape(fbFrame.cornerRadiusDp.dp)
                                clip = true
                            } else if (isArtworkMorphMode && p < 0.999f) {
                                val sheetTop = AppleSheetMotion.computeSheetContentTranslationY(
                                    progress = p,
                                    miniRect = anchorRect,
                                    fullHeightPx = fullHeightPx,
                                    reduceMotion = false,
                                )
                                val hasAnchor = anchorRect != Rect.Zero && anchorRect.width > 10f && anchorRect.height > 10f
                                val wP = AppleSheetMotion.computeArtworkExpandProgress(p)
                                val baseW = size.width.coerceAtLeast(1f)
                                val artW = if (hasAnchor) anchorRect.width + (fullWidthPx - anchorRect.width) * wP else fullWidthPx
                                val posterScale = (artW / baseW).coerceIn(0.05f, 1f)
                                val cDp = AppleSheetMotion.computePosterMorphCornerDp(p, reduceMotion = false)
                                val topC = (cDp / posterScale).dp
                                val botC = ((cDp * (1f - wP)) / posterScale).dp
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = posterScale
                                scaleY = posterScale
                                translationX = if (hasAnchor) anchorRect.left * (1f - wP) else 0f
                                translationY = sheetTop
                                alpha = posterRevealAlphaState.value * (p / 0.04f).coerceIn(0f, 1f)
                                shape = RoundedCornerShape(topStart = topC, topEnd = topC, bottomStart = botC, bottomEnd = botC)
                                clip = true
                            } else if (!isArtworkMorphMode && p < 0.999f) {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = AppleSheetMotion.computeSheetTranslationY(p, fullHeightPx, reduceMotion = false)
                                alpha = posterRevealAlphaState.value * AppleSheetMotion.computeNonArtworkCardAlpha(p, reduceMotion = false)
                                shape = RoundedCornerShape(fbFrame.cornerRadiusDp.dp)
                                clip = true
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = 0f
                                alpha = posterRevealAlphaState.value
                                shape = RoundedCornerShape(fbFrame.cornerRadiusDp.dp)
                                clip = true
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = mode != PlayerMode.ARTWORK,
                        ) {
                            onModeChange(PlayerMode.ARTWORK)
                        }
                ) {
                    PortraitFullBleedPoster(
                        trackId = track.id,
                        posterRes = track.posterRes,
                        posterUrl = track.motionPosterUrl,
                        fallbackArtUrl = track.motionPreviewUrl ?: track.artUrl,
                        motionBgColorHex = track.motionBgColorHex,
                        isPlaying = isPlaying,
                        backgroundMotionEnabled = backgroundMotionEnabled && isPlaying && mode == PlayerMode.ARTWORK,
                        reduceMotion = reduceMotion,
                        fillParentBounds = true,
                        featherAlpha = fbFrame.featherAlpha,
                    )
                }
            } else if (fullBleedPoster) {
                val fullWidthDp = this@BoxWithConstraints.maxWidth.value
                val fullHeightDp = this@BoxWithConstraints.maxHeight.value
                val compactX = 24f
                val compactY = statusBarTopDp + 26f
                val fbFrame = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
                    progress = modeHeaderProgressProvider(),
                    fullWidthDp = fullWidthDp,
                    fullHeightDp = fullHeightDp,
                    compactX = compactX,
                    compactY = compactY,
                )
                val feather = fbFrame.featherAlpha
                val featherBrush = remember(feather) {
                    Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.60f to Color.Black,
                        0.72f to Color.Black.copy(alpha = 1f - feather * (1f - AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0.72f))),
                        0.85f to Color.Black.copy(alpha = 1f - feather * (1f - AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0.85f))),
                        0.94f to Color.Black.copy(alpha = 1f - feather * (1f - AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0.94f))),
                        1.0f to Color.Black.copy(alpha = 1f - feather),
                    )
                }
                EditorialArtwork(
                    track = track,
                    cornerRadius = fbFrame.cornerRadiusDp.dp,
                    elevation = androidx.compose.ui.unit.lerp(0.dp, 8.dp, modeHeaderProgressProvider()),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = fbFrame.offsetXDp.dp.roundToPx(),
                                y = fbFrame.offsetYDp.dp.roundToPx(),
                            )
                        }
                        .size(width = fbFrame.widthDp.dp, height = fbFrame.heightDp.dp)
                        .graphicsLayer {
                            val p = expansion.value.coerceIn(0f, 1f)
                            if (reduceMotion) {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = 0f
                                alpha = p
                                clip = false
                            } else if (isArtworkMorphMode && p < 0.999f) {
                                val sheetTop = AppleSheetMotion.computeSheetContentTranslationY(
                                    progress = p,
                                    miniRect = anchorRect,
                                    fullHeightPx = fullHeightPx,
                                    reduceMotion = false,
                                )
                                val hasAnchor = anchorRect != Rect.Zero && anchorRect.width > 10f && anchorRect.height > 10f
                                val wP = AppleSheetMotion.computeArtworkExpandProgress(p)
                                val baseW = size.width.coerceAtLeast(1f)
                                val artW = if (hasAnchor) anchorRect.width + (fullWidthPx - anchorRect.width) * wP else fullWidthPx
                                val posterScale = (artW / baseW).coerceIn(0.05f, 1f)
                                val cDp = AppleSheetMotion.computePosterMorphCornerDp(p, reduceMotion = false)
                                val topC = (cDp / posterScale).dp
                                val botC = ((cDp * (1f - wP)) / posterScale).dp
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = posterScale
                                scaleY = posterScale
                                translationX = if (hasAnchor) anchorRect.left * (1f - wP) else 0f
                                translationY = sheetTop
                                alpha = (p / 0.04f).coerceIn(0f, 1f)
                                shape = RoundedCornerShape(topStart = topC, topEnd = topC, bottomStart = botC, bottomEnd = botC)
                                clip = true
                            } else if (!isArtworkMorphMode && p < 0.999f) {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = AppleSheetMotion.computeSheetTranslationY(p, fullHeightPx, reduceMotion = false)
                                alpha = AppleSheetMotion.computeNonArtworkCardAlpha(p, reduceMotion = false)
                                clip = false
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                                translationY = 0f
                                alpha = 1f
                                clip = false
                            }
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            if (feather > 0.01f) {
                                drawRect(brush = featherBrush, blendMode = BlendMode.DstIn)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = mode != PlayerMode.ARTWORK,
                        ) {
                            onModeChange(PlayerMode.ARTWORK)
                        }
                )
            }

            // Layer 3: Full-width rising 1.0x controls & content (moves rigidly with sheetTop; zero staggered pop-in)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expansion.value.coerceIn(0f, 1f)
                        if (reduceMotion) {
                            translationY = 0f
                            alpha = p
                            shape = RectangleShape
                            clip = false
                        } else if (isArtworkMorphMode) {
                            translationY = AppleSheetMotion.computeSheetContentTranslationY(
                                progress = p,
                                miniRect = anchorRect,
                                fullHeightPx = size.height,
                                reduceMotion = false,
                            )
                            alpha = if (isDraggingSheet) 1f else AppleSheetMotion.computeRisingSheetAlpha(p, reduceMotion = false)
                            val cornerDp = AppleSheetMotion.computeRisingSheetTopCornerDp(p, reduceMotion = false)
                            if (cornerDp > 0.1f) {
                                shape = RoundedCornerShape(topStart = cornerDp.dp, topEnd = cornerDp.dp)
                                clip = true
                            } else {
                                shape = RectangleShape
                                clip = false
                            }
                        } else {
                            translationY = AppleSheetMotion.computeSheetTranslationY(
                                progress = p,
                                fullHeightPx = size.height,
                                reduceMotion = false,
                            )
                            alpha = if (isDraggingSheet) 1f else AppleSheetMotion.computeContainerBackdropAlpha(p, reduceMotion = false)
                            val cornerDp = AppleSheetMotion.computeRisingSheetTopCornerDp(p, reduceMotion = false)
                            if (cornerDp > 0.1f) {
                                shape = RoundedCornerShape(topStart = cornerDp.dp, topEnd = cornerDp.dp)
                                clip = true
                            } else {
                                shape = RectangleShape
                                clip = false
                            }
                        }
                    }
            ) {
            if (isCompactLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (mode == PlayerMode.ARTWORK) {
                        BoxWithConstraints(modifier = Modifier.weight(0.44f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            val artSize = minOf(maxWidth - 8.dp, maxHeight - 8.dp).coerceIn(160.dp, 260.dp)
                            EditorialArtwork(track = track, cornerRadius = 14.dp, elevation = 16.dp, placeholderPainter = cachedHeroPainter, onArtLoaded = { cachedHeroPainter = it }, modifier = Modifier.size(artSize))
                        }
                        Column(modifier = Modifier.weight(0.56f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FadingMarqueeText(text = track.title, style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp), color = ApplePalette.VibrancyPrimary)
                                    Spacer(Modifier.height(2.dp))
                                    FadingMarqueeText(text = track.artist, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal), color = ApplePalette.VibrancySecondary, modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring()) }; onOpenArtist(track.primaryArtist) })
                                }
                                Spacer(Modifier.width(4.dp))
                                PlayerActionCircle(icon = if (isFavorite) CupertinoIcons.Filled.Star else CupertinoIcons.Outlined.Star, contentDescription = "Favorite", tint = ApplePalette.VibrancyPrimary, onClick = onToggleFavorite)
                                Spacer(Modifier.width(4.dp))
                                PlayerActionCircle(icon = AppleVectorIcons.MoreVert, contentDescription = "More", tint = ApplePalette.VibrancyPrimary, onClick = { showMoreSheet = true })
                            }
                            PinnedPlayerBottomDock(track = track, isPlaying = isPlaying, progressFraction = progressFraction, positionMsProvider = positionMsProvider, durationMsProvider = durationMsProvider, mode = mode, interactive = true, compact = true, onTogglePlay = onTogglePlay, onHoldPlay = onHoldPlay, onSkipPrev = onSkipPrev, onSkipNext = onSkipNext, onSeekFraction = onSeekFraction, onModeChange = onModeChange, onOpenSources = onOpenSources, reduceMotion = reduceMotion, onUserInteraction = { lyricsControlsInteractionTick++ })
                        }
                    } else {
                        Column(modifier = Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                EditorialArtwork(track = track, cornerRadius = 8.dp, modifier = Modifier.size(56.dp).clickable { onModeChange(PlayerMode.ARTWORK) })
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    FadingMarqueeText(text = track.title, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = ApplePalette.VibrancyPrimary)
                                    Spacer(Modifier.height(2.dp))
                                    FadingMarqueeText(text = track.artist, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal), color = ApplePalette.VibrancySecondary)
                                }
                                PlayerActionCircle(icon = if (isFavorite) CupertinoIcons.Filled.Star else CupertinoIcons.Outlined.Star, contentDescription = "Favorite", tint = ApplePalette.VibrancyPrimary, onClick = onToggleFavorite)
                            }
                            PinnedPlayerBottomDock(track = track, isPlaying = isPlaying, progressFraction = progressFraction, positionMsProvider = positionMsProvider, durationMsProvider = durationMsProvider, mode = mode, interactive = true, compact = true, onTogglePlay = onTogglePlay, onHoldPlay = onHoldPlay, onSkipPrev = onSkipPrev, onSkipNext = onSkipNext, onSeekFraction = onSeekFraction, onModeChange = onModeChange, onOpenSources = onOpenSources, reduceMotion = reduceMotion, onUserInteraction = { lyricsControlsInteractionTick++ })
                        }
                        Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                            if (mode == PlayerMode.LYRICS) {
                                AppleLyricsBody(track = track, currentTimeSec = progressFraction * track.durationSec, positionMsProvider = positionMsProvider, listState = lyricsListState, dockVisible = false, dockAlphaProvider = { 0f }, isPlaying = isPlaying, reduceMotion = reduceMotion, vocalLevel = vocalLevel, onVocalLevelChange = onVocalLevelChange, onSeekToSec = { sec -> onSeekFraction((sec.toFloat() / track.durationSec).coerceIn(0f, 1f)) }, onSeekToMs = { ms -> val durMs = durationMsProvider?.invoke() ?: (track.durationSec * 1000L); if (durMs > 0L) onSeekFraction((ms.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)) }, onCanvasTap = {}, onUserScroll = {}, isLyricsLoading = isLyricsLoadingProvider(), bottomClearanceOverride = 16.dp, modifier = Modifier.fillMaxSize())
                            } else {
                                AppleQueueBody(currentTrack = track, queue = queue, shuffleEnabled = shuffleEnabled, repeatMode = repeatMode, autoplayEnabled = autoplayEnabled, listState = queueListState, dockVisible = false, onToggleShuffle = onToggleShuffle, onCycleRepeat = onCycleRepeat, onToggleAutoplay = onToggleAutoplay, onClearHistory = {}, onSelectTrack = onSelectTrack, onMoveUpcomingItem = onMoveUpcomingItem, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            } else {
            // Agent 3: Outer Box so Lyrics/Queue span full viewport underneath overlaid dock
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val adaptiveArtSize = unifiedAdaptiveArtSize

                    if (showArtworkLayer) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (!hasPortraitPoster) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Spacer(modifier = Modifier.size(adaptiveArtSize))
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }

                            // Title / Artist / Star / More row (32dp left / 24dp+6dp visual right gutter + swipe-to-skip)
                            val titleHaptic = LocalHapticFeedback.current
                            val swipeSkipThresholdPx = with(density) { AppleSheetMotion.SWIPE_SKIP_THRESHOLD_DP.dp.toPx() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val raw = AppleModeTransitionMotion.computeMainBodyAlpha(
                                            modeHeaderProgressProvider()
                                        )
                                        alpha = raw * raw * (3f - 2f * raw)
                                        translationY = 0f
                                    }
                                    .pointerInput(track.id) {
                                        var totalDragX = 0f
                                        val hTracker = VelocityTracker()
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                totalDragX = 0f
                                                hTracker.resetTracking()
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                totalDragX += dragAmount
                                                hTracker.addPosition(change.uptimeMillis, change.position)
                                            },
                                            onDragEnd = {
                                                val dir = AppleSheetMotion.resolveHorizontalSwipeSkip(
                                                    totalDragX = totalDragX,
                                                    velocityX = hTracker.calculateVelocity().x,
                                                    thresholdPx = swipeSkipThresholdPx,
                                                )
                                                when (dir) {
                                                    AppleSheetMotion.SwipeSkipDirection.NEXT -> {
                                                        titleHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onSkipNext()
                                                    }
                                                    AppleSheetMotion.SwipeSkipDirection.PREVIOUS -> {
                                                        titleHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onSkipPrev()
                                                    }
                                                    AppleSheetMotion.SwipeSkipDirection.NONE -> Unit
                                                }
                                            }
                                        )
                                    }
                                    .padding(
                                        start = AppleRuler.PlayerGutter,
                                        end = 22.dp,
                                        bottom = measuredDockHeightDp + AppleRuler.TitleToScrubberGap
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FadingMarqueeText(
                                        text = track.title,
                                        style = TextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = (-0.25).sp
                                        ),
                                        color = ApplePalette.VibrancyPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    FadingMarqueeText(
                                        text = track.artist,
                                        style = TextStyle(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Normal,
                                            letterSpacing = (-0.1).sp
                                        ),
                                        color = ApplePalette.VibrancySecondary,
                                        modifier = Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            scope.launch {
                                                expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
                                            }
                                            onOpenArtist(track.primaryArtist)
                                        }
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                PlayerActionCircle(
                                    icon = if (isFavorite) CupertinoIcons.Filled.Star else CupertinoIcons.Outlined.Star,
                                    contentDescription = "Favorite",
                                    tint = ApplePalette.VibrancyPrimary,
                                    onClick = onToggleFavorite
                                )
                                Spacer(Modifier.width(4.dp))
                                PlayerActionCircle(
                                    icon = AppleVectorIcons.MoreVert,
                                    contentDescription = "More",
                                    tint = ApplePalette.VibrancyPrimary,
                                    onClick = { showMoreSheet = true }
                                )
                            }
                        }
                    }

                    if (showSecondaryLayer) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 94.dp) // Full CompactPlayerTopHeader height: 18 + 8 + 60 + 8 dp
                                .graphicsLayer {
                                    val p = modeHeaderProgressProvider()
                                    val rawSec = AppleModeTransitionMotion.computeSecondaryBodyAlpha(p)
                                    alpha = rawSec * rawSec * (3f - 2f * rawSec)
                                    translationY = AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(
                                        progress = p,
                                        reduceMotion = reduceMotion,
                                    ).dp.toPx()
                                }
                        ) {
                            // Agent 5: Touch-isolated sequential crossfade; mount each body only while alpha > 0.01f
                            if (showLyricsLayer) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val (lyricsAlpha, _) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(
                                                secondarySwitchProgressProvider()
                                            )
                                            alpha = lyricsAlpha
                                            translationY = if (reduceMotion) 0f else (1f - lyricsAlpha) * 10.dp.toPx()
                                        }
                                ) {
                                    AppleLyricsBody(
                                        track = track,
                                        currentTimeSec = progressFraction * track.durationSec,
                                        positionMsProvider = positionMsProvider,
                                        listState = lyricsListState,
                                        dockVisible = lyricsControlsVisible || mode != PlayerMode.LYRICS,
                                        dockAlphaProvider = dockAlphaProvider,
                                        isPlaying = isPlaying,
                                        reduceMotion = reduceMotion,
                                        isLyricsLoading = isLyricsLoadingProvider(),
                                        vocalLevel = vocalLevel,
                                        onVocalLevelChange = onVocalLevelChange,
                                        onSeekToSec = { sec ->
                                            onSeekFraction((sec.toFloat() / track.durationSec).coerceIn(0f, 1f))
                                        },
                                        onSeekToMs = { ms ->
                                            val durMs = durationMsProvider?.invoke() ?: (track.durationSec * 1000L)
                                            if (durMs > 0L) {
                                                onSeekFraction((ms.toFloat() / durMs.toFloat()).coerceIn(0f, 1f))
                                            }
                                        },
                                        onCanvasTap = {
                                            lyricsControlsVisible = !lyricsControlsVisible
                                            lyricsControlsInteractionTick++
                                        },
                                        onUserScroll = {
                                            // Keep dock state stable during scroll; only refresh hide timer if already visible
                                            if (lyricsControlsVisible) {
                                                lyricsControlsInteractionTick++
                                            }
                                        },
                                        dockHeightDp = measuredDockHeightDp,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (lyricsSelected) Modifier.nestedScroll(sheetDismissNestedScroll) else Modifier
                                            )
                                    )
                                }
                            }

                            if (showQueueLayer) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val (_, queueAlpha) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(
                                                secondarySwitchProgressProvider()
                                            )
                                            alpha = queueAlpha
                                            translationY = if (reduceMotion) 0f else (1f - queueAlpha) * 10.dp.toPx()
                                        }
                                ) {
                                    AppleQueueBody(
                                        currentTrack = track,
                                        queue = queue,
                                        shuffleEnabled = shuffleEnabled,
                                        repeatMode = repeatMode,
                                        autoplayEnabled = autoplayEnabled,
                                        listState = queueListState,
                                        dockVisible = true,
                                        onToggleShuffle = onToggleShuffle,
                                        onCycleRepeat = onCycleRepeat,
                                        onToggleAutoplay = onToggleAutoplay,
                                        onClearHistory = {},
                                        onSelectTrack = onSelectTrack,
                                        onMoveUpcomingItem = onMoveUpcomingItem,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (!lyricsSelected) Modifier.nestedScroll(sheetDismissNestedScroll) else Modifier
                                            )
                                    )
                                }
                            }
                        }

                        // Compact header text & action circles (artwork slot reserved for the single shared artwork below)
                        CompactPlayerTopHeader(
                            track = track,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onOpenMore = { showMoreSheet = true },
                            onTapArtwork = { onModeChange(PlayerMode.ARTWORK) },
                            onTapArtist = {
                                scope.launch {
                                    expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
                                }
                                onOpenArtist(track.primaryArtist)
                            },
                            showArtwork = false,
                            artworkSize = AppleModeTransitionMotion.COMPACT_ARTWORK_SIZE_DP.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 18.dp)
                                .graphicsLayer {
                                    alpha = AppleModeTransitionMotion.computeCompactHeaderContentAlpha(
                                        modeHeaderProgressProvider()
                                    )
                                }
                        )
                    }

                    // Shared square hero artwork rendered in Layer 4 above Layer 3 (unclipped & 100% opaque during flight)
                }

                // OVERLAID PINNED BOTTOM DOCK — GPU alpha + slide, zero touch interception when hidden
                PinnedPlayerBottomDock(
                    track = track,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    positionMsProvider = positionMsProvider,
                    durationMsProvider = durationMsProvider,
                    mode = mode,
                    interactive = isDockInteractive,
                    onTogglePlay = onTogglePlay,
                    onHoldPlay = onHoldPlay,
                    onSkipPrev = onSkipPrev,
                    onSkipNext = onSkipNext,
                    onSeekFraction = onSeekFraction,
                    onModeChange = onModeChange,
                    onOpenSources = onOpenSources,
                    reduceMotion = reduceMotion,
                    onUserInteraction = { lyricsControlsInteractionTick++ },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onGloballyPositioned { coords ->
                            val hDp = with(density) { coords.size.height.toDp() }
                            if (hDp > 0.dp && abs(hDp.value - measuredDockHeightDp.value) > 1f) {
                                measuredDockHeightDp = hDp
                            }
                        }
                        .graphicsLayer {
                            val dockAlpha = dockAlphaProvider()
                            alpha = dockAlpha
                            translationY = if (reduceMotion) 0f else (1f - dockAlpha) * 24.dp.toPx()
                        }
                )
            }
            }
            } // end Layer 3

            // Layer 4: Unclipped shared square hero artwork (stays 100% opaque during flight, clickable in compact header)
            if (!isCompactLandscape && keepSquareDuringPosterReveal && !fullBleedPoster) {
                val adaptiveArtSize = unifiedAdaptiveArtSize
                val heroArtAreaHeightDp = (innerUpperHeightDp - measuredDockHeightDp - unifiedTitleBandReserveDp)
                    .coerceAtLeast(adaptiveArtSize)
                val heroXPx = with(density) { ((viewportWidthDp - adaptiveArtSize) / 2f).coerceAtLeast(0.dp).toPx() }
                val heroYPx = with(density) { ((heroArtAreaHeightDp - adaptiveArtSize) / 2f).coerceAtLeast(0.dp).toPx() }
                val heroSizePx = with(density) { adaptiveArtSize.toPx() }.coerceAtLeast(1f)
                val compactSizePx = with(density) { AppleModeTransitionMotion.COMPACT_ARTWORK_SIZE_DP.dp.toPx() }
                val compactXPx = with(density) { 24.dp.toPx() }
                val compactYPx = with(density) { 26.dp.toPx() }
                val compactScale = (compactSizePx / heroSizePx).coerceIn(0.05f, 1f)
                val heroArtMod = Modifier
                    .align(Alignment.TopStart)
                    .size(adaptiveArtSize)
                    .graphicsLayer {
                        val p = modeHeaderProgressProvider()
                        val morphScale = 1f + (compactScale - 1f) * p
                        val targetPlayScale = artScaleState.value
                        val playScale = 1f + (targetPlayScale - 1f) * (1f - p)
                        val finalScale = (morphScale * playScale).coerceAtLeast(0.05f)
                        val baseX = heroXPx + (compactXPx - heroXPx) * p
                        val baseY = heroYPx + (compactYPx - heroYPx) * p
                        val pauseInsetPx = (heroSizePx * (1f - playScale) * 0.5f) * (1f - p)
                        val targetCornerDp = AppleModeTransitionMotion.interpolateArtworkCornerRadiusDp(p)
                        val heroRestingElevationDp = if (isPlaying) AppleRuler.ArtworkShadowPlaying.value else AppleRuler.ArtworkShadowPaused.value
                        val targetElevationDp = heroRestingElevationDp + (AppleRuler.ArtworkShadowPaused.value - heroRestingElevationDp) * p
                        val heroArcPx = AppleModeTransitionMotion.computeHeroArcOffsetDp(
                            progress = p,
                            reduceMotion = reduceMotion,
                        ).dp.toPx()
                        val restingX = baseX + pauseInsetPx
                        val restingYInRoot = statusBarTopPx + (baseY + pauseInsetPx + heroArcPx).coerceAtLeast(0f)
                        val expP = expansion.value.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0f, 0f)
                        if (reduceMotion) {
                            scaleX = finalScale
                            scaleY = finalScale
                            translationX = restingX
                            translationY = restingYInRoot
                            alpha = expP
                            shape = RoundedCornerShape((targetCornerDp / finalScale).dp)
                            clip = true
                            shadowElevation = (targetElevationDp / finalScale).dp.toPx()
                        } else if (isArtworkMorphMode && hasMeasuredMiniArt && expP < 0.999f) {
                            val sheetTop = AppleSheetMotion.computeSheetContentTranslationY(
                                progress = expP,
                                miniRect = anchorRect,
                                fullHeightPx = fullHeightPx,
                                reduceMotion = false,
                            )
                            val wP = AppleSheetMotion.computeArtworkExpandProgress(expP)
                            val startArtScale = (miniArtRect.width / heroSizePx).coerceIn(0.05f, 1f)
                            val curScale = (startArtScale + (finalScale - startArtScale) * wP).coerceAtLeast(0.05f)
                            val curCornerDp = AppleRuler.CompactArtRadius.value +
                                (targetCornerDp - AppleRuler.CompactArtRadius.value) * expP
                            val curElevationDp = 4f + (targetElevationDp - 4f) * expP
                            scaleX = curScale
                            scaleY = curScale
                            translationX = miniArtRect.left + (restingX - miniArtRect.left) * wP
                            translationY = sheetTop + restingYInRoot * expP
                            alpha = (expP / 0.04f).coerceIn(0f, 1f)
                            shape = RoundedCornerShape((curCornerDp / curScale).dp)
                            clip = true
                            shadowElevation = (curElevationDp / curScale).dp.toPx()
                        } else if (!isArtworkMorphMode && expP < 0.999f) {
                            if (!isDraggingSheet && hasMeasuredMiniArt) {
                                // Apple Music Android 1:1 (frames 1000148605-07): opaque shared-element compact
                                // thumbnail flies independently along a leading arc between mini-player and Lyrics header
                                val artP = (1f - (1f - expP) * (1f - expP)).coerceIn(0f, 1f)
                                val startArtScale = (miniArtRect.width / heroSizePx).coerceIn(0.05f, 1f)
                                val curScale = (startArtScale + (finalScale - startArtScale) * artP).coerceAtLeast(0.05f)
                                val curCornerDp = AppleRuler.CompactArtRadius.value +
                                    (targetCornerDp - AppleRuler.CompactArtRadius.value) * artP
                                scaleX = curScale
                                scaleY = curScale
                                translationX = miniArtRect.left + (restingX - miniArtRect.left) * artP
                                translationY = miniArtRect.top + (restingYInRoot - miniArtRect.top) * artP
                                alpha = (expP / 0.04f).coerceIn(0f, 1f)
                                shape = RoundedCornerShape((curCornerDp / curScale).dp)
                                clip = true
                                shadowElevation = (targetElevationDp / curScale).dp.toPx()
                            } else {
                                // Interactive finger drag (frames 1000148602-03): rigidly locked & 100% opaque inside sheet
                                scaleX = finalScale
                                scaleY = finalScale
                                translationX = restingX
                                translationY = restingYInRoot + AppleSheetMotion.computeSheetTranslationY(expP, fullHeightPx, reduceMotion = false)
                                alpha = if (isDraggingSheet) 1f else AppleSheetMotion.computeContainerBackdropAlpha(expP, reduceMotion = false)
                                shape = RoundedCornerShape((targetCornerDp / finalScale).dp)
                                clip = true
                                shadowElevation = (targetElevationDp / finalScale).dp.toPx()
                            }
                        } else {
                            scaleX = finalScale
                            scaleY = finalScale
                            translationX = restingX
                            translationY = restingYInRoot
                            alpha = 1f
                            shape = RoundedCornerShape((targetCornerDp / finalScale).dp)
                            clip = true
                            shadowElevation = (targetElevationDp / finalScale).dp.toPx()
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = mode != PlayerMode.ARTWORK,
                    ) {
                        onModeChange(PlayerMode.ARTWORK)
                    }
                if (hasSquareMotionArt) {
                    SquareMotionArtwork(
                        track = track,
                        isPlaying = isPlaying,
                        backgroundMotionEnabled = backgroundMotionEnabled && mode == PlayerMode.ARTWORK,
                        modifier = heroArtMod,
                    )
                } else {
                    EditorialArtwork(
                        track = track,
                        cornerRadius = 0.dp, // Live scale-compensated rounding handled inside graphicsLayer
                        elevation = 0.dp,
                        placeholderPainter = cachedHeroPainter,
                        onArtLoaded = { cachedHeroPainter = it },
                        modifier = heroArtMod,
                    )
                }
            }
        }

    }

    if (showMoreSheet) {
        CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
            ModalBottomSheet(
                onDismissRequest = { showMoreSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = ApplePalette.SolidPillElevated,
                contentColor = ApplePalette.VibrancyPrimary,
                shape = CupertinoBottomSheetDefaults.shape,
                dragHandle = {
                    CupertinoBottomSheetDefaults.DragHandle(
                        color = ApplePalette.VibrancyTertiary,
                    )
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = track.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApplePalette.VibrancyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            fontSize = 13.sp,
                            color = ApplePalette.VibrancySecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppleCupertinoSection(title = "TRACK") {
                        SectionItem(
                            modifier = Modifier.clickable(role = Role.Button) {
                                onToggleFavorite()
                                showMoreSheet = false
                            },
                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            trailingContent = {
                                Icon(
                                    imageVector = if (isFavorite) CupertinoIcons.Filled.Star else CupertinoIcons.Outlined.Star,
                                    contentDescription = null,
                                    tint = if (isFavorite) ApplePalette.BrandRedOnPill else ApplePalette.VibrancySecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        ) {
                            Text(
                                text = if (isFavorite) "Undo Favorite" else "Favorite",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApplePalette.VibrancyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SectionItem(
                            modifier = Modifier.clickable(role = Role.Button) {
                                showMoreSheet = false
                                scope.launch {
                                    expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
                                }
                                onOpenArtist(track.primaryArtist)
                            },
                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.widthIn(max = 160.dp),
                                ) {
                                    Text(
                                        text = track.primaryArtist,
                                        fontSize = 13.sp,
                                        color = ApplePalette.VibrancySecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = CupertinoIcons.Outlined.ChevronForward,
                                        contentDescription = null,
                                        tint = ApplePalette.VibrancyTertiary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = "Go to Artist",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApplePalette.VibrancyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    AppleCupertinoSection(title = "APPEARANCE") {
                        SectionToggleItem(
                            title = "Background Motion",
                            subtitle = "Subtle breathing motion on pre-blurred artwork",
                            checked = backgroundMotionEnabled,
                            onCheckedChange = onToggleBackgroundMotion,
                        )
                        if (track.posterRes != null || hasTallMotionPoster) {
                            SectionToggleItem(
                                title = "3:4 Portrait Artwork",
                                subtitle = "Use dedicated 3:4 portrait poster for this track",
                                checked = fullBleedPosterEnabled,
                                onCheckedChange = onToggleFullBleedPoster,
                            )
                        }
                    }
                    AppleCupertinoSection(title = "SETTINGS") {
                        SectionItem(
                            modifier = Modifier.clickable(role = Role.Button) {
                                showMoreSheet = false
                                onOpenSettings()
                            },
                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            trailingContent = {
                                Icon(
                                    imageVector = CupertinoIcons.Outlined.ChevronForward,
                                    contentDescription = null,
                                    tint = ApplePalette.VibrancyTertiary,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                        ) {
                            Text(
                                text = "Audio & Source Settings",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApplePalette.VibrancyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun PinnedPlayerBottomDock(
    track: AppleTrack,
    isPlaying: Boolean,
    progressFraction: Float,
    positionMsProvider: (() -> Long)? = null,
    durationMsProvider: (() -> Long)? = null,
    mode: PlayerMode,
    onTogglePlay: () -> Unit,
    onHoldPlay: () -> Unit = {},
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    onOpenSources: () -> Unit = {},
    interactive: Boolean = true,
    compact: Boolean = false,
    reduceMotion: Boolean = false,
    onUserInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 0.dp else AppleRuler.PlayerGutter)
            .padding(bottom = if (compact) 4.dp else AppleRuler.DockBottomPadding)
    ) {
        // 1. Isolated Live Scrubber + Timestamps (7dp resting pill -> 11dp swell; isolates playback-tick recompositions)
        LiveScrubberAndTimestamps(
            track = track,
            progressFraction = progressFraction,
            positionMsProvider = positionMsProvider,
            durationMsProvider = durationMsProvider,
            onSeekFraction = onSeekFraction,
            onOpenSources = onOpenSources,
            interactive = interactive,
            reduceMotion = reduceMotion,
            onUserInteraction = onUserInteraction,
        )

        Spacer(Modifier.height(if (compact) 14.dp else AppleRuler.DockScrubberToTransportGap))

        // 2. True-Ink Transport Controls (44dp Rewind, 44dp Play/Pause, 44dp Forward)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportGlyphButton(
                icon = AppleVectorIcons.Rewind,
                contentDescription = "Previous",
                glyphWidth = AppleRuler.TransportSkipWidth,
                glyphHeight = AppleRuler.TransportSkipHeight,
                enabled = interactive,
                onClick = onSkipPrev
            )
            if (reduceMotion) {
                TransportGlyphButton(
                    icon = if (isPlaying) AppleVectorIcons.Pause else AppleVectorIcons.Play,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    glyphWidth = AppleRuler.TransportPlaySize,
                    glyphHeight = AppleRuler.TransportPlaySize,
                    enabled = interactive,
                    onClick = onTogglePlay,
                    onLongClick = onHoldPlay,
                )
            } else {
                val playPauseAvd = AnimatedImageVector.animatedVectorResource(R.drawable.avd_play_to_pause)
                val playPausePainter = rememberAnimatedVectorPainter(playPauseAvd, atEnd = isPlaying)
                TransportPainterButton(
                    painter = playPausePainter,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    glyphWidth = AppleRuler.TransportPlaySize,
                    glyphHeight = AppleRuler.TransportPlaySize,
                    enabled = interactive,
                    onClick = onTogglePlay,
                    onLongClick = onHoldPlay,
                )
            }
            TransportGlyphButton(
                icon = AppleVectorIcons.Forward,
                contentDescription = "Next",
                glyphWidth = AppleRuler.TransportSkipWidth,
                glyphHeight = AppleRuler.TransportSkipHeight,
                enabled = interactive,
                onClick = onSkipNext
            )
        }

        Spacer(Modifier.height(if (compact) 12.dp else AppleRuler.DockTransportToModesGap))

        // 3. Bottom 3 Mode Icons (Lyrics bubble, Cast, Queue) on symmetric 3-column centers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerModeToggleButton(
                icon = AppleVectorIcons.LyricsBubble,
                contentDescription = "Lyrics",
                active = mode == PlayerMode.LYRICS,
                reduceMotion = reduceMotion,
                enabled = interactive,
                onClick = {
                    onModeChange(if (mode == PlayerMode.LYRICS) PlayerMode.ARTWORK else PlayerMode.LYRICS)
                }
            )
            PlayerModeToggleButton(
                icon = AppleVectorIcons.Cast,
                contentDescription = "Cast & Audio Output",
                active = false,
                reduceMotion = reduceMotion,
                enabled = interactive,
                onClick = onOpenSources
            )
            PlayerModeToggleButton(
                icon = CupertinoIcons.Outlined.ListBullet,
                contentDescription = "Up Next",
                active = mode == PlayerMode.QUEUE,
                reduceMotion = reduceMotion,
                enabled = interactive,
                onClick = {
                    onModeChange(if (mode == PlayerMode.QUEUE) PlayerMode.ARTWORK else PlayerMode.QUEUE)
                }
            )
        }
    }
}

/**
 * 44dp invisible hitbox scrubber that swells IMMEDIATELY on pointer-down (awaitFirstDown)
 * and tracks 1:1 horizontally without waiting for drag slop.
 */
@Composable
private fun LiveScrubberAndTimestamps(
    track: AppleTrack,
    progressFraction: Float,
    positionMsProvider: (() -> Long)?,
    durationMsProvider: (() -> Long)?,
    onSeekFraction: (Float) -> Unit,
    onOpenSources: () -> Unit,
    interactive: Boolean,
    reduceMotion: Boolean,
    onUserInteraction: () -> Unit,
) {
    var scrubPreviewFraction by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(track.id) { scrubPreviewFraction = null }

    val livePosMs = positionMsProvider?.invoke()
    val liveDurMs = durationMsProvider?.invoke()?.takeIf { it > 0L }
        ?: (track.durationSec.coerceAtLeast(1) * 1000L)
    val effectiveDurationSec = (liveDurMs / 1000.0).roundToInt().coerceAtLeast(1)
    val liveProgressFraction = if (livePosMs != null) {
        (livePosMs.toFloat() / liveDurMs.toFloat()).coerceIn(0f, 1f)
    } else {
        progressFraction.coerceIn(0f, 1f)
    }

    val isScrubbing = scrubPreviewFraction != null
    val effectiveFraction = scrubPreviewFraction ?: liveProgressFraction
    val timestampColor by animateColorAsState(
        targetValue = if (isScrubbing) ApplePalette.VibrancyPrimary else ApplePalette.VibrancyTertiary,
        label = "scrubber_timestamp_color",
    )

    LiquidPillSlider(
        value = liveProgressFraction,
        onValueChange = onSeekFraction,
        onScrubPreviewChange = { preview ->
            scrubPreviewFraction = preview
            if (preview != null) onUserInteraction()
        },
        idleHeight = AppleRuler.ScrubberHeight,
        activeHeight = AppleRuler.ScrubberActiveHeight,
        enabled = interactive,
        reduceMotion = reduceMotion
    )

    val elapsed = (effectiveFraction * effectiveDurationSec).roundToInt().coerceIn(0, effectiveDurationSec)
    val remaining = (effectiveDurationSec - elapsed).coerceAtLeast(0)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = (-6).dp),
    ) {
        Text(
            text = formatTimeSeconds(elapsed),
            color = timestampColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.align(Alignment.CenterStart),
        )
        val isLosslessBadge = track.badgeLabel.contains("Lossless", ignoreCase = true)
        val badgeText = when {
            isLosslessBadge -> "Lossless"
            track.badgeLabel.isNotBlank() -> track.badgeLabel.substringBefore(" · ").trim()
            else -> ""
        }
        if (badgeText.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(AppleRuler.LosslessHeight)
                    .clip(RoundedCornerShape(AppleRuler.LosslessRadius))
                    .background(ApplePalette.LosslessPillBg)
                    .then(
                        if (interactive) Modifier.clickable { onOpenSources() } else Modifier
                    )
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isLosslessBadge) {
                    Icon(
                        imageVector = AppleVectorIcons.LosslessWave,
                        contentDescription = null,
                        tint = ApplePalette.VibrancySecondary,
                        modifier = Modifier.size(width = 14.dp, height = 10.dp)
                    )
                }
                Text(
                    text = badgeText,
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = "-${formatTimeSeconds(remaining)}",
            color = timestampColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
fun LiquidPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    idleHeight: androidx.compose.ui.unit.Dp,
    activeHeight: androidx.compose.ui.unit.Dp,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    onScrubPreviewChange: ((Float?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnScrubPreviewChange by rememberUpdatedState(onScrubPreviewChange)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var edgeOvershoot by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            dragging = false
            dragFraction = null
            edgeOvershoot = 0f
            latestOnScrubPreviewChange?.invoke(null)
        }
    }
    val targetScaleY = (activeHeight.value / idleHeight.value.coerceAtLeast(1f)).coerceAtLeast(1f)
    val swellScaleYState = animateFloatAsState(
        targetValue = if (dragging && enabled) targetScaleY else 1f,
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(1.0f, 0.16f),
        label = "slider_scale_y"
    )
    val animatedOvershootState = animateFloatAsState(
        targetValue = if (dragging && enabled && !reduceMotion) {
            edgeOvershoot.coerceIn(-0.028f, 0.028f)
        } else {
            0f
        },
        animationSpec = if (reduceMotion) snap() else AppleMotion.springSpec(0.86f, 0.20f),
        label = "slider_overshoot_x"
    )
    val displayedValue = if (dragging && enabled) (dragFraction ?: value) else value
    val pointerModifier = if (enabled) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val width = size.width.toFloat().coerceAtLeast(1f)
                val downY = down.position.y
                var latest = (down.position.x / width).coerceIn(0f, 1f)
                var hitBoundary = latest == 0f || latest == 1f
                var committed = false
                dragging = true
                dragFraction = latest
                edgeOvershoot = 0f
                latestOnScrubPreviewChange?.invoke(latest)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                down.consume()
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            committed = false
                            dragging = false
                            edgeOvershoot = 0f
                            dragFraction = null
                            latestOnScrubPreviewChange?.invoke(null)
                            break
                        }
                        if (!change.pressed) {
                            committed = true
                            val commit = latest
                            latestOnValueChange(commit)
                            dragging = false
                            edgeOvershoot = 0f
                            dragFraction = null
                            latestOnScrubPreviewChange?.invoke(null)
                            break
                        }
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            val verticalDistDp = abs(change.position.y - downY) / density
                            val speedMultiplier = AppleSheetMotion.computeFineScrubMultiplier(verticalDistDp)
                            val raw = latest + (delta.x / width) * speedMultiplier
                            latest = raw.coerceIn(0f, 1f)
                            edgeOvershoot = when {
                                raw < 0f -> (raw * 0.16f).coerceIn(-0.028f, 0f)
                                raw > 1f -> ((raw - 1f) * 0.16f).coerceIn(0f, 0.028f)
                                else -> 0f
                            }
                            val atBoundary = latest == 0f || latest == 1f
                            if (atBoundary && !hitBoundary) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            hitBoundary = atBoundary
                            dragFraction = latest
                            latestOnScrubPreviewChange?.invoke(latest)
                            change.consume()
                        }
                    }
                } finally {
                    if (!committed) {
                        dragging = false
                        dragFraction = null
                        edgeOvershoot = 0f
                        latestOnScrubPreviewChange?.invoke(null)
                    }
                }
            }
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppleRuler.ScrubberTouchHeight)
            .then(pointerModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(idleHeight)
                .graphicsLayer {
                    val animatedOvershoot = animatedOvershootState.value
                    scaleY = swellScaleYState.value
                    scaleX = 1f + kotlin.math.abs(animatedOvershoot).coerceIn(0f, 0.028f)
                    transformOrigin = when {
                        animatedOvershoot < -0.0005f -> TransformOrigin(1f, 0.5f)
                        animatedOvershoot > 0.0005f -> TransformOrigin(0f, 0.5f)
                        else -> TransformOrigin.Center
                    }
                }
                .clip(CircleShape)
                .background(ApplePalette.ScrubberTrack)
        ) {
            if (displayedValue > 0.001f || dragging) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayedValue.coerceIn(0.01f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (dragging && enabled) ApplePalette.ScrubberActiveFill else ApplePalette.ScrubberIdleFill)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransportGlyphButton(
    icon: ImageVector,
    contentDescription: String,
    glyphWidth: androidx.compose.ui.unit.Dp,
    glyphHeight: androidx.compose.ui.unit.Dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.86f else 1f,
        animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
        label = "transport_press"
    )
    val haloAlphaState = animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 180),
        label = "transport_halo_alpha",
    )
    Box(
        modifier = Modifier
            .size(AppleRuler.TransportTouchTarget)
            .graphicsLayer {
                val sc = scaleState.value
                scaleX = sc
                scaleY = sc
            }
            .clip(CircleShape)
            .drawBehind {
                val a = haloAlphaState.value
                if (a > 0.001f) {
                    drawCircle(ApplePalette.TransportPressFill.copy(alpha = ApplePalette.TransportPressFill.alpha * a))
                }
            }
            .then(
                if (enabled) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            AppleHaptics.transportClick(view)
                            onClick()
                        },
                        onLongClick = onLongClick?.let { handler ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                handler()
                            }
                        },
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ApplePalette.VibrancyPrimary,
            modifier = Modifier.size(width = glyphWidth, height = glyphHeight)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransportPainterButton(
    painter: Painter,
    contentDescription: String,
    glyphWidth: androidx.compose.ui.unit.Dp,
    glyphHeight: androidx.compose.ui.unit.Dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && enabled) 0.86f else 1f,
        animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
        label = "transport_painter_press"
    )
    val haloAlphaState = animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 180),
        label = "transport_painter_halo_alpha",
    )
    Box(
        modifier = Modifier
            .size(AppleRuler.TransportTouchTarget)
            .graphicsLayer {
                val sc = scaleState.value
                scaleX = sc
                scaleY = sc
            }
            .clip(CircleShape)
            .drawBehind {
                val a = haloAlphaState.value
                if (a > 0.001f) {
                    drawCircle(ApplePalette.TransportPressFill.copy(alpha = ApplePalette.TransportPressFill.alpha * a))
                }
            }
            .then(
                if (enabled) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            AppleHaptics.transportClick(view)
                            onClick()
                        },
                        onLongClick = onLongClick?.let { handler ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                handler()
                            }
                        },
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = ApplePalette.VibrancyPrimary,
            modifier = Modifier
                .size(width = glyphWidth, height = glyphHeight)
                .graphicsLayer {
                    // Compensate for avd_play_to_pause 24dp viewport padding without altering TransportPlaySize (52.dp)
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
    }
}

@Composable
private fun PlayerModeToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    reduceMotion: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.94f else 1f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "mode_toggle_press_scale",
    )
    val activeProgressState = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = 120, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = 1.0f, stiffness = 420f)
        },
        label = "mode_toggle_active_progress",
    )
    // 44dp invisible touch hitbox around 34x28dp visual pill
    Box(
        modifier = Modifier
            .size(AppleRuler.ModeTouchTarget)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { onClick() }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = AppleRuler.ModePillWidth, height = AppleRuler.ModePillHeight)
                .graphicsLayer {
                    val sc = pressScaleState.value
                    scaleX = sc
                    scaleY = sc
                }
                .clip(RoundedCornerShape(AppleRuler.ModePillRadius))
                .background(
                    ApplePalette.ActiveModePillBg.copy(
                        alpha = ApplePalette.ActiveModePillBg.alpha * activeProgressState.value.coerceIn(0f, 1f)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            // Crisp contrast switch at 0.5f prevents mid-transition grey-on-grey glyph disappearance
            val iconInk = if (activeProgressState.value >= 0.5f) {
                ApplePalette.ActiveModePillInk
            } else {
                ApplePalette.VibrancySecondary
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconInk,
                modifier = Modifier.size(AppleRuler.ModeIconSize)
            )
        }
    }
}

