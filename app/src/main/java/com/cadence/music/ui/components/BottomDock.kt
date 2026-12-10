package com.cadence.music.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.DockStyle
import com.cadence.music.model.Track
import com.cadence.music.ui.navigation.LibraryRoute
import com.cadence.music.ui.navigation.SearchRoute

/**
 * Exact 3-island single-row floating bottom dock matching the Pear Music / Apple Music reference:
 * [ (Library Circle)   ( Circular Art · Bold Title · Play )   (Search Circle) ]
 * Solid obsidian islands with subtle 1dp metallic rim — zero liquid glass blur.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CadenceBottomDock(
    dockStyle: DockStyle,
    currentRoute: NavKey,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    isScrollMorphed: Boolean,
    onSelectRoute: (NavKey) -> Unit,
    onToggleMorph: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val islandFill = MaterialTheme.colorScheme.surfaceContainer
    val metallicRim = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.10f),
            Color.White.copy(alpha = 0.16f)
        )
    )
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val isSearchActive = currentRoute == SearchRoute
    val isLibraryActive = !isSearchActive

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Island: Library Circle (58dp)
        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(islandFill)
                .border(1.dp, metallicRim, CircleShape)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectRoute(LibraryRoute)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = "Library",
                tint = if (isLibraryActive) accent else onSurface,
                modifier = Modifier.size(25.dp)
            )
        }

        // Center Island: Single-row Solid Miniplayer Pill (58dp height)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(58.dp)
                .shadow(16.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(islandFill)
                .border(1.dp, metallicRim, CircleShape)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccumulated < -44f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipNext()
                            } else if (dragAccumulated > 44f) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipPrevious()
                            }
                            dragAccumulated = 0f
                        },
                        onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
                    )
                }
                .clickable(onClick = onOpenNowPlaying)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                val artMod = if (sharedTransitionScope != null && animatedVisibilityScope != null && track != null) {
                    with(sharedTransitionScope) {
                        Modifier
                            .size(42.dp)
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "art_${track.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    }
                } else {
                    Modifier.size(42.dp)
                }

                ArtworkThumb(
                    artUri = track?.artUri,
                    paletteKey = track?.paletteKey ?: "cobalt",
                    contentDescription = track?.title,
                    shape = CircleShape,
                    showHairlineBorder = true,
                    modifier = artMod
                )

                val titleMod = if (sharedTransitionScope != null && animatedVisibilityScope != null && track != null) {
                    with(sharedTransitionScope) {
                        Modifier
                            .weight(1f)
                            .sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "title_${track.id}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    }
                } else {
                    Modifier.weight(1f)
                }

                Text(
                    text = track?.title ?: "Cadence",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = titleMod
                )

                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePlayPause()
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Right Island: Search Circle (58dp)
        Box(
            modifier = Modifier
                .size(58.dp)
                .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(islandFill)
                .border(1.dp, metallicRim, CircleShape)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectRoute(SearchRoute)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = if (isSearchActive) accent else onSurface,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}
