package com.cadence.music.ui.screens

import android.content.Intent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.ui.components.rememberPearArtworkPalette
import com.cadence.music.ui.theme.M3eMorphButton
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
    val effectiveArtUri = detail.upgradedArtUri ?: detail.artUri
    val palette = rememberPearArtworkPalette(effectiveArtUri, "slate")
    val ambientBg = remember(palette.bottom, palette.top) {
        lerp(lerp(palette.bottom, palette.top, 0.22f), Color(0xFF0A0D12), 0.34f)
    }
    var savedToLibrary by remember(detail.browseId) { mutableStateOf(false) }
    var upgradedLoaded by remember(detail.upgradedArtUri) { mutableStateOf(false) }
    val upgradedAlpha by animateFloatAsState(
        targetValue = if (upgradedLoaded && !detail.upgradedArtUri.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(360),
        label = "upgradedArtFade",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInsetPadding + 36.dp),
        ) {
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
                                .background(Brush.verticalGradient(listOf(palette.top, ambientBg))),
                        )
                    }

                    // Crossfade curated Apple Music portrait/hi-res art over base art — NEVER blanks out!
                    if (!detail.upgradedArtUri.isNullOrBlank()) {
                        AsyncImage(
                            model = detail.upgradedArtUri,
                            contentDescription = detail.title,
                            contentScale = ContentScale.Crop,
                            onSuccess = { upgradedLoaded = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = upgradedAlpha },
                        )
                    }

                    if (!detail.motionPosterUrl.isNullOrBlank()) {
                        MotionPosterLayer(
                            url = detail.motionPosterUrl,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Top protective status bar fade + seamless bottom dissolve into extracted ambient color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.30f),
                                    0.14f to Color.Transparent,
                                    0.48f to Color.Transparent,
                                    0.72f to ambientBg.copy(alpha = 0.60f),
                                    0.88f to ambientBg.copy(alpha = 0.94f),
                                    1.00f to ambientBg,
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isArtist) 30.sp else 23.sp,
                                lineHeight = if (isArtist) 34.sp else 28.sp,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!isArtist && detail.subtitle.isNotBlank()) {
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

            item(key = "actions") {
                if (isArtist) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        M3eMorphButton(
                            onClick = {
                                if (detail.tracks.isNotEmpty()) {
                                    val shuffled = detail.tracks.shuffled()
                                    onPlayTracks(shuffled, shuffled.first())
                                }
                            },
                            enabled = detail.tracks.isNotEmpty(),
                            restCorner = 23.dp,
                            pressedCorner = 12.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(46.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle Artist", tint = Color.White, modifier = Modifier.size(21.dp))
                        }

                        M3eMorphButton(
                            onClick = {
                                if (detail.tracks.isNotEmpty()) {
                                    onPlayTracks(detail.tracks, detail.tracks.first())
                                }
                            },
                            enabled = detail.tracks.isNotEmpty(),
                            restCorner = 32.dp,
                            pressedCorner = 18.dp,
                            containerColor = Color.White,
                            pressedContainerColor = Color.White.copy(alpha = 0.88f),
                            pressedScale = 0.91f,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Play", tint = ambientBg, modifier = Modifier.size(34.dp))
                        }

                        M3eMorphButton(
                            onClick = { savedToLibrary = !savedToLibrary },
                            active = savedToLibrary,
                            restCorner = 23.dp,
                            pressedCorner = 12.dp,
                            activeCorner = 14.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            activeContainerColor = Color.White.copy(alpha = 0.26f),
                            modifier = Modifier.size(46.dp),
                        ) {
                            Icon(
                                if (savedToLibrary) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite Artist",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    val featured = detail.albums.firstOrNull()
                    if (featured != null) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .tactilePress(0.97f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onOpenSubCollection(featured.browseId) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = featured.artUri,
                                contentDescription = featured.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Featured Release",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.60f),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = featured.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = featured.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.64f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            M3eMorphButton(
                                onClick = { onOpenSubCollection(featured.browseId) },
                                restCorner = 18.dp,
                                pressedCorner = 10.dp,
                                containerColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Add, "Open release", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        M3eMorphButton(
                            onClick = {
                                if (detail.tracks.isNotEmpty()) {
                                    val shuffled = detail.tracks.shuffled()
                                    onPlayTracks(shuffled, shuffled.first())
                                }
                            },
                            enabled = detail.tracks.isNotEmpty(),
                            restCorner = 24.dp,
                            pressedCorner = 12.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(22.dp))
                        }

                        val playPrimary = MaterialTheme.colorScheme.primary
                        val playOnPrimary = MaterialTheme.colorScheme.onPrimary
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .width(156.dp)
                                .tactilePress(0.95f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(playPrimary)
                                .clickable(enabled = detail.tracks.isNotEmpty()) {
                                    if (detail.tracks.isNotEmpty()) {
                                        onPlayTracks(detail.tracks, detail.tracks.first())
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = playOnPrimary, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play", color = playOnPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        M3eMorphButton(
                            onClick = { savedToLibrary = !savedToLibrary },
                            active = savedToLibrary,
                            restCorner = 23.dp,
                            pressedCorner = 12.dp,
                            activeCorner = 14.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            activeContainerColor = Color.White.copy(alpha = 0.26f),
                            modifier = Modifier.size(46.dp),
                        ) {
                            Icon(
                                if (savedToLibrary) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite Artist",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }

                    val featured = detail.albums.firstOrNull()
                    if (featured != null) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .tactilePress(0.97f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onOpenSubCollection(featured.browseId) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = featured.artUri,
                                contentDescription = featured.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Featured Release",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.60f),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = featured.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = featured.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.64f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            M3eMorphButton(
                                onClick = { onOpenSubCollection(featured.browseId) },
                                restCorner = 18.dp,
                                pressedCorner = 10.dp,
                                containerColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Add, "Open release", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        M3eMorphButton(
                            onClick = {
                                if (detail.tracks.isNotEmpty()) {
                                    val shuffled = detail.tracks.shuffled()
                                    onPlayTracks(shuffled, shuffled.first())
                                }
                            },
                            enabled = detail.tracks.isNotEmpty(),
                            restCorner = 24.dp,
                            pressedCorner = 12.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = Color.White, modifier = Modifier.size(22.dp))
                        }

                        var splitMenuOpen by remember { mutableStateOf(false) }
                        val chevronRot by animateFloatAsState(
                            targetValue = if (splitMenuOpen) 180f else 0f,
                            label = "splitChevron",
                        )
                        val chevronStartCorner by animateDpAsState(
                            targetValue = if (splitMenuOpen) 24.dp else 6.dp,
                            label = "splitChevronCorner",
                        )
                        val splitPrimary = MaterialTheme.colorScheme.primary
                        val splitOnPrimary = MaterialTheme.colorScheme.onPrimary
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .width(126.dp)
                                    .tactilePress(0.95f)
                                    .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                                    .background(splitPrimary)
                                    .clickable(enabled = detail.tracks.isNotEmpty()) {
                                        if (detail.tracks.isNotEmpty()) {
                                            onPlayTracks(detail.tracks, detail.tracks.first())
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = splitOnPrimary, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", color = splitOnPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                            Box {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .width(44.dp)
                                        .tactilePress(0.94f)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = chevronStartCorner,
                                                bottomStart = chevronStartCorner,
                                                topEnd = 24.dp,
                                                bottomEnd = 24.dp,
                                            )
                                        )
                                        .background(splitPrimary)
                                        .clickable(enabled = detail.tracks.isNotEmpty()) {
                                            splitMenuOpen = !splitMenuOpen
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "More play options",
                                        tint = splitOnPrimary,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer { rotationZ = chevronRot },
                                    )
                                }
                                DropdownMenu(
                                    expanded = splitMenuOpen,
                                    onDismissRequest = { splitMenuOpen = false },
                                    offset = DpOffset(x = 0.dp, y = 8.dp),
                                    shape = RoundedCornerShape(22.dp),
                                    containerColor = lerp(ambientBg, Color(0xFF1D2028), 0.42f),
                                    tonalElevation = 6.dp,
                                    shadowElevation = 12.dp,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                ) {
                                    DropdownMenuItem(
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Shuffle,
                                                contentDescription = null,
                                                tint = splitPrimary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        },
                                        text = {
                                            Text(
                                                "Shuffle",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color.White,
                                            )
                                        },
                                        onClick = {
                                            splitMenuOpen = false
                                            if (detail.tracks.isNotEmpty()) {
                                                val shuffled = detail.tracks.shuffled()
                                                onPlayTracks(shuffled, shuffled.first())
                                            }
                                        },
                                    )
                                    DropdownMenuItem(
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.DownloadForOffline,
                                                contentDescription = null,
                                                tint = splitPrimary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        },
                                        text = {
                                            Text(
                                                "Download all",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color.White,
                                            )
                                        },
                                        onClick = {
                                            splitMenuOpen = false
                                            detail.tracks.forEach { onDownloadTrack(it) }
                                        },
                                    )
                                }
                            }
                        }

                        M3eMorphButton(
                            onClick = { savedToLibrary = !savedToLibrary },
                            active = savedToLibrary,
                            restCorner = 24.dp,
                            pressedCorner = 12.dp,
                            activeCorner = 14.dp,
                            containerColor = Color.White.copy(alpha = 0.14f),
                            pressedContainerColor = Color.White.copy(alpha = 0.28f),
                            activeContainerColor = Color.White.copy(alpha = 0.26f),
                            modifier = Modifier.size(48.dp),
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
                }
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

            if (isArtist && detail.tracks.isNotEmpty()) {
                item(key = "topSongsHeader") {
                    Row(
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Top Songs",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            ),
                            color = Color.White,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            itemsIndexed(
                items = detail.tracks,
                key = { idx, t -> "${t.id}_$idx" },
            ) { index, track ->
                val isActive = track.id == activeTrackId
                var menuOpen by remember { mutableStateOf(false) }
                val totalTracks = detail.tracks.size
                val rowShape = when {
                    totalTracks <= 1 -> RoundedCornerShape(20.dp)
                    index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    index == totalTracks - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                    else -> RoundedCornerShape(6.dp)
                }
                val rowBg = if (isActive) {
                    lerp(palette.tint, ambientBg, 0.55f).copy(alpha = 0.72f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (index == 0) 0.dp else 2.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePress(0.98f)
                            .clip(rowShape)
                            .background(rowBg)
                            .clickable { onPlayTracks(detail.tracks, track) }
                            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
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
                            M3eMorphButton(
                                onClick = { menuOpen = true },
                                restCorner = 22.dp,
                                pressedCorner = 10.dp,
                                containerColor = Color.Transparent,
                                pressedContainerColor = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp),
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
                                offset = DpOffset(x = 0.dp, y = 6.dp),
                                containerColor = lerp(ambientBg, Color(0xFF1D2028), 0.42f),
                                shape = RoundedCornerShape(22.dp),
                                tonalElevation = 6.dp,
                                shadowElevation = 12.dp,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                            ) {
                                DropdownMenuItem(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    text = {
                                        Text(
                                            "Play",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onPlayTracks(detail.tracks, track)
                                    },
                                )
                                if (track.ytVideoId != null) {
                                    DropdownMenuItem(
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        text = {
                                            Text(
                                                "Download offline",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color.White,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.DownloadForOffline,
                                                null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onDownloadTrack(track)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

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

        // Subtle top scrim for status bar legibility over bright/pastel covers
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.44f),
                            Color.Black.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        // Album-tinted M3E top bar: circular [Back] on left, connected [Download all | Share] pill cluster on right
        val topPillBg = remember(palette.tint, ambientBg) {
            lerp(palette.tint, ambientBg, 0.48f).copy(alpha = 0.90f)
        }
        val topPillFg = Color.White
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
                    .size(44.dp)
                    .tactilePress(0.92f)
                    .clip(CircleShape)
                    .background(topPillBg)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = topPillFg,
                    modifier = Modifier.size(20.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(48.dp)
                        .tactilePress(0.92f)
                        .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(topPillBg)
                        .clickable(enabled = detail.tracks.isNotEmpty()) {
                            detail.tracks.forEach { onDownloadTrack(it) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.DownloadForOffline,
                        contentDescription = "Download all",
                        tint = topPillFg,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(48.dp)
                        .tactilePress(0.92f)
                        .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp))
                        .background(topPillBg)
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
                        tint = topPillFg,
                        modifier = Modifier.size(19.dp),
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
