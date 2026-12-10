package com.cadence.music.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.Track
import com.cadence.music.ui.navigation.AlbumsRoute
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.theme.LocalCadenceMotion
import com.cadence.music.ui.theme.tactilePress
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private val PearAppleRed = Color(0xFFFF2D55)
private val PearChromeBg = Color(0xFF1C1C1E)
private val PearLensBg = Color(0xFF2E2E32)

private val BarHeight = 64.dp
private val MiniHeight = 60.dp
private val ChromeGap = 10.dp
private val ChromeMargin = 18.dp

private data class DockTab(val route: NavKey, val label: String, val icon: ImageVector)

// 2-tab swipeable bottom bar (Settings lives in the top bar)
private val BAR_TABS = listOf(
    DockTab(LibraryRoute, "Library", Icons.Rounded.LibraryMusic),
    DockTab(AlbumsRoute, "Albums", Icons.Rounded.Album),
)

@Composable
fun CadenceBottomDock(
    pagerPosition: Float,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    isSearchActive: Boolean,
    searchQuery: String,
    isSearchingYt: Boolean,
    onSelectPage: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onMiniBoundsChanged: (Rect) -> Unit = {},
    onDragExpandDelta: (Float) -> Unit = {},
    onDragExpandEnd: (Float) -> Unit = {},
    miniAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val palette = if (track != null) {
        rememberPearArtworkPalette(track.artUri, track.paletteKey)
    } else {
        PearArtworkPalette(top = Color(0xFF3A3A3C), bottom = Color(0xFF141418), tint = Color.White)
    }
    val hazyDockBg = lerp(palette.bottom, PearChromeBg, 0.72f).copy(alpha = 0.92f)
    val hazyPillBg = lerp(palette.top, PearLensBg, 0.65f).copy(alpha = 0.85f)
    val motion = LocalCadenceMotion.current

    val hasSong = track != null && !isSearchActive

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = ChromeMargin, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ChromeGap),
        ) {
            // Layer 1: MiniPlayer pill (with progress tint, hold-to-volume drag, vertical sheet pull, horizontal swipe-to-skip)
            AnimatedVisibility(
                visible = hasSong,
                enter = fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.94f, animationSpec = motion.defaultSpatial()),
                exit = fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.94f, animationSpec = motion.fastSpatial()),
            ) {
                if (track != null) {
                    CadenceMiniPlayer(
                        track = track,
                        isPlaying = isPlaying,
                        progress = progress,
                        palette = palette,
                        baseBg = hazyDockBg,
                        onExpand = onOpenNowPlaying,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onBoundsChanged = onMiniBoundsChanged,
                        onDragExpandDelta = onDragExpandDelta,
                        onDragExpandEnd = onDragExpandEnd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = miniAlpha },
                    )
                }
            }

            // Layer 2: Morphing 2-Tab Dock <-> Bottom M3E Hazy Search Bar
            AnimatedContent(
                targetState = isSearchActive,
                transitionSpec = {
                    (fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.96f, animationSpec = motion.fastSpatial())) togetherWith
                        (fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()))
                },
                label = "dockSearchMorph",
            ) { searching ->
                if (searching) {
                    BottomHazySearchBar(
                        query = searchQuery,
                        isSearching = isSearchingYt,
                        backgroundColor = hazyDockBg,
                        accentColor = lerp(palette.tint, PearAppleRed, 0.5f),
                        onQueryChange = onSearchQueryChange,
                        onClose = onCloseSearch,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BarHeight),
                        horizontalArrangement = Arrangement.spacedBy(ChromeGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 2-Tab Swipe-Synced Capsule (no bottom-bar drag-to-scrub)
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .shadow(
                                    elevation = 20.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.42f),
                                    spotColor = Color.Black.copy(alpha = 0.52f),
                                )
                                .clip(CircleShape)
                                .background(hazyDockBg)
                                .padding(4.dp),
                        ) {
                            val count = BAR_TABS.size
                            val slotW = maxWidth / count
                            val density = LocalDensity.current
                            val slotPx = with(density) { slotW.toPx() }.coerceAtLeast(1f)
                            val clampedPos = pagerPosition.coerceIn(0f, (count - 1).toFloat())

                            // Smoothly tracks HorizontalPager swipe progress 1:1
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset((clampedPos * slotPx).roundToInt(), 0) }
                                    .width(slotW)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(hazyPillBg),
                            )

                            Row(Modifier.fillMaxSize()) {
                                BAR_TABS.forEachIndexed { idx, tab ->
                                    val closeness = (1f - abs(clampedPos - idx)).coerceIn(0f, 1f)
                                    val tint = lerp(Color.White.copy(alpha = 0.72f), PearAppleRed, closeness)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .tactilePress(0.94f)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { onSelectPage(idx) },
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(24.dp))
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            tab.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (closeness > 0.5f) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = tint,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom-Right Search Circle Button
                        Box(
                            modifier = Modifier
                                .size(BarHeight)
                                .tactilePress(0.91f)
                                .shadow(
                                    elevation = 20.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.42f),
                                    spotColor = Color.Black.copy(alpha = 0.52f),
                                )
                                .clip(CircleShape)
                                .background(hazyDockBg)
                                .clickable(onClick = onOpenSearch),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomHazySearchBar(
    query: String,
    isSearching: Boolean,
    backgroundColor: Color,
    accentColor: Color,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .shadow(
                elevation = 22.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(RoundedCornerShape(30.dp))
            .background(backgroundColor)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    "Songs, artists, albums",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                    color = Color.White.copy(alpha = 0.48f),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (isSearching) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
        } else if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .tactilePress(0.88f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .tactilePress(0.88f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Close search",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CadenceMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    palette: PearArtworkPalette,
    baseBg: Color,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onDragExpandDelta: (Float) -> Unit,
    onDragExpandEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipe = remember { Animatable(0f) }
    val swipeThreshold = with(density) { 64.dp.toPx() }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var isVolumeMode by remember { mutableStateOf(false) }
    var volumeFraction by remember {
        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf(curV.toFloat() / maxV.toFloat())
    }
    val pillHeight by animateDpAsState(
        targetValue = if (isVolumeMode) 68.dp else MiniHeight,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "miniVolH",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isVolumeMode) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "miniVolScale",
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "miniProg",
    )

    val progressTint = palette.tint.copy(alpha = 0.24f)
    val volumeTint = palette.tint.copy(alpha = 0.40f)

    Box(
        modifier = modifier
            .height(pillHeight)
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInRoot())
            }
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
            }
            .shadow(
                elevation = 22.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(CircleShape)
            .background(baseBg)
            .drawBehind {
                // Full-height color-tinted progress wash (or live volume wash when holding)
                val fillFrac = if (isVolumeMode) volumeFraction else smoothProgress
                val fillColor = if (isVolumeMode) volumeTint else progressTint
                if (fillFrac > 0.001f) {
                    drawRect(
                        color = fillColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * fillFrac.coerceIn(0f, 1f), size.height),
                    )
                }
            }
            .pointerInput(track.id) {
                val velocityTracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    velocityTracker.resetTracking()
                    velocityTracker.addPointerInputChange(down)

                    // Wait up to 260ms for touch slop; if finger stays still -> enter Hold-to-Volume mode!
                    var verticalDrag: Boolean? = null
                    var sawSlop = false
                    val slopResult = withTimeoutOrNull(260L) {
                        awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                            sawSlop = true
                            val dir = if (overSlop == Offset.Zero) change.position - down.position else overSlop
                            verticalDrag = abs(dir.y) > abs(dir.x)
                            change.consume()
                            if (verticalDrag == true) {
                                velocityTracker.addPointerInputChange(change)
                                onDragExpandDelta(overSlop.y)
                            } else {
                                scope.launch { swipe.snapTo(swipe.value + overSlop.x) }
                            }
                        }
                    }

                    if (!sawSlop && slopResult == null) {
                        // Still pressed after 260ms OR released quickly
                        val stillDown = currentEvent.changes.any { it.id == down.id && it.pressed }
                        if (!stillDown) {
                            onExpand()
                            return@awaitEachGesture
                        }

                        // Enter Hold-to-Volume mode!
                        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        var currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxV.toFloat()
                        volumeFraction = currentVol
                        isVolumeMode = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        var lastStep = (currentVol * maxV).roundToInt()

                        drag(down.id) { change ->
                            change.consume()
                            val dx = change.positionChange().x
                            val widthPx = size.width.toFloat().coerceAtLeast(1f)
                            currentVol = (currentVol + dx / (widthPx * 0.85f)).coerceIn(0f, 1f)
                            volumeFraction = currentVol
                            val step = (currentVol * maxV).roundToInt().coerceIn(0, maxV)
                            if (step != lastStep) {
                                lastStep = step
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        isVolumeMode = false
                        return@awaitEachGesture
                    }

                    if (slopResult == null) {
                        // Cancelled or quick tap release before 260ms
                        onExpand()
                        return@awaitEachGesture
                    }

                    if (verticalDrag == true) {
                        drag(slopResult.id) { change ->
                            velocityTracker.addPointerInputChange(change)
                            onDragExpandDelta(change.positionChange().y)
                            change.consume()
                        }
                        val vy = -velocityTracker.calculateVelocity().y
                        onDragExpandEnd(vy)
                    } else {
                        drag(slopResult.id) { change ->
                            change.consume()
                            scope.launch { swipe.snapTo(swipe.value + change.positionChange().x) }
                        }
                        val dx = swipe.value
                        scope.launch {
                            when {
                                dx < -swipeThreshold -> {
                                    swipe.animateTo(-size.width.toFloat() * 0.55f, tween(130))
                                    onSkipNext()
                                    swipe.snapTo(size.width * 0.35f)
                                }
                                dx > swipeThreshold -> {
                                    swipe.animateTo(size.width.toFloat() * 0.55f, tween(130))
                                    onSkipPrevious()
                                    swipe.snapTo(-size.width * 0.35f)
                                }
                            }
                            swipe.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 460f))
                        }
                    }
                }
            }
            .padding(start = 9.dp, end = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = isVolumeMode,
            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(120)) },
            label = "miniVolumeSwap",
        ) { volMode ->
            if (volMode) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Volume",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(volumeFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                    )
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = swipe.value
                            alpha = 1f - (abs(swipe.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.7f)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtworkThumb(
                        artUri = track.artUri,
                        paletteKey = track.paletteKey,
                        contentDescription = track.title,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                letterSpacing = (-0.25).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            track.artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier
                            .size(44.dp)
                            .tactilePress(0.86f)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Box(
                        Modifier
                            .size(44.dp)
                            .tactilePress(0.86f)
                            .clip(CircleShape)
                            .clickable(onClick = onSkipNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}
