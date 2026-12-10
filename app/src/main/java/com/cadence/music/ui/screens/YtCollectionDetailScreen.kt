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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.theme.tactilePress

private val DetailAccent = Color(0xFFFF2D55)

@Composable
fun YtCollectionDetailScreen(
    detail: YtCollectionDetail,
    isLoading: Boolean,
    activeTrackId: Long?,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit,
    onOpenSubCollection: (String) -> Unit,
) {
    val isArtist = detail.type == "ARTIST"

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInsetPadding + 32.dp),
        ) {
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF24242A), Color(0xFF0E0E12), Color.Black),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(top = 8.dp, bottom = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .tactilePress(0.90f)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable(onClick = onBack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        ArtworkThumb(
                            artUri = detail.artUri,
                            paletteKey = "cobalt",
                            contentDescription = detail.title,
                            shape = if (isArtist) CircleShape else RoundedCornerShape(22.dp),
                            modifier = Modifier.size(if (isArtist) 176.dp else 210.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = detail.subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                color = DetailAccent,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!detail.meta.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = detail.meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.55f),
                                textAlign = TextAlign.Center,
                            )
                        }

                        if (detail.tracks.isNotEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .tactilePress(0.95f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(DetailAccent)
                                        .clickable { onPlayTracks(detail.tracks, detail.tracks.first()) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .tactilePress(0.95f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            val shuffled = detail.tracks.shuffled()
                                            onPlayTracks(shuffled, shuffled.first())
                                        },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading && detail.tracks.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = DetailAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }
                }
            }

            if (detail.tracks.isNotEmpty()) {
                item(key = "songs-title") {
                    Text(
                        if (isArtist) "Top Songs" else "Tracks",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
                itemsIndexed(detail.tracks, key = { idx, t -> "dt-$idx-${t.ytVideoId ?: t.id}" }) { idx, track ->
                    val active = activeTrackId == track.id
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tactilePress(0.98f)
                                .clickable { onPlayTracks(detail.tracks, track) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isArtist) {
                                ArtworkThumb(
                                    artUri = track.artUri,
                                    paletteKey = track.paletteKey,
                                    contentDescription = track.title,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(46.dp),
                                )
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (active) DetailAccent else Color.White.copy(alpha = 0.48f),
                                    modifier = Modifier.width(28.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                    ),
                                    color = if (active) DetailAccent else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    track.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = Color.White.copy(alpha = 0.58f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (track.formattedDuration.isNotEmpty()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    track.formattedDuration,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.45f),
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = if (isArtist) 78.dp else 60.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = Color.White.copy(alpha = 0.08f),
                        )
                    }
                }
            }

            if (detail.albums.isNotEmpty()) {
                item(key = "albums-title") {
                    Text(
                        "Albums & Singles",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                        color = Color.White,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
                    )
                }
                item(key = "albums-shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(detail.albums, key = { "sub-${it.browseId}" }) { alb ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .tactilePress(0.95f)
                                    .clickable { onOpenSubCollection(alb.browseId) },
                            ) {
                                ArtworkThumb(
                                    artUri = alb.artUri,
                                    paletteKey = "cobalt",
                                    contentDescription = alb.title,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(132.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    alb.title,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    alb.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = Color.White.copy(alpha = 0.55f),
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
}
