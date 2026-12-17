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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.music.model.Album
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.ui.components.ArtworkThumb
import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cadence.music.playback.CadencePlaybackBridge
import com.cadence.music.ui.theme.ambientLightSaturationFilter
import com.cadence.music.ui.theme.cadenceAmbientBackdrop
import com.cadence.music.ui.theme.edgeToEdgeBottomFade
import com.cadence.music.ui.theme.edgeToEdgeTopFade
import com.cadence.music.applemusic.LocalAppleMusicDirect
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton

internal val LocalAlbumsAppleState = compositionLocalOf<Pair<PlayerUiState, (Track) -> Unit>?> { null }
internal val LocalUnifiedHomeAlbumsHeader = compositionLocalOf { false }
internal val LocalHeaderScrimReporter = compositionLocalOf<((Int, Float) -> Unit)?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumsScreen(
    albums: List<Album>,
    ytAlbums: List<YtCollection> = emptyList(),
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onSelectAlbum: (Long) -> Unit,
    onOpenYtCollection: (String) -> Unit = {},
) {
    val appleStatePair = LocalAlbumsAppleState.current
    val uiState = appleStatePair?.first
    val onPlayTrack: (Track) -> Unit = appleStatePair?.second ?: {}
    val appleDirect = LocalAppleMusicDirect.current
    val gridState = rememberLazyGridState()
    val liveSnap by CadencePlaybackBridge.snapshot.collectAsStateWithLifecycle()
    val ambientArtUri = liveSnap.track?.artUri
        ?: ytAlbums.firstOrNull()?.artUri
        ?: albums.firstOrNull()?.artUri
    val ambientScrollAlpha by remember(gridState) {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex == 0) {
                (1f - gridState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
            } else 0f
        }
    }
    val headerScrimReporter = LocalHeaderScrimReporter.current
    val albumsHeaderScrim by remember(gridState) {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex == 0) {
                ((gridState.firstVisibleItemScrollOffset - 16f) / 140f).coerceIn(0f, 1f)
            } else 1f
        }
    }
    LaunchedEffect(albumsHeaderScrim, headerScrimReporter) {
        headerScrimReporter?.invoke(1, albumsHeaderScrim)
    }
    val density = LocalDensity.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = surfaceColor.luminance() < 0.5f
    val ambientBlurEffect = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = with(density) { (70.dp / 8f).toPx() }
            BlurEffect(radiusX = r, radiusY = r, edgeTreatment = TileMode.Decal)
        } else null
    }
    val luminosityTint = if (isDarkSurface) Color(0xFF5E5E5E) else Color(0xFFC6C6C6)
    val ambientSatFilter = remember(isDarkSurface) { ambientLightSaturationFilter(isDarkSurface) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val albumsContext = LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(surfaceColor)) {
        if (!ambientArtUri.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTop + 440.dp)
                    .cadenceAmbientBackdrop(
                        surfaceColor = surfaceColor,
                        luminosityTint = luminosityTint,
                        blurEffect = ambientBlurEffect,
                        scrollAlpha = ambientScrollAlpha,
                    ),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(albumsContext)
                        .data(ambientArtUri)
                        .size(100)
                        .crossfade(320)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ambientSatFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection)
            .edgeToEdgeTopFade(gridState, fadeHeight = statusBarTop + 14.dp)
            .edgeToEdgeBottomFade(gridState),
        contentPadding = PaddingValues(
            top = statusBarTop + if (LocalUnifiedHomeAlbumsHeader.current) 68.dp else 12.dp,
            bottom = bottomInsetPadding,
            start = 20.dp,
            end = 20.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "albumsHeader", contentType = "header") {
            val unifiedHeader = LocalUnifiedHomeAlbumsHeader.current
            Column(modifier = Modifier.padding(top = if (unifiedHeader) 2.dp else 10.dp, bottom = 6.dp)) {
                if (!unifiedHeader) {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                val appleCount = uiState?.appleMusicPlaylists?.size ?: 0
                Text(
                    text = "${ytAlbums.size + albums.size + appleCount} ${if (ytAlbums.size + albums.size + appleCount == 1) "collection" else "collections"} · YouTube, Apple & Library",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState != null && uiState.downloadedTracks.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "downloaded_library_header", contentType = "dl_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = Color(0xFF30D158),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Downloaded",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${uiState.downloadedTracks.size} offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "downloaded_library_row", contentType = "dl_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        items = uiState.downloadedTracks,
                        key = { "dl-${it.ytVideoId ?: it.id}" },
                    ) { dlTrack ->
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPlayTrack(dlTrack) },
                        ) {
                            ArtworkThumb(
                                artUri = dlTrack.artUri,
                                paletteKey = dlTrack.paletteKey,
                                contentDescription = dlTrack.title,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.size(156.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dlTrack.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (uiState.currentTrack?.id == dlTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = dlTrack.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (uiState != null && uiState.isAppleMusicConnected) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "apple_music_albums_header", contentType = "apple_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Apple Music", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("Your library playlists", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (uiState.isLoadingAppleMusicLibrary) {
                        LoadingIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        IconButton(onClick = { appleDirect?.onRefreshLibrary?.invoke() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Apple Music library", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (uiState.appleMusicPlaylists.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "apple_music_playlists_row", contentType = "apple_playlists") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(items = uiState.appleMusicPlaylists, key = { "apple-pl-${it.id}" }) { playlist ->
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { appleDirect?.onOpenPlaylist?.invoke(playlist.id) },
                            ) {
                                ArtworkThumb(
                                    artUri = playlist.artworkUrl,
                                    paletteKey = "cobalt",
                                    contentDescription = playlist.name,
                                    modifier = Modifier
                                        .size(156.dp),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = playlist.name.ifBlank { "Untitled playlist" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = playlist.trackCount?.let { "$it songs" } ?: "Playlist",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            uiState.activeAppleMusicPlaylistId?.let { activeId ->
                val activePlaylist = uiState.appleMusicPlaylists.firstOrNull { it.id == activeId }
                item(span = { GridItemSpan(maxLineSpan) }, key = "apple_active_pl_header", contentType = "apple_pl_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activePlaylist?.name ?: "Apple Music playlist", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${uiState.appleMusicPlaylistTracks.size} ${if (uiState.appleMusicPlaylistTracks.size == 1) "track" else "tracks"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { appleDirect?.onClosePlaylist?.invoke() }) { Text("Close") }
                    }
                }
                items(
                    items = uiState.appleMusicPlaylistTracks,
                    span = { GridItemSpan(maxLineSpan) },
                    key = { "apple-pl-track-${it.appleMusicLibraryId ?: it.id}" },
                ) { track ->
                    val isCurrent = track.id == uiState.currentTrack?.id
                    TrackListRow(
                        track = track,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && uiState.isPlaying,
                        onClick = { appleDirect?.onPlayPlaylistTrack?.invoke(track) ?: onPlayTrack(track) },
                    )
                }
            }
        }

        if (ytAlbums.isNotEmpty()) {
            items(ytAlbums, key = { "yt-${it.browseId}" }, contentType = { "yt_album" }) { col ->
                Column(
                    modifier = Modifier
                        .clickable { onOpenYtCollection(col.browseId) }
                ) {
                    ArtworkThumb(
                        artUri = col.artUri,
                        paletteKey = "cobalt",
                        contentDescription = col.title,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    )
                    Spacer(modifier = Modifier.height(7.dp))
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
                    .clickable { onSelectAlbum(album.id) }
            ) {
                ArtworkThumb(
                    artUri = album.artUri,
                    paletteKey = album.paletteKey,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${album.artist} · ${album.trackCount} ${if (album.trackCount == 1) "track" else "tracks"}",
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
