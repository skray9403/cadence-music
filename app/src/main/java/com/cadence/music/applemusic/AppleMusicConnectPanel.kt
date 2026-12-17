package com.cadence.music.applemusic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.cadence.music.model.Track

data class AppleMusicDirectActions(
    val manager: AppleMusicDirectSessionManager,
    val onOpenPlaylist: (String) -> Unit = {},
    val onPlayPlaylistTrack: (Track) -> Unit = {},
    val onRefreshLibrary: () -> Unit = {},
    val onClosePlaylist: () -> Unit = {},
)

val LocalAppleMusicDirect = staticCompositionLocalOf<AppleMusicDirectActions?> { null }

@Composable
fun AppleMusicConnectPanel(
    modifier: Modifier = Modifier,
    onConnectionChanged: (Boolean) -> Unit = {},
) {
    val actions = LocalAppleMusicDirect.current ?: return
    val state by actions.manager.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        onConnectionChanged(state is AppleMusicDirectState.Connected)
    }
    AppleMusicDirectConnectPanel(
        manager = actions.manager,
        modifier = modifier,
    )
}
