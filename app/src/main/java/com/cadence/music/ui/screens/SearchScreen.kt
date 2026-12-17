package com.cadence.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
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
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.data.CleanStudioGuard
import android.content.Intent
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.window.core.layout.WindowWidthSizeClass
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.cadence.music.MainActivity
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.model.Track
import com.cadence.music.recognition.RecognitionTileService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.cadence.music.model.YtCollection
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.theme.m3eSegmentedItemShape
import com.cadence.music.ui.theme.tactilePress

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

    val quickQueries = remember(uiState.ytHomeTracks, uiState.tracks) {
        val dynamic = (uiState.ytHomeTracks + uiState.tracks)
            .filter { CleanStudioGuard.isCleanStudioTrack(it) }
            .map { it.artist.substringBefore(",").substringBefore("&").substringBefore("·").trim() }
            .filter { it.length in 2..26 && !it.equals("Unknown Artist", ignoreCase = true) }
            .distinct()
            .take(6)
        dynamic.ifEmpty { listOf("Arijit Singh", "AR Rahman", "Pritam", "Shreya Ghoshal", "Taylor Swift") }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    var searchScope by rememberSaveable { mutableStateOf(0) } // 0 = Catalog, 1 = Your library
    var searchCategory by rememberSaveable { mutableStateOf(0) } // 0 = Top results, 1 = Artists, 2 = Albums, 3 = Playlists, 4 = Songs

    val recentItems = remember(uiState.preferences.recentSearchesJson) {
        uiState.preferences.recentSearchesJson
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
    }

    val commitRecentSearch: (String) -> Unit = remember(recentItems, prefsRepo, scope) {
        { raw ->
            val cleaned = raw.trim()
            if (cleaned.length >= 2) {
                val updated = (listOf(cleaned) + recentItems.filterNot { it.equals(cleaned, ignoreCase = true) }).take(10)
                scope.launch { prefsRepo.setRecentSearchesJson(updated.joinToString("\n")) }
            }
        }
    }
    val playTrackAndCommit: (Track) -> Unit = { track ->
        commitRecentSearch(query)
        onPlayTrack(track)
    }
    val openYtAndCommit: (String) -> Unit = { browseId ->
        commitRecentSearch(query)
        onOpenYtCollection(browseId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection)
            .statusBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomInsetPadding + 132.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Search",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            letterSpacing = (-0.8).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                val intent = Intent(context, MainActivity::class.java).apply {
                                    action = RecognitionTileService.ACTION_RECOGNIZE_SONG
                                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                }
                                context.startActivity(intent)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Recognize song",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Recognize",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search songs, artists, albums…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { commitRecentSearch(query) }),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable { onQueryChange("") },
                            )
                        }
                    }
                }

            }
        }

        if (query.isBlank()) {
            if (recentItems.isNotEmpty()) {
                item(key = "recent-searches") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent searches",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        scope.launch { prefsRepo.setRecentSearchesJson("") }
                                    },
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            recentItems.forEachIndexed { idx, entry ->
                                val rowShape = when {
                                    recentItems.size <= 1 -> RoundedCornerShape(18.dp)
                                    idx == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                    idx == recentItems.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                                    else -> RoundedCornerShape(6.dp)
                                }
                                Surface(
                                    shape = rowShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .clickable { val parts = entry.split("|"); onQueryChange(if (parts.size >= 2) parts[1] else entry) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        val parts = entry.split("|")
                                        val isEntity = parts.size >= 3
                                        val rType = if (isEntity) parts[0] else "query"
                                        val rTitle = if (isEntity) parts[1] else entry
                                        val rSubtitle = if (isEntity) parts[2] else ""
                                        val rArt = if (parts.size >= 4) parts[3].takeIf { it.isNotBlank() } else null
                                        if (rArt != null) {
                                            AsyncImage(
                                                model = rArt,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(if (rType == "artist") CircleShape else RoundedCornerShape(8.dp)),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isEntity) FontWeight.Medium else FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (rSubtitle.isNotBlank()) {
                                                Text(
                                                    text = rSubtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove recent search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable {
                                                    val remaining = recentItems.filterNot { it == entry }
                                                    scope.launch { prefsRepo.setRecentSearchesJson(remaining.joinToString("\n")) }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "quick-chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickQueries, key = { it }, contentType = { "quick_query" }) { chip ->
                        SuggestionChip(
                            onClick = { onQueryChange(chip) },
                            label = {
                                Text(
                                    chip,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = null,
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            }

            if (uiState.isLoadingYtHome && uiState.ytHomeTracks.isEmpty()) {
                item(key = "yt-loading") {
                    val shimmerTransition = rememberInfiniteTransition(label = "searchPicksSkeleton")
                    val shimmerShift by shimmerTransition.animateFloat(
                        initialValue = -320f,
                        targetValue = 980f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "searchPicksShift",
                    )
                    val base = MaterialTheme.colorScheme.surfaceContainerHigh
                    val hi = MaterialTheme.colorScheme.surfaceContainerHighest
                    val shimmerBrush = Brush.linearGradient(
                        colors = listOf(base.copy(alpha = 0.55f), hi.copy(alpha = 0.95f), base.copy(alpha = 0.55f)),
                        start = androidx.compose.ui.geometry.Offset(shimmerShift, 0f),
                        end = androidx.compose.ui.geometry.Offset(shimmerShift + 300f, 110f),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmerBrush),
                        )
                        listOf(0.72f, 0.58f, 0.80f, 0.64f, 0.52f, 0.70f).forEach { frac ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(shimmerBrush),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((frac * 0.6f).coerceAtLeast(0.28f))
                                            .height(11.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(shimmerBrush),
                                    )
                                }
                            }
                        }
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
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
                items(
                    uiState.ytHomeTracks,
                    key = { "pick-${it.ytVideoId ?: it.id}" },
                ) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { playTrackAndCommit(track) },
                        showDivider = false,
                    )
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
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val cats = listOf("All", "Artists", "Albums", "Playlists", "Songs")
                            itemsIndexed(cats, key = { idx, _ -> idx }, contentType = { _, _ -> "category_chip" }) { idx, label ->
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

            val showArtists = searchScope == 0 && (searchCategory == 0 || searchCategory == 1)
            val showPlaylists = searchScope == 0 && (searchCategory == 0 || searchCategory == 3)
            val showAlbums = (searchScope == 0 && (searchCategory == 0 || searchCategory == 2)) || searchScope == 1
            val showCatalogSongs = searchScope == 0 && (searchCategory == 0 || searchCategory == 4)
            val showLibrarySongs = searchScope == 1 || (searchScope == 0 && searchCategory == 0)

            val cleanQuery = query.lowercase().trim()
            val mergedCatalogSongs = (uiState.appleSearchResults + uiState.ytSearchResults)
                .distinctBy { t ->
                    val nt = com.cadence.music.catalog.AppleMusicMatcher.cleanTitle(t.title).lowercase().trim()
                    val na = t.artist.substringBefore(",").substringBefore("·").substringBefore("&").trim().lowercase()
                    "$nt|$na"
                }
            val filteredYtArtists = if (uiState.appleSearchArtists.isNotEmpty()) {
                uiState.ytSearchArtists.filterNot { a ->
                    val sub = a.subtitle.lowercase()
                    sub.contains("subscriber") && !sub.contains("m ") && !sub.contains("k ") && !sub.contains("million")
                }
            } else {
                uiState.ytSearchArtists
            }
            val mergedArtists = (uiState.appleSearchArtists + filteredYtArtists)
                .distinctBy { it.title.lowercase().trim() }
            val mergedPlaylists = (uiState.appleDirectSearchPlaylists + uiState.appleSearchPlaylists)
                .distinctBy { it.title.lowercase().trim() }
            val mergedCatalogAlbums = (uiState.appleSearchAlbums + uiState.ytSearchAlbums)
                .distinctBy { it.title.lowercase().trim() }

            val topSongExact = mergedCatalogSongs.firstOrNull()?.let { s ->
                val st = com.cadence.music.catalog.AppleMusicMatcher.cleanTitle(s.title).lowercase().trim()
                st == cleanQuery || st.startsWith("$cleanQuery ")
            } == true
            val topArtistExact = mergedArtists.firstOrNull()?.let { a ->
                val at = a.title.lowercase().trim()
                at == cleanQuery && !a.artUri.isNullOrBlank()
            } == true
            val leadWithSongs = searchCategory == 0 && showCatalogSongs && mergedCatalogSongs.isNotEmpty() && topSongExact && !topArtistExact

            if (uiState.isSearchingAppleMusic && mergedArtists.isEmpty() && uiState.appleSearchResults.isEmpty()) {
                item(key = "apple-search-loading") {
                    val shimmerTransition = rememberInfiniteTransition(label = "activeSearchSkeleton")
                    val shimmerShift by shimmerTransition.animateFloat(
                        initialValue = -320f,
                        targetValue = 980f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "activeSearchShift",
                    )
                    val base = MaterialTheme.colorScheme.surfaceContainerHigh
                    val hi = MaterialTheme.colorScheme.surfaceContainerHighest
                    val shimmerBrush = Brush.linearGradient(
                        colors = listOf(base.copy(alpha = 0.55f), hi.copy(alpha = 0.95f), base.copy(alpha = 0.55f)),
                        start = androidx.compose.ui.geometry.Offset(shimmerShift, 0f),
                        end = androidx.compose.ui.geometry.Offset(shimmerShift + 300f, 110f),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            repeat(3) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(shimmerBrush),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(58.dp)
                                            .height(11.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(shimmerBrush),
                                    )
                                }
                            }
                        }
                        listOf(0.74f, 0.56f, 0.82f, 0.62f).forEach { frac ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(shimmerBrush),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((frac * 0.6f).coerceAtLeast(0.28f))
                                            .height(11.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(shimmerBrush),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 0. Top matching Songs first when query directly matches a song title (e.g. "perfect" -> Perfect - Ed Sheeran)
            if (leadWithSongs) {
                item(key = "top-songs-header") {
                    Text(
                        "Top Results",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)
                            .semantics { heading() },
                    )
                }
                items(mergedCatalogSongs.take(5), key = { "top-song-" + (it.appleMusicCatalogId ?: it.ytVideoId ?: it.id.toString()) }, contentType = { "top_song" }) { track ->
                    val isApple = track.isAppleMusicTrack
                    SearchTrackRow(
                        track = track,
                        isActive = if (isApple) {
                            uiState.currentTrack?.isAppleMusicTrack == true &&
                                uiState.currentTrack.appleMusicCatalogId == track.appleMusicCatalogId
                        } else {
                            uiState.currentTrack?.id == track.id
                        },
                        isDownloaded = !isApple && track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = if (!isApple) track.ytVideoId?.let { uiState.downloadProgress[it] } else null,
                        onDownload = { if (!isApple) onDownloadTrack(track) },
                        onClick = { playTrackAndCommit(track) },
                    )
                }
            }

            // 1. Artists shelf
            if (showArtists && mergedArtists.isNotEmpty()) {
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
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(mergedArtists, key = { "artist-${it.browseId}" }, contentType = { "artist_card" }) { artist ->
                            SearchArtistCard(
                                artist = artist,
                                onClick = { openYtAndCommit(artist.browseId) },
                            )
                        }
                    }
                }
            }

            // 2. Playlists shelf (Apple Music curated & Essentials)
            if (showPlaylists && mergedPlaylists.isNotEmpty()) {
                item(key = "playlists-header") {
                    Text(
                        "Playlists",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                    )
                }
                item(key = "playlists-row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(mergedPlaylists, key = { "pl-${it.browseId}" }, contentType = { "playlist_card" }) { pl ->
                            SearchAlbumCard(
                                title = pl.title,
                                subtitle = pl.subtitle,
                                artUri = pl.artUri,
                                paletteKey = "cobalt",
                                onClick = { openYtAndCommit(pl.browseId) },
                            )
                        }
                    }
                }
            }

            // 3. Albums shelf (Apple Music + YouTube Music + matching local albums)
            if (showAlbums && ((searchScope == 0 && mergedCatalogAlbums.isNotEmpty()) || localAlbums.isNotEmpty())) {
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
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (searchScope == 0) items(mergedCatalogAlbums, key = { "cat-alb-${it.browseId}" }, contentType = { "catalog_album" }) { album ->
                            SearchAlbumCard(
                                title = album.title,
                                subtitle = album.subtitle,
                                artUri = album.artUri,
                                paletteKey = "cobalt",
                                onClick = { openYtAndCommit(album.browseId) },
                            )
                        }
                        items(localAlbums, key = { "loc-alb-${it.id}" }, contentType = { "local_album" }) { album ->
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

            // 4. Songs list (Apple-first deduplicated Apple Music + YouTube Music)
            val remainingSongs = if (leadWithSongs) mergedCatalogSongs.drop(5) else mergedCatalogSongs
            if (showCatalogSongs && remainingSongs.isNotEmpty()) {
                item(key = "yt-results-header") {
                    Text(
                        if (leadWithSongs) "More Songs" else "Songs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.35).sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(remainingSongs, key = { "merged-song-" + (it.appleMusicCatalogId ?: it.ytVideoId ?: it.id.toString()) }, contentType = { "song_row" }) { track ->
                    val isApple = track.isAppleMusicTrack
                    SearchTrackRow(
                        track = track,
                        isActive = if (isApple) {
                            uiState.currentTrack?.isAppleMusicTrack == true &&
                                uiState.currentTrack.appleMusicCatalogId == track.appleMusicCatalogId
                        } else {
                            uiState.currentTrack?.id == track.id
                        },
                        isDownloaded = !isApple && track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = if (!isApple) track.ytVideoId?.let { uiState.downloadProgress[it] } else null,
                        onDownload = { if (!isApple) onDownloadTrack(track) },
                        onClick = { playTrackAndCommit(track) },
                    )
                }
            }

            if (showLibrarySongs && uiState.appleLibrarySearchResults.isNotEmpty()) {
                item(key = "apple-library-results-header") {
                    Text(
                        "In Your Apple Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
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
                        onClick = { playTrackAndCommit(track) },
                    )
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
                items(localResults, key = { "local-${it.id}" }, contentType = { "local_song_row" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { playTrackAndCommit(track) },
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
            .tactilePress(pressedScale = 0.95f)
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
            .width(124.dp)
            .tactilePress(0.95f)
            .tactilePress(pressedScale = 0.96f).clickable(onClick = onClick),
    ) {
        ArtworkThumb(
            artUri = artUri,
            paletteKey = paletteKey,
            contentDescription = null,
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
                .tactilePress(0.98f)
                .tactilePress(pressedScale = 0.96f).clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = null,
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
