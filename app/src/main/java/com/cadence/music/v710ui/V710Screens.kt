package com.cadence.music.v710ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.applebridge.AppleCollectionDetailState
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleTrack

@Composable
private fun V710LargeHeader(
    title: String,
    colors: V710ColorScheme,
    onOpenSettings: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = V710Dimens.DefaultPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = V710Typography.LargeTitle,
            color = colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        if (trailingAction != null) {
            trailingAction()
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.secondaryBackground)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Settings",
                tint = colors.accentRed,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun V710SectionHeader(
    title: String,
    colors: V710ColorScheme,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = V710Dimens.DefaultPadding)
            .padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = V710Typography.SectionTitle,
            color = colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = V710Typography.BodyMedium,
                color = colors.accentRed,
                modifier = Modifier.clickable(onClick = onAction),
            )
        }
    }
}

@Composable
fun V710HomeScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "home_header") {
            V710LargeHeader(
                title = "Home",
                colors = colors,
                onOpenSettings = onOpenSettings,
                trailingAction = {
                    IconButton(
                        onClick = {
                            V710Haptics.scrubTick(view)
                            actions.onRefreshHome()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }

        if (state.isLoadingHome && state.homeShelves.isEmpty() && state.recentlyPlayedTracks.isEmpty()) {
            item(key = "home_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accentRed, strokeWidth = 2.5.dp)
                }
            }
        }

        if (state.recentlyPlayedTracks.isNotEmpty()) {
            item(key = "recently_played_header") {
                V710SectionHeader(title = "Recently Played", colors = colors)
            }
            item(key = "recently_played_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.recentlyPlayedTracks.take(12), key = { it.id }) { track ->
                        Column(
                            modifier = Modifier
                                .width(148.dp)
                                .clickable {
                                    V710Haptics.confirm(view)
                                    actions.onSelectTrack(track)
                                },
                        ) {
                            V710Artwork(
                                artUrl = track.artUrl,
                                artRes = track.artRes,
                                contentDescription = track.title,
                                cornerRadius = V710Dimens.RadiusL,
                                placeholderBg = colors.tertiaryBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = track.title,
                                style = V710Typography.CardTitle,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                style = V710Typography.CardSubtitle,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        state.homeShelves.forEachIndexed { shelfIdx, shelf ->
            if (shelf.collections.isNotEmpty()) {
                item(key = "shelf_h_$shelfIdx") {
                    V710SectionHeader(title = shelf.title, colors = colors)
                }
                item(key = "shelf_c_$shelfIdx") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shelf.collections, key = { "${shelfIdx}_${it.id}" }) { col ->
                            V710CollectionCard(
                                collection = col,
                                colors = colors,
                                onClick = {
                                    V710Haptics.scrubTick(view)
                                    actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                },
                            )
                        }
                    }
                }
            } else if (shelf.tracks.isNotEmpty()) {
                item(key = "shelf_th_$shelfIdx") {
                    V710SectionHeader(title = shelf.title, colors = colors)
                }
                items(shelf.tracks.take(6), key = { "shelf_t_${shelfIdx}_${it.id}" }) { track ->
                    V710TrackRow(
                        track = track,
                        colors = colors,
                        isCurrent = state.currentTrack?.id == track.id,
                        isPlaying = state.isPlaying,
                        isFavorite = track.id in state.favoriteTrackIds,
                        onClick = {
                            V710Haptics.confirm(view)
                            actions.onSelectTrack(track)
                        },
                        onMoreClick = { actions.onPlayNextInQueue(track) },
                    )
                }
            }
        }

        val fallbackTracks = if (state.recommendedTracks.isNotEmpty()) state.recommendedTracks else state.tracks
        if (fallbackTracks.isNotEmpty()) {
            item(key = "top_picks_header") {
                V710SectionHeader(title = "Top Picks for You", colors = colors)
            }
            items(fallbackTracks.take(10), key = { "rec_${it.id}" }) { track ->
                V710TrackRow(
                    track = track,
                    colors = colors,
                    isCurrent = state.currentTrack?.id == track.id,
                    isPlaying = state.isPlaying,
                    isFavorite = track.id in state.favoriteTrackIds,
                    onClick = {
                        V710Haptics.confirm(view)
                        actions.onSelectTrack(track)
                    },
                    onMoreClick = { actions.onPlayNextInQueue(track) },
                )
            }
        }
    }
}

@Composable
fun V710NewScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    val featuredCollections = remember(state.homeShelves, state.libraryAlbums) {
        val fromShelves = state.homeShelves.flatMap { it.collections }
        if (fromShelves.isNotEmpty()) fromShelves else state.libraryAlbums
    }
    val moodStations = remember {
        listOf(
            "Chill" to listOf(Color(0xFF2563EB), Color(0xFF1E3A8A)),
            "Focus" to listOf(Color(0xFF0D9488), Color(0xFF115E59)),
            "Workout" to listOf(Color(0xFFFA233B), Color(0xFF9F1239)),
            "Late Night" to listOf(Color(0xFF6D28D9), Color(0xFF312E81)),
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "new_header") {
            V710LargeHeader(title = "New", colors = colors, onOpenSettings = onOpenSettings)
        }

        if (featuredCollections.isNotEmpty()) {
            item(key = "new_hero_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(featuredCollections.take(8), key = { "hero_${it.id}" }) { col ->
                        Box(
                            modifier = Modifier
                                .width(292.dp)
                                .height(210.dp)
                                .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                                .clickable {
                                    V710Haptics.confirm(view)
                                    actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                },
                        ) {
                            V710Artwork(
                                artUrl = col.artUrl,
                                contentDescription = col.title,
                                cornerRadius = V710Dimens.RadiusXl,
                                placeholderBg = colors.tertiaryBackground,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(V710Dimens.SuperHeroGradientHeight)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = col.type.uppercase(),
                                    style = V710Typography.NavLabel,
                                    color = Color.White.copy(alpha = 0.76f),
                                )
                                Text(
                                    text = col.title,
                                    style = V710Typography.PlayerTitle,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (col.subtitle.isNotBlank()) {
                                    Text(
                                        text = col.subtitle,
                                        style = V710Typography.RowSubtitle,
                                        color = Color.White.copy(alpha = 0.80f),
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

        item(key = "new_moods_h") {
            V710SectionHeader(title = "Moods & Stations", colors = colors)
        }

        item(key = "new_moods_grid") {
            Column(
                modifier = Modifier.padding(horizontal = V710Dimens.DefaultPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                moodStations.chunked(V710Dimens.GridBColumns).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { (mood, gradientColors) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                    .background(Brush.linearGradient(gradientColors))
                                    .clickable {
                                        V710Haptics.confirm(view)
                                        actions.onStartMoodStation(mood)
                                    }
                                    .padding(12.dp),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                Text(
                                    text = mood,
                                    style = V710Typography.BodyLarge,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.recommendedTracks.isNotEmpty()) {
            item(key = "new_tracks_h") {
                V710SectionHeader(title = "Latest Songs", colors = colors)
            }
            items(state.recommendedTracks.take(12), key = { "new_t_${it.id}" }) { track ->
                V710TrackRow(
                    track = track,
                    colors = colors,
                    isCurrent = state.currentTrack?.id == track.id,
                    isPlaying = state.isPlaying,
                    isFavorite = track.id in state.favoriteTrackIds,
                    onClick = { actions.onSelectTrack(track) },
                    onMoreClick = { actions.onPlayNextInQueue(track) },
                )
            }
        }
    }
}

@Composable
fun V710RadioScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    val stations = remember {
        listOf(
            "Apple Music 1" to Color(0xFFFA233B),
            "Hits Radio" to Color(0xFFFF6B35),
            "Chill Mix" to Color(0xFF0A84FF),
            "Hip-Hop" to Color(0xFFAF52DE),
            "Indie Pulse" to Color(0xFF30B0C7),
            "Acoustic" to Color(0xFF34C759),
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "radio_header") {
            V710LargeHeader(title = "Radio", colors = colors, onOpenSettings = onOpenSettings)
        }
        item(key = "radio_showcase_h") {
            V710SectionHeader(title = "Live & Mood Stations", colors = colors)
        }
        item(key = "radio_grid") {
            Column(
                modifier = Modifier.padding(horizontal = V710Dimens.DefaultPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                stations.chunked(V710Dimens.RadioShowcaseColumns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { (name, bg) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                    .background(bg.copy(alpha = 0.88f))
                                    .clickable {
                                        V710Haptics.confirm(view)
                                        actions.onStartMoodStation(name)
                                    }
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Radio,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = name,
                                    style = V710Typography.CardTitle,
                                    color = Color.White,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }

        val radioSeedTracks = (state.recentlyPlayedTracks + state.tracks).distinctBy { it.id }.take(8)
        if (radioSeedTracks.isNotEmpty()) {
            item(key = "radio_song_stations_h") {
                V710SectionHeader(title = "Create Station From Song", colors = colors)
            }
            items(radioSeedTracks, key = { "rad_s_${it.id}" }) { track ->
                V710TrackRow(
                    track = track,
                    colors = colors,
                    isCurrent = state.currentTrack?.id == track.id,
                    isPlaying = state.isPlaying,
                    isFavorite = track.id in state.favoriteTrackIds,
                    onClick = {
                        V710Haptics.confirm(view)
                        actions.onStartSongRadio(track)
                    },
                )
            }
        }
    }
}

@Composable
fun V710LibraryScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    var selectedFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Songs, 2=Playlists, 3=Albums

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "lib_header") {
            V710LargeHeader(
                title = "Library",
                colors = colors,
                onOpenSettings = onOpenSettings,
                trailingAction = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
                            .background(colors.secondaryBackground)
                            .clickable {
                                V710Haptics.confirm(view)
                                actions.onShuffleAllLibrary()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = colors.accentRed,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Shuffle",
                                style = V710Typography.CardTitle,
                                color = colors.accentRed,
                            )
                        }
                    }
                },
            )
        }

        // Spec-pure 48dp Library Category Rows
        item(key = "lib_categories") {
            val categories = listOf(
                Triple("Playlists", Icons.Rounded.QueueMusic, 2),
                Triple("Albums", Icons.Rounded.Album, 3),
                Triple("Songs", Icons.Rounded.MusicNote, 1),
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                categories.forEach { (title, icon, filterIdx) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(V710Dimens.DefaultRowHeight)
                            .clickable {
                                V710Haptics.scrubTick(view)
                                selectedFilter = if (selectedFilter == filterIdx) 0 else filterIdx
                            }
                            .padding(horizontal = V710Dimens.DefaultPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colors.accentRed,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = title,
                            style = V710Typography.BodyLarge,
                            color = if (selectedFilter == filterIdx) colors.accentRed else colors.labelPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = V710Dimens.DefaultPadding + 36.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.65f),
                    )
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 2) {
            if (state.libraryPlaylists.isNotEmpty()) {
                item(key = "lib_pl_h") {
                    V710SectionHeader(title = "Playlists", colors = colors)
                }
                item(key = "lib_pl_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.libraryPlaylists, key = { "lpl_${it.id}" }) { pl ->
                            V710CollectionCard(
                                collection = pl,
                                colors = colors,
                                cornerRadius = V710Dimens.PinCornerRadius,
                                onClick = { actions.onOpenCollection(pl.browseId, pl.isApplePlaylist) },
                            )
                        }
                    }
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 3) {
            if (state.libraryAlbums.isNotEmpty()) {
                item(key = "lib_alb_h") {
                    V710SectionHeader(title = "Recently Added", colors = colors)
                }
                item(key = "lib_alb_grid") {
                    Column(
                        modifier = Modifier.padding(horizontal = V710Dimens.DefaultPadding),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        state.libraryAlbums.chunked(V710Dimens.GridBColumns).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { alb ->
                                    V710CollectionCard(
                                        collection = alb,
                                        colors = colors,
                                        cornerRadius = V710Dimens.PinCornerRadius,
                                        onClick = { actions.onOpenCollection(alb.browseId, alb.isApplePlaylist) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 1) {
            val songs = if (state.libraryTracks.isNotEmpty()) state.libraryTracks else state.tracks
            if (songs.isNotEmpty()) {
                item(key = "lib_songs_h") {
                    V710SectionHeader(title = "Songs (${songs.size})", colors = colors)
                }
                items(songs, key = { "ls_${it.id}" }) { track ->
                    V710TrackRow(
                        track = track,
                        colors = colors,
                        isCurrent = state.currentTrack?.id == track.id,
                        isPlaying = state.isPlaying,
                        isFavorite = track.id in state.favoriteTrackIds,
                        onClick = { actions.onSelectTrack(track) },
                        onMoreClick = { actions.onPlayNextInQueue(track) },
                    )
                }
            }
        }
    }
}

/**
 * Spec-pure v7.1.0 Search Screen:
 * - 48dp floating search bar (search_view_background_height)
 * - 42dp scope filter bar (search_filter_height)
 * - 16dp Recently Searched header margins (header_section_a_recently_searched.xml)
 * - 2-column landing browse tiles (landing_search_column_count = 2)
 * - 56dp search result artwork (search_list_image_height)
 */
@Composable
fun V710SearchScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    var searchScope by remember { mutableIntStateOf(0) } // 0=Apple Music, 1=Library
    val browseCategories = remember {
        listOf(
            "Pop" to Color(0xFFFA233B),
            "Hip-Hop" to Color(0xFF5856D6),
            "Spatial Audio" to Color(0xFF0A84FF),
            "Charts" to Color(0xFFFF9500),
            "Bollywood" to Color(0xFFAF52DE),
            "Chill" to Color(0xFF30B0C7),
            "Electronic" to Color(0xFF34C759),
            "R&B" to Color(0xFFFF2D55),
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "search_header") {
            V710LargeHeader(title = "Search", colors = colors, onOpenSettings = onOpenSettings)
        }

        // 48dp Floating Search Bar
        item(key = "search_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V710Dimens.DefaultPadding)
                    .height(V710Dimens.SearchBarHeight)
                    .clip(RoundedCornerShape(V710Dimens.RadiusL))
                    .background(colors.secondaryBackground)
                    .border(
                        width = V710Dimens.MaterialStroke,
                        color = colors.materialStroke,
                        shape = RoundedCornerShape(V710Dimens.RadiusL),
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.searchQuery.isEmpty()) {
                        Text(
                            text = "Artists, Songs, Lyrics, and More",
                            style = V710Typography.BodyMedium,
                            color = colors.labelTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = actions::onSearchQueryChange,
                        singleLine = true,
                        textStyle = V710Typography.BodyMedium.copy(color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.accentRed),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { actions.onSearchQueryChange("") },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // 42dp Scope Filter Bar
        if (state.searchQuery.isNotBlank()) {
            item(key = "search_scope") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = V710Dimens.DefaultPadding)
                        .padding(top = 10.dp, bottom = V710Dimens.SearchFilterMarginBottom)
                        .height(V710Dimens.SearchFilterHeight)
                        .clip(RoundedCornerShape(V710Dimens.RadiusL))
                        .background(colors.secondaryBackground)
                        .padding(3.dp),
                ) {
                    listOf("Apple Music", "Library").forEachIndexed { idx, label ->
                        val active = searchScope == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(V710Dimens.RadiusM))
                                .background(if (active) colors.tertiaryBackground else Color.Transparent)
                                .clickable {
                                    V710Haptics.scrubTick(view)
                                    searchScope = idx
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = V710Typography.CardTitle,
                                color = if (active) colors.labelPrimary else colors.labelSecondary,
                            )
                        }
                    }
                }
            }
        }

        if (state.searchQuery.isBlank()) {
            // Recently Searched
            if (state.recentSearches.isNotEmpty()) {
                item(key = "recent_search_h") {
                    V710SectionHeader(
                        title = "Recently Searched",
                        colors = colors,
                        actionLabel = "Clear",
                        onAction = actions::onClearRecentSearches,
                    )
                }
                items(state.recentSearches.take(6), key = { "rs_$it" }) { query ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(V710Dimens.DefaultRowHeight)
                            .clickable { actions.onSearchQueryChange(query) }
                            .padding(horizontal = V710Dimens.SearchHeaderMarginHoriz),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = query,
                            style = V710Typography.BodyLarge,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 2-Column Landing Categories
            item(key = "browse_cat_h") {
                V710SectionHeader(title = "Browse Categories", colors = colors)
            }
            item(key = "browse_cat_grid") {
                Column(
                    modifier = Modifier.padding(horizontal = V710Dimens.DefaultPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    browseCategories.chunked(V710Dimens.LandingSearchColumns).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { (title, color) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(color, color.copy(alpha = 0.72f)),
                                            ),
                                        )
                                        .clickable {
                                            V710Haptics.scrubTick(view)
                                            actions.onSearchQueryChange(title)
                                        }
                                        .padding(12.dp),
                                    contentAlignment = Alignment.BottomStart,
                                ) {
                                    Text(
                                        text = title,
                                        style = V710Typography.BodyLarge,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.isSearching) {
                item(key = "search_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colors.accentRed, strokeWidth = 2.5.dp)
                    }
                }
            }

            val tracksToShow = if (searchScope == 1) state.librarySearchResults else state.searchResults

            if (searchScope == 0 && state.searchArtists.isNotEmpty()) {
                item(key = "search_artists_h") {
                    V710SectionHeader(title = "Artists", colors = colors)
                }
                item(key = "search_artists_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.searchArtists.take(8), key = { "sa_${it.id}" }) { artist ->
                            V710CollectionCard(
                                collection = artist,
                                colors = colors,
                                cardWidth = 108.dp,
                                onClick = {
                                    actions.onAddRecentSearch(state.searchQuery)
                                    actions.onOpenCollection(artist.browseId, artist.isApplePlaylist)
                                },
                            )
                        }
                    }
                }
            }

            if (searchScope == 0 && state.searchAlbums.isNotEmpty()) {
                item(key = "search_albums_h") {
                    V710SectionHeader(title = "Albums", colors = colors)
                }
                item(key = "search_albums_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.searchAlbums.take(8), key = { "sal_${it.id}" }) { album ->
                            V710CollectionCard(
                                collection = album,
                                colors = colors,
                                onClick = {
                                    actions.onAddRecentSearch(state.searchQuery)
                                    actions.onOpenCollection(album.browseId, album.isApplePlaylist)
                                },
                            )
                        }
                    }
                }
            }

            if (tracksToShow.isNotEmpty()) {
                item(key = "search_songs_h") {
                    V710SectionHeader(title = "Songs", colors = colors)
                }
                items(tracksToShow, key = { "sr_${it.id}" }) { track ->
                    V710TrackRow(
                        track = track,
                        colors = colors,
                        isCurrent = state.currentTrack?.id == track.id,
                        isPlaying = state.isPlaying,
                        isFavorite = track.id in state.favoriteTrackIds,
                        artworkSize = V710Dimens.SearchListImageSize,
                        onClick = {
                            actions.onAddRecentSearch(state.searchQuery)
                            actions.onSelectTrack(track)
                        },
                        onMoreClick = { actions.onPlayNextInQueue(track) },
                    )
                }
            } else if (!state.isSearching) {
                item(key = "search_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = V710Dimens.DefaultPadding, vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No results for \"${state.searchQuery}\"",
                            style = V710Typography.BodyLarge,
                            color = colors.labelSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Spec-pure Collection / Album / Artist / Playlist Detail Screen:
 * - 150dp artist gradient (artist_image_gradient_height) with black_alpha_25 top & black_alpha_32 bottom
 * - 50dp Play & Shuffle buttons (button_a_height)
 * - 55dp Track Rows (listview_item_track_height)
 */
@Composable
fun V710CollectionDetailScreen(
    detail: AppleCollectionDetailState,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val view = LocalView.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        item(key = "detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(V710Dimens.ArtistGradientHeight)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(colors.motionBlackScrim, Color.Transparent),
                            ),
                        ),
                )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.accentRed,
                        )
                    }
                }

                V710Artwork(
                    artUrl = detail.artUrl,
                    contentDescription = detail.title,
                    cornerRadius = V710Dimens.RadiusL,
                    circle = detail.type.equals("ARTIST", ignoreCase = true),
                    shadowElevation = 12.dp,
                    modifier = Modifier.size(220.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = detail.title,
                    style = V710Typography.SectionTitle,
                    color = colors.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                if (detail.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = detail.subtitle,
                        style = V710Typography.PlayerSubtitle,
                        color = colors.accentRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!detail.meta.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = detail.meta,
                        style = V710Typography.CardSubtitle,
                        color = colors.labelSecondary,
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 50dp Play & Shuffle buttons (button_a_height)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = V710Dimens.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    V710ActionButton(
                        label = "Play",
                        icon = Icons.Rounded.PlayArrow,
                        colors = colors,
                        onClick = {
                            val first = detail.tracks.firstOrNull() ?: return@V710ActionButton
                            V710Haptics.confirm(view)
                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = false)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    V710ActionButton(
                        label = "Shuffle",
                        icon = Icons.Rounded.Shuffle,
                        colors = colors,
                        onClick = {
                            val first = detail.tracks.firstOrNull() ?: return@V710ActionButton
                            V710Haptics.confirm(view)
                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = true)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            }
        }

        if (detail.isLoading && detail.tracks.isEmpty()) {
            item(key = "detail_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accentRed, strokeWidth = 2.5.dp)
                }
            }
        }

        items(detail.tracks, key = { "dt_${it.id}" }) { track ->
            V710TrackRow(
                track = track,
                colors = colors,
                isCurrent = state.currentTrack?.id == track.id,
                isPlaying = state.isPlaying,
                isFavorite = track.id in state.favoriteTrackIds,
                onClick = {
                    V710Haptics.confirm(view)
                    actions.onPlayCollectionTracks(detail.tracks, track, shuffle = false)
                },
                onMoreClick = { actions.onPlayNextInQueue(track) },
            )
        }

        if (detail.albums.isNotEmpty()) {
            item(key = "detail_albums_h") {
                V710SectionHeader(title = "Albums", colors = colors)
            }
            item(key = "detail_albums_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(detail.albums, key = { "da_${it.id}" }) { alb ->
                        V710CollectionCard(
                            collection = alb,
                            colors = colors,
                            onClick = { actions.onOpenCollection(alb.browseId, alb.isApplePlaylist) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V710ActionButton(
    label: String,
    icon: ImageVector,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(V710Dimens.ButtonAHeight)
            .clip(RoundedCornerShape(V710Dimens.RadiusL))
            .background(colors.secondaryBackground)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accentRed,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = V710Typography.BodyLarge,
            color = colors.accentRed,
        )
    }
}

@Composable
fun V710SettingsSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
) {
    val s = state.settings
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = V710Dimens.ActionSheetRadius, topEnd = V710Dimens.ActionSheetRadius))
                .background(colors.backgroundLayer1)
                .clickable(enabled = false, onClick = {})
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Audio & Playback",
                    style = V710Typography.SectionTitle,
                    color = colors.labelPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.labelSecondary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            V710SettingToggleRow(
                title = "USB Direct Audio",
                subtitle = s.bitPerfectStatusLabel,
                checked = s.usbDirectAudio,
                colors = colors,
                onCheckedChange = actions::onToggleUsbDirectAudio,
            )
            V710SettingToggleRow(
                title = "Seamless Quality Upgrade",
                subtitle = "Wi-Fi: ${s.wifiAudioQuality} • Cellular: ${s.cellularAudioQuality}",
                checked = s.seamlessQualityUpgrade,
                colors = colors,
                onCheckedChange = actions::onToggleSeamlessQualityUpgrade,
            )
            V710SettingToggleRow(
                title = "Apple Music Cross-Match",
                subtitle = "Match metadata & synced lyrics",
                checked = s.appleMusicCrossMatch,
                colors = colors,
                onCheckedChange = actions::onToggleAppleMusicCrossMatch,
            )
            V710SettingToggleRow(
                title = "Skip Silence",
                subtitle = "Trim silent gaps between tracks",
                checked = s.skipSilence,
                colors = colors,
                onCheckedChange = actions::onToggleSkipSilence,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun V710SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    colors: V710ColorScheme,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = V710Typography.BodyLarge,
                color = colors.labelPrimary,
            )
            Text(
                text = subtitle,
                style = V710Typography.CardSubtitle,
                color = colors.labelSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentRed,
            ),
        )
    }
}


@Composable
fun V710TrackActionSheet(
    track: AppleTrack,
    isFavorite: Boolean,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onStartRadio: () -> Unit,
    onDownload: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(
                    RoundedCornerShape(
                        topStart = V710Dimens.ActionSheetRadius,
                        topEnd = V710Dimens.ActionSheetRadius,
                    ),
                )
                .background(colors.backgroundLayer1)
                .clickable(enabled = false, onClick = {})
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                V710Artwork(
                    artUrl = track.artUrl,
                    artRes = track.artRes,
                    contentDescription = track.title,
                    cornerRadius = V710Dimens.RadiusS,
                    modifier = Modifier.size(V710Dimens.SmallListArtSize),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = V710Typography.BodyLarge,
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = V710Typography.CardSubtitle,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.labelSecondary,
                    )
                }
            }
            val items = listOf(
                Triple("Play Next", colors.swipePlayNext) { onPlayNext() },
                Triple(if (isFavorite) "Remove Favorite" else "Favorite", colors.accentRed) { onToggleFavorite() },
                Triple("Go to Album", colors.labelPrimary) { onOpenAlbum() },
                Triple("Go to Artist", colors.labelPrimary) { onOpenArtist() },
                Triple("Create Station", colors.labelPrimary) { onStartRadio() },
                Triple("Download", colors.swipeDownload) { onDownload() },
                Triple("Audio & Playback Settings", colors.labelSecondary) { onOpenSettings() },
            )
            items.forEachIndexed { idx, (label, tint, action) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(V710Dimens.DefaultRowHeight)
                        .clickable {
                            V710Haptics.confirm(view)
                            action()
                            onDismiss()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = V710Typography.BodyLarge,
                        color = tint,
                    )
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}
