package com.cadence.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.cadence.music.model.PlayerUiState
import com.cadence.music.playback.PlayerViewModel
import com.cadence.music.ui.components.CadenceBottomDock
import com.cadence.music.ui.components.PunchHoleOverlay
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
import com.cadence.music.ui.theme.LocalCadenceMotion

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun CadenceRoot(
    uiState: PlayerUiState,
    viewModel: PlayerViewModel,
    isExpandedWidth: Boolean,
    isTabletop: Boolean,
    onRequestAudioPermission: () -> Unit
) {
    val navState = rememberCadenceNavigationState(startRoute = LibraryRoute)
    val navigator = remember(navState) { CadenceNavigator(navState) }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var isScrollMorphed by rememberSaveable { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible

    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset.Zero
        }
    }

    val bottomDockClearance = when {
        isExpandedWidth -> 24.dp
        imeVisible -> 16.dp
        else -> 102.dp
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
                    onRequestPermission = onRequestAudioPermission
                )
            }
        }
        entry<AlbumsRoute> {
            OpaqueRouteContainer(surfaceBg) {
                AlbumsScreen(
                    albums = uiState.albums,
                    scrollConnection = scrollConnection,
                    bottomInsetPadding = bottomDockClearance,
                    onSelectAlbum = { albumId -> navigator.navigate(AlbumDetailRoute(albumId)) }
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
                    onPlayTrack = viewModel::playTrack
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
                    onPlayTrack = viewModel::playTrack
                )
            }
        }
        entry<SettingsRoute> {
            OpaqueRouteContainer(surfaceBg) {
                SettingsScreen(
                    preferences = uiState.preferences,
                    bottomInsetPadding = bottomDockClearance,
                    onBack = navigator::goBack,
                    onSelectDockStyle = viewModel::setDockStyle,
                    onSelectPunchHoleMode = viewModel::setPunchHoleMode,
                    onSelectMotionPreset = viewModel::setMotionPreset,
                    onSelectThemePreference = viewModel::setThemePreference,
                    onToggleDynamicColor = viewModel::setDynamicColor
                )
            }
        }
    }

    val motion = LocalCadenceMotion.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Black
    ) {
        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    CADENCE_TOP_LEVEL_DESTINATIONS.forEach { dest ->
                        NavigationRailItem(
                            selected = navState.topLevelRoute == dest.route,
                            onClick = { navigator.navigate(dest.route) },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavDisplay(
                        entries = navState.toDecoratedEntries(entryProvider),
                        onBack = navigator::goBack
                    )
                }
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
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
                        onPlayTrack = viewModel::playTrack
                    )
                }
            }
        } else {
            val morphSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 360f)
            val bgScale by animateFloatAsState(
                targetValue = if (showNowPlaying) 0.93f else 1f,
                animationSpec = morphSpring,
                label = "bgScale"
            )
            val bgAlpha by animateFloatAsState(
                targetValue = if (showNowPlaying) 0.45f else 1f,
                animationSpec = morphSpring,
                label = "bgAlpha"
            )
            val bgCorner by animateDpAsState(
                targetValue = if (showNowPlaying) 28.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f),
                label = "bgCorner"
            )

            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                val sharedScope = this
                Box(modifier = Modifier.fillMaxSize()) {
                    // Permanently mounted NavDisplay (never remounted when Now Playing opens!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = bgScale
                                scaleY = bgScale
                                alpha = bgAlpha
                                clip = bgCorner > 0.dp
                                shape = RoundedCornerShape(bgCorner)
                            }
                    ) {
                        NavDisplay(
                            entries = navState.toDecoratedEntries(entryProvider),
                            onBack = navigator::goBack,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Floating 3-island dock (participates in sharedElement morph when visible)
                    AnimatedVisibility(
                        visible = !imeVisible && !showNowPlaying,
                        enter = fadeIn(motion.fastEffects()),
                        exit = fadeOut(motion.fastEffects()),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        CadenceBottomDock(
                            dockStyle = uiState.preferences.dockStyle,
                            currentRoute = navState.topLevelRoute,
                            track = uiState.currentTrack,
                            isPlaying = uiState.isPlaying,
                            progress = uiState.progress,
                            isScrollMorphed = isScrollMorphed,
                            onSelectRoute = { route -> navigator.navigate(route) },
                            onToggleMorph = { isScrollMorphed = !isScrollMorphed },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onOpenNowPlaying = { showNowPlaying = true },
                            sharedTransitionScope = sharedScope,
                            animatedVisibilityScope = this
                        )
                    }

                    // Full-screen Now Playing overlay (silky spring morph + shared artwork/title)
                    AnimatedVisibility(
                        visible = showNowPlaying,
                        enter = slideInVertically(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f)
                        ) { it / 6 } + fadeIn(spring(stiffness = 500f)),
                        exit = slideOutVertically(
                            animationSpec = spring(dampingRatio = 0.90f, stiffness = 380f)
                        ) { it / 5 } + fadeOut(spring(stiffness = 520f))
                    ) {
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
                            sharedTransitionScope = sharedScope,
                            animatedVisibilityScope = this
                        )
                    }

                    PunchHoleOverlay(
                        mode = uiState.preferences.punchHoleMode,
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        progress = uiState.progress,
                        lyricLine = uiState.activeLyricLine,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onOpenNowPlaying = { showNowPlaying = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun OpaqueRouteContainer(
    background: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {
        content()
    }
}
