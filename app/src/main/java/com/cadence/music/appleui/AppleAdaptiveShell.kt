package com.cadence.music.appleui

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Root adaptive Apple Music Compose shell:
 * - Compact Phone (< 600dp): iOS 26 solid morphing bottom chrome + interruptible full-screen ZoomTransition player
 * - Foldable Duo (600–839dp): Left compact rail + browse pane + docked mini-player + overlay
 * - Tablet / iPad (840–1199dp): Persistent left sidebar + browse + side-by-side Now Playing & Lyrics/Queue
 * - Desktop / Mac (>= 1200dp): Sidebar + centered top solid transport bar + persistent right Lyrics/Queue inspector
 */
@Composable
fun AppleMusicFluidRoot() {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val tracks = remember { AppleCatalog.tracks }
    var currentIndex by remember { mutableIntStateOf(0) }
    val currentTrack = tracks[currentIndex]

    var selectedTab by remember { mutableStateOf(AppleNavTab.Home) }
    var isSearchActive by remember { mutableStateOf(false) }
    var isBottomCollapsed by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var progressFraction by remember { mutableFloatStateOf(0.04f) }
    var volumeFraction by remember { mutableFloatStateOf(0.68f) }
    var playerMode by remember { mutableStateOf(PlayerMode.ARTWORK) }
    var isFavorite by remember { mutableStateOf(false) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(AppleRepeatMode.OFF) }
    var autoplayEnabled by remember { mutableStateOf(true) }
    var vocalLevel by remember { mutableFloatStateOf(0.85f) }

    // Smart Android-version & Reduce-Motion aware default for Option 3 background breathing motion
    val initialBgMotion = remember {
        val scale = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Throwable) {
            1f
        }
        AppleMotion.defaultBackgroundMotionEnabled(Build.VERSION.SDK_INT, scale)
    }
    var backgroundMotionEnabled by remember { mutableStateOf(initialBgMotion) }
    var fullBleedPosterOverride by remember { mutableStateOf<Boolean?>(null) }
    val fullBleedActive = fullBleedPosterOverride ?: currentTrack.isFeaturedMotionPoster

    val expansion = remember { Animatable(0f) }
    val scrollThresholdPx = with(density) { 14.dp.toPx() }
    val queue = remember(currentIndex) {
        tracks.filterIndexed { idx, _ -> idx != currentIndex }
    }

    // Smooth UI-only playback clock for synced scrubber & word-by-word lyrics
    LaunchedEffect(isPlaying, currentTrack.id) {
        while (isPlaying) {
            delay(50L)
            val step = 0.05f / currentTrack.durationSec.coerceAtLeast(1)
            val next = progressFraction + step
            if (next >= 1f) {
                currentIndex = (currentIndex + 1) % tracks.size
                progressFraction = 0f
            } else {
                progressFraction = next
            }
        }
    }

    fun selectTrack(track: AppleTrack, openPlayer: Boolean) {
        val idx = tracks.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            currentIndex = idx
            progressFraction = 0.02f
            isPlaying = true
            fullBleedPosterOverride = null
        }
        if (openPlayer) {
            scope.launch {
                expansion.animateTo(1f, AppleMotion.springSpec(0.92f, 0.36f))
            }
        }
    }

    fun skipNext() {
        currentIndex = (currentIndex + 1) % tracks.size
        progressFraction = 0.02f
        fullBleedPosterOverride = null
    }

    fun skipPrev() {
        currentIndex = if (currentIndex == 0) tracks.lastIndex else currentIndex - 1
        progressFraction = 0.02f
        fullBleedPosterOverride = null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
    ) {
        val layoutClass = when {
            maxWidth < 600.dp -> LayoutClass.COMPACT_PHONE
            maxWidth < 840.dp -> LayoutClass.FOLDABLE_DUO
            maxWidth < 1200.dp -> LayoutClass.TABLET_IPAD
            else -> LayoutClass.DESKTOP_MAC
        }
        val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        when (layoutClass) {
            LayoutClass.COMPACT_PHONE -> {
                val bgScale = 1f - 0.05f * expansion.value.coerceIn(0f, 1f)
                val bgCorner = (expansion.value.coerceIn(0f, 1f) * 20f).dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = bgScale
                            scaleY = bgScale
                            shape = RoundedCornerShape(bgCorner)
                            clip = expansion.value > 0.01f
                        }
                ) {
                    AppleBrowseContent(
                        selectedTab = selectedTab,
                        isSearchActive = isSearchActive,
                        tracks = tracks,
                        currentTrack = currentTrack,
                        backgroundMotionEnabled = backgroundMotionEnabled,
                        onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                        onSelectTrack = ::selectTrack,
                        onScrollCollapseSignal = { deltaDownPx ->
                            isBottomCollapsed = AppleMotion.updateCollapseState(
                                currentCollapsed = isBottomCollapsed,
                                scrollDeltaPx = deltaDownPx,
                                thresholdPx = scrollThresholdPx
                            )
                        }
                    )

                    AppleMorphingBottomChrome(
                        selectedTab = selectedTab,
                        isSearchActive = isSearchActive,
                        onSelectTab = { tab ->
                            isSearchActive = false
                            selectedTab = tab
                            isBottomCollapsed = false
                        },
                        onSearchClick = {
                            isSearchActive = !isSearchActive
                            isBottomCollapsed = false
                        },
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        onTogglePlay = { isPlaying = !isPlaying },
                        onSkipNext = ::skipNext,
                        onExpandPlayer = {
                            scope.launch {
                                expansion.animateTo(1f, AppleMotion.springSpec(0.92f, 0.36f))
                            }
                        },
                        onMiniPlayerDragDelta = { dragY ->
                            scope.launch {
                                val next = (expansion.value - dragY / fullHeightPx).coerceIn(0f, 1.05f)
                                expansion.snapTo(next)
                            }
                        },
                        onMiniPlayerDragEnd = { velY ->
                            val target = AppleMotion.resolveSnapTarget(
                                current = expansion.value,
                                velocityPxPerSec = -velY * 0.0009f,
                                anchors = floatArrayOf(0f, 1f)
                            )
                            scope.launch {
                                expansion.animateTo(
                                    targetValue = target,
                                    animationSpec = AppleMotion.springSpec(0.88f, 0.34f),
                                    initialVelocity = -velY / fullHeightPx
                                )
                            }
                        },
                        isCollapsed = isBottomCollapsed,
                        onRestoreTabs = { isBottomCollapsed = false },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                AppleNowPlayingOverlay(
                    expansion = expansion,
                    track = currentTrack,
                    queue = queue,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    volumeFraction = volumeFraction,
                    mode = playerMode,
                    isFavorite = isFavorite,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    vocalLevel = vocalLevel,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    fullBleedPosterEnabled = fullBleedActive,
                    onTogglePlay = { isPlaying = !isPlaying },
                    onSkipPrev = ::skipPrev,
                    onSkipNext = ::skipNext,
                    onSeekFraction = { progressFraction = it },
                    onVolumeChange = { volumeFraction = it },
                    onModeChange = { playerMode = it },
                    onToggleFavorite = { isFavorite = !isFavorite },
                    onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
                    onCycleRepeat = {
                        repeatMode = when (repeatMode) {
                            AppleRepeatMode.OFF -> AppleRepeatMode.ALL
                            AppleRepeatMode.ALL -> AppleRepeatMode.ONE
                            AppleRepeatMode.ONE -> AppleRepeatMode.OFF
                        }
                    },
                    onToggleAutoplay = { autoplayEnabled = !autoplayEnabled },
                    onVocalLevelChange = { vocalLevel = it },
                    onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                    onToggleFullBleedPoster = { fullBleedPosterOverride = it },
                    onSelectTrack = { selectTrack(it, false) }
                )
            }

            LayoutClass.FOLDABLE_DUO, LayoutClass.TABLET_IPAD, LayoutClass.DESKTOP_MAC -> {
                val sidebarWidth = when (layoutClass) {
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
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (layoutClass != LayoutClass.FOLDABLE_DUO) {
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
                                horizontalArrangement = if (layoutClass == LayoutClass.FOLDABLE_DUO) Arrangement.Center else Arrangement.Start
                            ) {
                                Icon(
                                    imageVector = tabIcon(tab),
                                    contentDescription = tab.label,
                                    tint = if (selected) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (layoutClass != LayoutClass.FOLDABLE_DUO) {
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = tab.label,
                                        color = if (selected) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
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
                            horizontalArrangement = if (layoutClass == LayoutClass.FOLDABLE_DUO) Arrangement.Center else Arrangement.Start
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = if (isSearchActive) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                            if (layoutClass != LayoutClass.FOLDABLE_DUO) {
                                Spacer(Modifier.width(12.dp))
                                Text("Search", color = ApplePalette.VibrancyPrimary, fontSize = 15.sp)
                            }
                        }
                    }

                    // Main Browse + Mac Top Bar / Docked Mini-Player
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (layoutClass == LayoutClass.DESKTOP_MAC) {
                            // Centered Mac-style solid transport bar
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
                                    Icon(Icons.Rounded.FastRewind, "Prev", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(22.dp).clickable { skipPrev() })
                                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(28.dp).clickable { isPlaying = !isPlaying })
                                    Icon(Icons.Rounded.FastForward, "Next", tint = ApplePalette.VibrancyPrimary, modifier = Modifier.size(22.dp).clickable { skipNext() })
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
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            AppleBrowseContent(
                                selectedTab = selectedTab,
                                isSearchActive = isSearchActive,
                                tracks = tracks,
                                currentTrack = currentTrack,
                                backgroundMotionEnabled = backgroundMotionEnabled,
                                onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                                onSelectTrack = ::selectTrack,
                                onScrollCollapseSignal = {},
                                bottomContentPadding = 96.dp
                            )
                            if (layoutClass != LayoutClass.DESKTOP_MAC) {
                                // Docked solid mini-player pill for Foldable Duo / iPad
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(16.dp)
                                        .fillMaxWidth(0.76f)
                                        .height(58.dp)
                                        .clip(CircleShape)
                                        .background(ApplePalette.SolidPillElevated)
                                        .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                                        .clickable {
                                            scope.launch { expansion.animateTo(1f, AppleMotion.springSpec(0.92f, 0.36f)) }
                                        }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EditorialArtwork(currentTrack, 8.dp, Modifier.size(40.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(currentTrack.title, color = ApplePalette.VibrancyPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(currentTrack.artist, color = ApplePalette.VibrancySecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = ApplePalette.VibrancyPrimary,
                                        modifier = Modifier.size(26.dp).clickable { isPlaying = !isPlaying }
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.FastForward,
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
                                vocalLevel = vocalLevel,
                                onVocalLevelChange = { vocalLevel = it },
                                onSeekToSec = { sec ->
                                    progressFraction = (sec.toFloat() / currentTrack.durationSec).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.statusBarsPadding()
                            )
                        }
                    }
                }

                // Full-screen Now Playing overlay also available on Duo / iPad
                AppleNowPlayingOverlay(
                    expansion = expansion,
                    track = currentTrack,
                    queue = queue,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    volumeFraction = volumeFraction,
                    mode = playerMode,
                    isFavorite = isFavorite,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    autoplayEnabled = autoplayEnabled,
                    vocalLevel = vocalLevel,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    fullBleedPosterEnabled = fullBleedActive,
                    onTogglePlay = { isPlaying = !isPlaying },
                    onSkipPrev = ::skipPrev,
                    onSkipNext = ::skipNext,
                    onSeekFraction = { progressFraction = it },
                    onVolumeChange = { volumeFraction = it },
                    onModeChange = { playerMode = it },
                    onToggleFavorite = { isFavorite = !isFavorite },
                    onToggleShuffle = { shuffleEnabled = !shuffleEnabled },
                    onCycleRepeat = {
                        repeatMode = when (repeatMode) {
                            AppleRepeatMode.OFF -> AppleRepeatMode.ALL
                            AppleRepeatMode.ALL -> AppleRepeatMode.ONE
                            AppleRepeatMode.ONE -> AppleRepeatMode.OFF
                        }
                    },
                    onToggleAutoplay = { autoplayEnabled = !autoplayEnabled },
                    onVocalLevelChange = { vocalLevel = it },
                    onToggleBackgroundMotion = { backgroundMotionEnabled = it },
                    onToggleFullBleedPoster = { fullBleedPosterOverride = it },
                    onSelectTrack = { selectTrack(it, false) }
                )
            }
        }
    }
}
