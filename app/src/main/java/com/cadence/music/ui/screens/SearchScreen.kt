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
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RecentSearchEntry
import com.cadence.music.data.CleanStudioGuard
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.theme.m3eSegmentedItemShape
import com.cadence.music.ui.theme.CadenceTokens
import com.cadence.music.ui.theme.tactilePress

private val SearchChipBg = Color(0xFF1C1C1E)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    onRecordRecentSearch: (RecentSearchEntry) -> Unit = {},
    onRemoveSearchHistory: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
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

    var searchScope by rememberSaveable { mutableStateOf(0) } // 0 = Catalog, 1 = Your library
    var searchCategory by rememberSaveable { mutableStateOf(0) } // 0 = All, 1 = Songs, 2 = Artists, 3 = Albums, 4 = Playlists
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val playAndCloseKeyboard: (Track) -> Unit = { track ->
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onPlayTrack(track)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
    val iosFling = remember { com.cadence.music.ui.theme.iosFlingBehavior() }
    LazyColumn(
        flingBehavior = iosFling,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection)
            .statusBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomInsetPadding + 132.dp),
    ) {
        item(key = "header") {
            Text(
                "Search",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    letterSpacing = (-0.8).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (query.isBlank()) {
            val recentEntries = uiState.preferences.recentSearchEntries()
            if (recentEntries.isNotEmpty()) {
                item(key = "recent-searches-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Recent searches",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .tactilePress(0.92f)
                                .clickable { onClearSearchHistory() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                "Clear",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                itemsIndexed(recentEntries, key = { _, e -> "hist_${e.type}_${e.targetId}" }) { idx, entry ->
                    val isArtistEntry = entry.type.equals("ARTIST", ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                            .clip(m3eSegmentedItemShape(idx, recentEntries.size))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .tactilePress(0.97f)
                            .clickable {
                                when (entry.type.uppercase()) {
                                    "SONG" -> {
                                        val cleanArtist = entry.subtitle
                                            .removePrefix("Song · ")
                                            .removePrefix("Song \u00b7 ")
                                            .trim()
                                            .ifBlank { "Unknown Artist" }
                                        val existing = uiState.tracks.firstOrNull {
                                            it.ytVideoId == entry.targetId || it.id.toString() == entry.targetId
                                        }
                                        val trackToPlay = existing ?: Track(
                                            id = entry.targetId.hashCode().toLong() and 0x7FFFFFFFL,
                                            title = entry.title,
                                            artist = cleanArtist,
                                            album = "",
                                            albumId = 0L,
                                            durationMs = 0L,
                                            contentUri = null,
                                            artUri = entry.artUri,
                                            ytVideoId = entry.targetId.takeIf { it.isNotBlank() && it.toLongOrNull() == null },
                                        )
                                        playAndCloseKeyboard(trackToPlay)
                                    }
                                    "ARTIST", "ALBUM", "PLAYLIST" -> {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                        onOpenYtCollection(entry.targetId)
                                    }
                                    "LOCAL_ALBUM" -> {
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                        entry.targetId.toLongOrNull()?.let { onSelectLocalAlbum(it) }
                                            ?: onQueryChange(entry.title)
                                    }
                                    else -> onQueryChange(entry.title)
                                }
                            }
                            .padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (entry.type.equals("QUERY", ignoreCase = true) && entry.artUri.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(CadenceTokens.InlineThumbSize)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        } else {
                            ArtworkThumb(
                                artUri = entry.artUri,
                                paletteKey = "slate",
                                contentDescription = entry.title,
                                shape = if (isArtistEntry) CircleShape else RoundedCornerShape(CadenceTokens.InlineThumbRadius),
                                modifier = Modifier.size(CadenceTokens.InlineThumbSize),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (entry.subtitle.isNotBlank()) {
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveSearchHistory("${entry.type}:${entry.targetId}") },
                            modifier = Modifier.size(34.dp).tactilePress(0.86f),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove recent search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            } else {
                item(key = "recent-searches-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            "No recent searches",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "Songs, artists, albums, and playlists you search will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            // M3 Expressive pill filter bar: Scope (Catalog | Library) + Category chips
            item(key = "filter-pills") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Catalog", "Your library").forEachIndexed { idx, label ->
                            val selected = searchScope == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .tactilePress(pressedScale = 0.96f).clickable { searchScope = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (searchScope == 0) {
                        val srchRowState1 = rememberLazyListState()
                        LazyRow(
                            state = srchRowState1,
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = srchRowState1, snapPosition = SnapPosition.Start),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val cats = listOf("All", "Songs", "Artists", "Albums", "Playlists")
                            itemsIndexed(cats) { idx, label ->
                                val selected = searchCategory == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        )
                                        .tactilePress(pressedScale = 0.96f).clickable { searchCategory = idx }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val showCatalogSongs = searchScope == 0 && (searchCategory == 0 || searchCategory == 1)
            val showArtists = searchScope == 0 && (searchCategory == 0 || searchCategory == 2)
            val showAlbums = (searchScope == 0 && (searchCategory == 0 || searchCategory == 3)) || searchScope == 1
            val showPlaylists = searchScope == 0 && (searchCategory == 0 || searchCategory == 4)
            val showLibrarySongs = searchScope == 1 || (searchScope == 0 && searchCategory == 0)

            val trimmedQuery = query.trim()
            val isExactArtistMatch = trimmedQuery.isNotEmpty() &&
                uiState.ytSearchArtists.firstOrNull()?.title?.equals(trimmedQuery, ignoreCase = true) == true
            val visibleCatalogSongs = if (searchCategory == 0) uiState.ytSearchResults.take(6) else uiState.ytSearchResults

            // Put Songs at the very top when searching for a song (unless query is an exact artist name)
            if (!isExactArtistMatch && showCatalogSongs && visibleCatalogSongs.isNotEmpty()) {
                item(key = "yt-results-header") {
                    Text(
                        "Songs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                    )
                }
                items(visibleCatalogSongs, key = { "yt-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { playAndCloseKeyboard(track) },
                    )
                }
            }

            // Artists shelf
            if (showArtists && uiState.ytSearchArtists.isNotEmpty()) {
                item(key = "artists-header") {
                    Text(
                        "Artists",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                    )
                }
                item(key = "artists-row") {
                    val srchRowState2 = rememberLazyListState()
                    LazyRow(
                        state = srchRowState2,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = srchRowState2, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(uiState.ytSearchArtists, key = { "artist-${it.browseId}" }) { artist ->
                            SearchArtistCard(
                                artist = artist,
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onRecordRecentSearch(
                                        RecentSearchEntry(
                                            type = "ARTIST",
                                            targetId = artist.browseId,
                                            title = artist.title,
                                            subtitle = artist.subtitle.ifBlank { "Artist" },
                                            artUri = artist.artUri,
                                        ),
                                    )
                                    onOpenYtCollection(artist.browseId)
                                },
                            )
                        }
                    }
                }
            }

            // Songs right after exact-match Artist
            if (isExactArtistMatch && showCatalogSongs && visibleCatalogSongs.isNotEmpty()) {
                item(key = "yt-results-header-artist") {
                    Text(
                        "Songs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(visibleCatalogSongs, key = { "yt-art-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { playAndCloseKeyboard(track) },
                    )
                }
            }

            // Albums shelf (Catalog + matching local albums)
            if (showAlbums && ((searchScope == 0 && uiState.ytSearchAlbums.isNotEmpty()) || localAlbums.isNotEmpty())) {
                item(key = "albums-header") {
                    Text(
                        "Albums",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                    )
                }
                item(key = "albums-row") {
                    val srchRowState4 = rememberLazyListState()
                    LazyRow(
                        state = srchRowState4,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = srchRowState4, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (searchScope == 0) items(uiState.ytSearchAlbums, key = { "yt-alb-${it.browseId}" }) { album ->
                            SearchAlbumCard(
                                title = album.title,
                                subtitle = album.subtitle,
                                artUri = album.artUri,
                                paletteKey = "amber",
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onRecordRecentSearch(
                                        RecentSearchEntry(
                                            type = "ALBUM",
                                            targetId = album.browseId,
                                            title = album.title,
                                            subtitle = album.subtitle.ifBlank { "Album" },
                                            artUri = album.artUri,
                                        ),
                                    )
                                    onOpenYtCollection(album.browseId)
                                },
                            )
                        }
                        items(localAlbums, key = { "loc-alb-${it.id}" }) { album ->
                            SearchAlbumCard(
                                title = album.title,
                                subtitle = album.artist,
                                artUri = album.artUri,
                                paletteKey = album.paletteKey,
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onRecordRecentSearch(
                                        RecentSearchEntry(
                                            type = "LOCAL_ALBUM",
                                            targetId = album.id.toString(),
                                            title = album.title,
                                            subtitle = "Album · ${album.artist}",
                                            artUri = album.artUri,
                                        ),
                                    )
                                    onSelectLocalAlbum(album.id)
                                },
                            )
                        }
                    }
                }
            }

            // Playlists shelf
            if (showPlaylists && uiState.appleSearchPlaylists.isNotEmpty()) {
                item(key = "playlists-header") {
                    Text(
                        "Playlists",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                    )
                }
                item(key = "playlists-row") {
                    val srchRowState3 = rememberLazyListState()
                    LazyRow(
                        state = srchRowState3,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = srchRowState3, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.appleSearchPlaylists, key = { "pl-${it.browseId}" }) { pl ->
                            SearchAlbumCard(
                                title = pl.title,
                                subtitle = pl.subtitle,
                                artUri = pl.artUri,
                                paletteKey = "cobalt",
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onRecordRecentSearch(
                                        RecentSearchEntry(
                                            type = "PLAYLIST",
                                            targetId = pl.browseId,
                                            title = pl.title,
                                            subtitle = pl.subtitle.ifBlank { "Playlist" },
                                            artUri = pl.artUri,
                                        ),
                                    )
                                    onOpenYtCollection(pl.browseId)
                                },
                            )
                        }
                    }
                }
            }

            if (showLibrarySongs && localResults.isNotEmpty()) {
                item(key = "local-results-header") {
                    Text(
                        "Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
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
                        onClick = { playAndCloseKeyboard(track) },
                    )
                }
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
            .tactilePress(0.95f)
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            artist.subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            .width(CadenceTokens.StandardPosterSize)
            .tactilePress(0.95f)
            .clickable(onClick = onClick),
    ) {
        ArtworkThumb(
            artUri = artUri,
            paletteKey = paletteKey,
            contentDescription = null,
            shape = RoundedCornerShape(CadenceTokens.StandardPosterRadius),
            modifier = Modifier.size(CadenceTokens.StandardPosterSize),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    showDivider: Boolean = true,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tactilePress(pressedScale = 0.97f)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = null,
                shape = RoundedCornerShape(CadenceTokens.InlineThumbRadius),
                modifier = Modifier.size(CadenceTokens.InlineThumbSize),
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
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    track.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                        FilledTonalIconButton(
                            onClick = onDownload,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DownloadForOffline,
                                contentDescription = "Download",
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
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
        }
    }
}
