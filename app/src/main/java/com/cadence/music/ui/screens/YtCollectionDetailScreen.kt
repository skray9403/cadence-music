package com.cadence.music.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.ui.components.rememberPearArtworkPalette
import com.cadence.music.ui.theme.tactilePress

@Composable
fun YtCollectionDetailScreen(
    detail: YtCollectionDetail,
    isLoading: Boolean,
    activeTrackId: Long?,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit,
    onOpenSubCollection: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit = {},
) {
    val context = LocalContext.current
    val isArtist = detail.type.equals("ARTIST", ignoreCase = true)
    val palette = rememberPearArtworkPalette(detail.artUri, "slate")
    val ambientBg = remember(palette.bottom, palette.top) {
        lerp(lerp(palette.bottom, palette.top, 0.22f), Color(0xFF0A0D12), 0.34f)
    }
    var savedToLibrary by remember(detail.browseId) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInsetPadding + 36.dp),
        ) {
            // Full-bleed Apple Music-style edge-to-edge hero (with Motion Poster when available)
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.84f),
                ) {
                    if (!detail.artUri.isNullOrBlank()) {
                        AsyncImage(
                            model = detail.artUri,
                            contentDescription = detail.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(palette.top, ambientBg),
                                    ),
                                ),
                        )
                    }

                    if (!detail.motionPosterUrl.isNullOrBlank()) {
                        MotionPosterLayer(
                            url = detail.motionPosterUrl,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Seamless dissolve into the extracted ambient background color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.28f),
                                    0.18f to Color.Transparent,
                                    0.50f to Color.Transparent,
                                    0.72f to ambientBg.copy(alpha = 0.58f),
                                    0.88f to ambientBg.copy(alpha = 0.92f),
                                    1.00f to ambientBg,
                                ),
                            ),
                    )

                    // Overlaid centered Title + Artist/Subtitle + Metadata at the bottom of the hero
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                lineHeight = 28.sp,
                                letterSpacing = (-0.4).sp,
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = detail.subtitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 16.sp,
                                ),
                                color = Color.White.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val metaLine = detail.meta?.takeIf { it.isNotBlank() }
                            ?: if (detail.tracks.isNotEmpty() && !isArtist) "${detail.tracks.size} songs" else null
                        if (!metaLine.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = Color.White.copy(alpha = 0.64f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Apple Music Action Row: [Shuffle circle]  [Wide White Play Pill]  [+ Add circle]
            item(key = "actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .tactilePress(0.92f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(enabled = detail.tracks.isNotEmpty()) {
                                val shuffled = detail.tracks.shuffled()
                                onPlayTracks(shuffled, shuffled.first())
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .width(172.dp)
                            .height(48.dp)
                            .tactilePress(0.95f)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(enabled = detail.tracks.isNotEmpty()) {
                                onPlayTracks(detail.tracks, detail.tracks.first())
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ambientBg,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Play",
                            color = ambientBg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .tactilePress(0.92f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { savedToLibrary = !savedToLibrary },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (savedToLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (savedToLibrary) "Added" else "Add to library",
                            tint = Color.White,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.14f),
                )
            }

            if (isLoading && detail.tracks.isEmpty()) {
                item(key = "loading") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // Clean hairline tracklist directly below the hero (no "Tracks" label for albums; subtle "Top Songs" only on Artist pages)
            if (isArtist && detail.tracks.isNotEmpty()) {
                item(key = "topSongsHeader") {
                    Text(
                        text = "Top Songs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                    )
                }
            }

            itemsIndexed(
                items = detail.tracks,
                key = { idx, t -> "${t.id}_$idx" },
            ) { index, track ->
                val isActive = track.id == activeTrackId
                var menuOpen by remember { mutableStateOf(false) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayTracks(detail.tracks, track) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isArtist) {
                            AsyncImage(
                                model = track.artUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )
                            Spacer(Modifier.width(14.dp))
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                ),
                                color = if (isActive) Color.White else Color.White.copy(alpha = 0.56f),
                                modifier = Modifier.width(28.dp),
                                textAlign = TextAlign.Start,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 15.5.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val showSubtitle = isArtist || detail.type.equals("PLAYLIST", ignoreCase = true) ||
                                !track.artist.equals(detail.subtitle, ignoreCase = true)
                            if (showSubtitle && track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = Color.White.copy(alpha = 0.62f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (track.durationMs > 0L) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatDetailDuration(track.durationMs),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.48f),
                            )
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { menuOpen = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "Track options",
                                    tint = Color.White.copy(alpha = 0.68f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                containerColor = lerp(ambientBg, Color(0xFF1E222A), 0.45f),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Play", color = Color.White) },
                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White.copy(alpha = 0.85f)) },
                                    onClick = {
                                        menuOpen = false
                                        onPlayTracks(detail.tracks, track)
                                    },
                                )
                                if (track.ytVideoId != null) {
                                    DropdownMenuItem(
                                        text = { Text("Download Offline", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.DownloadForOffline, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            menuOpen = false
                                            onDownloadTrack(track)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = if (isArtist) 80.dp else 48.dp, end = 20.dp),
                        thickness = 0.5.dp,
                        color = Color.White.copy(alpha = 0.11f),
                    )
                }
            }

            // Albums & Singles shelf (for Artist pages)
            if (detail.albums.isNotEmpty()) {
                item(key = "albumsHeader") {
                    Text(
                        text = "Albums & Singles",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item(key = "albumsShelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(detail.albums, key = { it.browseId }) { album ->
                            SubCollectionCard(
                                item = album,
                                onClick = { onOpenSubCollection(album.browseId) },
                            )
                        }
                    }
                }
            }
        }

        // Floating hazy Apple Music top chrome: [Back] ... [Share] [More]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .tactilePress(0.88f)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .tactilePress(0.88f)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.36f))
                        .clickable {
                            val shareText = buildString {
                                append(detail.title)
                                if (detail.subtitle.isNotBlank()) append(" — ${detail.subtitle}")
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        },
                                        "Share",
                                    ),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .tactilePress(0.88f)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.36f))
                        .clickable {
                            if (detail.tracks.isNotEmpty()) {
                                val shuffled = detail.tracks.shuffled()
                                onPlayTracks(shuffled, shuffled.first())
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SubCollectionCard(
    item: YtCollection,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .tactilePress(0.95f)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.artUri,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(142.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = Color.White.copy(alpha = 0.62f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatDetailDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "$min:${sec.toString().padStart(2, '0')}"
}
