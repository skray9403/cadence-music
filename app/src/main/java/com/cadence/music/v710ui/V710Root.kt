package com.cadence.music.v710ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleTrack
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * GPU-phase shared-element artwork morph coordinator between V710MiniPlayerPill and V710NowPlayingSheet.
 * Uses plain mutable bounds updated in onGloballyPositioned + deferred progress lambda so zero root
 * recompositions occur during sheet expansion or 1:1 finger drag-to-dismiss.
 */
@Stable
internal class V710MorphCoordinator(
    val progressProvider: () -> Float,
) {
    var rootHeightPx: Float = 0f
    var miniPillRect: Rect = Rect.Zero
    var miniArtRect: Rect = Rect.Zero
    var expandedArtRect: Rect = Rect.Zero
    var expandedIsFullBleed: Boolean = true
    var isArtworkModeActive: Boolean = true
    var onExpandDragStart: () -> Unit = {}
    var onExpandDragDelta: (Float) -> Unit = {}
    var onExpandDragEnd: (Float) -> Unit = {}
    var onExpandDragCancel: () -> Unit = {}

    fun isContainerMorphActive(progress: Float = progressProvider()): Boolean {
        val p = progress.coerceIn(0f, 1f)
        return p > 0.005f && p < 0.995f && miniPillRect.width > 1f
    }

    fun isMorphActive(progress: Float = progressProvider()): Boolean {
        val p = progress.coerceIn(0f, 1f)
        return isArtworkModeActive && p > 0.005f && p < 0.995f && miniArtRect.width > 1f && expandedArtRect.width > 1f
    }

    fun miniPillAlpha(): Float {
        val p = progressProvider().coerceIn(0f, 1f)
        return (1f - (p / 0.22f)).coerceIn(0f, 1f)
    }
    fun miniArtAlpha(): Float = 1f
    fun expandedArtAlpha(): Float = 1f
}

private class V710MorphRectShape(
    private val left: Float,
    private val top: Float,
    private val right: Float,
    private val bottom: Float,
    private val radiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = CornerRadius(radiusPx, radiusPx)
        return Outline.Rounded(RoundRect(left, top, right, bottom, r, r, r, r))
    }
}

internal val LocalV710MorphCoordinator = compositionLocalOf<V710MorphCoordinator?> { null }

/**
 * Ground-up Apple Music Android v7.1.0 Spec-Pure UI Root (10/10 Overhaul):
 * - Preserves tab scroll state via `SaveableStateHolder` (eliminates `AnimatedContent` 250ms teardown spikes)
 * - Uses `derivedStateOf` for Now Playing mount gate so `sheetProgress` never recomposes root
 * - Passes `sheetProgress` into `V710NowPlayingSheet` so full-surface drag smoothly scales background 0.93 -> 1.0
 * - Wires `onOpenTrackActions` to EVERY tab & detail screen + `V710AudioOutputSheet` for Cast/AirPlay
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
    val tabStateHolder = rememberSaveableStateHolder()
    val tabBackStacks = rememberV710TabBackStacks()
    val isChromeBlurEnabled = HazeDefaults.blurEnabled()
    val chromeHazeState = rememberHazeState(blurEnabled = isChromeBlurEnabled)

    var activeTab by remember { mutableStateOf(V710Tab.HOME) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAudioOutput by remember { mutableStateOf(false) }
    var actionSheetTrack by remember { mutableStateOf<AppleTrack?>(null) }

    val scope = rememberCoroutineScope()
    val sheetTarget = if (isPlayerExpanded && bridgeState.currentTrack != null) 1f else 0f
    val sheetProgress = remember { Animatable(0f) }
    val landingDip = remember { Animatable(0f) }
    val isSheetDragging = remember { mutableStateOf(false) }
    val liveSheetDragProgress = remember { mutableFloatStateOf(0f) }
    val pendingExpandVelocity = remember { mutableFloatStateOf(0f) }
    val readSheetProgress: () -> Float = {
        if (isSheetDragging.value) liveSheetDragProgress.floatValue else sheetProgress.value
    }
    val morphCoordinator = remember { V710MorphCoordinator(readSheetProgress) }
    morphCoordinator.onExpandDragStart = {
        liveSheetDragProgress.floatValue = sheetProgress.value
        isSheetDragging.value = true
    }
    morphCoordinator.onExpandDragDelta = { deltaY ->
        val travelPx = morphCoordinator.miniPillRect.top
            .takeIf { it > 1f }
            ?: (morphCoordinator.rootHeightPx * 0.72f).coerceAtLeast(1f)
        liveSheetDragProgress.floatValue =
            (liveSheetDragProgress.floatValue - deltaY / travelPx).coerceIn(0f, 1f)
    }
    morphCoordinator.onExpandDragEnd = { velocityY ->
        val finalProgress = liveSheetDragProgress.floatValue
        val travelPx = morphCoordinator.miniPillRect.top
            .takeIf { it > 1f }
            ?: (morphCoordinator.rootHeightPx * 0.72f).coerceAtLeast(1f)
        val normVelocity = (-velocityY / travelPx).coerceIn(-6f, 6f)
        val projected = finalProgress + normVelocity * 0.16f
        val shouldExpand = projected > 0.26f || velocityY < -900f
        scope.launch {
            sheetProgress.snapTo(finalProgress)
            isSheetDragging.value = false
            if (shouldExpand) {
                pendingExpandVelocity.floatValue = normVelocity
                if (isPlayerExpanded) {
                    sheetProgress.animateTo(
                        targetValue = 1f,
                        initialVelocity = normVelocity,
                        animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
                    )
                } else {
                    isPlayerExpanded = true
                }
            } else {
                sheetProgress.animateTo(
                    targetValue = 0f,
                    initialVelocity = normVelocity,
                    animationSpec = spring(dampingRatio = 1.0f, stiffness = 420f),
                )
                if (finalProgress > 0.12f) {
                    landingDip.snapTo(6f)
                    landingDip.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 420f))
                }
            }
        }
    }
    morphCoordinator.onExpandDragCancel = {
        val finalProgress = liveSheetDragProgress.floatValue
        scope.launch {
            sheetProgress.snapTo(finalProgress)
            isSheetDragging.value = false
            sheetProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 420f),
            )
        }
    }
    LaunchedEffect(sheetTarget) {
        if (sheetTarget > 0.5f) {
            val initVel = pendingExpandVelocity.floatValue
            pendingExpandVelocity.floatValue = 0f
            sheetProgress.animateTo(
                targetValue = 1f,
                initialVelocity = initVel,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 360f),
            )
        } else {
            pendingExpandVelocity.floatValue = 0f
            val wasExpanded = sheetProgress.value > 0.15f
            sheetProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 420f),
            )
            if (wasExpanded) {
                landingDip.snapTo(8f)
                landingDip.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
            }
        }
    }

    // Derived mount flag avoids root composition read of sheetProgress.value on every animation frame
    val sheetProgressActive by remember {
        derivedStateOf { sheetProgress.value > 0.001f }
    }
    val mountPlayerSheet = isSheetDragging.value || isPlayerExpanded || sheetProgressActive

    BackHandler(
        enabled = actionSheetTrack != null ||
            showAudioOutput ||
            showSettings ||
            isPlayerExpanded ||
            bridgeState.activeCollection != null ||
            tabBackStacks.canPop(activeTab) ||
            activeTab != V710Tab.HOME,
    ) {
        when {
            actionSheetTrack != null -> actionSheetTrack = null
            showAudioOutput -> showAudioOutput = false
            showSettings -> showSettings = false
            isPlayerExpanded -> isPlayerExpanded = false
            bridgeState.activeCollection != null -> bridgeActions.onCloseCollection()
            tabBackStacks.pop(activeTab) -> Unit
            activeTab != V710Tab.HOME -> activeTab = V710Tab.HOME
        }
    }

    CompositionLocalProvider(LocalV710MorphCoordinator provides morphCoordinator) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val density = LocalDensity.current
        morphCoordinator.rootHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val isTablet = isExpandedWidth || maxWidth >= 600.dp
        val bottomChromeClearance = if (bridgeState.currentTrack != null) 140.dp else 88.dp

        // Background App Shell with GPU-only scale/dim morph coupled to live sheetProgress
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = readSheetProgress().coerceIn(0f, 1f)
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
                            if (tab == activeTab) tabBackStacks.popToRoot(tab) else activeTab = tab
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .hazeSource(state = chromeHazeState),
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
                            onOpenTrackActions = { track -> actionSheetTrack = track },
                        )
                    } else {
                        Crossfade(
                            targetState = activeTab,
                            animationSpec = tween(V710Motion.NavAnimMs, easing = V710Motion.CardNavEasing),
                            label = "v710_tab_crossfade",
                        ) { tab ->
                            tabStateHolder.SaveableStateProvider(key = tab.name) {
                                val currentRoute = tabBackStacks.current(tab)
                                when (currentRoute) {
                                    V710Route.TabRoot -> when (tab) {
                                        V710Tab.HOME -> V710HomeScreen(
                                            state = bridgeState,
                                            actions = bridgeActions,
                                            colors = colors,
                                            bottomPadding = bottomChromeClearance,
                                            onOpenSettings = { showSettings = true },
                                            onOpenTrackActions = { track -> actionSheetTrack = track },
                                            onNavigate = { route -> tabBackStacks.push(tab, route) },
                                        )

                                        V710Tab.NEW -> V710NewScreen(
                                            state = bridgeState,
                                            actions = bridgeActions,
                                            colors = colors,
                                            bottomPadding = bottomChromeClearance,
                                            onOpenSettings = { showSettings = true },
                                            onOpenTrackActions = { track -> actionSheetTrack = track },
                                            onNavigate = { route -> tabBackStacks.push(tab, route) },
                                        )

                                        V710Tab.RADIO -> V710RadioScreen(
                                            state = bridgeState,
                                            actions = bridgeActions,
                                            colors = colors,
                                            bottomPadding = bottomChromeClearance,
                                            onOpenSettings = { showSettings = true },
                                            onOpenTrackActions = { track -> actionSheetTrack = track },
                                            onNavigate = { route -> tabBackStacks.push(tab, route) },
                                        )

                                        V710Tab.LIBRARY -> V710LibraryScreen(
                                            state = bridgeState,
                                            actions = bridgeActions,
                                            colors = colors,
                                            bottomPadding = bottomChromeClearance,
                                            onOpenSettings = { showSettings = true },
                                            onOpenTrackActions = { track -> actionSheetTrack = track },
                                            onNavigate = { route -> tabBackStacks.push(tab, route) },
                                        )

                                        V710Tab.SEARCH -> V710SearchScreen(
                                            state = bridgeState,
                                            actions = bridgeActions,
                                            colors = colors,
                                            bottomPadding = bottomChromeClearance,
                                            onOpenSettings = { showSettings = true },
                                            onOpenTrackActions = { track -> actionSheetTrack = track },
                                            onNavigate = { route -> tabBackStacks.push(tab, route) },
                                        )
                                    }

                                    V710Route.RecentlyPlayed -> V710RecentlyPlayedScreen(
                                        state = bridgeState,
                                        actions = bridgeActions,
                                        colors = colors,
                                        bottomPadding = bottomChromeClearance,
                                        onBack = { tabBackStacks.pop(tab) },
                                        onOpenTrackActions = { track -> actionSheetTrack = track },
                                    )

                                    is V710Route.NewSectionDetail -> V710NewSectionDetailScreen(
                                        title = currentRoute.title,
                                        state = bridgeState,
                                        actions = bridgeActions,
                                        colors = colors,
                                        bottomPadding = bottomChromeClearance,
                                        onBack = { tabBackStacks.pop(tab) },
                                        onOpenTrackActions = { track -> actionSheetTrack = track },
                                    )

                                    is V710Route.RadioSchedule -> V710RadioScheduleScreen(
                                        stationName = currentRoute.stationName,
                                        query = currentRoute.query,
                                        accentHex = currentRoute.accentHex,
                                        actions = bridgeActions,
                                        colors = colors,
                                        bottomPadding = bottomChromeClearance,
                                        onBack = { tabBackStacks.pop(tab) },
                                    )

                                    is V710Route.LibraryCategory -> V710LibraryCategoryDetailScreen(
                                        category = currentRoute.category,
                                        state = bridgeState,
                                        actions = bridgeActions,
                                        colors = colors,
                                        bottomPadding = bottomChromeClearance,
                                        onBack = { tabBackStacks.pop(tab) },
                                        onOpenTrackActions = { track -> actionSheetTrack = track },
                                    )

                                    is V710Route.SearchCategoryHub -> V710SearchCategoryHubScreen(
                                        title = currentRoute.title,
                                        accentStartHex = currentRoute.accentStartHex,
                                        accentEndHex = currentRoute.accentEndHex,
                                        state = bridgeState,
                                        actions = bridgeActions,
                                        colors = colors,
                                        bottomPadding = bottomChromeClearance,
                                        onBack = { tabBackStacks.pop(tab) },
                                        onOpenTrackActions = { track -> actionSheetTrack = track },
                                    )
                                }
                            }
                        }
                    }

                    }

                    // Floating Live-Blur Mini-Player + 5-Tab Pill (Android 12+ RenderEffect via Haze)
                    val activeHaze = if (isChromeBlurEnabled) chromeHazeState else null
                    if (!isTablet) {
                        V710BottomChrome(
                            currentTrack = bridgeState.currentTrack,
                            isPlaying = bridgeState.isPlaying,
                            activeTab = activeTab,
                            colors = colors,
                            onSelectTab = { tab ->
                                if (bridgeState.activeCollection != null) bridgeActions.onCloseCollection()
                                if (tab == activeTab) tabBackStacks.popToRoot(tab) else activeTab = tab
                            },
                            onExpandPlayer = { isPlayerExpanded = true },
                            onPlayPause = bridgeActions::onPlayPause,
                            onSkipNext = bridgeActions::onSkipNext,
                            onSkipPrevious = bridgeActions::onSkipPrevious,
                            hazeState = activeHaze,
                            landingDipPx = { landingDip.value },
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
                                hazeState = activeHaze,
                                onClick = { isPlayerExpanded = true },
                                onPlayPause = bridgeActions::onPlayPause,
                                onSkipNext = bridgeActions::onSkipNext,
                                onSkipPrevious = bridgeActions::onSkipPrevious,
                            )
                        }
                    }
                }
            }

            // Dim overlay tied to sheetProgress in GPU draw phase
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = readSheetProgress().coerceIn(0f, 1f) * 0.44f }
                    .background(Color.Black),
            )
        }

        // Unified Apple Music Single-Container Expanding Now Playing Sheet
        // Clips the sheet + morphing artwork inside one continuous mini-player -> full-screen container
        if (mountPlayerSheet && bridgeState.currentTrack != null) {
            val endCornerPx = with(density) { V710Dimens.RadiusXxl.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = readSheetProgress().coerceIn(0f, 1f)
                        val pill = morphCoordinator.miniPillRect
                        if (pill.width > 1f && p < 0.995f) {
                            val l = lerp(pill.left, 0f, p)
                            val t = lerp(pill.top, 0f, p)
                            val r = lerp(pill.right, size.width, p)
                            val b = lerp(pill.bottom, size.height, p)
                            val startRadius = (pill.height * 0.5f).coerceAtLeast(1f)
                            val targetRadius = if (p > 0.85f) {
                                val endT = ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)
                                endCornerPx * (1f - endT)
                            } else {
                                endCornerPx
                            }
                            val radius = lerp(startRadius, targetRadius, p)
                            shape = V710MorphRectShape(l, t, r, b, radius)
                            clip = true
                            shadowElevation = lerp(12f, 24f, p) * (1f - p)
                        } else if (pill.width <= 1f && p < 0.995f) {
                            translationY = (1f - p) * size.height
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = readSheetProgress().coerceIn(0f, 1f)
                            val pill = morphCoordinator.miniPillRect
                            if (pill.width > 1f && p < 0.995f) {
                                translationY = lerp(pill.top, 0f, p)
                                alpha = (p / 0.12f).coerceIn(0f, 1f)
                            }
                        },
                ) {
                    V710NowPlayingSheet(
                        state = bridgeState,
                        actions = bridgeActions,
                        colors = colors,
                        sheetProgress = sheetProgress,
                        isSheetDragging = isSheetDragging,
                        liveSheetDragProgress = liveSheetDragProgress,
                        dynamicPrimary = dynamicPrimary,
                        dynamicSecondary = dynamicSecondary,
                        isExpandedWidth = isTablet,
                        isTabletop = isTabletop,
                        onDismiss = { isPlayerExpanded = false },
                        onOpenAudioOutput = { showAudioOutput = true },
                        onOpenSettings = { showSettings = true },
                        onOpenTrackActions = { track -> actionSheetTrack = track },
                    )
                }
            }
        }

        // Audio Output (Cast / AirPlay / USB Direct) Sheet
        AnimatedVisibility(
            visible = showAudioOutput,
            enter = fadeIn(tween(V710Motion.ActivityFadeInMs, easing = V710Motion.LinearOutSlowInEasing)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SlideDurationMs, easing = V710Motion.FastOutSlowInEasing),
            ),
            exit = fadeOut(tween(V710Motion.ActivityFadeOutMs)) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SheetSlideMs, easing = V710Motion.FastOutSlowInEasing),
            ),
        ) {
            V710AudioOutputSheet(
                state = bridgeState,
                actions = bridgeActions,
                colors = colors,
                onOpenSettings = { showSettings = true },
                onDismiss = { showAudioOutput = false },
            )
        }

        // Icon-Rich Track Action Sheet (reachable from every `...` button app-wide)
        val pendingTrack = actionSheetTrack
        AnimatedVisibility(
            visible = pendingTrack != null,
            enter = fadeIn(tween(V710Motion.ActivityFadeInMs, easing = V710Motion.LinearOutSlowInEasing)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.SlideNavMs, easing = V710Motion.FastOutSlowInEasing),
            ),
            exit = fadeOut(tween(V710Motion.ActivityFadeOutMs)) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(V710Motion.ActivityFadeOutMs, easing = V710Motion.FastOutSlowInEasing),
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

        // Full-Screen iOS Grouped Inset Settings Screen
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(V710Motion.ActivityFadeInMs, easing = V710Motion.LinearOutSlowInEasing)) + slideInVertically(
                initialOffsetY = { it / 3 },
                animationSpec = tween(V710Motion.SlideDurationMs, easing = V710Motion.FastOutSlowInEasing),
            ),
            exit = fadeOut(tween(V710Motion.ActivityFadeOutMs)) + slideOutVertically(
                targetOffsetY = { it / 3 },
                animationSpec = tween(V710Motion.SheetSlideMs, easing = V710Motion.FastOutSlowInEasing),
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
}

@Composable
private fun V710SharedArtworkMorphOverlay(
    track: AppleTrack,
    morph: V710MorphCoordinator,
    colors: V710ColorScheme,
) {
    val density = LocalDensity.current
    val miniCornerPx = with(density) { V710Dimens.RadiusM.toPx() }
    val squareCornerPx = with(density) { V710Dimens.RadiusL.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val p = morph.progressProvider().coerceIn(0f, 1f)
                if (!morph.isMorphActive(p)) {
                    layout(constraints.maxWidth, constraints.maxHeight) {}
                } else {
                    val src = morph.miniArtRect
                    val dst = morph.expandedArtRect
                    val left = lerp(src.left, dst.left, p)
                    val top = lerp(src.top, dst.top, p)
                    val right = lerp(src.right, dst.right, p)
                    val bottom = lerp(src.bottom, dst.bottom, p)
                    val w = (right - left).roundToInt().coerceAtLeast(1)
                    val h = (bottom - top).roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(left.roundToInt(), top.roundToInt())
                    }
                }
            },
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = null,
            cornerRadius = 0.dp,
            shadowElevation = 0.dp,
            strokeColor = null,
            placeholderBg = colors.tertiaryBackground,
            decodeSizePx = 768,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = morph.progressProvider().coerceIn(0f, 1f)
                    val dstCornerPx = if (morph.expandedIsFullBleed) 0f else squareCornerPx
                    val cornerPx = lerp(miniCornerPx, dstCornerPx, p)
                    shape = RoundedCornerShape(cornerPx)
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                    shadowElevation = if (morph.expandedIsFullBleed) {
                        (1f - p) * 14f
                    } else {
                        lerp(6f, 22f, p)
                    }
                }
                .drawWithContent {
                    drawContent()
                    if (morph.expandedIsFullBleed) {
                        val p = morph.progressProvider().coerceIn(0f, 1f)
                        val maskStrength = ((p - 0.30f) / 0.55f).coerceIn(0f, 1f)
                        if (maskStrength > 0.001f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Black,
                                    0.56f to Color.Black,
                                    0.78f to Color.Black.copy(alpha = lerp(1f, 0.42f, maskStrength)),
                                    0.94f to Color.Black.copy(alpha = lerp(1f, 0.08f, maskStrength)),
                                    1.00f to Color.Black.copy(alpha = 1f - maskStrength),
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    }
                },
        )
    }
}
