package com.cadence.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.components.ArtworkThumb

private val SearchAppleRed = Color(0xFFFF2D55)
private val SearchFieldBg = Color(0xFF1C1C1E)
private val SearchDivider = Color(0xFF222226)

@Composable
fun SearchScreen(
    uiState: PlayerUiState,
    scrollConnection: NestedScrollConnection,
    bottomInsetPadding: Dp,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
) {
    val query = uiState.searchQuery
    val localResults = remember(uiState.tracks, query) {
        if (query.isBlank()) emptyList() else uiState.searchResults
    }
    val quickQueries = remember {
        listOf("Arijit Singh", "Metro Boomin", "The Weeknd", "Daft Punk", "AR Rahman", "Lofi")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .nestedScroll(scrollConnection)
            .statusBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomInsetPadding + 24.dp),
    ) {
        item(key = "header") {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    "Search",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.8).sp,
                    ),
                    color = Color.White,
                )
                Spacer(Modifier.height(12.dp))
                // Solid dark Apple/Pear search bar (zero glass borders)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SearchFieldBg)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "YouTube Music & Library",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                                color = Color.White.copy(alpha = 0.45f),
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = Color.White,
                                fontSize = 16.sp,
                            ),
                            cursorBrush = SolidColor(SearchAppleRed),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (uiState.isSearchingYt) {
                        CircularProgressIndicator(
                            color = SearchAppleRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (query.isNotEmpty()) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .clickable { onQueryChange("") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        if (query.isBlank()) {
            item(key = "quick-chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(quickQueries) { chip ->
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(SearchFieldBg)
                                .clickable { onQueryChange(chip) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                chip,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingYtHome && uiState.ytHomeTracks.isEmpty()) {
                item(key = "yt-loading") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            color = SearchAppleRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Loading YouTube Music picks…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            } else if (uiState.ytHomeTracks.isNotEmpty()) {
                item(key = "yt-picks-title") {
                    Text(
                        "YouTube Music Picks",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = (-0.4).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
                items(uiState.ytHomeTracks, key = { "pick-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        } else {
            if (uiState.ytSearchResults.isNotEmpty()) {
                item(key = "yt-results-header") {
                    Text(
                        "YouTube Music",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                    )
                }
                items(uiState.ytSearchResults, key = { "yt-${it.ytVideoId ?: it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            } else if (!uiState.isSearchingYt && query.trim().length >= 2) {
                item(key = "yt-empty") {
                    Text(
                        "No YouTube Music results for \"$query\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                }
            }

            if (localResults.isNotEmpty()) {
                item(key = "local-results-header") {
                    Text(
                        "In Your Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(localResults, key = { "local-${it.id}" }) { track ->
                    SearchTrackRow(
                        track = track,
                        isActive = uiState.currentTrack?.id == track.id,
                        isDownloaded = track.ytVideoId != null && track.ytVideoId in uiState.downloadedVideoIds,
                        downloadProgress = track.ytVideoId?.let { uiState.downloadProgress[it] },
                        onDownload = { onDownloadTrack(track) },
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        }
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
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = track.title,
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
                    color = if (isActive) SearchAppleRed else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.ytVideoId != null) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SearchAppleRed.copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                "YT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = SearchAppleRed,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (track.formattedDuration.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    track.formattedDuration,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White.copy(alpha = 0.45f),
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
                                color = SearchAppleRed,
                                trackColor = Color.White.copy(alpha = 0.16f),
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
                        IconButton(
                            onClick = onDownload,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "Download offline",
                                tint = Color.White.copy(alpha = 0.65f),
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
                    tint = SearchAppleRed,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 82.dp, end = 20.dp),
            thickness = 0.5.dp,
            color = SearchDivider,
        )
    }
}
