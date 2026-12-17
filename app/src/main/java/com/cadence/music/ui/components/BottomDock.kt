package com.cadence.music.ui.components

import androidx.compose.runtime.compositionLocalOf

import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawWithContent

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.music.model.PlaybackPosition
import com.cadence.music.model.Track
import kotlinx.coroutines.flow.StateFlow
import com.cadence.music.ui.navigation.AlbumsRoute
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.theme.LocalCadenceMotion
import com.cadence.music.ui.theme.M3eMorphButton
import com.cadence.music.ui.theme.tactilePress
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private val PearChromeBg = Color(0xFF1C1C1E)
private val PearLensBg = Color(0xFF2E2E32)

internal val LocalDockCollapsed = compositionLocalOf { false }

private val BarHeight = 58.dp
private val ChromeGap = 10.dp
private val ChromeMargin = 16.dp

private data class DockTab(val route: NavKey, val label: String, val icon: ImageVector)

private val BAR_TABS = listOf(
    DockTab(LibraryRoute, "Home", Icons.Rounded.LibraryMusic),
    DockTab(AlbumsRoute, "Albums", Icons.Rounded.Album),
)

@Composable
fun CadenceBottomDock(
    pagerPosition: Float,
    track: Track?,
    isPlaying: Boolean,
    playbackPositionFlow: StateFlow<PlaybackPosition>,
    isSearchActive: Boolean,
    showBottomFade: Boolean = true,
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
    onMiniArtBoundsChanged: (Rect) -> Unit = {},
    hideMiniArt: Boolean = false,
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
    val colorScheme = MaterialTheme.colorScheme
    val motion = LocalCadenceMotion.current
    // Light/Dark-aware M3E tonal colors derived from playing album art, clamped for >= 4.5:1 text/icon contrast
    val isLightMode = colorScheme.surface.luminance() > 0.5f
    val artTint = if (palette.tint != Color.White) palette.tint else palette.top
    val rawDockSurface = if (track != null) {
        if (isLightMode) {
            lerp(colorScheme.surfaceContainerHigh, artTint, 0.14f)
        } else {
            val darkAnchored = lerp(palette.bottom, Color(0xFF141418), if (palette.bottom.luminance() > 0.22f) 0.56f else 0.34f)
            lerp(colorScheme.surfaceContainerHigh, darkAnchored, 0.78f)
        }
    } else colorScheme.surfaceContainerHigh
    val rawNavSurface = if (track != null) {
        if (isLightMode) {
            lerp(colorScheme.surfaceContainerHighest, artTint, 0.18f)
        } else {
            val darkAccent = lerp(palette.bottom, Color(0xFF1A1A20), if (palette.bottom.luminance() > 0.25f) 0.50f else 0.26f)
            lerp(colorScheme.secondaryContainer, darkAccent, 0.72f)
        }
    } else colorScheme.secondaryContainer
    val rawSearchSurface = if (track != null) {
        if (isLightMode) {
            lerp(colorScheme.surfaceContainerHighest, artTint, 0.22f)
        } else {
            val richAccent = lerp(palette.top, palette.bottom, 0.42f)
            val safeAccent = if (richAccent.luminance() > 0.36f) lerp(richAccent, Color(0xFF18181E), 0.45f) else richAccent
            lerp(colorScheme.primaryContainer, safeAccent, 0.75f)
        }
    } else colorScheme.primaryContainer
    val rawPlaySurface = if (track != null) {
        if (isLightMode) {
            lerp(colorScheme.surfaceContainerHighest, artTint, 0.24f)
        } else {
            val playTint = lerp(palette.top, palette.bottom, 0.32f)
            when {
                playTint.luminance() > 0.24f -> lerp(playTint, Color(0xFF1A1B22), 0.52f)
                playTint.luminance() < 0.08f -> lerp(playTint, Color.White, 0.16f)
                else -> playTint
            }
        }
    } else colorScheme.primaryContainer

    val dockSurface by animateColorAsState(rawDockSurface, motion.defaultEffects(), label = "dockSurface")
    val navSurface by animateColorAsState(rawNavSurface, motion.defaultEffects(), label = "navSurface")
    val searchSurface by animateColorAsState(rawSearchSurface, motion.defaultEffects(), label = "searchSurface")
    val playSurface by animateColorAsState(rawPlaySurface, motion.defaultEffects(), label = "playSurface")
    val onDockSurface = if (dockSurface.luminance() > 0.30f) Color(0xFF121216) else Color.White
    val onNavSurface = if (navSurface.luminance() > 0.30f) Color(0xFF121216) else Color.White
    val onSearchSurface = if (searchSurface.luminance() > 0.30f) Color(0xFF121216) else Color.White
    val onPlaySurface = if (playSurface.luminance() > 0.30f) Color(0xFF121216) else Color.White
    val dockBorder = colorScheme.outlineVariant.copy(alpha = 0.28f)
    val boxShape = CircleShape

    val activePage = if (pagerPosition >= 0.5f) 1 else 0
    val nextPage = if (activePage == 0) 1 else 0
    val nextTab = BAR_TABS[nextPage]

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Subtle compact bottom fade ONLY on Home & Albums; crisp transparent touch-blocker on Search
        if (isSearchActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .navigationBarsPadding()
                    .height(BarHeight + 10.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            )
        } else if (showBottomFade) {
            val bottomGlowColor = if (track != null) {
                if (isLightMode) lerp(colorScheme.surface, artTint, 0.24f)
                else lerp(colorScheme.surface, artTint, 0.28f)
            } else {
                colorScheme.surface
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.38f to bottomGlowColor.copy(alpha = if (isLightMode) 0.30f else 0.36f),
                            0.74f to lerp(bottomGlowColor, colorScheme.surface, 0.30f).copy(alpha = 0.86f),
                            1.0f to colorScheme.surface,
                        ),
                    )
                    .navigationBarsPadding()
                    .height(BarHeight + 48.dp),
            )
        }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = ChromeMargin, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 3-piece Material 3 Expressive bottom dock:
        // - Searching: full-width opaque M3E Search bar
        // - Song loaded: [Secondary tonal nav box] [Opaque M3E MiniPlayer box] [Primary tonal Search FAB box]
        // - No song: [2-Tab M3E tonal box] [Primary tonal Search FAB box]
        AnimatedContent(
            targetState = isSearchActive,
            transitionSpec = {
                (fadeIn(motion.fastEffects()) + scaleIn(initialScale = 0.96f, animationSpec = motion.fastSpatial())) togetherWith
                    (fadeOut(motion.fastEffects()) + scaleOut(targetScale = 0.96f, animationSpec = motion.fastSpatial()))
            },
            label = "singleRowDockMorph",
        ) { searching ->
            if (searching) {
                val searchAccent = if (track != null) {
                    val base = if (palette.tint != Color.White) palette.tint else palette.top
                    if (base.luminance() < 0.22f) lerp(base, Color.White, 0.45f) else base
                } else colorScheme.primary
                BottomHazySearchBar(
                    query = searchQuery,
                    isSearching = isSearchingYt,
                    backgroundColor = dockSurface,
                    backContainerColor = navSurface,
                    onBackContainerColor = onNavSurface,
                    borderColor = dockBorder,
                    accentColor = searchAccent,
                    onQueryChange = onSearchQueryChange,
                    onClose = onCloseSearch,
                )
            } else if (track != null) {
                val dockCollapsed = LocalDockCollapsed.current
                val collapseP by animateFloatAsState(
                    targetValue = if (dockCollapsed) 1f else 0f,
                    animationSpec = motion.defaultSpatial(),
                    label = "dockCollapseP",
                )
                val clampedP = collapseP.coerceIn(0f, 1f)
                val sideWidth = (BarHeight * (1f - clampedP)).coerceAtLeast(0.dp)
                val sideAlpha = (1f - clampedP * 1.45f).coerceIn(0f, 1f)
                val sideScale = (1f - 0.28f * clampedP).coerceIn(0.65f, 1f)
                val dynamicGap = (ChromeGap * (1f - clampedP)).coerceAtLeast(0.dp)
                val compactHorizontalInset = (80.dp * clampedP).coerceAtLeast(0.dp)
                val compactPillScale = (1f - 0.08f * clampedP).coerceIn(0.90f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = compactHorizontalInset),
                    horizontalArrangement = Arrangement.spacedBy(dynamicGap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sideWidth > 1.dp) {
                        // Left: Home button — collapses away on downward scroll, reappears on upward scroll
                        M3eMorphButton(
                            onClick = { onSelectPage(0) },
                            restCorner = 29.dp,
                            pressedCorner = 14.dp,
                            containerColor = lerp(navSurface, artTint, if (isLightMode) 0.10f else 0.14f),
                            pressedContainerColor = lerp(navSurface, onNavSurface, 0.10f),
                            modifier = Modifier
                                .width(sideWidth)
                                .height(BarHeight)
                                .graphicsLayer {
                                    alpha = sideAlpha
                                    scaleX = sideScale
                                    scaleY = sideScale
                                }
                                .shadow(
                                    elevation = (10.dp * sideAlpha).coerceAtLeast(0.dp),
                                    shape = boxShape,
                                    ambientColor = Color.Black.copy(alpha = 0.32f),
                                    spotColor = Color.Black.copy(alpha = 0.40f),
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Home",
                                tint = onNavSurface,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // Center: Opaque M3E MiniPlayer pill (morphs into sleek single floating pill on scroll)
                    CadenceMiniPlayer(
                        track = track,
                        isPlaying = isPlaying,
                        playbackPositionFlow = playbackPositionFlow,
                        palette = palette,
                        baseBg = dockSurface,
                        onBaseBg = onDockSurface,
                        playBg = playSurface,
                        onPlayBg = onPlaySurface,
                        onExpand = onOpenNowPlaying,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onBoundsChanged = onMiniBoundsChanged,
                        onArtBoundsChanged = onMiniArtBoundsChanged,
                        hideArt = hideMiniArt,
                        onDragExpandDelta = onDragExpandDelta,
                        onDragExpandEnd = onDragExpandEnd,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mini_player")
                            .graphicsLayer {
                                alpha = miniAlpha
                                scaleX = compactPillScale
                                scaleY = compactPillScale
                                transformOrigin = TransformOrigin(0.5f, 0.80f)
                            },
                    )

                    if (sideWidth > 1.dp) {
                        // Right: Content-tinted M3E Search Circle — collapses on downward scroll
                        M3eMorphButton(
                            onClick = onOpenSearch,
                            restCorner = 29.dp,
                            pressedCorner = 14.dp,
                            containerColor = lerp(searchSurface, artTint, if (isLightMode) 0.12f else 0.16f),
                            pressedContainerColor = lerp(searchSurface, onSearchSurface, 0.10f),
                            modifier = Modifier
                                .width(sideWidth)
                                .height(BarHeight)
                                .graphicsLayer {
                                    alpha = sideAlpha
                                    scaleX = sideScale
                                    scaleY = sideScale
                                }
                                .shadow(
                                    elevation = (10.dp * sideAlpha).coerceAtLeast(0.dp),
                                    shape = boxShape,
                                    ambientColor = Color.Black.copy(alpha = 0.32f),
                                    spotColor = Color.Black.copy(alpha = 0.40f),
                                ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = onSearchSurface,
                                modifier = Modifier.size(24.dp),
                            )
                        }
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
                                elevation = 10.dp,
                                shape = boxShape,
                                ambientColor = Color.Black.copy(alpha = 0.32f),
                                spotColor = Color.Black.copy(alpha = 0.40f),
                            )
                            .clip(boxShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(dockSurface, colorScheme.primaryContainer, if (isLightMode) 0.32f else 0.24f),
                                        dockSurface,
                                    ),
                                ),
                            )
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
                                .background(colorScheme.secondaryContainer),
                        )

                        Row(Modifier.fillMaxSize()) {
                            BAR_TABS.forEachIndexed { idx, tab ->
                                val closeness = (1f - abs(clampedPos - idx)).coerceIn(0f, 1f)
                                val tint = lerp(colorScheme.onSurfaceVariant, colorScheme.onSecondaryContainer, closeness)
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

                    M3eMorphButton(
                        onClick = onOpenSearch,
                        restCorner = 29.dp,
                        pressedCorner = 14.dp,
                        containerColor = colorScheme.primaryContainer,
                        pressedContainerColor = colorScheme.primary,
                        modifier = Modifier
                            .size(BarHeight)
                            .shadow(
                                elevation = 10.dp,
                                shape = boxShape,
                                ambientColor = Color.Black.copy(alpha = 0.32f),
                                spotColor = Color.Black.copy(alpha = 0.40f),
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomHazySearchBar(
    query: String,
    isSearching: Boolean,
    backgroundColor: Color,
    backContainerColor: Color,
    onBackContainerColor: Color,
    borderColor: Color,
    accentColor: Color,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    val colorScheme = MaterialTheme.colorScheme
    val searchShape = CircleShape

    // Consume all pointer taps across the full search bar width (including the gap between Back and pill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        horizontalArrangement = Arrangement.spacedBy(ChromeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Single unified M3E Search pill (merged Back + Input + Clear — zero split chrome)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .shadow(
                    elevation = 12.dp,
                    shape = searchShape,
                    ambientColor = Color.Black.copy(alpha = 0.30f),
                    spotColor = Color.Black.copy(alpha = 0.40f),
                )
                .clip(searchShape)
                .background(backgroundColor)
                .padding(start = 8.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3eMorphButton(
                onClick = onClose,
                restCorner = 20.dp,
                pressedCorner = 10.dp,
                containerColor = Color.Transparent,
                pressedContainerColor = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowBack,
                    contentDescription = "Close search",
                    tint = if (backgroundColor.luminance() > 0.38f) Color(0xFF141418) else Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                val searchInk = if (backgroundColor.luminance() > 0.38f) Color(0xFF141418) else Color.White
                if (query.isEmpty()) {
                    Text(
                        "Songs, artists, albums",
                        style = MaterialTheme.typography.bodyLarge,
                        color = searchInk.copy(alpha = 0.58f),
                    )
                }
                var tfv by remember {
                    mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
                }
                LaunchedEffect(query) {
                    if (tfv.text != query) {
                        tfv = TextFieldValue(text = query, selection = TextRange(query.length))
                    }
                }
                LaunchedEffect(Unit) {
                    tfv = tfv.copy(selection = TextRange(tfv.text.length))
                }
                BasicTextField(
                    value = tfv,
                    onValueChange = { next ->
                        tfv = next
                        if (next.text != query) onQueryChange(next.text)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = searchInk,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (isSearching) {
                LoadingIndicator(
                    color = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            } else if (query.isNotEmpty()) {
                M3eMorphButton(
                    onClick = { onQueryChange("") },
                    restCorner = 16.dp,
                    pressedCorner = 8.dp,
                    containerColor = colorScheme.secondaryContainer,
                    pressedContainerColor = colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CadenceMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    playbackPositionFlow: StateFlow<PlaybackPosition>,
    palette: PearArtworkPalette,
    baseBg: Color,
    onBaseBg: Color,
    playBg: Color,
    onPlayBg: Color,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onArtBoundsChanged: (Rect) -> Unit,
    hideArt: Boolean,
    onDragExpandDelta: (Float) -> Unit,
    onDragExpandEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipe = remember { Animatable(0f) }
    val swipeThreshold = with(density) { 36.dp.toPx() }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var isVolumeMode by remember { mutableStateOf(false) }
    var volumeFraction by remember {
        val maxV = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curV = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf(curV.toFloat() / maxV.toFloat())
    }
    var isPillPressed by remember { mutableStateOf(false) }
    var touchLocalPos by remember { mutableStateOf(Offset.Unspecified) }
    val dragRubberX = remember { Animatable(0f) }
    val dragRubberY = remember { Animatable(0f) }
    val pillHeight by animateDpAsState(
        targetValue = if (isVolumeMode) 66.dp else BarHeight,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "miniVolH",
    )
    val pillScale by animateFloatAsState(
        targetValue = when {
            isVolumeMode -> 1.038f
            isPillPressed -> 1.032f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "miniVolScale",
    )
    val touchGlowAlpha by animateFloatAsState(
        targetValue = if (isPillPressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPillPressed) 110 else 240),
        label = "miniTouchGlow",
    )
    val playbackPosState = playbackPositionFlow.collectAsStateWithLifecycle()

    val colorScheme = MaterialTheme.colorScheme
    val miniShape = RoundedCornerShape(29.dp)
    val progressTint = colorScheme.primary.copy(alpha = 0.16f)
    val volumeTint = colorScheme.primary.copy(alpha = 0.32f)

    Box(
        modifier = modifier
            .height(pillHeight)
            .onPlaced { coords ->
                onBoundsChanged(coords.boundsInRoot())
            }
            .graphicsLayer {
                val rx = dragRubberX.value
                val ry = dragRubberY.value
                translationX = rx
                translationY = ry
                scaleX = pillScale + (abs(rx) / 1400f).coerceAtMost(0.025f)
                scaleY = pillScale + (abs(ry) / 900f).coerceAtMost(0.025f)
            }
            .shadow(
                elevation = if (isPillPressed) 14.dp else 10.dp,
                shape = miniShape,
                ambientColor = Color.Black.copy(alpha = 0.32f),
                spotColor = Color.Black.copy(alpha = 0.42f),
            )
            .clip(miniShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        lerp(baseBg, if (palette.tint != Color.White) palette.tint else palette.top, if (baseBg.luminance() > 0.5f) 0.16f else 0.24f),
                        baseBg,
                        lerp(baseBg, palette.bottom, if (baseBg.luminance() > 0.5f) 0.08f else 0.18f),
                    ),
                ),
            )
            .drawBehind {
                val fillFrac = if (isVolumeMode) volumeFraction else playbackPosState.value.progress.coerceIn(0f, 1f)
                val twoShadeFill = if (baseBg.luminance() > 0.45f) {
                    lerp(baseBg, Color.Black, 0.09f)
                } else {
                    lerp(baseBg, Color.White, 0.11f)
                }
                val fillColor = if (isVolumeMode) volumeTint else twoShadeFill
                if (fillFrac > 0.001f) {
                    drawRect(
                        color = fillColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * fillFrac.coerceIn(0f, 1f), size.height),
                    )
                }
            }
            .drawWithContent {
                drawContent()
                if (touchGlowAlpha > 0.01f && touchLocalPos != Offset.Unspecified) {
                    val glowTint = if (baseBg.luminance() > 0.45f) Color.Black else Color.White
                    val center = Offset(
                        x = touchLocalPos.x.coerceIn(0f, size.width),
                        y = touchLocalPos.y.coerceIn(0f, size.height),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowTint.copy(alpha = 0.18f * touchGlowAlpha),
                                glowTint.copy(alpha = 0.06f * touchGlowAlpha),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.height * 1.55f,
                        ),
                    )
                }
            }
            .padding(start = 8.dp, end = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val volOverlayAlpha by animateFloatAsState(
            targetValue = if (isVolumeMode) 1f else 0f,
            animationSpec = tween(140),
            label = "miniVolOverlayAlpha",
        )
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            // Keep pointerInput Row always mounted so entering volume mode never cancels the active drag gesture!
            Row(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 1f - volOverlayAlpha },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                    // Track artwork + title/artist area ONLY handles tap-to-expand, swipe-to-skip, drag-to-expand & hold-to-volume
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(track.id) {
                                val velocityTracker = VelocityTracker()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = true)
                                    isPillPressed = true
                                    touchLocalPos = down.position
                                    val maxRx = with(density) { 12.dp.toPx() }
                                    val maxRy = with(density) { 8.dp.toPx() }
                                    velocityTracker.resetTracking()
                                    velocityTracker.addPointerInputChange(down)

                                    var verticalDrag: Boolean? = null
                                    var sawSlop = false
                                    var releasedEarly = false
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    try {
                                        val slopResult = withTimeoutOrNull(480L) {
                                            val c = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                                                sawSlop = true
                                                touchLocalPos = change.position
                                                val dir = if (overSlop == Offset.Zero) change.position - down.position else overSlop
                                                verticalDrag = abs(dir.y) > abs(dir.x)
                                                change.consume()
                                                velocityTracker.addPointerInputChange(change)
                                                if (verticalDrag == true) {
                                                    totalDy += overSlop.y
                                                    val dampedY = (kotlin.math.tanh((totalDy / 120f).toDouble()) * maxRy).toFloat()
                                                    scope.launch { dragRubberY.snapTo(dampedY) }
                                                    onDragExpandDelta(overSlop.y)
                                                } else {
                                                    totalDx += dir.x
                                                    val snapX = totalDx
                                                    val dampedX = (kotlin.math.tanh((totalDx / 160f).toDouble()) * maxRx).toFloat()
                                                    scope.launch {
                                                        swipe.snapTo(snapX)
                                                        dragRubberX.snapTo(dampedX)
                                                    }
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
                                                    touchLocalPos = change.position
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
                                                    touchLocalPos = change.position
                                                    velocityTracker.addPointerInputChange(change)
                                                    val delta = change.positionChange()
                                                    totalDy += delta.y
                                                    totalDx += delta.x
                                                    val dampedX = (kotlin.math.tanh((totalDx / 180f).toDouble()) * maxRx * 0.7f).toFloat()
                                                    val dampedY = (kotlin.math.tanh((totalDy / 120f).toDouble()) * maxRy).toFloat()
                                                    scope.launch {
                                                        dragRubberX.snapTo(dampedX)
                                                        dragRubberY.snapTo(dampedY)
                                                    }
                                                    onDragExpandDelta(delta.y)
                                                    change.consume()
                                                }
                                            } finally {
                                                val vy = -velocityTracker.calculateVelocity().y
                                                onDragExpandEnd(vy)
                                            }
                                        } else {
                                            drag(slopResult.id) { change ->
                                                touchLocalPos = change.position
                                                val delta = change.positionChange()
                                                change.consume()
                                                velocityTracker.addPointerInputChange(change)
                                                totalDx += delta.x
                                                totalDy += delta.y
                                                val snapX = totalDx
                                                val dampedX = (kotlin.math.tanh((totalDx / 160f).toDouble()) * maxRx).toFloat()
                                                val dampedY = (kotlin.math.tanh((totalDy / 140f).toDouble()) * maxRy * 0.6f).toFloat()
                                                scope.launch {
                                                    swipe.snapTo(snapX)
                                                    dragRubberX.snapTo(dampedX)
                                                    dragRubberY.snapTo(dampedY)
                                                }
                                            }
                                            val vx = velocityTracker.calculateVelocity().x
                                            val dx = totalDx
                                            scope.launch {
                                                when {
                                                    dx < -swipeThreshold || vx < -320f -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        swipe.animateTo(-size.width.toFloat() * 0.55f, tween(120))
                                                        onSkipNext()
                                                        swipe.snapTo(size.width * 0.35f)
                                                    }
                                                    dx > swipeThreshold || vx > 320f -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        swipe.animateTo(size.width.toFloat() * 0.55f, tween(120))
                                                        onSkipPrevious()
                                                        swipe.snapTo(-size.width * 0.35f)
                                                    }
                                                }
                                                swipe.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 460f))
                                            }
                                        }
                                    } finally {
                                        isPillPressed = false
                                        scope.launch {
                                            dragRubberX.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 360f))
                                        }
                                        scope.launch {
                                            dragRubberY.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 360f))
                                        }
                                    }
                                }
                            }
                            .graphicsLayer {
                                translationX = swipe.value
                                alpha = 1f - (abs(swipe.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.7f)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Circular cover (or subtle low-power animated video indicator when Video in mini player is on)
                        val miniCtx = LocalContext.current
                        LaunchedEffect(miniCtx) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(miniCtx) }
                        val videoInMini by com.cadence.music.data.CadenceFeaturePrefs.videoInMiniPlayer.collectAsStateWithLifecycle()
                        val showMiniMotionArt = videoInMini && !track.motionPosterUrl.isNullOrBlank()
                        Box(modifier = Modifier.size(42.dp)) {
                        ArtworkThumb(
                            artUri = track.artUri,
                            paletteKey = track.paletteKey,
                            contentDescription = track.title,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(42.dp)
                                .onGloballyPositioned { coords ->
                                    val r = coords.boundsInRoot()
                                    if (r.width > 0f && r.height > 0f) onArtBoundsChanged(r)
                                }
                                .graphicsLayer {
                                    alpha = if (hideArt) 0f else 1f
                                    if (showMiniMotionArt && isPlaying) {
                                        scaleX = 1.08f
                                        scaleY = 1.08f
                                    }
                                },
                        )
                        if (showMiniMotionArt && !hideArt) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Video",
                                    tint = Color.White,
                                    modifier = Modifier.size(8.dp),
                                )
                            }
                        }
                        }
                        Spacer(Modifier.width(10.dp))
                        AnimatedContent(
                            targetState = track,
                            contentKey = { it.id },
                            transitionSpec = {
                                (slideInHorizontally(spring(dampingRatio = 0.80f, stiffness = 380f)) { it / 3 } + fadeIn(tween(160)))
                                    .togetherWith(slideOutHorizontally(tween(140)) { -it / 3 } + fadeOut(tween(120)))
                            },
                            modifier = Modifier.weight(1f),
                            label = "miniTrackSlide",
                        ) { targetTrack ->
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    targetTrack.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        letterSpacing = (-0.2).sp,
                                    ),
                                    color = onBaseBg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    targetTrack.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = onBaseBg.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    // ReChord-style Play/Pause & Skip Next with blooming circular press wash + bouncy icon spring
                    val playInteraction = remember { MutableInteractionSource() }
                    val playPressed by playInteraction.collectIsPressedAsState()
                    val playWashProgress by animateFloatAsState(
                        targetValue = if (playPressed) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.66f, stiffness = 420f),
                        label = "miniPlayWash",
                    )
                    val playPressScale by animateFloatAsState(
                        targetValue = if (playPressed) 0.82f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
                        label = "miniPlayPressScale",
                    )
                    val playTogglePop = remember { Animatable(1f) }
                    LaunchedEffect(isPlaying) {
                        playTogglePop.snapTo(0.76f)
                        playTogglePop.animateTo(
                            1f,
                            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    val s = 0.58f + 0.44f * playWashProgress
                                    scaleX = s
                                    scaleY = s
                                    alpha = playWashProgress
                                }
                                .clip(CircleShape)
                                .background(onBaseBg.copy(alpha = 0.14f)),
                        )
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = onBaseBg,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    val s = playPressScale * playTogglePop.value
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    val nextPressed by nextInteraction.collectIsPressedAsState()
                    val nextWashProgress by animateFloatAsState(
                        targetValue = if (nextPressed) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.66f, stiffness = 420f),
                        label = "miniNextWash",
                    )
                    val nextPressScale by animateFloatAsState(
                        targetValue = if (nextPressed) 0.82f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
                        label = "miniNextPressScale",
                    )
                    var nextPulse by remember { mutableIntStateOf(0) }
                    val nextKickX = remember { Animatable(0f) }
                    LaunchedEffect(nextPulse) {
                        if (nextPulse > 0) {
                            nextKickX.snapTo(0f)
                            nextKickX.animateTo(6.5f, tween(80))
                            nextKickX.animateTo(
                                0f,
                                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = nextInteraction,
                                indication = null,
                                onClick = {
                                    nextPulse = (nextPulse % 64) + 1
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSkipNext()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    val s = 0.58f + 0.44f * nextWashProgress
                                    scaleX = s
                                    scaleY = s
                                    alpha = nextWashProgress
                                }
                                .clip(CircleShape)
                                .background(onBaseBg.copy(alpha = 0.14f)),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = onBaseBg,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = nextPressScale
                                    scaleY = nextPressScale
                                    translationX = nextKickX.value.dp.toPx()
                                },
                        )
                    }
                }

            if (volOverlayAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = volOverlayAlpha }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Volume",
                        tint = onBaseBg,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Volume",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        ),
                        color = onBaseBg,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(volumeFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = onBaseBg,
                    )
                }
            }
        }
    }
}
