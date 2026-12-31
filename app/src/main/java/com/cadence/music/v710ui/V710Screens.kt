package com.cadence.music.v710ui

import androidx.compose.animation.AnimatedVisibility
import com.cadence.music.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.applebridge.AppleCollectionDetailState
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

// ---------------------------------------------------------------------------
// Shared Collapsing Large Header & Sticky Compact Top Bar
// ---------------------------------------------------------------------------

@Composable
private fun V710CollapsingScreenContainer(
    title: String,
    listState: LazyListState,
    colors: V710ColorScheme,
    onOpenSettings: () -> Unit,
    content: @Composable (LazyListState) -> Unit,
) {
    val showCompactBar by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 96
        }
    }
    val compactAlpha by animateFloatAsState(
        targetValue = if (showCompactBar) 1f else 0f,
        animationSpec = tween(V710Motion.ActivityFadeInMs, easing = V710Motion.FastOutSlowInEasing),
        label = "compact_bar_alpha",
    )

    val isTopBlurEnabled = HazeDefaults.blurEnabled()
    val topHazeState = rememberHazeState(blurEnabled = isTopBlurEnabled)
    val topBarHazeStyle = remember(colors.isDark) {
        if (colors.isDark) {
            HazeStyle(
                backgroundColor = Color(0xFF000000),
                tint = HazeTint(Color(0xB818181A)),
                blurRadius = 22.dp,
                noiseFactor = 0f,
                fallbackTint = HazeTint(Color(0xEB18181A)),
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

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isTopBlurEnabled) Modifier.hazeSource(state = topHazeState) else Modifier),
        ) {
            content(listState)
        }

        // Sticky Collapsing Compact Top Bar with real Android 12+ Haze blur
        if (compactAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = compactAlpha }
                    .then(
                        if (isTopBlurEnabled) {
                            Modifier.hazeEffect(state = topHazeState, style = topBarHazeStyle)
                        } else {
                            Modifier.background(colors.materialBg)
                        },
                    )
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = V710Dimens.DefaultPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.width(34.dp))
                    Text(
                        text = title,
                        style = V710Typography.BodyLarge,
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    V710AccountAvatarPill(colors = colors, onClick = onOpenSettings)
                }
                HorizontalDivider(
                    thickness = V710Dimens.HairlineDivider,
                    color = colors.separator.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
private fun V710AccountAvatarPill(
    colors: V710ColorScheme,
    onClick: () -> Unit,
) {
    // Matches Apple Music 7.1.0 top-right circular frosted MoreVert button (48dp touch target)
    val view = LocalView.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable {
                V710Haptics.scrubTick(view)
                onClick()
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
                imageVector = AppleVectorIcons.MoreVert,
                contentDescription = "Settings & Options",
                tint = colors.labelPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun V710LargeHeader(
    title: String,
    colors: V710ColorScheme,
    onOpenSettings: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(
                start = V710Dimens.DefaultPadding,
                end = V710Dimens.DefaultPadding,
                top = 14.dp,
                bottom = 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = V710Typography.LargeTitle,
            color = colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        if (trailingAction != null) {
            trailingAction()
            Spacer(Modifier.width(8.dp))
        }
        V710AccountAvatarPill(colors = colors, onClick = onOpenSettings)
    }
}

@Composable
private fun V710SectionHeader(
    title: String,
    colors: V710ColorScheme,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(
                start = V710Dimens.DefaultPadding,
                end = V710Dimens.DefaultPadding,
                top = 22.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = V710Typography.SectionTitle,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onClick != null) {
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.labelTertiary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 1. HOME SCREEN — Editorial Super-Hero Top Picks + Snapping Carousels
// ---------------------------------------------------------------------------

@Composable
fun V710HomeScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
    onNavigate: (V710Route) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val view = LocalView.current
    val heroTracks = remember(state.recommendedTracks, state.tracks) {
        (state.recommendedTracks.ifEmpty { state.tracks }).take(8)
    }
    val recentCarouselTracks = remember(state.recentlyPlayedTracks, state.recommendedTracks, state.tracks) {
        state.recentlyPlayedTracks.ifEmpty {
            val pool = state.recommendedTracks.ifEmpty { state.tracks }
            pool.drop(2).ifEmpty { pool }
        }.take(14)
    }

    V710CollapsingScreenContainer(
        title = "Home",
        listState = listState,
        colors = colors,
        onOpenSettings = onOpenSettings,
    ) { stateList ->
        LazyColumn(
            state = stateList,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "home_header") {
                V710LargeHeader(
                    title = "Home",
                    colors = colors,
                    onOpenSettings = onOpenSettings,
                    trailingAction = null,
                )
            }

            if (state.isLoadingHome && state.homeShelves.isEmpty() && state.recommendedTracks.isEmpty()) {
                item(key = "home_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentRed,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // Editorial Super-Hero "Top Picks for You" Cards
            if (heroTracks.isNotEmpty()) {
                item(key = "home_top_picks_hdr") {
                    V710SectionHeader(title = "Top Picks for You", colors = colors)
                }
                item(key = "home_top_picks_hero_row") {
                    val rowState = rememberLazyListState()
                    LazyRow(
                        state = rowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val keyedHero = run {
                            val seen = HashMap<String, Int>()
                            heroTracks.map { t ->
                                val c = (seen[t.id] ?: 0) + 1
                                seen[t.id] = c
                                (if (c == 1) "hero_${t.id}" else "hero_${t.id}_$c") to t
                            }
                        }
                        itemsIndexed(keyedHero, key = { _, pair -> pair.first }) { idx, (_, track) ->
                            val eyebrow = when (idx % 3) {
                                0 -> "New Release"
                                1 -> "Listen Again"
                                else -> "Made For You"
                            }
                            V710HomeEditorialHeroCard(
                                eyebrow = eyebrow,
                                track = track,
                                colors = colors,
                                onClick = {
                                    V710Haptics.confirm(view)
                                    actions.onSelectTrack(track)
                                },
                                onMoreClick = { onOpenTrackActions(track) },
                            )
                        }
                    }
                }
            }

            // Recently Played Horizontal Snapping Carousel
            if (recentCarouselTracks.isNotEmpty()) {
                item(key = "home_recent_hdr") {
                    V710SectionHeader(
                        title = "Recently Played",
                        colors = colors,
                        onClick = { onNavigate(V710Route.RecentlyPlayed) },
                    )
                }
                item(key = "home_recent_row") {
                    val rowState = rememberLazyListState()
                    LazyRow(
                        state = rowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(start = V710Dimens.DefaultPadding, end = V710Dimens.DynamicGridPeek),
                        horizontalArrangement = Arrangement.spacedBy(V710Dimens.DynamicGridGutter),
                    ) {
                        items(recentCarouselTracks, key = { "rec_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(162.dp)
                                    .clickable {
                                        V710Haptics.confirm(view)
                                        actions.onSelectTrack(track)
                                    },
                            ) {
                                V710Artwork(
                                    artUrl = track.artUrl,
                                    artRes = track.artRes,
                                    contentDescription = track.title,
                                    cornerRadius = V710Dimens.RadiusL,
                                    placeholderBg = colors.tertiaryBackground,
                                    strokeColor = colors.materialStroke.copy(alpha = 0.45f),
                                    decodeSizePx = 384,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = track.title,
                                    style = V710Typography.CardTitle,
                                    color = colors.labelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
                                    style = V710Typography.CardSubtitle,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Live Home Shelves
            state.homeShelves.forEachIndexed { shelfIdx, shelf ->
                if (shelf.collections.isNotEmpty()) {
                    item(key = "shelf_col_hdr_$shelfIdx") {
                        V710SectionHeader(title = shelf.title, colors = colors)
                    }
                    item(key = "shelf_col_row_$shelfIdx") {
                        val rowState = rememberLazyListState()
                        LazyRow(
                            state = rowState,
                            flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState, snapPosition = SnapPosition.Start),
                            contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(shelf.collections, key = { "sc_${shelfIdx}_${it.id}" }) { col ->
                                V710CollectionCard(
                                    collection = col,
                                    colors = colors,
                                    onClick = {
                                        V710Haptics.scrubTick(view)
                                        actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                    },
                                )
                            }
                        }
                    }
                }
                if (shelf.tracks.isNotEmpty()) {
                    item(key = "shelf_trk_hdr_$shelfIdx") {
                        V710SectionHeader(title = shelf.title, colors = colors)
                    }
                    items(shelf.tracks.take(6), key = { "st_${shelfIdx}_${it.id}" }) { track ->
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

@Composable
private fun V710HomeEditorialHeroCard(
    eyebrow: String,
    track: AppleTrack,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMoreClick: () -> Unit,
) {
    // Matches real Apple Music 7.1.0 Top Picks card (1000149820.png): 244x336dp full-bleed art + blurred artwork-color bottom wash
    Box(
        modifier = Modifier
            .width(244.dp)
            .height(336.dp)
            .clip(RoundedCornerShape(V710Dimens.RadiusXl))
            .border(
                V710Dimens.MaterialStroke,
                colors.materialStroke.copy(alpha = 0.45f),
                RoundedCornerShape(V710Dimens.RadiusXl),
            )
            .clickable(onClick = onClick),
    ) {
        V710Artwork(
            artUrl = track.artUrl,
            artRes = track.artRes,
            contentDescription = track.title,
            cornerRadius = V710Dimens.RadiusXl,
            strokeColor = null,
            decodeSizePx = 512,
            modifier = Modifier.fillMaxSize(),
        )
        // Soft blurred artwork-color reflection wash behind bottom metadata with top alpha feather (zero seam)
        val reflectionMask = remember {
            Brush.verticalGradient(
                0.00f to Color.Transparent,
                0.38f to Color.Black,
                1.00f to Color.Black,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .align(Alignment.BottomCenter)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = reflectionMask,
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            V710Artwork(
                artUrl = track.artUrl,
                artRes = track.artRes,
                contentDescription = null,
                cornerRadius = 0.dp,
                strokeColor = null,
                decodeSizePx = 256,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleY = -1f }
                    .blur(26.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(V710Dimens.SuperHeroGradientHeight)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.motionBlackScrim.copy(alpha = 0.34f),
                            colors.motionLegibilityBase.copy(alpha = 0.62f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(colors.motionWhiteScrim, Color.Transparent),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Text(
                text = eyebrow,
                fontFamily = V710Fonts.InterMedium,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.title,
                style = V710Typography.PlayerTitle,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = track.artist,
                style = V710Typography.RowSubtitle,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2. NEW SCREEN — Above-Card Editorial Stack + 3-Row Numbered Top Charts
// ---------------------------------------------------------------------------

@Composable
fun V710NewScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
    onNavigate: (V710Route) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val view = LocalView.current
    val chartTracks = remember(state.recommendedTracks, state.tracks) {
        (state.recommendedTracks.ifEmpty { state.tracks }).take(12)
    }
    val featuredCollections = remember(state.homeShelves, state.libraryAlbums, chartTracks) {
        state.homeShelves.flatMap { it.collections }
            .ifEmpty { state.libraryAlbums }
            .ifEmpty {
                chartTracks.take(6).map { t ->
                    AppleCollectionSummary(
                        id = "new_hero_${t.id}",
                        browseId = t.id,
                        title = t.title,
                        subtitle = t.artist,
                        artUrl = t.artUrl,
                        type = "TRACK_HERO",
                    )
                }
            }
            .take(10)
    }
    val chartColumns = remember(chartTracks) { chartTracks.chunked(3) }
    val moods = remember {
        listOf(
            Triple("Spatial Audio", Color(0xFF3E2BCE), Color(0xFF14114E)),
            Triple("New Releases", Color(0xFFFA233B), Color(0xFF7B0C1E)),
            Triple("Charts", Color(0xFF0A84FF), Color(0xFF062C63)),
            Triple("Chill & Focus", Color(0xFF1D976C), Color(0xFF0C3B2E)),
            Triple("Workout", Color(0xFFFF6B35), Color(0xFF6B220A)),
            Triple("Late Night", Color(0xFF6C3CE9), Color(0xFF231156)),
        )
    }

    V710CollapsingScreenContainer(
        title = "New",
        listState = listState,
        colors = colors,
        onOpenSettings = onOpenSettings,
    ) { stateList ->
        LazyColumn(
            state = stateList,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "new_header") {
                V710LargeHeader(
                    title = "New",
                    colors = colors,
                    onOpenSettings = onOpenSettings,
                )
            }

            // Above-Card Editorial Feature Stack (matching real Apple Music New tab)
            if (featuredCollections.isNotEmpty()) {
                item(key = "new_editorial_row") {
                    val rowState = rememberLazyListState()
                    LazyRow(
                        state = rowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val keyedFeatured = run {
                            val seen = HashMap<String, Int>()
                            featuredCollections.map { c ->
                                val n = (seen[c.id] ?: 0) + 1
                                seen[c.id] = n
                                (if (n == 1) "nf_${c.id}" else "nf_${c.id}_$n") to c
                            }
                        }
                        itemsIndexed(keyedFeatured, key = { _, pair -> pair.first }) { idx, (_, col) ->
                            val eyebrow = when (idx % 3) {
                                0 -> "UPDATED PLAYLIST"
                                1 -> "NEW ALBUM"
                                else -> "ESSENTIAL"
                            }
                            Column(
                                modifier = Modifier
                                    .width(304.dp)
                                    .clickable {
                                        V710Haptics.scrubTick(view)
                                        if (col.type == "TRACK_HERO") {
                                            chartTracks.firstOrNull { it.id == col.browseId }?.let(actions::onSelectTrack)
                                        } else {
                                            actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                        }
                                    },
                            ) {
                                Text(
                                    text = eyebrow,
                                    fontFamily = V710Fonts.InterSemiBold,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = col.title,
                                    style = V710Typography.PlayerTitle,
                                    color = colors.labelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (col.subtitle.isNotBlank()) {
                                    Text(
                                        text = col.subtitle,
                                        style = V710Typography.PlayerSubtitle,
                                        color = colors.labelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(204.dp)
                                        .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                                        .border(
                                            V710Dimens.MaterialStroke,
                                            colors.materialStroke.copy(alpha = 0.45f),
                                            RoundedCornerShape(V710Dimens.RadiusXl),
                                        ),
                                ) {
                                    V710Artwork(
                                        artUrl = col.artUrl,
                                        contentDescription = col.title,
                                        cornerRadius = V710Dimens.RadiusXl,
                                        strokeColor = null,
                                        decodeSizePx = 512,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(74.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                                                ),
                                            ),
                                    )
                                    Text(
                                        text = if (col.subtitle.isNotBlank()) "Curated picks featuring ${col.subtitle}." else "Curated by our editors.",
                                        style = V710Typography.RowSubtitle,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Numbered 3-Row Horizontal Snapping Top Charts Pages
            if (chartColumns.isNotEmpty()) {
                item(key = "new_charts_hdr") {
                    V710SectionHeader(
                        title = "Top Charts",
                        colors = colors,
                        onClick = { onNavigate(V710Route.NewSectionDetail("Top Charts")) },
                    )
                }
                item(key = "new_charts_pager") {
                    val rowState = rememberLazyListState()
                    LazyRow(
                        state = rowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = rowState, snapPosition = SnapPosition.Start),
                        contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(chartColumns, key = { colIdx, _ -> "chart_col_$colIdx" }) { colIdx, colTracks ->
                            Column(modifier = Modifier.width(308.dp)) {
                                colTracks.forEachIndexed { rowIdx, track ->
                                    val rank = colIdx * 3 + rowIdx + 1
                                    // swiping_chart_item_a2.xml exact row geometry
                                    val isFavChart = track.id in state.favoriteTrackIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(60.dp)
                                            .clickable {
                                                V710Haptics.confirm(view)
                                                actions.onSelectTrack(track)
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.size(16.dp).padding(3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isFavChart) {
                                                Icon(
                                                    painter = painterResource(R.drawable.v710_list_item_favorite_icon),
                                                    contentDescription = "Favorited",
                                                    tint = colors.accentRed,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        V710Artwork(
                                            artUrl = track.artUrl,
                                            artRes = track.artRes,
                                            contentDescription = track.title,
                                            cornerRadius = V710Dimens.RadiusS,
                                            decodeSizePx = 160,
                                            modifier = Modifier
                                                .padding(vertical = 4.dp)
                                                .size(48.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = rank.toString(),
                                            style = V710Typography.BodyLarge.copy(fontFeatureSettings = "tnum"),
                                            color = colors.labelPrimary,
                                            modifier = Modifier.widthIn(min = 32.dp),
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                                        ) {
                                            Text(
                                                text = track.title,
                                                style = V710Typography.RowTitle,
                                                color = if (state.currentTrack?.id == track.id) colors.accentRed else colors.labelPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = track.artist,
                                                style = V710Typography.RowSubtitle,
                                                color = colors.labelSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onOpenTrackActions(track) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.v710_ic_actionitem_more),
                                                contentDescription = "More",
                                                tint = colors.labelSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (rowIdx < colTracks.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 104.dp),
                                            thickness = V710Dimens.HairlineDivider,
                                            color = colors.separator.copy(alpha = 0.5f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Explore by Mood & Genre
            item(key = "new_moods_hdr") {
                V710SectionHeader(title = "Browse by Mood", colors = colors)
            }
            item(key = "new_moods_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(moods, key = { it.first }) { (label, c1, c2) ->
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(82.dp)
                                .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                .background(Brush.linearGradient(listOf(c1, c2)))
                                .border(
                                    V710Dimens.MaterialStroke,
                                    Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(V710Dimens.RadiusL),
                                )
                                .clickable {
                                    V710Haptics.confirm(view)
                                    actions.onStartMoodStation(label)
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = label,
                                style = V710Typography.BodyLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Latest Songs
            if (chartTracks.isNotEmpty()) {
                item(key = "new_latest_hdr") {
                    V710SectionHeader(
                        title = "Latest Songs",
                        colors = colors,
                        onClick = { onNavigate(V710Route.NewSectionDetail("Latest Songs")) },
                    )
                }
                items(chartTracks.take(8), key = { "new_trk_${it.id}" }) { track ->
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

// ---------------------------------------------------------------------------
// 3. RADIO SCREEN — Branded Apple Music Broadcast Wordmarks + On Air Now Hero
// ---------------------------------------------------------------------------

private data class V710RadioBrand(
    val wordmark: String,
    val fullName: String,
    val schedule: String,
    val query: String,
    val startColor: Color,
    val endColor: Color,
    val italic: Boolean = false,
)

@Composable
fun V710RadioScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
    onNavigate: (V710Route) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val view = LocalView.current
    val stations = remember {
        listOf(
            V710RadioBrand("1", "Apple Music 1", "Live • Zane Lowe", "Pop Hits", Color(0xFFFA233B), Color(0xFF8A0E22)),
            V710RadioBrand("HITS", "Apple Music Hits", "Live • Classic Favorites", "80s 90s Hits", Color(0xFF0A84FF), Color(0xFF082E6E)),
            V710RadioBrand("COUNTRY", "Apple Music Country", "Live • Nashville Today", "Country", Color(0xFFFF8A00), Color(0xFF7D3400)),
            V710RadioBrand("MÚSICA", "Música Uno", "Live • Latin Global", "Latin", Color(0xFFAF52DE), Color(0xFF441366), italic = true),
            V710RadioBrand("club", "Apple Music Club", "Live • Continuous Mix", "Electronic Dance", Color(0xFF32D74B), Color(0xFF0D4E20), italic = true),
            V710RadioBrand("Chill", "Apple Music Chill", "Live • Calm & Ambient", "Ambient Chill", Color(0xFF5AC8FA), Color(0xFF124669)),
        )
    }

    V710CollapsingScreenContainer(
        title = "Radio",
        listState = listState,
        colors = colors,
        onOpenSettings = onOpenSettings,
    ) { stateList ->
        LazyColumn(
            state = stateList,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "radio_header") {
                V710LargeHeader(
                    title = "Radio",
                    colors = colors,
                    onOpenSettings = onOpenSettings,
                )
            }

            item(key = "radio_on_air_hdr") {
                V710SectionHeader(title = "On Air Now", colors = colors)
            }

            // Peeking Horizontal On Air Now Broadcast Cards (DynamicGridPeek + RadioLiveItemSpacing)
            item(key = "radio_on_air_carousel") {
                val broadcastState = rememberLazyListState()
                LazyRow(
                    state = broadcastState,
                    flingBehavior = rememberSnapFlingBehavior(lazyListState = broadcastState, snapPosition = SnapPosition.Start),
                    contentPadding = PaddingValues(start = V710Dimens.DefaultPadding, end = V710Dimens.DynamicGridPeek),
                    horizontalArrangement = Arrangement.spacedBy(V710Dimens.RadioLiveItemSpacing),
                ) {
                    itemsIndexed(stations, key = { _, st -> "on_air_${st.wordmark}" }) { idx, st ->
                        val artTrack = state.recommendedTracks.getOrNull(idx)
                        Column(
                            modifier = Modifier
                                .width(292.dp)
                                .clickable {
                                    V710Haptics.confirm(view)
                                    actions.onStartMoodStation(st.query)
                                },
                        ) {
                            // multiply_radio_showcase.xml exact layout + scaleY(-1) blurred mirror footer
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = st.fullName,
                                    style = V710Typography.SectionTitle,
                                    color = colors.labelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Full Schedule",
                                    style = V710Typography.RowSubtitle,
                                    color = colors.accentRed,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(V710Dimens.RadiusS))
                                        .clickable {
                                            V710Haptics.scrubTick(view)
                                            onNavigate(
                                                V710Route.RadioSchedule(
                                                    stationName = st.fullName,
                                                    query = st.query,
                                                    accentHex = st.startColor.toArgb().toLong() and 0xFFFFFFFFL,
                                                ),
                                            )
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = "${st.query} • Live Worldwide",
                                style = V710Typography.RowSubtitle,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(12.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                                    .background(Brush.linearGradient(listOf(st.startColor, st.endColor)))
                                    .border(
                                        V710Dimens.MaterialStroke,
                                        colors.labelTertiary,
                                        RoundedCornerShape(V710Dimens.RadiusXl),
                                    ),
                            ) {
                                // Top artwork (multiply_radio_image)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(176.dp),
                                ) {
                                    if (artTrack?.artUrl != null || artTrack?.artRes != null) {
                                        V710Artwork(
                                            artUrl = artTrack.artUrl,
                                            artRes = artTrack.artRes,
                                            contentDescription = st.fullName,
                                            cornerRadius = 0.dp,
                                            strokeColor = null,
                                            decodeSizePx = 512,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp)
                                            .clip(RoundedCornerShape(V710Dimens.RadiusPill))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentRed),
                                        )
                                        Text(
                                            text = "LIVE",
                                            fontFamily = V710Fonts.InterBold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.7.sp,
                                            color = Color.White,
                                        )
                                    }
                                }
                                // Vertically flipped (scaleY = -1f) blurred mirror footer + black_alpha_25 fill_mask
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(86.dp),
                                ) {
                                    if (artTrack?.artUrl != null || artTrack?.artRes != null) {
                                        V710Artwork(
                                            artUrl = artTrack.artUrl,
                                            artRes = artTrack.artRes,
                                            contentDescription = null,
                                            cornerRadius = 0.dp,
                                            strokeColor = null,
                                            decodeSizePx = 256,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { scaleY = -1f }
                                                .blur(22.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.25f)),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = "LIVE NOW",
                                                style = V710Typography.RowSubtitle.copy(fontFamily = V710Fonts.InterBold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                                                color = Color.White.copy(alpha = 0.80f),
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = st.fullName,
                                                style = V710Typography.CardTitle,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = artTrack?.let { "${it.title} • ${it.artist}" } ?: "${st.query} live broadcast",
                                                style = V710Typography.RowSubtitle,
                                                color = Color.White.copy(alpha = 0.80f),
                                                minLines = 2,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .padding(20.dp)
                                                .size(28.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.v710_ic_radio_play),
                                                contentDescription = "Play ${st.fullName}",
                                                tint = Color.White.copy(alpha = 0.80f),
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "radio_episodes_hdr") {
                V710SectionHeader(title = "Latest Radio Episodes", colors = colors)
            }

            // Responsive Episode Grid (RadioShowcaseColumns = 3, falls back to 2 below 400dp)
            item(key = "radio_grid") {
                val screenWidthDp = LocalConfiguration.current.screenWidthDp
                val episodeCols = if (screenWidthDp < 400) 2 else V710Dimens.RadioShowcaseColumns
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = V710Dimens.DefaultPadding),
                    verticalArrangement = Arrangement.spacedBy(V710Dimens.DynamicGridGutter),
                ) {
                    stations.chunked(episodeCols).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(V710Dimens.DynamicGridGutter),
                        ) {
                            rowItems.forEachIndexed { colIdx, st ->
                                val epTrack = state.recommendedTracks.getOrNull((rowIdx * episodeCols + colIdx + 2) % state.recommendedTracks.size.coerceAtLeast(1))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            V710Haptics.confirm(view)
                                            actions.onStartMoodStation(st.query)
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                            .background(Brush.linearGradient(listOf(st.startColor, st.endColor)))
                                            .border(
                                                V710Dimens.MaterialStroke,
                                                Color.White.copy(alpha = 0.14f),
                                                RoundedCornerShape(V710Dimens.RadiusL),
                                            ),
                                    ) {
                                        if (epTrack?.artUrl != null || epTrack?.artRes != null) {
                                            V710Artwork(
                                                artUrl = epTrack.artUrl,
                                                artRes = epTrack.artRes,
                                                contentDescription = st.fullName,
                                                cornerRadius = V710Dimens.RadiusL,
                                                strokeColor = null,
                                                decodeSizePx = 384,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f)),
                                                    ),
                                                ),
                                        )
                                        Text(
                                            text = st.wordmark,
                                            fontFamily = V710Fonts.InterDisplayBold,
                                            fontWeight = FontWeight.Bold,
                                            fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal,
                                            fontSize = 14.sp,
                                            color = Color.White.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(8.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = st.schedule.removePrefix("Live • "),
                                        style = V710Typography.CardTitle,
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = st.fullName,
                                        style = V710Typography.CardSubtitle,
                                        color = colors.labelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(episodeCols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            if (state.recommendedTracks.isNotEmpty()) {
                item(key = "radio_song_stations_hdr") {
                    V710SectionHeader(title = "Create a Station", colors = colors)
                }
                items(state.recommendedTracks.take(8), key = { "rad_trk_${it.id}" }) { track ->
                    V710TrackRow(
                        track = track,
                        colors = colors,
                        isCurrent = state.currentTrack?.id == track.id,
                        isPlaying = state.isPlaying,
                        isFavorite = track.id in state.favoriteTrackIds,
                        onClick = {
                            V710Haptics.confirm(view)
                            actions.onStartSongRadio(track)
                        },
                        onMoreClick = { onOpenTrackActions(track) },
                        onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. LIBRARY SCREEN — 5 Apple Categories + Pinned + Recently Added Grid
// ---------------------------------------------------------------------------

private enum class V710LibrarySubView { ROOT, PLAYLISTS, ARTISTS, ALBUMS, SONGS, DOWNLOADED }

@Composable
fun V710LibraryScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
    onNavigate: (V710Route) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val view = LocalView.current
    var subView by remember { mutableStateOf(V710LibrarySubView.ROOT) }

    val pinnedCollections = remember(state.pinnedBrowseIds, state.libraryPlaylists, state.libraryAlbums) {
        (state.libraryPlaylists + state.libraryAlbums).filter { it.browseId in state.pinnedBrowseIds }
    }
    val derivedArtists = remember(state.libraryTracks) {
        state.libraryTracks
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

    V710CollapsingScreenContainer(
        title = if (subView == V710LibrarySubView.ROOT) "Library" else subView.name.lowercase().replaceFirstChar { it.uppercase() },
        listState = listState,
        colors = colors,
        onOpenSettings = onOpenSettings,
    ) { stateList ->
        LazyColumn(
            state = stateList,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "lib_header") {
                V710LargeHeader(
                    title = if (subView == V710LibrarySubView.ROOT) "Library" else subView.name.lowercase().replaceFirstChar { it.uppercase() },
                    colors = colors,
                    onOpenSettings = onOpenSettings,
                    trailingAction = {
                        if (subView != V710LibrarySubView.ROOT) {
                            Text(
                                text = "Back",
                                style = V710Typography.BodyLarge,
                                color = colors.accentRed,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(V710Dimens.RadiusM))
                                    .clickable {
                                        V710Haptics.scrubTick(view)
                                        subView = V710LibrarySubView.ROOT
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        V710Haptics.confirm(view)
                                        actions.onShuffleAllLibrary()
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
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle Library",
                                        tint = colors.labelPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    },
                )
            }

            if (subView == V710LibrarySubView.ROOT) {
                // 5 Apple Music Category Rows with SF-style AppleVectorIcons
                item(key = "lib_categories") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        V710LibraryCategoryRow(
                            iconRes = R.drawable.v710_ic_library_link_icon_playlists,
                            label = "Playlists",
                            count = null,
                            colors = colors,
                            onClick = { onNavigate(V710Route.LibraryCategory("Playlists")) },
                        )
                        V710LibraryCategoryRow(
                            iconRes = R.drawable.v710_ic_library_link_icon_artists,
                            label = "Artists",
                            count = null,
                            colors = colors,
                            onClick = { onNavigate(V710Route.LibraryCategory("Artists")) },
                        )
                        V710LibraryCategoryRow(
                            iconRes = R.drawable.v710_ic_library_link_icon_album,
                            label = "Albums",
                            count = null,
                            colors = colors,
                            onClick = { onNavigate(V710Route.LibraryCategory("Albums")) },
                        )
                        V710LibraryCategoryRow(
                            iconRes = R.drawable.v710_ic_library_link_icon_songs,
                            label = "Songs",
                            count = null,
                            colors = colors,
                            onClick = { onNavigate(V710Route.LibraryCategory("Songs")) },
                        )
                        V710LibraryCategoryRow(
                            iconRes = R.drawable.v710_ic_library_link_icon_downloads,
                            label = "Downloaded",
                            count = null,
                            colors = colors,
                            onClick = { onNavigate(V710Route.LibraryCategory("Downloaded")) },
                            showDivider = false,
                        )
                    }
                }

                // Pinned Section (uses pinnedBrowseIds + PinCornerRadius)
                if (pinnedCollections.isNotEmpty()) {
                    item(key = "lib_pinned_hdr") {
                        V710SectionHeader(title = "Pinned", colors = colors)
                    }
                    item(key = "lib_pinned_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(pinnedCollections, key = { "pin_${it.browseId}" }) { col ->
                                V710CollectionCard(
                                    collection = col,
                                    colors = colors,
                                    cardWidth = 132.dp,
                                    cornerRadius = V710Dimens.PinCornerRadius,
                                    onClick = {
                                        V710Haptics.scrubTick(view)
                                        actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                    },
                                )
                            }
                        }
                    }
                }

                // Recently Added 2-Col Grid (`GridBColumns = 2`)
                val recentGrid = state.libraryAlbums
                    .ifEmpty { state.libraryPlaylists }
                    .ifEmpty {
                        (state.libraryTracks.ifEmpty { state.tracks }).take(8).map { t ->
                            AppleCollectionSummary(
                                id = "lib_rec_${t.id}",
                                browseId = t.id,
                                title = t.title,
                                subtitle = t.artist,
                                artUrl = t.artUrl,
                                type = "TRACK_CARD",
                            )
                        }
                    }
                if (recentGrid.isNotEmpty()) {
                    item(key = "lib_recent_hdr") {
                        V710SectionHeader(title = "Recently Added", colors = colors)
                    }
                    items(recentGrid.chunked(V710Dimens.GridBColumns), key = { row -> "rg_${row.first().id}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = V710Dimens.DefaultPadding, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            pair.forEach { col ->
                                V710CollectionCard(
                                    collection = col,
                                    colors = colors,
                                    onClick = {
                                        V710Haptics.scrubTick(view)
                                        if (col.type == "TRACK_CARD") {
                                            (state.libraryTracks.ifEmpty { state.tracks })
                                                .firstOrNull { it.id == col.browseId }
                                                ?.let(actions::onSelectTrack)
                                        } else {
                                            actions.onOpenCollection(col.browseId, col.isApplePlaylist)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else if (subView == V710LibrarySubView.PLAYLISTS) {
                items(state.libraryPlaylists, key = { "pl_${it.id}" }) { pl ->
                    V710MediaListRow(
                        title = pl.title,
                        subtitle = pl.subtitle.ifBlank { "Playlist" },
                        artUrl = pl.artUrl,
                        artSize = V710Dimens.PlaylistListArtSize,
                        circle = false,
                        colors = colors,
                        onClick = { actions.onOpenCollection(pl.browseId, pl.isApplePlaylist) },
                    )
                }
            } else if (subView == V710LibrarySubView.ARTISTS) {
                items(derivedArtists, key = { it.id }) { artist ->
                    V710MediaListRow(
                        title = artist.title,
                        subtitle = artist.subtitle,
                        artUrl = artist.artUrl,
                        artSize = V710Dimens.ArtistListArtSize,
                        circle = true,
                        colors = colors,
                        onClick = {
                            val match = state.libraryTracks.firstOrNull {
                                (it.primaryArtist.ifBlank { it.artist }) == artist.title
                            }
                            if (match != null) actions.onOpenArtistByTrack(match)
                        },
                    )
                }
            } else if (subView == V710LibrarySubView.ALBUMS) {
                items(state.libraryAlbums, key = { "alb_${it.id}" }) { alb ->
                    V710MediaListRow(
                        title = alb.title,
                        subtitle = alb.subtitle,
                        artUrl = alb.artUrl,
                        artSize = V710Dimens.LargeListArtSize,
                        circle = false,
                        colors = colors,
                        onClick = { actions.onOpenCollection(alb.browseId, alb.isApplePlaylist) },
                    )
                }
            } else {
                val tracksToShow = if (subView == V710LibrarySubView.DOWNLOADED) {
                    state.libraryTracks.filter { it.backendTrackId != null }
                } else {
                    state.libraryTracks
                }
                items(tracksToShow, key = { "lib_trk_${it.id}" }) { track ->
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

@Composable
private fun V710LibraryCategoryRow(
    iconRes: Int,
    label: String,
    count: Int? = null,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    showDivider: Boolean = true,
) {
    val view = LocalView.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = V710Dimens.DefaultRowHeight)
                .clickable {
                    V710Haptics.scrubTick(view)
                    onClick()
                }
                .padding(horizontal = V710Dimens.DefaultPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colors.accentRed,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(18.dp))
            Text(
                text = label,
                style = V710Typography.BodyLarge,
                color = colors.labelPrimary,
                modifier = Modifier.weight(1f),
            )
            if (count != null && count > 0) {
                Text(
                    text = count.toString(),
                    style = V710Typography.RowSubtitle,
                    color = colors.labelTertiary,
                )
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.labelTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp),
                thickness = V710Dimens.HairlineDivider,
                color = colors.separator.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun V710MediaListRow(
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

// ---------------------------------------------------------------------------
// 5. SEARCH SCREEN — Focus/Cancel Morph, IME Submit, Playlists & Rich Categories
// ---------------------------------------------------------------------------

@Composable
fun V710SearchScreen(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
    onNavigate: (V710Route) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    var searchScopeLibrary by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    var isSearchSessionActive by remember { mutableStateOf(false) }
    val showActiveSearch = isSearchSessionActive || isSearchFocused || state.searchQuery.isNotEmpty()

    val browseCategories = remember {
        listOf(
            Triple("Spatial Audio", Color(0xFF473BF0), Color(0xFF1A1464)),
            Triple("Pop", Color(0xFFFF2D55), Color(0xFF8C0B2B)),
            Triple("Hip-Hop", Color(0xFFFF9500), Color(0xFF7D3B00)),
            Triple("Chill", Color(0xFF34C759), Color(0xFF0E5324)),
            Triple("Electronic", Color(0xFF00C7BE), Color(0xFF084B52)),
            Triple("Rock", Color(0xFFFF3B30), Color(0xFF6B0D0B)),
            Triple("R&B", Color(0xFFAF52DE), Color(0xFF4B1572)),
            Triple("Indie", Color(0xFF5856D6), Color(0xFF211C6A)),
        )
    }

    V710CollapsingScreenContainer(
        title = "Search",
        listState = listState,
        colors = colors,
        onOpenSettings = onOpenSettings,
    ) { stateList ->
        LazyColumn(
            state = stateList,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "search_header") {
                V710LargeHeader(
                    title = "Search",
                    colors = colors,
                    onOpenSettings = onOpenSettings,
                )
            }

            // Focus/Cancel Morph Search Pill with IME Submit & Clear
            item(key = "search_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = V710Dimens.SearchHeaderMarginHoriz)
                        .height(V710Dimens.SearchBarHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(colors.secondaryBackground)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.v710_ic_uitabbar_search),
                            contentDescription = null,
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Artists, Songs, Lyrics and more",
                                    style = V710Typography.BodyMedium,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = actions::onSearchQueryChange,
                                singleLine = true,
                                textStyle = V710Typography.BodyMedium.copy(color = colors.labelPrimary),
                                cursorBrush = SolidColor(colors.accentRed),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        if (state.searchQuery.isNotBlank()) {
                                            actions.onAddRecentSearch(state.searchQuery.trim())
                                        }
                                        focusManager.clearFocus()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        isSearchFocused = it.isFocused
                                        if (it.isFocused) isSearchSessionActive = true
                                    },
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { actions.onSearchQueryChange("") },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = AppleVectorIcons.CloseX,
                                    contentDescription = "Clear",
                                    tint = colors.labelSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showActiveSearch,
                        enter = fadeIn(tween(V710Motion.NavAnimMs, easing = V710Motion.LinearOutSlowInEasing)),
                        exit = fadeOut(tween(V710Motion.NavAnimMs)),
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable {
                                    V710Haptics.scrubTick(view)
                                    isSearchSessionActive = false
                                    actions.onSearchQueryChange("")
                                    focusManager.clearFocus()
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Cancel",
                                style = V710Typography.BodyLarge,
                                color = colors.accentRed,
                            )
                        }
                    }
                }
            }

            // Segmented Apple Music | Library Scope Bar — hidden on idle landing
            if (showActiveSearch) {
            item(key = "search_scope") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = V710Dimens.SearchHeaderMarginHoriz,
                            end = V710Dimens.SearchHeaderMarginHoriz,
                            top = 10.dp,
                            bottom = V710Dimens.SearchFilterMarginBottom,
                        )
                        .height(V710Dimens.SearchFilterHeight)
                        .clip(RoundedCornerShape(V710Dimens.RadiusL))
                        .background(colors.secondaryBackground)
                        .padding(3.dp),
                ) {
                    listOf("Apple Music" to false, "Library" to true).forEach { (label, isLib) ->
                        val selected = searchScopeLibrary == isLib
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(V710Dimens.RadiusM))
                                .background(if (selected) colors.tertiaryBackground else Color.Transparent)
                                .clickable {
                                    V710Haptics.scrubTick(view)
                                    searchScopeLibrary = isLib
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = V710Typography.CardTitle,
                                color = if (selected) colors.labelPrimary else colors.labelSecondary,
                            )
                        }
                    }
                }
            }

            }

            if (state.searchQuery.isBlank()) {
                // Recent Searches — revealed only when Search is active
                if (showActiveSearch && state.recentSearches.isNotEmpty()) {
                    item(key = "search_recent_hdr") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = V710Dimens.DefaultPadding,
                                    end = V710Dimens.DefaultPadding,
                                    top = 16.dp,
                                    bottom = 6.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Recently Searched",
                                style = V710Typography.SectionTitle,
                                color = colors.labelPrimary,
                            )
                            Text(
                                text = "Clear",
                                style = V710Typography.BodyMedium,
                                color = colors.accentRed,
                                modifier = Modifier.clickable {
                                    V710Haptics.scrubTick(view)
                                    actions.onClearRecentSearches()
                                },
                            )
                        }
                    }
                    items(state.recentSearches.take(6), key = { "rec_q_$it" }) { recent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clickable {
                                    V710Haptics.scrubTick(view)
                                    actions.onSearchQueryChange(recent)
                                }
                                .padding(horizontal = V710Dimens.DefaultPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.SearchTab,
                                contentDescription = null,
                                tint = colors.labelTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = recent,
                                style = V710Typography.BodyMedium,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 2-Column Duotone Photo Browse Categories (matches Apple Music 7.1.0: no section header, zero tilted icon boxes)
                item(key = "search_cats_spacer") {
                    Spacer(Modifier.height(14.dp))
                }
                val categoryArtPool = (state.recommendedTracks + state.tracks + state.libraryTracks)
                    .mapNotNull { it.artUrl?.takeIf(String::isNotBlank) }
                    .distinct()
                val grayscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                itemsIndexed(browseCategories.chunked(V710Dimens.LandingSearchColumns), key = { _, pair -> pair.first().first }) { rowIdx, pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = V710Dimens.DefaultPadding, vertical = 5.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEachIndexed { colIdx, (label, c1, c2) ->
                            val artUrl = categoryArtPool.getOrNull((rowIdx * 2 + colIdx) % categoryArtPool.size.coerceAtLeast(1))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(106.dp)
                                    .clip(RoundedCornerShape(V710Dimens.RadiusL))
                                    .background(Brush.linearGradient(listOf(c1, c2)))
                                    .border(
                                        V710Dimens.MaterialStroke,
                                        Color.White.copy(alpha = 0.14f),
                                        RoundedCornerShape(V710Dimens.RadiusL),
                                    )
                                    .clickable {
                                        V710Haptics.scrubTick(view)
                                        onNavigate(
                                            V710Route.SearchCategoryHub(
                                                title = label,
                                                accentStartHex = c1.toArgb().toLong() and 0xFFFFFFFFL,
                                                accentEndHex = c2.toArgb().toLong() and 0xFFFFFFFFL,
                                            ),
                                        )
                                    },
                            ) {
                                if (artUrl != null) {
                                    V710Artwork(
                                        artUrl = artUrl,
                                        contentDescription = null,
                                        cornerRadius = V710Dimens.RadiusL,
                                        strokeColor = null,
                                        decodeSizePx = 256,
                                        colorFilter = grayscaleFilter,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { alpha = 0.42f },
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    c1.copy(alpha = 0.35f),
                                                    c2.copy(alpha = 0.65f),
                                                ),
                                            ),
                                        ),
                                )
                                Text(
                                    text = label,
                                    style = V710Typography.BodyLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            } else if (state.isSearching) {
                item(key = "search_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentRed,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            } else {
                val tracks = if (searchScopeLibrary) state.librarySearchResults else state.searchResults
                val hasAny = tracks.isNotEmpty() ||
                    (!searchScopeLibrary && (state.searchArtists.isNotEmpty() || state.searchAlbums.isNotEmpty() || state.searchPlaylists.isNotEmpty()))

                if (!hasAny) {
                    item(key = "search_empty") {
                        Text(
                            text = "No results for \"${state.searchQuery}\"",
                            style = V710Typography.BodyLarge,
                            color = colors.labelSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = V710Dimens.SearchNoResultsPadding * 2),
                        )
                    }
                } else {
                    if (!searchScopeLibrary && state.searchArtists.isNotEmpty()) {
                        item(key = "sr_artists_hdr") { V710SectionHeader(title = "Artists", colors = colors) }
                        item(key = "sr_artists_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.searchArtists.take(10), key = { "sa_${it.id}" }) { artist ->
                                    V710CollectionCard(
                                        collection = artist,
                                        colors = colors,
                                        cardWidth = 108.dp,
                                        onClick = { actions.onOpenCollection(artist.browseId, false) },
                                    )
                                }
                            }
                        }
                    }

                    if (!searchScopeLibrary && state.searchAlbums.isNotEmpty()) {
                        item(key = "sr_albums_hdr") { V710SectionHeader(title = "Albums", colors = colors) }
                        item(key = "sr_albums_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.searchAlbums.take(10), key = { "salb_${it.id}" }) { album ->
                                    V710CollectionCard(
                                        collection = album,
                                        colors = colors,
                                        cardWidth = 148.dp,
                                        onClick = { actions.onOpenCollection(album.browseId, false) },
                                    )
                                }
                            }
                        }
                    }

                    // Previously ignored searchPlaylists now wired!
                    if (!searchScopeLibrary && state.searchPlaylists.isNotEmpty()) {
                        item(key = "sr_playlists_hdr") { V710SectionHeader(title = "Playlists", colors = colors) }
                        item(key = "sr_playlists_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.searchPlaylists.take(10), key = { "spl_${it.id}" }) { pl ->
                                    V710CollectionCard(
                                        collection = pl,
                                        colors = colors,
                                        cardWidth = 148.dp,
                                        onClick = { actions.onOpenCollection(pl.browseId, pl.isApplePlaylist) },
                                    )
                                }
                            }
                        }
                    }

                    if (tracks.isNotEmpty()) {
                        item(key = "sr_songs_hdr") { V710SectionHeader(title = "Songs", colors = colors) }
                        items(tracks, key = { "sr_trk_${it.id}" }) { track ->
                            V710TrackRow(
                                track = track,
                                colors = colors,
                                isCurrent = state.currentTrack?.id == track.id,
                                isPlaying = state.isPlaying,
                                isFavorite = track.id in state.favoriteTrackIds,
                                artworkSize = V710Dimens.SearchListImageSize,
                                onClick = {
                                    V710Haptics.confirm(view)
                                    actions.onAddRecentSearch(state.searchQuery.trim())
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
}

// ---------------------------------------------------------------------------
// 6. COLLECTION DETAIL — Full-Bleed Parallax Hero, Sticky Top Bar, Track Numbers & Footer
// ---------------------------------------------------------------------------

@Composable
fun V710CollectionDetailScreen(
    detail: AppleCollectionDetailState,
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenTrackActions: (AppleTrack) -> Unit,
) {
    val view = LocalView.current
    val listState = rememberLazyListState()
    val isArtist = detail.type.equals("ARTIST", ignoreCase = true)
    val isAlbum = detail.type.equals("ALBUM", ignoreCase = true)
    val isPinned = detail.browseId in state.pinnedBrowseIds
    val firstTrack = detail.tracks.firstOrNull()
    var noteExpanded by remember { mutableStateOf(false) }

    val showStickyTitle by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 380
        }
    }
    val stickyAlpha by animateFloatAsState(
        targetValue = if (showStickyTitle) 1f else 0f,
        animationSpec = tween(V710Motion.ActivityFadeInMs, easing = V710Motion.FastOutSlowInEasing),
        label = "detail_sticky_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            // Artist = full-bleed parallax hero (HeaderUberGradientHeight 250dp); Album/Playlist = centered 300dp cover art (72dp horiz margin, 10dp shadow)
            item(key = "detail_hero") {
                Box(modifier = Modifier.fillMaxWidth()) {
                if (isArtist) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(450.dp)
                            .clipToBounds(),
                    ) {
                        V710Artwork(
                            artUrl = detail.artUrl ?: firstTrack?.artUrl,
                            artRes = firstTrack?.artRes,
                            contentDescription = detail.title,
                            cornerRadius = 0.dp,
                            strokeColor = null,
                            decodeSizePx = 768,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val scroll = if (listState.firstVisibleItemIndex == 0) {
                                        listState.firstVisibleItemScrollOffset.toFloat()
                                    } else {
                                        900f
                                    }
                                    translationY = scroll * 0.35f
                                    alpha = (1f - (scroll / 750f)).coerceIn(0f, 1f)
                                },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(V710Dimens.ArtistGradientHeight)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(colors.artistGradientTop, Color.Transparent),
                                    ),
                                ),
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(V710Dimens.HeaderUberGradientHeight)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            colors.artistGradientBottom,
                                            colors.motionLegibilityBase,
                                            colors.background,
                                        ),
                                    ),
                                ),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isArtist) {
                                Modifier.padding(top = 358.dp)
                            } else {
                                Modifier
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(top = 56.dp)
                            },
                        )
                        .padding(horizontal = V710Dimens.DefaultPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!isArtist) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = V710Dimens.HeaderNonUberCoverArtMarginHoriz - V710Dimens.DefaultPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            V710Artwork(
                                artUrl = detail.artUrl ?: firstTrack?.artUrl,
                                artRes = firstTrack?.artRes,
                                contentDescription = detail.title,
                                cornerRadius = V710Dimens.RadiusL,
                                shadowElevation = V710Dimens.HeaderNonUberCoverArtShadow,
                                strokeColor = colors.materialStroke.copy(alpha = 0.28f),
                                decodeSizePx = 768,
                                modifier = Modifier
                                    .widthIn(max = V710Dimens.HeaderNonUberCoverArtSize)
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                        }
                        Spacer(Modifier.height(15.dp))
                    }
                    Text(
                        text = detail.title,
                        style = if (isArtist) {
                            V710Typography.HeaderPageATitle.copy(
                                fontFamily = V710Fonts.InterDisplayBold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                lineHeight = 38.sp,
                            )
                        } else {
                            V710Typography.HeaderPageATitle
                        },
                        color = if (isArtist) Color.White else colors.labelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    if (!isArtist && detail.subtitle.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detail.subtitle,
                            style = V710Typography.PlayerSubtitle,
                            color = colors.labelSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (!isArtist && !detail.meta.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detail.meta,
                            style = V710Typography.Timestamp,
                            color = colors.labelSecondary,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Apple Music 7.1.0 verified centered 3-button action group
                    val circleGlassBg = if (isArtist) {
                        Color.White.copy(alpha = 0.18f)
                    } else if (colors.isDark) {
                        Color(0xCC242426)
                    } else {
                        colors.tertiaryBackground
                    }
                    val artistIconTint = if (isArtist) Color.White else colors.labelPrimary
                    val primaryPillBg = if (isArtist || colors.isDark) Color.White else Color(0xFF1C1C1E)
                    val primaryPillFg = if (isArtist || colors.isDark) Color.Black else Color.White
                    if (isArtist) {
                        // Artist Detail (1000149634): Shuffle circle | Large white Play circle | Favorite circle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(circleGlassBg)
                                    .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape)
                                    .clickable {
                                        detail.tracks.firstOrNull()?.let { first ->
                                            V710Haptics.confirm(view)
                                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = true)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Artist Info",
                                    tint = artistIconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(primaryPillBg)
                                    .clickable {
                                        detail.tracks.firstOrNull()?.let { first ->
                                            V710Haptics.confirm(view)
                                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = false)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppleVectorIcons.Play,
                                    contentDescription = "Play Artist",
                                    tint = primaryPillFg,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(circleGlassBg)
                                    .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape)
                                    .clickable {
                                        V710Haptics.scrubTick(view)
                                        firstTrack?.let { actions.onToggleFavoriteTrack(it) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppleVectorIcons.StarOutline,
                                    contentDescription = "Favorite Artist",
                                    tint = artistIconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    } else {
                        // Playlist / Album Detail (1000149633): Shuffle circle | Wide white Play pill | Pin/Add circle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(V710Dimens.ButtonAHeight)
                                    .clip(CircleShape)
                                    .background(circleGlassBg)
                                    .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape)
                                    .clickable {
                                        detail.tracks.firstOrNull()?.let { first ->
                                            V710Haptics.confirm(view)
                                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = true)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = colors.labelPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .widthIn(min = 168.dp)
                                    .height(V710Dimens.ButtonAHeight)
                                    .clip(CircleShape)
                                    .background(primaryPillBg)
                                    .clickable {
                                        detail.tracks.firstOrNull()?.let { first ->
                                            V710Haptics.confirm(view)
                                            actions.onPlayCollectionTracks(detail.tracks, first, shuffle = false)
                                        }
                                    }
                                    .padding(horizontal = 32.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = AppleVectorIcons.Play,
                                    contentDescription = null,
                                    tint = primaryPillFg,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Play",
                                    style = V710Typography.BodyLarge,
                                    color = primaryPillFg,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(V710Dimens.ButtonAHeight)
                                    .clip(CircleShape)
                                    .background(circleGlassBg)
                                    .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape)
                                    .clickable {
                                        V710Haptics.scrubTick(view)
                                        actions.onTogglePinCollection(
                                            AppleCollectionSummary(
                                                id = detail.browseId,
                                                browseId = detail.browseId,
                                                title = detail.title,
                                                subtitle = detail.subtitle,
                                                artUrl = detail.artUrl ?: firstTrack?.artUrl,
                                                type = detail.type,
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Pin to Library",
                                    tint = colors.labelPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    // Artist Latest Release glass card matching Apple Music 7.1.0 (1000150046)
                    val latestAlbum = if (isArtist) detail.albums.firstOrNull() else null
                    if (latestAlbum != null) {
                        Spacer(Modifier.height(28.dp))
                        val cardBg = if (colors.isDark) Color(0xDD1C1C1E) else colors.secondaryBackground
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(V710Dimens.MaterialStroke, colors.materialStroke, RoundedCornerShape(16.dp))
                                .clickable {
                                    V710Haptics.scrubTick(view)
                                    actions.onOpenCollection(latestAlbum.browseId, latestAlbum.isApplePlaylist)
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            V710Artwork(
                                artUrl = latestAlbum.artUrl,
                                artRes = detail.tracks.firstOrNull()?.artRes,
                                contentDescription = latestAlbum.title,
                                cornerRadius = 10.dp,
                                decodeSizePx = 256,
                                modifier = Modifier.size(84.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latestAlbum.subtitle.ifBlank { "Latest Release" },
                                    style = V710Typography.Timestamp,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = latestAlbum.title,
                                    style = V710Typography.BodyLarge.copy(fontFamily = V710Fonts.InterSemiBold, fontWeight = FontWeight.SemiBold),
                                    color = colors.labelPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = latestAlbum.type.lowercase().replaceFirstChar { it.uppercase() },
                                    style = V710Typography.Timestamp,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        V710Haptics.confirm(view)
                                        actions.onTogglePinCollection(latestAlbum)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add Latest Release",
                                        tint = colors.labelPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(11.dp))
                    }

                    // Expandable Editorial Note (Albums/Playlists only; Artist Detail flows directly Latest Release -> Top Songs)
                    val note = if (isArtist) null else firstTrack?.editorialNote?.takeIf { it.isNotBlank() }
                    if (note != null) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = note,
                            style = V710Typography.RowSubtitle,
                            color = colors.labelSecondary,
                            maxLines = if (noteExpanded) 12 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { noteExpanded = !noteExpanded },
                        )
                    }
                }
                }
            }

            if (detail.isLoading || state.isLoadingCollection) {
                item(key = "detail_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentRed,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            } else {
                if (isArtist && detail.tracks.isNotEmpty()) {
                    item(key = "detail_top_songs_hdr") {
                        V710SectionHeader(
                            title = "Top Songs",
                            colors = colors,
                            onClick = {
                                detail.tracks.firstOrNull()?.let { first ->
                                    actions.onPlayCollectionTracks(detail.tracks, first, shuffle = false)
                                }
                            },
                        )
                    }
                }

                val keyedDetailTracks = run {
                    val seen = HashMap<String, Int>()
                    detail.tracks.map { t ->
                        val n = (seen[t.id] ?: 0) + 1
                        seen[t.id] = n
                        (if (n == 1) "dt_${t.id}" else "dt_${t.id}_$n") to t
                    }
                }
                itemsIndexed(keyedDetailTracks, key = { _, pair -> pair.first }) { idx, (_, track) ->
                    V710TrackRow(
                        track = track,
                        colors = colors,
                        isCurrent = state.currentTrack?.id == track.id,
                        isPlaying = state.isPlaying,
                        isFavorite = track.id in state.favoriteTrackIds,
                        trackNumber = if (isAlbum) idx + 1 else null,
                        isPopular = isAlbum && idx < 3,
                        showDuration = !isArtist,
                        onClick = {
                            V710Haptics.confirm(view)
                            actions.onPlayCollectionTracks(detail.tracks, track, shuffle = false)
                        },
                        onMoreClick = { onOpenTrackActions(track) },
                        onSwipePlayNext = { actions.onPlayNextInQueue(track) },
                        onSwipeDownload = { actions.onDownloadTrack(track) },
                    )
                }

                if (detail.albums.isNotEmpty()) {
                    item(key = "detail_albums_hdr") {
                        V710SectionHeader(title = if (isArtist) "Essential Albums" else "More Like This", colors = colors)
                    }
                    if (isArtist) {
                        itemsIndexed(detail.albums, key = { _, alb -> "dalb_ed_${alb.id}" }) { idx, alb ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            V710Haptics.scrubTick(view)
                                            actions.onOpenCollection(alb.browseId, alb.isApplePlaylist)
                                        }
                                        .padding(horizontal = V710Dimens.DefaultPadding, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    V710Artwork(
                                        artUrl = alb.artUrl,
                                        contentDescription = alb.title,
                                        cornerRadius = 10.dp,
                                        decodeSizePx = 256,
                                        modifier = Modifier.size(76.dp),
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = alb.title,
                                            style = V710Typography.BodyLarge.copy(fontFamily = V710Fonts.InterSemiBold, fontWeight = FontWeight.SemiBold),
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (alb.subtitle.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = alb.subtitle,
                                                style = V710Typography.RowSubtitle,
                                                color = colors.labelSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.labelTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (idx < detail.albums.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = V710Dimens.DefaultPadding + 90.dp),
                                        thickness = V710Dimens.HairlineDivider,
                                        color = colors.separator.copy(alpha = 0.45f),
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "detail_albums_row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = V710Dimens.DefaultPadding),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(detail.albums, key = { "dalb_${it.id}" }) { alb ->
                                    V710CollectionCard(
                                        collection = alb,
                                        colors = colors,
                                        onClick = { actions.onOpenCollection(alb.browseId, alb.isApplePlaylist) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Artist About Bio or Album Release Date & Copyright Footer
                item(key = "detail_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = V710Dimens.DefaultPadding, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isArtist && !firstTrack?.artistBio.isNullOrBlank()) {
                            Text(
                                text = "About ${detail.title}",
                                style = V710Typography.SectionTitle,
                                color = colors.labelPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = firstTrack?.artistBio.orEmpty(),
                                style = V710Typography.BodyMedium,
                                color = colors.labelSecondary,
                            )
                        } else {
                            val totalMin = (detail.tracks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
                            if (!firstTrack?.releaseDate.isNullOrBlank()) {
                                Text(
                                    text = firstTrack?.releaseDate.orEmpty(),
                                    style = V710Typography.CardSubtitle,
                                    color = colors.labelSecondary,
                                )
                            }
                            if (detail.tracks.isNotEmpty()) {
                                Text(
                                    text = "${detail.tracks.size} songs, $totalMin minutes",
                                    style = V710Typography.CardSubtitle,
                                    color = colors.labelSecondary,
                                )
                            }
                            if (!firstTrack?.copyright.isNullOrBlank()) {
                                Text(
                                    text = firstTrack?.copyright.orEmpty(),
                                    style = V710Typography.Timestamp,
                                    color = colors.labelTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Persistent Collapsing Sticky Top Bar (Back button NEVER scrolls away!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(colors.materialBg.copy(alpha = stickyAlpha))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f * (1f - stickyAlpha)))
                    .clickable {
                        V710Haptics.scrubTick(view)
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppleVectorIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = if (stickyAlpha > 0.5f) colors.accentRed else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = detail.title,
                style = V710Typography.BodyLarge,
                color = colors.labelPrimary.copy(alpha = stickyAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Share + Overflow circular buttons matching Apple Music 7.1.0 (1000150046)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f * (1f - stickyAlpha)))
                        .border(V710Dimens.MaterialStroke, Color.White.copy(alpha = 0.20f * (1f - stickyAlpha)), CircleShape)
                        .clickable {
                            V710Haptics.scrubTick(view)
                            actions.onTogglePinCollection(
                                AppleCollectionSummary(
                                    id = detail.browseId,
                                    browseId = detail.browseId,
                                    title = detail.title,
                                    subtitle = detail.subtitle,
                                    artUrl = detail.artUrl,
                                    type = detail.type,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = if (stickyAlpha > 0.5f) colors.labelPrimary else Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f * (1f - stickyAlpha)))
                        .border(V710Dimens.MaterialStroke, Color.White.copy(alpha = 0.20f * (1f - stickyAlpha)), CircleShape)
                        .clickable {
                            V710Haptics.scrubTick(view)
                            detail.tracks.firstOrNull()?.let(onOpenTrackActions)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppleVectorIcons.MoreVert,
                        contentDescription = "More Options",
                        tint = if (stickyAlpha > 0.5f) colors.labelPrimary else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
