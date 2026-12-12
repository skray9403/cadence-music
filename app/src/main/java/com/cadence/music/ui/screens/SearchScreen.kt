package com.cadence.music.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.theme.tactilePress

private val SearchChipBg = Color(0xFF1C1C1E)
private val SearchDivider = Color.White.copy(alpha = 0.08f)

@Composable
fun SearchScreen(
    uiState: PlayerUiState,
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
    onOpenYtCollection: (String) -> Unit = {},
    onSelectLocalAlbum: (Long) -> Unit = {},
) {
    val query = uiState.searchQuery
    val localResults = remember(uiState.tracks, query) {
        if (query.isBlank()) emptyList()
        else uiState.tracks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true)
        }
    }
    val localAlbums = remember(uiState.albums, query) {
        if (query.isBlank()) emptyList()
        else uiState.albums.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }.take(8)
    }

    val quickQueries = remember {
        listOf("Taylor Swift", "Arijit Singh", "The Weeknd", "Gracie Abrams", "AR Rahman", "Daft Punk")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .nestedScroll(scrollConnection)
            .statusBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomInsetPadding + 84.dp),
    ) {
        item(key = "header") {
            Text(
                "Search",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    letterSpacing = (-0.8).sp,
                ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (query.isBlank()) {
            item(key = "quick-chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickQueries) { chip ->
                        Box(
                            Modifier
                                .tactilePress(0.93f)
                                .clip(CircleShape)
                                .background(SearchChipBg)
                                .clickable { onQueryChange(chip) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                chip,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingYtHome && uiState.ytHomeTracks.isEmpty()) {
                item(key = "yt-loading") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else if (uiState.ytHomeTracks.isNotEmpty()) {
                item(key = "yt-picks-title") {
                    Text(
                        "Picks",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.4).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
                items(uiState.ytHomeTracks, key = { "pick-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        } else {
            // Apple Music catalog search uses MusicKit directly.
            if (uiState.isSearchingAppleMusic && uiState.appleSearchResults.isEmpty()) {
                item(key = "apple-search-loading") {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (uiState.appleSearchResults.isNotEmpty()) {
                item(key = "apple-results-header") {
                    Text(
                        "Apple Music",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(uiState.appleSearchResults, key = { "apple-" + (it.appleMusicCatalogId ?: it.id.toString()) }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.isAppleMusicTrack == true &&
                            uiState.currentTrack.appleMusicCatalogId == track.appleMusicCatalogId,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }

            if (uiState.appleLibrarySearchResults.isNotEmpty()) {
                item(key = "apple-library-results-header") {
                    Text(
                        "In Your Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(
                    uiState.appleLibrarySearchResults,
                    key = { "apple-library-" + (it.appleMusicLibraryId ?: it.id.toString()) },
                ) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.let { current ->
                            current.isAppleMusicTrack &&
                                ((current.appleMusicLibraryId != null &&
                                    current.appleMusicLibraryId == track.appleMusicLibraryId) ||
                                    (current.appleMusicCatalogId != null &&
                                        current.appleMusicCatalogId == track.appleMusicCatalogId))
                        } == true,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }

            // 1. Artists shelf
            if (uiState.ytSearchArtists.isNotEmpty()) {
                item(key = "artists-header") {
                    Text(
                        "Artists",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                    )
                }
                item(key = "artists-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(uiState.ytSearchArtists, key = { "artist-${it.browseId}" }) { artist ->
                            SearchArtistCard(
                                artist = artist,
                                onClick = { onOpenYtCollection(artist.browseId) },
                            )
                        }
                    }
                }
            }

            // 2. Albums shelf (YouTube Music + matching local albums)
            if (uiState.ytSearchAlbums.isNotEmpty() || localAlbums.isNotEmpty()) {
                item(key = "albums-header") {
                    Text(
                        "Albums",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                    )
                }
                item(key = "albums-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.ytSearchAlbums, key = { "yt-alb-${it.browseId}" }) { album ->
                            SearchAlbumCard(
                                title = album.title,
                                subtitle = album.subtitle,
                                artUri = album.artUri,
                                paletteKey = "cobalt",
                                onClick = { onOpenYtCollection(album.browseId) },
                            )
                        }
                        items(localAlbums, key = { "loc-alb-${it.id}" }) { album ->
                            SearchAlbumCard(
                                title = album.title,
                                subtitle = album.artist,
                                artUri = album.artUri,
                                paletteKey = album.paletteKey,
                                onClick = { onSelectLocalAlbum(album.id) },
                            )
                        }
                    }
                }
            }

            // 3. Songs list
            if (uiState.ytSearchResults.isNotEmpty()) {
                item(key = "yt-results-header") {
                    Text(
                        "Songs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(uiState.ytSearchResults, key = { "yt-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            }

            if (localResults.isNotEmpty()) {
                item(key = "local-results-header") {
                    Text(
                        "Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(localResults, key = { "local-${it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchArtistCard(
    artist: YtCollection,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .tactilePress(0.94f)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArtworkThumb(
            artUri = artist.artUri,
            paletteKey = "cobalt",
            contentDescription = artist.title,
            shape = CircleShape,
            modifier = Modifier.size(88.dp),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            artist.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            artist.subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchAlbumCard(
    title: String,
    subtitle: String,
    artUri: String?,
    paletteKey: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(124.dp)
            .tactilePress(0.95f)
            .clickable(onClick = onClick),
    ) {
        ArtworkThumb(
            artUri = artUri,
            paletteKey = paletteKey,
            contentDescription = title,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.size(124.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color.White.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchTrackRow(
    track: Track,
    isActive: Boolean,
    isDownloaded: Boolean = false,
    downloadProgress: Float? = null,
    onDownload: () -> Unit = {},
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tactilePress(0.98f)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = track.title,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(50.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.25).sp,
                    ),
                    color = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    track.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (track.formattedDuration.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    track.formattedDuration,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.45f),
                )
            }
            if (track.ytVideoId != null) {
                Spacer(Modifier.width(4.dp))
                when {
                    downloadProgress != null -> {
                        Box(
                            modifier = Modifier.size(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.16f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    isDownloaded -> {
                        Box(
                            modifier = Modifier.size(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.DownloadDone,
                                contentDescription = "Downloaded",
                                tint = Color(0xFF30D158),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    else -> {
                        IconButton(
                            onClick = onDownload,
                            modifier = Modifier.size(32.dp).tactilePress(0.88f),
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "Download",
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            if (isActive) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 82.dp, end = 20.dp),
            thickness = 0.5.dp,
            color = SearchDivider,
        )
    }
}
