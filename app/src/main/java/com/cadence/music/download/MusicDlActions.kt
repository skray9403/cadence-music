package com.cadence.music.download

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.cadence.music.model.Track

@Immutable
data class MusicDlActions(
    val onDownloadFromUrl: (String) -> Unit = {},
    val onDownloadAllTracks: (List<Track>, String) -> Unit = { _, _ -> },
    val onCancelDownload: (String) -> Unit = {},
    val onRetryDownload: (String) -> Unit = {},
    val onClearCompleted: () -> Unit = {},
    val onToggleAutoDownloadOnPlay: (Boolean) -> Unit = {},
    val onToggleExportToMusicFolder: (Boolean) -> Unit = {},
)

val LocalMusicDlActions = staticCompositionLocalOf { MusicDlActions() }
