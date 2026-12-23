package com.cadence.music.appleui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Browse screens (Home, New, Radio, Library, Search) with:
 * - True collapsing top bar header that translates up and hides on scroll down
 * - Proper statusBarsPadding() and bottom content clearance (168dp)
 * - Scroll-hysteresis feed into the iOS 26 morphing bottom chrome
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
    onScrollCollapseSignal: (Float) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = AppleRuler.BrowseBottomPadding,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxHeaderOffsetPx = with(density) { 72.dp.toPx() }
    var headerOffsetPx by remember(selectedTab, isSearchActive) { mutableFloatStateOf(0f) }
    var searchQuery by remember { mutableStateOf("") }

    val nestedScrollConnection = remember(maxHeaderOffsetPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y // negative = scrolling down, positive = scrolling up
                headerOffsetPx = (headerOffsetPx + dy).coerceIn(-maxHeaderOffsetPx, 0f)
                onScrollCollapseSignal(-dy) // positive = scroll down -> collapse
                return Offset.Zero
            }
        }
    }

    val headerTitle = if (isSearchActive) "Search" else selectedTab.label
    val headerHiddenFraction by animateFloatAsState(
        targetValue = (-headerOffsetPx / maxHeaderOffsetPx).coerceIn(0f, 1f),
        animationSpec = AppleMotion.springSpec(1.0f, 0.24f),
        label = "header_hide_frac"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DarkBackground)
            .nestedScroll(nestedScrollConnection)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 112.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            if (isSearchActive) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Artists, Songs, Lyrics, and More", color = ApplePalette.VibrancyTertiary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = ApplePalette.VibrancySecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ApplePalette.DarkSurface,
                            unfocusedContainerColor = ApplePalette.DarkSurface,
                            focusedBorderColor = Color(0x33FFFFFF),
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = ApplePalette.VibrancyPrimary,
                            unfocusedTextColor = ApplePalette.VibrancyPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleRuler.BrowseGutter)
                    )
                }
                val filtered = tracks.filter {
                    searchQuery.isBlank() ||
                        it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artist.contains(searchQuery, ignoreCase = true) ||
                        it.genre.contains(searchQuery, ignoreCase = true)
                }
                items(filtered, key = { it.id }) { track ->
                    CompactTrackRow(
                        track = track,
                        isActive = track.id == currentTrack.id,
                        onClick = { onSelectTrack(track, true) }
                    )
                }
            } else {
                when (selectedTab) {
                    AppleNavTab.Home -> {
                        // Top Picks editorial hero carousel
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
                                        onClick = { onSelectTrack(track, true) }
                                    )
                                }
                            }
                        }

                        // Recently Played square carousel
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
                                        onClick = { onSelectTrack(track, false) }
                                    )
                                }
                            }
                        }

                        // New Releases in Atmos
                        item {
                            SectionHeader(title = "New Releases in Atmos", subtitle = "Curated by Apple Music Editors")
                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                tracks.forEachIndexed { idx, track ->
                                    CompactTrackRow(
                                        track = track,
                                        isActive = track.id == currentTrack.id,
                                        onClick = { onSelectTrack(track, true) }
                                    )
                                    if (idx < tracks.lastIndex) {
                                        HorizontalDivider(
                                            color = Color(0x14FFFFFF),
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
                                title = if (selectedTab == AppleNavTab.New) "Featured Releases" else "Live Radio Stations",
                                subtitle = if (selectedTab == AppleNavTab.New) "Handpicked in Lossless & Atmos" else "Apple Music 1 • Hits • Chill"
                            )
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(tracks, key = { "tab_${it.id}" }) { track ->
                                    FeaturedHeroCard(
                                        track = track,
                                        onClick = { onSelectTrack(track, true) }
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
                                        onClick = { onSelectTrack(track, true) }
                                    )
                                }
                            }
                        }
                    }

                    AppleNavTab.Library -> {
                        // Quick Appearance / Background Motion toggle card (Android version aware)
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
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = ApplePalette.BrandRed,
                                        modifier = Modifier.size(20.dp)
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
                                            text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • Pre-blurred backdrop drift",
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

                        item {
                            SectionHeader(title = "Recently Added", subtitle = "${tracks.size} Albums • Lossless")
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
                                                    .clickable { onSelectTrack(track, true) }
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
                                                    text = track.title,
                                                    color = ApplePalette.VibrancyPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = track.artist,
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

        // Collapsing Top Bar Header: translates up and hides cleanly on scroll down
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xF2000000),
                        0.72f to Color(0xCC000000),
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
                        0.82f to Color(0xCC0D0D0F),
                        1.0f to Color(0xF20D0D0F)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp)
        ) {
            Text(
                text = if (track.isFeaturedMotionPoster) "MOTION ARTWORK • ${track.badgeLabel.uppercase()}" else track.badgeLabel.uppercase(),
                color = track.warmPillTint,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = track.title,
                color = ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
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
            text = track.title,
            color = ApplePalette.VibrancyPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            color = ApplePalette.VibrancySecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactTrackRow(
    track: AppleTrack,
    isActive: Boolean,
    onClick: () -> Unit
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
            modifier = Modifier.size(50.dp)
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
                text = "${track.artist} • ${track.badgeLabel}",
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
