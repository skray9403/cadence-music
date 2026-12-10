package com.cadence.music.ui.components

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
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

private val BarHeight = 58.dp
private val ChromeGap = 10.dp
private val ChromeMargin = 16.dp

private data class DockTab(val route: NavKey, val label: String, val icon: ImageVector)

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
    val hazyDockBg = lerp(palette.bottom, PearChromeBg, 0.72f).copy(alpha = 0.94f)
    val hazyPillBg = lerp(palette.top, PearLensBg, 0.65f).copy(alpha = 0.86f)
    val motion = LocalCadenceMotion.current

    val activePage = if (pagerPosition >= 0.5f) 1 else 0
    val nextPage = if (activePage == 0) 1 else 0
    val nextTab = BAR_TABS[nextPage]

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = ChromeMargin, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // ONE single sleek bottom row (never 2 stacked navbars):
        // - Searching: full-width hazy M3E Search pill
        // - Song loaded: [Tab toggle circle] [MiniPlayer pill w/ progress tint & hold-to-volume] [Search circle]
        // - No song: [2-Tab swipe-synced pill] [Search circle]
        AnimatedContent(
            targetState = isSearchActive,
            transitionSpec = {
                (fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.96f, animationSpec = motion.fastSpatial())) togetherWith
                    (fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()))
            },
            label = "singleRowDockMorph",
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
            } else if (track != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ChromeGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left: Quick 2-tab switch circle (tap to toggle Library <-> Albums, or swipe anywhere on screen)
                    Box(
                        modifier = Modifier
                            .size(BarHeight)
                            .tactilePress(0.90f)
                            .shadow(
                                elevation = 18.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.42f),
                                spotColor = Color.Black.copy(alpha = 0.52f),
                            )
                            .clip(CircleShape)
                            .background(hazyDockBg)
                            .clickable { onSelectPage(nextPage) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = nextTab.icon,
                            contentDescription = nextTab.label,
                            tint = PearAppleRed,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    // Center: Compact MiniPlayer pill with full-height progress tint + hold-to-volume drag + swipe-to-skip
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
                            .weight(1f)
                            .graphicsLayer { alpha = miniAlpha },
                    )

                    // Right: Search circle button
                    Box(
                        modifier = Modifier
                            .size(BarHeight)
                            .tactilePress(0.90f)
                            .shadow(
                                elevation = 18.dp,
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
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight),
                    horizontalArrangement = Arrangement.spacedBy(ChromeGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .shadow(
                                elevation = 18.dp,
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
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .tactilePress(0.94f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onSelectPage(idx) },
                                        ),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (closeness > 0.5f) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = tint,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(BarHeight)
                            .tactilePress(0.90f)
                            .shadow(
                                elevation = 18.dp,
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
                            modifier = Modifier.size(24.dp),
                        )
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
            .height(BarHeight)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(29.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(RoundedCornerShape(29.dp))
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
    val swipeThreshold = with(density) { 52.dp.toPx() }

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
        targetValue = if (isVolumeMode) 66.dp else BarHeight,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "miniVolH",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isVolumeMode) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "miniVolScale",
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "miniProg",
    )

    val progressTint = palette.tint.copy(alpha = 0.24f)
    val volumeTint = palette.tint.copy(alpha = 0.44f)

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
                elevation = 18.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(CircleShape)
            .background(baseBg)
            .drawBehind {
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

                    var verticalDrag: Boolean? = null
                    var sawSlop = false
                    var releasedEarly = false
                    val slopResult = withTimeoutOrNull(240L) {
                        val c = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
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
                        if (c == null) releasedEarly = true
                        c
                    }

                    if (releasedEarly) {
                        onExpand()
                        return@awaitEachGesture
                    }

                    if (!sawSlop && slopResult == null) {
                        // Finger held still for 240ms -> Volume scrub mode!
                        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        var currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxV.toFloat()
                        volumeFraction = currentVol
                        isVolumeMode = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        var lastStep = (currentVol * maxV).roundToInt()
                        var lastX = down.position.x

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dx = change.position.x - lastX
                                lastX = change.position.x
                                if (abs(dx) > 0.5f) {
                                    change.consume()
                                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                    currentVol = (currentVol + dx / (widthPx * 0.78f)).coerceIn(0f, 1f)
                                    volumeFraction = currentVol
                                    val step = (currentVol * maxV).roundToInt().coerceIn(0, maxV)
                                    if (step != lastStep) {
                                        lastStep = step
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        } finally {
                            isVolumeMode = false
                        }
                        return@awaitEachGesture
                    }

                    if (slopResult == null) return@awaitEachGesture

                    if (verticalDrag == true) {
                        try {
                            drag(slopResult.id) { change ->
                                velocityTracker.addPointerInputChange(change)
                                onDragExpandDelta(change.positionChange().y)
                                change.consume()
                            }
                        } finally {
                            val vy = -velocityTracker.calculateVelocity().y
                            onDragExpandEnd(vy)
                        }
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
            .padding(start = 8.dp, end = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = isVolumeMode,
            transitionSpec = { fadeIn(tween(130)) togetherWith fadeOut(tween(110)) },
            label = "miniVolumeSwap",
        ) { volMode ->
            if (volMode) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Volume",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(volumeFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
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
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            track.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            track.artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier
                            .size(40.dp)
                            .tactilePress(0.86f)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Box(
                        Modifier
                            .size(36.dp)
                            .tactilePress(0.86f)
                            .clip(CircleShape)
                            .clickable(onClick = onSkipNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
