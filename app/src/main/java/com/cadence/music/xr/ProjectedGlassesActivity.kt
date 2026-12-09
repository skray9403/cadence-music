package com.cadence.music.xr

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.xr.glimmer.ButtonGroup
import androidx.xr.glimmer.Card
import androidx.xr.glimmer.GlimmerTheme
import androidx.xr.glimmer.Icon
import androidx.xr.glimmer.IconButton
import androidx.xr.glimmer.IconToggleButton
import androidx.xr.glimmer.Text
import androidx.xr.glimmer.TitleChip
import androidx.xr.glimmer.TitleChipDefaults
import androidx.xr.glimmer.onIndirectPointerGesture
import com.cadence.music.playback.CadencePlaybackService
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

/**
 * Projected Android XR Display Glasses activity built with Jetpack Compose Glimmer.
 * - Uses Color.Black additive background (100% transparent on optical waveguide lenses)
 * - Bottom-aligned single-card layout with sibling ButtonGroup (never nested inside Card)
 * - Supports temple touchpad swipe-forward/backward via Modifier.onIndirectPointerGesture
 */
class ProjectedGlassesActivity : ComponentActivity() {

    private var controller: MediaController? = null
    private var trackTitle by mutableStateOf("Sunlit Courtyard")
    private var trackArtist by mutableStateOf("Maren Lind · Cadence")
    private var isPlaying by mutableStateOf(false)

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ComposeUiFlags.isInitialFocusOnFocusableAvailable = true
        connectSession()

        setContent {
            GlimmerTheme {
                GlimmerNowPlayingHud(
                    title = trackTitle,
                    artist = trackArtist,
                    isPlaying = isPlaying,
                    onTogglePlayPause = {
                        val c = controller
                        if (c != null && c.mediaItemCount > 0) {
                            if (c.isPlaying) c.pause() else c.play()
                        } else {
                            isPlaying = !isPlaying
                        }
                    },
                    onSkipNext = { controller?.seekToNextMediaItem() },
                    onSkipPrevious = { controller?.seekToPreviousMediaItem() }
                )
            }
        }
    }

    private fun connectSession() {
        lifecycleScope.launch {
            val token = SessionToken(
                this@ProjectedGlassesActivity,
                ComponentName(this@ProjectedGlassesActivity, CadencePlaybackService::class.java)
            )
            val mediaController = runCatching {
                MediaController.Builder(this@ProjectedGlassesActivity, token).buildAsync().await()
            }.getOrNull() ?: return@launch

            controller = mediaController
            syncMetadata(mediaController)
            mediaController.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    syncMetadata(mediaController)
                }
            })
        }
    }

    private fun syncMetadata(mediaController: MediaController) {
        val meta = mediaController.mediaMetadata
        meta.title?.toString()?.takeIf { it.isNotBlank() }?.let { trackTitle = it }
        meta.artist?.toString()?.takeIf { it.isNotBlank() }?.let { trackArtist = it }
        isPlaying = mediaController.isPlaying
    }

    override fun onDestroy() {
        controller?.release()
        controller = null
        super.onDestroy()
    }
}

@Composable
private fun GlimmerNowPlayingHud(
    title: String,
    artist: String,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onIndirectPointerGesture(
                enabled = true,
                onSwipeForward = onSkipNext,
                onSwipeBackward = onSkipPrevious,
                onClick = onTogglePlayPause
            )
            .focusTarget()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TitleChip { Text("Cadence") }
            Spacer(Modifier.height(TitleChipDefaults.associatedContentSpacing))

            Card(
                focusable = false,
                title = { Text(title, style = GlimmerTheme.typography.titleMedium) },
                subtitle = { Text(artist, style = GlimmerTheme.typography.titleSmall) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Now Playing",
                        modifier = Modifier.size(GlimmerTheme.iconSizes.medium)
                    )
                }
            ) {
                Text(
                    text = if (isPlaying) "Playing · Swipe temple to skip" else "Paused · Tap to resume",
                    style = GlimmerTheme.typography.bodySmall
                )
            }

            // Sibling ButtonGroup placed below non-focusable Card (never nested inside Card)
            ButtonGroup(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onSkipPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        modifier = Modifier.size(GlimmerTheme.iconSizes.medium)
                    )
                }
                IconToggleButton(
                    checked = isPlaying,
                    onCheckedChange = { onTogglePlayPause() }
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(GlimmerTheme.iconSizes.medium)
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        modifier = Modifier.size(GlimmerTheme.iconSizes.medium)
                    )
                }
            }
        }
    }
}
