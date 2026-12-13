package com.cadence.music.ui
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.lerp
import com.cadence.music.ui.components.rememberPearArtworkPalette
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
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
import com.cadence.music.model.RecentSearchEntry
import androidx.compose.runtime.CompositionLocalProvider
import com.cadence.music.download.LocalMusicDlActions
import com.cadence.music.download.MusicDlActions
import com.cadence.music.playback.PlayerViewModel
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.transformations
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.CadenceBottomDock
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.TrimBlackBarsTransformation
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
import com.cadence.music.ui.screens.LibraryScreen
import com.cadence.music.ui.screens.NowPlayingSheet
import com.cadence.music.ui.screens.SearchScreen
import com.cadence.music.ui.screens.SettingsScreen
import com.cadence.music.ui.screens.YtCollectionDetailScreen
import com.cadence.music.ui.theme.LocalCadenceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch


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

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var activeAlbumDetailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Syncotube-style continuous sheet progress: 0f = collapsed miniplayer, 1f = expanded Now Playing
    val sheetProgress = remember { Animatable(0f) }
    val sheetSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 660f) }
    var miniBounds by remember { mutableStateOf(Rect.Zero) }
    var miniArtBounds by remember { mutableStateOf(Rect.Zero) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }

    // Pre-warm BOTH exact Now Playing card (1080px) & backdrop (544px) with matching cache keys so opening never reloads
    val prewarmContext = LocalContext.current
    LaunchedEffect(uiState.currentTrack?.artUri, uiState.currentTrack?.paletteKey, uiState.currentTrack?.motionPosterUrl) {
        val t = uiState.currentTrack ?: return@LaunchedEffect
        val artData: Any = t.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(t.paletteKey)
        val loader = SingletonImageLoader.get(prewarmContext)
        val cardKey = "cadence_np_card_$artData"
        loader.enqueue(
            ImageRequest.Builder(prewarmContext)
                .data(artData)
                .size(1080)
                .memoryCacheKey(cardKey)
                .transformations(TrimBlackBarsTransformation())
                .build(),
        )
        com.cadence.music.catalog.AppleMusicMatcher.getPreviewFrameUrl(t.motionPosterUrl)?.let { previewUrl ->
            val previewKey = "cadence_np_motion_preview_$previewUrl"
            loader.enqueue(
                ImageRequest.Builder(prewarmContext)
                    .data(previewUrl)
                    .size(1080)
                    .memoryCacheKey(previewKey)
                    .build(),
            )
        }
        val bgKey = "cadence_np_bg_${artData}_0.068"
        loader.enqueue(
            ImageRequest.Builder(prewarmContext)
                .data(artData)
                .size(544)
                .memoryCacheKey(bgKey)
                .transformations(
                    TrimBlackBarsTransformation(),
                    ProgressiveArtTransformation(0.76f, blurFraction = 0.068f),
                )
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

    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset.Zero
        }
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomDockClearance = when {
        isExpandedWidth -> 24.dp
        imeVisible -> 16.dp
        else -> navInset + 92.dp
    }

    val musicDlActions = remember(viewModel) {
        MusicDlActions(
            onDownloadFromUrl = viewModel::downloadFromUrl,
            onDownloadAllTracks = viewModel::downloadAllTracks,
            onCancelDownload = viewModel::cancelQueuedDownload,
            onRetryDownload = viewModel::retryQueuedDownload,
            onClearCompleted = viewModel::clearCompletedDownloads,
            onToggleAutoDownloadOnPlay = viewModel::setAutoDownloadOnPlay,
            onToggleExportToMusicFolder = viewModel::setExportDownloadsToMusicFolder,
        )
    }
    val surfaceBg = MaterialTheme.colorScheme.surface
    CompositionLocalProvider(LocalMusicDlActions provides musicDlActions) {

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
                    onTogglePinCollection = viewModel::togglePinCollection,
                    onPlayNext = viewModel::playNextInQueue,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                    onSelectHomeChip = viewModel::selectHomeChip,
                    onLoadMoreHome = viewModel::loadMoreHomeShelves,
                )
            }
        }
        entry<AlbumsRoute> {
            OpaqueRouteContainer(surfaceBg) {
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
                        viewModel.recordRecentSearch(
                            RecentSearchEntry(
                                type = "SONG",
                                targetId = track.ytVideoId ?: track.id.toString(),
                                title = track.title,
                                subtitle = "Song · ${track.artist}",
                                artUri = track.artUri,
                            ),
                        )
                        viewModel.playTrack(track)
                        expandPlayer()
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
        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                        NavigationRailItem(
                            selected = navState.topLevelRoute == dest.route,
                            onClick = { navigator.navigate(dest.route) },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) },
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavDisplay(
                        entries = navState.toDecoratedEntries(entryProvider),
                        onBack = navigator::goBack,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .background(Color.Black),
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
                    )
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
            val activeDockPage by remember {
                derivedStateOf { if (pagerState.currentPage + pagerState.currentPageOffsetFraction >= 0.5f) 1 else 0 }
            }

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

            // Back from Albums tab returns smoothly to Library instead of exiting the app
            BackHandler(
                enabled = pagerState.currentPage == 1 && !isSearchActive && !showSettings && activeAlbumDetailId == null && uiState.activeYtCollection == null && !isPlayerExpanded,
            ) {
                scope.launch { pagerState.animateScrollToPage(0, animationSpec = motion.defaultSpatial()) }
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
                    .onGloballyPositioned { coords ->
                        val r = coords.boundsInRoot()
                        if (r.width > 0f && r.height > 0f) rootBounds = r
                    },
            ) {
                val bgSheetShape = remember { RoundedCornerShape(24.dp) }
                val playerSheetShape = remember { RoundedCornerShape(32.dp) }
                // Layer 0: 2-Tab Swipeable HorizontalPager (Library <-> Albums)
                val bgHiddenForA11y = isPlayerVisible || isSearchActive || uiState.activeYtCollection != null || activeAlbumDetailId != null
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (bgHiddenForA11y) Modifier.semantics { invisibleToUser() } else Modifier)
                        .graphicsLayer {
                            val p = sheetProgress.value.coerceIn(0f, 1f)
                            val sScale = 1f - 0.055f * p
                            scaleX = sScale
                            scaleY = sScale
                            shape = bgSheetShape
                            clip = p > 0.005f
                        },
                    userScrollEnabled = !isSearchActive && activeAlbumDetailId == null && !showSettings && !hasYtDetail && isPlayerSettledCollapsed,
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
                                    scope.launch { pagerState.animateScrollToPage(1, animationSpec = motion.defaultSpatial()) }
                                },
                                onOpenSettings = { showSettings = true },
                                onRequestPermission = onRequestAudioPermission,
                                onDownloadTrack = viewModel::downloadTrack,
                                onOpenYtCollection = viewModel::openYtCollection,
                                onRefreshYouTube = viewModel::refreshYouTubeHome,
                    onTogglePinCollection = viewModel::togglePinCollection,
                    onPlayNext = viewModel::playNextInQueue,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onImportPlaylistUrl = viewModel::importPlaylistFromUrl,
                    onSelectHomeChip = viewModel::selectHomeChip,
                    onLoadMoreHome = viewModel::loadMoreHomeShelves,
                            )
                        }
                        else -> OpaqueRouteContainer(surfaceBg) {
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

                // Layer 1: Detail overlays with fluid M3E spatial enter/exit transitions + 1:1 Predictive Back peel
                var renderedAlbumDetailId by remember { mutableStateOf(activeAlbumDetailId) }
                if (activeAlbumDetailId != null) {
                    renderedAlbumDetailId = activeAlbumDetailId
                }
                AnimatedVisibility(
                    visible = activeAlbumDetailId != null,
                    enter = fadeIn(tween(220)) + slideInHorizontally(motion.defaultSpatial()) { it / 6 } + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(tween(210)) + slideOutHorizontally(motion.defaultSpatial()) { it / 5 } + scaleOut(targetScale = 0.92f, animationSpec = motion.defaultSpatial()),
                ) {
                    (activeAlbumDetailId ?: renderedAlbumDetailId)?.let { albId ->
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

                var renderedYtCollection by remember { mutableStateOf(uiState.activeYtCollection) }
                if (uiState.activeYtCollection != null) {
                    renderedYtCollection = uiState.activeYtCollection
                }
                AnimatedVisibility(
                    visible = hasYtDetail,
                    enter = fadeIn(tween(220)) + slideInHorizontally(motion.defaultSpatial()) { it / 6 } + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(tween(210)) + slideOutHorizontally(motion.defaultSpatial()) { it / 5 } + scaleOut(targetScale = 0.92f, animationSpec = motion.defaultSpatial()),
                ) {
                    (uiState.activeYtCollection ?: renderedYtCollection)?.let { detail ->
                        PredictiveBackContainer(
                            enabled = !isSearchActive && !showSettings && !isPlayerExpanded,
                            onBack = viewModel::closeYtCollection,
                        ) {
                            OpaqueRouteContainer(surfaceBg) {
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

                // Search always renders ABOVE detail overlays with fluid spring enter/exit + 1:1 Predictive Back
                AnimatedVisibility(
                    visible = isSearchActive,
                    enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()) + slideInVertically(motion.defaultSpatial()) { it / 16 },
                    exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.93f, animationSpec = motion.defaultSpatial()) + slideOutVertically(motion.defaultSpatial()) { it / 12 },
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
                                    viewModel.recordRecentSearch(
                                        RecentSearchEntry(
                                            type = "SONG",
                                            targetId = track.ytVideoId ?: track.id.toString(),
                                            title = track.title,
                                            subtitle = "Song · ${track.artist}",
                                            artUri = track.artUri,
                                        ),
                                    )
                                    viewModel.playTrack(track)
                                    isSearchActive = false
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
                                onRecordRecentSearch = viewModel::recordRecentSearch,
                                onRemoveSearchHistory = viewModel::removeSearchHistory,
                                onClearSearchHistory = viewModel::clearSearchHistory,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSettings,
                    enter = fadeIn(tween(220)) + slideInHorizontally(motion.defaultSpatial()) { it / 6 } + scaleIn(initialScale = 0.95f, animationSpec = motion.defaultSpatial()),
                    exit = fadeOut(tween(210)) + slideOutHorizontally(motion.defaultSpatial()) { it / 5 } + scaleOut(targetScale = 0.92f, animationSpec = motion.defaultSpatial()),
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

                // Layer 2: Floating 2-Tab Dock + MiniPlayer (stays mounted at destination, cross-dissolves cleanly in draw phase)
                AnimatedVisibility(
                    visible = !showSettings && activeAlbumDetailId == null,
                    enter = slideInVertically(motion.defaultSpatial()) { it / 2 } + fadeIn(motion.fastEffects()),
                    exit = slideOutVertically(motion.fastSpatial()) { it / 2 } + fadeOut(motion.fastEffects()),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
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
                            scope.launch { pagerState.animateScrollToPage(idx, animationSpec = motion.defaultSpatial()) }
                        },
                        onOpenSearch = {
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
                        hideMiniArt = false,
                        onDragExpandDelta = { dy ->
                            scope.launch {
                                val next = (sheetProgress.value - (dy * 1.12f) / dragSpanPx).coerceIn(0f, 1f)
                                sheetProgress.snapTo(next)
                            }
                        },
                        onDragExpandEnd = { velocityUp ->
                            scope.launch {
                                val target = when {
                                    velocityUp > 200f -> 1f
                                    velocityUp < -200f -> 0f
                                    sheetProgress.value > 0.22f -> 1f
                                    else -> 0f
                                }
                                val initVel = (velocityUp / dragSpanPx).coerceIn(-10f, 10f)
                                sheetProgress.animateTo(target, sheetSpring, initialVelocity = initVel)
                            }
                        },
                        miniAlpha = 1f,
                        modifier = Modifier.graphicsLayer {
                            val p = sheetProgress.value.coerceIn(0f, 1f)
                            alpha = (1f - p * 3.2f).coerceIn(0f, 1f)
                        },
                    )
                }

                // Layer 2.5: Soft backdrop scrim so underlying Library/Albums recedes smoothly as Now Playing rises
                if (isPlayerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (sheetProgress.value.coerceIn(0f, 1f) * 0.42f)
                            }
                            .background(Color.Black),
                    )
                }


                // Layer 3: Two-phase GPU morph — full width in top half (p >= 0.5), contracts width & height into miniplayer pill in bottom half (p < 0.5)
                if (isPlayerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = sheetProgress.value.coerceIn(0f, 1f)
                                val hasMini = miniBounds != Rect.Zero && miniBounds.width > 0f && miniBounds.height > 0f
                                val settled = p >= 0.995f
                                if (hasMini && !settled) {
                                    val mLeft = (miniBounds.left - rootBounds.left).coerceIn(0f, size.width)
                                    val mTop = (miniBounds.top - rootBounds.top).coerceIn(0f, size.height)
                                    val mRight = (miniBounds.right - rootBounds.left).coerceIn(mLeft, size.width)
                                    val mBottom = (miniBounds.bottom - rootBounds.top).coerceIn(mTop, size.height)

                                    // Top half (p >= 0.5): keep full screen width; Bottom half (p < 0.5): smoothly contract into miniplayer width
                                    val hT = ((0.5f - p) / 0.5f).coerceIn(0f, 1f)
                                    val hEase = hT * hT * (3f - 2f * hT)
                                    val left = mLeft * hEase
                                    val right = size.width - (size.width - mRight) * hEase
                                    val top = (1f - p) * mTop
                                    val bottom = size.height - (size.height - mBottom) * (1f - p)

                                    val midRadius = 28.dp.toPx()
                                    val miniRadius = ((mBottom - mTop) * 0.5f).coerceAtLeast(midRadius)
                                    val radius = if (p >= 0.5f) {
                                        val topT = ((1f - p) / 0.5f).coerceIn(0f, 1f)
                                        midRadius * topT
                                    } else {
                                        midRadius + (miniRadius - midRadius) * hEase
                                    }

                                    shape = MiniMorphShape(left, top, right, bottom, radius)
                                    clip = true
                                    alpha = (p / 0.16f).coerceIn(0f, 1f)
                                } else if (!hasMini && !settled) {
                                    translationY = (1f - p) * size.height
                                    shape = playerSheetShape
                                    clip = true
                                    alpha = 1f
                                } else {
                                    translationY = 0f
                                    clip = false
                                    alpha = 1f
                                }
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = sheetProgress.value.coerceIn(0f, 1f)
                                    val hasMini = miniBounds != Rect.Zero && miniBounds.width > 0f && miniBounds.height > 0f
                                    if (hasMini && p < 0.995f) {
                                        val mTop = (miniBounds.top - rootBounds.top).coerceIn(0f, size.height)
                                        val hT = ((0.5f - p) / 0.5f).coerceIn(0f, 1f)
                                        val hEase = hT * hT * (3f - 2f * hT)
                                        val sc = 1f - 0.06f * hEase
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                                        scaleX = sc
                                        scaleY = sc
                                        translationY = (1f - p) * mTop
                                    } else {
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationY = 0f
                                    }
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
                            artModifier = Modifier,
                            shown = isPlayerSettled,
                            onDragCollapseDelta = { dy ->
                                scope.launch {
                                    val next = (sheetProgress.value - (dy * 1.12f) / dragSpanPx).coerceIn(0f, 1f)
                                    sheetProgress.snapTo(next)
                                }
                            },
                            onDragCollapseEnd = { velocityUp ->
                                scope.launch {
                                    val target = when {
                                        velocityUp < -190f -> 0f
                                        velocityUp > 190f -> 1f
                                        sheetProgress.value < 0.78f -> 0f
                                        else -> 1f
                                    }
                                    val initVel = (velocityUp / dragSpanPx).coerceIn(-10f, 10f)
                                    sheetProgress.animateTo(target, sheetSpring, initialVelocity = initVel)
                                }
                            },
                        )
                        }
                    }
                }


                // Top Capsule Toast Pill (Apple Music style)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !uiState.toastMessage.isNullOrBlank(),
                    enter = androidx.compose.animation.fadeIn(tween(180)) + androidx.compose.animation.slideInVertically { -it },
                    exit = androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 10.dp),
                ) {
                    androidx.compose.material3.Surface(
                        color = Color(0xFF1E1E24).copy(alpha = 0.94f),
                        shape = CircleShape,
                        shadowElevation = 10.dp,
                    ) {
                        androidx.compose.material3.Text(
                            text = uiState.toastMessage.orEmpty(),
                            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                            color = Color.White,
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

private data class MiniMorphShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val radius: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val l = left.coerceIn(0f, size.width)
        val t = top.coerceIn(0f, size.height)
        val r = right.coerceIn(l, size.width)
        val b = bottom.coerceIn(t, size.height)
        return Outline.Rounded(
            RoundRect(
                left = l,
                top = t,
                right = r,
                bottom = b,
                cornerRadius = CornerRadius(radius, radius),
            ),
        )
    }
}
