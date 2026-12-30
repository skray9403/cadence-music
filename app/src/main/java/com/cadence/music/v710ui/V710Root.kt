package com.cadence.music.v710ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleTrack

/**
 * Ground-up Apple Music Android v7.1.0 Spec-Pure UI Root (`exp/v710-spec-pure`, Hybrid Upgrade):
 * - Preserves v710ui shell, Inter OFL typography, Light+Dark schemes, and exact MP4 curves
 * - Adds GPU-deferred progress-driven sheet morph (background scale 0.93f + dim scrim)
 * - Passes live artwork palette + adaptive width/tabletop state into Now Playing & chrome
 * - Adds Track Action Sheet + slide-in Settings sheet
 */
@Composable
fun V710SpecPureRoot(
    bridgeState: AppleBridgeUiState,
    bridgeActions: AppleBridgeActions,
    modifier: Modifier = Modifier,
    dynamicPrimary: Color? = null,
    dynamicSecondary: Color? = null,
    isExpandedWidth: Boolean = false,
    isTabletop: Boolean = false,
) {
    val isDark = isSystemInDarkTheme()
    val colors = if (isDark) V710Colors.Dark else V710Colors.Light

    var activeTab by remember { mutableStateOf(V710Tab.HOME) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var actionSheetTrack by remember { mutableStateOf<AppleTrack?>(null) }

    val sheetTarget = if (isPlayerExpanded && bridgeState.currentTrack != null) 1f else 0f
    val sheetProgress = remember { Animatable(0f) }
    LaunchedEffect(sheetTarget) {
        if (sheetTarget > 0.5f) {
            sheetProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(V710Motion.MiniExpandDurationMs, easing = V710Motion.MiniExpandEasing),
            )
        } else {
            sheetProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(V710Motion.SlideDurationMs),
            )
        }
    }

    BackHandler(
        enabled = actionSheetTrack != null ||
            showSettings ||
            isPlayerExpanded ||
            bridgeState.activeCollection != null ||
            activeTab != V710Tab.HOME,
    ) {
        when {
            actionSheetTrack != null -> actionSheetTrack = null
            showSettings -> showSettings = false
            isPlayerExpanded -> isPlayerExpanded = false
            bridgeState.activeCollection != null -> bridgeActions.onCloseCollection()
            activeTab != V710Tab.HOME -> activeTab = V710Tab.HOME
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val isTablet = isExpandedWidth || maxWidth >= 600.dp
        val bottomChromeClearance = if (bridgeState.currentTrack != null) 148.dp else 92.dp

        // Background App Shell with GPU-only scale/dim morph behind Now Playing
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = sheetProgress.value.coerceIn(0f, 1f)
                    val s = 1f - (0.07f * p)
                    scaleX = s
                    scaleY = s
                    shape = RoundedCornerShape((V710Dimens.RadiusSheet.toPx() * p).coerceAtLeast(0f))
                    clip = p > 0.001f
                }
                .background(colors.background),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isTablet) {
                    V710TabletSideRail(
                        activeTab = activeTab,
                        colors = colors,
                        onSelectTab = { tab ->
                            if (bridgeState.activeCollection != null) bridgeActions.onCloseCollection()
                            activeTab = tab
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    val activeCollection = bridgeState.activeCollection
                    if (activeCollection != null) {
                        V710CollectionDetailScreen(
                            detail = activeCollection,
                            state = bridgeState,
                            actions = bridgeActions,
                            colors = colors,
                            bottomPadding = bottomChromeClearance,
                            onBack = bridgeActions::onCloseCollection,
                        )
                    } else {
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                fadeIn(tween(V710Motion.CardNavDurationMs, easing = V710Motion.CardNavEasing)) togetherWith
                                    fadeOut(tween(V710Motion.NavAnimMs))
                            },
                            label = "v710_tab_content",
                        ) { tab ->
                            when (tab) {
                                V710Tab.HOME -> V710HomeScreen(
                                    state = bridgeState,
                                    actions = bridgeActions,
                                    colors = colors,
                                    bottomPadding = bottomChromeClearance,
                                    onOpenSettings = { showSettings = true },
                                )

                                V710Tab.NEW -> V710NewScreen(
                                    state = bridgeState,
                                    actions = bridgeActions,
                                    colors = colors,
                                    bottomPadding = bottomChromeClearance,
                                    onOpenSettings = { showSettings = true },
                                )

                                V710Tab.RADIO -> V710RadioScreen(
                                    state = bridgeState,
                                    actions = bridgeActions,
                                    colors = colors,
                                    bottomPadding = bottomChromeClearance,
                                    onOpenSettings = { showSettings = true },
                                )

                                V710Tab.LIBRARY -> V710LibraryScreen(
                                    state = bridgeState,
                                    actions = bridgeActions,
                                    colors = colors,
                                    bottomPadding = bottomChromeClearance,
                                    onOpenSettings = { showSettings = true },
                                )

                                V710Tab.SEARCH -> V710SearchScreen(
                                    state = bridgeState,
                                    actions = bridgeActions,
                                    colors = colors,
                                    bottomPadding = bottomChromeClearance,
                                    onOpenSettings = { showSettings = true },
                                )
                            }
                        }
                    }

                    // Floating Mini-Player + 4-Tab Nav Pill + Search FAB
                    if (!isTablet) {
                        V710BottomChrome(
                            currentTrack = bridgeState.currentTrack,
                            isPlaying = bridgeState.isPlaying,
                            activeTab = activeTab,
                            colors = colors,
                            onSelectTab = { tab ->
                                if (bridgeState.activeCollection != null) bridgeActions.onCloseCollection()
                                activeTab = tab
                            },
                            onExpandPlayer = { isPlayerExpanded = true },
                            onPlayPause = bridgeActions::onPlayPause,
                            onSkipNext = bridgeActions::onSkipNext,
                            onSkipPrevious = bridgeActions::onSkipPrevious,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    } else if (bridgeState.currentTrack != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 32.dp, vertical = 16.dp),
                        ) {
                            V710MiniPlayerPill(
                                track = bridgeState.currentTrack,
                                isPlaying = bridgeState.isPlaying,
                                colors = colors,
                                isTablet = true,
                                onClick = { isPlayerExpanded = true },
                                onPlayPause = bridgeActions::onPlayPause,
                                onSkipNext = bridgeActions::onSkipNext,
                                onSkipPrevious = bridgeActions::onSkipPrevious,
                            )
                        }
                    }
                }
            }

            // Dim overlay tied to sheetProgress without recomposing children
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = sheetProgress.value.coerceIn(0f, 1f) * 0.42f }
                    .background(Color.Black),
            )
        }

        // Full-Screen Now Playing Sheet (GPU-only translationY morph driven by 428ms live MP4 curve)
        if ((sheetProgress.value > 0.001f || isPlayerExpanded) && bridgeState.currentTrack != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = sheetProgress.value.coerceIn(0f, 1f)
                        translationY = (1f - p) * size.height
                    },
            ) {
                V710NowPlayingSheet(
                    state = bridgeState,
                    actions = bridgeActions,
                    colors = colors,
                    dynamicPrimary = dynamicPrimary,
                    dynamicSecondary = dynamicSecondary,
                    isExpandedWidth = isTablet,
                    isTabletop = isTabletop,
                    onDismiss = { isPlayerExpanded = false },
                    onOpenSettings = { showSettings = true },
                    onOpenTrackActions = { track -> actionSheetTrack = track },
                )
            }
        }

        // Track Action Sheet
        val pendingTrack = actionSheetTrack
        AnimatedVisibility(
            visible = pendingTrack != null,
            enter = fadeIn(tween(V710Motion.SheetSlideMs)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SlideDurationMs),
            ),
            exit = fadeOut(tween(V710Motion.SheetSlideMs)) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SheetSlideMs),
            ),
        ) {
            if (pendingTrack != null) {
                V710TrackActionSheet(
                    track = pendingTrack,
                    isFavorite = pendingTrack.id in bridgeState.favoriteTrackIds,
                    colors = colors,
                    onDismiss = { actionSheetTrack = null },
                    onPlayNext = { bridgeActions.onPlayNextInQueue(pendingTrack) },
                    onToggleFavorite = { bridgeActions.onToggleFavoriteTrack(pendingTrack) },
                    onOpenAlbum = {
                        bridgeActions.onOpenAlbumByTrack(pendingTrack)
                        isPlayerExpanded = false
                    },
                    onOpenArtist = {
                        bridgeActions.onOpenArtistByTrack(pendingTrack)
                        isPlayerExpanded = false
                    },
                    onStartRadio = { bridgeActions.onStartSongRadio(pendingTrack) },
                    onDownload = { bridgeActions.onDownloadTrack(pendingTrack) },
                    onOpenSettings = { showSettings = true },
                )
            }
        }

        // Audio & Playback Settings Bottom Sheet (slide + fade)
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(V710Motion.SheetSlideMs)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SlideDurationMs),
            ),
            exit = fadeOut(tween(V710Motion.SheetSlideMs)) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SheetSlideMs),
            ),
        ) {
            V710SettingsSheet(
                state = bridgeState,
                actions = bridgeActions,
                colors = colors,
                onDismiss = { showSettings = false },
            )
        }

        // Toast Banner
        val toast = bridgeState.toastMessage
        if (!toast.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(V710Dimens.RadiusPill))
                    .background(colors.materialBgThick)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = toast,
                    style = V710Typography.CardTitle,
                    color = colors.labelPrimary,
                )
            }
        }
    }
}
