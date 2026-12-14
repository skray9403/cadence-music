package com.cadence.music.ui.screens
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.rounded.PlaylistAdd

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.cadence.music.data.PreferencesRepository
import kotlinx.coroutines.launch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.cadence.music.model.YtCollection
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.cadence.music.applemusic.LocalAppleMusicDirect
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.LiveEqualizerOverlay
import com.cadence.music.ui.navigation.LibraryRoute
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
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
    onStartMoodStation: (String) -> Unit = {},
    onTogglePinCollection: (YtCollection) -> Unit = {},
    onPlayNext: (Track) -> Unit = {},
    onToggleFavorite: (Long) -> Unit = {},
    onImportPlaylistUrl: (String) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val appleDirect = LocalAppleMusicDirect.current
    var showStatsDialog by remember { mutableStateOf(false) }
    var peekTrack by remember { mutableStateOf<Track?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    val libContext = LocalContext.current
    val libScope = rememberCoroutineScope()
    val libPrefsRepo = remember(libContext) { PreferencesRepository(libContext.applicationContext) }
    val hiddenSections = remember(uiState.preferences.hiddenHomeSectionsCsv) {
        uiState.preferences.hiddenHomeSectionsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
    var importUrl by remember { mutableStateOf("") }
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
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomInsetPadding + 48.dp)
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
                    text = "Home",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.isLoadingYtHome || uiState.isLoadingYtBrowse) {
                        LoadingIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        )
                    } else {
                        FilledTonalIconButton(
                            onClick = onRefreshYouTube,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh YouTube Music",
                            )
                        }
                    }
                    if (uiState.listeningStats.totalPlays > 0) {
                        FilledTonalIconButton(
                            onClick = { showStatsDialog = true },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "Listening Recap",
                            )
                        }
                    }
                    if (uiState.listeningStats.totalPlays > 0) {
                        FilledTonalIconButton(
                            onClick = { showStatsDialog = true },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Listening History",
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = { showCustomizeSheet = true },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ViewList,
                            contentDescription = "Customize Home",
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { showImportDialog = true },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = "Import playlist",
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Settings",
                        )
                    }
                }
            }
        }

        if ("stats_pass" !in hiddenSections && uiState.listeningStats.totalPlays > 0) {
            item(key = "listening_pass_cards") {
                val stats = uiState.listeningStats
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "pass_minutes") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .width(220.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { showStatsDialog = true },
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "LISTENING PASS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = "${stats.totalMinutes}",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "MINUTES LISTENED · ${stats.totalPlays} PLAYS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                    stats.topArtists.firstOrNull()?.let { top ->
                        item(key = "pass_top_artist") {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .width(220.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable { showStatsDialog = true },
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "TOP ARTIST",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f),
                                    )
                                    Text(
                                        text = top.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${top.playCount} plays · ${stats.streakDays}d streak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if ("pinned" !in hiddenSections && uiState.pinnedCollections.isNotEmpty()) {
            item(key = "pinnedGrid") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pinned",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    uiState.pinnedCollections.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { col ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onOpenYtCollection(col.browseId) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ArtworkThumb(
                                            artUri = col.artUri,
                                            paletteKey = "cobalt",
                                            contentDescription = col.title,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = col.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = col.subtitle.ifBlank { col.type },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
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
                        IconButton(onClick = { appleDirect?.onRefreshLibrary?.invoke() }) {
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
                                onClick = { appleDirect?.onOpenPlaylist?.invoke(playlist.id) },
                                modifier = Modifier.width(172.dp),
                                shape = RoundedCornerShape(16.dp),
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
                                        modifier = Modifier.size(24.dp),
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
                                            text = playlist.trackCount?.let { "$it songs" } ?: "Playlist",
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
                                text = "${uiState.appleMusicPlaylistTracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { appleDirect?.onClosePlaylist?.invoke() }) {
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
                        onClick = { appleDirect?.onPlayPlaylistTrack?.invoke(track) ?: onPlayTrack(track) },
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
                            text = "Quick picks",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                    }
                    val recColumns = remember(uiState.ytRecommendedTracks) {
                        uiState.ytRecommendedTracks
                            .distinctBy { t ->
                                val normTitle = AppleMusicMatcher.cleanTitle(t.title).lowercase().trim()
                                val normArtist = t.artist.substringBefore(",").substringBefore("·").trim().lowercase()
                                "$normTitle|$normArtist"
                            }
                            .chunked(2)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(recColumns, key = { col -> "yt-rec-col-${col.first().ytVideoId ?: col.first().id}" }) { pair ->
                            Column(
                                modifier = Modifier.width(244.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { ytTrack ->
                                    val primaryArtist = ytTrack.artist.substringBefore(",").substringBefore("·").trim()
                                    val isCurrent = uiState.currentTrack?.id == ytTrack.id
                                    @OptIn(ExperimentalFoundationApi::class)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .combinedClickable(
                                                onClick = { onPlayTrack(ytTrack) },
                                                onLongClick = { peekTrack = ytTrack },
                                            )
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))) {
                                            ArtworkThumb(
                                                artUri = ytTrack.artUri,
                                                paletteKey = ytTrack.paletteKey,
                                                contentDescription = null,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            if (isCurrent) {
                                                LiveEqualizerOverlay(
                                                    isPlaying = uiState.isPlaying,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = ytTrack.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (uiState.currentTrack?.id == ytTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = primaryArtist,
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
                    }
                }
            }
        }

        val recNormKeys = uiState.ytRecommendedTracks.map { t ->
            AppleMusicMatcher.cleanTitle(t.title).lowercase().trim()
        }.toSet()
        val uniqueShelves = uiState.ytHomeShelves
            .distinctBy { it.title.trim().lowercase() }
            .map { shelf ->
                val filtered = shelf.tracks.filterNot { track ->
                    AppleMusicMatcher.cleanTitle(track.title).lowercase().trim() in recNormKeys
                }
                shelf.copy(tracks = if (filtered.size >= 2) filtered else shelf.tracks)
            }
            .filterNot { shelf ->
                shelf.title.contains("listen again", ignoreCase = true) &&
                    shelf.tracks.isNotEmpty() &&
                    shelf.tracks.all { AppleMusicMatcher.cleanTitle(it.title).lowercase().trim() in recNormKeys }
            }
            .take(3)
        uniqueShelves.forEachIndexed { shelfIdx, shelf ->
            val cardSize = if (shelfIdx == 0) 154.dp else 132.dp
            val cardRadius = if (shelfIdx == 0) 16.dp else 12.dp
            item(key = "yt_shelf_${shelfIdx}_${shelf.title}") {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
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
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(shelf.tracks, key = { "sh-${shelfIdx}-t-${it.ytVideoId ?: it.id}" }, contentType = { "shelf_track" }) { ytTrack ->
                            Column(
                                modifier = Modifier
                                    .width(cardSize)
                                    .clickable { onPlayTrack(ytTrack) }
                            ) {
                                ArtworkThumb(
                                    artUri = ytTrack.artUri,
                                    paletteKey = ytTrack.paletteKey,
                                    contentDescription = null,
                                    shape = RoundedCornerShape(cardRadius),
                                    modifier = Modifier.size(cardSize)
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
                                    text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        items(shelf.collections, key = { "sh-${shelfIdx}-c-${it.browseId}" }, contentType = { "shelf_collection" }) { col ->
                            val isArtistCard = col.type.equals("ARTIST", ignoreCase = true) || col.browseId.startsWith("UC")
                            Column(
                                horizontalAlignment = if (isArtistCard) Alignment.CenterHorizontally else Alignment.Start,
                                modifier = Modifier
                                    .width(146.dp)
                                    .clickable { onOpenYtCollection(col.browseId) }
                            ) {
                                ArtworkThumb(
                                    artUri = col.artUri,
                                    paletteKey = "cobalt",
                                    contentDescription = null,
                                    shape = if (isArtistCard) CircleShape else RoundedCornerShape(12.dp),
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
                                    text = col.subtitle.substringBefore(",").substringBefore("·").trim(),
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
                        items(uiState.downloadedTracks, key = { "dl-${it.ytVideoId ?: it.id}" }, contentType = { "dl_card" }) { dlTrack ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onPlayTrack(dlTrack) }
                            ) {
                                ArtworkThumb(
                                    artUri = dlTrack.artUri,
                                    paletteKey = dlTrack.paletteKey,
                                    contentDescription = null,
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

        val isInitialEmptyLoading = (uiState.isLoadingYtHome || uiState.isLoadingYtBrowse) &&
            uiState.ytRecommendedTracks.isEmpty() &&
            uiState.ytHomeShelves.isEmpty() &&
            uiState.ytAlbums.isEmpty() &&
            uiState.tracks.isEmpty()

        if (isInitialEmptyLoading) {
            item(key = "initial_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp),
                    )
                }
            }
        } else {
            // M3 Expressive gap-grouped segmented category rows
            if ("categories" !in hiddenSections) item(key = "category_rows") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    LibraryCategoryRow(
                        icon = Icons.Rounded.Album,
                        label = "Albums",
                        trailingCount = (uiState.ytAlbums.size + uiState.albums.size).toString(),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                        onClick = onOpenAlbums
                    )
                    LibraryCategoryRow(
                        icon = Icons.Rounded.MusicNote,
                        label = "Songs",
                        trailingCount = uiState.tracks.size.toString(),
                        isSelected = uiState.activeFilter == LibraryFilter.ALL && uiState.tracks.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        onClick = { onSelectFilter(LibraryFilter.ALL) }
                    )
                    LibraryCategoryRow(
                        icon = Icons.Rounded.GraphicEq,
                        label = "Lossless",
                        trailingCount = losslessCount.toString(),
                        isSelected = uiState.activeFilter == LibraryFilter.LOSSLESS,
                        shape = RoundedCornerShape(6.dp),
                        onClick = { onSelectFilter(LibraryFilter.LOSSLESS) }
                    )
                    LibraryCategoryRow(
                        icon = Icons.Rounded.Favorite,
                        label = "Favorites",
                        trailingCount = uiState.favoriteIds.size.toString(),
                        isSelected = uiState.activeFilter == LibraryFilter.FAVORITES,
                        shape = RoundedCornerShape(6.dp),
                        onClick = { onSelectFilter(LibraryFilter.FAVORITES) }
                    )
                    LibraryCategoryRow(
                        icon = Icons.Rounded.Shuffle,
                        label = "Shuffle All",
                        trailingCount = null,
                        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                        onClick = onShuffleAll
                    )
                }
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
                                contentDescription = null,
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

        // Songs List Section (only when local tracks exist)
        if (filteredTracks.isNotEmpty()) {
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
                        LibraryFilter.OFFLINE -> "Offline"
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
        }

        itemsIndexed(
            items = filteredTracks,
            key = { _, it -> it.id },
            contentType = { _, _ -> "track_row" },
        ) { idx, track ->
            val isCurrent = track.id == uiState.currentTrack?.id
            Box(modifier = Modifier.testTag("track_item_$idx")) {
                TrackListRow(
                    track = track,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && uiState.isPlaying,
                    onClick = { onPlayTrack(track) }
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                thickness = 0.5.dp,
                color = dividerColor
            )
        }
    }


    peekTrack?.let { pt ->
        val isFav = pt.id in uiState.favoriteIds
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { peekTrack = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArtworkThumb(
                        artUri = pt.artUri,
                        paletteKey = pt.paletteKey,
                        contentDescription = pt.title,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(56.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(pt.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(pt.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                            onPlayTrack(pt); peekTrack = null
                        },
                    ) {
                        Text("Play Now", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                            onPlayNext(pt); peekTrack = null
                        },
                    ) {
                        Text("Play Next", modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                            onToggleFavorite(pt.id); peekTrack = null
                        },
                    ) {
                        Text(if (isFav) "Remove from Favorites" else "Add to Favorites", modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { peekTrack = null }) { Text("Close") }
            },
        )
    }

    @OptIn(ExperimentalMaterial3Api::class)
    if (showStatsDialog) {
        val stats = uiState.listeningStats
        val playWord = if (stats.totalPlays == 1) "play" else "plays"
        val dayWord = if (stats.streakDays == 1) "day" else "days"
        ModalBottomSheet(
            onDismissRequest = { showStatsDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Listening recap",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(
                        "${stats.totalMinutes}" to "Minutes",
                        "${stats.totalPlays}" to playWord.replaceFirstChar { it.uppercase() },
                        "${stats.streakDays} $dayWord" to "Streak",
                    ).forEach { (valText, label) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(valText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
                if (stats.topArtists.isNotEmpty()) {
                    Text("Top artists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    stats.topArtists.take(5).forEachIndexed { idx, a ->
                        val pWord = if (a.playCount == 1) "play" else "plays"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${idx + 1}. ${a.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                            )
                            Text(
                                text = "${a.playCount} $pWord · ${(a.totalMs / 60_000L).toInt()} min",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (stats.topAlbums.isNotEmpty()) {
                    Text("Top albums", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    stats.topAlbums.take(4).forEachIndexed { idx, a ->
                        val pWord = if (a.playCount == 1) "play" else "plays"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${idx + 1}. ${a.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                            )
                            Text(
                                text = "${a.playCount} $pWord",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeSheet) {
        val baseSections = remember {
            listOf(
                Triple("stats_pass", "Listening Pass cards", "Your stats"),
                Triple("pinned", "Pinned collections", "Your library"),
                Triple("quick_picks", "Quick picks", "YouTube Music"),
                Triple("categories", "Library shortcuts", "Your library"),
            )
        }
        val customOrder = remember(uiState.preferences.homeSectionOrderCsv) {
            uiState.preferences.homeSectionOrderCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        }
        val allSections = remember(customOrder) {
            if (customOrder.isEmpty()) baseSections
            else baseSections.sortedBy { s -> customOrder.indexOf(s.first).let { if (it < 0) 99 else it } }
        }
        val shownList = allSections.filter { it.first !in hiddenSections }
        val hiddenList = allSections.filter { it.first in hiddenSections }
        ModalBottomSheet(
            onDismissRequest = { showCustomizeSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Customize Home",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FilledTonalIconButton(
                        onClick = { showCustomizeSheet = false },
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "Done")
                    }
                }
                Text(
                    text = "Choose which sections appear on your Home screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (shownList.isNotEmpty()) {
                    Text(
                        text = "SHOWN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        shownList.forEachIndexed { idx, (key, title, source) ->
                            val rowShape = when {
                                shownList.size <= 1 -> RoundedCornerShape(18.dp)
                                idx == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                idx == shownList.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                                else -> RoundedCornerShape(6.dp)
                            }
                            Surface(
                                shape = rowShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable {
                                        val next = hiddenSections + key
                                        libScope.launch { libPrefsRepo.setHiddenHomeSectionsCsv(next.joinToString(",")) }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Shown",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                        Text(source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (idx > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Move up",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clickable {
                                                    val keys = allSections.map { it.first }.toMutableList()
                                                    val i = keys.indexOf(key)
                                                    if (i > 0) {
                                                        keys.add(i - 1, keys.removeAt(i))
                                                        libScope.launch { libPrefsRepo.setHomeSectionOrderCsv(keys.joinToString(",")) }
                                                    }
                                                },
                                        )
                                    }
                                    if (idx < shownList.lastIndex) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Move down",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clickable {
                                                    val keys = allSections.map { it.first }.toMutableList()
                                                    val i = keys.indexOf(key)
                                                    if (i in 0 until keys.lastIndex) {
                                                        keys.add(i + 1, keys.removeAt(i))
                                                        libScope.launch { libPrefsRepo.setHomeSectionOrderCsv(keys.joinToString(",")) }
                                                    }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (hiddenList.isNotEmpty()) {
                    Text(
                        text = "HIDDEN",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        hiddenList.forEachIndexed { idx, (key, title, source) ->
                            val rowShape = when {
                                hiddenList.size <= 1 -> RoundedCornerShape(18.dp)
                                idx == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                idx == hiddenList.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                                else -> RoundedCornerShape(6.dp)
                            }
                            Surface(
                                shape = rowShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .clickable {
                                        val next = hiddenSections - key
                                        libScope.launch { libPrefsRepo.setHiddenHomeSectionsCsv(next.joinToString(",")) }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = "Hidden",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (hiddenSections.isNotEmpty()) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            libScope.launch { libPrefsRepo.setHiddenHomeSectionsCsv("") }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Reset to default", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Import playlist", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = { importUrl = it },
                        label = { Text("Playlist URL") },
                        placeholder = { Text("https://open.spotify.com/playlist/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!uiState.importStatusMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.importStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        if (importUrl.isNotBlank()) {
                            onImportPlaylistUrl(importUrl.trim())
                            showImportDialog = false
                        }
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LibraryCategoryRow(
    icon: ImageVector,
    label: String,
    trailingCount: String?,
    shape: RoundedCornerShape,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        if (trailingCount != null) {
            Text(
                text = trailingCount,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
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
