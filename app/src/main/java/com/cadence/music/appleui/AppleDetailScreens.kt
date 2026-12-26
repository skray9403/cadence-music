package com.cadence.music.appleui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.slapps.cupertino.CupertinoHorizontalDivider
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.filled.Play
import com.slapps.cupertino.icons.outlined.ChevronBackward
import com.slapps.cupertino.icons.outlined.Ellipsis
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.slapps.cupertino.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Album Detail screen matching Apple Music iOS/Android layout:
 * - Centered 220dp cover artwork, album title, tappable red artist link, clean metadata row
 * - Side-by-side Play & Shuffle pills, optional editorial note, numbered tracklist, copyright footer
 * - Top bar title fades in smoothly via draw/layer-phase lambda provider (zero Brush reallocation)
 */
@Composable
fun AppleAlbumDetailScreen(
    track: AppleTrack,
    allTracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    animateEqualizer: Boolean = true,
    reduceMotion: Boolean = false,
    onBack: () -> Unit,
    onSelectTrack: (AppleTrack, Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
    onScrollCollapseSignal: (Float, Boolean) -> Unit,
    bottomContentPadding: Dp = AppleRuler.BrowseBottomPadding,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val topBarTitleAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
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

    val albumTracks = remember(track.id, allTracks) {
        val companions = allTracks.filter { it.id != track.id }.take(3)
        listOf(track) + companions
    }
    val totalMinutes = remember(albumTracks) {
        (albumTracks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
    }
    val albumTitle = track.displayAlbum
    val metaLine = track.detailMetaLine
    val hazeState = rememberHazeState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
            .nestedScroll(nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .appleVerticalElasticOverscroll(enabled = !reduceMotion),
            contentPadding = PaddingValues(
                top = 88.dp,
                bottom = bottomContentPadding
            )
        ) {
            item(key = "album_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(10.dp))
                    EditorialArtwork(
                        track = track,
                        cornerRadius = AppleRuler.ArtworkRadius,
                        modifier = Modifier
                            .size(AppleRuler.DetailCoverSize)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(AppleRuler.ArtworkRadius),
                                ambientColor = ApplePalette.ShadowAmbient,
                                spotColor = ApplePalette.ShadowElevated
                            )
                            .border(
                                AppleRuler.HairlineWidth,
                                ApplePalette.HairlineDark.copy(alpha = 0.5f),
                                RoundedCornerShape(AppleRuler.ArtworkRadius)
                            )
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = albumTitle,
                        color = ApplePalette.VibrancyPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = track.primaryArtist.ifBlank { "Unknown Artist" },
                        color = ApplePalette.BrandRed,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenArtist(track.primaryArtist) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = metaLine,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailActionPill(
                            label = "Play",
                            icon = CupertinoIcons.Filled.Play,
                            onClick = { onSelectTrack(track, true) },
                            reduceMotion = reduceMotion,
                            modifier = Modifier.weight(1f)
                        )
                        DetailActionPill(
                            label = "Shuffle",
                            icon = CupertinoIcons.Outlined.Shuffle,
                            onClick = { onSelectTrack(albumTracks.random(), true) },
                            reduceMotion = reduceMotion,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (track.editorialNote.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = track.editorialNote,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    CupertinoHorizontalDivider(color = ApplePalette.HairlineDark, thickness = AppleRuler.HairlineWidth)
                }
            }

            itemsIndexed(albumTracks, key = { _, item -> "album_track_${item.id}" }) { index, item ->
                val isActive = item.id == currentTrack.id
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTrack(item, true) }
                            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(28.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (isActive) {
                                AppleNowPlayingEqualizer(
                                    isPlaying = isPlaying,
                                    animate = animateEqualizer,
                                    reduceMotion = reduceMotion,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "${index + 1}",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = if (isActive) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.artist,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (item.durationSec > 0) {
                            Text(
                                text = formatTimeSeconds(item.durationSec),
                                color = ApplePalette.VibrancyTertiary,
                                fontSize = 13.sp,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(AppleRuler.ActionCircleTouchTarget)
                                .clip(CircleShape)
                                .clickable { onOpenArtist(item.primaryArtist) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CupertinoIcons.Outlined.Ellipsis,
                                contentDescription = "Track options",
                                tint = ApplePalette.VibrancySecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    CupertinoHorizontalDivider(
                        color = ApplePalette.HairlineDark,
                        thickness = AppleRuler.HairlineWidth,
                        modifier = Modifier.padding(
                            start = AppleRuler.BrowseGutter + 28.dp,
                            end = AppleRuler.BrowseGutter
                        )
                    )
                }
            }

            item(key = "album_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (track.releaseDate.isNotBlank()) {
                        Text(
                            text = track.releaseDate,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 13.sp
                        )
                    }
                    val songLabel = if (albumTracks.size == 1) "1 song" else "${albumTracks.size} songs"
                    val minLabel = if (totalMinutes == 1) "1 minute" else "$totalMinutes minutes"
                    Text(
                        text = "$songLabel, $minLabel",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 13.sp
                    )
                    if (track.copyright.isNotBlank()) {
                        Text(
                            text = track.copyright,
                            color = ApplePalette.VibrancyTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        DetailTopBar(
            title = albumTitle,
            topBarTitleAlphaProvider = { topBarTitleAlpha },
            hazeState = hazeState,
            reduceMotion = reduceMotion,
            onBack = onBack,
            onMore = { onOpenArtist(track.primaryArtist) }
        )
    }
}

/**
 * Artist Detail screen:
 * - Full-width editorial hero header with artist name and circular red Play button
 * - Top Songs list, deduplicated Albums & Singles horizontal rail, and optional About bio card
 */
@Composable
fun AppleArtistDetailScreen(
    artistName: String,
    allTracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    animateEqualizer: Boolean = true,
    reduceMotion: Boolean = false,
    onBack: () -> Unit,
    onSelectTrack: (AppleTrack, Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onScrollCollapseSignal: (Float, Boolean) -> Unit,
    bottomContentPadding: Dp = AppleRuler.BrowseBottomPadding,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val topBarTitleAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 220f).coerceIn(0f, 1f)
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

    val artistTracks = remember(artistName, allTracks) {
        val exact = allTracks.filter {
            it.primaryArtist.equals(artistName, ignoreCase = true) ||
                it.artist.contains(artistName, ignoreCase = true)
        }
        exact.ifEmpty { allTracks }
    }
    val topSongs = remember(artistTracks) { artistTracks.take(4) }
    val uniqueAlbums = remember(artistTracks) {
        artistTracks.distinctBy { it.displayAlbum.lowercase() }
    }
    val heroTrack = artistTracks.firstOrNull() ?: currentTrack
    val hazeState = rememberHazeState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
            .nestedScroll(nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .appleVerticalElasticOverscroll(enabled = !reduceMotion),
            contentPadding = PaddingValues(bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item(key = "artist_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                ) {
                    EditorialArtwork(
                        track = heroTrack,
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to ApplePalette.VignetteTop,
                                    0.45f to Color.Transparent,
                                    0.78f to ApplePalette.BottomScrimMid,
                                    1.0f to ApplePalette.DarkBackground
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = AppleRuler.BrowseGutter, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            heroTrack.displayGenre?.let { genre ->
                                Text(
                                    text = genre.uppercase(),
                                    color = heroTrack.warmPillTint,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                text = artistName,
                                color = ApplePalette.VibrancyPrimary,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.6).sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(ApplePalette.BrandRed)
                                .clickable { onSelectTrack(heroTrack, true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CupertinoIcons.Filled.Play,
                                contentDescription = "Play $artistName",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            if (topSongs.isNotEmpty()) {
                item(key = "artist_top_songs") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Top Songs",
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                        )
                        Spacer(Modifier.height(10.dp))
                        topSongs.forEachIndexed { idx, item ->
                            val isActive = item.id == currentTrack.id
                            val songMeta = listOfNotNull(
                                item.displayAlbum.takeIf { it.isNotBlank() },
                                item.displayYear
                            ).joinToString(" · ")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTrack(item, true) }
                                    .padding(horizontal = AppleRuler.BrowseGutter, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorialArtwork(
                                    track = item,
                                    cornerRadius = 7.dp,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .border(
                                            AppleRuler.HairlineWidth,
                                            ApplePalette.HairlineDark.copy(alpha = 0.5f),
                                            RoundedCornerShape(7.dp)
                                        )
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = if (isActive) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (songMeta.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = songMeta,
                                            color = ApplePalette.VibrancySecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isActive) {
                                    AppleNowPlayingEqualizer(
                                        isPlaying = isPlaying,
                                        animate = animateEqualizer,
                                        reduceMotion = reduceMotion,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (item.durationSec > 0) {
                                    Text(
                                        text = formatTimeSeconds(item.durationSec),
                                        color = ApplePalette.VibrancyTertiary,
                                        fontSize = 13.sp,
                                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                            if (idx < topSongs.lastIndex) {
                                CupertinoHorizontalDivider(
                                    color = ApplePalette.HairlineDark,
                                    thickness = AppleRuler.HairlineWidth,
                                    modifier = Modifier.padding(
                                        start = AppleRuler.BrowseGutter + 48.dp + 12.dp,
                                        end = AppleRuler.BrowseGutter
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (uniqueAlbums.isNotEmpty()) {
                item(key = "artist_albums") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Albums & Singles",
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(uniqueAlbums, key = { "artist_alb_${it.id}" }) { item ->
                                Column(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .clickable { onOpenAlbum(item.id) }
                                ) {
                                    EditorialArtwork(
                                        track = item,
                                        cornerRadius = 10.dp,
                                        modifier = Modifier
                                            .size(152.dp)
                                            .border(
                                                AppleRuler.HairlineWidth,
                                                ApplePalette.HairlineDark.copy(alpha = 0.5f),
                                                RoundedCornerShape(10.dp)
                                            )
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = item.displayAlbum,
                                        color = ApplePalette.VibrancyPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.albumGridSubtitle.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = item.albumGridSubtitle,
                                            color = ApplePalette.VibrancySecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (heroTrack.artistBio.isNotBlank()) {
                item(key = "artist_about") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleRuler.BrowseGutter)
                    ) {
                        Text(
                            text = "About $artistName",
                            color = ApplePalette.VibrancyPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ApplePalette.DarkSurface)
                                .border(0.75.dp, ApplePalette.SolidPillBorder, RoundedCornerShape(14.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = heroTrack.artistBio,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 14.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }
                }
            }
        }

        DetailTopBar(
            title = artistName,
            topBarTitleAlphaProvider = { topBarTitleAlpha },
            hazeState = hazeState,
            reduceMotion = reduceMotion,
            onBack = onBack,
            onMore = { onOpenAlbum(heroTrack.id) }
        )
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    topBarTitleAlphaProvider: () -> Float,
    hazeState: HazeState,
    onBack: () -> Unit,
    onMore: () -> Unit,
    reduceMotion: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .hazeEffect(state = hazeState, style = AppleDetailTopBarHazeStyle) {
                val t = topBarTitleAlphaProvider().coerceIn(0f, 1f)
                alpha = 0.32f + 0.68f * t
                mask = AppleDetailTopBarMask
            }
            .drawWithCache {
                val scrimBrush = Brush.verticalGradient(
                    0.0f to ApplePalette.DarkBackground.copy(alpha = 0.24f),
                    0.78f to ApplePalette.DarkBackground.copy(alpha = 0.12f),
                    1.0f to Color.Transparent
                )
                onDrawBehind {
                    val t = topBarTitleAlphaProvider().coerceIn(0f, 1f)
                    drawRect(brush = scrimBrush, alpha = 0.55f + 0.45f * t)
                }
            }
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(AppleRuler.ActionCircleTouchTarget)
                .appleSpringPress(
                    onClick = onBack,
                    pressedScale = 0.90f,
                    pressedAlpha = 0.86f,
                    reduceMotion = reduceMotion,
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillDark)
                    .border(AppleRuler.HairlineWidth, ApplePalette.SolidPillBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CupertinoIcons.Outlined.ChevronBackward,
                    contentDescription = "Back",
                    tint = ApplePalette.BrandRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = title,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .graphicsLayer {
                    alpha = topBarTitleAlphaProvider().coerceIn(0f, 1f)
                }
        )

        Box(
            modifier = Modifier
                .size(AppleRuler.ActionCircleTouchTarget)
                .appleSpringPress(
                    onClick = onMore,
                    pressedScale = 0.90f,
                    pressedAlpha = 0.86f,
                    reduceMotion = reduceMotion,
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillDark)
                    .border(AppleRuler.HairlineWidth, ApplePalette.SolidPillBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CupertinoIcons.Outlined.Ellipsis,
                    contentDescription = "More",
                    tint = ApplePalette.BrandRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .appleSpringPress(
                onClick = onClick,
                pressedScale = 0.95f,
                pressedAlpha = 0.88f,
                reduceMotion = reduceMotion,
            )
            .clip(RoundedCornerShape(12.dp))
            .background(ApplePalette.ActionButtonBg)
            .border(0.75.dp, ApplePalette.SolidPillBorder, RoundedCornerShape(12.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ApplePalette.BrandRed,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = ApplePalette.BrandRed,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private val AppleDetailTopBarHazeStyle = HazeStyle(
    backgroundColor = ApplePalette.DarkBackground,
    tint = HazeTint(ApplePalette.DarkBackground.copy(alpha = 0.62f)),
    blurRadius = 20.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(ApplePalette.DarkBackground.copy(alpha = 0.66f)),
)

private val AppleDetailTopBarMask = Brush.verticalGradient(
    0.0f to Color.Black,
    0.78f to Color.Black.copy(alpha = 0.68f),
    1.0f to Color.Transparent,
)
