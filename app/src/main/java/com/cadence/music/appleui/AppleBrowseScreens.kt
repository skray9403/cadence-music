package com.cadence.music.appleui

import android.os.Build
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
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Browse screens (Home, New, Radio, Library, Search) with:
 * - 180ms smooth crossfade between tabs (zero instant jumps)
 * - 1:1 direct-tracked collapsing top bar header (zero spring lag behind scroll)
 * - Accumulated directional scroll signal + isAtTop for reliable bottom chrome morphing
 * - Direct Album Detail & Artist Detail drill-down wiring
 */
@Composable
fun AppleBrowseContent(
    selectedTab: AppleNavTab,
    isSearchActive: Boolean,
    tracks: List<AppleTrack>,
    currentTrack: AppleTrack,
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
    modifier: Modifier = Modifier
) {
    val tabKey = if (isSearchActive) "search" else selectedTab.name
    var localSearchQuery by remember { mutableStateOf("") }
    val activeQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
    val updateQuery: (String) -> Unit = { q ->
        if (onSearchQueryChange != null) onSearchQueryChange(q) else localSearchQuery = q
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
                    val dy = available.y // negative = scrolling down, positive = scrolling up
                    headerOffsetPx = (headerOffsetPx + dy).coerceIn(-maxHeaderOffsetPx, 0f)
                    onScrollCollapseSignal(-dy, isAtTop)
                    return Offset.Zero
                }
            }
        }

        val activeTab = AppleNavTab.entries.firstOrNull { it.name == activeKey }
        val headerTitle = if (activeKey == "search") "Search" else (activeTab?.label ?: "Home")
        // 1:1 direct-tracked header opacity (no spring lag behind scroll)
        val headerHiddenFraction = (-headerOffsetPx / maxHeaderOffsetPx).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ApplePalette.DarkBackground)
                .nestedScroll(nestedScrollConnection)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 112.dp,
                    bottom = bottomContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                if (activeKey == "search") {
                    item {
                        OutlinedTextField(
                            value = activeQuery,
                            onValueChange = updateQuery,
                            placeholder = {
                                Text(
                                    "Artists, Songs, Lyrics, and More",
                                    color = ApplePalette.VibrancyTertiary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = ApplePalette.VibrancySecondary
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ApplePalette.DarkSurface,
                                unfocusedContainerColor = ApplePalette.DarkSurface,
                                focusedBorderColor = ApplePalette.FocusedFieldBorder,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = ApplePalette.VibrancyPrimary,
                                unfocusedTextColor = ApplePalette.VibrancyPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppleRuler.BrowseGutter)
                        )
                    }
                    if (isSearching && activeQuery.isNotBlank()) {
                        item(key = "searching_status") {
                            Text(
                                text = "Searching…",
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                            )
                        }
                    }
                    val localMatches = tracks.filter {
                        activeQuery.isBlank() ||
                            it.title.contains(activeQuery, ignoreCase = true) ||
                            it.artist.contains(activeQuery, ignoreCase = true) ||
                            it.album.contains(activeQuery, ignoreCase = true) ||
                            it.genre.contains(activeQuery, ignoreCase = true)
                    }
                    val displayed = if (onSearchQueryChange != null && activeQuery.isNotBlank()) {
                        (searchResults + localMatches).distinctBy { it.id }
                    } else {
                        localMatches
                    }
                    if (displayed.isEmpty() && activeQuery.isNotBlank() && !isSearching) {
                        item(key = "no_search_results") {
                            Text(
                                text = "No results for \"$activeQuery\"",
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                            )
                        }
                    }
                    items(displayed, key = { "search_${it.id}" }) { track ->
                        CompactTrackRow(
                            track = track,
                            isActive = track.id == currentTrack.id,
                            onClick = { onSelectTrack(track, true) },
                            onOpenAlbum = { onOpenAlbum(track.id) }
                        )
                    }
                } else {
                    when (activeTab ?: AppleNavTab.Home) {
                        AppleNavTab.Home -> {
                            // Top Picks editorial hero carousel -> opens Album Detail
                            item {
                                SectionHeader(title = "Top Picks for You", subtitle = "Spatial Audio & Motion Artwork")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks, key = { "hero_${it.id}" }) { track ->
                                        FeaturedHeroCard(
                                            track = track,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }

                            // Recently Played square carousel -> opens Album Detail
                            item {
                                SectionHeader(title = "Recently Played", subtitle = "Jump right back in")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks.reversed(), key = { "recent_${it.id}" }) { track ->
                                        SquareAlbumCard(
                                            track = track,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }

                            // Featured Artists circular rail -> opens Artist Detail
                            item {
                                SectionHeader(title = "Featured Artists", subtitle = "Tap any artist to explore")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(tracks, key = { "artist_${it.id}" }) { track ->
                                        ArtistAvatarCard(
                                            track = track,
                                            onClick = { onOpenArtist(track.primaryArtist) }
                                        )
                                    }
                                }
                            }

                            // New Releases in Atmos -> tap song to play immediately
                            item {
                                SectionHeader(title = "New Releases in Atmos", subtitle = "Curated by Apple Music Editors")
                                Spacer(Modifier.height(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    tracks.forEachIndexed { idx, track ->
                                        CompactTrackRow(
                                            track = track,
                                            isActive = track.id == currentTrack.id,
                                            onClick = { onSelectTrack(track, true) },
                                            onOpenAlbum = { onOpenAlbum(track.id) }
                                        )
                                        if (idx < tracks.lastIndex) {
                                            HorizontalDivider(
                                                color = ApplePalette.HairlineDark,
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(start = 82.dp, end = AppleRuler.BrowseGutter)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AppleNavTab.New, AppleNavTab.Radio -> {
                            item {
                                SectionHeader(
                                    title = if (activeTab == AppleNavTab.New) "Featured Releases" else "Live Radio Stations",
                                    subtitle = if (activeTab == AppleNavTab.New) "Handpicked in Lossless & Atmos" else "Apple Music 1 · Hits · Chill"
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(tracks, key = { "tab_${it.id}" }) { track ->
                                        FeaturedHeroCard(
                                            track = track,
                                            onClick = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }
                            item {
                                SectionHeader(title = "Essential Tracks", subtitle = "Tap any song to open Now Playing")
                                Spacer(Modifier.height(10.dp))
                                Column {
                                    tracks.forEach { track ->
                                        CompactTrackRow(
                                            track = track,
                                            isActive = track.id == currentTrack.id,
                                            onClick = { onSelectTrack(track, true) },
                                            onOpenAlbum = { onOpenAlbum(track.id) }
                                        )
                                    }
                                }
                            }
                        }

                        AppleNavTab.Library -> {
                            // Appearance / Background Motion toggle card (uses BlurOn, zero AI sparkle)
                            item {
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
                                            imageVector = Icons.Rounded.BlurOn,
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
                                                text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Pre-blurred backdrop drift",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = backgroundMotionEnabled,
                                        onCheckedChange = onToggleBackgroundMotion,
                                        colors = SwitchDefaults.colors(checkedTrackColor = ApplePalette.BrandRed)
                                    )
                                }
                            }

                            // Artists rail in Library
                            item {
                                SectionHeader(title = "Artists", subtitle = "${tracks.size} in Library")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(tracks, key = { "lib_artist_${it.id}" }) { track ->
                                        ArtistAvatarCard(
                                            track = track,
                                            onClick = { onOpenArtist(track.primaryArtist) }
                                        )
                                    }
                                }
                            }

                            // Recently Added 2-column Album grid -> opens Album Detail
                            item {
                                SectionHeader(title = "Recently Added", subtitle = "${tracks.size} Albums · Lossless")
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
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        text = track.album,
                                                        color = ApplePalette.VibrancyPrimary,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = track.primaryArtist,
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

            // Collapsing Top Bar Header: 1:1 direct-tracked translation + opacity
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to ApplePalette.TopNavScrim,
                            0.72f to ApplePalette.BottomScrimMid,
                            1.0f to Color.Transparent
                        )
                    )
                    .statusBarsPadding()
                    .graphicsLayer {
                        translationY = headerOffsetPx
                    }
                    .alpha(1f - headerHiddenFraction)
                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerTitle,
                        color = ApplePalette.VibrancyPrimary,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.7).sp
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ApplePalette.SolidPillElevated)
                            .border(0.75.dp, ApplePalette.SolidPillBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SK",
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
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppleRuler.BrowseGutter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp
            )
            Text(
                text = subtitle,
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = ApplePalette.VibrancyTertiary,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun FeaturedHeroCard(
    track: AppleTrack,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(236.dp)
            .height(292.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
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
                        0.48f to Color.Transparent,
                        0.82f to ApplePalette.BottomScrimMid,
                        1.0f to ApplePalette.BottomScrimSolid
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp)
        ) {
            Text(
                text = if (track.posterRes != null) "MOTION ARTWORK · ${track.badgeLabel.uppercase()}" else track.badgeLabel.uppercase(),
                color = track.warmPillTint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = track.album,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.primaryArtist,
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
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .clickable { onClick() }
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 10.dp,
            modifier = Modifier.size(156.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = track.album,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EditorialArtwork(
            track = track,
            cornerRadius = 48.dp,
            modifier = Modifier
                .size(92.dp)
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
    isActive: Boolean,
    onClick: () -> Unit,
    onOpenAlbum: () -> Unit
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
                .size(50.dp)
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
            Text(
                text = "${track.artist} · ${track.badgeLabel}",
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Icon(
            imageVector = if (isActive) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = if (isActive) ApplePalette.BrandRed else ApplePalette.VibrancyTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}
