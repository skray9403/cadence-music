package com.cadence.music.v710ui

import androidx.compose.animation.AnimatedContent
import com.cadence.music.R
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import android.app.Activity
import android.os.Build
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons
import com.cadence.music.appleui.LyricsClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Full-Screen v7.1.0 Now Playing Sheet (10/10 Apple Music Parity Overhaul):
 * - Full-surface drag-to-dismiss coupled directly to `sheetProgress` (background scales 0.93 -> 1.0 live)
 * - SF-style `AppleVectorIcons` throughout (transport, LosslessWave, Cast, LyricsBubble, Star, MoreVert)
 * - `V710FadingMarqueeText` on title/artist & compact header
 * - LosslessWave badge centered BETWEEN elapsed & remaining timestamps
 * - Tactile Volume Bar wired to `AudioManager` (`StandardSeekbarHeight` / `StandardSeekbarRadius`)
 * - Multi-line word-cluster continuous karaoke sweep (`FlowRow` + `LyricsClock.computeWordFillProgress`)
 * - Sing vocal level slider (`onSetVocalLevel`) & Lyrics provider pill (`onSelectLyricsProviderForTrack`)
 * - Queue with History / Continue Playing separation, stable reorderable keys, and swipe trays
 */
@Composable
fun V710NowPlayingSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    sheetProgress: Animatable<Float, AnimationVector1D>,
    isSheetDragging: MutableState<Boolean>,
    liveSheetDragProgress: MutableFloatState,
    onDismiss: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit = {},
    dynamicPrimary: Color? = null,
    dynamicSecondary: Color? = null,
    isExpandedWidth: Boolean = false,
    isTabletop: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(V710PlayerMode.ARTWORK) }
    val sheetMorph = LocalV710MorphCoordinator.current
    LaunchedEffect(mode, sheetMorph) { sheetMorph?.isArtworkModeActive = (mode == V710PlayerMode.ARTWORK) }

    // Playback-gated clock (zero idle churn when paused; deferred lambda read in Canvas)
    val clockMs = remember(track.id) { mutableLongStateOf(state.positionMsProvider()) }
    LaunchedEffect(track.id, state.isPlaying, mode) {
        clockMs.longValue = state.positionMsProvider()
        if (!state.isPlaying) return@LaunchedEffect
        val intervalMs = if (mode == V710PlayerMode.LYRICS) 24L else 120L
        while (true) {
            clockMs.longValue = state.positionMsProvider()
            delay(intervalMs)
        }
    }

    val motionBgColor = remember(track.motionBgColorHex) {
        track.motionBgColorHex?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            val hex = if (raw.startsWith("#")) raw else "#$raw"
            runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
        }
    }
    val backdropPrimary = dynamicPrimary ?: motionBgColor ?: track.accentColor
    val backdropSecondary = dynamicSecondary ?: track.warmPillTint

    val isSheetMostlyExpanded by remember {
        derivedStateOf {
            val p = if (isSheetDragging.value) liveSheetDragProgress.floatValue else sheetProgress.value
            p > 0.5f
        }
    }
    DisposableEffect(view, isSheetMostlyExpanded) {
        val window = (view.context as? Activity)?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        if (isSheetMostlyExpanded && controller != null) {
            controller.isAppearanceLightStatusBars = false
        }
        onDispose {
            if (previousLightStatusBars != null) {
                controller.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }

    val currentTopCornerRadius by remember {
        derivedStateOf {
            val p = if (isSheetDragging.value) liveSheetDragProgress.floatValue else sheetProgress.value
            val t = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)
            V710Dimens.RadiusXxl * (1f - t)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(topStart = currentTopCornerRadius, topEnd = currentTopCornerRadius))
            .background(colors.playerBackdropBase),
    ) {
        val isTablet = isExpandedWidth || maxWidth >= 600.dp
        val sheetHeightPx = with(LocalDensity.current) { maxHeight.toPx().coerceAtLeast(1f) }

        val dismissDragModifier = Modifier.pointerInput(sheetHeightPx) {
            val velocityTracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker.resetTracking()
                    liveSheetDragProgress.floatValue = sheetProgress.value
                    isSheetDragging.value = true
                },
                onVerticalDrag = { change, dragAmount ->
                    val current = liveSheetDragProgress.floatValue
                    if (dragAmount > 0f || current < 1f) {
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val deltaProgress = -dragAmount / sheetHeightPx
                        liveSheetDragProgress.floatValue = (current + deltaProgress).coerceIn(0f, 1f)
                    }
                },
                onDragEnd = {
                    val finalProgress = liveSheetDragProgress.floatValue
                    val velocityY = velocityTracker.calculateVelocity().y
                    val normVelocity = (-velocityY / sheetHeightPx).coerceIn(-6f, 6f)
                    val projected = finalProgress + normVelocity * 0.16f
                    if (projected < 0.74f || velocityY > 900f) {
                        V710Haptics.gestureEnd(view)
                        scope.launch {
                            sheetProgress.snapTo(finalProgress)
                            isSheetDragging.value = false
                            onDismiss()
                        }
                    } else {
                        scope.launch {
                            sheetProgress.snapTo(finalProgress)
                            isSheetDragging.value = false
                            sheetProgress.animateTo(
                                targetValue = 1f,
                                initialVelocity = normVelocity,
                                animationSpec = spring(
                                    dampingRatio = 0.92f,
                                    stiffness = 380f,
                                ),
                            )
                        }
                    }
                },
                onDragCancel = {
                    val finalProgress = liveSheetDragProgress.floatValue
                    scope.launch {
                        sheetProgress.snapTo(finalProgress)
                        isSheetDragging.value = false
                        sheetProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.86f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                },
            )
        }

        V710AmbientMeshBackdrop(
            primaryColor = backdropPrimary,
            secondaryColor = backdropSecondary,
            isPlaying = state.isPlaying,
            isLyricsMode = mode == V710PlayerMode.LYRICS,
        )

        val fullBleedArt = mode == V710PlayerMode.ARTWORK && !(isTablet && !isTabletop)
        val statusTopPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().coerceAtLeast(36.dp)
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().coerceAtLeast(24.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!fullBleedArt) Modifier.padding(top = statusTopPad) else Modifier)
                .padding(bottom = navBottomPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Main Body: Artwork / Synced Lyrics / Queue (no top drag bar — matches Apple Music 7.1.0)
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    (fadeIn(tween(V710Motion.ActivityFadeInMs, easing = V710Motion.LinearOutSlowInEasing)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(220, easing = V710Motion.LinearOutSlowInEasing))) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.98f, animationSpec = tween(140)))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "v710_player_mode",
            ) { currentMode ->
                when (currentMode) {
                    V710PlayerMode.ARTWORK -> V710ArtworkModeBody(
                        track = track,
                        state = state,
                        backdropPrimary = backdropPrimary,
                        positionMsProvider = { clockMs.longValue },
                        isTablet = isTablet && !isTabletop,
                        actions = actions,
                        dismissDragModifier = dismissDragModifier,
                        onOpenArtist = {
                            actions.onOpenArtistByTrack(track)
                            onDismiss()
                        },
                        onOpenAudioOutput = onOpenAudioOutput,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )

                    V710PlayerMode.LYRICS -> V710LyricsModeBody(
                        track = track,
                        state = state,
                        positionMsProvider = { clockMs.longValue },
                        isTablet = isTablet,
                        actions = actions,
                        dismissDragModifier = dismissDragModifier,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )

                    V710PlayerMode.QUEUE -> V710QueueModeBody(
                        track = track,
                        state = state,
                        colors = colors,
                        actions = actions,
                        dismissDragModifier = dismissDragModifier,
                        onOpenTrackActions = { onOpenTrackActions(track) },
                    )
                }
            }

            // Persistent Scrubber + Lossless Badge + Transport Controls across Artwork, Lyrics & Queue (1000150047-49)
            V710PersistentTransportBlock(
                state = state,
                positionMsProvider = { clockMs.longValue },
                actions = actions,
                onOpenAudioOutput = onOpenAudioOutput,
            )

            Spacer(Modifier.height(46.dp))

            // Bottom Mode Toggle Row (LyricsBubble, Cast/AirPlay, Queue) — locked to 0.0% delta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 77.dp, end = 81.dp, top = 4.dp, bottom = 21.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                V710ModeToggleResIcon(
                    iconRes = R.drawable.v710_ic_nowplaying_lyrics,
                    label = "Lyrics",
                    active = mode == V710PlayerMode.LYRICS,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        mode = if (mode == V710PlayerMode.LYRICS) V710PlayerMode.ARTWORK else V710PlayerMode.LYRICS
                    },
                )
                if (mode == V710PlayerMode.LYRICS) {
                    Spacer(Modifier.size(48.dp))
                } else {
                    V710ModeToggleResIcon(
                        iconRes = R.drawable.v710_ic_nowplaying_fullscreen_cast,
                        label = "Audio Output",
                        active = state.isBitPerfectActive,
                        onClick = {
                            V710Haptics.scrubTick(view)
                            onOpenAudioOutput()
                        },
                    )
                }
                V710ModeToggleResIcon(
                    iconRes = R.drawable.v710_ic_nowplaying_queue,
                    label = "Playing Next",
                    active = mode == V710PlayerMode.QUEUE,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        mode = if (mode == V710PlayerMode.QUEUE) V710PlayerMode.ARTWORK else V710PlayerMode.QUEUE
                    },
                )
            }
        }
    }
}

@Composable
private fun V710ArtworkModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    backdropPrimary: Color,
    positionMsProvider: () -> Long,
    isTablet: Boolean,
    actions: AppleBridgeActions,
    dismissDragModifier: Modifier,
    onOpenArtist: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var prevPressed by remember { mutableStateOf(false) }
    var playPressed by remember { mutableStateOf(false) }
    var nextPressed by remember { mutableStateOf(false) }

    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.84f,
        animationSpec = tween(V710Motion.MiniExpandDurationMs, easing = V710Motion.MiniExpandEasing),
        label = "art_scale",
    )
    val artShadow by animateDpAsState(
        targetValue = if (state.isPlaying) V710Dimens.NowPlayingArtShadowPlaying else V710Dimens.NowPlayingArtShadowPaused,
        animationSpec = tween(V710Motion.MiniExpandDurationMs, easing = V710Motion.MiniExpandEasing),
        label = "art_shadow",
    )
    val prevScale by animateFloatAsState(
        targetValue = if (prevPressed) 0.84f else 1f,
        animationSpec = tween(V710Motion.NextPressDurationMs, easing = V710Motion.NextPressEasing),
        label = "prev_scale",
    )
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.86f else 1f,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "play_scale",
    )
    val nextScale by animateFloatAsState(
        targetValue = if (nextPressed) 0.84f else 1f,
        animationSpec = tween(V710Motion.NextPressDurationMs, easing = V710Motion.NextPressEasing),
        label = "next_scale",
    )
    val artMargin = if (isTablet) V710Dimens.NowPlayingArtMarginTablet else V710Dimens.NowPlayingArtMarginPhone

    val fullBleed = !isTablet
    val fullBleedScaleState = animateFloatAsState(
        targetValue = if (state.isPlaying) 1.015f else 1.0f,
        animationSpec = tween(V710Motion.PlayToggleDurationMs, easing = V710Motion.PlayToggleEasing),
        label = "full_bleed_pause_scale",
    )
    // 4-stage TrackChoreography skip ladder (Artwork 90ms -> Metadata 180ms, rapid-skip cancels cleanly)
    val trackArtAlpha = remember { Animatable(1f) }
    val trackTextSlideY = remember { Animatable(0f) }
    val trackTextAlpha = remember { Animatable(1f) }
    var lastChoreoTrackId by remember { mutableStateOf(track.id) }
    LaunchedEffect(track.id) {
        if (track.id != lastChoreoTrackId) {
            lastChoreoTrackId = track.id
            trackArtAlpha.snapTo(0.76f)
            trackTextSlideY.snapTo(14f)
            trackTextAlpha.snapTo(0.35f)
            launch { trackArtAlpha.animateTo(1f, tween(110, easing = V710Motion.FastOutSlowInEasing)) }
            launch { trackTextSlideY.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 460f)) }
            launch { trackTextAlpha.animateTo(1f, tween(180, easing = V710Motion.FastOutSlowInEasing)) }
        }
    }
    val artworkAlphaMask = remember {
        Brush.verticalGradient(
            0.00f to Color.Black,
            0.56f to Color.Black,
            0.78f to Color.Black.copy(alpha = 0.42f),
            0.94f to Color.Black.copy(alpha = 0.08f),
            1.00f to Color.Transparent,
        )
    }
    val topStatusScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.24f),
            1.0f to Color.Transparent,
        )
    }
    if (fullBleed) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(dismissDragModifier),
        ) {
            val artHeight = minOf(maxHeight * 0.80f, maxWidth * 1.18f)
            val morph = LocalV710MorphCoordinator.current
            val motionUrl = track.motionPosterUrl?.trim()?.takeIf { it.isNotEmpty() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(artHeight)
                    .align(Alignment.TopCenter)
                    .onGloballyPositioned { coords ->
                        if (morph != null) {
                            val raw = coords.boundsInRoot()
                            val p = morph.progressProvider().coerceIn(0f, 1f)
                            val dy = (1f - p) * morph.rootHeightPx
                            morph.expandedArtRect = raw.translate(0f, -dy)
                            morph.expandedIsFullBleed = true
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            val s = fullBleedScaleState.value * (0.97f + 0.03f * trackArtAlpha.value)
                            scaleX = s
                            scaleY = s
                            alpha = trackArtAlpha.value * (morph?.expandedArtAlpha() ?: 1f)
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = artworkAlphaMask,
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    V710Artwork(
                        artUrl = track.artUrl,
                        artRes = track.artRes,
                        contentDescription = track.title,
                        cornerRadius = 0.dp,
                        shadowElevation = 0.dp,
                        strokeColor = null,
                        decodeSizePx = 768,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (motionUrl != null) {
                        V710MotionArtworkLayer(
                            url = motionUrl,
                            isPlaying = state.isPlaying,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.TopCenter)
                        .background(topStatusScrim),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
            ) {
        // Metadata Row: FadingMarquee Title + Artist + Star + MoreVert
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = V710Dimens.SeekbarPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationY = trackTextSlideY.value
                        alpha = trackTextAlpha.value
                    },
            ) {
                V710FadingMarqueeText(
                    text = track.title,
                    style = V710Typography.PlayerTitle.copy(
                        fontFamily = V710Fonts.InterSemiBold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        letterSpacing = (-0.25).sp,
                    ),
                    color = Color.White,
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .heightIn(min = 24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenArtist,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    V710FadingMarqueeText(
                        text = track.artist,
                        style = V710Typography.PlayerSubtitle.copy(
                            fontFamily = V710Fonts.InterRegular,
                            fontWeight = FontWeight.Normal,
                            fontSize = 17.sp,
                        ),
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        V710Haptics.confirm(view)
                        actions.onToggleFavorite()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (state.isFavorite) R.drawable.v710_ic_navbar_favorite_selected else R.drawable.v710_ic_navbar_favorite),
                    contentDescription = "Favorite",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable {
                        V710Haptics.scrubTick(view)
                        onOpenTrackActions()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.v710_ic_nowplaying_more),
                    contentDescription = "More",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(dismissDragModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = artMargin),
                contentAlignment = Alignment.Center,
            ) {
                val morph = LocalV710MorphCoordinator.current
                val motionUrl = track.motionPosterUrl?.trim()?.takeIf { it.isNotEmpty() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .onGloballyPositioned { coords ->
                            if (morph != null) {
                                val raw = coords.boundsInRoot()
                                val p = morph.progressProvider().coerceIn(0f, 1f)
                                val dy = (1f - p) * morph.rootHeightPx
                                morph.expandedArtRect = raw.translate(0f, -dy)
                                morph.expandedIsFullBleed = false
                            }
                        }
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                            alpha = morph?.expandedArtAlpha() ?: 1f
                        },
                ) {
                    V710Artwork(
                        artUrl = track.artUrl,
                        artRes = track.artRes,
                        contentDescription = track.title,
                        cornerRadius = V710Dimens.RadiusL,
                        shadowElevation = artShadow,
                        strokeColor = Color.White.copy(alpha = 0.10f),
                        decodeSizePx = 768,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (motionUrl != null) {
                        V710MotionArtworkLayer(
                            url = motionUrl,
                            isPlaying = state.isPlaying,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(V710Dimens.RadiusL)),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V710Dimens.SeekbarPaddingHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    V710FadingMarqueeText(
                        text = track.title,
                        style = V710Typography.PlayerTitle,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        style = V710Typography.PlayerSubtitle,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun V710PersistentTransportBlock(
    state: AppleBridgeUiState,
    positionMsProvider: () -> Long,
    actions: AppleBridgeActions,
    onOpenAudioOutput: () -> Unit,
) {
    val view = LocalView.current
    val prevInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val prevPressed by prevInteraction.collectIsPressedAsState()
    val playPressed by playInteraction.collectIsPressedAsState()
    val nextPressed by nextInteraction.collectIsPressedAsState()
    val prevScale by animateFloatAsState(
        targetValue = if (prevPressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 750f),
        label = "p_prev_scale",
    )
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 750f),
        label = "p_play_scale",
    )
    val nextScale by animateFloatAsState(
        targetValue = if (nextPressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 750f),
        label = "p_next_scale",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        V710MinimalScrubberDeferred(
            positionMsProvider = positionMsProvider,
            durationMsProvider = state.durationMsProvider,
            onSeekFraction = actions::onSeekFraction,
            modifier = Modifier.padding(horizontal = V710Dimens.SeekbarPaddingHorizontal),
            centerBadge = run {
                val cleanBadge = when {
                    state.audioBadge.trim().equals("YT Music", ignoreCase = true) ||
                        state.audioBadge.trim().equals("YouTube Music", ignoreCase = true) -> "AAC"
                    else -> state.audioBadge.trim()
                }
                if (cleanBadge.isNotBlank()) {
                    {
                        val badgeInteraction = remember { MutableInteractionSource() }
                        val badgePressed by badgeInteraction.collectIsPressedAsState()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(V710Dimens.RadiusS))
                                .background(Color.White.copy(alpha = if (badgePressed) 0.05f else 0.12f))
                                .clickable(
                                    interactionSource = badgeInteraction,
                                    indication = null,
                                    onClick = onOpenAudioOutput,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.v710_ic_nowplaying_lossless),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = cleanBadge,
                                style = V710Typography.NavLabel,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    null
                }
            },
        )

        Spacer(Modifier.height(58.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onSkipPrevious()
                },
                interactionSource = prevInteraction,
                modifier = Modifier
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = prevScale
                        scaleY = prevScale
                    },
            ) {
                Icon(
                    painter = painterResource(R.drawable.v710_ic_nowplaying_rewind),
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }

            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onPlayPause()
                },
                interactionSource = playInteraction,
                modifier = Modifier
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    },
            ) {
                Icon(
                    painter = painterResource(if (state.isPlaying) R.drawable.v710_ic_nowplaying_pause else R.drawable.v710_ic_nowplaying_play),
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(46.dp),
                )
            }

            IconButton(
                onClick = {
                    V710Haptics.transportClick(view)
                    actions.onSkipNext()
                },
                interactionSource = nextInteraction,
                modifier = Modifier
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = nextScale
                        scaleY = nextScale
                    },
            ) {
                Icon(
                    painter = painterResource(R.drawable.v710_ic_nowplaying_fforward),
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
    }
}

@Composable
private fun V710CompactHeader(
    track: AppleTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusM,
            decodeSizePx = 192,
            modifier = Modifier.size(54.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            V710FadingMarqueeText(
                text = track.title,
                style = V710Typography.BodyLarge.copy(
                    fontFamily = V710Fonts.InterSemiBold,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White,
            )
            V710FadingMarqueeText(
                text = track.artist,
                style = V710Typography.RowSubtitle,
                color = Color.White.copy(alpha = 0.72f),
            )
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable {
                    V710Haptics.confirm(view)
                    onToggleFavorite()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFavorite) AppleVectorIcons.StarFilled else AppleVectorIcons.StarOutline,
                contentDescription = "Favorite",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable {
                    V710Haptics.scrubTick(view)
                    onMore()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppleVectorIcons.MoreVert,
                contentDescription = "More",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun V710LyricsModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    positionMsProvider: () -> Long,
    isTablet: Boolean,
    actions: AppleBridgeActions,
    dismissDragModifier: Modifier,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val lines = track.lyrics
    val listState = rememberLazyListState()
    val hasSynced = remember(lines) { lines.any { it.startMs > 0L } }
    val lineStartTimes = remember(lines) { lines.map { it.startMs } }
    val anchorOffsetPx = remember(density) { with(density) { (-64).dp.roundToPx() } }
    var showSingSlider by remember { mutableStateOf(false) }

    val activeIdx by remember(lineStartTimes, state.isPlaying) {
        derivedStateOf {
            if (lineStartTimes.isEmpty()) -1
            else LyricsClock.resolveActiveLineIndex(lineStartTimes, positionMsProvider(), state.isPlaying)
        }
    }

    var userScrollingUntilMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start || interaction is DragInteraction.Stop) {
                userScrollingUntilMs = System.currentTimeMillis() + 4000L
            }
        }
    }

    // Resume auto-scroll automatically after 4s manual pause OR on next activeIdx change
    LaunchedEffect(activeIdx, userScrollingUntilMs) {
        val now = System.currentTimeMillis()
        if (userScrollingUntilMs > now) {
            delay(userScrollingUntilMs - now)
        }
        if (activeIdx in lines.indices && System.currentTimeMillis() >= userScrollingUntilMs) {
            listState.animateScrollToItem(index = activeIdx, scrollOffset = anchorOffsetPx)
        }
    }

    val activeStyle = if (isTablet) {
        V710Typography.LyricsActiveTablet
    } else {
        V710Typography.LyricsActive.copy(
            fontFamily = V710Fonts.InterBold,
            fontWeight = FontWeight.Bold,
            fontSize = 31.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.35).sp,
        )
    }
    // Wire V710Typography.LyricsInactive weight/tracking while keeping identical fontSize/lineHeight for 0dp calm baseline
    val inactiveStyle = remember(activeStyle) {
        V710Typography.LyricsInactive.copy(
            fontSize = activeStyle.fontSize,
            lineHeight = activeStyle.lineHeight,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenTrackActions,
            modifier = dismissDragModifier,
        )

        Spacer(Modifier.height(34.dp))

        AnimatedVisibility(visible = showSingSlider) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Vocals",
                    style = V710Typography.Timestamp,
                    color = Color.White.copy(alpha = 0.72f),
                )
                Slider(
                    value = state.vocalLevel.coerceIn(0f, 1f),
                    onValueChange = { actions.onSetVocalLevel(it) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (state.isLoadingLyrics) {
            V710AnimatedIntroDots(modifier = Modifier.fillMaxSize())
        } else if (lines.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Lyrics not available for this song.",
                    style = V710Typography.BodyLarge,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
        } else {
            val spacing = if (hasSynced) V710Dimens.LyricsSyncedGap else V710Dimens.LyricsStaticGap
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .v710VerticalFadeMask(
                        topFeather = V710Dimens.LyricsFeatherHeight,
                        bottomFeather = V710Dimens.LyricsFeatherHeight,
                    ),
                contentPadding = PaddingValues(horizontal = V710Dimens.LyricsLinePaddingHoriz, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                itemsIndexed(lines, key = { index, line -> "${index}_${line.startMs}" }) { index, line ->
                    val isActive = index == activeIdx
                    val timedClusters = remember(line.words, line.wordTimings, line.startMs, line.endMs) {
                        LyricsClock.groupIntoWordClustersWithTimings(
                            words = line.words,
                            wordTimings = line.wordTimings,
                            lineStartMs = line.startMs,
                            lineEndMs = line.endMs,
                        )
                    }
                    val textLine = remember(timedClusters) { timedClusters.joinToString(" ") { it.text } }
                    val lineAlpha by animateFloatAsState(
                        targetValue = when {
                            isActive -> 1.0f
                            index < activeIdx -> 0.28f
                            else -> 0.44f
                        },
                        animationSpec = tween(V710Motion.SlideNavMs + V710Motion.ShareLyricsFadeInMs, easing = V710Motion.FastOutSlowInEasing),
                        label = "lyric_alpha_$index",
                    )
                    val lineScale by animateFloatAsState(
                        targetValue = if (isActive) 1.0f else V710Dimens.LyricsLineScaleNormal,
                        animationSpec = tween(V710Motion.SlideNavMs, easing = V710Motion.FastOutSlowInEasing),
                        label = "lyric_scale_$index",
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = lineScale
                                scaleY = lineScale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(V710Dimens.LyricsRippleCornerRadius))
                            .clickable {
                                val dur = state.durationMsProvider().coerceAtLeast(1L)
                                if (hasSynced && dur > 1L) {
                                    userScrollingUntilMs = 0L
                                    V710Haptics.scrubTick(view)
                                    actions.onSeekFraction((line.startMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                            .padding(vertical = 2.dp),
                    ) {
                        if (isActive && hasSynced && timedClusters.isNotEmpty()) {
                            // True word-cluster FlowRow karaoke sweep with exact syllable/word timings!
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                timedClusters.forEach { cluster ->
                                    Text(
                                        text = cluster.text,
                                        style = activeStyle,
                                        color = Color.White,
                                        modifier = Modifier
                                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                            .drawWithContent {
                                                drawContent()
                                                val progress = LyricsClock.computeContinuousWordProgress(
                                                    displayedTimeMs = positionMsProvider().toDouble(),
                                                    cluster = cluster,
                                                )
                                                val featherPx = (size.width * 0.35f).coerceAtLeast(12f)
                                                val edgeX = (size.width + featherPx) * progress
                                                drawRect(
                                                    brush = Brush.horizontalGradient(
                                                        colors = listOf(
                                                            Color.White,
                                                            Color.White.copy(alpha = 0.38f),
                                                        ),
                                                        startX = (edgeX - featherPx).coerceAtLeast(0f),
                                                        endX = edgeX.coerceAtLeast(1f),
                                                    ),
                                                    blendMode = BlendMode.Modulate,
                                                )
                                            },
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = textLine,
                                style = inactiveStyle,
                                color = Color.White,
                                modifier = Modifier.graphicsLayer { alpha = lineAlpha },
                            )
                        }

                        if (!line.romanization.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = line.romanization,
                                style = V710Typography.BodyMedium,
                                color = Color.White.copy(alpha = if (isActive) 0.78f else 0.34f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun V710AnimatedIntroDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "lyrics_intro_dots")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "dots_phase",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(V710Dimens.LyricsIntroDotGap)) {
            repeat(3) { i ->
                Box(
                    modifier = Modifier
                        .size(V710Dimens.LyricsIntroDotSize)
                        .graphicsLayer {
                            val dist = kotlin.math.abs(phase.value - i.toFloat()).coerceAtMost(1.5f)
                            val pulse = (1f - dist / 1.5f).coerceIn(0f, 1f)
                            alpha = 0.32f + 0.68f * pulse
                            val s = 0.85f + 0.25f * pulse
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun V710QueueModeBody(
    track: AppleTrack,
    state: AppleBridgeUiState,
    colors: V710ColorScheme,
    actions: AppleBridgeActions,
    dismissDragModifier: Modifier,
    onOpenTrackActions: () -> Unit,
) {
    val view = LocalView.current
    val lazyListState = rememberLazyListState()
    var showHistory by remember { mutableStateOf(false) }

    // Stable keys: deduplicate only if same track ID appears twice, never embed moving index
    val upcomingWithKeys = remember(state.queue) {
        val seen = mutableMapOf<String, Int>()
        state.queue.map { item ->
            val count = (seen[item.id] ?: 0) + 1
            seen[item.id] = count
            val stableKey = if (count == 1) item.id else "${item.id}#$count"
            stableKey to item
        }
    }

    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (from.index in upcomingWithKeys.indices && to.index in upcomingWithKeys.indices) {
            V710Haptics.scrubTick(view)
            actions.onReorderUpcoming(from.index, to.index)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V710CompactHeader(
            track = track,
            isFavorite = state.isFavorite,
            onToggleFavorite = actions::onToggleFavorite,
            onMore = onOpenTrackActions,
            modifier = dismissDragModifier,
        )

        // Full-width 3-pill Queue Toggle Row matching Apple Music 7.1.0 ([84..366], [398..681], [713..996], 38dp tall, 12dp gap)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = V710Dimens.QueueLinePaddingHoriz,
                    vertical = 10.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V710QueueTogglePill(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                active = state.shuffleEnabled,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onToggleShuffle()
                },
                modifier = Modifier.weight(1f),
            )
            V710QueueTogglePill(
                icon = if (state.repeatMode == AppleRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                active = state.repeatMode != AppleRepeatMode.OFF,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onCycleRepeat()
                },
                modifier = Modifier.weight(1f),
            )
            V710QueueTogglePill(
                icon = Icons.Rounded.AllInclusive,
                contentDescription = "Autoplay",
                active = state.autoplayEnabled,
                onClick = {
                    V710Haptics.scrubTick(view)
                    actions.onToggleAutoplay(!state.autoplayEnabled)
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Queue Section Header matching Apple Music 7.1.0 (1000150049): History + Clear, then Continue Playing
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = V710Dimens.QueueLinePaddingHoriz,
                    end = V710Dimens.QueueHeaderUpNextRightMargin,
                    top = 6.dp,
                    bottom = 8.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "History",
                    style = V710Typography.BodyLarge,
                    color = if (showHistory) Color.White else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.clickable {
                        V710Haptics.scrubTick(view)
                        showHistory = !showHistory
                    },
                )
                Text(
                    text = if (showHistory) "Done" else "Clear",
                    style = V710Typography.RowSubtitle,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.clickable {
                        V710Haptics.scrubTick(view)
                        if (showHistory) showHistory = false else actions.onToggleAutoplay(false)
                    },
                )
            }
            if (!showHistory) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Continue Playing",
                    style = V710Typography.BodyLarge,
                    color = Color.White,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(V710Dimens.UpNextShadowHeight)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.08f), Color.Transparent),
                    ),
                ),
        )

        if (showHistory) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .v710VerticalFadeMask(topFeather = 12.dp, bottomFeather = V710Dimens.QueueBottomGradientHeight),
                contentPadding = PaddingValues(top = 4.dp, bottom = V710Dimens.QueueCurrentTopMargin),
            ) {
                val keyedHistory = run {
                    val seen = HashMap<String, Int>()
                    state.recentlyPlayedTracks.map { t ->
                        val n = (seen[t.id] ?: 0) + 1
                        seen[t.id] = n
                        (if (n == 1) "hist_${t.id}" else "hist_${t.id}_$n") to t
                    }
                }
                items(keyedHistory, key = { it.first }) { (_, item) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(V710Dimens.TrackRowHeight)
                            .clickable {
                                V710Haptics.confirm(view)
                                actions.onSelectTrack(item)
                            }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        V710Artwork(
                            artUrl = item.artUrl,
                            artRes = item.artRes,
                            contentDescription = item.title,
                            cornerRadius = V710Dimens.RadiusS,
                            decodeSizePx = 160,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = V710Typography.RowTitle,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = V710Typography.RowSubtitle,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .v710VerticalFadeMask(topFeather = 12.dp, bottomFeather = V710Dimens.QueueBottomGradientHeight),
                contentPadding = PaddingValues(top = 4.dp, bottom = V710Dimens.QueueCurrentTopMargin),
            ) {
                itemsIndexed(upcomingWithKeys, key = { _, pair -> pair.first }) { _, (stableKey, item) ->
                    ReorderableItem(reorderState, key = stableKey) { isDragging ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(V710Dimens.TrackRowHeight)
                                .background(if (isDragging) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    V710Haptics.confirm(view)
                                    actions.onSelectTrack(item)
                                }
                                .padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            V710Artwork(
                                artUrl = item.artUrl,
                                artRes = item.artRes,
                                contentDescription = item.title,
                                cornerRadius = V710Dimens.RadiusS,
                                decodeSizePx = 160,
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = V710Typography.RowTitle,
                                    color = if (item.id == track.id) colors.nowPlayingHighlight else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = item.artist,
                                    style = V710Typography.RowSubtitle,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Reorder",
                                tint = Color.White.copy(alpha = 0.48f),
                                modifier = Modifier
                                    .size(24.dp)
                                    .draggableHandle(
                                        onDragStarted = { V710Haptics.longPress(view) },
                                        onDragStopped = { V710Haptics.gestureEnd(view) },
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean AirPlay / Cast Audio Output sheet invoked from Now Playing's Cast button.
 */
@Composable
fun V710AudioOutputSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = V710Dimens.RadiusXxl, topEnd = V710Dimens.RadiusXxl))
                .background(colors.secondaryBackground)
                .border(
                    V710Dimens.MaterialStroke,
                    colors.materialStroke,
                    RoundedCornerShape(topStart = V710Dimens.RadiusXxl, topEnd = V710Dimens.RadiusXxl),
                )
                .clickable(enabled = false) {}
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.labelTertiary.copy(alpha = 0.5f)),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Audio Output",
                    style = V710Typography.SectionTitle,
                    color = colors.labelPrimary,
                )
                Text(
                    text = "Done",
                    style = V710Typography.BodyLarge,
                    color = colors.accentRed,
                    modifier = Modifier.clickable(onClick = onDismiss),
                )
            }
            Spacer(Modifier.height(14.dp))

            // Active Output Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                    .background(colors.tertiaryBackground)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accentRed.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isBitPerfectActive) Icons.Rounded.Usb else Icons.Rounded.Speaker,
                        contentDescription = null,
                        tint = colors.accentRed,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.settings.bitPerfectStatusLabel.ifBlank { "This Device" },
                        style = V710Typography.BodyLarge,
                        color = colors.labelPrimary,
                    )
                    Text(
                        text = "${state.audioBadge} • Wi-Fi ${state.settings.wifiAudioQuality}",
                        style = V710Typography.CardSubtitle,
                        color = colors.labelSecondary,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Quick USB Direct Audio toggle + Open Full Audio Settings
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                    .background(colors.tertiaryBackground),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            V710Haptics.scrubTick(view)
                            actions.onToggleUsbDirectAudio(!state.settings.usbDirectAudio)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Usb,
                        contentDescription = null,
                        tint = colors.keyBlue,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "USB Direct Audio",
                        style = V710Typography.BodyMedium,
                        color = colors.labelPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (state.settings.usbDirectAudio) "On" else "Off",
                        style = V710Typography.BodyMedium,
                        color = if (state.settings.usbDirectAudio) colors.accentRed else colors.labelSecondary,
                    )
                }
                HorizontalDivider(thickness = V710Dimens.HairlineDivider, color = colors.separator)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            V710Haptics.scrubTick(view)
                            onDismiss()
                            onOpenSettings()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.accentRed,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Audio Quality & Source Settings",
                        style = V710Typography.BodyMedium,
                        color = colors.labelPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun V710QueueTogglePill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(V710Dimens.QueueTogglePadding),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.Black.copy(alpha = 0.78f) else Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun V710ModeToggleResIcon(
    iconRes: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) Color.White.copy(alpha = 0.86f) else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (active) Color(0xFF0B3B4E) else Color.White.copy(alpha = 0.70f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/**
 * Pause-aware, headless-safe animated album artwork layer for Apple Music editorialVideo streams.
 * Renders via Media3 ExoPlayer + TextureView (player_view_texture) with silent looping, crossfading
 * over static V710Artwork once the first frame renders, and pausing whenever music pauses.
 */
@OptIn(UnstableApi::class)
@Composable
private fun V710MotionArtworkLayer(
    url: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current || Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
        return
    }
    val context = LocalContext.current
    var videoReady by remember(url) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (videoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = V710Motion.FastOutSlowInEasing),
        label = "v710_motion_artwork_alpha",
    )

    val exoPlayer = remember(url) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(1920, 1080))
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = isPlaying
                setMediaItem(MediaItem.fromUri(url))
                addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        videoReady = true
                    }
                })
                prepare()
            }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        exoPlayer.playWhenReady = isPlaying
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            runCatching { exoPlayer.release() }
        }
    }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                visibility = android.view.View.VISIBLE
                alpha = 0f
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) {
                view.player = exoPlayer
            }
            if (view.visibility != android.view.View.VISIBLE) {
                view.visibility = android.view.View.VISIBLE
            }
            view.alpha = videoAlpha
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
    )
}
