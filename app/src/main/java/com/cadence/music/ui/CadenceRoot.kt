@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.cadence.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.cadence.music.model.PlayerUiState
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.playback.PlayerViewModel
import com.cadence.music.ui.components.CadenceBottomDock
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

@OptIn(ExperimentalLayoutApi::class)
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

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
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
        else -> navInset + 96.dp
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
                    onPlayTrack = viewModel::playTrack,
                    onDownloadTrack = viewModel::downloadTrack,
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
                )
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = surfaceBg,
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
                        .background(surfaceBg),
                ) {
                    NowPlayingSheet(
                        uiState = uiState,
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
                    )
                }
            }
        } else {
            val hasSong = uiState.currentTrack != null
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize().background(surfaceBg)) {
                    // Permanently mounted NavDisplay (never remounted when Now Playing opens)
                    NavDisplay(
                        entries = navState.toDecoratedEntries(entryProvider),
                        onBack = navigator::goBack,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Pear Music scroll-edge dissolves under status bar and behind bottom chrome
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(statusInset + 22.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(surfaceBg, surfaceBg.copy(alpha = 0.85f), Color.Transparent),
                                ),
                            ),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(navInset + 110.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, surfaceBg.copy(alpha = 0.35f), surfaceBg.copy(alpha = 0.60f)),
                                ),
                            ),
                    )

                    // Exact Pear Music AnimatedContent morph: MiniPlayer pill <-> Full-screen Now Playing
                    AnimatedContent(
                        targetState = showNowPlaying && hasSong,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) },
                        label = "pearNowPlaying",
                    ) { open ->
                        val boundsSpec = spring<Rect>(dampingRatio = 0.86f, stiffness = 360f)
                        val view = LocalView.current
                        val density = LocalDensity.current
                        val deviceCornerDp = remember(view, density) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val r = view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
                                if (r > 0) with(density) { r.toDp() } else 44.dp
                            } else 36.dp
                        }
                        val container = Modifier.sharedBounds(
                            rememberSharedContentState("np-container"),
                            animatedVisibilityScope = this@AnimatedContent,
                            boundsTransform = { _, _ -> boundsSpec },
                            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(deviceCornerDp)),
                        )
                        val art = Modifier.sharedElement(
                            rememberSharedContentState("np-art"),
                            animatedVisibilityScope = this@AnimatedContent,
                            boundsTransform = { _, _ -> boundsSpec },
                        )

                        if (open) {
                            NowPlayingSheet(
                                uiState = uiState,
                                isTabletop = isTabletop,
                                onDismiss = { showNowPlaying = false },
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
                                containerModifier = container,
                                artModifier = art,
                                shown = this@AnimatedContent.transition.targetState == EnterExitState.Visible,
                            )
                        } else if (!imeVisible) {
                            CadenceBottomDock(
                                currentRoute = navState.topLevelRoute,
                                track = uiState.currentTrack,
                                isPlaying = uiState.isPlaying,
                                progress = uiState.progress,
                                isScrollMorphed = false,
                                onSelectRoute = { route -> navigator.navigate(route) },
                                onToggleMorph = {},
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                onSkipPrevious = viewModel::skipPrevious,
                                onOpenNowPlaying = { showNowPlaying = true },
                                miniModifier = container,
                                miniArtModifier = art,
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
