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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import com.slapps.cupertino.icons.outlined.MusicNoteList
import com.slapps.cupertino.icons.outlined.Sparkles
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import com.slapps.cupertino.CupertinoActivityIndicator
import com.slapps.cupertino.CupertinoHorizontalDivider
import com.slapps.cupertino.CupertinoSearchTextField
import com.slapps.cupertino.CupertinoSearchTextFieldDefaults
import com.slapps.cupertino.rememberCupertinoSearchTextFieldState
import com.slapps.cupertino.ExperimentalCupertinoApi
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.outlined.ChevronForward
import com.slapps.cupertino.icons.outlined.MagnifyingGlass
import com.slapps.cupertino.theme.CupertinoTheme
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.defaultShimmerTheme
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Browse screens (Home, New, Radio, Library, Search) with:
 * - 180ms smooth crossfade between tabs
 * - 1:1 direct-tracked collapsing top bar header inside graphicsLayer (zero composition churn)
 * - IME padding on Search content so the soft keyboard never obscures results
 * - Remembered search filtering for zero scroll-frame allocation
 * - Accumulated directional scroll signal + isAtTop for bottom chrome morphing
 * - Direct Album Detail & Artist Detail drill-down wiring
 * - Clean real metadata only (no debug/source-branding badge leaks)
 */
@OptIn(ExperimentalCupertinoApi::class)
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
    userInitials: String = "SK",
    modifier: Modifier = Modifier
) {
    val tabKey = if (isSearchActive) "search" else selectedTab.name
    var localSearchQuery by remember { mutableStateOf("") }
    val activeQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
    val updateQuery: (String) -> Unit = { q ->
        if (onSearchQueryChange != null) onSearchQueryChange(q) else localSearchQuery = q
    }

    val uniqueArtists = remember(tracks) {
        tracks.distinctBy { it.primaryArtist.trim().lowercase() }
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
    val hasRemoteSearch = onSearchQueryChange != null
    val displayedSearchResults = remember(hasRemoteSearch, activeQuery, searchResults, localSearchMatches) {
        if (hasRemoteSearch && activeQuery.isNotBlank()) {
            (searchResults + localSearchMatches).distinctBy { it.id }
        } else {
            localSearchMatches
        }
    }

    AnimatedContent(
        targetState = tabKey,
        transitionSpec = {
            fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                fadeOut(animationSpec = tween(durationMillis = 140))
        },
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground),
        label = "browse_tab_crossfade"
    ) { activeKey ->
        val density = LocalDensity.current
        val maxHeaderOffsetPx = with(density) { 72.dp.toPx() }
        var headerOffsetPx by remember(activeKey) { mutableFloatStateOf(0f) }
        val listState = rememberLazyListState()
        val isAtTop by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            }
        }

        val nestedScrollConnection = remember(maxHeaderOffsetPx, isAtTop) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val dy = available.y
                    headerOffsetPx = (headerOffsetPx + dy).coerceIn(-maxHeaderOffsetPx, 0f)
                    onScrollCollapseSignal(-dy, isAtTop)
                    return Offset.Zero
                }
            }
        }

        val activeTab = AppleNavTab.entries.firstOrNull { it.name == activeKey }
        val focusManager = LocalFocusManager.current
        val searchFieldState = rememberCupertinoSearchTextFieldState()
        val headerTitle = if (activeKey == "search") "Search" else (activeTab?.label ?: "Home")
        val hazeState = rememberHazeState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ApplePalette.DarkBackground)
                .nestedScroll(nestedScrollConnection)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .appleVerticalElasticOverscroll(enabled = !reduceMotion)
                    .then(if (activeKey == "search") Modifier.imePadding() else Modifier),
                contentPadding = PaddingValues(
                    top = 112.dp,
                    bottom = bottomContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                if (activeKey == "search") {
                    item(key = "search_input") {
                        CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
                            CupertinoSearchTextField(
                                value = activeQuery,
                                onValueChange = updateQuery,
                                state = searchFieldState,
                                placeholder = {
                                    Text(
                                        "Artists, Songs, Lyrics, and More",
                                        color = ApplePalette.VibrancyTertiary,
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
                                keyboardActions = KeyboardActions(
                                    onSearch = { focusManager.clearFocus(true) }
                                ),
                                paddingValues = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                shape = RoundedCornerShape(12.dp),
                                colors = CupertinoSearchTextFieldDefaults.colors(
                                    focusedTextColor = ApplePalette.VibrancyPrimary,
                                    unfocusedTextColor = ApplePalette.VibrancyPrimary,
                                    focusedContainerColor = ApplePalette.DarkSurface,
                                    unfocusedContainerColor = ApplePalette.DarkSurface,
                                    cursorColor = ApplePalette.BrandRed,
                                    focusedLeadingIconColor = ApplePalette.VibrancySecondary,
                                    unfocusedLeadingIconColor = ApplePalette.VibrancySecondary,
                                    focusedTrailingIconColor = ApplePalette.VibrancySecondary,
                                    unfocusedTrailingIconColor = ApplePalette.VibrancySecondary,
                                    focusedPlaceholderColor = ApplePalette.VibrancyTertiary,
                                    unfocusedPlaceholderColor = ApplePalette.VibrancyTertiary,
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    if (isSearching && activeQuery.isNotBlank()) {
                        item(key = "searching_status") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppleRuler.BrowseGutter),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CupertinoActivityIndicator(
                                    color = ApplePalette.VibrancySecondary,
                                    size = 18.dp
                                )
                                Text(
                                    text = "Searching…",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        if (displayedSearchResults.isEmpty()) {
                            item(key = "search_shimmer_skeletons") {
                                val searchShimmer = rememberShimmer(
                                    shimmerBounds = ShimmerBounds.View,
                                    theme = AppleSearchShimmerTheme,
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shimmer(searchShimmer)
                                        .padding(horizontal = AppleRuler.BrowseGutter),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    repeat(6) { index ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White.copy(alpha = 0.22f))
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(if (index % 2 == 0) 0.68f else 0.56f)
                                                        .height(14.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(Color.White.copy(alpha = 0.24f))
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(if (index % 2 == 0) 0.42f else 0.48f)
                                                        .height(11.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(Color.White.copy(alpha = 0.15f))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeQuery.isBlank() && displayedSearchResults.isNotEmpty()) {
                        item(key = "search_suggested_header") {
                            SectionHeader(title = "Suggested", subtitle = "")
                        }
                    }

                    if (displayedSearchResults.isEmpty() && activeQuery.isNotBlank() && !isSearching) {
                        item(key = "no_search_results") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = CupertinoIcons.Outlined.MagnifyingGlass,
                                    contentDescription = null,
                                    tint = ApplePalette.VibrancyTertiary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "No Results",
                                    color = ApplePalette.VibrancyPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "No matches for \"$activeQuery\". Try a different song, artist, or album.",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else if (displayedSearchResults.isEmpty() && activeQuery.isBlank()) {
                        item(key = "search_empty_catalog") {
                            BrowseEmptyState(
                                title = "Search Music",
                                message = "Type a song, artist, or album to start listening."
                            )
                        }
                    } else {
                        items(displayedSearchResults, key = { "search_${it.id}" }) { track ->
                            CompactTrackRow(
                                track = track,
                                isActive = track.id == currentTrack.id,
                                        isPlaying = isPlaying,
                                        animateEqualizer = animateEqualizer,
                                        reduceMotion = reduceMotion,
                                onClick = { onSelectTrack(track, true) },
                                onOpenAlbum = { onOpenAlbum(track.id) }
                            )
                        }
                    }
                } else if (tracks.isEmpty()) {
                    item(key = "browse_empty_$activeKey") {
                        BrowseEmptyState(
                            title = "Nothing Here Yet",
                            message = "Your music will appear here once tracks are available."
                        )
                    }
                } else {
                    when (activeTab ?: AppleNavTab.Home) {
                        AppleNavTab.Home -> {
                            item(key = "home_top_picks") {
                                SectionHeader(title = "Top Picks for You", subtitle = "")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks, key = { "hero_${it.id}" }) { track ->
                                        FeaturedHeroCard(
                                            track = track,
                                reduceMotion = reduceMotion,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }

                            item(key = "home_recent") {
                                SectionHeader(title = "Recently Played", subtitle = "")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks.reversed(), key = { "recent_${it.id}" }) { track ->
                                        SquareAlbumCard(
                                            track = track,
                                reduceMotion = reduceMotion,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }

                            if (uniqueArtists.isNotEmpty()) {
                                item(key = "home_artists") {
                                    SectionHeader(title = "Featured Artists", subtitle = "")
                                    Spacer(Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        items(uniqueArtists, key = { "artist_${it.id}" }) { track ->
                                            ArtistAvatarCard(
                                                track = track,
                                reduceMotion = reduceMotion,
                                                onClick = { onOpenArtist(track.primaryArtist) }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "home_new_releases") {
                                SectionHeader(title = "New Releases", subtitle = "")
                                Spacer(Modifier.height(10.dp))
                                Column {
                                    tracks.forEachIndexed { idx, track ->
                                        CompactTrackRow(
                                            track = track,
                                            isActive = track.id == currentTrack.id,
                                        isPlaying = isPlaying,
                                        animateEqualizer = animateEqualizer,
                                        reduceMotion = reduceMotion,
                                            onClick = { onSelectTrack(track, true) },
                                            onOpenAlbum = { onOpenAlbum(track.id) }
                                        )
                                        if (idx < tracks.lastIndex) {
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(
                                                    start = AppleRuler.BrowseGutter + AppleRuler.TrackRowArtSize + 12.dp,
                                                    end = AppleRuler.BrowseGutter
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AppleNavTab.New, AppleNavTab.Radio -> {
                            item(key = "tab_featured_$activeKey") {
                                SectionHeader(
                                    title = if (activeTab == AppleNavTab.New) "Featured Releases" else "Live Radio Stations",
                                    subtitle = if (activeTab == AppleNavTab.New) "Latest albums and singles" else "Curated stations and mixes"
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks, key = { "tab_${it.id}" }) { track ->
                                        FeaturedHeroCard(
                                            track = track,
                                reduceMotion = reduceMotion,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }
                            item(key = "tab_essential_$activeKey") {
                                SectionHeader(title = "Essential Tracks", subtitle = "")
                                Spacer(Modifier.height(10.dp))
                                Column {
                                    tracks.forEachIndexed { idx, track ->
                                        CompactTrackRow(
                                            track = track,
                                            isActive = track.id == currentTrack.id,
                                        isPlaying = isPlaying,
                                        animateEqualizer = animateEqualizer,
                                        reduceMotion = reduceMotion,
                                            onClick = { onSelectTrack(track, true) },
                                            onOpenAlbum = { onOpenAlbum(track.id) }
                                        )
                                        if (idx < tracks.lastIndex) {
                                            CupertinoHorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = AppleRuler.HairlineWidth,
                                                modifier = Modifier.padding(
                                                    start = AppleRuler.BrowseGutter + AppleRuler.TrackRowArtSize + 12.dp,
                                                    end = AppleRuler.BrowseGutter
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AppleNavTab.Library -> {
                            item(key = "lib_motion_toggle") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppleRuler.BrowseGutter)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ApplePalette.DarkSurface)
                                        .border(0.75.dp, ApplePalette.SolidPillBorder, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = CupertinoIcons.Outlined.Sparkles,
                                            contentDescription = null,
                                            tint = ApplePalette.BrandRed,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "Background Motion",
                                                color = ApplePalette.VibrancyPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Subtle animated artwork backdrop",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    AppleCupertinoSwitch(
                                        checked = backgroundMotionEnabled,
                                        onCheckedChange = onToggleBackgroundMotion,
                                    )
                                }
                            }

                            if (uniqueArtists.isNotEmpty()) {
                                item(key = "lib_artists") {
                                    val artistCountLabel = if (uniqueArtists.size == 1) "1 Artist" else "${uniqueArtists.size} Artists"
                                    SectionHeader(title = "Artists", subtitle = artistCountLabel)
                                    Spacer(Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        items(uniqueArtists, key = { "lib_artist_${it.id}" }) { track ->
                                            ArtistAvatarCard(
                                                track = track,
                                reduceMotion = reduceMotion,
                                                onClick = { onOpenArtist(track.primaryArtist) }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "lib_recently_added") {
                                val albumCountLabel = if (tracks.size == 1) "1 Album" else "${tracks.size} Albums"
                                SectionHeader(title = "Recently Added", subtitle = albumCountLabel)
                                Spacer(Modifier.height(12.dp))
                                Column(
                                    modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    tracks.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            pair.forEach { track ->
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { onOpenAlbum(track.id) }
                                                ) {
                                                    EditorialArtwork(
                                                        track = track,
                                                        cornerRadius = 10.dp,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(1f)
                                                            .border(
                                                                AppleRuler.HairlineWidth,
                                                                ApplePalette.HairlineDark.copy(alpha = 0.5f),
                                                                RoundedCornerShape(10.dp)
                                                            )
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = track.displayAlbum,
                                                        color = ApplePalette.VibrancyPrimary,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = track.primaryArtist.ifBlank { "Unknown Artist" },
                                                        color = ApplePalette.VibrancySecondary,
                                                        fontSize = 13.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsing Top Bar Header: Pinned hazeEffect backdrop (zero drift) + draw-phase inner Row translationY (F-08)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .hazeEffect(state = hazeState, style = AppleBrowseHeaderHazeStyle) {
                        val hidden = (-headerOffsetPx / maxHeaderOffsetPx).coerceIn(0f, 1f)
                        alpha = 1f - hidden
                        mask = AppleBrowseHeaderMask
                    }
                    .drawWithCache {
                        val scrimBrush = Brush.verticalGradient(
                            0.0f to ApplePalette.DarkBackground.copy(alpha = 0.24f),
                            0.72f to ApplePalette.DarkBackground.copy(alpha = 0.10f),
                            1.0f to Color.Transparent
                        )
                        onDrawBehind {
                            val hidden = (-headerOffsetPx / maxHeaderOffsetPx).coerceIn(0f, 1f)
                            drawRect(brush = scrimBrush, alpha = 1f - hidden)
                        }
                    }
                    .statusBarsPadding()
                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val hidden = (-headerOffsetPx / maxHeaderOffsetPx).coerceIn(0f, 1f)
                            translationY = headerOffsetPx
                            alpha = 1f - hidden
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerTitle,
                        color = ApplePalette.VibrancyPrimary,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ApplePalette.SolidPillElevated)
                            .border(1.dp, ApplePalette.SolidPillBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userInitials.take(2).uppercase(),
                            color = ApplePalette.BrandRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    showChevron: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.BrowseGutter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            Icon(
                imageVector = CupertinoIcons.Outlined.ChevronForward,
                contentDescription = null,
                tint = ApplePalette.VibrancyTertiary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun BrowseEmptyState(
    title: String,
    message: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = CupertinoIcons.Outlined.MusicNoteList,
            contentDescription = null,
            tint = ApplePalette.VibrancyTertiary,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            color = ApplePalette.VibrancySecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FeaturedHeroCard(
    track: AppleTrack,
    onClick: () -> Unit,
    reduceMotion: Boolean,
) {
    val eyebrow = track.heroEyebrow
    Box(
        modifier = Modifier
            .width(AppleRuler.HeroCardWidth)
            .height(AppleRuler.HeroCardHeight)
            .appleSpringPress(
                onClick = onClick,
                pressedScale = 0.96f,
                reduceMotion = reduceMotion,
            )
            .clip(RoundedCornerShape(14.dp))
            .border(0.75.dp, ApplePalette.SolidPillBorder, RoundedCornerShape(14.dp))
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.74f to ApplePalette.BottomScrimMid.copy(alpha = 0.72f),
                        1.0f to ApplePalette.BottomScrimSolid
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow,
                    color = track.warmPillTint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = track.title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 17.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = track.primaryArtist.ifBlank { "Unknown Artist" },
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SquareAlbumCard(
    track: AppleTrack,
    onClick: () -> Unit,
    reduceMotion: Boolean,
) {
    Column(
        modifier = Modifier
            .width(AppleRuler.AlbumCardSize)
            .appleSpringPress(
                onClick = onClick,
                pressedScale = 0.96f,
                reduceMotion = reduceMotion,
            )
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 10.dp,
            modifier = Modifier
                .size(AppleRuler.AlbumCardSize)
                .border(
                    AppleRuler.HairlineWidth,
                    ApplePalette.HairlineDark.copy(alpha = 0.5f),
                    RoundedCornerShape(10.dp)
                )
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.displayAlbum,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = track.primaryArtist.ifBlank { "Unknown Artist" },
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
    reduceMotion: Boolean,
) {
    Column(
        modifier = Modifier
            .width(AppleRuler.ArtistAvatarColumnWidth)
            .appleSpringPress(
                onClick = onClick,
                pressedScale = 0.95f,
                reduceMotion = reduceMotion,
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 48.dp,
            modifier = Modifier
                .size(AppleRuler.ArtistAvatarSize)
                .clip(CircleShape)
                .border(0.75.dp, ApplePalette.SolidPillBorder, CircleShape)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.primaryArtist.ifBlank { "Unknown Artist" },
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
    isActive: Boolean,
    isPlaying: Boolean,
    animateEqualizer: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onOpenAlbum: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 7.dp,
            modifier = Modifier
                .size(AppleRuler.TrackRowArtSize)
                .border(
                    AppleRuler.HairlineWidth,
                    ApplePalette.HairlineDark.copy(alpha = 0.5f),
                    RoundedCornerShape(7.dp)
                )
                .clickable { onOpenAlbum() }
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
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
        Spacer(Modifier.width(10.dp))
        if (isActive) {
            AppleNowPlayingEqualizer(
                isPlaying = isPlaying,
                animate = animateEqualizer,
                reduceMotion = reduceMotion,
                modifier = Modifier.size(18.dp)
            )
        } else if (track.durationSec > 0) {
            Text(
                text = formatTimeSeconds(track.durationSec),
                color = ApplePalette.VibrancyTertiary,
                fontSize = 13.sp,
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

private val AppleBrowseHeaderHazeStyle = HazeStyle(
    backgroundColor = ApplePalette.DarkBackground,
    tint = HazeTint(ApplePalette.DarkBackground.copy(alpha = 0.60f)),
    blurRadius = 20.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(ApplePalette.DarkBackground.copy(alpha = 0.64f)),
)

private val AppleBrowseHeaderMask = Brush.verticalGradient(
    0.0f to Color.Black,
    0.72f to Color.Black.copy(alpha = 0.65f),
    1.0f to Color.Transparent,
)

private val AppleSearchShimmerTheme = defaultShimmerTheme.copy(
    shimmerWidth = 320.dp,
    shaderColors = listOf(
        Color.White.copy(alpha = 0.45f),
        Color.White.copy(alpha = 1.0f),
        Color.White.copy(alpha = 0.45f),
    ),
)
