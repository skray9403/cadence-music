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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * - Centered 220dp cover artwork, album title, tappable red artist link, metadata row
 * - Side-by-side Play & Shuffle pills, editorial note, numbered tracklist, copyright footer
 * - Top bar title fades in smoothly as the hero scrolls off-screen
 */
@Composable
fun AppleAlbumDetailScreen(
    track: AppleTrack,
    allTracks: List<AppleTrack>,
    currentTrack: AppleTrack,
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

    // Build album tracklist with the focal track first followed by related companion tracks
    val albumTracks = remember(track.id, allTracks) {
        val companions = allTracks.filter { it.id != track.id }.take(3)
        listOf(track) + companions
    }
    val totalMinutes = remember(albumTracks) {
        (albumTracks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
            .nestedScroll(nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 88.dp,
                bottom = bottomContentPadding
            )
        ) {
            // Hero artwork + Album metadata + Play/Shuffle pills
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
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = if (track.album.equals("YouTube Music", ignoreCase = true)) track.title else track.album,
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
                        text = track.primaryArtist,
                        color = ApplePalette.BrandRed,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenArtist(track.primaryArtist) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${track.genre.uppercase()}  ·  ${track.albumYear}  ·  ${track.badgeLabel}",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))

                    // Play + Shuffle dual pill bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailActionPill(
                            label = "Play",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onSelectTrack(track, true) },
                            modifier = Modifier.weight(1f)
                        )
                        DetailActionPill(
                            label = "Shuffle",
                            icon = Icons.Rounded.Shuffle,
                            onClick = { onSelectTrack(albumTracks.random(), true) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = track.editorialNote,
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = ApplePalette.HairlineDark, thickness = 0.5.dp)
                }
            }

            // Numbered Tracklist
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
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Playing",
                                    tint = ApplePalette.BrandRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "${index + 1}",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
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
                        Text(
                            text = formatTimeSeconds(item.durationSec),
                            color = ApplePalette.VibrancyTertiary,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(AppleRuler.ActionCircleTouchTarget)
                                .clip(CircleShape)
                                .clickable { onOpenArtist(item.primaryArtist) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Track options",
                                tint = ApplePalette.VibrancySecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        color = ApplePalette.HairlineDark,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 48.dp, end = AppleRuler.BrowseGutter)
                    )
                }
            }

            // Release Date & Copyright Footer
            item(key = "album_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.releaseDate,
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "${albumTracks.size} songs, $totalMinutes minutes",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = track.copyright,
                        color = ApplePalette.VibrancyTertiary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Fixed Top Navigation Bar with smooth title fade-in
        DetailTopBar(
            title = if (track.album.equals("YouTube Music", ignoreCase = true)) track.title else track.album,
            titleAlpha = topBarTitleAlpha,
            onBack = onBack,
            onMore = { onOpenArtist(track.primaryArtist) }
        )
    }
}

/**
 * Artist Detail screen:
 * - Full-width editorial hero header with artist name and circular red Play button
 * - Top Songs list, Albums & Singles horizontal rail, and About bio card
 */
@Composable
fun AppleArtistDetailScreen(
    artistName: String,
    allTracks: List<AppleTrack>,
    currentTrack: AppleTrack,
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
        val others = allTracks.filterNot { it in exact }
        exact + others
    }
    val heroTrack = artistTracks.firstOrNull() ?: currentTrack

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
            .nestedScroll(nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Artist Hero Banner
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
                            Text(
                                text = heroTrack.genre.uppercase(),
                                color = heroTrack.warmPillTint,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Spacer(Modifier.height(4.dp))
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
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play $artistName",
                                tint = ApplePalette.VibrancyPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Top Songs Section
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
                    artistTracks.take(4).forEachIndexed { idx, item ->
                        val isActive = item.id == currentTrack.id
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
                                modifier = Modifier.size(48.dp)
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
                                Text(
                                    text = "${item.album} · ${item.albumYear}",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (isActive) ApplePalette.BrandRed else ApplePalette.VibrancyTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (idx < 3) {
                            HorizontalDivider(
                                color = ApplePalette.HairlineDark,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 80.dp, end = AppleRuler.BrowseGutter)
                            )
                        }
                    }
                }
            }

            // Albums & Singles Rail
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
                        items(artistTracks, key = { "artist_alb_${it.id}" }) { item ->
                            Column(
                                modifier = Modifier
                                    .width(152.dp)
                                    .clickable { onOpenAlbum(item.id) }
                            ) {
                                EditorialArtwork(
                                    track = item,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier.size(152.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = item.album,
                                    color = ApplePalette.VibrancyPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.albumYear} · ${item.badgeLabel}",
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

            // About Artist Card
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

        // Fixed Top Bar
        DetailTopBar(
            title = artistName,
            titleAlpha = topBarTitleAlpha,
            onBack = onBack,
            onMore = { onOpenAlbum(heroTrack.id) }
        )
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    titleAlpha: Float,
    onBack: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to ApplePalette.TopNavScrim.copy(alpha = 0.85f + 0.15f * titleAlpha),
                    0.78f to ApplePalette.BottomScrimMid.copy(alpha = 0.55f + 0.45f * titleAlpha),
                    1.0f to Color.Transparent
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(AppleRuler.ActionCircleTouchTarget)
                .clip(CircleShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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
                .alpha(titleAlpha)
        )

        Box(
            modifier = Modifier
                .size(AppleRuler.ActionCircleTouchTarget)
                .clip(CircleShape)
                .clickable { onMore() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ApplePalette.SolidPillDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share",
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
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ApplePalette.ActionButtonBg)
            .clickable { onClick() },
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
