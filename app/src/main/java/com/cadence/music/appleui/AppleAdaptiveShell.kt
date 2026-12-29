package com.cadence.music.appleui

import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.applebridge.AppleCollectionSummary

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.filled.Backward
import com.slapps.cupertino.icons.filled.Forward
import com.slapps.cupertino.icons.filled.Pause
import com.slapps.cupertino.icons.filled.Play
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root adaptive Apple Music Compose shell:
 * - Compact Phone (< 600dp):
 *   - Per-tab BrowseRoute backstack (TabRoot -> AlbumDetail / ArtistDetail) with spring(1.0f, 0.35s) push/pop
 *     and 1:1 left-edge swipe-back
 *   - Browse tree and bottom chrome remain permanently composed so scroll state & mini bounds never drop
 *   - GPU-only receding browse scale + rounded corners, dim scrim, and draw/pointer-phase touch gate
 *   - Anchored shared-geometry Now Playing overlay with pixel-space momentum projection
 * - Foldable Duo / iPad / Mac: existing responsive shell preserved cleanly
 */
@Composable
fun AppleMusicFluidRoot(
    bridgeState: AppleBridgeUiState? = null,
    bridgeActions: AppleBridgeActions? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // Ensure dark-surface system bar icons remain light even when device uses Android Light Mode (F-04)
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    val fallbackTracks = remember { AppleCatalog.tracks }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    val tracks = bridgeState?.tracks?.takeIf { it.isNotEmpty() } ?: fallbackTracks
    val currentTrack = bridgeState?.currentTrack ?: tracks[currentIndex.coerceIn(0, tracks.lastIndex)]
    var showAudioOutputSheet by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showHoldPlaySheet by rememberSaveable { mutableStateOf(false) }

    var selectedTab by rememberSaveable { mutableStateOf(AppleNavTab.Home) }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }

    // Per-tab navigation backstack (TabRoot -> AlbumDetail / ArtistDetail)
    val tabStacks = remember {
        mutableStateMapOf<AppleNavTab, List<BrowseRoute>>().apply {
            AppleNavTab.entries.forEach { put(it, listOf(BrowseRoute.TabRoot)) }
        }
    }
    val activeStack = tabStacks[selectedTab] ?: listOf(BrowseRoute.TabRoot)
    val activeRoute = activeStack.lastOrNull() ?: BrowseRoute.TabRoot

    val scrollCollapseHolder = remember { ScrollCollapseHolder() }
    var isBottomBarCollapsed by remember { mutableStateOf(false) }
    fun resetScrollCollapse() {
        scrollCollapseHolder.state = ScrollCollapseState(isCollapsed = false, accumulatedPx = 0f)
        if (isBottomBarCollapsed) isBottomBarCollapsed = false
    }
    var localIsPlaying by rememberSaveable { mutableStateOf(true) }
    var localProgressFraction by rememberSaveable { mutableFloatStateOf(0.04f) }
    var volumeFraction by rememberSaveable { mutableFloatStateOf(0.68f) }
    var playerMode by rememberSaveable { mutableStateOf(PlayerMode.ARTWORK) }
    var localIsFavorite by rememberSaveable { mutableStateOf(false) }
    var localShuffleEnabled by rememberSaveable { mutableStateOf(false) }
    var localRepeatMode by rememberSaveable { mutableStateOf(AppleRepeatMode.OFF) }

    val isPlaying = bridgeState?.isPlaying ?: localIsPlaying
    val progressFraction = bridgeState?.progressFraction ?: localProgressFraction
    val isFavorite = bridgeState?.isFavorite ?: localIsFavorite
    val shuffleEnabled = bridgeState?.shuffleEnabled ?: localShuffleEnabled
    val repeatMode = bridgeState?.repeatMode ?: localRepeatMode
    var localAutoplayEnabled by rememberSaveable { mutableStateOf(true) }
    var localVocalLevel by rememberSaveable { mutableFloatStateOf(1.0f) }
    val autoplayEnabled = bridgeState?.autoplayEnabled ?: localAutoplayEnabled
    val vocalLevel = bridgeState?.vocalLevel ?: localVocalLevel

    var animatorDurationScale by remember {
        mutableFloatStateOf(
            try {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            } catch (_: Throwable) {
                1f
            }
        )
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                animatorDurationScale = try {
                    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
                } catch (_: Throwable) {
                    1f
                }
            }
        }
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    val reduceMotion = remember(animatorDurationScale) {
        AppleMotion.isReduceMotionEnabled(animatorDurationScale)
    }
    val initialBgMotion = remember(animatorDurationScale) {
        AppleMotion.defaultBackgroundMotionEnabled(Build.VERSION.SDK_INT, animatorDurationScale)
    }
    var backgroundMotionEnabled by rememberSaveable { mutableStateOf(initialBgMotion) }
    var fullBleedPosterOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val fullBleedActive = fullBleedPosterOverride ?: (currentTrack.posterRes != null || (!currentTrack.motionPosterUrl.isNullOrBlank() && currentTrack.motionIsTall))

    // Anchored shared-geometry bounds reported by AppleMorphingBottomChrome (always unscaled root coords)
    var miniPillRect by remember { mutableStateOf(Rect.Zero) }
    var miniArtRect by remember { mutableStateOf(Rect.Zero) }

    val expansion = remember { Animatable(0f) }
    val collapseThresholdPx = with(density) { AppleRuler.ScrollCollapseThreshold.toPx() }
    val expandThresholdPx = with(density) { AppleRuler.ScrollExpandThreshold.toPx() }

    val queue = bridgeState?.queue ?: remember(currentIndex, tracks) {
        tracks.filterIndexed { idx, _ -> idx != currentIndex }
    }

    // Smooth UI-only playback clock only when running standalone without live backend
    LaunchedEffect(bridgeState == null, localIsPlaying, currentTrack.id) {
        if (bridgeState != null) return@LaunchedEffect
        while (localIsPlaying) {
            delay(50L)
            val step = 0.05f / currentTrack.durationSec.coerceAtLeast(1)
            val next = localProgressFraction + step
            if (next >= 1f) {
                currentIndex = (currentIndex + 1) % tracks.size
                localProgressFraction = 0f
            } else {
                localProgressFraction = next
            }
        }
    }

    fun pushRoute(route: BrowseRoute) {
        isSearchActive = false
        val current = tabStacks[selectedTab] ?: listOf(BrowseRoute.TabRoot)
        if (current.lastOrNull() != route) {
            tabStacks[selectedTab] = current + route
        }
        resetScrollCollapse()
    }

    fun popRoute() {
        val current = tabStacks[selectedTab] ?: listOf(BrowseRoute.TabRoot)
        if (current.size > 1) {
            tabStacks[selectedTab] = current.dropLast(1)
            resetScrollCollapse()
            if (current.size <= 2) {
                bridgeActions?.onCloseCollection()
            }
        }
    }

    fun openAlbumRoute(trackId: String) {
        val t = tracks.firstOrNull { it.id == trackId }
            ?: bridgeState?.searchResults?.firstOrNull { it.id == trackId }
            ?: bridgeState?.libraryTracks?.firstOrNull { it.id == trackId }
        if (t != null) {
            bridgeActions?.onOpenAlbumByTrack(t)
        }
        pushRoute(BrowseRoute.AlbumDetail(trackId))
    }

    fun openArtistRoute(artistName: String) {
        val t = tracks.firstOrNull { it.primaryArtist.equals(artistName, ignoreCase = true) }
            ?: bridgeState?.searchResults?.firstOrNull { it.primaryArtist.equals(artistName, ignoreCase = true) }
            ?: currentTrack.takeIf { it.primaryArtist.equals(artistName, ignoreCase = true) }
        if (t != null) {
            bridgeActions?.onOpenArtistByTrack(t)
        }
        pushRoute(BrowseRoute.ArtistDetail(artistName))
    }

    fun openCollectionRoute(col: AppleCollectionSummary) {
        bridgeActions?.onOpenCollection(col.browseId, col.isApplePlaylist)
        pushRoute(
            BrowseRoute.CollectionDetail(
                browseId = col.browseId,
                fallbackTitle = col.title,
                fallbackSubtitle = col.subtitle,
                fallbackArtUrl = col.artUrl,
                isArtist = col.type.equals("ARTIST", ignoreCase = true),
                isApplePlaylist = col.isApplePlaylist,
            )
        )
    }

    fun openGenreHubRoute(genreName: String) {
        val tile = AppleSearchCategories.firstOrNull { it.label.equals(genreName, ignoreCase = true) }
        val startArgb = tile?.startColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL) ?: 0xFFA276FFL
        val endArgb = tile?.endColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL) ?: 0xFF5E35B8L
        pushRoute(BrowseRoute.GenreHub(genreName = genreName, startColorArgb = startArgb, endColorArgb = endArgb))
    }

    fun selectTrack(track: AppleTrack, openPlayer: Boolean) {
        if (bridgeActions != null) {
            bridgeActions.onSelectTrack(track)
            fullBleedPosterOverride = null
        } else {
            val idx = tracks.indexOfFirst { it.id == track.id }
            if (idx >= 0) {
                currentIndex = idx
                localProgressFraction = 0.02f
                localIsPlaying = true
                fullBleedPosterOverride = null
            }
        }
        if (openPlayer) {
            scope.launch {
                expansion.animateTo(1f, AppleMotion.springSpec(1.0f, 0.44f))
            }
        }
    }

    fun togglePlay() {
        if (bridgeActions != null) bridgeActions.onPlayPause() else localIsPlaying = !localIsPlaying
    }

    fun seekTo(fraction: Float) {
        if (bridgeActions != null) bridgeActions.onSeekFraction(fraction) else localProgressFraction = fraction
    }

    fun toggleFav() {
        if (bridgeActions != null) bridgeActions.onToggleFavorite() else localIsFavorite = !localIsFavorite
    }

    fun toggleShuf() {
        if (bridgeActions != null) bridgeActions.onToggleShuffle() else localShuffleEnabled = !localShuffleEnabled
    }

    fun cycleRep() {
        if (bridgeActions != null) {
            bridgeActions.onCycleRepeat()
        } else {
            localRepeatMode = when (localRepeatMode) {
                AppleRepeatMode.OFF -> AppleRepeatMode.ALL
                AppleRepeatMode.ALL -> AppleRepeatMode.ONE
                AppleRepeatMode.ONE -> AppleRepeatMode.OFF
            }
        }
    }

    fun skipNext() {
        if (bridgeActions != null) {
            bridgeActions.onSkipNext()
        } else {
            currentIndex = (currentIndex + 1) % tracks.size
            localProgressFraction = 0.02f
        }
        fullBleedPosterOverride = null
    }

    fun skipPrev() {
        if (bridgeActions != null) {
            bridgeActions.onSkipPrevious()
        } else {
            currentIndex = if (currentIndex == 0) tracks.lastIndex else currentIndex - 1
            localProgressFraction = 0.02f
        }
        fullBleedPosterOverride = null
    }

    fun handleScrollCollapse(deltaDownPx: Float, isAtTop: Boolean) {
        val next = AppleMotion.accumulateScrollCollapse(
            state = scrollCollapseHolder.state,
            deltaDownPx = deltaDownPx,
            isAtTop = isAtTop,
            collapseThresholdPx = collapseThresholdPx,
            expandThresholdPx = expandThresholdPx
        )
        scrollCollapseHolder.state = next
        if (isBottomBarCollapsed != next.isCollapsed) {
            isBottomBarCollapsed = next.isCollapsed
        }
    }

    fun openArtistFromNowPlaying(artistName: String) {
        scope.launch {
            expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
        }
        openArtistRoute(artistName)
    }

    // System back button: collapse Now Playing (including in-flight open) -> pop detail -> close Search
    val shouldHandleBack by remember(activeStack.size, isSearchActive) {
        derivedStateOf {
            AppleMotion.shouldInterceptBack(
                expansionValue = expansion.value,
                expansionTarget = expansion.targetValue,
                stackDepth = activeStack.size,
                isSearchActive = isSearchActive
            )
        }
    }
    BackHandler(enabled = shouldHandleBack) {
        when {
            expansion.value > 0.05f || expansion.targetValue > 0.5f -> {
                scope.launch {
                    expansion.animateTo(0f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
                }
            }
            activeStack.size > 1 -> popRoute()
            isSearchActive -> isSearchActive = false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
    ) {
        val layoutClass = when {
            maxWidth < 600.dp -> LayoutClass.COMPACT_PHONE
            maxHeight < 500.dp -> LayoutClass.COMPACT_LANDSCAPE
            maxWidth < 840.dp -> LayoutClass.FOLDABLE_DUO
            maxWidth < 1200.dp -> LayoutClass.TABLET_IPAD
            else -> LayoutClass.DESKTOP_MAC
        }
        val fullWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        when (layoutClass) {
            LayoutClass.COMPACT_PHONE -> {
                // Only mount the pointer blocker when the Now Playing sheet is actually open/dragging
                // so BrowseRouteHost and AppleMorphingBottomChrome receive 100% of touches when closed.
                val isSheetBlocking by remember(expansion) {
                    derivedStateOf {
                        val isClosingPassthrough = expansion.targetValue == 0f && expansion.value < 0.25f
                        expansion.value > 0.05f && !isClosingPassthrough
                    }
                }
                val isSheetFullyOpen by remember(expansion) {
                    derivedStateOf { expansion.value > 0.95f }
                }
                val isBottomChromeBlurEnabled = HazeDefaults.blurEnabled()
                val bottomChromeHazeState = rememberHazeState(
                    blurEnabled = !isSheetFullyOpen && isBottomChromeBlurEnabled
                )
                // Keep BrowseRouteHost and AppleMorphingBottomChrome permanently composed:
                // - Preserves LazyListState scroll positions across Now Playing open/close
                // - Eliminates first-frame drag-down inflation jank
                // - Keeps miniPillRect / miniArtRect continuously measured in unscaled root coordinates
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isSheetFullyOpen) {
                                Modifier.semantics { hideFromAccessibility() }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    // Layer 1: Receding Browse surface (GPU-only layer reads; zero Composition-phase reads)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isBottomChromeBlurEnabled) {
                                    Modifier.hazeSource(state = bottomChromeHazeState)
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                // Apple Music Android (1000146810.mp4): Home stays flat behind the rising sheet
                                // with zero receding-card shrink or corner-clip bounce.
                                scaleX = 1f
                                scaleY = 1f
                            }
                    ) {
                        BrowseRouteHost(
                            routeStack = activeStack,
                            selectedTab = selectedTab,
                            isSearchActive = isSearchActive,
                            reduceMotion = reduceMotion,
                            tracks = tracks,
                            currentTrack = currentTrack,
                            isPlaying = isPlaying,
                            isBrowseVisible = !isSheetFullyOpen,
                            backgroundMotionEnabled = backgroundMotionEnabled,
                            fullWidthPx = fullWidthPx,
                            onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                            onSelectTrack = ::selectTrack,
                            onOpenAlbum = ::openAlbumRoute,
                            onOpenArtist = ::openArtistRoute,
                            onOpenCollection = ::openCollectionRoute,
                            onOpenGenreHub = ::openGenreHubRoute,
                            onPopRoute = ::popRoute,
                            onScrollCollapseSignal = ::handleScrollCollapse,
                            bottomContentPadding = AppleRuler.BrowseBottomPadding,
                            bridgeState = bridgeState,
                            bridgeActions = bridgeActions,
                            onOpenSettings = { if (bridgeActions != null) showSettingsSheet = true },
                            onDismissSearch = { isSearchActive = false }
                        )
                    }

                    // Layer 2: Unscaled root-coordinate bottom chrome so boundsInRoot() is never skewed by receding scale
                    AppleMorphingBottomChrome(
                        selectedTab = selectedTab,
                        isSearchActive = isSearchActive,
                        onSelectTab = { tab ->
                            if (selectedTab == tab && !isSearchActive && activeStack.size > 1) {
                                // Tapping the active tab pops back to its root (native iOS behavior)
                                tabStacks[tab] = listOf(BrowseRoute.TabRoot)
                            }
                            isSearchActive = false
                            selectedTab = tab
                            resetScrollCollapse()
                        },
                        onSearchClick = {
                            isSearchActive = !isSearchActive
                            resetScrollCollapse()
                        },
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        expansionProvider = { expansion.value },
                        reduceMotion = reduceMotion,
                        onTogglePlay = ::togglePlay,
                        onSkipNext = ::skipNext,
                        onSkipPrev = ::skipPrev,
                        onExpandPlayer = {
                            scope.launch {
                                expansion.animateTo(1f, if (reduceMotion) snap() else AppleSheetMotion.sheetSpring())
                            }
                        },
                        onMiniPlayerDragStart = {
                            scope.launch { expansion.stop() }
                        },
                        onMiniPlayerDragDelta = { dragY ->
                            scope.launch {
                                val next = AppleMotion.applySheetOvershootRubberband(
                                    expansion.value - dragY / fullHeightPx
                                )
                                expansion.snapTo(next)
                            }
                        },
                        onMiniPlayerDragEnd = { velY ->
                            val target = AppleMotion.resolveSnapTargetPx(
                                currentProgress = expansion.value,
                                velocityPxPerSec = velY,
                                fullTravelPx = fullHeightPx
                            )
                            val damping = if (target == 0f) {
                                AppleSheetMotion.collapseDampingFor(expansion.value, velY)
                            } else {
                                androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                            }
                            scope.launch {
                                expansion.animateTo(
                                    targetValue = target,
                                    animationSpec = AppleSheetMotion.sheetSpring(dampingRatio = damping),
                                    initialVelocity = -velY / fullHeightPx
                                )
                            }
                        },
                        onMiniPillBoundsChanged = { miniPillRect = it },
                        onMiniArtBoundsChanged = { miniArtRect = it },
                        isCollapsed = isBottomBarCollapsed,
                        onRestoreTabs = {
                            resetScrollCollapse()
                        },
                        hazeState = if (isBottomChromeBlurEnabled) bottomChromeHazeState else null,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    // Layer 3: Receding browse dim scrim (0% -> 40% black, GPU-only zero recomposition)
                    if (!reduceMotion) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = expansion.value.coerceIn(0f, 1f)
                                    alpha = AppleSheetMotion.STORK_ALPHA_DIM * p
                                }
                                .background(Color.Black)
                        )
                    }

                    // Layer 3b: Pointer-phase touch gate — ONLY mounted while sheet is open/dragging
                    // (An always-mounted sibling Box with pointerInput blocks Compose hit-testing to
                    // Layer 1/2 even when events are not consumed.)
                    if (isSheetBlocking) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                        )
                    }
                }

                // Layer 4: Shared-geometry Now Playing overlay
                AppleNowPlayingOverlay(
                    expansion = expansion,
                    reduceMotion = reduceMotion,
                    miniPillRect = miniPillRect,
                    miniArtRect = miniArtRect,
                    track = currentTrack,
                    queue = queue,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    positionMsProvider = bridgeState?.positionMsProvider,
                    durationMsProvider = bridgeState?.durationMsProvider,
                    isLyricsLoadingProvider = { bridgeState?.isLoadingLyrics ?: false },
                    mode = playerMode,
                    isFavorite = isFavorite,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    vocalLevel = vocalLevel,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    fullBleedPosterEnabled = fullBleedActive,
                    onTogglePlay = ::togglePlay,
                    onHoldPlay = { if (bridgeActions != null) showHoldPlaySheet = true },
                    onSkipPrev = ::skipPrev,
                    onSkipNext = ::skipNext,
                    onSeekFraction = ::seekTo,
                    onModeChange = { playerMode = it },
                    onToggleFavorite = ::toggleFav,
                    onToggleShuffle = ::toggleShuf,
                    onCycleRepeat = ::cycleRep,
                    onToggleAutoplay = {
                        val next = !autoplayEnabled
                        localAutoplayEnabled = next
                        bridgeActions?.onToggleAutoplay(next)
                    },
                    onVocalLevelChange = {
                        localVocalLevel = it
                        bridgeActions?.onSetVocalLevel(it)
                    },
                    onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                    onToggleFullBleedPoster = { fullBleedPosterOverride = it },
                    onSelectTrack = { selectTrack(it, false) },
                    onOpenArtist = ::openArtistFromNowPlaying,
                    onOpenSources = { if (bridgeActions != null) showAudioOutputSheet = true },
                    onOpenSettings = { if (bridgeActions != null) showSettingsSheet = true },
                    onMoveUpcomingItem = { from, to -> bridgeActions?.onReorderUpcoming(from, to) }
                )
            }

            LayoutClass.COMPACT_LANDSCAPE, LayoutClass.FOLDABLE_DUO, LayoutClass.TABLET_IPAD, LayoutClass.DESKTOP_MAC -> {
                val isCompactRail = layoutClass == LayoutClass.COMPACT_LANDSCAPE || layoutClass == LayoutClass.FOLDABLE_DUO
                val isPhoneLandscape = layoutClass == LayoutClass.COMPACT_LANDSCAPE
                val sidebarWidth = when (layoutClass) {
                    LayoutClass.COMPACT_LANDSCAPE -> 68.dp
                    LayoutClass.FOLDABLE_DUO -> 84.dp
                    LayoutClass.TABLET_IPAD -> 216.dp
                    else -> 240.dp
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Apple Sidebar / Rail
                    Column(
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .background(ApplePalette.DarkSurface)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                            .padding(horizontal = if (isPhoneLandscape) 8.dp else 12.dp, vertical = if (isPhoneLandscape) 8.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isPhoneLandscape) 4.dp else 6.dp)
                    ) {
                        if (!isCompactRail) {
                            Text(
                                text = "Music",
                                color = ApplePalette.VibrancyPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        AppleNavTab.entries.forEach { tab ->
                            val selected = !isSearchActive && selectedTab == tab
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ApplePalette.SolidPillActiveCapsule else Color.Transparent)
                                    .clickable {
                                        isSearchActive = false
                                        selectedTab = tab
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = if (isCompactRail) Arrangement.Center else Arrangement.Start
                            ) {
                                Icon(
                                    imageVector = tabIcon(tab),
                                    contentDescription = tab.label,
                                    tint = if (selected) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (!isCompactRail) {
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = tab.label,
                                        color = if (selected) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSearchActive) ApplePalette.SolidPillActiveCapsule else Color.Transparent)
                                .clickable { isSearchActive = !isSearchActive }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (isCompactRail) Arrangement.Center else Arrangement.Start
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.SearchTab,
                                contentDescription = "Search",
                                tint = if (isSearchActive) ApplePalette.BrandRedOnPill else ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                            if (!isCompactRail) {
                                Spacer(Modifier.width(12.dp))
                                Text("Search", color = ApplePalette.VibrancyPrimary, fontSize = 15.sp)
                            }
                        }
                    }

                    // Main Browse + Mac Top Bar / Docked Mini-Player
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (layoutClass == LayoutClass.DESKTOP_MAC) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ApplePalette.SolidPillDark)
                                    .statusBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(CupertinoIcons.Filled.Backward, "Prev", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(22.dp).clickable { skipPrev() })
                                    Icon(if (isPlaying) CupertinoIcons.Filled.Pause else CupertinoIcons.Filled.Play, "Play", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(28.dp).clickable { togglePlay() })
                                    Icon(CupertinoIcons.Filled.Forward, "Next", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(22.dp).clickable { skipNext() })
                                }
                                Row(
                                    modifier = Modifier
                                        .width(340.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ApplePalette.SolidPillElevated)
                                        .border(0.75.dp, ApplePalette.SolidPillBorder, RoundedCornerShape(10.dp))
                                        .padding(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EditorialArtwork(currentTrack, 6.dp, Modifier.size(36.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(currentTrack.title, color = ApplePalette.VibrancyPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(currentTrack.artist, color = ApplePalette.VibrancySecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                LiquidPillSlider(
                                    value = volumeFraction,
                                    onValueChange = { volumeFraction = it },
                                    idleHeight = 5.dp,
                                    activeHeight = 8.dp,
                                    reduceMotion = reduceMotion,
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }

                        val isLargeSheetFullyOpen by remember(expansion) {
                            derivedStateOf { expansion.value > 0.95f }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            BrowseRouteHost(
                                routeStack = activeStack,
                                selectedTab = selectedTab,
                                isSearchActive = isSearchActive,
                                reduceMotion = reduceMotion,
                                tracks = tracks,
                                currentTrack = currentTrack,
                                isPlaying = isPlaying,
                                isBrowseVisible = !isLargeSheetFullyOpen,
                                backgroundMotionEnabled = backgroundMotionEnabled,
                                fullWidthPx = fullWidthPx,
                                onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                                onSelectTrack = ::selectTrack,
                                onOpenAlbum = ::openAlbumRoute,
                                onOpenArtist = ::openArtistRoute,
                                onOpenCollection = ::openCollectionRoute,
                                onOpenGenreHub = ::openGenreHubRoute,
                                onPopRoute = ::popRoute,
                                onScrollCollapseSignal = { _, _ -> },
                                bottomContentPadding = if (isPhoneLandscape) 68.dp else 96.dp,
                                bridgeState = bridgeState,
                                bridgeActions = bridgeActions,
                                onOpenSettings = { if (bridgeActions != null) showSettingsSheet = true },
                                onDismissSearch = { isSearchActive = false }
                            )
                            if (layoutClass != LayoutClass.DESKTOP_MAC) {
                                val pillModifier = if (isPhoneLandscape) {
                                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 8.dp).widthIn(min = 240.dp, max = 360.dp).height(48.dp)
                                } else {
                                    Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth(0.76f).height(58.dp)
                                }
                                Row(
                                    modifier = pillModifier
                                        .clip(CircleShape)
                                        .background(ApplePalette.SolidPillElevated)
                                        .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                                        .clickable { scope.launch { expansion.animateTo(1f, AppleMotion.springSpec(1.0f, 0.44f)) } }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EditorialArtwork(currentTrack, 8.dp, Modifier.size(if (isPhoneLandscape) 34.dp else 40.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(currentTrack.title, color = ApplePalette.VibrancyPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(currentTrack.artist, color = ApplePalette.VibrancySecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(
                                        imageVector = if (isPlaying) CupertinoIcons.Filled.Pause else CupertinoIcons.Filled.Play,
                                        contentDescription = "Play",
                                        tint = ApplePalette.VibrancyPrimary,
                                        modifier = Modifier.size(26.dp).clickable { togglePlay() }
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Icon(
                                        imageVector = CupertinoIcons.Filled.Forward,
                                        contentDescription = "Next",
                                        tint = ApplePalette.VibrancyPrimary,
                                        modifier = Modifier.size(24.dp).clickable { skipNext() }
                                    )
                                }
                            }
                        }
                    }

                    // Persistent right Lyrics/Queue inspector on Mac Desktop
                    if (layoutClass == LayoutClass.DESKTOP_MAC) {
                        Box(
                            modifier = Modifier
                                .width(340.dp)
                                .fillMaxHeight()
                        ) {
                            PreBlurredTrackBackdrop(
                                track = currentTrack,
                                backgroundMotionEnabled = backgroundMotionEnabled
                            )
                            AppleLyricsBody(
                                track = currentTrack,
                                currentTimeSec = progressFraction * currentTrack.durationSec,
                                currentTimeMs = bridgeState?.positionMsProvider?.invoke(),
                                isLyricsLoading = bridgeState?.isLoadingLyrics ?: false,
                                vocalLevel = vocalLevel,
                                onVocalLevelChange = {
                                    localVocalLevel = it
                                    bridgeActions?.onSetVocalLevel(it)
                                },
                                onSeekToSec = { sec ->
                                    seekTo((sec.toFloat() / currentTrack.durationSec).coerceIn(0f, 1f))
                                },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }
                    }
                }

                // Full-screen Now Playing overlay also available on Duo / iPad
                AppleNowPlayingOverlay(
                    expansion = expansion,
                    reduceMotion = reduceMotion,
                    miniPillRect = miniPillRect,
                    miniArtRect = miniArtRect,
                    track = currentTrack,
                    queue = queue,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    positionMsProvider = bridgeState?.positionMsProvider,
                    durationMsProvider = bridgeState?.durationMsProvider,
                    isLyricsLoadingProvider = { bridgeState?.isLoadingLyrics ?: false },
                    mode = playerMode,
                    isFavorite = isFavorite,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    vocalLevel = vocalLevel,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    fullBleedPosterEnabled = fullBleedActive,
                    onTogglePlay = ::togglePlay,
                    onHoldPlay = { if (bridgeActions != null) showHoldPlaySheet = true },
                    onSkipPrev = ::skipPrev,
                    onSkipNext = ::skipNext,
                    onSeekFraction = ::seekTo,
                    onModeChange = { playerMode = it },
                    onToggleFavorite = ::toggleFav,
                    onToggleShuffle = ::toggleShuf,
                    onCycleRepeat = ::cycleRep,
                    onToggleAutoplay = {
                        val next = !autoplayEnabled
                        localAutoplayEnabled = next
                        bridgeActions?.onToggleAutoplay(next)
                    },
                    onVocalLevelChange = {
                        localVocalLevel = it
                        bridgeActions?.onSetVocalLevel(it)
                    },
                    onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                    onToggleFullBleedPoster = { fullBleedPosterOverride = it },
                    onSelectTrack = { selectTrack(it, false) },
                    onOpenArtist = ::openArtistFromNowPlaying,
                    onOpenSources = { if (bridgeActions != null) showAudioOutputSheet = true },
                    onOpenSettings = { if (bridgeActions != null) showSettingsSheet = true },
                    onMoveUpcomingItem = { from, to -> bridgeActions?.onReorderUpcoming(from, to) }
                )
            }
        }

        if (showAudioOutputSheet && bridgeState != null && bridgeActions != null) {
            AppleAudioOutputSheet(
                settings = bridgeState.settings,
                actions = bridgeActions,
                audioBadge = bridgeState.audioBadge,
                onOpenSettings = { showSettingsSheet = true },
                onDismiss = { showAudioOutputSheet = false },
            )
        }
        AnimatedVisibility(
            visible = showSettingsSheet && bridgeState != null && bridgeActions != null,
            enter = if (reduceMotion) fadeIn(tween(1)) else slideInHorizontally(tween(260)) { it } + fadeIn(tween(180)),
            exit = if (reduceMotion) fadeOut(tween(1)) else slideOutHorizontally(tween(240)) { it } + fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (bridgeState != null && bridgeActions != null) {
                AppleSettingsScreen(
                    settings = bridgeState.settings,
                    healthRows = bridgeState.sourceHealthRows,
                    actions = bridgeActions,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                    reduceMotion = reduceMotion,
                    onDismiss = { showSettingsSheet = false },
                )
            }
        }
        if (showHoldPlaySheet && bridgeState != null && bridgeActions != null) {
            AppleHoldPlayAudioSheet(
                settings = bridgeState.settings,
                actions = bridgeActions,
                onDismiss = { showHoldPlaySheet = false },
            )
        }
        val activeToast = bridgeState?.toastMessage
        AnimatedVisibility(
            visible = !activeToast.isNullOrBlank(),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 24.dp, end = 24.dp)
        ) {
            if (!activeToast.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ApplePalette.SolidPillElevated)
                        .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = activeToast,
                        color = ApplePalette.VibrancyPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Per-tab route host with Apple-style spring(1.0f, 0.35s) horizontal push/pop transitions
 * and 1:1 interactive left-edge swipe-back gesture when on a detail route.
 */
private data class BrowseTransitionKey(
    val tab: AppleNavTab,
    val isSearchActive: Boolean,
    val depth: Int,
    val route: BrowseRoute
)

@Composable
private fun BrowseRouteHost(
    routeStack: List<BrowseRoute>,
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    reduceMotion: Boolean = false,
    tracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    isBrowseVisible: Boolean = true,
    backgroundMotionEnabled: Boolean,
    fullWidthPx: Float,
    onToggleBackgroundMotion: (Boolean) -> Unit,
    onSelectTrack: (AppleTrack, Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenCollection: (AppleCollectionSummary) -> Unit = {},
    onOpenGenreHub: (String) -> Unit = {},
    onPopRoute: () -> Unit,
    onScrollCollapseSignal: (Float, Boolean) -> Unit,
    bottomContentPadding: Dp,
    bridgeState: AppleBridgeUiState? = null,
    bridgeActions: AppleBridgeActions? = null,
    onOpenSettings: () -> Unit = {},
    onDismissSearch: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val edgeWidthPx = with(density) { 28.dp.toPx() }
    val swipeOffsetX = remember { Animatable(0f) }
    var poppedBySwipe by remember { mutableStateOf(false) }
    val activeRoute = routeStack.lastOrNull() ?: BrowseRoute.TabRoot
    val previousRoute = if (routeStack.size > 1) routeStack[routeStack.size - 2] else null
    val canSwipeBack = !isSearchActive && routeStack.size > 1
    val isSwipingBack by remember(canSwipeBack, previousRoute) {
        derivedStateOf { canSwipeBack && previousRoute != null && swipeOffsetX.value > 0.5f }
    }

    // Reset lingering swipe offset & swipe-pop flag when navigation settles
    LaunchedEffect(routeStack.size, activeRoute, selectedTab, isSearchActive) {
        swipeOffsetX.snapTo(0f)
        poppedBySwipe = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Underlying route revealed during interactive left-edge swipe-back (zero Composition-phase reads)
        if (isSwipingBack && previousRoute != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val revealFraction = (swipeOffsetX.value / fullWidthPx).coerceIn(0f, 1f)
                        translationX = -fullWidthPx * 0.28f * (1f - revealFraction)
                    }
            ) {
                RenderRoute(
                    route = previousRoute,
                    selectedTab = selectedTab,
                    isSearchActive = false,
                    tracks = tracks,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    isBrowseVisible = false,
                    reduceMotion = reduceMotion,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    onToggleBackgroundMotion = onToggleBackgroundMotion,
                    onSelectTrack = onSelectTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenCollection = onOpenCollection,
                    onOpenGenreHub = onOpenGenreHub,
                    onPopRoute = onPopRoute,
                    onScrollCollapseSignal = { _, _ -> },
                    bottomContentPadding = bottomContentPadding,
                    bridgeState = bridgeState,
                    bridgeActions = bridgeActions,
                    onOpenSettings = onOpenSettings,
                    onDismissSearch = onDismissSearch
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val revealFraction = (swipeOffsetX.value / fullWidthPx).coerceIn(0f, 1f)
                            drawRect(
                                color = ApplePalette.PushBackDim,
                                alpha = 0.5f * (1f - revealFraction)
                            )
                        }
                )
            }
        }

        // Foreground active route with spring(1.0f, 0.35s) horizontal push/pop transition
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = swipeOffsetX.value
                }
        ) {
            AnimatedContent(
                targetState = BrowseTransitionKey(
                    tab = selectedTab,
                    isSearchActive = isSearchActive,
                    depth = routeStack.size,
                    route = if (isSearchActive) BrowseRoute.TabRoot else activeRoute
                ),
                transitionSpec = {
                    val kind = AppleMotion.classifyBrowseTransition(
                        prevTab = initialState.tab,
                        nextTab = targetState.tab,
                        prevSearch = initialState.isSearchActive,
                        nextSearch = targetState.isSearchActive,
                        prevDepth = initialState.depth,
                        nextDepth = targetState.depth,
                        poppedBySwipe = poppedBySwipe
                    )
                    val slideSpec = AppleMotion.springSpec<IntOffset>(1.0f, 0.35f)
                    val microLiftPx = with(density) { 8.dp.roundToPx() }
                    when (kind) {
                        BrowseTransitionKind.SWIPE_POP_NONE -> {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                        BrowseTransitionKind.PUSH -> {
                            if (reduceMotion) {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                            } else {
                                (slideInHorizontally(slideSpec) { it } + fadeIn(AppleMotion.springSpec(1.0f, 0.22f))) togetherWith
                                    (slideOutHorizontally(slideSpec) { -it / 3 } + fadeOut(AppleMotion.springSpec(1.0f, 0.22f)))
                            }
                        }
                        BrowseTransitionKind.POP -> {
                            if (reduceMotion) {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                            } else {
                                (slideInHorizontally(slideSpec) { -it / 3 } + fadeIn(AppleMotion.springSpec(1.0f, 0.22f))) togetherWith
                                    (slideOutHorizontally(slideSpec) { it } + fadeOut(AppleMotion.springSpec(1.0f, 0.22f)))
                            }
                        }
                        BrowseTransitionKind.TAB_MICRO_LIFT -> {
                            if (reduceMotion) {
                                fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                            } else {
                                (fadeIn(tween(180)) + slideInVertically(tween(180)) { microLiftPx }) togetherWith
                                    fadeOut(tween(140))
                            }
                        }
                        BrowseTransitionKind.CROSSFADE -> {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                        }
                    }
                },
                label = "browse_route_push_pop"
            ) { key ->
                RenderRoute(
                    route = key.route,
                    selectedTab = key.tab,
                    isSearchActive = key.isSearchActive,
                    tracks = tracks,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    isBrowseVisible = isBrowseVisible,
                    reduceMotion = reduceMotion,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    onToggleBackgroundMotion = onToggleBackgroundMotion,
                    onSelectTrack = onSelectTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenCollection = onOpenCollection,
                    onOpenGenreHub = onOpenGenreHub,
                    onPopRoute = onPopRoute,
                    onScrollCollapseSignal = onScrollCollapseSignal,
                    bottomContentPadding = bottomContentPadding,
                    bridgeState = bridgeState,
                    bridgeActions = bridgeActions,
                    onOpenSettings = onOpenSettings,
                    onDismissSearch = onDismissSearch
                )
            }
        }

        // Left-edge 1:1 swipe-back hotzone (only active on detail routes)
        if (canSwipeBack) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(28.dp)
                    .fillMaxHeight()
                    .pointerInput(routeStack.size, fullWidthPx) {
                        val tracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                tracker.resetTracking()
                                scope.launch { swipeOffsetX.stop() }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    val next = (swipeOffsetX.value + dragAmount).coerceIn(0f, fullWidthPx)
                                    swipeOffsetX.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val velX = tracker.calculateVelocity().x
                                val projected = AppleMotion.projectMomentum(swipeOffsetX.value, velX)
                                val shouldPop = projected >= fullWidthPx * 0.42f || velX > 900f
                                scope.launch {
                                    if (shouldPop && routeStack.size > 1) {
                                        swipeOffsetX.animateTo(
                                            targetValue = fullWidthPx,
                                            animationSpec = AppleMotion.springSpec(1.0f, 0.28f),
                                            initialVelocity = velX
                                        )
                                        if (routeStack.size > 1) {
                                            poppedBySwipe = true
                                            onPopRoute()
                                            swipeOffsetX.snapTo(0f)
                                            withFrameNanos { }
                                            poppedBySwipe = false
                                        } else {
                                            swipeOffsetX.snapTo(0f)
                                        }
                                    } else {
                                        swipeOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = AppleMotion.springSpec(1.0f, 0.30f),
                                            initialVelocity = velX
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    swipeOffsetX.animateTo(0f, AppleMotion.springSpec(1.0f, 0.30f))
                                }
                            }
                        )
                    }
            )
        }
    }
}

@Composable
private fun RenderRoute(
    route: BrowseRoute,
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    tracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    isBrowseVisible: Boolean = true,
    reduceMotion: Boolean = false,
    backgroundMotionEnabled: Boolean,
    onToggleBackgroundMotion: (Boolean) -> Unit,
    onSelectTrack: (AppleTrack, Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenCollection: (AppleCollectionSummary) -> Unit = {},
    onOpenGenreHub: (String) -> Unit = {},
    onPopRoute: () -> Unit,
    onScrollCollapseSignal: (Float, Boolean) -> Unit,
    bottomContentPadding: Dp,
    bridgeState: AppleBridgeUiState? = null,
    bridgeActions: AppleBridgeActions? = null,
    onOpenSettings: () -> Unit = {},
    onDismissSearch: () -> Unit = {}
) {
    when (route) {
        BrowseRoute.TabRoot -> {
            AppleBrowseContent(
                selectedTab = selectedTab,
                isSearchActive = isSearchActive,
                tracks = tracks,
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                animateEqualizer = isBrowseVisible,
                reduceMotion = reduceMotion,
                backgroundMotionEnabled = backgroundMotionEnabled,
                onToggleBackgroundMotion = onToggleBackgroundMotion,
                onSelectTrack = onSelectTrack,
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onScrollCollapseSignal = onScrollCollapseSignal,
                bottomContentPadding = bottomContentPadding,
                searchQuery = bridgeState?.searchQuery ?: "",
                searchResults = bridgeState?.searchResults ?: emptyList(),
                isSearching = bridgeState?.isSearching ?: false,
                onSearchQueryChange = bridgeActions?.let { it::onSearchQueryChange },
                onOpenSettings = onOpenSettings,
                onCreatePlaylist = { bridgeActions?.onShuffleAllLibrary() },
                onSearchCategoryClick = onOpenGenreHub,
                onDismissSearch = onDismissSearch,
                recentSearches = bridgeState?.recentSearches ?: emptyList(),
                onAddRecentSearch = { q -> bridgeActions?.onAddRecentSearch(q) },
                onClearRecentSearches = { bridgeActions?.onClearRecentSearches() },
                homeShelves = bridgeState?.homeShelves ?: emptyList(),
                recommendedTracks = bridgeState?.recommendedTracks ?: emptyList(),
                recentlyPlayedTracks = bridgeState?.recentlyPlayedTracks ?: emptyList(),
                libraryTracks = bridgeState?.libraryTracks ?: emptyList(),
                libraryPlaylists = bridgeState?.libraryPlaylists ?: emptyList(),
                libraryAlbums = bridgeState?.libraryAlbums ?: emptyList(),
                searchArtists = bridgeState?.searchArtists ?: emptyList(),
                searchAlbums = bridgeState?.searchAlbums ?: emptyList(),
                searchPlaylists = bridgeState?.searchPlaylists ?: emptyList(),
                librarySearchResults = bridgeState?.librarySearchResults ?: emptyList(),
                onOpenCollection = onOpenCollection,
                onStartMoodStation = bridgeActions?.let { it::onStartMoodStation },
                onStartSongRadio = bridgeActions?.let { it::onStartSongRadio },
                onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                onShuffleAllLibrary = bridgeActions?.let { it::onShuffleAllLibrary },
            )
        }
        is BrowseRoute.AlbumDetail -> {
            val albumTrack = tracks.firstOrNull { it.id == route.trackId }
                ?: bridgeState?.searchResults?.firstOrNull { it.id == route.trackId }
                ?: bridgeState?.libraryTracks?.firstOrNull { it.id == route.trackId }
                ?: currentTrack
            val activeCol = bridgeState?.activeCollection?.takeUnless {
                it.type.equals("ARTIST", ignoreCase = true)
            }
            val pinId = activeCol?.browseId ?: albumTrack.id
            val isPinned = pinId in (bridgeState?.pinnedBrowseIds ?: emptySet())
            AppleAlbumDetailScreen(
                track = albumTrack,
                allTracks = tracks,
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                animateEqualizer = isBrowseVisible,
                reduceMotion = reduceMotion,
                onBack = onPopRoute,
                onSelectTrack = onSelectTrack,
                onOpenArtist = onOpenArtist,
                onScrollCollapseSignal = onScrollCollapseSignal,
                bottomContentPadding = bottomContentPadding,
                isPlaylist = activeCol?.type.equals("PLAYLIST", ignoreCase = true),
                activeCollection = activeCol,
                isLoadingCollection = bridgeState?.isLoadingCollection ?: false,
                isPinned = isPinned,
                onPlayTracks = bridgeActions?.let { actions ->
                    { list, start, shuffle -> actions.onPlayCollectionTracks(list, start, shuffle) }
                },
                onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                onAddToLibrary = {
                    bridgeActions?.onTogglePinCollection(
                        AppleCollectionSummary(
                            id = pinId,
                            browseId = pinId,
                            title = activeCol?.title ?: albumTrack.displayAlbum,
                            subtitle = activeCol?.subtitle ?: albumTrack.primaryArtist,
                            artUrl = activeCol?.artUrl ?: albumTrack.artUrl,
                            type = activeCol?.type ?: "ALBUM",
                        )
                    )
                },
            )
        }
        is BrowseRoute.ArtistDetail -> {
            val activeCol = bridgeState?.activeCollection?.takeIf {
                it.type.equals("ARTIST", ignoreCase = true) &&
                    it.title.equals(route.artistName, ignoreCase = true)
            }
            val pinId = activeCol?.browseId ?: "artist_${route.artistName.lowercase()}"
            val isPinned = pinId in (bridgeState?.pinnedBrowseIds ?: emptySet())
            AppleArtistDetailScreen(
                artistName = route.artistName,
                allTracks = tracks,
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                animateEqualizer = isBrowseVisible,
                reduceMotion = reduceMotion,
                onBack = onPopRoute,
                onSelectTrack = onSelectTrack,
                onOpenAlbum = onOpenAlbum,
                onScrollCollapseSignal = { _, _ -> },
                bottomContentPadding = bottomContentPadding,
                activeCollection = activeCol,
                isLoadingCollection = bridgeState?.isLoadingCollection ?: false,
                isPinned = isPinned,
                onPlayTracks = bridgeActions?.let { actions ->
                    { list, start, shuffle -> actions.onPlayCollectionTracks(list, start, shuffle) }
                },
                onOpenCollection = onOpenCollection,
                onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                onDownloadTrack = bridgeActions?.let { it::onDownloadTrack },
                onToggleFavorite = {
                    bridgeActions?.onTogglePinCollection(
                        AppleCollectionSummary(
                            id = pinId,
                            browseId = pinId,
                            title = activeCol?.title ?: route.artistName,
                            subtitle = "Artist",
                            artUrl = activeCol?.artUrl,
                            type = "ARTIST",
                        )
                    )
                },
            )
        }
        is BrowseRoute.GenreHub -> {
            AppleGenreHubScreen(
                genreName = route.genreName,
                startColorArgb = route.startColorArgb,
                endColorArgb = route.endColorArgb,
                allTracks = tracks,
                currentTrack = currentTrack,
                isPlaying = isPlaying,
                animateEqualizer = isBrowseVisible,
                reduceMotion = reduceMotion,
                searchResults = bridgeState?.searchResults ?: emptyList(),
                searchPlaylists = bridgeState?.searchPlaylists ?: emptyList(),
                searchAlbums = bridgeState?.searchAlbums ?: emptyList(),
                isLoading = bridgeState?.isSearching ?: false,
                onLoadGenre = { g -> bridgeActions?.onSearchQueryChange(g) },
                onBack = onPopRoute,
                onSelectTrack = { t -> onSelectTrack(t, true) },
                onOpenAlbum = onOpenAlbum,
                onOpenCollection = onOpenCollection,
                onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                onScrollCollapseSignal = onScrollCollapseSignal,
                bottomContentPadding = bottomContentPadding,
            )
        }
        is BrowseRoute.CollectionDetail -> {
            val activeCol = bridgeState?.activeCollection?.takeIf {
                it.browseId == route.browseId || it.title.equals(route.fallbackTitle, ignoreCase = true)
            }
            val isPinned = route.browseId in (bridgeState?.pinnedBrowseIds ?: emptySet())
            if (route.isArtist || activeCol?.type.equals("ARTIST", ignoreCase = true)) {
                AppleArtistDetailScreen(
                    artistName = activeCol?.title ?: route.fallbackTitle,
                    allTracks = tracks,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    animateEqualizer = isBrowseVisible,
                    reduceMotion = reduceMotion,
                    onBack = onPopRoute,
                    onSelectTrack = onSelectTrack,
                    onOpenAlbum = onOpenAlbum,
                    onScrollCollapseSignal = { _, _ -> },
                    bottomContentPadding = bottomContentPadding,
                    activeCollection = activeCol,
                    isLoadingCollection = bridgeState?.isLoadingCollection ?: false,
                    isPinned = isPinned,
                    onPlayTracks = bridgeActions?.let { actions ->
                        { list, start, shuffle -> actions.onPlayCollectionTracks(list, start, shuffle) }
                    },
                    onOpenCollection = onOpenCollection,
                    onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                    onDownloadTrack = bridgeActions?.let { it::onDownloadTrack },
                    onToggleFavorite = {
                        bridgeActions?.onTogglePinCollection(
                            AppleCollectionSummary(
                                id = route.browseId,
                                browseId = route.browseId,
                                title = activeCol?.title ?: route.fallbackTitle,
                                subtitle = "Artist",
                                artUrl = activeCol?.artUrl ?: route.fallbackArtUrl,
                                type = "ARTIST",
                            )
                        )
                    },
                )
            } else {
                val seedTrack = (activeCol?.tracks?.firstOrNull() ?: currentTrack).copy(
                    album = activeCol?.title ?: route.fallbackTitle,
                    primaryArtist = activeCol?.subtitle?.ifBlank { route.fallbackSubtitle } ?: route.fallbackSubtitle.ifBlank { currentTrack.primaryArtist },
                    artist = activeCol?.subtitle?.ifBlank { route.fallbackSubtitle } ?: route.fallbackSubtitle.ifBlank { currentTrack.artist },
                    artUrl = activeCol?.artUrl ?: route.fallbackArtUrl ?: currentTrack.artUrl,
                )
                AppleAlbumDetailScreen(
                    track = seedTrack,
                    allTracks = tracks,
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    animateEqualizer = isBrowseVisible,
                    reduceMotion = reduceMotion,
                    onBack = onPopRoute,
                    onSelectTrack = onSelectTrack,
                    onOpenArtist = onOpenArtist,
                    onScrollCollapseSignal = onScrollCollapseSignal,
                    bottomContentPadding = bottomContentPadding,
                    isPlaylist = route.isApplePlaylist || activeCol?.type.equals("PLAYLIST", ignoreCase = true),
                    activeCollection = activeCol,
                    isLoadingCollection = bridgeState?.isLoadingCollection ?: false,
                    isPinned = isPinned,
                    onPlayTracks = bridgeActions?.let { actions ->
                        { list, start, shuffle -> actions.onPlayCollectionTracks(list, start, shuffle) }
                    },
                    onPlayNextInQueue = bridgeActions?.let { it::onPlayNextInQueue },
                    onAddToLibrary = {
                        bridgeActions?.onTogglePinCollection(
                            AppleCollectionSummary(
                                id = route.browseId,
                                browseId = route.browseId,
                                title = activeCol?.title ?: route.fallbackTitle,
                                subtitle = activeCol?.subtitle ?: route.fallbackSubtitle,
                                artUrl = activeCol?.artUrl ?: route.fallbackArtUrl,
                                type = activeCol?.type ?: if (route.isApplePlaylist) "PLAYLIST" else "ALBUM",
                                isApplePlaylist = route.isApplePlaylist,
                            )
                        )
                    },
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private class ScrollCollapseHolder(var state: ScrollCollapseState = ScrollCollapseState())
