package com.cadence.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.catalog.AppleMusicMatcher
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.music.model.Album
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.ui.components.ArtworkThumb

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    ytAlbums: List<YtCollection> = emptyList(),
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onSelectAlbum: (Long) -> Unit,
    onOpenYtCollection: (String) -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding,
            start = 16.dp,
            end = 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "albumsHeader", contentType = "header") {
            Column(modifier = Modifier.statusBarsPadding().padding(top = 18.dp, bottom = 6.dp)) {
                Text(
                    text = "Albums",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val totalCollections = ytAlbums.size + albums.size
                val collectionLabel = if (totalCollections == 1) "collection" else "collections"
                Text(
                    text = "$totalCollections $collectionLabel · YouTube Music & Library",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (ytAlbums.isEmpty() && albums.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "albumsEmpty", contentType = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = "No albums yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Sign in to YouTube Music or add local audio files to see your albums here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (ytAlbums.isNotEmpty()) {
            items(ytAlbums, key = { "yt-${it.browseId}" }, contentType = { "yt_album" }) { col ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onOpenYtCollection(col.browseId) }
                        .padding(10.dp)
                ) {
                    ArtworkThumb(
                        artUri = col.artUri,
                        paletteKey = "cobalt",
                        contentDescription = col.title,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = col.title,
                        style = MaterialTheme.typography.titleMedium,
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

        items(albums, key = { it.id }, contentType = { "album" }) { album ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable { onSelectAlbum(album.id) }
                    .padding(10.dp)
            ) {
                ArtworkThumb(
                    artUri = album.artUri,
                    paletteKey = album.paletteKey,
                    contentDescription = album.title,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val trackWord = if (album.trackCount == 1) "track" else "tracks"
                Text(
                    text = "${album.artist} · ${album.trackCount} $trackWord",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0.0f to MaterialTheme.colorScheme.surface,
                    0.72f to MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    1.0f to androidx.compose.ui.graphics.Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .height(8.dp),
    )
    }
}

@Composable
fun AlbumDetailScreen(
    albumId: Long,
    uiState: PlayerUiState,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (Track) -> Unit,
) {
    val album = remember(albumId, uiState.albums) { uiState.albums.firstOrNull { it.id == albumId } }
    val albumTracks = remember(albumId, uiState.tracks) { uiState.tracks.filter { it.albumId == albumId } }
    var motionUrl by remember(albumId) { mutableStateOf<String?>(null) }
    var hiResArt by remember(albumId) { mutableStateOf<String?>(null) }
    var metaLine by remember(albumId) { mutableStateOf<String?>(null) }

    LaunchedEffect(album?.title, album?.artist) {
        val title = album?.title ?: return@LaunchedEffect
        val match = AppleMusicMatcher.matchCollection(
            title = title,
            subtitle = album.artist,
            isArtist = false,
        )
        if (match != null) {
            motionUrl = match.motionPosterUrl
            hiResArt = match.artworkUrl
            metaLine = listOfNotNull(match.genre, match.releaseYear)
                .takeIf { it.isNotEmpty() }?.joinToString(" · ")
        }
    }

    val detail = remember(album, albumTracks, motionUrl, hiResArt, metaLine) {
        YtCollectionDetail(
            browseId = "local_$albumId",
            title = album?.title ?: "Album",
            subtitle = album?.artist.orEmpty(),
            meta = metaLine,
            artUri = hiResArt ?: album?.artUri ?: albumTracks.firstOrNull()?.artUri,
            type = "ALBUM",
            tracks = albumTracks,
            motionPosterUrl = motionUrl,
        )
    }

    YtCollectionDetailScreen(
        detail = detail,
        isLoading = false,
        activeTrackId = uiState.currentTrack?.id,
        bottomInsetPadding = bottomInsetPadding,
        onBack = onBack,
        onPlayTracks = { _, startTrack -> onPlayTrack(startTrack) },
        onOpenSubCollection = {},
    )
}
