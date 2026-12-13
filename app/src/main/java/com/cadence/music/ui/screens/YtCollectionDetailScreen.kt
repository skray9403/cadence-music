package com.cadence.music.ui.screens
import androidx.activity.compose.BackHandler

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.luminance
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
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import com.cadence.music.download.LocalMusicDlActions
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.ui.components.rememberPearArtworkPalette
import com.cadence.music.ui.theme.CadenceTokens
import com.cadence.music.ui.theme.M3eMorphButton
import com.cadence.music.ui.theme.tactilePress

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
    val musicDl = LocalMusicDlActions.current
    val isArtist = detail.type.equals("ARTIST", ignoreCase = true)
    val effectiveArtUri = detail.upgradedArtUri ?: detail.artUri
    val palette = rememberPearArtworkPalette(effectiveArtUri, "slate")
    // Sample the true perimeter/sky edgeColor so center subjects (e.g. a pink dress on a blue sky)
    // never skew the backdrop hue into brown/plum.
    val isLightPalette = remember(palette.edgeColor, isArtist) {
        !isArtist && palette.edgeColor.luminance() > 0.48f
    }
    val ambientBg = remember(palette.edgeColor, isLightPalette) {
        if (isLightPalette) {
            // Luminous pastel album backdrop (e.g. Lover) — pure soft tint with zero charcoal crush
            lerp(palette.edgeColor, Color.White, 0.18f)
        } else {
            // Preserve the exact perimeter/sky hue at balanced Apple Music mid-tone brightness
            // (white ink legible, sky stays cool slate-blue instead of dark brown/charcoal)
            val hsv = FloatArray(3)
            AndroidColor.RGBToHSV(
                (palette.edgeColor.red * 255f).toInt().coerceIn(0, 255),
                (palette.edgeColor.green * 255f).toInt().coerceIn(0, 255),
                (palette.edgeColor.blue * 255f).toInt().coerceIn(0, 255),
                hsv,
            )
            hsv[1] = hsv[1].coerceIn(0.12f, 0.62f)
            hsv[2] = if (palette.edgeColor.luminance() > 0.22f) {
                hsv[2].coerceIn(0.36f, 0.48f)
            } else {
                hsv[2].coerceIn(0.18f, 0.34f)
            }
            Color(AndroidColor.HSVToColor(hsv))
        }
    }
    val primaryInk = if (isLightPalette) Color(0xFF141218) else Color.White
    val secondaryInk = if (isLightPalette) Color(0xFF141218).copy(alpha = 0.76f) else Color.White.copy(alpha = 0.86f)
    val tertiaryInk = if (isLightPalette) Color(0xFF141218).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.62f)
    val subtleSurface = if (isLightPalette) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.14f)
    val subtleSurfacePressed = if (isLightPalette) Color.Black.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.26f)
    val trackCardBg = if (isLightPalette) Color.Black.copy(alpha = 0.048f) else Color.White.copy(alpha = 0.085f)
    val trackCardActiveBg = if (isLightPalette) Color.Black.copy(alpha = 0.105f) else Color.White.copy(alpha = 0.19f)
    var savedToLibrary by remember(detail.browseId, isPinned) { mutableStateOf(isPinned) }
    var sheetTrack by remember { mutableStateOf<Track?>(null) }
    var showArtistInfoSheet by remember { mutableStateOf(false) }
    var upgradedLoaded by remember(detail.upgradedArtUri) { mutableStateOf(false) }
    val upgradedAlpha by animateFloatAsState(
        targetValue = if (upgradedLoaded && !detail.upgradedArtUri.isNullOrBlank()) 1f else 0f,
        animationSpec = tween(360),
        label = "upgradedArtFade",
    )

    val listState = rememberLazyListState()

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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (!detail.motionPosterUrl.isNullOrBlank() && !isArtist) 0.75f else 0.84f)
                        .clipToBounds(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // Apple Music parallax-before-blur strictly in the draw/layer phase (0 recompositions on scroll):
                                // Phase 1 (0..180px): immediate 0.42x vertical parallax + subtle 6% depth scale while sharp
                                // Phase 2 (180..560px): progressive GPU RenderEffect blur + soft dissolve into ambient bg
                                val scrollPx = if (listState.firstVisibleItemIndex > 0) {
                                    800f
                                } else {
                                    listState.firstVisibleItemScrollOffset.toFloat()
                                }
                                translationY = scrollPx * 0.42f
                                val parallaxProgress = (scrollPx / 520f).coerceIn(0f, 1f)
                                val scale = 1f - parallaxProgress * 0.06f
                                scaleX = scale
                                scaleY = scale

                                val blurProgress = ((scrollPx - 180f) / 380f).coerceIn(0f, 1f)
                                alpha = (1f - blurProgress * 0.80f).coerceIn(0.20f, 1f)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val blurPx = blurProgress * 22.dp.toPx()
                                    renderEffect = if (blurPx > 0.5f) {
                                        RenderEffect.createBlurEffect(
                                            blurPx,
                                            blurPx,
                                            Shader.TileMode.CLAMP,
                                        ).asComposeRenderEffect()
                                    } else {
                                        null
                                    }
                                }
                            },
                    ) {
                    if (!detail.artUri.isNullOrBlank() && detail.motionPosterUrl.isNullOrBlank()) {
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
                    if (!detail.upgradedArtUri.isNullOrBlank() && detail.upgradedArtUri != detail.artUri) {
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

                    }

                    // Top protective status bar fade + seamless bottom dissolve into extracted ambient color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.00f to if (isLightPalette) Color.Transparent else Color.Black.copy(alpha = 0.22f),
                                    0.12f to Color.Transparent,
                                    0.64f to Color.Transparent,
                                    0.80f to ambientBg.copy(alpha = 0.62f),
                                    0.93f to ambientBg.copy(alpha = 0.95f),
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
                                modifier = Modifier.size(36.dp),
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
                            .padding(horizontal = 24.dp, vertical = 6.dp),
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
                            restCorner = 22.dp,
                            pressedCorner = 12.dp,
                            containerColor = subtleSurface,
                            pressedContainerColor = subtleSurfacePressed,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = primaryInk, modifier = Modifier.size(21.dp))
                        }

                        val playPrimary = primaryInk
                        val playOnPrimary = if (isLightPalette) Color.White else ambientBg
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .width(156.dp)
                                .tactilePress(0.95f)
                                .clip(RoundedCornerShape(22.dp))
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
                            restCorner = 22.dp,
                            pressedCorner = 12.dp,
                            activeCorner = 14.dp,
                            containerColor = subtleSurface,
                            pressedContainerColor = subtleSurfacePressed,
                            activeContainerColor = subtleSurfacePressed,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                if (savedToLibrary || detail.subtitle.contains("Private", ignoreCase = true)) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (savedToLibrary || detail.subtitle.contains("Private", ignoreCase = true)) "In your library" else "Add to library",
                                tint = primaryInk,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
                            text = "Top songs",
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
                val totalTracks = detail.tracks.size
                val rowShape = CadenceTokens.groupedRowShape(index, totalTracks)
                val rowBg = if (isActive) trackCardActiveBg else trackCardBg

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = CadenceTokens.TrackListHorizontalInset,
                            end = CadenceTokens.TrackListHorizontalInset,
                            top = if (index > 0) CadenceTokens.GroupedRowGap else 0.dp,
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = if (isArtist) CadenceTokens.MediaRowMinHeight else CadenceTokens.TrackRowMinHeight)
                            .tactilePress(0.98f)
                            .clip(rowShape)
                            .background(rowBg)
                            .clickable { onPlayTracks(detail.tracks, track) }
                            .padding(
                                start = 16.dp,
                                end = 10.dp,
                                top = if (isArtist) 6.dp else 5.dp,
                                bottom = if (isArtist) 6.dp else 5.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isArtist) {
                            AsyncImage(
                                model = track.artUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(CadenceTokens.RowThumbSize)
                                    .clip(RoundedCornerShape(CadenceTokens.RowThumbRadius))
                                    .background(subtleSurface),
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
                                    fontSize = 15.sp,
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
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = tertiaryInk,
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
                            restCorner = 18.dp,
                            pressedCorner = 10.dp,
                            containerColor = Color.Transparent,
                            pressedContainerColor = subtleSurfacePressed,
                            modifier = Modifier.size(CadenceTokens.RowIconButtonSize),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "Track options",
                                tint = secondaryInk,
                                modifier = Modifier.size(18.dp),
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
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp),
                    )
                }
                item(key = "albumsShelf") {
                    val albumsRowState = rememberLazyListState()
                    LazyRow(
                        state = albumsRowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = albumsRowState, snapPosition = SnapPosition.Start),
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

        // Protective status bar fade (only for dark covers so light pastel covers stay luminous)
        if (!isLightPalette) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.18f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        // Album-tinted M3E top bar: translucent glass pills on pastel covers, rich dark pills on dark covers
        val topPillBg = remember(palette.tint, ambientBg, isLightPalette) {
            if (isLightPalette) {
                Color.White.copy(alpha = 0.72f)
            } else {
                val tinted = lerp(ambientBg, palette.tint, 0.20f)
                val safeDark = if (tinted.luminance() > 0.14f) lerp(tinted, Color(0xFF0E1015), 0.46f) else tinted
                safeDark.copy(alpha = 0.88f)
            }
        }
        val topPillFg = if (isLightPalette) Color(0xFF141218) else Color.White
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
