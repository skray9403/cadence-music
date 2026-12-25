package com.cadence.music.appleui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 1:1 Pixel 8a Now Playing overlay matching 1000145678.png:
 * - No volume bar, no top grabber pill
 * - Anchored shared-geometry morph from miniPillRect/miniArtRect -> full viewport & 308dp cover
 * - True 3:4 portrait full-bleed ONLY when track.posterRes != null (never stretches 1:1 art)
 * - Tight-bounds Apple transport glyphs, 48dp pointer-down scrubber, hoisted static compact header
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    reduceMotion: Boolean = false,
    forcedModeHeaderProgress: Float? = null,
    fullBleedPoster: Boolean = false,
    positionMsProvider: (() -> Long)? = null,
    durationMsProvider: (() -> Long)? = null,
    modifier: Modifier = Modifier
) {
    val isSheetMounted by remember {
        derivedStateOf { expansion.value > 0.004f || expansion.targetValue > 0.004f }
    }
    if (!isSheetMounted) return

    val isClosingPassthrough by remember {
        derivedStateOf { expansion.targetValue == 0f && expansion.value < 0.25f }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var showMoreSheet by remember { mutableStateOf(false) }
    var restingArtRect by remember { mutableStateOf(Rect.Zero) }
    var lyricsControlsVisible by remember { mutableStateOf(true) }
    LaunchedEffect(mode) {
        if (mode != PlayerMode.LYRICS) {
            lyricsControlsVisible = true
        }
    }
    val targetLyricsDockVisibility = AppleModeTransitionMotion.resolveLyricsDockVisibility(
        isLyricsMode = mode == PlayerMode.LYRICS,
        lyricsControlsVisible = lyricsControlsVisible,
    )
    val animatedLyricsDockState = animateFloatAsState(
        targetValue = targetLyricsDockVisibility,
        animationSpec = spring(
            stiffness = AppleModeTransitionMotion.SPRING_STIFFNESS,
            dampingRatio = AppleModeTransitionMotion.SPRING_DAMPING_RATIO,
        ),
        label = "lyrics_dock_visibility"
    )
    val lyricsDockProgress = if (reduceMotion) targetLyricsDockVisibility else animatedLyricsDockState.value

    val hasPortraitPoster = (track.posterRes != null || !track.motionPosterUrl.isNullOrBlank()) && fullBleedPosterEnabled
    val posterModeAlphaState = animateFloatAsState(
        targetValue = if (mode == PlayerMode.ARTWORK && hasPortraitPoster) 1f else 0f,
        animationSpec = tween(durationMillis = AppleMotion.ModeFadeDurationMs, easing = FastOutSlowInEasing),
        label = "poster_mode_alpha"
    )
    val targetModeHeaderProgress = AppleModeTransitionMotion.resolveTargetProgress(mode)
    val animatedHeaderMorphState = animateFloatAsState(
        targetValue = targetModeHeaderProgress,
        animationSpec = spring(
            stiffness = AppleModeTransitionMotion.SPRING_STIFFNESS,
            dampingRatio = AppleModeTransitionMotion.SPRING_DAMPING_RATIO,
        ),
        label = "header_morph"
    )
    val modeHeaderProgress = AppleModeTransitionMotion.resolveProgress(
        animatedProgress = animatedHeaderMorphState.value,
        targetProgress = targetModeHeaderProgress,
        reduceMotion = reduceMotion,
        forcedProgress = forcedModeHeaderProgress,
    )
    val artScaleState = animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.90f,
        animationSpec = AppleMotion.springSpec(0.94f, 0.28f),
        label = "art_play_scale"
    )
    var lastSecondaryMode by remember { mutableStateOf(PlayerMode.LYRICS) }
    if (mode != PlayerMode.ARTWORK) {
        lastSecondaryMode = mode
    }
    val showPosterLayer by remember { derivedStateOf { posterModeAlphaState.value > 0.01f } }
    val showArtworkLayer = modeHeaderProgress < 0.99f
    val showSecondaryLayer = modeHeaderProgress > 0.01f

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val viewportHeightDp = maxHeight

        LaunchedEffect(fullWidthPx, fullHeightPx) {
            restingArtRect = Rect.Zero
        }

        val hasMeasuredMini = miniPillRect != Rect.Zero && miniPillRect.width > 10f
        val isFlyingArtActive by remember(reduceMotion, hasMeasuredMini, miniArtRect, mode, hasPortraitPoster) {
            derivedStateOf {
                !reduceMotion && hasMeasuredMini && miniArtRect != Rect.Zero &&
                    expansion.value < 0.995f && mode == PlayerMode.ARTWORK && !hasPortraitPoster
            }
        }

        // NestedScrollConnection for scroll-top pull-to-dismiss + mid-pull upward reversal in Lyrics & Up Next
        val sheetDismissNestedScroll = remember(fullHeightPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    // If sheet is already pulled partway down and user reverses upward, consume only remaining travel to 1f
                    if (available.y < 0f && source == NestedScrollSource.UserInput && expansion.value < 0.999f) {
                        val (nextProgress, consumedY) = AppleMotion.consumePreScrollToFull(
                            currentProgress = expansion.value,
                            availableY = available.y,
                            fullTravelPx = fullHeightPx
                        )
                        scope.launch { expansion.snapTo(nextProgress) }
                        return Offset(0f, consumedY)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    // Downward overscroll at list top (available.y > 0) pulls the sheet down 1:1
                    if (available.y > 0f && source == NestedScrollSource.UserInput) {
                        val deltaProgress = -available.y / fullHeightPx
                        scope.launch {
                            expansion.snapTo((expansion.value + deltaProgress).coerceIn(0f, 1f))
                        }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (expansion.value < 0.995f) {
                        val target = AppleMotion.resolveSnapTargetPx(
                            currentProgress = expansion.value,
                            velocityPxPerSec = available.y,
                            fullTravelPx = fullHeightPx
                        )
                        val damping = if (target == 0f) {
                            AppleSheetMotion.collapseDampingFor(expansion.value, available.y)
                        } else {
                            androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                        }
                        expansion.animateTo(
                            targetValue = target,
                            animationSpec = AppleSheetMotion.sheetSpring(dampingRatio = damping),
                            initialVelocity = -available.y / fullHeightPx
                        )
                    }
                    return Velocity.Zero
                }
            }
        }

        val dragModifier = if (!isClosingPassthrough) {
            Modifier.pointerInput(fullHeightPx) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        scope.launch { expansion.stop() }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val deltaProgress = -dragAmount / fullHeightPx
                        val adjusted = AppleMotion.applySheetOvershootRubberband(expansion.value + deltaProgress)
                        scope.launch { expansion.snapTo(adjusted) }
                    },
                    onDragEnd = {
                        val vY = tracker.calculateVelocity().y
                        val target = AppleMotion.resolveSnapTargetPx(
                            currentProgress = expansion.value,
                            velocityPxPerSec = vY,
                            fullTravelPx = fullHeightPx
                        )
                        val damping = if (target == 0f) {
                            AppleSheetMotion.collapseDampingFor(expansion.value, vY)
                        } else {
                            androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                        }
                        scope.launch {
                            expansion.animateTo(
                                targetValue = target,
                                animationSpec = AppleSheetMotion.sheetSpring(dampingRatio = damping),
                                initialVelocity = -vY / fullHeightPx
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            expansion.animateTo(
                                targetValue = if (expansion.value >= 0.5f) 1f else 0f,
                                animationSpec = AppleMotion.SheetSpring
                            )
                        }
                    }
                )
            }
        } else {
            Modifier
        }

        val usePillClipMorph = hasMeasuredMini && !reduceMotion
        val morphClipPath = remember { Path() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = expansion.value.coerceIn(0f, 1f)
                    if (usePillClipMorph) {
                        val riseOffsetPx = (1f - p) * (miniPillRect.top.coerceAtLeast(0f) * 0.16f)
                        scaleX = 1f
                        scaleY = 1f
                        translationX = 0f
                        translationY = riseOffsetPx
                        alpha = (p * 5.0f).coerceIn(0f, 1f)
                    } else {
                        val t = AppleSheetMotion.computeSharedContainerTransform(
                            progress = p,
                            miniRect = miniPillRect,
                            fullWidthPx = fullWidthPx,
                            fullHeightPx = fullHeightPx,
                            reduceMotion = reduceMotion,
                        )
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = t.scaleX
                        scaleY = t.scaleY
                        translationX = t.translationX
                        translationY = t.translationY
                        alpha = if (reduceMotion) p else (p * 4.5f).coerceIn(0f, 1f)
                        shape = RoundedCornerShape(t.cornerRadiusDp.dp)
                        clip = t.cornerRadiusDp > 0.5f
                    }
                }
                .drawWithContent {
                    val p = expansion.value.coerceIn(0f, 1f)
                    if (usePillClipMorph && p < 0.998f) {
                        val riseOffsetPx = (1f - p) * (miniPillRect.top.coerceAtLeast(0f) * 0.16f)
                        val c = AppleSheetMotion.computeSharedContainerClipRect(
                            progress = p,
                            miniRect = miniPillRect,
                            fullWidthPx = size.width,
                            fullHeightPx = size.height,
                            reduceMotion = false,
                        )
                        val rPx = c.cornerRadiusDp.dp.toPx()
                        morphClipPath.rewind()
                        morphClipPath.addRoundRect(
                            RoundRect(
                                left = c.left,
                                top = c.top - riseOffsetPx,
                                right = c.right,
                                bottom = c.bottom - riseOffsetPx,
                                cornerRadius = CornerRadius(rPx, rPx),
                            )
                        )
                        clipPath(morphClipPath) {
                            this@drawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                }
                .then(dragModifier)
        ) {
            // Cover-sampled pre-blurred mesh backdrop with pause-safe drift & anti-banding noise
            PreBlurredTrackBackdrop(
                track = track,
                backgroundMotionEnabled = backgroundMotionEnabled,
                isPlaying = isPlaying,
            )

            // Full-bleed motion poster / portrait cover (synchronized fade with mode switch, GPU alpha)
            if (showPosterLayer && hasPortraitPoster) {
                PortraitFullBleedPoster(
                    trackId = track.id,
                    posterRes = track.posterRes,
                    posterUrl = track.motionPosterUrl,
                    fallbackArtUrl = track.artUrl,
                    motionBgColorHex = track.motionBgColorHex,
                    isPlaying = isPlaying,
                    backgroundMotionEnabled = backgroundMotionEnabled && isPlaying,
                    modifier = Modifier.graphicsLayer {
                        val p = expansion.value.coerceIn(0f, 1f)
                        val openAlpha = if (reduceMotion) 1f else (p * 1.45f).coerceIn(0f, 1f)
                        alpha = openAlpha * posterModeAlphaState.value
                    }
                )
            } else if (fullBleedPoster) {
                // R4 Full-bleed feathered artwork bleeding behind status bar (top ~54%), morphing to 48dp compact slot
                val fullWidthDp = this@BoxWithConstraints.maxWidth.value
                val fullHeightDp = this@BoxWithConstraints.maxHeight.value
                val compactX = AppleRuler.PlayerGutter.value
                val compactY = 42f
                val fbFrame = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
                    progress = modeHeaderProgress,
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
                    elevation = lerp(0.dp, 8.dp, modeHeaderProgress),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = fbFrame.offsetXDp.dp.roundToPx(),
                                y = fbFrame.offsetYDp.dp.roundToPx(),
                            )
                        }
                        .size(width = fbFrame.widthDp.dp, height = fbFrame.heightDp.dp)
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            if (feather > 0.01f) {
                                drawRect(brush = featherBrush, blendMode = BlendMode.DstIn)
                            }
                        }
                )
            }

            // Main 1:1 Player Layout (no top grabber, no volume bar — matches 1000145678.png)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .graphicsLayer {
                        val p = expansion.value.coerceIn(0f, 1f)
                        alpha = AppleSheetMotion.computeExpandedControlsAlpha(p, reduceMotion)
                        translationY = if (usePillClipMorph) (1f - p) * 36.dp.toPx() else 0f
                    }
            ) {
                // Dynamic upper content region with single shared-artwork Main <-> Lyrics <-> Up Next morph
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val upperWidthDp = maxWidth
                    val upperHeightDp = maxHeight
                    val adaptiveArtSize = (viewportHeightDp - 420.dp)
                        .coerceIn(240.dp, AppleModeTransitionMotion.HERO_ARTWORK_SIZE_DP.dp)
                    val titleBandReserveDp = 88.dp
                    val heroArtAreaHeightDp = (upperHeightDp - titleBandReserveDp).coerceAtLeast(adaptiveArtSize)
                    val heroX = ((upperWidthDp - adaptiveArtSize) / 2f).value.coerceAtLeast(0f)
                    val heroY = ((heroArtAreaHeightDp - adaptiveArtSize) / 2f).value.coerceAtLeast(0f)
                    val compactX = AppleRuler.PlayerGutter.value
                    val compactY = 14f
                    val artworkFrame = AppleModeTransitionMotion.computeArtworkFrame(
                        progress = modeHeaderProgress,
                        heroX = heroX,
                        heroY = heroY,
                        compactX = compactX,
                        compactY = compactY,
                    )
                    // Respect adaptive smaller viewports when near hero mode (p=0f -> adaptiveArtSize, p=1f -> 48dp)
                    val resolvedArtSizeDp = lerp(
                        adaptiveArtSize,
                        AppleModeTransitionMotion.COMPACT_ARTWORK_SIZE_DP.dp,
                        modeHeaderProgress,
                    )
                    val mainBodyAlpha = AppleModeTransitionMotion.computeMainBodyAlpha(modeHeaderProgress)
                    val compactHeaderAlpha = AppleModeTransitionMotion.computeCompactHeaderContentAlpha(modeHeaderProgress)
                    val secondaryBodyAlpha = AppleModeTransitionMotion.computeSecondaryBodyAlpha(modeHeaderProgress)
                    val secondaryBodyOffsetYDp = AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(
                        progress = modeHeaderProgress,
                        reduceMotion = reduceMotion,
                    )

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
                                    // Invisible slot anchor measuring exact resting hero bounds for R1 pill expansion flying artwork
                                    Box(
                                        modifier = Modifier
                                            .size(adaptiveArtSize)
                                            .onGloballyPositioned { coords ->
                                                val b = coords.boundsInRoot()
                                                if (b.width > 10f) {
                                                    val p = expansion.value.coerceIn(0f, 1f)
                                                    val ty = if (usePillClipMorph) {
                                                        with(density) { ((1f - p) * 36.dp.toPx()) }
                                                    } else {
                                                        AppleSheetMotion.computeSheetTranslationY(p, fullHeightPx, reduceMotion)
                                                    }
                                                    val nextRect = Rect(
                                                        left = b.left,
                                                        top = b.top - ty,
                                                        right = b.right,
                                                        bottom = b.bottom - ty,
                                                    )
                                                    if (kotlin.math.abs(nextRect.top - restingArtRect.top) > 2f ||
                                                        kotlin.math.abs(nextRect.width - restingArtRect.width) > 2f
                                                    ) {
                                                        restingArtRect = nextRect
                                                    }
                                                }
                                            }
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }

                            // Title / Artist / Star / More row (32dp gutters + horizontal swipe-to-skip)
                            val titleHaptic = LocalHapticFeedback.current
                            val swipeSkipThresholdPx = with(density) { AppleSheetMotion.SWIPE_SKIP_THRESHOLD_DP.dp.toPx() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = mainBodyAlpha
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
                                    .padding(start = AppleRuler.PlayerGutter, end = 24.dp, bottom = AppleRuler.TitleToScrubberGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FadingMarqueeText(
                                        text = track.title,
                                        style = TextStyle(
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.4).sp
                                        ),
                                        color = ApplePalette.VibrancyPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    FadingMarqueeText(
                                        text = track.artist,
                                        style = TextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Normal,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = ApplePalette.VibrancySecondary,
                                        modifier = Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            scope.launch {
                                                expansion.animateTo(0f, AppleMotion.SheetSpring)
                                            }
                                            onOpenArtist(track.primaryArtist)
                                        }
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                PlayerActionCircle(
                                    icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = ApplePalette.VibrancyPrimary,
                                    onClick = onToggleFavorite
                                )
                                PlayerActionCircle(
                                    icon = Icons.Rounded.MoreVert,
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
                                .padding(top = 74.dp)
                                .graphicsLayer {
                                    alpha = secondaryBodyAlpha
                                    translationY = secondaryBodyOffsetYDp.dp.toPx()
                                }
                        ) {
                            val lyricsSelected = lastSecondaryMode == PlayerMode.LYRICS
                            val lyricsLayerAlphaState = animateFloatAsState(
                                targetValue = if (lyricsSelected) 1f else 0f,
                                animationSpec = spring(dampingRatio = 1.0f, stiffness = 380f),
                                label = "lyrics_layer_alpha",
                            )
                            val queueLayerAlphaState = animateFloatAsState(
                                targetValue = if (lyricsSelected) 0f else 1f,
                                animationSpec = spring(dampingRatio = 1.0f, stiffness = 380f),
                                label = "queue_layer_alpha",
                            )
                            val lyricsAlpha = if (reduceMotion) (if (lyricsSelected) 1f else 0f) else lyricsLayerAlphaState.value
                            val queueAlpha = if (reduceMotion) (if (lyricsSelected) 0f else 1f) else queueLayerAlphaState.value

                            // Keep BOTH LazyColumns mounted so switching Lyrics <-> Up Next preserves scroll state & thumbnails
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = lyricsAlpha
                                        translationY = if (reduceMotion) 0f else (1f - lyricsAlpha) * 14.dp.toPx()
                                    }
                                    .then(
                                        if (lyricsAlpha < 0.05f) {
                                            Modifier.pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent()
                                                    }
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                AppleLyricsBody(
                                    track = track,
                                    currentTimeSec = progressFraction * track.durationSec,
                                    currentTimeMs = positionMsProvider?.invoke(),
                                    isPlaying = isPlaying,
                                    reduceMotion = reduceMotion,
                                    vocalLevel = vocalLevel,
                                    onVocalLevelChange = onVocalLevelChange,
                                    onSeekToSec = { sec ->
                                        onSeekFraction((sec.toFloat() / track.durationSec).coerceIn(0f, 1f))
                                    },
                                    onCanvasTap = {
                                        lyricsControlsVisible = !lyricsControlsVisible
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (lyricsSelected) Modifier.nestedScroll(sheetDismissNestedScroll) else Modifier
                                        )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = queueAlpha
                                        translationY = if (reduceMotion) 0f else (1f - queueAlpha) * 14.dp.toPx()
                                    }
                                    .then(
                                        if (queueAlpha < 0.05f) {
                                            Modifier.pointerInput(Unit) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        awaitPointerEvent()
                                                    }
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                AppleQueueBody(
                                    currentTrack = track,
                                    queue = queue,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    autoplayEnabled = autoplayEnabled,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onToggleAutoplay = onToggleAutoplay,
                                    onClearHistory = {},
                                    onSelectTrack = onSelectTrack,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (!lyricsSelected) Modifier.nestedScroll(sheetDismissNestedScroll) else Modifier
                                        )
                                )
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
                                    expansion.animateTo(0f, AppleMotion.SheetSpring)
                                }
                                onOpenArtist(track.primaryArtist)
                            },
                            showArtwork = false,
                            artworkSize = AppleModeTransitionMotion.COMPACT_ARTWORK_SIZE_DP.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                                .graphicsLayer {
                                    alpha = compactHeaderAlpha
                                }
                        )
                    }

                    // ONE single shared EditorialArtwork across Main (308dp) <-> Lyrics/Up Next (48dp) — zero duplicate art
                    if (!hasPortraitPoster && !fullBleedPoster) {
                        val heroPlayScale = 1f + (artScaleState.value - 1f) * (1f - modeHeaderProgress)
                        EditorialArtwork(
                            track = track,
                            cornerRadius = artworkFrame.cornerRadiusDp.dp,
                            elevation = lerp(24.dp, 8.dp, modeHeaderProgress),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset {
                                    IntOffset(
                                        x = artworkFrame.offsetXDp.dp.roundToPx(),
                                        y = artworkFrame.offsetYDp.dp.roundToPx(),
                                    )
                                }
                                .size(resolvedArtSizeDp)
                                .graphicsLayer {
                                    alpha = if (isFlyingArtActive) 0f else 1f
                                    scaleX = heroPlayScale
                                    scaleY = heroPlayScale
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
                }

                // PINNED BOTTOM DOCK — Exact 1:1 1000145678.png geometry (no volume bar)
                PinnedPlayerBottomDock(
                    track = track,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    mode = mode,
                    onTogglePlay = onTogglePlay,
                    onSkipPrev = onSkipPrev,
                    onSkipNext = onSkipNext,
                    onSeekFraction = onSeekFraction,
                    onModeChange = onModeChange,
                    modifier = Modifier.graphicsLayer {
                        alpha = lyricsDockProgress
                        translationY = if (reduceMotion) 0f else (1f - lyricsDockProgress) * 120.dp.toPx()
                    }
                )
            }
        }

        // Zero-recomposition GPU-only shared-geometry flying artwork (miniArtRect -> restingArtRect)
        if (isFlyingArtActive) {
            val hasMeasuredTarget = restingArtRect != Rect.Zero && restingArtRect.width > 10f
            val fallbackSizeDp = (viewportHeightDp - 420.dp).coerceIn(240.dp, AppleRuler.ArtworkSize)
            val targetArtSizePx = if (hasMeasuredTarget) restingArtRect.width else with(density) { fallbackSizeDp.toPx() }
            val targetArtSizeDp = with(density) { targetArtSizePx.toDp() }
            val targetLeft = if (hasMeasuredTarget) restingArtRect.left else (fullWidthPx - targetArtSizePx) / 2f
            val targetTop = if (hasMeasuredTarget) restingArtRect.top else with(density) { 112.dp.toPx() }
            val startScale = (miniArtRect.width / targetArtSizePx.coerceAtLeast(1f)).coerceIn(0.05f, 1f)

            EditorialArtwork(
                track = track,
                cornerRadius = AppleRuler.ArtworkRadius,
                elevation = 20.dp,
                modifier = Modifier
                    .size(targetArtSizeDp)
                    .graphicsLayer {
                        val p = expansion.value.coerceIn(0f, 1f)
                        val endScale = artScaleState.value
                        val currentScale = startScale + (endScale - startScale) * p
                        val centeredTargetLeft = targetLeft + (targetArtSizePx * (1f - endScale)) / 2f
                        val centeredTargetTop = targetTop + (targetArtSizePx * (1f - endScale)) / 2f
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = currentScale
                        scaleY = currentScale
                        translationX = miniArtRect.left + (centeredTargetLeft - miniArtRect.left) * p
                        translationY = miniArtRect.top + (centeredTargetTop - miniArtRect.top) * p
                    }
            )
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ApplePalette.DarkSurface,
            contentColor = ApplePalette.VibrancyPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Player Appearance",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApplePalette.VibrancyPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Motion", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Subtle breathing motion on pre-blurred artwork",
                            fontSize = 12.sp,
                            color = ApplePalette.VibrancySecondary
                        )
                    }
                    Switch(
                        checked = backgroundMotionEnabled,
                        onCheckedChange = onToggleBackgroundMotion,
                        colors = SwitchDefaults.colors(checkedTrackColor = ApplePalette.BrandRed)
                    )
                }
                if (track.posterRes != null || !track.motionPosterUrl.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3:4 Portrait Artwork", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Use dedicated 3:4 portrait poster for this track",
                                fontSize = 12.sp,
                                color = ApplePalette.VibrancySecondary
                            )
                        }
                        Switch(
                            checked = fullBleedPosterEnabled,
                            onCheckedChange = onToggleFullBleedPoster,
                            colors = SwitchDefaults.colors(checkedTrackColor = ApplePalette.BrandRed)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ApplePalette.SolidPillElevated)
                        .clickable {
                            showMoreSheet = false
                            scope.launch {
                                expansion.animateTo(0f, AppleMotion.SheetSpring)
                            }
                            onOpenArtist(track.primaryArtist)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Go to Artist", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(track.primaryArtist, fontSize = 13.sp, color = ApplePalette.VibrancySecondary)
                }
                Spacer(Modifier.height(12.dp))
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
    mode: PlayerMode,
    onTogglePlay: () -> Unit,
    onHoldPlay: () -> Unit = {},
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    onOpenSources: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.PlayerGutter)
            .padding(bottom = AppleRuler.DockBottomPadding)
    ) {
        // 1. Liquid Pill Scrubber (4dp clean resting pill -> 10dp swell on pointer-down inside 48dp touch hitbox)
        LiquidPillSlider(
            value = progressFraction,
            onValueChange = onSeekFraction,
            idleHeight = 4.dp,
            activeHeight = 10.dp
        )

        // Timestamp + centered Lossless/Dolby Atmos pill + remaining time
        val elapsed = (progressFraction * track.durationSec).roundToInt()
        val remaining = (track.durationSec - elapsed).coerceAtLeast(0)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-8).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeSeconds(elapsed),
                color = ApplePalette.VibrancyTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Row(
                modifier = Modifier
                    .height(AppleRuler.LosslessHeight)
                    .clip(RoundedCornerShape(AppleRuler.LosslessRadius))
                    .background(ApplePalette.LosslessPillBg)
                    .clickable { onOpenSources() }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = track.badgeLabel,
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "-${formatTimeSeconds(remaining)}",
                color = ApplePalette.VibrancyTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(Modifier.height(AppleRuler.DockTransportToModesGap))

        // 2. True-Ink Transport Controls (45dp Rewind, 39dp Play/Pause, 45dp Forward)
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
                onClick = onSkipPrev
            )
            TransportGlyphButton(
                icon = if (isPlaying) AppleVectorIcons.Pause else AppleVectorIcons.Play,
                contentDescription = if (isPlaying) "Pause" else "Play",
                glyphWidth = AppleRuler.TransportPlaySize,
                glyphHeight = AppleRuler.TransportPlaySize,
                onClick = onTogglePlay
            )
            TransportGlyphButton(
                icon = AppleVectorIcons.Forward,
                contentDescription = "Next",
                glyphWidth = AppleRuler.TransportSkipWidth,
                glyphHeight = AppleRuler.TransportSkipHeight,
                onClick = onSkipNext
            )
        }

        Spacer(Modifier.height(AppleRuler.DockScrubberToTransportGap))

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
                onClick = {
                    onModeChange(if (mode == PlayerMode.LYRICS) PlayerMode.ARTWORK else PlayerMode.LYRICS)
                }
            )
            PlayerModeToggleButton(
                icon = Icons.Rounded.Cast,
                contentDescription = "AirPlay & Cast",
                active = false,
                onClick = {}
            )
            PlayerModeToggleButton(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                contentDescription = "Up Next",
                active = mode == PlayerMode.QUEUE,
                onClick = {
                    onModeChange(if (mode == PlayerMode.QUEUE) PlayerMode.ARTWORK else PlayerMode.QUEUE)
                }
            )
        }
    }
}

/**
 * 48dp invisible hitbox scrubber that swells IMMEDIATELY on pointer-down (awaitFirstDown)
 * and tracks 1:1 horizontally without waiting for drag slop.
 */
@Composable
fun LiquidPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    idleHeight: androidx.compose.ui.unit.Dp,
    activeHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val targetScaleY = (activeHeight.value / idleHeight.value.coerceAtLeast(1f)).coerceAtLeast(1f)
    val swellScaleYState = animateFloatAsState(
        targetValue = if (dragging) targetScaleY else 1f,
        animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
        label = "slider_scale_y"
    )
    val displayedValue = dragFraction ?: value
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppleRuler.ScrubberTouchHeight)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    var latest = (down.position.x / width).coerceIn(0f, 1f)
                    dragFraction = latest
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            dragging = false
                            val commit = latest
                            dragFraction = null
                            onValueChange(commit)
                            break
                        }
                        if (change.positionChange() != Offset.Zero) {
                            latest = (change.position.x / width).coerceIn(0f, 1f)
                            dragFraction = latest
                            change.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(idleHeight)
                .graphicsLayer { scaleY = swellScaleYState.value }
                .clip(CircleShape)
                .background(ApplePalette.ScrubberTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayedValue.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (dragging) ApplePalette.ScrubberActiveFill else ApplePalette.ScrubberIdleFill)
            )
        }
    }
}

@Composable
private fun TransportGlyphButton(
    icon: ImageVector,
    contentDescription: String,
    glyphWidth: androidx.compose.ui.unit.Dp,
    glyphHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
        label = "transport_press"
    )
    Box(
        modifier = Modifier
            .size(AppleRuler.TransportTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) ApplePalette.TransportPressFill else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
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

@Composable
private fun PlayerModeToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    reduceMotion: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.94f else 1f,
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
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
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
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = androidx.compose.ui.graphics.lerp(
                    ApplePalette.VibrancySecondary,
                    ApplePalette.ActiveModePillInk,
                    activeProgressState.value.coerceIn(0f, 1f),
                ),
                modifier = Modifier.size(AppleRuler.ModeIconSize)
            )
        }
    }
}
