@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.cadence.music.ui

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically

import com.cadence.music.ui.components.LocalDockCollapsed

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.util.lerp as lerpFloat
import com.cadence.music.ui.theme.M3eMorphButton
import com.cadence.music.ui.screens.LocalAlbumSearchActiveReporter
import com.cadence.music.ui.screens.LocalHeaderScrimReporter
import com.cadence.music.ui.screens.LocalHasNavigationRail
import com.cadence.music.ui.screens.LocalUnifiedHomeAlbumsHeader

import com.cadence.music.ui.theme.CadenceTokens
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.tween

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.lerp
import com.cadence.music.ui.components.rememberPearArtworkPalette
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import com.cadence.music.ui.theme.PredictiveBackContainer
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.model.AppThemeMode
import com.cadence.music.model.PlayerUiState
import com.cadence.music.playback.PlayerViewModel
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import com.cadence.music.playback.CadencePlaybackBridge
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.window.core.layout.WindowHeightSizeClass
import androidx.window.core.layout.WindowWidthSizeClass
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.transformations
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.CadenceBottomDock
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.editorialCoverRes
import kotlin.math.roundToInt
import com.cadence.music.ui.navigation.AlbumDetailRoute
import com.cadence.music.ui.navigation.AlbumsRoute
import com.cadence.music.ui.navigation.CADENCE_TOP_LEVEL_DESTINATIONS
import com.cadence.music.ui.navigation.CadenceNavigator
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.navigation.SearchRoute
import com.cadence.music.ui.navigation.SettingsRoute
import com.cadence.music.ui.navigation.rememberCadenceNavigationState
import com.cadence.music.ui.screens.AlbumDetailScreen
import com.cadence.music.ui.screens.AlbumsScreen
import com.cadence.music.ui.screens.LocalAlbumsAppleState
import com.cadence.music.ui.screens.LibraryScreen
import com.cadence.music.ui.screens.NowPlayingSheet
import com.cadence.music.ui.screens.SearchScreen
import com.cadence.music.ui.screens.SettingsScreen
import com.cadence.music.ui.screens.YtCollectionDetailScreen
import com.cadence.music.ui.theme.LocalCadenceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Syncotube-style clip-morphing shape: keeps NowPlayingSheet laid out at full viewport size
 * (zero squishing/reflow) while smoothly interpolating the clip outline from the miniplayer's
 * measured screen Rect to full screen.
 */
private class PlayerSheetClipShape(
    private val collapsedRect: Rect,
    private val collapsedCornerPx: Float,
    private val expandedCornerPx: Float,
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val p = progress.coerceIn(0f, 1f)
        if (p >= 0.999f) return Outline.Rectangle(Rect(Offset.Zero, size))
        val rect = lerp(collapsedRect, Rect(Offset.Zero, size), p)
        val r = collapsedCornerPx + (expandedCornerPx - collapsedCornerPx) * p
        return Outline.Rounded(RoundRect(rect, CornerRadius(r, r)))
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun CadenceRoot(
    uiState: PlayerUiState,
    viewModel: PlayerViewModel,
    isExpandedWidth: Boolean,
    isTabletop: Boolean,
    onRequestAudioPermission: () -> Unit,
) {
    val dspConfig by CadenceDspStore.config.collectAsStateWithLifecycle()
    val navState = rememberCadenceNavigationState(startRoute = LibraryRoute)
    val navigator = remember(navState) { CadenceNavigator(navState) }
    val scope = rememberCoroutineScope()
    val motion = LocalCadenceMotion.current

    var activeHomePage by rememberSaveable { mutableIntStateOf(0) }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var isLandscapeExpanded by rememberSaveable { mutableStateOf(false) }
    var isLandscapeSidePaneCollapsed by rememberSaveable { mutableStateOf(false) }
    var wasExpandedInPortrait by rememberSaveable { mutableStateOf(false) }
    var activeAlbumDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Syncotube-style continuous sheet progress: 0f = collapsed miniplayer, 1f = expanded Now Playing
    val sheetProgress = remember { Animatable(0f) }

    // Track expanded state across portrait <-> landscape rotation:
    // - Rotating while expanded opens the full-screen Laya-style landscape player directly.
    // - Rotating from collapsed miniplayer opens the split-pane view.
    val isHalfExpanded by remember { derivedStateOf { sheetProgress.value >= 0.5f } }
    LaunchedEffect(isHalfExpanded, isExpandedWidth) {
        if (!isExpandedWidth) {
            wasExpandedInPortrait = isHalfExpanded
        }
    }
    LaunchedEffect(isExpandedWidth) {
        if (isExpandedWidth) {
            isLandscapeExpanded = wasExpandedInPortrait && uiState.currentTrack != null
        } else {
            if (isLandscapeExpanded && uiState.currentTrack != null) {
                sheetProgress.snapTo(1f)
            }
            isLandscapeExpanded = false
        }
    }
    DisposableEffect(Unit) {
        CadencePlaybackBridge.onCollapseLandscapeSidePane = {
            isLandscapeSidePaneCollapsed = true
        }
        onDispose {
            CadencePlaybackBridge.onCollapseLandscapeSidePane = null
        }
    }
    val sheetSpring = remember { CadenceTokens.SheetNoBounceSpring }
    var miniBounds by remember { mutableStateOf(Rect.Zero) }
    var miniArtBounds by remember { mutableStateOf(Rect.Zero) }
    var expandedArtBounds by remember { mutableStateOf(Rect.Zero) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }

    // Pre-warm the diffused Now Playing backdrop as soon as a track loads so expanding has zero Frame-1 decode hitch
    val prewarmContext = LocalContext.current
    LaunchedEffect(uiState.currentTrack?.artUri, uiState.currentTrack?.paletteKey) {
        val t = uiState.currentTrack ?: return@LaunchedEffect
        val artData: Any = t.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(t.paletteKey)
        SingletonImageLoader.get(prewarmContext).enqueue(
            ImageRequest.Builder(prewarmContext)
                .data(artData)
                .size(256)
                .transformations(ProgressiveArtTransformation(0.76f))
                .build(),
        )
    }

    fun expandPlayer() {
        isSearchActive = false
        scope.launch { sheetProgress.animateTo(1f, sheetSpring) }
    }

    fun collapsePlayer() {
        scope.launch { sheetProgress.animateTo(0f, sheetSpring) }
    }

    val imeVisible = WindowInsets.isImeVisible

    var isDockCollapsed by remember { mutableStateOf(false) }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            private var scrollAccum = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -1f) {
                    scrollAccum = if (scrollAccum > 0f) dy else scrollAccum + dy
                    if (scrollAccum < -42f && !isDockCollapsed) {
                        isDockCollapsed = true
                        scrollAccum = 0f
                    }
                } else if (dy > 1f) {
                    scrollAccum = if (scrollAccum < 0f) dy else scrollAccum + dy
                    if (scrollAccum > 32f && isDockCollapsed) {
                        isDockCollapsed = false
                        scrollAccum = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomDockClearance = when {
        isExpandedWidth -> 24.dp
        imeVisible -> 16.dp
        else -> navInset + 92.dp
    }

    val surfaceBg = MaterialTheme.colorScheme.surface

    val entryProvider = entryProvider {
        entry<LibraryRoute> {
            OpaqueRouteContainer(surfaceBg) {
                LibraryScreen(
                    uiState = uiState,
                    reselectEvents = navigator.reselectEvents,
                    scrollConnection = scrollConnection,
                    bottomInsetPadding = bottomDockClearance,
                    onSelectFilter = viewModel::setFilter,
                    onPlayTrack = viewModel::playTrack,
                    onShuffleAll = viewModel::shuffleAll,
                    onOpenAlbums = { navigator.navigate(AlbumsRoute) },
                    onOpenSettings = { navigator.navigate(SettingsRoute) },
                    onRequestPermission = onRequestAudioPermission,
                    onDownloadTrack = viewModel::downloadTrack,
                    onOpenYtCollection = viewModel::openYtCollection,
                    onRefreshYouTube = viewModel::refreshYouTubeHome,
                    onStartMoodStation = viewModel::startMoodStation,
                    onTogglePinCollection = viewModel::togglePinCollection,
                    onPlayNext = viewModel::playNextInQueue,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                )
            }
        }
        entry<AlbumsRoute> {
            OpaqueRouteContainer(surfaceBg) {
                CompositionLocalProvider(LocalAlbumsAppleState provides (uiState to viewModel::playTrack)) {
                    AlbumsScreen(
                        albums = uiState.albums,
                        ytAlbums = uiState.ytAlbums,
                        scrollConnection = scrollConnection,
                        bottomInsetPadding = bottomDockClearance,
                        onSelectAlbum = { albumId -> navigator.navigate(AlbumDetailRoute(albumId)) },
                        onOpenYtCollection = viewModel::openYtCollection,
                    )
                }
            }
        }
        entry<AlbumDetailRoute> { route ->
            OpaqueRouteContainer(surfaceBg) {
                AlbumDetailScreen(
                    albumId = route.albumId,
                    uiState = uiState,
                    bottomInsetPadding = bottomDockClearance,
                    onBack = navigator::goBack,
                    onPlayTrack = viewModel::playTrack,
                )
            }
        }
        entry<SearchRoute> {
            OpaqueRouteContainer(surfaceBg) {
                SearchScreen(
                    uiState = uiState,
                    scrollConnection = scrollConnection,
                    bottomInsetPadding = bottomDockClearance,
                    onQueryChange = viewModel::setSearchQuery,
                    onPlayTrack = { track ->
                        viewModel.playTrack(track)
                        navigator.goBack()
                        if (isExpandedWidth) isLandscapeExpanded = true
                    },
                    onDownloadTrack = viewModel::downloadTrack,
                    onOpenYtCollection = viewModel::openYtCollection,
                    onSelectLocalAlbum = { albumId -> navigator.navigate(AlbumDetailRoute(albumId)) },
                )
            }
        }
        entry<SettingsRoute> {
            OpaqueRouteContainer(surfaceBg) {
                SettingsScreen(
                    uiState = uiState,
                    bottomInsetPadding = bottomDockClearance,
                    onBack = navigator::goBack,
                    onSelectBlurStrength = viewModel::setNowPlayingBlurStrength,
                    onToggleAppleMusicCrossMatch = viewModel::setAppleMusicCrossMatch,
                    onToggleUsbDirectAudio = viewModel::setUsbDirectAudio,
                    onYouTubeSignIn = viewModel::signInYouTube,
                    onYouTubeSignOut = viewModel::signOutYouTube,
                    onRequestUsbPermission = viewModel::requestUsbDacPermission,
                    dspConfig = dspConfig,
                    onUpdateDspConfig = viewModel::updateDspConfig,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleBreathingBackdrop = viewModel::setBreathingBackdropEnabled,
                                onSelectCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                                onToggleGaplessPlayback = viewModel::setGaplessPlayback,
                                onToggleCleanStudioGuard = viewModel::setCleanStudioGuard,
                                onSelectSmartCacheCapGb = viewModel::setSmartCacheCapGb,
                                onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                                onSaveAppleMusicToken = viewModel::setAppleMusicToken,
                )
            }
        }
    }

    ReportDrawnWhen {
        !uiState.isScanning && (uiState.tracks.isNotEmpty() || uiState.ytHomeTracks.isNotEmpty() || !uiState.isLoadingYtHome)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        color = MaterialTheme.colorScheme.surface,
    ) {
        val adaptiveWindowSize = currentWindowAdaptiveInfo().windowSizeClass
        val widthSizeClass = adaptiveWindowSize.windowWidthSizeClass
        val heightSizeClass = adaptiveWindowSize.windowHeightSizeClass
        val isMediumOrWider = isExpandedWidth || widthSizeClass != WindowWidthSizeClass.COMPACT
        val isTrueExpanded = isExpandedWidth || widthSizeClass == WindowWidthSizeClass.EXPANDED
        val shouldExpandRail = isTrueExpanded && heightSizeClass != WindowHeightSizeClass.COMPACT
        if (isMediumOrWider) {
            val landscapeBgHiddenForA11y = isLandscapeExpanded && uiState.currentTrack != null
            val railState = rememberWideNavigationRailState(
                initialValue = if (shouldExpandRail) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .then(if (landscapeBgHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
                    WideNavigationRail(
                        state = railState,
                        colors = WideNavigationRailDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp)),
                    ) {
                        CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            WideNavigationRailItem(
                                railExpanded = railExpanded,
                                selected = navState.topLevelRoute == dest.route,
                                onClick = {
                                    if (uiState.activeYtCollection != null) viewModel.closeYtCollection()
                                    navigator.navigate(dest.route)
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        CompositionLocalProvider(LocalHasNavigationRail provides true) {
                        NavDisplay(
                            entries = navState.toDecoratedEntries(entryProvider),
                            onBack = navigator::goBack,
                            transitionSpec = {
                                (fadeIn(motion.fastEffects()) + slideInHorizontally(motion.defaultSpatial()) { (it * 0.08f).toInt() }) togetherWith
                                    (fadeOut(motion.fastEffects()) + slideOutHorizontally(motion.defaultSpatial()) { -(it * 0.05f).toInt() })
                            },
                            popTransitionSpec = {
                                (fadeIn(motion.fastEffects()) + slideInHorizontally(motion.defaultSpatial()) { -(it * 0.06f).toInt() }) togetherWith
                                    (fadeOut(motion.fastEffects()) + slideOutHorizontally(motion.defaultSpatial()) { (it * 0.08f).toInt() })
                            },
                        )
                        }

                        var renderedWideYtCollection by remember { mutableStateOf(uiState.activeYtCollection) }
                        if (uiState.activeYtCollection != null) {
                            renderedWideYtCollection = uiState.activeYtCollection
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = uiState.activeYtCollection != null,
                            enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.96f, animationSpec = motion.defaultSpatial()),
                            exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.97f, animationSpec = motion.fastSpatial()),
                        ) {
                            (uiState.activeYtCollection ?: renderedWideYtCollection)?.let { detail ->
                                PredictiveBackContainer(
                                    enabled = !showSettings && !isLandscapeExpanded,
                                    onBack = viewModel::closeYtCollection,
                                ) {
                                    OpaqueRouteContainer(MaterialTheme.colorScheme.surface) {
                                        YtCollectionDetailScreen(
                                            detail = detail,
                                            isLoading = uiState.isLoadingYtBrowse,
                                            activeTrackId = uiState.currentTrack?.id,
                                            bottomInsetPadding = if (!isTrueExpanded || isLandscapeSidePaneCollapsed) 92.dp else 24.dp,
                                            onBack = viewModel::closeYtCollection,
                                            onPlayTracks = viewModel::playFromYtCollection,
                                            onOpenSubCollection = viewModel::openYtCollection,
                                            onDownloadTrack = viewModel::downloadTrack,
                                            isPinned = uiState.pinnedCollections.any { it.browseId == detail.browseId },
                                            onTogglePin = viewModel::togglePinCollection,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Spotify iPad-style 3-state expanding/contracting rounded right Now Playing card
                    AnimatedVisibility(
                        visible = isTrueExpanded && !isLandscapeSidePaneCollapsed,
                        enter = expandHorizontally(motion.defaultSpatial(), expandFrom = Alignment.End) + fadeIn(motion.fastEffects()),
                        exit = shrinkHorizontally(motion.defaultSpatial(), shrinkTowards = Alignment.End) + fadeOut(motion.fastEffects()),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(344.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            NowPlayingSheet(
                                uiState = uiState,
                                playbackPositionFlow = viewModel.playbackPosition,
                                isTabletop = false,
                                onDismiss = {},
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onSkipPrevious = viewModel::skipPrevious,
                                onSeek = viewModel::seekTo,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onPlayTrack = viewModel::playTrack,
                                onTogglePronunciation = viewModel::togglePronunciation,
                                onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
                                onEditLyricLine = viewModel::editLyricLine,
                                onResetLyricsEdits = viewModel::resetLyricsEdits,
                                onExportLyrics = viewModel::exportCurrentLyrics,
                                onDownloadTrack = viewModel::downloadTrack,
                                onNectarSelectPeer = viewModel::nectarSelectPeer,
                                onNectarReturnToPhone = viewModel::nectarReturnToPhone,
                                onNectarRescan = viewModel::nectarRescan,
                                onNectarManualConnect = viewModel::nectarManualConnect,
                                onSetSleepTimer = viewModel::setSleepTimer,
                                onSetSpeedPitch = viewModel::setPlaybackSpeedPitch,
                                onToggleAutoplayInfinity = viewModel::setAutoplayInfinity,
                                onMoveQueueItem = viewModel::moveQueueItem,
                                onRemoveFromQueue = viewModel::removeFromQueue,
                                onStartSongRadio = viewModel::startSongRadio,
                                onSetVocalReduction = viewModel::setVocalReduction,
                                onExpandFromSidePane = {
                                    if (uiState.currentTrack != null) isLandscapeExpanded = true
                                },
                            )
                        }
                    }
                }

                // Floating horizontal miniplayer pill when the landscape side-pane is collapsed
                AnimatedVisibility(
                    visible = (!isTrueExpanded || isLandscapeSidePaneCollapsed) && !isLandscapeExpanded && uiState.currentTrack != null,
                    enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.92f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.92f, animationSpec = motion.fastSpatial()),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 14.dp),
                ) {
                    val miniTrack = uiState.currentTrack
                    if (miniTrack != null) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            modifier = Modifier
                                .shadow(10.dp, RoundedCornerShape(28.dp))
                                .widthIn(min = 260.dp, max = 340.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .clickable { if (isTrueExpanded) isLandscapeSidePaneCollapsed = false else isLandscapeExpanded = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ArtworkThumb(
                                    artUri = miniTrack.artUri,
                                    paletteKey = miniTrack.paletteKey,
                                    contentDescription = miniTrack.title,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = miniTrack.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = miniTrack.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = viewModel::togglePlayPause, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(onClick = viewModel::skipNext, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Next",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isLandscapeExpanded && uiState.currentTrack != null,
                    enter = fadeIn(motion.fastEffects()) +
                        slideInHorizontally(motion.defaultSpatial()) { (it * 0.22f).toInt() } +
                        scaleIn(initialScale = 0.94f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) +
                        slideOutHorizontally(motion.fastSpatial()) { (it * 0.22f).toInt() } +
                        scaleOut(targetScale = 0.94f, animationSpec = motion.fastSpatial()),
                ) {
                    PredictiveBackContainer(
                        enabled = isLandscapeExpanded,
                        onBack = { isLandscapeExpanded = false },
                    ) {
                        NowPlayingSheet(
                            uiState = uiState,
                            playbackPositionFlow = viewModel.playbackPosition,
                            isTabletop = false,
                            onDismiss = { isLandscapeExpanded = false },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSeek = viewModel::seekTo,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onPlayTrack = viewModel::playTrack,
                            onTogglePronunciation = viewModel::togglePronunciation,
                            onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
                            onEditLyricLine = viewModel::editLyricLine,
                            onResetLyricsEdits = viewModel::resetLyricsEdits,
                            onExportLyrics = viewModel::exportCurrentLyrics,
                            onDownloadTrack = viewModel::downloadTrack,
                            onNectarSelectPeer = viewModel::nectarSelectPeer,
                            onNectarReturnToPhone = viewModel::nectarReturnToPhone,
                            onNectarRescan = viewModel::nectarRescan,
                            onNectarManualConnect = viewModel::nectarManualConnect,
                            onSetSleepTimer = viewModel::setSleepTimer,
                            onSetSpeedPitch = viewModel::setPlaybackSpeedPitch,
                            onToggleAutoplayInfinity = viewModel::setAutoplayInfinity,
                            onMoveQueueItem = viewModel::moveQueueItem,
                            onRemoveFromQueue = viewModel::removeFromQueue,
                            onStartSongRadio = viewModel::startSongRadio,
                            onSetVocalReduction = viewModel::setVocalReduction,
                            isLandscapeFullscreen = true,
                        )
                    }
                }
            }
        } else {
            val hasSong = uiState.currentTrack != null
            val isPlayerVisible by remember(hasSong) {
                derivedStateOf { hasSong && sheetProgress.value > 0.004f }
            }
            val isPlayerExpanded by remember(hasSong) {
                derivedStateOf { hasSong && sheetProgress.value > 0.25f }
            }
            val isPlayerSettledCollapsed by remember {
                derivedStateOf { sheetProgress.value <= 0.01f }
            }
            val isPlayerSettled by remember {
                derivedStateOf { sheetProgress.value >= 0.995f }
            }
            val isSheetInFlight by remember {
                derivedStateOf { sheetProgress.value in 0.005f..0.995f }
            }
            val activeDockPage = activeHomePage

            val view = LocalView.current
            val density = LocalDensity.current
            val deviceCornerPx = remember(view, density) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0).toFloat()
                        .takeIf { it > 0f } ?: with(density) { 40.dp.toPx() }
                } else {
                    with(density) { 32.dp.toPx() }
                }
            }
            val miniCornerPx = with(density) { 30.dp.toPx() }
            val dragSpanPx = with(density) { 460.dp.toPx() }

            // Predictive Back from Library tab previews smooth return to Home
            val libraryBackProgress = remember { Animatable(0f) }
            var libraryBackSwipeDir by remember { mutableFloatStateOf(1f) }
            PredictiveBackHandler(
                enabled = activeHomePage == 1 && !isSearchActive && !showSettings && activeAlbumDetailId == null && uiState.activeYtCollection == null && !isPlayerExpanded,
            ) { backFlow ->
                try {
                    backFlow.collect { event ->
                        libraryBackSwipeDir = if (event.swipeEdge == 0) 1f else -1f
                        libraryBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
                    }
                    activeHomePage = 0
                    libraryBackProgress.snapTo(0f)
                } catch (_: CancellationException) {
                    libraryBackProgress.animateTo(0f, CadenceTokens.PredictiveBackCancelSpring)
                }
            }

            // Predictive Back peels the full-screen player straight back into the miniplayer pill!
            PredictiveBackHandler(enabled = isPlayerExpanded) { backFlow ->
                try {
                    backFlow.collect { event ->
                        sheetProgress.snapTo((1f - event.progress * 0.88f).coerceIn(0f, 1f))
                    }
                    sheetProgress.animateTo(0f, sheetSpring)
                } catch (_: CancellationException) {
                    sheetProgress.animateTo(1f, sheetSpring)
                }
            }

            val hasYtDetail = uiState.activeYtCollection != null
            val sysDark = isSystemInDarkTheme()
            val isSystemDark = when (uiState.preferences.themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK, AppThemeMode.AMOLED -> true
                AppThemeMode.SYSTEM -> sysDark
            }
            val darkImmersiveActive = isPlayerExpanded || hasYtDetail
            SideEffect {
                val activity = view.context as? Activity ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !isSystemDark && !darkImmersiveActive
                controller.isAppearanceLightNavigationBars = !isSystemDark && !isPlayerExpanded
            }


            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(surfaceBg)
                    .onPlaced { coords ->
                        val r = coords.boundsInRoot()
                        if (r.width > 0f && r.height > 0f) rootBounds = r
                    },
            ) {
                // Layer 0: Single Unified Swipeable Sheet (Home <-> Albums) with Exchanging Header Tags
                val bgHiddenForA11y = isPlayerVisible || showSettings || isSearchActive || uiState.activeYtCollection != null || activeAlbumDetailId != null
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (bgHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier)
                        .graphicsLayer {
                            val p = libraryBackProgress.value
                            if (p > 0.001f && activeHomePage == 1) {
                                val s = 1f - p * 0.07f
                                scaleX = s
                                scaleY = s
                                translationX = libraryBackSwipeDir * p * 22.dp.toPx()
                                shape = RoundedCornerShape(p * 26.dp.toPx())
                                clip = true
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                            }
                        },
                ) {
                    var homeHeaderScrim by remember { mutableFloatStateOf(0f) }
                    var albumsHeaderScrim by remember { mutableFloatStateOf(0f) }
                    val reportHeaderScrim = remember {
                        { page: Int, alpha: Float ->
                            if (page == 0) homeHeaderScrim = alpha else albumsHeaderScrim = alpha
                        }
                    }
                    CompositionLocalProvider(
                        LocalUnifiedHomeAlbumsHeader provides true,
                        LocalHeaderScrimReporter provides reportHeaderScrim,
                    ) {
                        AnimatedContent(
                            targetState = activeHomePage,
                            transitionSpec = {
                                fadeIn(motion.fastEffects()) togetherWith fadeOut(motion.fastEffects())
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "homeAlbumsSwitch",
                        ) { page ->
                            when (page) {
                                0 -> OpaqueRouteContainer(surfaceBg) {
                                    LibraryScreen(
                                        uiState = uiState,
                                        reselectEvents = navigator.reselectEvents,
                                        scrollConnection = scrollConnection,
                                        bottomInsetPadding = bottomDockClearance,
                                        onSelectFilter = viewModel::setFilter,
                                        onPlayTrack = viewModel::playTrack,
                                        onShuffleAll = viewModel::shuffleAll,
                                        onOpenAlbums = {
                                            activeHomePage = 1
                                        },
                                        onOpenSettings = { showSettings = true },
                                        onRequestPermission = onRequestAudioPermission,
                                        onDownloadTrack = viewModel::downloadTrack,
                                        onOpenYtCollection = viewModel::openYtCollection,
                                        onRefreshYouTube = viewModel::refreshYouTubeHome,
                                        onStartMoodStation = viewModel::startMoodStation,
                                        onTogglePinCollection = viewModel::togglePinCollection,
                                        onPlayNext = viewModel::playNextInQueue,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                                    )
                                }
                                else -> OpaqueRouteContainer(surfaceBg) {
                                    CompositionLocalProvider(LocalAlbumsAppleState provides (uiState to viewModel::playTrack)) {
                                        AlbumsScreen(
                                            albums = uiState.albums,
                                            ytAlbums = uiState.ytAlbums,
                                            scrollConnection = scrollConnection,
                                            bottomInsetPadding = bottomDockClearance,
                                            onSelectAlbum = { albumId -> activeAlbumDetailId = albumId },
                                            onOpenYtCollection = viewModel::openYtCollection,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Shared Home <-> Albums Header Bar driven by retargetable spring (never freezes mid-flight)
                    val headerProgress by animateFloatAsState(
                        targetValue = activeHomePage.toFloat(),
                        animationSpec = motion.fastSpatial(),
                        label = "homeAlbumsHeaderProgress",
                    )
                    val activeHeaderScrim = lerpFloat(homeHeaderScrim, albumsHeaderScrim, headerProgress).coerceIn(0f, 1f)
                    val isHeaderAutoHidden = isDockCollapsed && activeHeaderScrim > 0.05f
                    val headerHideP by animateFloatAsState(
                        targetValue = if (isHeaderAutoHidden) 1f else 0f,
                        animationSpec = motion.fastSpatial(),
                        label = "headerAutoHideP",
                    )
                    val headerPillElevation = activeHeaderScrim > 0.08f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                val hp = headerHideP.coerceIn(0f, 1f)
                                translationY = -hp * 92.dp.toPx()
                                alpha = (1f - hp * 1.35f).coerceIn(0f, 1f)
                            },
                    ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp),
                    ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        val settingsReserved = 52.dp
                        val trackW = (maxWidth - settingsReserved).coerceAtLeast(160.dp)
                        val homePillW = 112.dp
                        val albumsPillW = 122.dp
                        val p = headerProgress

                        // Home tag: Left display title (p=0) <-> Right tonal pill (p=1)
                        val homeX = lerpDp(0.dp, (trackW - homePillW).coerceAtLeast(0.dp), p)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .graphicsLayer { translationX = homeX.toPx() },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val titleAlpha = (1f - p / 0.40f).coerceIn(0f, 1f)
                            val pillAlpha = ((p - 0.60f) / 0.40f).coerceIn(0f, 1f)
                            if (titleAlpha > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            alpha = titleAlpha
                                            val s = lerpFloat(1f, 0.72f, p)
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .then(
                                            if (headerPillElevation) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                            } else Modifier
                                        ),
                                ) {
                                    Text(
                                        text = "Home",
                                        style = if (headerPillElevation) MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (pillAlpha > 0.01f) {
                                M3eMorphButton(
                                    onClick = {
                                        activeHomePage = 0
                                    },
                                    restCorner = 22.dp,
                                    pressedCorner = 12.dp,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    pressedScale = 0.94f,
                                    modifier = Modifier
                                        .width(homePillW)
                                        .height(44.dp)
                                        .graphicsLayer {
                                            alpha = pillAlpha
                                            val s = lerpFloat(0.84f, 1f, p)
                                            scaleX = s
                                            scaleY = s
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = "Home",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Home",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        // Albums tag: Right tonal pill (p=0) <-> Left display title (p=1)
                        val albumsX = lerpDp((trackW - albumsPillW).coerceAtLeast(0.dp), 0.dp, p)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .graphicsLayer { translationX = albumsX.toPx() },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val pillAlpha = (1f - p / 0.40f).coerceIn(0f, 1f)
                            val titleAlpha = ((p - 0.60f) / 0.40f).coerceIn(0f, 1f)
                            if (pillAlpha > 0.01f) {
                                M3eMorphButton(
                                    onClick = {
                                        activeHomePage = 1
                                    },
                                    restCorner = 22.dp,
                                    pressedCorner = 12.dp,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    pressedScale = 0.94f,
                                    modifier = Modifier
                                        .width(albumsPillW)
                                        .height(44.dp)
                                        .graphicsLayer {
                                            alpha = pillAlpha
                                            val s = lerpFloat(1f, 0.84f, p)
                                            scaleX = s
                                            scaleY = s
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LibraryMusic,
                                            contentDescription = "Albums",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Albums",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            if (titleAlpha > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            alpha = titleAlpha
                                            val s = lerpFloat(0.72f, 1f, p)
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .then(
                                            if (headerPillElevation) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                            } else Modifier
                                        ),
                                ) {
                                    Text(
                                        text = "Albums",
                                        style = if (headerPillElevation) MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.displaySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        // Settings button anchored on the far right on both Home and Albums
                        M3eMorphButton(
                            onClick = { showSettings = true },
                            restCorner = 22.dp,
                            pressedCorner = 11.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            pressedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            pressedScale = 0.90f,
                            modifier = Modifier
                                .size(44.dp)
                                .align(Alignment.CenterEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    }

                    }
                }

                // Layer 1: Detail overlays with snappy M3E spatial transitions + 1:1 Predictive Back peel
                val albumHiddenForA11y = isPlayerVisible || hasYtDetail || isSearchActive || showSettings
                AnimatedVisibility(
                    visible = activeAlbumDetailId != null,
                    modifier = if (albumHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier,
                    enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()),
                ) {
                    activeAlbumDetailId?.let { albId ->
                        PredictiveBackContainer(
                            enabled = !hasYtDetail && !isSearchActive && !showSettings && !isPlayerExpanded,
                            onBack = { activeAlbumDetailId = null },
                        ) {
                            OpaqueRouteContainer(surfaceBg) {
                                AlbumDetailScreen(
                                    albumId = albId,
                                    uiState = uiState,
                                    bottomInsetPadding = bottomDockClearance,
                                    onBack = { activeAlbumDetailId = null },
                                    onPlayTrack = viewModel::playTrack,
                                )
                            }
                        }
                    }
                }

                var isAlbumListSearchActive by remember { mutableStateOf(false) }
                var renderedYtCollection by remember { mutableStateOf(uiState.activeYtCollection) }
                if (uiState.activeYtCollection != null) {
                    renderedYtCollection = uiState.activeYtCollection
                }
                val ytDetailHiddenForA11y = isPlayerVisible || isSearchActive || showSettings
                AnimatedVisibility(
                    visible = hasYtDetail,
                    modifier = if (ytDetailHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier,
                    enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()),
                ) {
                    (uiState.activeYtCollection ?: renderedYtCollection)?.let { detail ->
                        PredictiveBackContainer(
                            enabled = !isSearchActive && !showSettings && !isPlayerExpanded,
                            onBack = viewModel::closeYtCollection,
                        ) {
                            OpaqueRouteContainer(surfaceBg) {
                                CompositionLocalProvider(LocalAlbumSearchActiveReporter provides { active -> isAlbumListSearchActive = active }) {
                                YtCollectionDetailScreen(
                                    detail = detail,
                                    isLoading = uiState.isLoadingYtBrowse,
                                    activeTrackId = uiState.currentTrack?.id,
                                    bottomInsetPadding = bottomDockClearance,
                                    onBack = viewModel::closeYtCollection,
                                    onPlayTracks = viewModel::playFromYtCollection,
                                    onOpenSubCollection = viewModel::openYtCollection,
                                    onDownloadTrack = viewModel::downloadTrack,
                                    isPinned = uiState.pinnedCollections.any { it.browseId == detail.browseId },
                                    onTogglePin = viewModel::togglePinCollection,
                                )
                                }
                            }
                        }
                    }
                }

                // Search always renders ABOVE detail overlays with 1:1 Predictive Back
                val searchHiddenForA11y = isPlayerVisible || showSettings
                AnimatedVisibility(
                    visible = isSearchActive,
                    modifier = if (searchHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier,
                    enter = fadeIn(motion.fastEffects()) +
                        slideInVertically(animationSpec = motion.defaultSpatial()) { it / 10 } +
                        scaleIn(initialScale = 0.96f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) +
                        slideOutVertically(animationSpec = motion.fastSpatial()) { it / 12 } +
                        scaleOut(targetScale = 0.97f, animationSpec = motion.fastSpatial()),
                ) {
                    PredictiveBackContainer(
                        enabled = !showSettings && !isPlayerExpanded,
                        onBack = { isSearchActive = false },
                    ) {
                        OpaqueRouteContainer(surfaceBg) {
                            SearchScreen(
                                uiState = uiState,
                                scrollConnection = scrollConnection,
                                bottomInsetPadding = bottomDockClearance,
                                onQueryChange = viewModel::setSearchQuery,
                                onPlayTrack = { track ->
                                    viewModel.playTrack(track)
                                    expandPlayer()
                                },
                                onDownloadTrack = viewModel::downloadTrack,
                                onOpenYtCollection = { browseId ->
                                    activeAlbumDetailId = null
                                    viewModel.openYtCollection(browseId)
                                    isSearchActive = false
                                },
                                onSelectLocalAlbum = { albumId ->
                                    viewModel.closeYtCollection()
                                    isSearchActive = false
                                    activeAlbumDetailId = albumId
                                },
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSettings,
                    modifier = if (isPlayerVisible) Modifier.semantics { invisibleToUser() } else Modifier,
                    enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()),
                ) {
                    PredictiveBackContainer(
                        enabled = !isPlayerExpanded,
                        onBack = { showSettings = false },
                    ) {
                        OpaqueRouteContainer(surfaceBg) {
                            SettingsScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomDockClearance,
                                onBack = { showSettings = false },
                                onSelectBlurStrength = viewModel::setNowPlayingBlurStrength,
                                onToggleAppleMusicCrossMatch = viewModel::setAppleMusicCrossMatch,
                                onToggleUsbDirectAudio = viewModel::setUsbDirectAudio,
                                onYouTubeSignIn = viewModel::signInYouTube,
                                onYouTubeSignOut = viewModel::signOutYouTube,
                                onRequestUsbPermission = viewModel::requestUsbDacPermission,
                                dspConfig = dspConfig,
                                onUpdateDspConfig = viewModel::updateDspConfig,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleBreathingBackdrop = viewModel::setBreathingBackdropEnabled,
                                onSelectCrossfadeSeconds = viewModel::setCrossfadeSeconds,
                                onToggleGaplessPlayback = viewModel::setGaplessPlayback,
                                onToggleCleanStudioGuard = viewModel::setCleanStudioGuard,
                                onSelectSmartCacheCapGb = viewModel::setSmartCacheCapGb,
                                onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                                onSaveAppleMusicToken = viewModel::setAppleMusicToken,
                            )
                        }
                    }
                }

                // Bottom vignette haze behind the floating M3E dock — matches active album/playlist color when open
                val activeDetailArt = (uiState.activeYtCollection ?: renderedYtCollection)?.let { it.upgradedArtUri ?: it.artUri }
                val activeDetailPalette = rememberPearArtworkPalette(activeDetailArt, "slate")
                val activeDetailBg = remember(activeDetailPalette.bottom, activeDetailPalette.top) {
                    lerp(lerp(activeDetailPalette.bottom, activeDetailPalette.top, 0.22f), Color(0xFF0A0D12), 0.34f)
                }
                val targetVignetteSurface = if (hasYtDetail && !isSearchActive && !showSettings) {
                    activeDetailBg
                } else {
                    MaterialTheme.colorScheme.surface
                }
                // Bottom vignette removed so Artist/Album/Settings/Search stay crisp without white fog

                // Layer 2: Floating 2-Tab Dock + MiniPlayer (collapses to single centered pill on scroll)
                if (!showSettings && !isAlbumListSearchActive) {
                    CompositionLocalProvider(LocalDockCollapsed provides (isDockCollapsed && !isSearchActive)) {
                    CadenceBottomDock(
                        pagerPosition = activeDockPage.toFloat(),
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        playbackPositionFlow = viewModel.playbackPosition,
                        isSearchActive = isSearchActive,
                        showBottomFade = uiState.activeYtCollection == null,
                        searchQuery = uiState.searchQuery,
                        isSearchingYt = uiState.isSearchingYt,
                        onSelectPage = { idx ->
                            if (uiState.activeYtCollection != null) {
                                viewModel.closeYtCollection()
                            }
                            activeAlbumDetailId = null
                            isSearchActive = false
                            activeHomePage = idx
                        },
                        onOpenSearch = {
                            isDockCollapsed = false
                            if (uiState.activeYtCollection != null) {
                                viewModel.closeYtCollection()
                            }
                            activeAlbumDetailId = null
                            viewModel.setSearchQuery("")
                            isSearchActive = true
                        },
                        onCloseSearch = {
                            isSearchActive = false
                            viewModel.setSearchQuery("")
                        },
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onOpenNowPlaying = { expandPlayer() },
                        onMiniBoundsChanged = { rect -> if (rect.width > 0f && rect.height > 0f) miniBounds = rect },
                        onMiniArtBoundsChanged = { rect -> if (rect.width > 0f && rect.height > 0f) miniArtBounds = rect },
                        hideMiniArt = uiState.currentTrack != null &&
                            isSheetInFlight &&
                            miniArtBounds != Rect.Zero,
                        onDragExpandDelta = { dy ->
                            scope.launch {
                                val next = (sheetProgress.value - dy / dragSpanPx).coerceIn(0f, 1f)
                                sheetProgress.snapTo(next)
                            }
                        },
                        onDragExpandEnd = { velocityUp ->
                            scope.launch {
                                val target = when {
                                    velocityUp > 300f -> 1f
                                    velocityUp < -300f -> 0f
                                    sheetProgress.value > 0.28f -> 1f
                                    else -> 0f
                                }
                                sheetProgress.animateTo(target, sheetSpring)
                            }
                        },
                        miniAlpha = 1f,
                        modifier = Modifier
                            .then(if (isPlayerVisible) Modifier.semantics { invisibleToUser() } else Modifier)
                            .graphicsLayer {
                                val p = sheetProgress.value.coerceIn(0f, 1f)
                                alpha = (1f - (p / 0.35f)).coerceIn(0f, 1f)
                            },
                    )
                    }
                }

                var isDraggingSheet by remember { mutableStateOf(false) }
                var dragProgress by remember { mutableFloatStateOf(1f) }
                val hasMotionHero = !uiState.currentTrack?.motionPosterUrl.isNullOrBlank()
                // Solid slide-up sheet carries the live artwork directly: zero floating gap, zero paused-scale jump, zero see-through blend
                val showFlyingArt = false

                // Layer 2.5: Apple Music ease-out black scrim (0% -> 60%, drops fastest in first third of collapse)
                if (isPlayerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = (if (isDraggingSheet) dragProgress else sheetProgress.value).coerceIn(0f, 1f)
                                alpha = 0.60f * p * p
                            }
                            .background(Color.Black),
                    )
                }

                // Layer 3: Apple Music shared-element container transform:
                // - Static artwork: sheet backdrop + controls round corners and fade out by p=0.52 while the 1:1 cover flies solo
                // - Motion poster: single live portrait container shrinks smoothly toward the bottom-left mini-player thumbnail
                if (isPlayerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = (if (isDraggingSheet) dragProgress else sheetProgress.value).coerceIn(0f, 1f)
                                val settled = !isDraggingSheet && p >= 0.995f
                                transformOrigin = TransformOrigin(0.5f, 0.92f)
                                translationX = 0f
                                translationY = if (settled) 0f else (1f - p) * size.height * 0.48f
                                val morphScale = if (settled) 1f else (0.90f + 0.10f * p)
                                scaleX = morphScale
                                scaleY = morphScale
                                val corner = if (settled) 0f else ((1f - p) * 36.dp.toPx()).coerceAtMost(28.dp.toPx())
                                shape = RoundedCornerShape(corner)
                                clip = corner > 0.5f
                                alpha = if (settled) 1f else (p / 0.14f).coerceIn(0f, 1f)
                            },
                    ) {
                        NowPlayingSheet(
                            uiState = uiState,
                            playbackPositionFlow = viewModel.playbackPosition,
                            isTabletop = isTabletop,
                            onDismiss = { collapsePlayer() },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSeek = viewModel::seekTo,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onPlayTrack = viewModel::playTrack,
                            onTogglePronunciation = viewModel::togglePronunciation,
                            onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
                            onEditLyricLine = viewModel::editLyricLine,
                            onResetLyricsEdits = viewModel::resetLyricsEdits,
                            onExportLyrics = viewModel::exportCurrentLyrics,
                            onDownloadTrack = viewModel::downloadTrack,
                            onNectarSelectPeer = viewModel::nectarSelectPeer,
                            onNectarReturnToPhone = viewModel::nectarReturnToPhone,
                            onNectarRescan = viewModel::nectarRescan,
                            onNectarManualConnect = viewModel::nectarManualConnect,
                            onSetSleepTimer = viewModel::setSleepTimer,
                            onSetSpeedPitch = viewModel::setPlaybackSpeedPitch,
                            onToggleAutoplayInfinity = viewModel::setAutoplayInfinity,
                            onMoveQueueItem = viewModel::moveQueueItem,
                            onRemoveFromQueue = viewModel::removeFromQueue,
                            onStartSongRadio = viewModel::startSongRadio,
                            onSetVocalReduction = viewModel::setVocalReduction,
                            onGoToArtist = { track ->
                                collapsePlayer()
                                activeAlbumDetailId = null
                                viewModel.openArtistForTrack(track)
                            },
                            onGoToAlbum = { track ->
                                collapsePlayer()
                                activeAlbumDetailId = null
                                viewModel.openAlbumForTrack(track)
                            },
                            artModifier = Modifier
                                .onPlaced { coords ->
                                    if (sheetProgress.value >= 0.98f) {
                                        val r = coords.boundsInRoot()
                                        if (r.width > 0f && r.height > 0f) expandedArtBounds = r
                                    }
                                }
                                .graphicsLayer {
                                    alpha = if (showFlyingArt) 0f else 1f
                                },
                            shown = isPlayerSettled,
                            onDragCollapseDelta = { dy ->
                                if (!isDraggingSheet) {
                                    dragProgress = sheetProgress.value
                                    isDraggingSheet = true
                                }
                                dragProgress = (dragProgress - dy / dragSpanPx).coerceIn(0f, 1f)
                                scope.launch { sheetProgress.snapTo(dragProgress) }
                            },
                            onDragCollapseEnd = { velocityUp ->
                                val cur = if (isDraggingSheet) dragProgress else sheetProgress.value
                                isDraggingSheet = false
                                scope.launch {
                                    sheetProgress.snapTo(cur)
                                    val target = when {
                                        velocityUp < -260f -> 0f
                                        velocityUp > 260f -> 1f
                                        cur < 0.72f -> 0f
                                        else -> 1f
                                    }
                                    sheetProgress.animateTo(target, sheetSpring)
                                }
                            },
                        )
                    }
                }


                // Layer 3.5: Laya-style GPU shared-element hero artwork flight (miniArtBounds <-> full cover)
                if (showFlyingArt && rootBounds != Rect.Zero) {
                    val artUri = uiState.currentTrack?.artUri
                    val localStart = miniArtBounds.translate(-rootBounds.left, -rootBounds.top)
                    val localEnd = if (expandedArtBounds != Rect.Zero) {
                        expandedArtBounds.translate(-rootBounds.left, -rootBounds.top)
                    } else if (hasMotionHero) {
                        val w = rootBounds.width
                        Rect(0f, 0f, w, (w / 0.76f).coerceAtMost(rootBounds.height * 0.62f))
                    } else {
                        val side = (rootBounds.width - 56f).coerceAtLeast(240f)
                        val left = (rootBounds.width - side) / 2f
                        val top = rootBounds.height * 0.14f
                        Rect(left, top, left + side, top + side)
                    }
                    val endCornerDp = if (hasMotionHero) 0.dp else CadenceTokens.AlbumCoverCorner
                    val flyW = with(density) { localEnd.width.coerceAtLeast(1f).toDp() }
                    val flyH = with(density) { localEnd.height.coerceAtLeast(1f).toDp() }
                    Box(
                        modifier = Modifier
                            .size(flyW, flyH)
                            .graphicsLayer {
                                val p = (if (isDraggingSheet) dragProgress else sheetProgress.value).coerceIn(0f, 1f)
                                val curRect = lerp(localStart, localEnd, p)
                                transformOrigin = TransformOrigin(0f, 0f)
                                translationX = curRect.left
                                translationY = curRect.top
                                scaleX = (curRect.width / size.width.coerceAtLeast(1f)).coerceAtLeast(0.01f)
                                scaleY = (curRect.height / size.height.coerceAtLeast(1f)).coerceAtLeast(0.01f)
                                val cornerPx = (12.dp.toPx() * (1f - p) + endCornerDp.toPx() * p)
                                val invScale = 1f / scaleX.coerceAtLeast(0.05f)
                                shape = RoundedCornerShape((cornerPx * invScale).coerceAtLeast(0f))
                                clip = cornerPx > 0.5f
                                alpha = 1f
                            },
                    ) {
                        AsyncImage(
                            model = artUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Top Capsule Toast Pill (Apple Music style)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !uiState.toastMessage.isNullOrBlank(),
                    enter = androidx.compose.animation.fadeIn(motion.fastEffects()) + androidx.compose.animation.slideInVertically(motion.fastSpatial()) { -it },
                    exit = androidx.compose.animation.fadeOut(motion.fastEffects()) + androidx.compose.animation.slideOutVertically(motion.fastSpatial()) { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 10.dp),
                ) {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        shape = CircleShape,
                        shadowElevation = 10.dp,
                    ) {
                        androidx.compose.material3.Text(
                            text = uiState.toastMessage.orEmpty(),
                            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                        )
                    }
                }

            }
        }
    }
}

@Composable
private fun OpaqueRouteContainer(
    background: Color,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        content()
    }
}
