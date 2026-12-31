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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleTrack
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Apple Music v7.1.0 per-tab navigation routes.
 * Every tab maintains an independent back-stack anchored at [TabRoot].
 */
@Immutable
sealed interface V710Route {
    @Immutable
    data object TabRoot : V710Route

    @Immutable
    data object RecentlyPlayed : V710Route

    @Immutable
    data class NewSectionDetail(val title: String) : V710Route

    @Immutable
    data class RadioSchedule(
        val stationName: String,
        val query: String,
        val accentHex: Long,
    ) : V710Route

    @Immutable
    data class LibraryCategory(val category: String) : V710Route

    @Immutable
    data class SearchCategoryHub(
        val title: String,
        val accentStartHex: Long,
        val accentEndHex: Long,
    ) : V710Route
}

/**
 * Independent per-tab back-stack holder matching Apple Music 7.1.0 navigation hierarchy:
 * - Switching tabs preserves each tab's drill-down depth
 * - Re-tapping the currently selected tab pops that tab back to [V710Route.TabRoot]
 * - System Back pops the active tab's stack before returning to [V710Tab.HOME]
 */
@Stable
class V710TabBackStacks {
    private val stacks: Map<V710Tab, SnapshotStateList<V710Route>> =
        V710Tab.entries.associateWith { mutableStateListOf<V710Route>(V710Route.TabRoot) }

    fun current(tab: V710Tab): V710Route =
        stacks.getValue(tab).lastOrNull() ?: V710Route.TabRoot

    fun canPop(tab: V710Tab): Boolean =
        stacks.getValue(tab).size > 1

    fun push(tab: V710Tab, route: V710Route) {
        val list = stacks.getValue(tab)
        if (list.lastOrNull() != route) {
            list.add(route)
        }
    }

    fun pop(tab: V710Tab): Boolean {
        val list = stacks.getValue(tab)
        return if (list.size > 1) {
            list.removeAt(list.lastIndex)
            true
        } else {
            false
        }
    }

    fun popToRoot(tab: V710Tab) {
        val list = stacks.getValue(tab)
        while (list.size > 1) {
            list.removeAt(list.lastIndex)
        }
    }
}

@Composable
fun rememberV710TabBackStacks(): V710TabBackStacks = remember { V710TabBackStacks() }

// ---------------------------------------------------------------------------
// Shared Live-Blur Sub-Page Scaffold (Apple Music 7.1.0 Navigation Bar)
// ---------------------------------------------------------------------------

@Composable
private fun V710SubPageScaffold(
    title: String,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val view = LocalView.current
    val isBlurEnabled = HazeDefaults.blurEnabled()
    val hazeState = rememberHazeState(blurEnabled = isBlurEnabled)
    val barHazeStyle = remember(colors.isDark) {
        if (colors.isDark) {
            HazeStyle(
                backgroundColor = Color(0xFF000000),
                tint = HazeTint(Color(0xBC18181A)),
                blurRadius = 22.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xEE18181A)),
            )
        } else {
            HazeStyle(
                backgroundColor = Color(0xFFFFFFFF),
                tint = HazeTint(Color(0xCCFFFFFF)),
                blurRadius = 22.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xF2F2F2F7)),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isBlurEnabled) Modifier.hazeSource(state = hazeState) else Modifier),
            contentPadding = PaddingValues(top = 96.dp, bottom = bottomPadding),
            content = content,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .then(
                    if (isBlurEnabled) {
                        Modifier.hazeEffect(state = hazeState, style = barHazeStyle)
                    } else {
                        Modifier.background(colors.materialBg)
                    },
                )
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            V710Haptics.scrubTick(view)
                            onBack()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (colors.isDark) Color(0xCC242426) else Color(0xEEF2F2F7))
                            .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    style = V710Typography.SectionTitle,
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(
                thickness = V710Dimens.HairlineDivider,
                color = colors.separator.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
private fun V710PlayShuffleRow(
    colors: V710ColorScheme,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = V710Dimens.DefaultPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .clip(RoundedCornerShape(V710Dimens.RadiusL))
                .background(colors.secondaryBackground)
                .clickable {
                    V710Haptics.confirm(view)
                    onPlay()
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.accentRed,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Play",
                style = V710Typography.BodyLarge,
                color = colors.accentRed,
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .clip(RoundedCornerShape(V710Dimens.RadiusL))
                .background(colors.secondaryBackground)
                .clickable {
                    V710Haptics.confirm(view)
                    onShuffle()
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                tint = colors.accentRed,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Shuffle",
                style = V710Typography.BodyLarge,
                color = colors.accentRed,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 1. HOME DRILL-DOWN: Recently Played
// ---------------------------------------------------------------------------

@Composable
fun V710RecentlyPlayedScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
) {
    val view = LocalView.current
    val tracks = remember(state.recentlyPlayedTracks, state.recommendedTracks, state.tracks) {
        state.recentlyPlayedTracks.ifEmpty { state.recommendedTracks.ifEmpty { state.tracks } }
    }
    V710SubPageScaffold(
        title = "Recently Played",
        colors = colors,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "rp_actions") {
                V710PlayShuffleRow(
                    colors = colors,
                    onPlay = { actions.onSelectTrack(tracks.first()) },
                    onShuffle = { actions.onSelectTrack(tracks.random()) },
                )
            }
            itemsIndexed(tracks, key = { idx, t -> "rp_${idx}_${t.id}" }) { _, track ->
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
                    onMoreClick = { onOpenTrackActions(track) },
                    onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                    onSwipeDownload = { actions.onDownloadTrack(track) },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. NEW DRILL-DOWN: Top Charts / Latest Songs Full List
// ---------------------------------------------------------------------------

@Composable
fun V710NewSectionDetailScreen(
    title: String,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
) {
    val view = LocalView.current
    val tracks = remember(state.recommendedTracks, state.tracks) {
        state.recommendedTracks.ifEmpty { state.tracks }
    }
    V710SubPageScaffold(
        title = title,
        colors = colors,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) {
        if (tracks.isNotEmpty()) {
            item(key = "new_det_actions") {
                V710PlayShuffleRow(
                    colors = colors,
                    onPlay = { actions.onSelectTrack(tracks.first()) },
                    onShuffle = { actions.onSelectTrack(tracks.random()) },
                )
            }
            itemsIndexed(tracks, key = { idx, t -> "nd_${idx}_${t.id}" }) { idx, track ->
                V710TrackRow(
                    track = track,
                    colors = colors,
                    isCurrent = state.currentTrack?.id == track.id,
                    isPlaying = state.isPlaying,
                    isFavorite = track.id in state.favoriteTrackIds,
                    trackNumber = if (title.contains("Chart", ignoreCase = true)) idx + 1 else null,
                    onClick = {
                        V710Haptics.confirm(view)
                        actions.onSelectTrack(track)
                    },
                    onMoreClick = { onOpenTrackActions(track) },
                    onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                    onSwipeDownload = { actions.onDownloadTrack(track) },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. RADIO DRILL-DOWN: Full Broadcast Schedule
// ---------------------------------------------------------------------------

@Composable
fun V710RadioScheduleScreen(
    stationName: String,
    query: String,
    accentHex: Long,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val view = LocalView.current
    val accent = Color(accentHex)
    val slots = remember(stationName) {
        listOf(
            Triple("LIVE NOW", "The $stationName Live Show", "Global broadcast • Continuous hits & premieres"),
            Triple("NEXT • +1 HR", "New Music Daily Radio", "Fresh releases & editor spotlight picks"),
            Triple("LATER • +2 HR", "Essential Mix Session", "Curated non-stop DJ blend"),
            Triple("TONIGHT • +4 HR", "After Hours Radio", "Deep cuts, acoustic sessions & late-night vibes"),
        )
    }
    V710SubPageScaffold(
        title = "$stationName Schedule",
        colors = colors,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) {
        item(key = "rad_sched_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V710Dimens.DefaultPadding, vertical = 12.dp)
                    .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                    .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f))))
                    .clickable {
                        V710Haptics.confirm(view)
                        actions.onStartMoodStation(query)
                    }
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ON AIR WORLDWIDE",
                            fontFamily = V710Fonts.InterBold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stationName,
                            style = V710Typography.LargeTitle,
                            color = Color.White,
                        )
                        Text(
                            text = "Tap to tune in live",
                            style = V710Typography.RowSubtitle,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = "Tune In",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
        itemsIndexed(slots, key = { idx, _ -> "slot_$idx" }) { idx, (timeLabel, showTitle, desc) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        V710Haptics.confirm(view)
                        actions.onStartMoodStation(query)
                    }
                    .padding(horizontal = V710Dimens.DefaultPadding, vertical = 14.dp),
            ) {
                Text(
                    text = timeLabel,
                    fontFamily = V710Fonts.InterBold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    color = if (idx == 0) colors.accentRed else colors.labelSecondary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = showTitle,
                    style = V710Typography.BodyLarge,
                    color = colors.labelPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = V710Typography.RowSubtitle,
                    color = colors.labelSecondary,
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = V710Dimens.DefaultPadding),
                thickness = V710Dimens.HairlineDivider,
                color = colors.separator.copy(alpha = 0.45f),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 4. LIBRARY DRILL-DOWN: Playlists / Artists / Albums / Songs / Downloaded
// ---------------------------------------------------------------------------

@Composable
fun V710LibraryCategoryDetailScreen(
    category: String,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
) {
    val view = LocalView.current
    val derivedArtists = remember(state.libraryTracks, state.tracks) {
        (state.libraryTracks.ifEmpty { state.tracks })
            .groupBy { it.primaryArtist.ifBlank { it.artist } }
            .filterKeys { it.isNotBlank() }
            .map { (name, tracks) ->
                AppleCollectionSummary(
                    id = "artist_$name",
                    browseId = tracks.first().id,
                    title = name,
                    subtitle = "${tracks.size} songs",
                    artUrl = tracks.first().artUrl,
                    type = "ARTIST",
                )
            }
    }
    V710SubPageScaffold(
        title = category,
        colors = colors,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) {
        when (category.uppercase()) {
            "PLAYLISTS" -> {
                items(state.libraryPlaylists, key = { "pl_${it.id}" }) { pl ->
                    V710NavMediaRow(
                        title = pl.title,
                        subtitle = pl.subtitle.ifBlank { "Playlist" },
                        artUrl = pl.artUrl,
                        artSize = V710Dimens.PlaylistListArtSize,
                        circle = false,
                        colors = colors,
                        onClick = { actions.onOpenCollection(pl.browseId, pl.isApplePlaylist) },
                    )
                }
            }
            "ARTISTS" -> {
                items(derivedArtists, key = { it.id }) { artist ->
                    V710NavMediaRow(
                        title = artist.title,
                        subtitle = artist.subtitle,
                        artUrl = artist.artUrl,
                        artSize = V710Dimens.ArtistListArtSize,
                        circle = true,
                        colors = colors,
                        onClick = {
                            val match = (state.libraryTracks.ifEmpty { state.tracks }).firstOrNull {
                                (it.primaryArtist.ifBlank { it.artist }) == artist.title
                            }
                            if (match != null) actions.onOpenArtistByTrack(match)
                        },
                    )
                }
            }
            "ALBUMS" -> {
                items(state.libraryAlbums, key = { "alb_${it.id}" }) { alb ->
                    V710NavMediaRow(
                        title = alb.title,
                        subtitle = alb.subtitle.ifBlank { "Album" },
                        artUrl = alb.artUrl,
                        artSize = V710Dimens.LargeListArtSize,
                        circle = false,
                        colors = colors,
                        onClick = { actions.onOpenCollection(alb.browseId, alb.isApplePlaylist) },
                    )
                }
            }
            else -> {
                val tracks = if (category.equals("Downloaded", ignoreCase = true)) {
                    state.libraryTracks.filter { it.backendTrackId != null }
                } else {
                    state.libraryTracks.ifEmpty { state.tracks }
                }
                if (tracks.isNotEmpty()) {
                    item(key = "lib_cat_actions") {
                        V710PlayShuffleRow(
                            colors = colors,
                            onPlay = { actions.onSelectTrack(tracks.first()) },
                            onShuffle = { actions.onShuffleAllLibrary() },
                        )
                    }
                    itemsIndexed(tracks, key = { idx, t -> "lc_${idx}_${t.id}" }) { _, track ->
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
                            onMoreClick = { onOpenTrackActions(track) },
                            onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                            onSwipeDownload = { actions.onDownloadTrack(track) },
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. SEARCH DRILL-DOWN: Dedicated Genre / Category Hub Page
// ---------------------------------------------------------------------------

@Composable
fun V710SearchCategoryHubScreen(
    title: String,
    accentStartHex: Long,
    accentEndHex: Long,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
) {
    val view = LocalView.current
    val c1 = Color(accentStartHex)
    val c2 = Color(accentEndHex)
    val hubTracks = remember(title, state.searchResults, state.recommendedTracks, state.tracks) {
        val primary = if (state.searchQuery.equals(title, ignoreCase = true) && state.searchResults.isNotEmpty()) {
            state.searchResults
        } else {
            state.recommendedTracks.ifEmpty { state.tracks }
        }
        primary.take(20)
    }

    V710SubPageScaffold(
        title = title,
        colors = colors,
        bottomPadding = bottomPadding,
        onBack = onBack,
    ) {
        item(key = "hub_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = V710Dimens.DefaultPadding, vertical = 10.dp)
                    .height(148.dp)
                    .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                    .background(Brush.linearGradient(listOf(c1, c2)))
                    .clickable {
                        V710Haptics.confirm(view)
                        actions.onStartMoodStation(title)
                    }
                    .padding(18.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = "ESSENTIAL GENRE HUB",
                        fontFamily = V710Fonts.InterBold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.7.sp,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = title,
                        style = V710Typography.LargeTitle,
                        color = Color.White,
                    )
                    Text(
                        text = "Tap to start $title Station",
                        style = V710Typography.RowSubtitle,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
            }
        }
        if (hubTracks.isNotEmpty()) {
            item(key = "hub_actions") {
                V710PlayShuffleRow(
                    colors = colors,
                    onPlay = { actions.onSelectTrack(hubTracks.first()) },
                    onShuffle = { actions.onStartMoodStation(title) },
                )
            }
            itemsIndexed(hubTracks, key = { idx, t -> "hub_${idx}_${t.id}" }) { _, track ->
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
                    onMoreClick = { onOpenTrackActions(track) },
                    onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                    onSwipeDownload = { actions.onDownloadTrack(track) },
                )
            }
        }
    }
}

@Composable
private fun V710NavMediaRow(
    title: String,
    subtitle: String,
    artUrl: String?,
    artSize: Dp,
    circle: Boolean,
    colors: V710ColorScheme,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = V710Dimens.DefaultPadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V710Artwork(
                artUrl = artUrl,
                contentDescription = title,
                cornerRadius = V710Dimens.RadiusM,
                circle = circle,
                decodeSizePx = 256,
                modifier = Modifier.size(artSize),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = V710Typography.RowTitle,
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = V710Typography.RowSubtitle,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.labelTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = V710Dimens.DefaultPadding + artSize + 14.dp),
            thickness = V710Dimens.HairlineDivider,
            color = colors.separator.copy(alpha = 0.55f),
        )
    }
}
