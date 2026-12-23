package com.cadence.music.appleui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full-screen Now Playing overlay with interruptible ZoomTransition (0f..1f),
 * 1:1 Pixel 8a ruler geometry, retained iOS volume bar, and pinned bottom dock
 * shared seamlessly across Artwork, Lyrics, and Up Next modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleNowPlayingOverlay(
    expansion: Animatable<Float, AnimationVector1D>,
    track: AppleTrack,
    queue: List<AppleTrack>,
    isPlaying: Boolean,
    progressFraction: Float,
    volumeFraction: Float,
    mode: PlayerMode,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: AppleRepeatMode,
    autoplayEnabled: Boolean,
    vocalLevel: Float,
    backgroundMotionEnabled: Boolean,
    fullBleedPosterEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onVocalLevelChange: (Float) -> Unit,
    onToggleBackgroundMotion: (Boolean) -> Unit,
    onToggleFullBleedPoster: (Boolean) -> Unit,
    onSelectTrack: (AppleTrack) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = expansion.value
    if (progress <= 0.004f) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var showMoreSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val viewportHeightDp = maxHeight
        val cornerRadius = ((1f - progress) * 28f).dp
        val translateY = (1f - progress) * fullHeightPx * 0.88f
        val scale = 0.90f + 0.10f * progress

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = translateY
                    scaleX = scale
                    scaleY = scale
                    alpha = (progress * 1.4f).coerceIn(0f, 1f)
                    shape = RoundedCornerShape(cornerRadius)
                    clip = true
                }
                .pointerInput(fullHeightPx) {
                    val tracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch {
                                val deltaProgress = -dragAmount / fullHeightPx
                                val raw = expansion.value + deltaProgress
                                val adjusted = when {
                                    raw > 1f -> 1f + AppleMotion.rubberband(raw - 1f, 0.25f)
                                    raw < 0f -> AppleMotion.rubberband(raw, 0.25f)
                                    else -> raw
                                }
                                expansion.snapTo(adjusted)
                            }
                        },
                        onDragEnd = {
                            val vY = tracker.calculateVelocity().y
                            val normVelocity = -vY / fullHeightPx
                            val target = AppleMotion.resolveSnapTarget(
                                current = expansion.value,
                                velocityPxPerSec = -vY * 0.0008f,
                                anchors = floatArrayOf(0f, 1f)
                            )
                            scope.launch {
                                expansion.animateTo(
                                    targetValue = target,
                                    animationSpec = AppleMotion.springSpec(
                                        dampingRatio = if (kotlin.math.abs(vY) > 300f) 0.86f else 1.0f,
                                        responseSec = 0.34f
                                    ),
                                    initialVelocity = normVelocity
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                expansion.animateTo(
                                    targetValue = if (expansion.value >= 0.5f) 1f else 0f,
                                    animationSpec = AppleMotion.springSpec(1.0f, 0.32f)
                                )
                            }
                        }
                    )
                }
        ) {
            // Option 3: Pre-blurred artwork bitmap backdrop (+ optional breathing motion)
            PreBlurredTrackBackdrop(
                track = track,
                backgroundMotionEnabled = backgroundMotionEnabled
            )

            // Full-bleed motion poster fills upper ~64% when in ARTWORK mode & poster active
            if (mode == PlayerMode.ARTWORK && fullBleedPosterEnabled) {
                FullBleedMotionPoster(
                    track = track,
                    backgroundMotionEnabled = backgroundMotionEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(viewportHeightDp * 0.64f)
                        .align(Alignment.TopCenter)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top grabber pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            scope.launch {
                                expansion.animateTo(0f, AppleMotion.springSpec(1.0f, 0.34f))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(AppleRuler.GrabberWidth)
                            .height(AppleRuler.GrabberHeight)
                            .clip(CircleShape)
                            .background(Color(0x47FFFFFF))
                    )
                }

                // Dynamic upper content region (Artwork OR Lyrics OR Queue)
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "player_mode_switch"
                ) { currentMode ->
                    when (currentMode) {
                        PlayerMode.ARTWORK -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (!fullBleedPosterEnabled) {
                                    // Standard 1:1 Pixel 8a rounded-square artwork card (308dp, scaled safely on shorter screens)
                                    val adaptiveArtSize = (viewportHeightDp - 470.dp).coerceIn(220.dp, AppleRuler.ArtworkSize)
                                    val artScale by animateFloatAsState(
                                        targetValue = if (isPlaying) 1.0f else 0.88f,
                                        animationSpec = AppleMotion.springSpec(0.84f, 0.38f),
                                        label = "art_play_scale"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        EditorialArtwork(
                                            track = track,
                                            cornerRadius = AppleRuler.ArtworkRadius,
                                            elevation = 24.dp,
                                            modifier = Modifier
                                                .size(adaptiveArtSize)
                                                .graphicsLayer {
                                                    scaleX = artScale
                                                    scaleY = artScale
                                                }
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }

                                // Title / Artist / Star / More row (32dp gutters)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppleRuler.PlayerGutter)
                                        .padding(bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FadingMarqueeText(
                                            text = track.title,
                                            style = TextStyle(
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = (-0.4).sp
                                            ),
                                            color = ApplePalette.VibrancyPrimary
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        FadingMarqueeText(
                                            text = track.artist,
                                            style = TextStyle(
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Normal,
                                                letterSpacing = (-0.2).sp
                                            ),
                                            color = ApplePalette.VibrancySecondary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    PlayerActionCircle(
                                        icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Favorite",
                                        tint = ApplePalette.VibrancyPrimary,
                                        onClick = onToggleFavorite
                                    )
                                    Spacer(Modifier.width(AppleRuler.ActionCircleGap))
                                    PlayerActionCircle(
                                        icon = Icons.Rounded.MoreVert,
                                        contentDescription = "More",
                                        tint = ApplePalette.VibrancyPrimary,
                                        onClick = { showMoreSheet = true }
                                    )
                                }
                            }
                        }

                        PlayerMode.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                CompactPlayerTopHeader(
                                    track = track,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = onToggleFavorite,
                                    onOpenMore = { showMoreSheet = true },
                                    onTapArtwork = { onModeChange(PlayerMode.ARTWORK) }
                                )
                                AppleLyricsBody(
                                    track = track,
                                    currentTimeSec = progressFraction * track.durationSec,
                                    vocalLevel = vocalLevel,
                                    onVocalLevelChange = onVocalLevelChange,
                                    onSeekToSec = { sec ->
                                        onSeekFraction((sec.toFloat() / track.durationSec).coerceIn(0f, 1f))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        PlayerMode.QUEUE -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                CompactPlayerTopHeader(
                                    track = track,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = onToggleFavorite,
                                    onOpenMore = { showMoreSheet = true },
                                    onTapArtwork = { onModeChange(PlayerMode.ARTWORK) }
                                )
                                AppleQueueBody(
                                    currentTrack = track,
                                    queue = queue,
                                    shuffleEnabled = shuffleEnabled,
                                    repeatMode = repeatMode,
                                    autoplayEnabled = autoplayEnabled,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onToggleAutoplay = onToggleAutoplay,
                                    onClearHistory = {},
                                    onSelectTrack = onSelectTrack,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // PINNED BOTTOM DOCK — Identical geometry across Player, Lyrics, and Up Next
                PinnedPlayerBottomDock(
                    track = track,
                    isPlaying = isPlaying,
                    progressFraction = progressFraction,
                    volumeFraction = volumeFraction,
                    mode = mode,
                    onTogglePlay = onTogglePlay,
                    onSkipPrev = onSkipPrev,
                    onSkipNext = onSkipNext,
                    onSeekFraction = onSeekFraction,
                    onVolumeChange = onVolumeChange,
                    onModeChange = onModeChange
                )
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ApplePalette.DarkSurface,
            contentColor = ApplePalette.VibrancyPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Player Appearance",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ApplePalette.VibrancyPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Motion", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • Subtle breathing on pre-blurred artwork",
                            fontSize = 12.sp,
                            color = ApplePalette.VibrancySecondary
                        )
                    }
                    Switch(
                        checked = backgroundMotionEnabled,
                        onCheckedChange = onToggleBackgroundMotion,
                        colors = SwitchDefaults.colors(checkedTrackColor = ApplePalette.BrandRed)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Full-Bleed Motion Poster", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Switch between edge-to-edge poster and 308dp artwork card",
                            fontSize = 12.sp,
                            color = ApplePalette.VibrancySecondary
                        )
                    }
                    Switch(
                        checked = fullBleedPosterEnabled,
                        onCheckedChange = onToggleFullBleedPoster,
                        colors = SwitchDefaults.colors(checkedTrackColor = ApplePalette.BrandRed)
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun PinnedPlayerBottomDock(
    track: AppleTrack,
    isPlaying: Boolean,
    progressFraction: Float,
    volumeFraction: Float,
    mode: PlayerMode,
    onTogglePlay: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.PlayerGutter)
            .padding(top = 6.dp, bottom = 14.dp)
    ) {
        // 1. Liquid Pill Scrubber (7dp -> 12dp on touch)
        LiquidPillSlider(
            value = progressFraction,
            onValueChange = onSeekFraction,
            idleHeight = AppleRuler.ScrubberHeight,
            activeHeight = AppleRuler.ScrubberActiveHeight
        )
        Spacer(Modifier.height(8.dp))

        // Timestamp + centered Lossless/Dolby Atmos pill + remaining time
        val elapsed = (progressFraction * track.durationSec).roundToInt()
        val remaining = (track.durationSec - elapsed).coerceAtLeast(0)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTimeSeconds(elapsed),
                color = ApplePalette.VibrancyTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier
                    .height(AppleRuler.LosslessHeight)
                    .clip(RoundedCornerShape(AppleRuler.LosslessRadius))
                    .background(ApplePalette.VibrancyFill)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = track.badgeLabel,
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "-${formatTimeSeconds(remaining)}",
                color = ApplePalette.VibrancyTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(16.dp))

        // 2. Transport Controls (45dp Rewind, 39dp Play/Pause, 45dp Forward)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportGlyphButton(
                icon = Icons.Rounded.FastRewind,
                contentDescription = "Previous",
                glyphWidth = AppleRuler.TransportSkipWidth,
                glyphHeight = AppleRuler.TransportSkipHeight,
                onClick = onSkipPrev
            )
            TransportGlyphButton(
                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                glyphWidth = AppleRuler.TransportPlaySize,
                glyphHeight = AppleRuler.TransportPlaySize,
                onClick = onTogglePlay
            )
            TransportGlyphButton(
                icon = Icons.Rounded.FastForward,
                contentDescription = "Next",
                glyphWidth = AppleRuler.TransportSkipWidth,
                glyphHeight = AppleRuler.TransportSkipHeight,
                onClick = onSkipNext
            )
        }

        Spacer(Modifier.height(16.dp))

        // 3. Retained iOS Volume Bar (6dp -> 10dp on touch)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                contentDescription = "Volume down",
                tint = ApplePalette.VibrancyTertiary,
                modifier = Modifier.size(16.dp)
            )
            LiquidPillSlider(
                value = volumeFraction,
                onValueChange = onVolumeChange,
                idleHeight = AppleRuler.VolumeHeight,
                activeHeight = AppleRuler.VolumeActiveHeight,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Volume up",
                tint = ApplePalette.VibrancyTertiary,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        // 4. Bottom 3 Mode Icons (Lyrics, Cast, Queue) on symmetric 3-column centers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerModeToggleButton(
                icon = Icons.Rounded.FormatQuote,
                contentDescription = "Lyrics",
                active = mode == PlayerMode.LYRICS,
                onClick = {
                    onModeChange(if (mode == PlayerMode.LYRICS) PlayerMode.ARTWORK else PlayerMode.LYRICS)
                }
            )
            PlayerModeToggleButton(
                icon = Icons.Rounded.Cast,
                contentDescription = "AirPlay & Cast",
                active = false,
                onClick = {}
            )
            PlayerModeToggleButton(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                contentDescription = "Up Next",
                active = mode == PlayerMode.QUEUE,
                onClick = {
                    onModeChange(if (mode == PlayerMode.QUEUE) PlayerMode.ARTWORK else PlayerMode.QUEUE)
                }
            )
        }
    }
}

@Composable
fun LiquidPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    idleHeight: androidx.compose.ui.unit.Dp,
    activeHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) activeHeight else idleHeight,
        animationSpec = AppleMotion.springSpec(0.85f, 0.22f),
        label = "slider_height"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onValueChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onValueChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(ApplePalette.VibrancyFaint)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.02f, 1f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(if (dragging) Color.White else ApplePalette.VibrancyPrimary)
            )
        }
    }
}

@Composable
private fun TransportGlyphButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    glyphWidth: androidx.compose.ui.unit.Dp,
    glyphHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = AppleMotion.springSpec(0.8f, 0.16f),
        label = "transport_press"
    )
    Box(
        modifier = Modifier
            .size(AppleRuler.TransportTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) Color(0x26FFFFFF) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ApplePalette.VibrancyPrimary,
            modifier = Modifier.size(width = glyphWidth, height = glyphHeight)
        )
    }
}

@Composable
private fun PlayerModeToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = AppleRuler.ModePillWidth, height = AppleRuler.ModePillHeight)
            .clip(RoundedCornerShape(AppleRuler.ModePillRadius))
            .background(if (active) Color(0xD9FFFFFF) else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF2B1B14) else ApplePalette.VibrancySecondary,
            modifier = Modifier.size(AppleRuler.ModeIconSize)
        )
    }
}
