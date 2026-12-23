package com.cadence.music.appleui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

fun tabIcon(tab: AppleNavTab): ImageVector = when (tab) {
    AppleNavTab.Home -> Icons.Rounded.Home
    AppleNavTab.New -> Icons.Rounded.GridView
    AppleNavTab.Radio -> Icons.Rounded.Podcasts
    AppleNavTab.Library -> Icons.Rounded.LibraryMusic
}

/**
 * Exact iOS 26 2-row <-> 1-row 3-pill morphing bottom chrome using crisp SOLID elevated pills
 * (zero Haze/glass on both nav bar and mini-player), anchored above a 140dp bottom fade scrim
 * so scrolling list content never bleeds behind tab labels.
 */
@Composable
fun AppleMorphingBottomChrome(
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    onSelectTab: (AppleNavTab) -> Unit,
    onSearchClick: () -> Unit,
    currentTrack: AppleTrack,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onExpandPlayer: () -> Unit,
    onMiniPlayerDragDelta: (Float) -> Unit,
    onMiniPlayerDragEnd: (Float) -> Unit,
    isCollapsed: Boolean,
    onRestoreTabs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val morph by animateFloatAsState(
        targetValue = if (isCollapsed) 1f else 0f,
        animationSpec = AppleMotion.springSpec(dampingRatio = 0.92f, responseSec = 0.36f),
        label = "bottom_chrome_morph"
    )

    Box(modifier = modifier.fillMaxWidth()) {
        // Bottom edge fade scrim eliminates text collision behind floating pills
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(AppleRuler.BottomScrimHeight)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.38f to Color(0xCC000000),
                        1.0f to Color(0xFA000000)
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(AppleRuler.NavPillHeight + AppleRuler.MiniPlayerExpandedHeight + AppleRuler.MiniPlayerRowGap)
        ) {
            val totalWidth = maxWidth
            val circleSize = AppleRuler.NavPillHeight // 56.dp
            val gap = AppleRuler.NavSearchGap // 10.dp

            // 1. Left 4-Tab Pill (morphs from full 4-tab capsule -> 56dp active-tab circle)
            val expandedTabWidth = (totalWidth - circleSize - gap).coerceAtLeast(circleSize)
            val tabPillWidth = lerp(expandedTabWidth, circleSize, morph)

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(tabPillWidth)
                    .height(circleSize)
                    .shadow(14.dp, CircleShape, ambientColor = Color(0x99000000), spotColor = Color(0x99000000))
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillDark)
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .clickable(enabled = morph > 0.6f) { onRestoreTabs() },
                contentAlignment = Alignment.Center
            ) {
                // Expanded 4-tab row
                val tabsAlpha = (1f - morph * 2.1f).coerceIn(0f, 1f)
                if (tabsAlpha > 0.01f) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 5.dp, vertical = 4.dp)
                            .alpha(tabsAlpha),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppleNavTab.entries.forEach { tab ->
                            val selected = !isSearchActive && tab == selectedTab
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val pressScale by animateFloatAsState(
                                targetValue = if (pressed) 0.94f else 1f,
                                animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
                                label = "tab_press"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = pressScale
                                        scaleY = pressScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) ApplePalette.SolidPillActiveCapsule else Color.Transparent
                                    )
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null
                                    ) { onSelectTab(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tab.label,
                                        tint = if (selected) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        color = if (selected) ApplePalette.BrandRed else ApplePalette.VibrancySecondary,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Collapsed single active-tab icon
                val iconAlpha = ((morph - 0.45f) * 2.1f).coerceIn(0f, 1f)
                if (iconAlpha > 0.01f) {
                    Icon(
                        imageVector = tabIcon(selectedTab),
                        contentDescription = "Expand navigation",
                        tint = ApplePalette.BrandRed,
                        modifier = Modifier
                            .size(24.dp)
                            .alpha(iconAlpha)
                    )
                }
            }

            // 2. Right Detached Circular Search Pill (anchored)
            val searchInteraction = remember { MutableInteractionSource() }
            val searchPressed by searchInteraction.collectIsPressedAsState()
            val searchScale by animateFloatAsState(
                targetValue = if (searchPressed) 0.92f else 1f,
                animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
                label = "search_press"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(circleSize)
                    .graphicsLayer {
                        scaleX = searchScale
                        scaleY = searchScale
                    }
                    .shadow(14.dp, CircleShape, ambientColor = Color(0x99000000), spotColor = Color(0x99000000))
                    .clip(CircleShape)
                    .background(
                        if (isSearchActive) ApplePalette.SolidPillActiveCapsule else ApplePalette.SolidPillDark
                    )
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .clickable(
                        interactionSource = searchInteraction,
                        indication = null
                    ) { onSearchClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = if (isSearchActive) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }

            // 3. Solid Non-Glass Mini-Player Pill (drops from Row 1 into Row 2 center gap on scroll)
            val miniStart = lerp(0.dp, circleSize + gap, morph)
            val miniWidth = lerp(totalWidth, (totalWidth - (circleSize + gap) * 2).coerceAtLeast(120.dp), morph)
            val miniHeight = lerp(AppleRuler.MiniPlayerExpandedHeight, circleSize, morph)
            val miniYOffsetDp = lerp(-(circleSize + AppleRuler.MiniPlayerRowGap), 0.dp, morph)
            val miniArtSize = lerp(38.dp, 34.dp, morph)
            val nextButtonAlpha = (1f - morph * 2.2f).coerceIn(0f, 1f)

            val miniInteraction = remember { MutableInteractionSource() }
            val miniPressed by miniInteraction.collectIsPressedAsState()
            val miniScale by animateFloatAsState(
                targetValue = if (miniPressed) 0.98f else 1f,
                animationSpec = AppleMotion.springSpec(1.0f, 0.16f),
                label = "mini_press"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(miniStart.roundToPx(), miniYOffsetDp.roundToPx()) }
                    .width(miniWidth)
                    .height(miniHeight)
                    .graphicsLayer {
                        scaleX = miniScale
                        scaleY = miniScale
                    }
                    .shadow(16.dp, CircleShape, ambientColor = Color(0xAA000000), spotColor = Color(0xAA000000))
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillElevated)
                    .border(1.dp, ApplePalette.SolidPillBorder, CircleShape)
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                onMiniPlayerDragDelta(dragAmount)
                            },
                            onDragEnd = {
                                onMiniPlayerDragEnd(tracker.calculateVelocity().y)
                            },
                            onDragCancel = {
                                onMiniPlayerDragEnd(0f)
                            }
                        )
                    }
                    .clickable(
                        interactionSource = miniInteraction,
                        indication = null
                    ) { onExpandPlayer() }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialArtwork(
                        track = currentTrack,
                        cornerRadius = if (morph > 0.5f) 17.dp else 7.dp,
                        modifier = Modifier.size(miniArtSize)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (morph < 0.45f) {
                            Text(
                                text = currentTrack.artist,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alpha((1f - morph * 2.5f).coerceIn(0f, 1f))
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { onTogglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ApplePalette.VibrancyPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (nextButtonAlpha > 0.05f) {
                        Box(
                            modifier = Modifier
                                .size((36f * nextButtonAlpha).roundToInt().dp)
                                .alpha(nextButtonAlpha)
                                .clip(CircleShape)
                                .clickable { onSkipNext() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Next",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
