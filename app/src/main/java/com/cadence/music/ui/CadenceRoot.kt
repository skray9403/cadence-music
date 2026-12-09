package com.cadence.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.cadence.music.model.DockStyle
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

@OptIn(ExperimentalLayoutApi::class)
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
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -14f && !isScrollMorphed) {
                    isScrollMorphed = true
                } else if (available.y > 14f && isScrollMorphed) {
                    isScrollMorphed = false
                }
                return Offset.Zero
            }
        }
    }

    val bottomDockClearance = when {
        isExpandedWidth -> 24.dp
        imeVisible -> 16.dp
        uiState.preferences.dockStyle == DockStyle.SCROLL_MORPH -> 152.dp
        uiState.preferences.dockStyle == DockStyle.VINYL_NOTCH -> 144.dp
        else -> 104.dp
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
        color = surfaceBg
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                NavDisplay(
                    entries = navState.toDecoratedEntries(entryProvider),
                    onBack = navigator::goBack,
                    modifier = Modifier.fillMaxSize()
                )

                StatusBarProtection()

                AnimatedVisibility(
                    visible = !imeVisible,
                    enter = slideInVertically(motion.fastSpatial()) { it } + fadeIn(motion.fastEffects()),
                    exit = slideOutVertically(motion.fastSpatial()) { it } + fadeOut(motion.fastEffects()),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    CadenceBottomDock(
                        dockStyle = uiState.preferences.dockStyle,
                        currentRoute = navState.topLevelRoute,
                        track = uiState.currentTrack,
                        isPlaying = uiState.isPlaying,
                        progress = uiState.progress,
                        isScrollMorphed = isScrollMorphed && uiState.preferences.dockStyle == DockStyle.SCROLL_MORPH,
                        onSelectRoute = { route ->
                            isScrollMorphed = false
                            navigator.navigate(route)
                        },
                        onToggleMorph = { isScrollMorphed = !isScrollMorphed },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onOpenNowPlaying = { showNowPlaying = true }
                    )
                }
            }

            AnimatedVisibility(
                visible = !isExpandedWidth && showNowPlaying,
                enter = slideInVertically(motion.defaultSpatial()) { it },
                exit = slideOutVertically(motion.defaultSpatial()) { it }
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
                    onPlayTrack = viewModel::playTrack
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

@Composable
private fun StatusBarProtection() {
    val surface = MaterialTheme.colorScheme.surface
    val heightDp = with(LocalDensity.current) {
        (WindowInsets.statusBars.getTop(this) * 1.15f).toDp()
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(surface.copy(alpha = 0.45f), Color.Transparent)
                )
            )
    )
}
