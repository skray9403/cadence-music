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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.cadence.music.ui.theme.CadenceTokens
import com.cadence.music.ui.theme.LocalCadenceMotion
import com.cadence.music.ui.theme.tactilePress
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.cadence.music.model.YtShelf
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.cadence.music.catalog.AppleMusicMatcher
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.saveable.rememberSaveable
import com.cadence.music.download.LocalMusicDlActions
import com.cadence.music.model.DownloadStatus
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Brush
import com.cadence.music.model.HomeMoodChip
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.ShelfStyle
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.rememberPearArtworkPalette
import com.cadence.music.ui.components.LiveEqualizerOverlay
import com.cadence.music.ui.navigation.LibraryRoute
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    onTogglePinCollection: (YtCollection) -> Unit = {},
    onPlayNext: (Track) -> Unit = {},
    onToggleFavorite: (Long) -> Unit = {},
    onImportPlaylistUrl: (String) -> Unit = {},
    onSelectHomeChip: (HomeMoodChip?) -> Unit = {},
    onLoadMoreHome: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    var showStatsDialog by remember { mutableStateOf(false) }
    var peekTrack by remember { mutableStateOf<Track?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    var expandedShelf by remember { mutableStateOf<YtShelf?>(null) }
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

    LaunchedEffect(listState, uiState.canLoadMoreHome, uiState.isLoadingMoreHome, uiState.isLoadingYtHome) {
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }.collect { nearBottom ->
            if (nearBottom && uiState.canLoadMoreHome && !uiState.isLoadingMoreHome && !uiState.isLoadingYtHome) {
                onLoadMoreHome()
            }
        }
    }

    val iosFling = remember { com.cadence.music.ui.theme.iosFlingBehavior() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isHomeScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12 }
    }
    val topStatusScrimAlpha by animateFloatAsState(
        targetValue = if (isHomeScrolled) 1f else 0f,
        animationSpec = tween(220),
        label = "homeTopStatusScrim",
    )
    val surfaceBg = MaterialTheme.colorScheme.surface
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        flingBehavior = iosFling,
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_tracks")
            .background(surfaceBg)
            .nestedScroll(scrollConnection),
        contentPadding = PaddingValues(top = statusBarTop + 12.dp, bottom = bottomInsetPadding + 48.dp)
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

        if (uiState.homeChips.isNotEmpty()) {
            item(key = "home_mood_chips") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.selectedHomeChip != null) {
                            item(key = "chip_all_reset") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .tactilePress(0.95f)
                                        .clickable { onSelectHomeChip(null) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear filter",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "All",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                        items(uiState.homeChips, key = { "mood_${it.title}" }) { chip ->
                            val isSelected = uiState.selectedHomeChip == chip.title
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = CircleShape,
                                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .tactilePress(0.95f)
                                    .clickable { onSelectHomeChip(chip) },
                            ) {
                                Text(
                                    text = chip.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    if (uiState.isLoadingYtHome && uiState.selectedHomeChip != null) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                                .height(2.dp)
                                .clip(CircleShape),
                        )
                    }
                }
            }
        }

        if (uiState.pinnedCollections.isNotEmpty()) {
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
                                        .tactilePress(0.96f)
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

        if (uiState.ytRecommendedTracks.isNotEmpty() && uiState.selectedHomeChip == null) {
            item(key = "yt_recommended_shelf") {
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .tactilePress(0.97f)
                                .clickable {
                                    expandedShelf = YtShelf(
                                        title = "Quick picks",
                                        tracks = uiState.ytRecommendedTracks,
                                    )
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Quick picks",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "See all Quick picks",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    val recColumns = remember(uiState.ytRecommendedTracks) {
                        val deduped = uiState.ytRecommendedTracks
                            .distinctBy { t ->
                                val normTitle = AppleMusicMatcher.cleanTitle(t.title).lowercase().trim()
                                val normArtist = t.artist.substringBefore(",").substringBefore("·").trim().lowercase()
                                "$normTitle|$normArtist"
                            }
                        val rowsPerCol = if (deduped.size >= 8) 4 else 2
                        deduped.chunked(rowsPerCol)
                    }
                    val qpRowState = rememberLazyListState()
                    LazyRow(
                        state = qpRowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = qpRowState, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(recColumns, key = { col -> "yt-rec-col-${col.first().ytVideoId ?: col.first().id}" }) { colTracks ->
                            Column(
                                modifier = Modifier.width(282.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                colTracks.forEach { ytTrack ->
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
                                        Box(Modifier.size(CadenceTokens.InlineThumbSize).clip(RoundedCornerShape(CadenceTokens.InlineThumbRadius))) {
                                            ArtworkThumb(
                                                artUri = ytTrack.artUri,
                                                paletteKey = ytTrack.paletteKey,
                                                contentDescription = null,
                                                shape = RoundedCornerShape(CadenceTokens.InlineThumbRadius),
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
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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

        val recNormKeys = if (uiState.selectedHomeChip == null) {
            uiState.ytRecommendedTracks.map { t ->
                AppleMusicMatcher.cleanTitle(t.title).lowercase().trim()
            }.toSet()
        } else emptySet()

        val uniqueShelves = uiState.ytHomeShelves
            .distinctBy { it.title.trim().lowercase() }
            .map { shelf ->
                if (shelf.style == ShelfStyle.LISTEN_AGAIN_GRID || recNormKeys.isEmpty()) shelf
                else {
                    val filtered = shelf.tracks.filterNot { track ->
                        AppleMusicMatcher.cleanTitle(track.title).lowercase().trim() in recNormKeys
                    }
                    shelf.copy(tracks = if (filtered.size >= 2) filtered else shelf.tracks)
                }
            }

        uniqueShelves.forEachIndexed { shelfIdx, shelf ->
            item(key = "yt_shelf_${shelfIdx}_${shelf.title}") {
                Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .tactilePress(0.98f)
                            .clickable { expandedShelf = shelf }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = shelf.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "See all ${shelf.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    when (shelf.style) {
                        ShelfStyle.TOP_PICKS_HERO -> {
                            val heroRowState = rememberLazyListState()
                            LazyRow(
                                state = heroRowState,
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = heroRowState, snapPosition = SnapPosition.Start),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(shelf.collections, key = { "hero-${shelfIdx}-${it.browseId}" }, contentType = { "hero_card" }) { col ->
                                    Column(
                                        modifier = Modifier
                                            .width(CadenceTokens.HeroPosterWidth)
                                            .tactilePress(0.96f)
                                            .clickable { onOpenYtCollection(col.browseId) },
                                    ) {
                                        ArtworkThumb(
                                            artUri = col.artUri,
                                            paletteKey = "cobalt",
                                            contentDescription = col.title,
                                            shape = RoundedCornerShape(CadenceTokens.HeroPosterRadius),
                                            modifier = Modifier.size(CadenceTokens.HeroPosterWidth),
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = col.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                lineHeight = 18.sp,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub = col.subtitle.substringBefore(",").substringBefore("·").trim()
                                        if (sub.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ShelfStyle.LISTEN_AGAIN_GRID -> {
                            val trackCols = remember(shelf.tracks) { shelf.tracks.chunked(2) }
                            val laRowState = rememberLazyListState()
                            LazyRow(
                                state = laRowState,
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = laRowState, snapPosition = SnapPosition.Start),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(trackCols, key = { col -> "la-${shelfIdx}-${col.first().ytVideoId ?: col.first().id}" }, contentType = { "listen_again_col" }) { pair ->
                                    Column(
                                        modifier = Modifier.width(CadenceTokens.CompactPosterSize),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        pair.forEach { ytTrack ->
                                            val isCurrent = uiState.currentTrack?.id == ytTrack.id
                                            @OptIn(ExperimentalFoundationApi::class)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .tactilePress(0.95f)
                                                    .combinedClickable(
                                                        onClick = { onPlayTrack(ytTrack) },
                                                        onLongClick = { peekTrack = ytTrack },
                                                    ),
                                            ) {
                                                Box(Modifier.size(CadenceTokens.CompactPosterSize).clip(RoundedCornerShape(CadenceTokens.CompactPosterRadius))) {
                                                    ArtworkThumb(
                                                        artUri = ytTrack.artUri,
                                                        paletteKey = ytTrack.paletteKey,
                                                        contentDescription = null,
                                                        shape = RoundedCornerShape(CadenceTokens.CompactPosterRadius),
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                    if (isCurrent) {
                                                        LiveEqualizerOverlay(
                                                            isPlaying = uiState.isPlaying,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(5.dp))
                                                Text(
                                                    text = ytTrack.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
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

                        ShelfStyle.LIVE_WIDE -> {
                            val liveRowState = rememberLazyListState()
                            LazyRow(
                                state = liveRowState,
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = liveRowState, snapPosition = SnapPosition.Start),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(shelf.tracks, key = { "live-t-${shelfIdx}-${it.ytVideoId ?: it.id}" }, contentType = { "live_track" }) { ytTrack ->
                                    Column(
                                        modifier = Modifier
                                            .width(CadenceTokens.WidePosterWidth)
                                            .tactilePress(0.96f)
                                            .clickable { onPlayTrack(ytTrack) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(CadenceTokens.WidePosterWidth)
                                                .height(CadenceTokens.WidePosterHeight)
                                                .clip(RoundedCornerShape(CadenceTokens.WidePosterRadius))
                                        ) {
                                            ArtworkThumb(
                                                artUri = ytTrack.artUri,
                                                paletteKey = ytTrack.paletteKey,
                                                contentDescription = ytTrack.title,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp),
                                            ) {
                                                Text(
                                                    text = "LIVE SESSION",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = ytTrack.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (uiState.currentTrack?.id == ytTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                items(shelf.collections, key = { "live-c-${shelfIdx}-${it.browseId}" }, contentType = { "live_col" }) { col ->
                                    Column(
                                        modifier = Modifier
                                            .width(CadenceTokens.WidePosterWidth)
                                            .tactilePress(0.96f)
                                            .clickable { onOpenYtCollection(col.browseId) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(CadenceTokens.WidePosterWidth)
                                                .height(CadenceTokens.WidePosterHeight)
                                                .clip(RoundedCornerShape(CadenceTokens.WidePosterRadius))
                                        ) {
                                            ArtworkThumb(
                                                artUri = col.artUri,
                                                paletteKey = "cobalt",
                                                contentDescription = col.title,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp),
                                            ) {
                                                Text(
                                                    text = "LIVE SESSION",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = col.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = col.subtitle.substringBefore(",").substringBefore("·").trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        ShelfStyle.QUICK_PICKS_ROWS -> {
                            val cols = remember(shelf.tracks) {
                                val rows = if (shelf.tracks.size >= 8) 4 else 2
                                shelf.tracks.chunked(rows)
                            }
                            val qprRowState = rememberLazyListState()
                            LazyRow(
                                state = qprRowState,
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = qprRowState, snapPosition = SnapPosition.Start),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(cols, key = { c -> "qpr-${shelfIdx}-${c.first().ytVideoId ?: c.first().id}" }, contentType = { "qp_col" }) { colTracks ->
                                    Column(
                                        modifier = Modifier.width(276.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        colTracks.forEach { ytTrack ->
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
                                                Box(Modifier.size(CadenceTokens.InlineThumbSize).clip(RoundedCornerShape(CadenceTokens.InlineThumbRadius))) {
                                                    ArtworkThumb(
                                                        artUri = ytTrack.artUri,
                                                        paletteKey = ytTrack.paletteKey,
                                                        contentDescription = null,
                                                        shape = RoundedCornerShape(CadenceTokens.InlineThumbRadius),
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
                                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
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

                        ShelfStyle.STANDARD -> {
                            val stdRowState = rememberLazyListState()
                            LazyRow(
                                state = stdRowState,
                                flingBehavior = rememberSnapFlingBehavior(lazyListState = stdRowState, snapPosition = SnapPosition.Start),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(shelf.tracks, key = { "sh-${shelfIdx}-t-${it.ytVideoId ?: it.id}" }, contentType = { "shelf_track" }) { ytTrack ->
                                    Column(
                                        modifier = Modifier
                                            .width(CadenceTokens.StandardPosterSize)
                                            .tactilePress(0.95f)
                                            .clickable { onPlayTrack(ytTrack) }
                                    ) {
                                        ArtworkThumb(
                                            artUri = ytTrack.artUri,
                                            paletteKey = ytTrack.paletteKey,
                                            contentDescription = null,
                                            shape = RoundedCornerShape(CadenceTokens.StandardPosterRadius),
                                            modifier = Modifier.size(CadenceTokens.StandardPosterSize)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = ytTrack.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (uiState.currentTrack?.id == ytTrack.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                items(shelf.collections, key = { "sh-${shelfIdx}-c-${it.browseId}" }, contentType = { "shelf_collection" }) { col ->
                                    val isArtistCard = col.type.equals("ARTIST", ignoreCase = true) || col.browseId.startsWith("UC")
                                    Column(
                                        horizontalAlignment = if (isArtistCard) Alignment.CenterHorizontally else Alignment.Start,
                                        modifier = Modifier
                                            .width(CadenceTokens.StandardPosterSize)
                                            .tactilePress(0.96f)
                                            .clickable { onOpenYtCollection(col.browseId) }
                                    ) {
                                        ArtworkThumb(
                                            artUri = col.artUri,
                                            paletteKey = "cobalt",
                                            contentDescription = null,
                                            shape = if (isArtistCard) CircleShape else RoundedCornerShape(CadenceTokens.StandardPosterRadius),
                                            modifier = Modifier.size(CadenceTokens.StandardPosterSize)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = col.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = col.subtitle.substringBefore(",").substringBefore("·").trim(),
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

        if (uiState.isLoadingMoreHome) {
            item(key = "home_load_more_indicator") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(modifier = Modifier.size(32.dp))
                }
            }
        }

        item(key = "musicdl_hub") {
            val musicDl = LocalMusicDlActions.current
            var showLinkBar by rememberSaveable { mutableStateOf(false) }
            var showQueue by rememberSaveable { mutableStateOf(false) }
            var linkUrl by rememberSaveable { mutableStateOf("") }
            val activeCount = uiState.downloadQueue.count {
                it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "musicdl",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { showLinkBar = !showLinkBar },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Link, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste link", style = MaterialTheme.typography.labelMedium)
                        }
                        if (uiState.downloadQueue.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = { showQueue = !showQueue },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    if (activeCount > 0) "Queue ($activeCount)" else "Queue (${uiState.downloadQueue.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                val motion = LocalCadenceMotion.current
                AnimatedVisibility(
                    visible = showLinkBar,
                    enter = expandVertically(motion.defaultSpatial()) + fadeIn(motion.fastEffects()),
                    exit = shrinkVertically(motion.fastSpatial()) + fadeOut(motion.fastEffects()),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = linkUrl,
                                onValueChange = { linkUrl = it },
                                placeholder = { Text("Spotify, Apple Music, or YouTube Music link") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = uiState.importStatusMessage ?: "Streams immediately & saves to Music/Cadence",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                Button(
                                    onClick = {
                                        val clean = linkUrl.trim()
                                        if (clean.isNotBlank()) {
                                            musicDl.onDownloadFromUrl(clean)
                                            showQueue = true
                                        }
                                    },
                                    enabled = linkUrl.isNotBlank(),
                                    shape = CircleShape,
                                ) {
                                    Text("Play & Download")
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showQueue && uiState.downloadQueue.isNotEmpty(),
                    enter = expandVertically(motion.defaultSpatial()) + fadeIn(motion.fastEffects()),
                    exit = shrinkVertically(motion.fastSpatial()) + fadeOut(motion.fastEffects()),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Download Queue (${uiState.downloadQueue.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                TextButton(onClick = musicDl.onClearCompleted) {
                                    Text("Clear done")
                                }
                            }
                            uiState.downloadQueue.take(12).forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val statusLabel = when (item.status) {
                                                DownloadStatus.QUEUED -> "Queued"
                                                DownloadStatus.DOWNLOADING -> "${(item.progress * 100).toInt()}%"
                                                DownloadStatus.COMPLETED -> if (item.exportedToMusic) "Saved to Music/Cadence" else "Saved offline"
                                                DownloadStatus.FAILED -> item.error ?: "Failed"
                                            }
                                            Text(
                                                text = "${item.artist} · $statusLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        when (item.status) {
                                            DownloadStatus.QUEUED,
                                            DownloadStatus.DOWNLOADING -> IconButton(
                                                onClick = { musicDl.onCancelDownload(item.videoId) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Rounded.Close, "Cancel", modifier = Modifier.size(16.dp))
                                            }
                                            DownloadStatus.FAILED -> IconButton(
                                                onClick = { musicDl.onRetryDownload(item.videoId) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Rounded.Refresh, "Retry", modifier = Modifier.size(16.dp))
                                            }
                                            DownloadStatus.COMPLETED -> Icon(
                                                Icons.Rounded.DownloadDone,
                                                null,
                                                tint = Color(0xFF30D158),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (item.status == DownloadStatus.DOWNLOADING) {
                                        LinearProgressIndicator(
                                            progress = { item.progress.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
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
                                    .tactilePress(0.95f)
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
            item(key = "category_rows") {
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
                                .tactilePress(0.95f)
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
                        modifier = Modifier.fillMaxWidth().tactilePress(0.96f).clip(RoundedCornerShape(14.dp)).clickable {
                            onPlayTrack(pt); peekTrack = null
                        },
                    ) {
                        Text("Play Now", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().tactilePress(0.96f).clip(RoundedCornerShape(14.dp)).clickable {
                            onPlayNext(pt); peekTrack = null
                        },
                    ) {
                        Text("Play Next", modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().tactilePress(0.96f).clip(RoundedCornerShape(14.dp)).clickable {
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

    // Faint scroll-only status bar gradient (lies strictly inside status bar area; invisible at scroll top)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .align(Alignment.TopCenter)
            .graphicsLayer { alpha = topStatusScrimAlpha }
            .background(
                Brush.verticalGradient(
                    0.0f to surfaceBg.copy(alpha = 0.98f),
                    0.58f to surfaceBg.copy(alpha = 0.90f),
                    0.80f to surfaceBg.copy(alpha = 0.56f),
                    0.93f to surfaceBg.copy(alpha = 0.18f),
                    1.0f to Color.Transparent,
                ),
            ),
    )

    val motion = LocalCadenceMotion.current
    var renderedExpandedShelf by remember { mutableStateOf<YtShelf?>(null) }
    if (expandedShelf != null) renderedExpandedShelf = expandedShelf
    BackHandler(enabled = expandedShelf != null) { expandedShelf = null }

    AnimatedVisibility(
        visible = expandedShelf != null,
        enter = fadeIn(motion.fastEffects()) + slideInHorizontally(motion.defaultSpatial()) { it / 5 },
        exit = fadeOut(motion.fastEffects()) + slideOutHorizontally(motion.fastSpatial()) { it / 4 },
        modifier = Modifier.fillMaxSize(),
    ) {
        val shelf = renderedExpandedShelf
        if (shelf != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = { expandedShelf = null },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = bottomInsetPadding + 48.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (shelf.collections.isNotEmpty()) {
                        gridItems(shelf.collections, key = { "exp-col-${it.browseId}" }) { col ->
                            val isArtistCard = col.type.equals("ARTIST", ignoreCase = true) || col.browseId.startsWith("UC")
                            Column(
                                horizontalAlignment = if (isArtistCard) Alignment.CenterHorizontally else Alignment.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePress(0.96f)
                                    .clickable {
                                        expandedShelf = null
                                        onOpenYtCollection(col.browseId)
                                    },
                            ) {
                                ArtworkThumb(
                                    artUri = col.artUri,
                                    paletteKey = "cobalt",
                                    contentDescription = col.title,
                                    shape = if (isArtistCard) CircleShape else RoundedCornerShape(CadenceTokens.StandardPosterRadius),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = col.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (col.subtitle.isNotBlank()) {
                                    Text(
                                        text = col.subtitle.substringBefore(",").substringBefore("·").trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    if (shelf.tracks.isNotEmpty()) {
                        gridItemsIndexed(
                            items = shelf.tracks,
                            key = { idx, t -> "exp-tr-${t.ytVideoId ?: t.id}_$idx" },
                            span = { _, _ -> GridItemSpan(2) },
                        ) { idx, ytTrack ->
                            val isCurrent = uiState.currentTrack?.id == ytTrack.id
                            val shape = CadenceTokens.groupedRowShape(idx, shelf.tracks.size)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .tactilePress(0.98f)
                                    .clickable { onPlayTrack(ytTrack) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(CadenceTokens.InlineThumbSize).clip(RoundedCornerShape(CadenceTokens.InlineThumbRadius))) {
                                    ArtworkThumb(
                                        artUri = ytTrack.artUri,
                                        paletteKey = ytTrack.paletteKey,
                                        contentDescription = null,
                                        shape = RoundedCornerShape(CadenceTokens.InlineThumbRadius),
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
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = ytTrack.artist.substringBefore(",").substringBefore("·").trim(),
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
            .tactilePress(0.97f)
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
            .tactilePress(0.97f)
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
