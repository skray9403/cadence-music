package com.cadence.music.ui.screens

import com.cadence.music.ui.theme.CadenceTokens
import com.cadence.music.ui.theme.m3eSegmentedItemShape

import com.cadence.music.catalog.AppleMusicMatcher

import androidx.compose.ui.graphics.painter.Painter
import androidx.activity.compose.BackHandler

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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

internal val LocalAlbumSearchActiveReporter = compositionLocalOf<((Boolean) -> Unit)?> { null }

@OptIn(ExperimentalMaterial3Api::class)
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
    isPinned: Boolean = false,
    onTogglePin: (YtCollection) -> Unit = {},
) {
    val context = LocalContext.current
    val isArtist = detail.type.equals("ARTIST", ignoreCase = true)
    val effectiveArtUri = detail.upgradedArtUri ?: detail.artUri
    val palette = rememberPearArtworkPalette(effectiveArtUri, "slate")
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val targetAmbientBg = remember(palette.bottom, palette.top, palette.tint, isDarkTheme) {
        val baseTint = lerp(palette.bottom, palette.top, 0.38f)
        val raw = if (palette.tint != Color.White) lerp(baseTint, palette.tint, 0.16f) else baseTint
        val lum = raw.luminance()
        if (isDarkTheme) {
            // Preserve true black (#000000) only for actual black-background covers; avoid snapping loading placeholder to black
            when {
                palette.bottom == Color.Black -> Color.Black
                lum > 0.065f -> {
                    val scale = (0.062f / lum.coerceAtLeast(0.062f)).coerceIn(0.28f, 0.72f)
                    Color(
                        red = (raw.red * scale).coerceIn(0f, 1f),
                        green = (raw.green * scale).coerceIn(0f, 1f),
                        blue = (raw.blue * scale).coerceIn(0f, 1f),
                        alpha = 1f,
                    )
                }
                else -> raw
            }
        } else {
            // Apple Music Light Mode: avoid low-contrast middle band (Y in 0.27..0.62)
            when {
                lum > 0.44f -> lerp(raw, Color(0xFFF4F1F5), 0.42f) // push light pastels into clean black-ink zone (Y >= 0.68)
                lum > 0.26f -> lerp(raw, Color(0xFF1A1820), 0.32f) // deepen mid-tones into crisp white-ink zone
                else -> raw
            }
        }
    }
    val ambientBg by animateColorAsState(
        targetValue = targetAmbientBg,
        animationSpec = tween(360),
        label = "albumAmbientBg",
    )
    val useBlackInk = !isDarkTheme && ambientBg.luminance() > 0.45f
    val primaryInk = if (useBlackInk) Color.Black else Color.White
    val secondaryInk = if (useBlackInk) Color.Black.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.90f)
    val tertiaryInk = if (useBlackInk) Color.Black.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.84f)
    val actionCircleBg = if (useBlackInk) Color.Black.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.09f)
    val actionCirclePressed = if (useBlackInk) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.20f)
    val playPillBg = if (useBlackInk) Color.Black else Color.White
    val playPillFg = if (useBlackInk) Color.White else ambientBg
    var savedToLibrary by remember(detail.browseId, isPinned) { mutableStateOf(isPinned) }
    var showListSearch by rememberSaveable(detail.browseId) { mutableStateOf(false) }
    val albumSearchReporter = LocalAlbumSearchActiveReporter.current
    LaunchedEffect(showListSearch, albumSearchReporter) {
        albumSearchReporter?.invoke(showListSearch)
    }
    DisposableEffect(albumSearchReporter) {
        onDispose { albumSearchReporter?.invoke(false) }
    }
    var listFilter by rememberSaveable(detail.browseId) { mutableStateOf("") }
    var sortMode by rememberSaveable(detail.browseId) { mutableStateOf(0) } // 0 = Default, 1 = Title A-Z, 2 = Duration
    val displayTracks = remember(detail.tracks, listFilter, sortMode) {
        val filtered = if (listFilter.isBlank()) {
            detail.tracks
        } else {
            val q = listFilter.trim()
            detail.tracks.filter {
                it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
            }
        }
        when (sortMode) {
            1 -> filtered.sortedBy { it.title.lowercase() }
            2 -> filtered.sortedBy { it.durationMs }
            else -> filtered
        }
    }
    var sheetTrack by remember { mutableStateOf<Track?>(null) }
    var showArtistInfoSheet by remember { mutableStateOf(false) }
    var stableHeroPainter by remember(detail.browseId) { mutableStateOf<Painter?>(null) }

    val listState = rememberLazyListState()
    val scrollFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else ((listState.firstVisibleItemScrollOffset - 220f) / 420f).coerceIn(0f, 1f)
        }
    }
    val scrollBlurDp = (scrollFraction * 44f).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientBg),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomInsetPadding + 68.dp),
        ) {
            item(key = "hero") {
                val hasFullBleedHero = isArtist || !detail.motionPosterUrl.isNullOrBlank()
                if (!hasFullBleedHero) {
                    // Apple Music static album/playlist layout: centered 1:1 floating square cover
                    // below the top bar so baked-in cover typography never collides with the status bar or title.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to lerp(palette.top, ambientBg, 0.42f),
                                    0.72f to ambientBg,
                                    1.00f to ambientBg,
                                ),
                            )
                            .statusBarsPadding()
                            .padding(top = 64.dp, bottom = 12.dp, start = 24.dp, end = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val coverShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .size(248.dp)
                                .graphicsLayer {
                                    alpha = (1f - scrollFraction).coerceIn(0f, 1f)
                                }
                                .then(
                                    if (scrollBlurDp > 0.5.dp) {
                                        Modifier.blur(scrollBlurDp, BlurredEdgeTreatment.Unbounded)
                                    } else {
                                        Modifier
                                    },
                                )
                                .shadow(
                                    elevation = 22.dp,
                                    shape = coverShape,
                                    ambientColor = Color.Black.copy(alpha = 0.45f),
                                    spotColor = Color.Black.copy(alpha = 0.55f),
                                )
                                .clip(coverShape)
                                .background(palette.top),
                        ) {
                            val squareArt = detail.upgradedArtUri?.takeIf { it.isNotBlank() }
                                ?: detail.artUri?.takeIf { it.isNotBlank() }
                            if (squareArt != null) {
                                AsyncImage(
                                    model = squareArt,
                                    contentDescription = detail.title,
                                    placeholder = stableHeroPainter,
                                    error = stableHeroPainter,
                                    onSuccess = { stableHeroPainter = it.painter },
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
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                lineHeight = 28.sp,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = primaryInk,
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
                                color = secondaryInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val metaLine = detail.meta?.takeIf { it.isNotBlank() }
                            ?: if (detail.tracks.isNotEmpty()) "${detail.tracks.size} songs" else null
                        if (!metaLine.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = tertiaryInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.84f)
                        .clipToBounds(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = (1f - scrollFraction).coerceIn(0f, 1f)
                            }
                            .then(
                                if (scrollBlurDp > 0.5.dp) {
                                    Modifier.blur(scrollBlurDp, BlurredEdgeTreatment.Unbounded)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                    val motionPreviewUrl = remember(detail.motionPosterUrl) {
                        AppleMusicMatcher.cachedMotionPreviewUrl(detail.motionPosterUrl)
                    }
                    val heroArtUrl = motionPreviewUrl
                        ?: detail.upgradedArtUri?.takeIf { it.isNotBlank() }
                        ?: detail.artUri?.takeIf { it.isNotBlank() }
                    if (heroArtUrl != null) {
                        AsyncImage(
                            model = heroArtUrl,
                            contentDescription = detail.title,
                            placeholder = stableHeroPainter,
                            error = stableHeroPainter,
                            onSuccess = { stableHeroPainter = it.painter },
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

                    if (!detail.motionPosterUrl.isNullOrBlank()) {
                        MotionPosterLayer(
                            url = detail.motionPosterUrl,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    }

                    // Top protective status bar fade + seamless bottom dissolve into extracted ambient color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Black.copy(alpha = 0.24f),
                                    0.12f to Color.Transparent,
                                    0.66f to Color.Transparent,
                                    0.80f to ambientBg.copy(alpha = 0.56f),
                                    0.93f to ambientBg.copy(alpha = 0.94f),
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
                            color = primaryInk,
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
                                color = secondaryInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val metaLine = detail.meta?.takeIf { it.isNotBlank() }
                            ?: if (detail.tracks.isNotEmpty() && !isArtist) "${detail.tracks.size} songs" else null
                        if (!metaLine.isNullOrBlank() && !isArtist) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = tertiaryInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isArtist) {
                            Spacer(Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                M3eMorphButton(
                                    onClick = { showArtistInfoSheet = true },
                                    restCorner = 23.dp,
                                    pressedCorner = 12.dp,
                                    containerColor = Color.Black.copy(alpha = 0.36f),
                                    pressedContainerColor = Color.Black.copy(alpha = 0.54f),
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Icon(Icons.Rounded.Info, "Artist Info", tint = Color.White, modifier = Modifier.size(21.dp))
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
                                    onClick = {
                                        savedToLibrary = !savedToLibrary
                                        onTogglePin(
                                            YtCollection(
                                                browseId = detail.browseId,
                                                title = detail.title,
                                                subtitle = detail.subtitle,
                                                artUri = detail.upgradedArtUri ?: detail.artUri,
                                                type = detail.type,
                                            ),
                                        )
                                    },
                                    active = savedToLibrary,
                                    restCorner = 23.dp,
                                    pressedCorner = 12.dp,
                                    activeCorner = 14.dp,
                                    containerColor = Color.Black.copy(alpha = 0.36f),
                                    pressedContainerColor = Color.Black.copy(alpha = 0.54f),
                                    activeContainerColor = Color.White.copy(alpha = 0.28f),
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
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
                            }
            }

            item(key = "actions") {
                if (isArtist) {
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
                                    text = "Featured release",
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
                                modifier = Modifier.size(CadenceTokens.CompactRowActionSize),
                            ) {
                                Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(22.dp))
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
                            containerColor = actionCircleBg,
                            pressedContainerColor = actionCirclePressed,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = primaryInk, modifier = Modifier.size(22.dp))
                        }

                        val playPrimary = playPillBg
                        val playOnPrimary = playPillFg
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
                            onClick = {
                                savedToLibrary = !savedToLibrary
                                onTogglePin(
                                    YtCollection(
                                        browseId = detail.browseId,
                                        title = detail.title,
                                        subtitle = detail.subtitle,
                                        artUri = detail.upgradedArtUri ?: detail.artUri,
                                        type = detail.type,
                                    ),
                                )
                            },
                            active = savedToLibrary,
                            restCorner = 24.dp,
                            pressedCorner = 12.dp,
                            activeCorner = 14.dp,
                            containerColor = actionCircleBg,
                            pressedContainerColor = actionCirclePressed,
                            activeContainerColor = actionCirclePressed,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (savedToLibrary || detail.subtitle.contains("Private", ignoreCase = true)) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (savedToLibrary || detail.subtitle.contains("Private", ignoreCase = true)) "In your library" else "Add to library",
                                tint = primaryInk,
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (isLoading && detail.tracks.isEmpty()) {
                item(key = "loading") {
                    val shimmerTransition = rememberInfiniteTransition(label = "collectionSkeleton")
                    val shimmerShift by shimmerTransition.animateFloat(
                        initialValue = -320f,
                        targetValue = 980f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "collectionSkeletonShift",
                    )
                    val shimmerBrush = Brush.linearGradient(
                        colors = listOf(
                            primaryInk.copy(alpha = 0.06f),
                            primaryInk.copy(alpha = 0.16f),
                            primaryInk.copy(alpha = 0.06f),
                        ),
                        start = androidx.compose.ui.geometry.Offset(shimmerShift, 0f),
                        end = androidx.compose.ui.geometry.Offset(shimmerShift + 300f, 110f),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val titleFractions = listOf(0.68f, 0.54f, 0.76f, 0.60f, 0.72f, 0.50f, 0.66f)
                        titleFractions.forEach { frac ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(shimmerBrush),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(shimmerBrush),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((frac * 0.62f).coerceAtLeast(0.28f))
                                            .height(11.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(shimmerBrush),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(shimmerBrush),
                                )
                            }
                        }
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
                            text = "Top songs",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            ),
                            color = primaryInk,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = secondaryInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            if (detail.tracks.size > 3) {
                item(key = "listSearchSortBar") {
                    // In-list search & sort floating pill controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (listFilter.isNotBlank()) {
                                Text(
                                    text = "${displayTracks.size} matching",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondaryInk,
                                )
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = actionCircleBg,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showListSearch = !showListSearch; if (!showListSearch) listFilter = "" }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (showListSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                            contentDescription = "Search this list",
                                            tint = primaryInk,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Search",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = primaryInk,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { sortMode = (sortMode + 1) % 3 }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapVert,
                                            contentDescription = "Sort songs",
                                            tint = primaryInk,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = when (sortMode) {
                                                1 -> "A–Z"
                                                2 -> "Length"
                                                else -> "Default"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = primaryInk,
                                        )
                                    }
                                }
                            }
                        }

                    }
                }
            }

            itemsIndexed(
                items = displayTracks,
                key = { idx, t -> "${t.id}_$idx" },
                contentType = { _, _ -> "collection_track" },
            ) { index, track ->
                val isActive = track.id == activeTrackId
                val rowShape = m3eSegmentedItemShape(index = index, count = displayTracks.size)
                val rowBg = if (isActive) actionCirclePressed else actionCircleBg

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = CadenceTokens.ListHorizontalInset,
                            end = CadenceTokens.ListHorizontalInset,
                            top = if (index > 0) CadenceTokens.SegmentedGap else 0.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePress(0.98f)
                            .clip(rowShape)
                            .background(rowBg)
                            .clickable { onPlayTracks(detail.tracks, track) }
                            .padding(
                                start = CadenceTokens.CompactRowStartPadding,
                                end = CadenceTokens.CompactRowEndPadding,
                                top = CadenceTokens.CompactRowVerticalPadding,
                                bottom = CadenceTokens.CompactRowVerticalPadding,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isArtist) {
                            AsyncImage(
                                model = track.artUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(CadenceTokens.ArtistThumbSize)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(actionCircleBg),
                            )
                            Spacer(Modifier.width(12.dp))
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                ),
                                color = if (isActive) primaryInk else tertiaryInk,
                                modifier = Modifier.width(26.dp),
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
                                color = primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val showSubtitle = isArtist || detail.type.equals("PLAYLIST", ignoreCase = true) ||
                                !track.artist.equals(detail.subtitle, ignoreCase = true)
                            if (showSubtitle && track.artist.isNotBlank()) {
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = secondaryInk,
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
                                color = tertiaryInk,
                            )
                        }
                        M3eMorphButton(
                            onClick = { sheetTrack = track },
                            restCorner = 22.dp,
                            pressedCorner = 10.dp,
                            containerColor = Color.Transparent,
                            pressedContainerColor = actionCirclePressed,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "Track options",
                                tint = secondaryInk,
                                modifier = Modifier.size(19.dp),
                            )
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
                        color = primaryInk,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item(key = "albumsShelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(detail.albums, key = { it.browseId }, contentType = { "sub_album_card" }) { album ->
                            CompositionLocalProvider(LocalContentColor provides primaryInk) {
                                SubCollectionCard(
                                    item = album,
                                    onClick = { onOpenSubCollection(album.browseId) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apple Music 96dp top-edge progressive vertical fade scrim behind Back/Share/Download controls
        val topScrimAlpha = (0.24f + scrollFraction * 0.76f).coerceIn(0.24f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(
                        0.00f to ambientBg.copy(alpha = topScrimAlpha),
                        0.58f to ambientBg.copy(alpha = topScrimAlpha * 0.70f),
                        1.00f to Color.Transparent,
                    ),
                ),
        )

        // Adaptive Apple Music / M3E top bar: light frosted pill with black icons on Light Mode pastels, dark album-tinted pill with white icons otherwise
        val topPillBg = remember(palette.tint, ambientBg, useBlackInk) {
            if (useBlackInk) {
                lerp(ambientBg, Color.White, 0.58f).copy(alpha = 0.86f)
            } else {
                val tinted = lerp(ambientBg, palette.tint, 0.24f)
                val safeDark = if (tinted.luminance() > 0.14f) lerp(tinted, Color(0xFF0E1015), 0.52f) else tinted
                safeDark.copy(alpha = 0.90f)
            }
        }
        val topPillFg = primaryInk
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
        if (showArtistInfoSheet) {
            ModalBottomSheet(
                onDismissRequest = { showArtistInfoSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (detail.subtitle.isNotBlank()) {
                        Text(
                            text = detail.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                    Text(
                        text = "${detail.tracks.size} top songs · ${detail.albums.size} releases",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "High-resolution artwork and metadata matched automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        sheetTrack?.let { selected ->
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val sheetBg = remember(ambientBg) {
                val base = lerp(ambientBg, Color(0xFF14161D), 0.48f)
                if (base.luminance() > 0.16f) lerp(base, Color(0xFF12141A), 0.45f) else base
            }
            val segBg = Color.White.copy(alpha = 0.09f)
            ModalBottomSheet(
                onDismissRequest = { sheetTrack = null },
                sheetState = sheetState,
                containerColor = sheetBg,
                contentColor = Color.White,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AsyncImage(
                            model = selected.artUri ?: effectiveArtUri,
                            contentDescription = selected.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.10f)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = selected.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = selected.artist.ifBlank { detail.subtitle },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    val actions = buildList {
                        add(Triple(Icons.Rounded.PlayArrow, "Play now") {
                            sheetTrack = null
                            onPlayTracks(detail.tracks, selected)
                        })
                        if (selected.ytVideoId != null) {
                            add(Triple(Icons.Rounded.DownloadForOffline, "Download offline") {
                                sheetTrack = null
                                onDownloadTrack(selected)
                            })
                        }
                        add(Triple(Icons.Rounded.Share, "Share track") {
                            sheetTrack = null
                            val shareText = "${selected.title} — ${selected.artist.ifBlank { detail.subtitle }}"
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
                        })
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        actions.forEachIndexed { idx, (icon, label, action) ->
                            val itemShape = when {
                                actions.size == 1 -> RoundedCornerShape(20.dp)
                                idx == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                                idx == actions.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(6.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(itemShape)
                                    .background(segBg)
                                    .clickable { action() }
                                    .padding(horizontal = 16.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Album-tinted bottom fade behind the floating dock (zero hard clash with track rows)
        if (!showListSearch) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.28f to ambientBg.copy(alpha = 0.24f),
                            0.58f to ambientBg.copy(alpha = 0.68f),
                            0.84f to ambientBg.copy(alpha = 0.92f),
                            1.00f to ambientBg,
                        ),
                    )
                    .navigationBarsPadding()
                    .height(108.dp),
            )
        } else {
            // Unified M3E floating in-album search bar anchored cleanly above the keyboard
            val albumSearchFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { albumSearchFocus.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to ambientBg.copy(alpha = 0.72f),
                            1.0f to ambientBg.copy(alpha = 0.96f),
                        ),
                    )
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(lerp(ambientBg, primaryInk, 0.14f))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    M3eMorphButton(
                        onClick = {
                            showListSearch = false
                            listFilter = ""
                        },
                        restCorner = 20.dp,
                        pressedCorner = 12.dp,
                        containerColor = actionCircleBg,
                        pressedContainerColor = actionCirclePressed,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close search",
                            tint = primaryInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (listFilter.isEmpty()) {
                            Text(
                                text = "Search in ${detail.title}…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tertiaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = listFilter,
                            onValueChange = { listFilter = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = primaryInk),
                            cursorBrush = SolidColor(primaryInk),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(albumSearchFocus),
                        )
                    }
                    if (listFilter.isNotEmpty()) {
                        M3eMorphButton(
                            onClick = { listFilter = "" },
                            restCorner = 18.dp,
                            pressedCorner = 10.dp,
                            containerColor = actionCircleBg,
                            pressedContainerColor = actionCirclePressed,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = primaryInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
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
    val primaryInk = LocalContentColor.current
    val secondaryInk = if (primaryInk == Color.Black) Color.Black.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.90f)
    val placeholderBg = primaryInk.copy(alpha = 0.09f)
    Column(
        modifier = Modifier
            .width(168.dp)
            .tactilePress(0.95f)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.artUri,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(168.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(placeholderBg),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
            ),
            color = primaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = secondaryInk,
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
