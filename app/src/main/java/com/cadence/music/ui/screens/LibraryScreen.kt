package com.cadence.music.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.navigation.LibraryRoute
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    reselectEvents: SharedFlow<NavKey>,
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onSelectFilter: (LibraryFilter) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onShuffleAll: () -> Unit,
    onOpenAlbums: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
    onOpenYtCollection: (String) -> Unit = {},
    onRefreshYouTube: () -> Unit = {},
    onOpenAppleMusicPlaylist: (String) -> Unit = {},
    onPlayAppleMusicPlaylistTrack: (Track) -> Unit = onPlayTrack,
    onRefreshAppleMusicLibrary: () -> Unit = {},
    onCloseAppleMusicPlaylist: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val filteredTracks = remember(uiState.tracks, uiState.activeFilter, uiState.favoriteIds) {
        uiState.filteredTracks
    }
    val losslessCount = remember(uiState.tracks) { uiState.tracks.count { it.isLossless } }
    val dividerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f)

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { route ->
            if (route == LibraryRoute) {
                listState.animateScrollToItem(0)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_tracks")
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollConnection)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomInsetPadding)
    ) {
        // Bold Apple/Pear Library Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isLoadingYtHome || uiState.isLoadingYtBrowse) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp).padding(end = 4.dp)
                        )
                    } else {
                        IconButton(onClick = onRefreshYouTube) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh YouTube Music",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (uiState.isAppleMusicConnected) {
            item(key = "apple_music_library_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apple Music",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Your library",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.isLoadingAppleMusicLibrary) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        IconButton(onClick = onRefreshAppleMusicLibrary) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Apple Music library",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (uiState.appleMusicPlaylists.isNotEmpty()) {
                item(key = "apple_music_playlists") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = uiState.appleMusicPlaylists,
                            key = { "apple-playlist-" + it.id },
                        ) { playlist ->
                            Surface(
                                onClick = { onOpenAppleMusicPlaylist(playlist.id) },
                                modifier = Modifier.width(172.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(25.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playlist.name.ifBlank { "Untitled playlist" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = playlist.trackCount?.let { it.toString() + " songs" } ?: "Playlist",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!uiState.isLoadingAppleMusicLibrary && uiState.appleMusicLibraryError == null) {
                item(key = "apple_music_library_empty") {
                    Text(
                        text = "No playlists found in this Apple Music library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
            uiState.appleMusicLibraryError?.let { error ->
                item(key = "apple_music_library_error") {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }
            uiState.activeAppleMusicPlaylistId?.let { activeId ->
                val activePlaylist = uiState.appleMusicPlaylists.firstOrNull { it.id == activeId }
                item(key = "apple_music_active_playlist_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activePlaylist?.name ?: "Apple Music playlist",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = uiState.appleMusicPlaylistTracks.size.toString() + " tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onCloseAppleMusicPlaylist) {
                            Text("Close")
                        }
                    }
                }
                if (uiState.isLoadingAppleMusicLibrary && uiState.appleMusicPlaylistTracks.isEmpty()) {
                    item(key = "apple_music_playlist_loading") {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).size(22.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
                items(
                    items = uiState.appleMusicPlaylistTracks,
                    key = { "apple-playlist-track-" + (it.appleMusicLibraryId ?: it.id.toString()) },
                ) { track ->
                    val current = track.id == uiState.currentTrack?.id
                    TrackListRow(
                        track = track,
                        isCurrent = current,
                        isPlaying = current && uiState.isPlaying,
                        onClick = { onPlayAppleMusicPlaylistTrack(track) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                        thickness = 0.5.dp,
                        color = dividerColor,
                    )
                }
            }
        }

        if (uiState.ytRecommendedTracks.isNotEmpty()) {
            item(key = "yt_recommended_shelf") {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Recommended For You",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "YouTube Music",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.ytRecommendedTracks, key = { "yt-rec-${it.ytVideoId ?: it.id}" }) { ytTrack ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(ytTrack) }
                            ) {
                                ArtworkThumb(
                                    artUri = ytTrack.artUri,
                                    paletteKey = ytTrack.paletteKey,
                                    contentDescription = ytTrack.title,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(136.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = ytTrack.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (uiState.currentTrack?.id == ytTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ytTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        uiState.ytHomeShelves.take(5).forEachIndexed { shelfIdx, shelf ->
            item(key = "yt_shelf_${shelfIdx}_${shelf.title}") {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(shelf.tracks, key = { "sh-${shelfIdx}-t-${it.ytVideoId ?: it.id}" }) { ytTrack ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(ytTrack) }
                            ) {
                                ArtworkThumb(
                                    artUri = ytTrack.artUri,
                                    paletteKey = ytTrack.paletteKey,
                                    contentDescription = ytTrack.title,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(136.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = ytTrack.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (uiState.currentTrack?.id == ytTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ytTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        items(shelf.collections, key = { "sh-${shelfIdx}-c-${it.browseId}" }) { col ->
                            Column(
                                modifier = Modifier
                                    .width(146.dp)
                                    .clickable { onOpenYtCollection(col.browseId) }
                            ) {
                                ArtworkThumb(
                                    artUri = col.artUri,
                                    paletteKey = "cobalt",
                                    contentDescription = col.title,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(146.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = col.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = col.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.downloadedTracks.isNotEmpty()) {
            item(key = "downloaded_shelf") {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = null,
                                tint = Color(0xFF30D158),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Downloaded",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${uiState.downloadedTracks.size} offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.downloadedTracks, key = { "dl-${it.ytVideoId ?: it.id}" }) { dlTrack ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(dlTrack) }
                            ) {
                                ArtworkThumb(
                                    artUri = dlTrack.artUri,
                                    paletteKey = dlTrack.paletteKey,
                                    contentDescription = dlTrack.title,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(136.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = dlTrack.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (uiState.currentTrack?.id == dlTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = dlTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!uiState.hasAudioPermission) {
            item(key = "permission_banner") {
                Surface(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect local music library",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Scan FLAC, WAV & MP3 files stored on your phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Apple Music / Pear Music Category List Rows
        item(key = "category_rows") {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                LibraryCategoryRow(
                    icon = Icons.Rounded.Album,
                    label = "Albums",
                    trailingCount = (uiState.ytAlbums.size + uiState.albums.size).toString(),
                    dividerColor = dividerColor,
                    onClick = onOpenAlbums
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.MusicNote,
                    label = "Songs",
                    trailingCount = uiState.tracks.size.toString(),
                    isSelected = uiState.activeFilter == LibraryFilter.ALL,
                    dividerColor = dividerColor,
                    onClick = { onSelectFilter(LibraryFilter.ALL) }
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.GraphicEq,
                    label = "Lossless",
                    trailingCount = losslessCount.toString(),
                    isSelected = uiState.activeFilter == LibraryFilter.LOSSLESS,
                    dividerColor = dividerColor,
                    onClick = { onSelectFilter(LibraryFilter.LOSSLESS) }
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.Favorite,
                    label = "Favorites",
                    trailingCount = uiState.favoriteIds.size.toString(),
                    isSelected = uiState.activeFilter == LibraryFilter.FAVORITES,
                    dividerColor = dividerColor,
                    onClick = { onSelectFilter(LibraryFilter.FAVORITES) }
                )
                LibraryCategoryRow(
                    icon = Icons.Rounded.Shuffle,
                    label = "Shuffle All",
                    trailingCount = null,
                    showDivider = false,
                    dividerColor = dividerColor,
                    onClick = onShuffleAll
                )
            }
        }

        // Recently Added / Smart Mixes (matching Pear/Apple screenshot rhythm)
        if (uiState.tracks.isNotEmpty()) {
            item(key = "recently_added_header") {
                Text(
                    text = "Recently Added",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp)
                )
            }

            item(key = "recently_added_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(uiState.tracks.take(4), key = { "card_${it.id}" }) { track ->
                        Column(
                            modifier = Modifier
                                .width(168.dp)
                                .clickable { onPlayTrack(track) }
                        ) {
                            ArtworkThumb(
                                artUri = track.artUri,
                                paletteKey = track.paletteKey,
                                contentDescription = track.album,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(168.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Songs List Section
        item(key = "songs_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when (uiState.activeFilter) {
                        LibraryFilter.ALL -> "Songs"
                        LibraryFilter.LOSSLESS -> "Lossless"
                        LibraryFilter.FAVORITES -> "Favorites"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${filteredTracks.size} songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(
            items = filteredTracks,
            key = { it.id }
        ) { track ->
            val isCurrent = track.id == uiState.currentTrack?.id
            TrackListRow(
                track = track,
                isCurrent = isCurrent,
                isPlaying = isCurrent && uiState.isPlaying,
                onClick = { onPlayTrack(track) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                thickness = 0.5.dp,
                color = dividerColor
            )
        }
    }
}

@Composable
private fun LibraryCategoryRow(
    icon: ImageVector,
    label: String,
    trailingCount: String?,
    dividerColor: Color,
    isSelected: Boolean = false,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (trailingCount != null) {
                Text(
                    text = trailingCount,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp, end = 20.dp),
                thickness = 0.5.dp,
                color = dividerColor
            )
        }
    }
}

@Composable
fun TrackListRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.size(50.dp)) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = track.title,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.48f)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqualizerBars(isPlaying = isPlaying)
                }
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isLossless) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "LOSSLESS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = track.formattedDuration,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) = TrackListRow(
    track = track,
    isCurrent = isActive,
    isPlaying = isPlaying,
    onClick = onClick
)

@Composable
private fun MiniEqualizerBars(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp)
    ) {
        listOf(bar1, bar2, bar3).forEach { level ->
            val h = if (isPlaying) (16f * level).dp else 4.dp
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White)
            )
        }
    }
}
