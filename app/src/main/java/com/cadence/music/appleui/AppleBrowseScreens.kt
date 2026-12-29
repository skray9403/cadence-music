package com.cadence.music.appleui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.applebridge.AppleShelf
import com.slapps.cupertino.CupertinoActivityIndicator
import com.slapps.cupertino.CupertinoHorizontalDivider
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.outlined.ChevronForward
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Immutable
private data class RadioStationTile(
    val id: String,
    val wordmark: String,
    val subLabel: String,
    val accentColor: Color,
    val bandTint: Color,
    val scheduleText: String,
    val description: String,
    val isItalic: Boolean = false,
)

@Immutable
internal data class SearchCategoryTile(
    val label: String,
    val startColor: Color,
    val endColor: Color,
)

@Immutable
private data class LibraryCategoryRowSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

private val AppleRadioStations = listOf(
    RadioStationTile(
        id = "station_1",
        wordmark = "1",
        subLabel = "Cadence 1",
        accentColor = Color(0xFFFA233B),
        bandTint = Color(0xFFB39EA4),
        scheduleText = "11:30 am–1:30 pm",
        description = "The world's best new music is on Cadence 1.",
    ),
    RadioStationTile(
        id = "station_hits",
        wordmark = "HITS",
        subLabel = "Cadence Hits",
        accentColor = Color(0xFF0099F7),
        bandTint = Color(0xFF6B8DA6),
        scheduleText = "1:30 pm–3:30 pm",
        description = "Nonstop chart-topping hits across every era.",
        isItalic = true,
    ),
    RadioStationTile(
        id = "station_country",
        wordmark = "COUNTRY",
        subLabel = "Cadence Country",
        accentColor = Color(0xFF0047AB),
        bandTint = Color(0xFF8C7B5C),
        scheduleText = "3:30 pm–5:30 pm",
        description = "Today's country favorites and rising Nashville stars.",
    ),
    RadioStationTile(
        id = "station_musica",
        wordmark = "MÚSICA\nUNO",
        subLabel = "Música Uno",
        accentColor = Color(0xFFE61C7F),
        bandTint = Color(0xFF9E5A7A),
        scheduleText = "5:30 pm–7:30 pm",
        description = "Global Latin rhythms, urbano, and pop essentials.",
        isItalic = true,
    ),
    RadioStationTile(
        id = "station_club",
        wordmark = "club",
        subLabel = "Cadence Club",
        accentColor = Color(0xFF1C1C1E),
        bandTint = Color(0xFF52545C),
        scheduleText = "Live DJ Mixes",
        description = "Continuous dancefloor sets and late-night mixes.",
        isItalic = true,
    ),
    RadioStationTile(
        id = "station_chill",
        wordmark = "Chill",
        subLabel = "Cadence Chill",
        accentColor = Color(0xFF1C9BEF),
        bandTint = Color(0xFF4F7A94),
        scheduleText = "All Day",
        description = "Unwind with mellow acoustic, ambient, and lo-fi grooves.",
    ),
)

internal val AppleSearchCategories = listOf(
    SearchCategoryTile("DJ Mixes", Color(0xFF00C86B), Color(0xFF007A43)),
    SearchCategoryTile("Pop", Color(0xFFFF6E9C), Color(0xFFD62E68)),
    SearchCategoryTile("Indian Independent", Color(0xFF00C9A7), Color(0xFF007A68)),
    SearchCategoryTile("Bollywood", Color(0xFFA276FF), Color(0xFF5E35B8)),
    SearchCategoryTile("Punjabi", Color(0xFFB86AB8), Color(0xFF6B357A)),
    SearchCategoryTile("Tamil", Color(0xFF9C59D1), Color(0xFF53257F)),
    SearchCategoryTile("Telugu", Color(0xFF3A8DFF), Color(0xFF1B4FA8)),
    SearchCategoryTile("Cadence Radio", Color(0xFFFF2442), Color(0xFFA8001A)),
    SearchCategoryTile("Charts", Color(0xFF9B9B1F), Color(0xFF47470A)),
    SearchCategoryTile("Hip-Hop", Color(0xFFFF7A2F), Color(0xFFAD3B08)),
)

private val AppleLibraryCategories = listOf(
    LibraryCategoryRowSpec("playlists", "Playlists", AppleVectorIcons.LibPlaylists),
    LibraryCategoryRowSpec("artists", "Artists", AppleVectorIcons.LibArtists),
    LibraryCategoryRowSpec("albums", "Albums", AppleVectorIcons.LibraryTab),
    LibraryCategoryRowSpec("songs", "Songs", AppleVectorIcons.LibSongs),
    LibraryCategoryRowSpec("tv_movies", "TV & Movies", AppleVectorIcons.LibTvMovies),
)

/**
 * Browse screens (Home, New, Radio, Library, Search) calibrated 1:1 to Apple Music Android:
 * - Home (`1000147524`): `Top Picks for You` tall editorial cards + `Recently Played >` + `Featured Artists`
 * - New (`1000147539`): Above-card metadata editorial hero + `The Top Songs of 2026 >` + `Best New Songs >`
 * - Radio (`1000147538`): 3x2 white station tile grid + `On Air Now` card + `Latest Radio Episodes >`
 * - Library (`1000147537`): `+playlist` & `⋮` top actions + 5 category rows + `Recently Added` 2-col grid
 * - Search (`1000147541` / `1000147540`): Pill bar + 2-col colorful category grid; active mode with
 *   `←`/pill/`×` + `Catalog | Your Library` blue underline tabs + autocomplete + mixed Artist/Song/Album results
 */
@Composable
fun AppleBrowseContent(
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    tracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    animateEqualizer: Boolean = true,
    reduceMotion: Boolean = false,
    backgroundMotionEnabled: Boolean,
    onToggleBackgroundMotion: (Boolean) -> Unit,
    onSelectTrack: (AppleTrack, Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onScrollCollapseSignal: (Float, Boolean) -> Unit,
    bottomContentPadding: Dp = AppleRuler.BrowseBottomPadding,
    searchQuery: String = "",
    searchResults: List<AppleTrack> = emptyList(),
    isSearching: Boolean = false,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    userInitials: String = "SK",
    onCreatePlaylist: () -> Unit = {},
    onLibraryCategoryClick: (String) -> Unit = {},
    onSearchCategoryClick: (String) -> Unit = {},
    onDismissSearch: () -> Unit = {},
    homeShelves: List<AppleShelf> = emptyList(),
    recommendedTracks: List<AppleTrack> = emptyList(),
    recentlyPlayedTracks: List<AppleTrack> = emptyList(),
    libraryTracks: List<AppleTrack> = emptyList(),
    libraryPlaylists: List<AppleCollectionSummary> = emptyList(),
    libraryAlbums: List<AppleCollectionSummary> = emptyList(),
    searchArtists: List<AppleCollectionSummary> = emptyList(),
    searchAlbums: List<AppleCollectionSummary> = emptyList(),
    searchPlaylists: List<AppleCollectionSummary> = emptyList(),
    librarySearchResults: List<AppleTrack> = emptyList(),
    onOpenCollection: (AppleCollectionSummary) -> Unit = {},
    onStartMoodStation: ((String) -> Unit)? = null,
    onStartSongRadio: ((AppleTrack) -> Unit)? = null,
    onPlayNextInQueue: ((AppleTrack) -> Unit)? = null,
    onShuffleAllLibrary: (() -> Unit)? = null,
    recentSearches: List<String> = emptyList(),
    onAddRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabKey = if (isSearchActive) "search" else selectedTab.name
    var localSearchQuery by rememberSaveable { mutableStateOf("") }
    val activeQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
    val updateQuery: (String) -> Unit = { q ->
        if (onSearchQueryChange != null) onSearchQueryChange(q) else localSearchQuery = q
    }
    var searchScopeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Catalog, 1 = Your Library
    var activeLibraryCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchInputFocused by rememberSaveable { mutableStateOf(false) }
    var isSearchSubmitted by rememberSaveable { mutableStateOf(false) }
    var submittedFilterIndex by rememberSaveable { mutableIntStateOf(0) } // 0=Top Results, 1=Artists, 2=Albums, 3=Songs

    LaunchedEffect(isSearchActive) {
        if (!isSearchActive) {
            isSearchInputFocused = false
            isSearchSubmitted = false
            submittedFilterIndex = 0
        }
    }
    val homePicks = remember(recommendedTracks, tracks) {
        recommendedTracks.ifEmpty { tracks }
    }
    val homeRecent = remember(recentlyPlayedTracks, tracks) {
        recentlyPlayedTracks.ifEmpty { tracks }
    }
    val effectiveLibraryTracks = remember(libraryTracks, tracks) {
        libraryTracks.ifEmpty { tracks }
    }

    val uniqueArtists = remember(tracks) {
        tracks.distinctBy { it.primaryArtist.trim().lowercase() }
    }
    val uniqueAlbums = remember(tracks) {
        tracks.distinctBy { it.displayAlbum.trim().lowercase() }
    }

    val localSearchMatches = remember(tracks, activeQuery) {
        if (activeQuery.isBlank()) {
            tracks
        } else {
            tracks.filter {
                it.title.contains(activeQuery, ignoreCase = true) ||
                    it.artist.contains(activeQuery, ignoreCase = true) ||
                    it.displayAlbum.contains(activeQuery, ignoreCase = true) ||
                    (it.displayGenre?.contains(activeQuery, ignoreCase = true) == true)
            }
        }
    }

    val displayedSearchResults = remember(searchScopeIndex, searchResults, librarySearchResults, localSearchMatches) {
        if (searchScopeIndex == 1) {
            librarySearchResults.ifEmpty { localSearchMatches }
        } else {
            if (searchResults.isNotEmpty()) {
                val seen = HashSet<String>()
                buildList {
                    searchResults.forEach { if (seen.add(it.id)) add(it) }
                    localSearchMatches.forEach { if (seen.add(it.id)) add(it) }
                }
            } else {
                localSearchMatches
            }
        }
    }

    val queryTokens = remember(activeQuery) {
        activeQuery.lowercase().trim()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
    }
    val matchesQueryTokens: (String) -> Boolean = remember(queryTokens) {
        { text ->
            if (queryTokens.isEmpty()) true
            else {
                val norm = text.lowercase()
                queryTokens.any { norm.contains(it) }
            }
        }
    }

    val filteredSearchArtists = remember(searchArtists, matchesQueryTokens) {
        searchArtists.filter { matchesQueryTokens(it.title) }
    }
    val filteredSearchAlbums = remember(searchAlbums, matchesQueryTokens) {
        searchAlbums.filter { matchesQueryTokens("${it.title} ${it.subtitle}") }
    }
    val filteredSearchPlaylists = remember(searchPlaylists, matchesQueryTokens) {
        searchPlaylists.filter { matchesQueryTokens("${it.title} ${it.subtitle}") }
    }

    // Score exact > prefix > substring so direct song matches beat unrelated remixes/artists
    val rankedSearchSongs = remember(displayedSearchResults, activeQuery) {
        val q = activeQuery.trim().lowercase()
        if (q.isEmpty()) displayedSearchResults
        else displayedSearchResults.sortedByDescending { track ->
            val t = track.title.trim().lowercase()
            val a = track.primaryArtist.trim().lowercase()
            when {
                t == q || a == q -> 100
                t.startsWith(q) || a.startsWith(q) -> 80
                t.contains(q) -> 60
                a.contains(q) -> 40
                else -> 10
            }
        }
    }

    val matchingArtists = remember(rankedSearchSongs, activeQuery) {
        if (activeQuery.isBlank()) emptyList()
        else rankedSearchSongs
            .distinctBy { it.primaryArtist.trim().lowercase() }
            .take(2)
    }

    val autocompleteSuggestions = remember(activeQuery, rankedSearchSongs) {
        val q = activeQuery.trim()
        if (q.isBlank()) emptyList()
        else buildList {
            add(q)
            rankedSearchSongs.firstOrNull()?.title?.let { title ->
                if (title.isNotBlank() && !title.equals(q, ignoreCase = true)) add(title)
            }
            rankedSearchSongs.firstOrNull()?.primaryArtist?.let { artist ->
                if (artist.isNotBlank() && !artist.equals(q, ignoreCase = true) && size < 3) add(artist)
            }
        }.distinct().take(3)
    }

    AnimatedContent(
        targetState = tabKey,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground),
        label = "browseTabTransition"
    ) { activeKey ->
        val listState = rememberLazyListState()
        val density = LocalDensity.current
        val collapseDistancePx = with(density) { 48.dp.toPx() }
        val isSearchResultsMode = activeKey == "search" && activeQuery.isNotBlank()
        val isSearchRecentMode = activeKey == "search" && isSearchInputFocused && activeQuery.isBlank()
        val isSearchFocusedActive = isSearchResultsMode || isSearchRecentMode

        val isAtTop by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            }
        }
        val collapseFraction by remember {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / collapseDistancePx).coerceIn(0f, 1f)
            }
        }

        val nestedScrollConnection = remember(isAtTop) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    onScrollCollapseSignal(-available.y, isAtTop)
                    return Offset.Zero
                }
            }
        }

        val headerTitle = when (activeKey) {
            "search" -> "Search"
            AppleNavTab.Home.name -> "Home"
            AppleNavTab.New.name -> "New"
            AppleNavTab.Radio.name -> "Radio"
            AppleNavTab.Library.name -> "Library"
            else -> "Home"
        }

        val hazeState = rememberHazeState()
        val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val activeSearchFocusRequester = remember { FocusRequester() }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availWidth = maxWidth
            val isCompactHeight = maxHeight < 500.dp
            val topListPadding = when {
                isSearchResultsMode -> if (isCompactHeight) 116.dp else 168.dp
                isSearchRecentMode -> if (isCompactHeight) 68.dp else 108.dp
                else -> if (isCompactHeight) 64.dp else 112.dp
            }
            val radioCols = if (availWidth >= 700.dp) 6 else 3
            val libraryCols = when {
                availWidth >= 900.dp -> 5
                availWidth >= 600.dp -> 4
                else -> 2
            }
            val searchCategoryCols = when {
                availWidth >= 900.dp -> 4
                availWidth >= 600.dp -> 3
                else -> 2
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .nestedScroll(nestedScrollConnection)
                    .appleVerticalElasticOverscroll(enabled = !reduceMotion)
                    .then(if (activeKey == "search") Modifier.imePadding() else Modifier),
                contentPadding = PaddingValues(
                    top = topListPadding,
                    bottom = bottomContentPadding
                )
            ) {
                when (activeKey) {
                    // =========================================================
                    // HOME (1000147524.png)
                    // =========================================================
                    AppleNavTab.Home.name -> {
                        item(key = "home_top_picks_hdr") {
                            SectionHeader("Top Picks for You", showChevron = false)
                        }
                        item(key = "home_top_picks_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(homePicks.take(8), key = { idx, t -> "hero_${t.id}_$idx" }) { index, track ->
                                    HomeEditorialPickCard(
                                        track = track,
                                        eyebrow = if (index == 0) "Made for You" else (track.displayGenre ?: "New Release"),
                                        isStationStyle = index == 0,
                                        onClick = { onOpenAlbum(track.id) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                        }

                        item(key = "home_recent_hdr") {
                            SectionHeader("Recently Played", showChevron = true)
                        }
                        item(key = "home_recent_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(homeRecent.take(16), key = { "recent_${it.id}" }) { track ->
                                    SquareAlbumCard(
                                        track = track,
                                        size = AppleRuler.AlbumCardSize,
                                        isCurrent = track.id == currentTrack.id,
                                        onClick = { onSelectTrack(track, true) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                        }

                        item(key = "home_artists_hdr") {
                            SectionHeader("Featured Artists", showChevron = false)
                        }
                        item(key = "home_artists_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(uniqueArtists.take(12), key = { "artist_${it.id}" }) { artistTrack ->
                                    ArtistAvatarCard(
                                        track = artistTrack,
                                        onClick = { onOpenArtist(artistTrack.primaryArtist) }
                                    )
                                }
                            }
                        }

                        // Real backend Home shelves (YouTube Music / Apple Music)
                        homeShelves.take(6).forEachIndexed { shelfIdx, shelf ->
                            if (shelf.collections.isNotEmpty() || shelf.tracks.isNotEmpty()) {
                                item(key = "home_shelf_hdr_$shelfIdx") {
                                    Spacer(Modifier.height(26.dp))
                                    SectionHeader(shelf.title, showChevron = false)
                                }
                                item(key = "home_shelf_row_$shelfIdx") {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        itemsIndexed(
                                            shelf.collections,
                                            key = { cIdx, c -> "shelf_${shelfIdx}_col_${c.browseId}_$cIdx" }
                                        ) { _, col ->
                                            CollectionSquareCard(
                                                collection = col,
                                                size = AppleRuler.AlbumCardSize,
                                                onClick = { onOpenCollection(col) }
                                            )
                                        }
                                        itemsIndexed(
                                            shelf.tracks,
                                            key = { tIdx, t -> "shelf_${shelfIdx}_trk_${t.id}_$tIdx" }
                                        ) { _, trk ->
                                            SquareAlbumCard(
                                                track = trk,
                                                size = AppleRuler.AlbumCardSize,
                                                isCurrent = trk.id == currentTrack.id,
                                                onClick = { onSelectTrack(trk, true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // =========================================================
                    // NEW (1000147539.png) — Completely distinct from Radio
                    // =========================================================
                    AppleNavTab.New.name -> {
                        item(key = "new_editorial_carousel") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(homePicks.take(6), key = { idx, t -> "new_hero_${t.id}_$idx" }) { index, track ->
                                    NewEditorialFeatureCard(
                                        track = track,
                                        eyebrow = if (index == 0) "UPDATED PLAYLIST" else (track.heroEyebrow ?: "NEW RELEASE"),
                                        onClick = { onOpenAlbum(track.id) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(28.dp))
                        }

                        item(key = "new_top_songs_hdr") {
                            SectionHeader("The Top Songs of 2026", showChevron = true)
                        }
                        item(key = "new_top_songs_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(tracks.take(6), key = { "new_top_${it.id}" }) { track ->
                                    SquareAlbumCard(
                                        track = track,
                                        size = 164.dp,
                                        isCurrent = track.id == currentTrack.id,
                                        onClick = { onOpenAlbum(track.id) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                        }

                        item(key = "new_best_songs_hdr") {
                            SectionHeader("Best New Songs", showChevron = true)
                        }
                        itemsIndexed(tracks, key = { idx, t -> "new_best_${t.id}_$idx" }) { _, track ->
                            CompactTrackRow(
                                track = track,
                                isCurrent = track.id == currentTrack.id,
                                isPlaying = isPlaying,
                                animateEqualizer = animateEqualizer,
                                reduceMotion = reduceMotion,
                                onClick = { onSelectTrack(track, true) },
                                onMore = {
                                    if (onPlayNextInQueue != null) onPlayNextInQueue(track) else onOpenAlbum(track.id)
                                }
                            )
                            CupertinoHorizontalDivider(
                                color = ApplePalette.HairlineDark,
                                thickness = AppleRuler.HairlineWidth,
                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                            )
                        }
                    }

                    // =========================================================
                    // RADIO (1000147538.png) — 3x2 Station Grid + On Air Now
                    // =========================================================
                    AppleNavTab.Radio.name -> {
                        item(key = "radio_station_grid") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppleRuler.BrowseGutter),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppleRadioStations.chunked(radioCols).forEach { rowStations ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowStations.forEachIndexed { colIdx, station ->
                                            val fallbackTrack = tracks.getOrNull(colIdx % tracks.size.coerceAtLeast(1))
                                                ?: currentTrack
                                            RadioStationGridTile(
                                                station = station,
                                                onClick = {
                                                    val moodQuery = when (station.id) {
                                                        "one" -> "Top Hits"
                                                        "hits" -> "Pop Hits"
                                                        "country" -> "Country"
                                                        "musica_uno" -> "Latin Pop"
                                                        "club" -> "Dance Club"
                                                        "chill" -> "Chill"
                                                        else -> station.wordmark
                                                    }
                                                    if (onStartMoodStation != null) {
                                                        onStartMoodStation(moodQuery)
                                                    } else {
                                                        onSelectTrack(fallbackTrack, true)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                        }

                        item(key = "radio_on_air_hdr") {
                            SectionHeader("On Air Now", showChevron = false)
                        }
                        item(key = "radio_on_air_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(AppleRadioStations.take(4), key = { _, s -> "onair_${s.id}" }) { idx, station ->
                                    val stationTrack = tracks.getOrNull(idx % tracks.size.coerceAtLeast(1))
                                        ?: currentTrack
                                    RadioOnAirCard(
                                        station = station,
                                        onClick = {
                                            val moodQuery = when (station.id) {
                                                "one" -> "Top Hits"
                                                "hits" -> "Pop Hits"
                                                "country" -> "Country"
                                                "musica_uno" -> "Latin Pop"
                                                else -> station.wordmark
                                            }
                                            if (onStartMoodStation != null) {
                                                onStartMoodStation(moodQuery)
                                            } else {
                                                onSelectTrack(stationTrack, true)
                                            }
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(26.dp))
                        }

                        item(key = "radio_episodes_hdr") {
                            SectionHeader("Latest Radio Episodes", showChevron = true)
                        }
                        item(key = "radio_episodes_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(tracks, key = { "radio_ep_${it.id}" }) { track ->
                                    SquareAlbumCard(
                                        track = track,
                                        size = AppleRuler.AlbumCardSize,
                                        isCurrent = track.id == currentTrack.id,
                                        onClick = {
                                            if (onStartSongRadio != null) onStartSongRadio(track) else onSelectTrack(track, true)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // =========================================================
                    // LIBRARY (1000147537.png) — 5 Category Rows + Recently Added
                    // =========================================================
                    AppleNavTab.Library.name -> {
                        if (activeLibraryCategory != null) {
                            item(key = "lib_cat_back") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeLibraryCategory = null }
                                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = AppleVectorIcons.ArrowBack,
                                        contentDescription = "Back to Library",
                                        tint = ApplePalette.BrandRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = AppleLibraryCategories.firstOrNull { it.id == activeLibraryCategory }?.label ?: "Library",
                                        color = ApplePalette.VibrancyPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (activeLibraryCategory == "songs" && onShuffleAllLibrary != null) {
                                        Text(
                                            text = "Shuffle",
                                            color = ApplePalette.BrandRed,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clickable { onShuffleAllLibrary() }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                CupertinoHorizontalDivider(
                                    color = ApplePalette.HairlineDark,
                                    thickness = AppleRuler.HairlineWidth,
                                    modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                                )
                            }
                            when (activeLibraryCategory) {
                                "playlists" -> {
                                    if (libraryPlaylists.isEmpty()) {
                                        item(key = "lib_pl_empty") {
                                            Text(
                                                text = "No playlists synced yet. Connect Apple Music or pin a playlist to see it here.",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 14.sp,
                                                modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 24.dp)
                                            )
                                        }
                                    } else {
                                        itemsIndexed(libraryPlaylists, key = { idx, pl -> "lib_pl_${pl.browseId}_$idx" }) { _, pl ->
                                            CollectionListRow(
                                                collection = pl,
                                                isCircular = false,
                                                onClick = { onOpenCollection(pl) }
                                            )
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    }
                                }
                                "artists" -> {
                                    val libArtists = effectiveLibraryTracks.distinctBy { it.primaryArtist.trim().lowercase() }
                                    itemsIndexed(libArtists, key = { idx, a -> "lib_art_${a.id}_$idx" }) { _, artistTrack ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenArtist(artistTrack.primaryArtist) }
                                                .padding(horizontal = AppleRuler.BrowseGutter, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            EditorialArtwork(
                                                track = artistTrack,
                                                cornerRadius = 26.dp,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = artistTrack.primaryArtist,
                                                color = ApplePalette.VibrancyPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        CupertinoHorizontalDivider(
                                            color = ApplePalette.HairlineDark,
                                            thickness = AppleRuler.HairlineWidth,
                                            modifier = Modifier.padding(start = 80.dp, end = AppleRuler.BrowseGutter)
                                        )
                                    }
                                }
                                "albums" -> {
                                    if (libraryAlbums.isNotEmpty()) {
                                        itemsIndexed(libraryAlbums, key = { idx, al -> "lib_al_${al.browseId}_$idx" }) { _, album ->
                                            CollectionListRow(
                                                collection = album,
                                                isCircular = false,
                                                onClick = { onOpenCollection(album) }
                                            )
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    } else {
                                        itemsIndexed(uniqueAlbums, key = { idx, al -> "lib_ual_${al.id}_$idx" }) { _, albumTrack ->
                                            CompactTrackRow(
                                                track = albumTrack,
                                                isCurrent = albumTrack.id == currentTrack.id,
                                                isPlaying = isPlaying,
                                                animateEqualizer = animateEqualizer,
                                                reduceMotion = reduceMotion,
                                                onClick = { onOpenAlbum(albumTrack.id) },
                                                onMore = { onOpenAlbum(albumTrack.id) }
                                            )
                                        }
                                    }
                                }
                                "songs" -> {
                                    itemsIndexed(effectiveLibraryTracks, key = { idx, trk -> "lib_song_${trk.id}_$idx" }) { _, track ->
                                        CompactTrackRow(
                                            track = track,
                                            isCurrent = track.id == currentTrack.id,
                                            isPlaying = isPlaying,
                                            animateEqualizer = animateEqualizer,
                                            reduceMotion = reduceMotion,
                                            onClick = { onSelectTrack(track, true) },
                                            onMore = {
                                                if (onPlayNextInQueue != null) onPlayNextInQueue(track) else onOpenAlbum(track.id)
                                            }
                                        )
                                        CupertinoHorizontalDivider(
                                            color = ApplePalette.HairlineDark,
                                            thickness = AppleRuler.HairlineWidth,
                                            modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                        )
                                    }
                                }
                                else -> {
                                    val videoTracks = effectiveLibraryTracks.filter { !it.motionPosterUrl.isNullOrBlank() }
                                    if (videoTracks.isEmpty()) {
                                        item(key = "lib_tv_empty") {
                                            Text(
                                                text = "No TV, movies, or music videos in your library yet.",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 14.sp,
                                                modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 24.dp)
                                            )
                                        }
                                    } else {
                                        itemsIndexed(videoTracks, key = { idx, trk -> "lib_vid_${trk.id}_$idx" }) { _, track ->
                                            CompactTrackRow(
                                                track = track,
                                                isCurrent = track.id == currentTrack.id,
                                                isPlaying = isPlaying,
                                                animateEqualizer = animateEqualizer,
                                                reduceMotion = reduceMotion,
                                                onClick = { onSelectTrack(track, true) },
                                                onMore = {
                                            if (onPlayNextInQueue != null) onPlayNextInQueue(track) else onOpenAlbum(track.id)
                                        }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                        itemsIndexed(AppleLibraryCategories, key = { _, cat -> "lib_cat_${cat.id}" }) { _, category ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AppleRuler.LibraryCategoryRowHeight)
                                    .clickable {
                                        onLibraryCategoryClick(category.id)
                                        activeLibraryCategory = category.id
                                    }
                                    .padding(horizontal = AppleRuler.BrowseGutter),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(
                                    text = category.label,
                                    color = ApplePalette.VibrancyPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            CupertinoHorizontalDivider(
                                color = ApplePalette.HairlineDark,
                                thickness = AppleRuler.HairlineWidth,
                                modifier = Modifier.padding(start = 58.dp, end = AppleRuler.BrowseGutter)
                            )
                        }

                        item(key = "lib_recent_hdr") {
                            Spacer(Modifier.height(22.dp))
                            SectionHeader("Recently Added", showChevron = false)
                        }

                        val rows = uniqueAlbums.chunked(libraryCols)
                        itemsIndexed(rows, key = { idx, _ -> "lib_grid_row_$idx" }) { _, pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                pair.forEach { albumTrack ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onOpenAlbum(albumTrack.id) }
                                    ) {
                                        EditorialArtwork(
                                            track = albumTrack,
                                            cornerRadius = 10.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                        )
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = albumTrack.displayAlbum,
                                            color = ApplePalette.VibrancyPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = albumTrack.primaryArtist,
                                            color = ApplePalette.VibrancySecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                repeat(libraryCols - pair.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        }
                    }

                    // =========================================================
                    // SEARCH (1000147541.png Landing & 1000147540.png Active)
                    // =========================================================
                    "search" -> {
                        if (!isSearchFocusedActive) {
                            // Landing: Non-editable rounded pill trigger + adaptive colorful category grid
                            item(key = "search_landing_bar") {
                                SearchPillInput(
                                    query = activeQuery,
                                    onQueryChange = updateQuery,
                                    isActiveMode = false,
                                    onBack = onDismissSearch,
                                    onClear = { updateQuery("") },
                                    onDone = {
                                        if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                        focusManager.clearFocus()
                                    },
                                    onActivate = {
                                        isSearchInputFocused = true
                                        isSearchSubmitted = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppleRuler.BrowseGutter)
                                )
                                Spacer(Modifier.height(20.dp))
                            }

                            val categoryRows = AppleSearchCategories.chunked(searchCategoryCols)
                            itemsIndexed(categoryRows, key = { idx, _ -> "search_cat_row_$idx" }) { _, rowTiles ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowTiles.forEach { tile ->
                                        SearchCategoryCard(
                                            tile = tile,
                                            onClick = {
                                                focusManager.clearFocus()
                                                isSearchInputFocused = false
                                                onSearchCategoryClick(tile.label)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(searchCategoryCols - rowTiles.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else if (isSearchRecentMode) {
                            item(key = "recent_search_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = AppleRuler.BrowseGutter, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Recently Searched", color = ApplePalette.VibrancyPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                                    if (recentSearches.isNotEmpty()) {
                                        Box(modifier = Modifier.height(44.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClearRecentSearches).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                            Text(text = "Clear", color = ApplePalette.BrandRed, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                            if (recentSearches.isEmpty()) {
                                item(key = "recent_search_empty") {
                                    Text(text = "Search for artists, songs, albums, or playlists.", color = ApplePalette.VibrancySecondary, fontSize = 15.sp, modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 16.dp))
                                }
                            } else {
                                itemsIndexed(recentSearches, key = { idx, q -> "recent_q_${idx}_$q" }) { _, recentQuery ->
                                    SearchAutocompleteRow(
                                        query = "",
                                        suggestion = recentQuery,
                                        onClick = {
                                            updateQuery(recentQuery)
                                            isSearchSubmitted = true
                                            isSearchInputFocused = false
                                            submittedFilterIndex = 0
                                            onAddRecentSearch(recentQuery)
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        }
                                    )
                                    CupertinoHorizontalDivider(color = ApplePalette.HairlineDark, thickness = AppleRuler.HairlineWidth, modifier = Modifier.padding(start = 54.dp, end = AppleRuler.BrowseGutter))
                                }
                            }
                        } else {
                            // Active Search Results: Autocomplete suggestions + Mixed Artist / Song / Album rows
                            if (isSearching) {
                                item(key = "search_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CupertinoActivityIndicator()
                                    }
                                }
                            }

                            if (!isSearchSubmitted) {
                                // While-typing hierarchy (Apple Music parity):
                                // 1. Top 3 query completions
                                itemsIndexed(autocompleteSuggestions, key = { idx, s -> "auto_${idx}_$s" }) { _, suggestion ->
                                    SearchAutocompleteRow(
                                        query = activeQuery,
                                        suggestion = suggestion,
                                        onClick = {
                                            updateQuery(suggestion)
                                            isSearchSubmitted = true
                                            isSearchInputFocused = false
                                            submittedFilterIndex = 0
                                            onAddRecentSearch(suggestion)
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        }
                                    )
                                    CupertinoHorizontalDivider(
                                        color = ApplePalette.HairlineDark,
                                        thickness = AppleRuler.HairlineWidth,
                                        modifier = Modifier.padding(start = 54.dp, end = AppleRuler.BrowseGutter)
                                    )
                                }

                                // 2. Single Top Result (highest-ranked song match first)
                                val topSong = rankedSearchSongs.firstOrNull()
                                if (topSong != null) {
                                    item(key = "typing_top_result_song_${topSong.id}") {
                                        SearchSongResultRow(
                                            track = topSong,
                                            isCurrent = topSong.id == currentTrack.id,
                                            isPlaying = isPlaying,
                                            animateEqualizer = animateEqualizer,
                                            reduceMotion = reduceMotion,
                                            onClick = {
                                                if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                onSelectTrack(topSong, true)
                                            },
                                            onMore = { onOpenAlbum(topSong.id) }
                                        )
                                        CupertinoHorizontalDivider(
                                            color = ApplePalette.HairlineDark,
                                            thickness = AppleRuler.HairlineWidth,
                                            modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                        )
                                    }
                                }

                                // 3. Up to 2 token-matched Artists + up to 4 additional direct song matches
                                if (searchScopeIndex == 0 && filteredSearchArtists.isNotEmpty()) {
                                    itemsIndexed(filteredSearchArtists.take(2), key = { idx, a -> "typing_artist_${a.browseId}_$idx" }) { _, artistCol ->
                                        CollectionListRow(
                                            collection = artistCol.copy(subtitle = "Artist"),
                                            isCircular = true,
                                            onClick = {
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                onOpenCollection(artistCol.copy(type = "ARTIST"))
                                            }
                                        )
                                        CupertinoHorizontalDivider(
                                            color = ApplePalette.HairlineDark,
                                            thickness = AppleRuler.HairlineWidth,
                                            modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                        )
                                    }
                                }

                                val moreTypingSongs = rankedSearchSongs.drop(1).take(4)
                                itemsIndexed(moreTypingSongs, key = { idx, t -> "typing_song_${t.id}_$idx" }) { _, track ->
                                    SearchSongResultRow(
                                        track = track,
                                        isCurrent = track.id == currentTrack.id,
                                        isPlaying = isPlaying,
                                        animateEqualizer = animateEqualizer,
                                        reduceMotion = reduceMotion,
                                        onClick = {
                                            if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onSelectTrack(track, true)
                                        },
                                        onMore = { onOpenAlbum(track.id) }
                                    )
                                    CupertinoHorizontalDivider(
                                        color = ApplePalette.HairlineDark,
                                        thickness = AppleRuler.HairlineWidth,
                                        modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                    )
                                }

                                // 4. Show All Results row
                                val hasCatalogMatches = searchScopeIndex == 0 && (filteredSearchArtists.isNotEmpty() || filteredSearchAlbums.isNotEmpty())
                                if (rankedSearchSongs.isNotEmpty() || hasCatalogMatches) {
                                    item(key = "show_all_results_btn") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(role = Role.Button) {
                                                    isSearchSubmitted = true
                                                    isSearchInputFocused = false
                                                    submittedFilterIndex = 0
                                                    if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                }
                                                .padding(horizontal = AppleRuler.BrowseGutter, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Show All Results",
                                                color = ApplePalette.BrandRed,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                } else if (!isSearching) {
                                    item(key = "search_empty_typing") {
                                        Text(
                                            text = "No matches for \"$activeQuery\"",
                                            color = ApplePalette.VibrancySecondary,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 32.dp, vertical = 40.dp)
                                        )
                                    }
                                }
                            } else {
                                // Post-submit hierarchy: [Top Results | Artists | Albums | Songs] filter pill bar
                                item(key = "search_submitted_filters") {
                                    val filterLabels = listOf("Top Results", "Artists", "Albums", "Songs")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        itemsIndexed(filterLabels) { idx, label ->
                                            val selected = submittedFilterIndex == idx
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (selected) ApplePalette.BrandRed else ApplePalette.DarkSurface)
                                                    .clickable(role = Role.Tab) { submittedFilterIndex = idx }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    color = if (selected) Color.White else ApplePalette.VibrancyPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }

                                val showArtists = submittedFilterIndex == 0 || submittedFilterIndex == 1
                                val showAlbums = submittedFilterIndex == 0 || submittedFilterIndex == 2
                                val showSongs = submittedFilterIndex == 0 || submittedFilterIndex == 3

                                if (submittedFilterIndex == 0) {
                                    val topSong = rankedSearchSongs.firstOrNull()
                                    if (topSong != null) {
                                        item(key = "sub_top_song_${topSong.id}") {
                                            SearchSongResultRow(
                                                track = topSong,
                                                isCurrent = topSong.id == currentTrack.id,
                                                isPlaying = isPlaying,
                                                animateEqualizer = animateEqualizer,
                                                reduceMotion = reduceMotion,
                                                onClick = {
                                                    if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                                    focusManager.clearFocus()
                                                    onSelectTrack(topSong, true)
                                                },
                                                onMore = { onOpenAlbum(topSong.id) }
                                            )
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    }
                                }

                                if (showArtists) {
                                    val artistList = if (searchScopeIndex == 0) {
                                        if (submittedFilterIndex == 0) filteredSearchArtists.take(3) else filteredSearchArtists
                                    } else emptyList()
                                    if (artistList.isNotEmpty()) {
                                        itemsIndexed(artistList, key = { idx, a -> "be_search_artist_${a.browseId}_$idx" }) { _, artistCol ->
                                            CollectionListRow(
                                                collection = artistCol.copy(subtitle = "Artist"),
                                                isCircular = true,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    onOpenCollection(artistCol.copy(type = "ARTIST"))
                                                }
                                            )
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    } else if (matchingArtists.isNotEmpty()) {
                                        items(matchingArtists, key = { "search_artist_${it.id}" }) { artistTrack ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        focusManager.clearFocus()
                                                        onOpenArtist(artistTrack.primaryArtist)
                                                    }
                                                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                EditorialArtwork(
                                                    track = artistTrack,
                                                    cornerRadius = 26.dp,
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(CircleShape)
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = artistTrack.primaryArtist,
                                                        color = ApplePalette.VibrancyPrimary,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = "Artist",
                                                        color = ApplePalette.VibrancySecondary,
                                                        fontSize = 14.sp,
                                                    )
                                                }
                                            }
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    }
                                }

                                if (showAlbums && searchScopeIndex == 0) {
                                    val collections = if (submittedFilterIndex == 0) {
                                        filteredSearchAlbums.take(3) + filteredSearchPlaylists.take(2)
                                    } else {
                                        filteredSearchAlbums + filteredSearchPlaylists
                                    }
                                    itemsIndexed(collections, key = { idx, c -> "be_search_col_${c.browseId}_$idx" }) { _, col ->
                                        CollectionListRow(
                                            collection = col,
                                            isCircular = false,
                                            onClick = {
                                                focusManager.clearFocus()
                                                onOpenCollection(col)
                                            }
                                        )
                                        CupertinoHorizontalDivider(
                                            color = ApplePalette.HairlineDark,
                                            thickness = AppleRuler.HairlineWidth,
                                            modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                        )
                                    }
                                }

                                if (showSongs) {
                                    val songsToShow = if (submittedFilterIndex == 0) rankedSearchSongs.drop(1) else rankedSearchSongs
                                    if (rankedSearchSongs.isEmpty() && !isSearching && submittedFilterIndex == 3) {
                                        item(key = "search_empty_songs") {
                                            Text(
                                                text = "No songs matching \"$activeQuery\"",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 15.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 32.dp, vertical = 40.dp)
                                            )
                                        }
                                    } else {
                                        itemsIndexed(
                                            songsToShow,
                                            key = { idx, t -> "search_song_${t.id}_$idx" }
                                        ) { _, track ->
                                            SearchSongResultRow(
                                                track = track,
                                                isCurrent = track.id == currentTrack.id,
                                                isPlaying = isPlaying,
                                                animateEqualizer = animateEqualizer,
                                                reduceMotion = reduceMotion,
                                                onClick = {
                                                    if (activeQuery.isNotBlank()) onAddRecentSearch(activeQuery)
                                                    focusManager.clearFocus()
                                                    onSelectTrack(track, true)
                                                },
                                                onMore = { onOpenAlbum(track.id) }
                                            )
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(start = 84.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Chrome: Active Search Header vs Standard Collapsing Browse Header
            if (isSearchFocusedActive) {
                LaunchedEffect(isSearchInputFocused) {
                    if (isSearchInputFocused) {
                        withFrameNanos { }
                        runCatching { activeSearchFocusRequester.requestFocus() }
                        keyboardController?.show()
                    }
                }
                ActiveSearchTopHeader(
                    query = activeQuery,
                    onQueryChange = { q ->
                        updateQuery(q)
                        if (isSearchSubmitted) isSearchSubmitted = false
                    },
                    selectedScope = searchScopeIndex,
                    onSelectScope = { searchScopeIndex = it },
                    showScopeTabs = isSearchResultsMode,
                    focusRequester = activeSearchFocusRequester,
                    onBack = {
                        updateQuery("")
                        isSearchInputFocused = false
                        isSearchSubmitted = false
                        submittedFilterIndex = 0
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        if (!isSearchRecentMode) onDismissSearch()
                    },
                    onClear = {
                        updateQuery("")
                        isSearchInputFocused = true
                        isSearchSubmitted = false
                        submittedFilterIndex = 0
                        runCatching { activeSearchFocusRequester.requestFocus() }
                        keyboardController?.show()
                    },
                    onDone = {
                        if (activeQuery.isNotBlank()) {
                            onAddRecentSearch(activeQuery)
                            isSearchSubmitted = true
                            submittedFilterIndex = 0
                        }
                        isSearchInputFocused = false
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            } else {
                BrowseTopBar(
                    title = headerTitle,
                    isLibraryTab = activeKey == AppleNavTab.Library.name,
                    collapseFractionProvider = { collapseFraction },
                    hazeState = hazeState,
                    reduceMotion = reduceMotion,
                    compactHeight = isCompactHeight,
                    onCreatePlaylist = onCreatePlaylist,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
}

// =============================================================================
// Private Top Chrome & Headers
// =============================================================================

@Composable
private fun BrowseTopBar(
    title: String,
    isLibraryTab: Boolean,
    collapseFractionProvider: () -> Float,
    hazeState: dev.chrisbanes.haze.HazeState,
    reduceMotion: Boolean,
    compactHeight: Boolean = false,
    onCreatePlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barHazeStyle = remember {
        HazeStyle(
            backgroundColor = ApplePalette.DarkBackground.copy(alpha = 0.85f),
            tint = HazeTint(ApplePalette.DarkBackground.copy(alpha = 0.65f)),
            blurRadius = 22.dp,
            noiseFactor = 0.02f,
        )
    }
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = collapseFractionProvider() }
                .then(
                    if (!reduceMotion) {
                        Modifier.hazeEffect(state = hazeState, style = barHazeStyle)
                    } else {
                        Modifier.background(ApplePalette.TopNavScrim)
                    }
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(start = AppleRuler.BrowseGutter, end = 12.dp, top = if (compactHeight) 4.dp else 10.dp, bottom = if (compactHeight) 4.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = if (compactHeight) 26.sp else 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.7).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        val f = collapseFractionProvider()
                        val s = 1f - 0.14f * f
                        scaleX = s
                        scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
            )

            if (isLibraryTab) {
                TopHeaderCircleIconButton(
                    icon = AppleVectorIcons.PlaylistAdd,
                    contentDescription = "New Playlist",
                    onClick = onCreatePlaylist,
                )
            }
            TopHeaderCircleIconButton(
                icon = AppleVectorIcons.MoreVert,
                contentDescription = "Settings and more",
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun TopHeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(AppleRuler.TopBarTouchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(AppleRuler.TopBarCircleSize)
                .clip(CircleShape)
                .background(ApplePalette.SolidPillDark)
                .border(0.75.dp, ApplePalette.SolidPillBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = CupertinoIcons.Outlined.ChevronForward,
                contentDescription = null,
                tint = ApplePalette.VibrancySecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// =============================================================================
// Home & New Editorial Cards
// =============================================================================

@Composable
private fun HomeEditorialPickCard(
    track: AppleTrack,
    eyebrow: String,
    isStationStyle: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(AppleRuler.HomeHeroCardWidth)
            .height(AppleRuler.HomeHeroCardHeight)
            .clip(RoundedCornerShape(AppleRuler.HomeHeroRadius))
            .clickable(onClick = onClick)
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = AppleRuler.HomeHeroRadius,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val scrim = Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.55f to Color.Transparent,
                        0.80f to Color.Black.copy(alpha = 0.50f),
                        1.00f to Color.Black.copy(alpha = 0.86f),
                    )
                    onDrawBehind { drawRect(brush = scrim) }
                }
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp)
        ) {
            Text(
                text = eyebrow,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (isStationStyle) "${track.primaryArtist}'s Station" else track.displayAlbum,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!isStationStyle) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = track.primaryArtist,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NewEditorialFeatureCard(
    track: AppleTrack,
    eyebrow: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(AppleRuler.NewHeroCardWidth)
            .clickable(onClick = onClick)
    ) {
        // Above-card metadata matching Apple Music New tab (1000147539.png)
        Text(
            text = eyebrow,
            color = ApplePalette.VibrancySecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = track.displayAlbum,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = track.primaryArtist,
            color = ApplePalette.VibrancySecondary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppleRuler.NewHeroCardHeight)
                .clip(RoundedCornerShape(AppleRuler.HomeHeroRadius))
        ) {
            EditorialArtwork(
                track = track,
                cornerRadius = AppleRuler.HomeHeroRadius,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val scrim = Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.78f),
                        )
                        onDrawBehind { drawRect(brush = scrim) }
                    }
            )
            val caption = track.editorialNote.ifBlank { "${track.title} — ${track.primaryArtist}" }
            Text(
                text = caption,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }
}

// =============================================================================
// Radio Station Tiles & On Air Now Card (1000147538.png)
// =============================================================================

@Composable
private fun RadioStationGridTile(
    station: RadioStationTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1.02f)
            .clip(RoundedCornerShape(12.dp))
            .background(ApplePalette.RadioCardWhite)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        Text(
            text = station.wordmark,
            color = station.accentColor,
            fontSize = when {
                station.wordmark == "1" -> 42.sp
                station.wordmark.contains('\n') -> 16.sp
                station.wordmark.length > 5 -> 16.sp
                else -> 24.sp
            },
            fontWeight = FontWeight.Black,
            fontStyle = if (station.isItalic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = (-0.8).sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 14.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = ApplePalette.RadioWordmarkDark, fontWeight = FontWeight.SemiBold)) {
                    append("music ")
                }
                withStyle(SpanStyle(color = station.accentColor, fontWeight = FontWeight.Bold)) {
                    append("radio")
                }
            },
            fontSize = 10.sp,
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun RadioOnAirCard(
    station: RadioStationTile,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(AppleRuler.NewHeroCardWidth)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        // Upper white branded panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(204.dp)
                .background(ApplePalette.RadioCardWhite),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = station.wordmark.replace("\n", " "),
                    color = station.accentColor,
                    fontSize = if (station.wordmark == "1") 84.sp else 44.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = if (station.isItalic) FontStyle.Italic else FontStyle.Normal,
                    letterSpacing = (-1.4).sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = ApplePalette.RadioWordmarkDark, fontWeight = FontWeight.SemiBold)) {
                            append("music ")
                        }
                        withStyle(SpanStyle(color = station.accentColor, fontWeight = FontWeight.Bold)) {
                            append("radio")
                        }
                    },
                    fontSize = 18.sp,
                )
            }
        }
        // Bottom tinted show info band
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(station.bandTint)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = "${station.subLabel} • ${station.scheduleText}",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = station.subLabel,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = station.description,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// =============================================================================
// Search Components (1000147541.png & 1000147540.png)
// =============================================================================

@Composable
private fun SearchPillInput(
    query: String,
    onQueryChange: (String) -> Unit,
    isActiveMode: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    onActivate: () -> Unit = {},
    onFocusChanged: (Boolean) -> Unit = {},
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(if (isActiveMode) AppleRuler.SearchActivePillHeight else AppleRuler.SearchPillHeight)
            .clip(CircleShape)
            .background(ApplePalette.DarkSurface)
            .then(
                if (!isActiveMode) {
                    Modifier.clickable(role = Role.Button, onClick = onActivate)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = if (isActiveMode) 6.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActiveMode) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppleVectorIcons.ArrowBack,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Icon(
                imageVector = AppleVectorIcons.SearchTab,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (!isActiveMode) {
                // Non-editable landing trigger: avoids mounting a disposable BasicTextField
                // whose unmount teardown races Gboard when ActiveSearchTopHeader requests focus.
                Text(
                    text = query.ifEmpty { "Artists, Songs, Lyrics and more" },
                    color = if (query.isEmpty()) ApplePalette.VibrancySecondary else Color.White,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                if (query.isEmpty()) {
                    Text(
                        text = "Artists, Songs, Lyrics and more",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    cursorBrush = SolidColor(ApplePalette.BrandRed),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onDone() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                )
            }
        }

        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClear)
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppleVectorIcons.CloseX,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ActiveSearchTopHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedScope: Int,
    onSelectScope: (Int) -> Unit,
    showScopeTabs: Boolean = true,
    focusRequester: FocusRequester? = null,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ApplePalette.DarkBackground)
            .statusBarsPadding()
            .displayCutoutPadding()
    ) {
        SearchPillInput(
            query = query,
            onQueryChange = onQueryChange,
            isActiveMode = true,
            focusRequester = focusRequester,
            onBack = onBack,
            onClear = onClear,
            onDone = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (showScopeTabs) {
            Row(modifier = Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Catalog", "Your Library").forEachIndexed { idx, label ->
                    val isSelected = selectedScope == idx
                    Box(modifier = Modifier.weight(1f).fillMaxSize().clickable { onSelectScope(idx) }, contentAlignment = Alignment.Center) {
                        Text(text = label, color = if (isSelected) ApplePalette.BrandRed else ApplePalette.VibrancySecondary, fontSize = 15.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium)
                        if (isSelected) {
                            Box(modifier = Modifier.align(Alignment.BottomCenter).width(84.dp).height(3.dp).clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)).background(ApplePalette.BrandRed))
                        }
                    }
                }
            }
        }
        CupertinoHorizontalDivider(
            color = ApplePalette.HairlineDark,
            thickness = AppleRuler.HairlineWidth,
        )
    }
}

@Composable
private fun SearchCategoryCard(
    tile: SearchCategoryTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1.7f)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(tile.startColor, tile.endColor),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val scrim = Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1.00f to Color.Black.copy(alpha = 0.42f),
                    )
                    onDrawBehind { drawRect(brush = scrim) }
                }
        )
        Text(
            text = tile.label,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun SearchAutocompleteRow(
    query: String,
    suggestion: String,
    onClick: () -> Unit,
) {
    val styled = remember(query, suggestion) {
        val idx = suggestion.indexOf(query.trim(), ignoreCase = true)
        buildAnnotatedString {
            if (idx >= 0 && query.isNotBlank()) {
                val end = (idx + query.trim().length).coerceAtMost(suggestion.length)
                withStyle(SpanStyle(color = ApplePalette.VibrancySecondary)) {
                    append(suggestion.substring(0, idx))
                }
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                    append(suggestion.substring(idx, end))
                }
                withStyle(SpanStyle(color = ApplePalette.VibrancySecondary)) {
                    append(suggestion.substring(end))
                }
            } else {
                withStyle(SpanStyle(color = Color.White)) {
                    append(suggestion)
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = AppleRuler.BrowseGutter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = AppleVectorIcons.SearchTab,
            contentDescription = null,
            tint = ApplePalette.VibrancySecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = styled,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchSongResultRow(
    track: AppleTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    animateEqualizer: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = AppleRuler.BrowseGutter, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 8.dp,
            modifier = Modifier.size(AppleRuler.TrackRowArtSize)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Song • ${track.primaryArtist}",
                color = ApplePalette.VibrancySecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                AppleNowPlayingEqualizer(
                    isPlaying = isPlaying,
                    animate = animateEqualizer,
                    reduceMotion = reduceMotion,
                    color = ApplePalette.BrandRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMore)
                    .semantics { contentDescription = "More options for ${track.title}" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppleVectorIcons.MoreVert,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// =============================================================================
// Shared Browse Cards & Compact Track Row
// =============================================================================

@Composable
private fun SquareAlbumCard(
    track: AppleTrack,
    size: Dp,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(size)
            .clickable(onClick = onClick)
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 10.dp,
            modifier = Modifier.size(size)
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = track.title,
            color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = track.primaryArtist,
            color = ApplePalette.VibrancySecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistAvatarCard(
    track: AppleTrack,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(AppleRuler.ArtistAvatarColumnWidth)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = AppleRuler.ArtistAvatarSize / 2,
            modifier = Modifier
                .size(AppleRuler.ArtistAvatarSize)
                .clip(CircleShape)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.primaryArtist,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactTrackRow(
    track: AppleTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    animateEqualizer: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = AppleRuler.BrowseGutter, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 8.dp,
            modifier = Modifier.size(AppleRuler.TrackRowArtSize)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.trackSubtitle,
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                AppleNowPlayingEqualizer(
                    isPlaying = isPlaying,
                    animate = animateEqualizer,
                    reduceMotion = reduceMotion,
                    color = ApplePalette.BrandRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMore)
                    .semantics { contentDescription = "More options for ${track.title}" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppleVectorIcons.MoreVert,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}


@Composable
private fun CollectionSquareCard(
    collection: AppleCollectionSummary,
    size: Dp,
    onClick: () -> Unit,
) {
    val isArtist = collection.type.equals("ARTIST", ignoreCase = true)
    Column(
        modifier = Modifier
            .width(size)
            .clickable(onClick = onClick)
    ) {
        NetworkArtworkBox(artUrl = collection.artUrl, contentDescription = collection.title, shape = if (isArtist) CircleShape else RoundedCornerShape(10.dp), modifier = Modifier.size(size))
        Spacer(Modifier.height(7.dp))
        Text(
            text = collection.title,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (collection.subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = collection.subtitle,
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CollectionListRow(
    collection: AppleCollectionSummary,
    isCircular: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NetworkArtworkBox(artUrl = collection.artUrl, contentDescription = collection.title, shape = if (isCircular) CircleShape else RoundedCornerShape(8.dp), modifier = Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = collection.title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (collection.subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = collection.subtitle,
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
