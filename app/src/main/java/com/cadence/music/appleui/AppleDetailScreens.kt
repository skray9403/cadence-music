package com.cadence.music.appleui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.TrimBlackBarsTransformation
import com.cadence.music.ui.screens.CoverAspect
import android.content.Intent
import com.cadence.music.applebridge.AppleCollectionDetailState
import com.cadence.music.applebridge.AppleCollectionSummary
import com.slapps.cupertino.CupertinoActivityIndicator
import com.slapps.cupertino.CupertinoHorizontalDivider
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.outlined.ChevronForward
import com.slapps.cupertino.icons.outlined.Shuffle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Pure-Kotlin smoothstep helper for the measured Ed Sheeran scroll-blur and docking curves.
 */
private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Computes continuous vertical scroll distance (in px) from the top of a detail LazyColumn.
 * Item 0 is always the full-bleed hero spacer/overlay header, so when index > 0 the hero
 * has scrolled past [heroHeightPx] (guaranteed peak blur & docked top bar).
 */
private fun LazyListState.detailScrollPx(heroHeightPx: Float): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat()
    else heroHeightPx + firstVisibleItemScrollOffset.toFloat()

/**
 * Full-bleed parallax, elastic-stretch, and progressive scroll-blur hero background shared by
 * Artist Detail and Album/Playlist Detail.
 *
 * Calibrated 1:1 against the 9-frame Ed Sheeran Apple Music Android sequence (1000147528..36):
 * - Overscroll pull-down: anchors at top center (`TransformOrigin(0.5f, 0f)`) and scales smoothly
 *   upward (`~1.21x` at `+134.4 dp` pull) with 0% blur.
 * - Upward scroll parallax: `0.41x` (`DetailHeroParallaxFactor`).
 * - Progressive blur ramp: 0% blur for `0..175 dp`, smoothstep ramp across `175..260 dp` using a
 *   pre-blurred pure-Kotlin Coil layer (`ProgressiveArtTransformation`) crossfaded strictly inside
 *   `graphicsLayer` (zero per-frame recompositions, pure Kotlin/Compose, works on all APIs).
 * - Progressive darkening scrim: `0f` at `120 dp` -> `0.58f` at `270 dp` -> `0.68f` at `350 dp`.
 */
@Composable
private fun FullBleedDetailHeroBackdrop(
    track: AppleTrack,
    heroHeight: Dp,
    fadeIntoColor: Color,
    listState: LazyListState,
    overscrollState: AppleElasticOverscrollState,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val heroHeightPx = with(density) { heroHeight.toPx() }
    val blurStartPx = with(density) { AppleRuler.DetailHeroBlurStartDp.toPx() }
    val blurPeakPx = with(density) { AppleRuler.DetailHeroBlurPeakDp.toPx() }
    val scrimStartPx = with(density) { 120.dp.toPx() }
    val scrimMidPx = with(density) { 270.dp.toPx() }
    val scrimEndPx = with(density) { 350.dp.toPx() }

    val artUrl = track.artUrl?.trim()?.takeIf { it.isNotEmpty() }
    val sharpRequest = remember(context, artUrl) {
        artUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .memoryCacheKey("detail_sharp_$it")
                .crossfade(160)
                .build()
        }
    }
    val blurredData: Any? = artUrl ?: track.artRes.takeIf { it != 0 }
    val blurredRequest = remember(context, blurredData) {
        blurredData?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(480)
                .memoryCacheKey("detail_blur_$it")
                .transformations(
                    TrimBlackBarsTransformation(),
                    ProgressiveArtTransformation(CoverAspect, blurFraction = 0.088f),
                )
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .graphicsLayer {
                val scrollPx = listState.detailScrollPx(heroHeightPx)
                val overshootPx = overscrollState.overshootPx.coerceAtLeast(0f)
                if (!reduceMotion && overshootPx > 0f) {
                    val stretchScale = 1f + (overshootPx / heroHeightPx.coerceAtLeast(1f)).coerceIn(0f, 0.35f)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = stretchScale
                    scaleY = stretchScale
                    translationY = 0f
                } else {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = 1f
                    scaleY = 1f
                    translationY = if (reduceMotion) 0f else -scrollPx * 0.85f
                }
            }
    ) {
        // 1. Sharp full-bleed artwork/portrait layer
        if (sharpRequest != null) {
            AsyncImage(
                model = sharpRequest,
                contentDescription = "${track.title} hero artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (track.artRes != 0) {
            Image(
                painter = painterResource(id = track.artRes),
                contentDescription = "${track.title} hero artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MinimalArtworkPlaceholder(modifier = Modifier.fillMaxSize())
        }

        // 2. Pre-blurred pure-Kotlin layer crossfaded smoothly across 175dp..260dp in graphicsLayer
        if (blurredRequest != null) {
            AsyncImage(
                model = blurredRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val overshootPx = overscrollState.overshootPx
                        val scrollPx = listState.detailScrollPx(heroHeightPx)
                        val overscrollFade = 1f - (overshootPx / 16f).coerceIn(0f, 1f)
                        alpha = smoothstep(blurStartPx, blurPeakPx, scrollPx) * overscrollFade
                    }
            )
        }

        // 3. Progressive scroll darkening scrim (0f at 120dp -> 0.58f at 270dp -> 0.68f at 350dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scrollPx = listState.detailScrollPx(heroHeightPx)
                    alpha = when {
                        overscrollState.overshootPx > 1f -> 0f
                        scrollPx <= scrimStartPx -> 0f
                        scrollPx <= scrimMidPx ->
                            smoothstep(scrimStartPx, scrimMidPx, scrollPx) * 0.28f
                        else ->
                            0.28f + smoothstep(scrimMidPx, scrimEndPx, scrollPx) * 0.14f
                    }
                }
                .background(fadeIntoColor)
        )

        // 4. Static multi-stop top status-bar contrast + bottom fade into page backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val gradient = Brush.verticalGradient(
                        0.00f to Color.Black.copy(alpha = 0.52f),
                        0.10f to Color.Black.copy(alpha = 0.28f),
                        0.24f to Color.Transparent,
                        0.46f to Color.Transparent,
                        0.72f to fadeIntoColor.copy(alpha = 0.58f),
                        0.89f to fadeIntoColor.copy(alpha = 0.92f),
                        1.00f to fadeIntoColor,
                    )
                    onDrawBehind {
                        drawRect(brush = gradient)
                    }
                }
        )
    }
}

/**
 * Album / Playlist Detail screen matching Apple Music Android 1:1 (`1000147525.png`, `1000147526.png`, `1000147527.png`):
 * - Full-bleed artwork hero extending behind status bar, fading seamlessly into artwork-tinted dark backdrop
 * - Circular frosted top chrome (`←` left, `Share` + `⋮` right) with docked title on scroll
 * - Centered bold title, tappable artist/curator subtitle, Genre • Year • Lossless metadata
 * - Centered 3-control action row: circular frosted Shuffle + wide solid white `▶ Play` pill + circular frosted `+`
 * - 2-line editorial note with inline bold white `MORE` expansion toggle
 * - Album numbered tracklist (or Playlist thumbnail tracklist) with `48dp` `⋮` touch targets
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
    isPlaylist: Boolean = false,
    activeCollection: AppleCollectionDetailState? = null,
    isLoadingCollection: Boolean = false,
    isPinned: Boolean = false,
    onPlayTracks: ((List<AppleTrack>, AppleTrack, Boolean) -> Unit)? = null,
    onPlayNextInQueue: ((AppleTrack) -> Unit)? = null,
    onShare: () -> Unit = {},
    onAddToLibrary: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val overscrollState = rememberAppleElasticOverscrollState()
    val density = LocalDensity.current
    val heroHeightPx = with(density) { AppleRuler.AlbumHeroHeight.toPx() }
    val dockStartPx = with(density) { AppleRuler.DetailHeroDockStartDp.toPx() }
    val dockEndPx = with(density) { AppleRuler.DetailHeroDockEndDp.toPx() }
    val maxOverscrollPx = with(density) { AppleRuler.DetailHeroMaxOverscrollDp.toPx() }

    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val topBarDockAlpha by remember {
        derivedStateOf {
            val scrollPx = listState.detailScrollPx(heroHeightPx)
            smoothstep(dockStartPx, dockEndPx, scrollPx)
        }
    }

    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestOnScrollCollapse by rememberUpdatedState(onScrollCollapseSignal)
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && overscrollState.overshootPx <= 0.5f) {
                    latestOnScrollCollapse(-available.y, latestIsAtTop)
                }
                return Offset.Zero
            }
        }
    }

    val context = LocalContext.current
    val resolvedHeroTrack = remember(track, activeCollection) {
        val colArt = activeCollection?.artUrl?.takeIf { it.isNotBlank() }
        val colTitle = activeCollection?.title?.takeIf { it.isNotBlank() }
        val colSub = activeCollection?.subtitle?.takeIf { it.isNotBlank() }
        track.copy(
            album = colTitle ?: track.album,
            primaryArtist = colSub ?: track.primaryArtist,
            artist = colSub ?: track.artist,
            artUrl = colArt ?: track.artUrl,
        )
    }
    val albumTracks = remember(track.id, allTracks, activeCollection) {
        val colTracks = activeCollection?.tracks.orEmpty()
        if (colTracks.isNotEmpty()) {
            colTracks
        } else {
            val companions = allTracks.filter { it.id != track.id }.take(5)
            listOf(track) + companions
        }
    }
    val totalMinutes = remember(albumTracks) {
        (albumTracks.sumOf { it.durationSec } / 60).coerceAtLeast(1)
    }
    val albumTitle = activeCollection?.title?.takeIf { it.isNotBlank() } ?: track.displayAlbum
    val hazeState = rememberHazeState()

    // Extract artwork-tinted dark backdrop (matches #2A1E24 / #24231E in Apple refs)
    val artData: Any? = resolvedHeroTrack.artUrl?.takeIf { it.isNotBlank() } ?: resolvedHeroTrack.artRes.takeIf { it != 0 }
    val chromaPalette = rememberAppleChromaBackdropPalette(
        data = artData,
        paletteKey = "album_detail_${track.id}|${track.artUrl.orEmpty()}|${track.artRes}",
    )
    val tintedBackdrop = remember(chromaPalette.bottom) {
        val clamped = AppleBackdropUtils.clampBackdropForWhiteText(
            argb = chromaPalette.bottom.toArgbInt(),
            maxLuminance = 0.08f,
        )
        Color(clamped)
    }

    var isNoteExpanded by rememberSaveable(track.id) { mutableStateOf(false) }
    var isAddedToLibrary by rememberSaveable(track.id, isPinned) { mutableStateOf(isPinned) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(tintedBackdrop)
    ) {
        val useTwoPaneLandscape = maxWidth >= 600.dp && maxHeight < 700.dp
        if (useTwoPaneLandscape) {
            Row(modifier = Modifier.fillMaxSize().displayCutoutPadding()) {
                Column(
                    modifier = Modifier.weight(0.42f).fillMaxHeight().padding(start = 20.dp, end = 16.dp, top = 56.dp, bottom = bottomContentPadding.coerceAtMost(24.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val artSize = minOf(this@BoxWithConstraints.maxWidth * 0.28f, this@BoxWithConstraints.maxHeight * 0.46f).coerceIn(136.dp, 240.dp)
                    EditorialArtwork(track = resolvedHeroTrack, cornerRadius = 12.dp, modifier = Modifier.size(artSize))
                    Spacer(Modifier.height(12.dp))
                    Text(text = albumTitle, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(text = resolvedHeroTrack.primaryArtist, color = ApplePalette.BrandRed, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { onOpenArtist(resolvedHeroTrack.primaryArtist) })
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FrostedDetailCircleButton(icon = CupertinoIcons.Outlined.Shuffle, contentDescription = "Shuffle", size = 44.dp, onClick = { val first = albumTracks.firstOrNull() ?: track; if (onPlayTracks != null) onPlayTracks(albumTracks, first, true) else onSelectTrack(first, true) })
                        Box(modifier = Modifier.height(44.dp).width(128.dp).clip(CircleShape).background(Color.White).clickable { val first = albumTracks.firstOrNull() ?: track; if (onPlayTracks != null) onPlayTracks(albumTracks, first, false) else onSelectTrack(first, false) }, contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(AppleVectorIcons.Play, null, tint = ApplePalette.DetailPlayInk, modifier = Modifier.size(16.dp))
                                Text("Play", color = ApplePalette.DetailPlayInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        FrostedDetailCircleButton(icon = AppleVectorIcons.PlusIcon, contentDescription = if (isAddedToLibrary) "In Library" else "Add to Library", size = 44.dp, tint = if (isAddedToLibrary) ApplePalette.BrandRed else Color.White, onClick = { isAddedToLibrary = !isAddedToLibrary; onAddToLibrary() })
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.weight(0.58f).fillMaxHeight(), contentPadding = PaddingValues(top = 56.dp, bottom = bottomContentPadding, end = 20.dp)) {
                    if (isLoadingCollection && activeCollection == null) {
                        item(key = "alb_land_loading") { Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) { CupertinoActivityIndicator(color = ApplePalette.VibrancySecondary) } }
                    } else {
                        itemsIndexed(albumTracks, key = { idx, item -> "alb_land_${item.id}_$idx" }) { idx, item ->
                            val isCurrent = item.id == currentTrack.id
                            Row(modifier = Modifier.fillMaxWidth().clickable { if (onPlayTracks != null) onPlayTracks(albumTracks, item, false) else onSelectTrack(item, false) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "${idx + 1}", color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancySecondary, fontSize = 14.sp, modifier = Modifier.width(28.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = item.title, color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (isPlaylist && item.artist.isNotBlank()) { Text(text = item.artist, color = ApplePalette.VibrancySecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                                Icon(imageVector = AppleVectorIcons.MoreVert, contentDescription = "More options for ${item.title}", tint = ApplePalette.VibrancySecondary, modifier = Modifier.size(20.dp).clickable { onPlayNextInQueue?.invoke(item) })
                            }
                            CupertinoHorizontalDivider(color = ApplePalette.HairlineDark, thickness = AppleRuler.HairlineWidth)
                        }
                        item(key = "alb_land_footer") { Text(text = "${albumTracks.size} songs, $totalMinutes minutes", color = ApplePalette.VibrancySecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) }
                    }
                }
            }
            DetailTopBar(title = albumTitle, topBarTitleAlphaProvider = { 0f }, dockBackgroundColor = tintedBackdrop, hazeState = hazeState, reduceMotion = reduceMotion, onBack = onBack, onShare = { val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, albumTitle); putExtra(Intent.EXTRA_TEXT, "Listen to $albumTitle by ${resolvedHeroTrack.primaryArtist} on Cadence") }; runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share $albumTitle")) }; onShare() }, onMore = { isAddedToLibrary = !isAddedToLibrary; onAddToLibrary() })
            return@BoxWithConstraints
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
        // Pinned full-bleed hero behind LazyColumn (stretches on overscroll, parallaxes & blurs on scroll)
        FullBleedDetailHeroBackdrop(
            track = resolvedHeroTrack,
            heroHeight = AppleRuler.AlbumHeroHeight,
            fadeIntoColor = tintedBackdrop,
            listState = listState,
            overscrollState = overscrollState,
            reduceMotion = reduceMotion,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .appleVerticalElasticOverscroll(
                    enabled = !reduceMotion,
                    maxStretchPx = maxOverscrollPx,
                    state = overscrollState,
                    applyTranslation = true,
                ),
            contentPadding = PaddingValues(bottom = bottomContentPadding)
        ) {
            // 1. Hero overlay header (title + artist + metadata + 3-button action row + editorial note)
            item(key = "album_hero_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(332.dp))

                    Text(
                        text = albumTitle,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = track.primaryArtist,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenArtist(track.primaryArtist) }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )

                    Spacer(Modifier.height(6.dp))

                    // Metadata line: "Genre • Year • [LosslessWave] Lossless"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        val metaPrefix = remember(track.id) {
                            listOfNotNull(track.displayGenre, track.displayYear)
                                .joinToString(" • ")
                        }
                        if (metaPrefix.isNotEmpty()) {
                            Text(
                                text = "$metaPrefix • ",
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Icon(
                            imageVector = AppleVectorIcons.LosslessWave,
                            contentDescription = null,
                            tint = ApplePalette.VibrancySecondary,
                            modifier = Modifier.size(width = 16.dp, height = 11.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPlaylist) "Lossless" else "Lossless",
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Centered 3-control action row: Shuffle (48dp frosted) + Play (160x48dp white pill) + Add (48dp frosted)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedDetailCircleButton(
                            icon = CupertinoIcons.Outlined.Shuffle,
                            contentDescription = "Shuffle",
                            size = AppleRuler.ArtistSecondaryCircleSize,
                            onClick = {
                                val pick = albumTracks.random()
                                if (onPlayTracks != null) onPlayTracks(albumTracks, pick, true) else onSelectTrack(pick, true)
                            }
                        )

                        // Wide solid white Play pill with dark ink
                        Row(
                            modifier = Modifier
                                .width(AppleRuler.AlbumPlayPillWidth)
                                .height(AppleRuler.AlbumPlayPillHeight)
                                .clip(CircleShape)
                                .background(Color.White)
                                .appleSpringPress(
                                    reduceMotion = reduceMotion,
                                    role = Role.Button,
                                    onClick = {
                                        val first = albumTracks.first()
                                        if (onPlayTracks != null) onPlayTracks(albumTracks, first, false) else onSelectTrack(first, true)
                                    },
                                ),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.Play,
                                contentDescription = null,
                                tint = ApplePalette.DetailPlayInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Play",
                                color = ApplePalette.DetailPlayInk,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        FrostedDetailCircleButton(
                            icon = AppleVectorIcons.PlusIcon,
                            contentDescription = if (isAddedToLibrary) "Added to Library" else "Add to Library",
                            size = AppleRuler.ArtistSecondaryCircleSize,
                            tint = if (isAddedToLibrary) ApplePalette.BrandRed else Color.White,
                            onClick = {
                                isAddedToLibrary = !isAddedToLibrary
                                onAddToLibrary()
                            }
                        )
                    }

                    if (track.editorialNote.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        ExpandableEditorialNote(
                            note = track.editorialNote,
                            expanded = isNoteExpanded,
                            onToggle = { isNoteExpanded = !isNoteExpanded },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }

            item(key = "album_top_divider") {
                CupertinoHorizontalDivider(
                    color = ApplePalette.HairlineDark,
                    thickness = AppleRuler.HairlineWidth,
                    modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter)
                )
            }

            if (isLoadingCollection && activeCollection == null) {
                item(key = "album_loading_indicator") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CupertinoActivityIndicator()
                    }
                }
            }

            // 2. Tracklist rows (Album numbered style or Playlist thumbnail style)
            itemsIndexed(albumTracks, key = { idx, item -> "album_${item.id}_$idx" }) { index, item ->
                val isCurrent = item.id == currentTrack.id
                if (isPlaylist) {
                    PlaylistDetailTrackRow(
                        item = item,
                        isCurrent = isCurrent,
                        isStarred = index == 1,
                        isPlaying = isPlaying,
                        animateEqualizer = animateEqualizer,
                        reduceMotion = reduceMotion,
                        onClick = {
                            if (onPlayTracks != null) onPlayTracks(albumTracks, item, false) else onSelectTrack(item, true)
                        },
                        onMore = {
                            if (onPlayNextInQueue != null) onPlayNextInQueue(item) else onOpenArtist(item.primaryArtist)
                        },
                    )
                } else {
                    AlbumDetailTrackRow(
                        index = index,
                        item = item,
                        isCurrent = isCurrent,
                        isPopular = index == 0,
                        isPlaying = isPlaying,
                        animateEqualizer = animateEqualizer,
                        reduceMotion = reduceMotion,
                        onClick = {
                            if (onPlayTracks != null) onPlayTracks(albumTracks, item, false) else onSelectTrack(item, true)
                        },
                        onMore = {
                            if (onPlayNextInQueue != null) onPlayNextInQueue(item) else onOpenArtist(item.primaryArtist)
                        },
                    )
                }
                CupertinoHorizontalDivider(
                    color = ApplePalette.HairlineDark,
                    thickness = AppleRuler.HairlineWidth,
                    modifier = Modifier.padding(
                        start = if (isPlaylist) 84.dp else 54.dp,
                        end = AppleRuler.BrowseGutter
                    )
                )
            }

            // 3. Footer (release date, track count, copyright)
            item(key = "album_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 22.dp)
                ) {
                    if (track.releaseDate.isNotBlank()) {
                        Text(
                            text = track.releaseDate,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        text = "${albumTracks.size} songs, $totalMinutes ${if (totalMinutes == 1) "minute" else "minutes"}",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 13.sp
                    )
                    if (track.copyright.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = track.copyright,
                            color = ApplePalette.VibrancyTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        }

        DetailTopBar(
            title = albumTitle,
            topBarTitleAlphaProvider = { topBarDockAlpha },
            dockBackgroundColor = tintedBackdrop,
            hazeState = hazeState,
            reduceMotion = reduceMotion,
            onBack = onBack,
            onShare = {
                onShare()
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "$albumTitle — ${resolvedHeroTrack.primaryArtist}")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share $albumTitle"))
                }
            },
            onMore = { onOpenArtist(resolvedHeroTrack.primaryArtist) }
        )
    }
}

/**
 * Artist Detail screen matching Apple Music Android 1:1 (Ed Sheeran 9-frame sequence `1000147528.png`..`1000147536.png`):
 * - Full-bleed hero poster behind status bar with measured `0.41x` parallax, `1.21x` elastic overscroll stretch,
 *   and progressive scroll blur (`0dp..175dp` sharp -> `175dp..260dp` smoothstep peak blur)
 * - Floating circular frosted top bar (`←` left, `Share` + `⋮` right) with `artistName` docking at `220dp..285dp`
 * - Centered `34sp Bold` artist name + centered 3-button row (`i` 48dp frosted, `▶` 72dp white, `☆` 48dp frosted)
 * - Frosted rounded `Latest Release` card (`120dp` tall, `84dp` art, date/title/subtitle, `+` circle)
 * - `Top Songs >` section with `⋮` overflow targets + `Essential Albums` horizontal rail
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
    activeCollection: AppleCollectionDetailState? = null,
    isLoadingCollection: Boolean = false,
    isPinned: Boolean = false,
    onPlayTracks: ((List<AppleTrack>, AppleTrack, Boolean) -> Unit)? = null,
    onOpenCollection: (AppleCollectionSummary) -> Unit = {},
    onPlayNextInQueue: ((AppleTrack) -> Unit)? = null,
    onDownloadTrack: ((AppleTrack) -> Unit)? = null,
    onShare: () -> Unit = {},
    onToggleFavorite: (Boolean) -> Unit = {},
    onShowBio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val overscrollState = rememberAppleElasticOverscrollState()
    val density = LocalDensity.current
    val heroHeightPx = with(density) { AppleRuler.ArtistHeroHeight.toPx() }
    val dockStartPx = with(density) { AppleRuler.ArtistHeroDockStartDp.toPx() }
    val dockEndPx = with(density) { AppleRuler.ArtistHeroDockEndDp.toPx() }
    val heroTitleFadeStartPx = with(density) { 260.dp.toPx() }
    val heroTitleFadeEndPx = with(density) { 315.dp.toPx() }
    val maxOverscrollPx = with(density) { AppleRuler.DetailHeroMaxOverscrollDp.toPx() }

    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    val topBarDockAlpha by remember {
        derivedStateOf {
            val scrollPx = listState.detailScrollPx(heroHeightPx)
            smoothstep(dockStartPx, dockEndPx, scrollPx)
        }
    }

    val latestIsAtTop by rememberUpdatedState(isAtTop)
    val latestOnScrollCollapse by rememberUpdatedState(onScrollCollapseSignal)
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && overscrollState.overshootPx <= 0.5f) {
                    latestOnScrollCollapse(-available.y, latestIsAtTop)
                }
                return Offset.Zero
            }
        }
    }

    val context = LocalContext.current
    val resolvedArtistName = activeCollection?.title?.takeIf { it.isNotBlank() } ?: artistName
    val isLiveSession = remember(allTracks, activeCollection, isLoadingCollection) {
        isLoadingCollection || activeCollection != null || allTracks.any { it.backendTrackId != null }
    }
    val isWaitingForArtist = isLoadingCollection && activeCollection == null
    val artistTracks = remember(resolvedArtistName, allTracks, activeCollection, isWaitingForArtist, isLiveSession) {
        if (isWaitingForArtist) {
            emptyList()
        } else {
            val colTracks = activeCollection?.tracks.orEmpty()
            if (colTracks.isNotEmpty()) colTracks
            else {
                val exact = allTracks.filter {
                    it.primaryArtist.equals(resolvedArtistName, ignoreCase = true) ||
                        it.artist.contains(resolvedArtistName, ignoreCase = true)
                }
                if (isLiveSession) exact else exact.ifEmpty { allTracks }
            }
        }
    }
    val topSongs = remember(artistTracks) { artistTracks.take(8) }
    val uniqueAlbums = remember(artistTracks) {
        artistTracks.distinctBy { it.displayAlbum.lowercase() }
    }
    val backendAlbums = activeCollection?.albums.orEmpty()
    val baseHeroTrack = artistTracks.firstOrNull() ?: currentTrack
    val heroTrack = remember(baseHeroTrack, activeCollection, isWaitingForArtist) {
        val colArt = activeCollection?.artUrl?.takeIf { it.isNotBlank() }
        when {
            colArt != null -> baseHeroTrack.copy(artUrl = colArt)
            isWaitingForArtist -> baseHeroTrack.copy(artUrl = null, artRes = 0)
            else -> baseHeroTrack
        }
    }
    val latestRelease = uniqueAlbums.firstOrNull() ?: heroTrack
    val hazeState = rememberHazeState()

    var isFavoriteArtist by rememberSaveable(resolvedArtistName, isPinned) { mutableStateOf(isPinned) }
    var isBioVisible by rememberSaveable(artistName) { mutableStateOf(false) }
    var isLatestAdded by rememberSaveable(latestRelease.id) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ApplePalette.DetailHeroBackdropDark)
    ) {
        val useTwoPaneLandscape = maxWidth >= 600.dp && maxHeight < 700.dp
        if (useTwoPaneLandscape) {
            Row(modifier = Modifier.fillMaxSize().displayCutoutPadding()) {
                Column(
                    modifier = Modifier.weight(0.40f).fillMaxHeight().padding(start = 20.dp, end = 16.dp, top = 56.dp, bottom = bottomContentPadding.coerceAtMost(24.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val portraitSize = minOf(this@BoxWithConstraints.maxWidth * 0.26f, this@BoxWithConstraints.maxHeight * 0.44f).coerceIn(124.dp, 220.dp)
                    NetworkArtworkBox(artUrl = heroTrack.artUrl, contentDescription = resolvedArtistName, shape = CircleShape, modifier = Modifier.size(portraitSize))
                    Spacer(Modifier.height(12.dp))
                    Text(text = resolvedArtistName, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        FrostedDetailCircleButton(icon = AppleVectorIcons.InfoGlyph, contentDescription = "About $resolvedArtistName", size = 44.dp, onClick = { isBioVisible = !isBioVisible; onShowBio() })
                        Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White).clickable { val first = topSongs.firstOrNull() ?: heroTrack; if (onPlayTracks != null && topSongs.isNotEmpty()) onPlayTracks(topSongs, first, false) else onSelectTrack(first, false) }, contentAlignment = Alignment.Center) {
                            Icon(AppleVectorIcons.Play, "Play $resolvedArtistName", tint = ApplePalette.DetailPlayInk, modifier = Modifier.size(22.dp))
                        }
                        FrostedDetailCircleButton(icon = if (isFavoriteArtist) AppleVectorIcons.StarFilled else AppleVectorIcons.StarOutline, contentDescription = if (isFavoriteArtist) "Unfavorite artist" else "Favorite artist", size = 44.dp, tint = if (isFavoriteArtist) ApplePalette.BrandRed else Color.White, onClick = { isFavoriteArtist = !isFavoriteArtist; onToggleFavorite(isFavoriteArtist) })
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.weight(0.60f).fillMaxHeight(), contentPadding = PaddingValues(top = 56.dp, bottom = bottomContentPadding, end = 20.dp)) {
                    if (isWaitingForArtist) {
                        item(key = "artist_land_loading") { Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) { CupertinoActivityIndicator(color = ApplePalette.VibrancySecondary) } }
                    } else {
                        item(key = "artist_land_top_hdr") { Text(text = "Top Songs", color = ApplePalette.VibrancyPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                        itemsIndexed(topSongs, key = { idx, item -> "artist_land_song_${item.id}_$idx" }) { _, item ->
                            val isCurrent = item.id == currentTrack.id
                            Row(modifier = Modifier.fillMaxWidth().clickable { if (onPlayTracks != null) onPlayTracks(topSongs, item, false) else onSelectTrack(item, false) }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                EditorialArtwork(item, 8.dp, Modifier.size(44.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = item.title, color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val sub = formatArtistTrackSubtitle(item, resolvedArtistName)
                                    Text(text = sub, color = ApplePalette.VibrancySecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            CupertinoHorizontalDivider(color = ApplePalette.HairlineDark, thickness = AppleRuler.HairlineWidth)
                        }
                        if (backendAlbums.isNotEmpty() || uniqueAlbums.isNotEmpty()) {
                            item(key = "artist_land_alb_hdr") { Text(text = "Essential Albums", color = ApplePalette.VibrancyPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) }
                            item(key = "artist_land_alb_row") {
                                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (backendAlbums.isNotEmpty()) {
                                        itemsIndexed(backendAlbums, key = { idx, al -> "land_be_alb_${al.browseId}_$idx" }) { _, album ->
                                            Column(Modifier.width(128.dp).clickable { onOpenCollection(album) }) {
                                                NetworkArtworkBox(album.artUrl, album.title, RoundedCornerShape(10.dp), Modifier.size(128.dp))
                                                Spacer(Modifier.height(6.dp))
                                                Text(album.title, color = ApplePalette.VibrancyPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    } else {
                                        items(uniqueAlbums, key = { "land_u_alb_${it.id}" }) { alb ->
                                            Column(Modifier.width(128.dp).clickable { onOpenAlbum(alb.id) }) {
                                                EditorialArtwork(alb, 10.dp, Modifier.size(128.dp))
                                                Spacer(Modifier.height(6.dp))
                                                Text(alb.displayAlbum, color = ApplePalette.VibrancyPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            DetailTopBar(title = resolvedArtistName, topBarTitleAlphaProvider = { 0f }, dockBackgroundColor = ApplePalette.DetailHeroBackdropDark, hazeState = hazeState, reduceMotion = reduceMotion, onBack = onBack, onShare = { val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, resolvedArtistName); putExtra(Intent.EXTRA_TEXT, "Listen to $resolvedArtistName on Cadence") }; runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share $resolvedArtistName")) }; onShare() }, onMore = { isFavoriteArtist = !isFavoriteArtist; onToggleFavorite(isFavoriteArtist) })
            return@BoxWithConstraints
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
        // Pinned full-bleed artist hero behind LazyColumn
        FullBleedDetailHeroBackdrop(
            track = heroTrack,
            heroHeight = AppleRuler.ArtistHeroHeight,
            fadeIntoColor = ApplePalette.DetailHeroBackdropDark,
            listState = listState,
            overscrollState = overscrollState,
            reduceMotion = reduceMotion,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .appleVerticalElasticOverscroll(
                    enabled = !reduceMotion,
                    maxStretchPx = maxOverscrollPx,
                    state = overscrollState,
                    applyTranslation = true,
                ),
            contentPadding = PaddingValues(bottom = bottomContentPadding)
        ) {
            // 1. Centered Hero Title + 3-button action row (i / 72dp Play / Star)
            item(key = "artist_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(AppleRuler.ArtistHeroTitleTopSpacer))

                    Text(
                        text = resolvedArtistName,
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { val scrollPx = listState.detailScrollPx(heroHeightPx); alpha = 1f - smoothstep(heroTitleFadeStartPx, heroTitleFadeEndPx, scrollPx) }
                    )

                    Spacer(Modifier.height(18.dp))

                    // Centered 3-button row: `i` (48dp frosted) + `▶` (72dp white circle) + `☆` (48dp frosted)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedDetailCircleButton(
                            icon = AppleVectorIcons.InfoGlyph,
                            contentDescription = "About $artistName",
                            size = AppleRuler.ArtistSecondaryCircleSize,
                            onClick = {
                                isBioVisible = !isBioVisible
                                onShowBio()
                            }
                        )

                        Box(
                            modifier = Modifier
                                .size(AppleRuler.ArtistPlayCircleSize)
                                .clip(CircleShape)
                                .background(Color.White)
                                .appleSpringPress(
                                    reduceMotion = reduceMotion,
                                    role = Role.Button,
                                    onClick = {
                                        val first = topSongs.firstOrNull() ?: heroTrack
                                        if (onPlayTracks != null) onPlayTracks(topSongs, first, false) else onSelectTrack(first, true)
                                    },
                                )
                                .semantics { contentDescription = "Play $artistName" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.Play,
                                contentDescription = null,
                                tint = ApplePalette.DetailPlayInk,
                                modifier = Modifier
                                    .size(30.dp)
                                    .padding(start = 2.dp)
                            )
                        }

                        FrostedDetailCircleButton(
                            icon = if (isFavoriteArtist) AppleVectorIcons.StarFilled else AppleVectorIcons.StarOutline,
                            contentDescription = if (isFavoriteArtist) "Remove Favorite Artist" else "Favorite Artist",
                            size = AppleRuler.ArtistSecondaryCircleSize,
                            tint = if (isFavoriteArtist) ApplePalette.BrandRed else Color.White,
                            onClick = {
                                isFavoriteArtist = !isFavoriteArtist
                                onToggleFavorite(isFavoriteArtist)
                            }
                        )
                    }

                    // Inline expandable Artist Bio card when user taps `i`
                    if (isBioVisible && heroTrack.artistBio.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ApplePalette.DetailFrostedCardBg)
                                .border(0.75.dp, ApplePalette.DetailFrostedCardBorder, RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "About $artistName",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = heroTrack.artistBio,
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }

            if (isWaitingForArtist) {
                item(key = "artist_portrait_loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) { CupertinoActivityIndicator(color = ApplePalette.VibrancySecondary) }
                }
            } else if (artistTracks.isNotEmpty()) {
            item(key = "artist_latest_release") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ApplePalette.DetailFrostedCardBg)
                        .border(0.75.dp, ApplePalette.DetailFrostedCardBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenAlbum(latestRelease.id) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialArtwork(
                        track = latestRelease,
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(84.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val dateLabel = latestRelease.releaseDate.ifBlank {
                            latestRelease.displayYear ?: "Latest Release"
                        }
                        Text(
                            text = dateLabel,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = latestRelease.displayAlbum,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val countLabel = activeCollection?.subtitle?.takeIf { it.isNotBlank() } ?: latestRelease.primaryArtist.takeIf { it.isNotBlank() }
                        if (!countLabel.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(text = countLabel, color = ApplePalette.VibrancySecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                isLatestAdded = !isLatestAdded
                                onDownloadTrack?.invoke(latestRelease)
                            }
                            .semantics { contentDescription = "Add latest release" },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(ApplePalette.DetailFrostedCardBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.PlusIcon,
                                contentDescription = null,
                                tint = if (isLatestAdded) ApplePalette.BrandRed else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
            }

            // 3. Top Songs >
            item(key = "artist_top_songs_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppleRuler.BrowseGutter, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Top Songs",
                        color = ApplePalette.VibrancyPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = CupertinoIcons.Outlined.ChevronForward,
                        contentDescription = null,
                        tint = ApplePalette.VibrancySecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            itemsIndexed(topSongs, key = { idx, item -> "artist_top_${item.id}_$idx" }) { _, item ->
                val isCurrent = item.id == currentTrack.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (onPlayTracks != null) onPlayTracks(topSongs, item, false) else onSelectTrack(item, true)
                        }
                        .padding(
                            start = AppleRuler.BrowseGutter,
                            end = 8.dp,
                            top = 7.dp,
                            bottom = 7.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialArtwork(
                        track = item,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val subtitle = formatArtistTrackSubtitle(item, resolvedArtistName)
                        Text(
                            text = subtitle,
                            color = ApplePalette.VibrancySecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCurrent) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppleNowPlayingEqualizer(
                                isPlaying = isPlaying,
                                animate = animateEqualizer,
                                reduceMotion = reduceMotion,
                                color = ApplePalette.BrandRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    if (onPlayNextInQueue != null) onPlayNextInQueue(item) else onOpenAlbum(item.id)
                                }
                                .semantics { contentDescription = "More options for ${item.title}" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppleVectorIcons.MoreVert,
                                contentDescription = null,
                                tint = ApplePalette.VibrancySecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                CupertinoHorizontalDivider(
                    color = ApplePalette.HairlineDark,
                    thickness = AppleRuler.HairlineWidth,
                    modifier = Modifier.padding(start = 80.dp, end = AppleRuler.BrowseGutter)
                )
            }

            // 4. Essential Albums
            if (!isWaitingForArtist && (backendAlbums.isNotEmpty() || uniqueAlbums.isNotEmpty())) {
            item(key = "artist_essential_albums_header") {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Essential Albums",
                    color = ApplePalette.VibrancyPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 10.dp)
                )
            }

            item(key = "artist_essential_albums_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (backendAlbums.isNotEmpty()) {
                        itemsIndexed(backendAlbums, key = { idx, al -> "be_artist_alb_${al.browseId}_$idx" }) { _, album ->
                            Column(
                                modifier = Modifier
                                    .width(152.dp)
                                    .clickable { onOpenCollection(album) }
                            ) {
                                NetworkArtworkBox(artUrl = album.artUrl, contentDescription = album.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(152.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = album.title,
                                    color = ApplePalette.VibrancyPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (album.subtitle.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = album.subtitle,
                                        color = ApplePalette.VibrancySecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    } else {
                    items(uniqueAlbums, key = { "artist_alb_${it.id}" }) { albumTrack ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clickable { onOpenAlbum(albumTrack.id) }
                        ) {
                            EditorialArtwork(
                                track = albumTrack,
                                cornerRadius = 10.dp,
                                modifier = Modifier.size(152.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = albumTrack.displayAlbum,
                                color = ApplePalette.VibrancyPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = albumTrack.albumGridSubtitle
                            if (sub.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = sub,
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
        }

        }

        DetailTopBar(
            title = resolvedArtistName,
            topBarTitleAlphaProvider = { topBarDockAlpha },
            dockBackgroundColor = ApplePalette.DetailHeroBackdropDark,
            hazeState = hazeState,
            reduceMotion = reduceMotion,
            onBack = onBack,
            onShare = {
                onShare()
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, resolvedArtistName)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share $resolvedArtistName"))
                }
            },
            onMore = {
                isBioVisible = !isBioVisible
                onShowBio()
            }
        )
    }
}

// =============================================================================
// Private Detail Subcomponents
// =============================================================================

@Composable
private fun FrostedDetailCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .background(ApplePalette.DetailFrostedButtonBg)
            .border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun ExpandableEditorialNote(
    note: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = remember(note, expanded) {
        if (expanded || note.length <= 96) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = ApplePalette.VibrancySecondary)) {
                    append(note)
                }
                if (expanded && note.length > 96) {
                    append("  ")
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                        append("LESS")
                    }
                }
            }
        } else {
            val truncated = note.take(92).trimEnd()
            buildAnnotatedString {
                withStyle(SpanStyle(color = ApplePalette.VibrancySecondary)) {
                    append("$truncated… ")
                }
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                    append("MORE")
                }
            }
        }
    }
    Text(
        text = text,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        maxLines = if (expanded) 12 else 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onToggle)
    )
}

@Composable
private fun AlbumDetailTrackRow(
    index: Int,
    item: AppleTrack,
    isCurrent: Boolean,
    isPopular: Boolean,
    isPlaying: Boolean,
    animateEqualizer: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Subtle popular-track indicator dot (matches 1000147526.png)
        Box(
            modifier = Modifier.width(12.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isPopular) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(ApplePalette.VibrancyTertiary)
                )
            }
        }
        Box(
            modifier = Modifier.width(30.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (isCurrent) {
                AppleNowPlayingEqualizer(
                    isPlaying = isPlaying,
                    animate = animateEqualizer,
                    reduceMotion = reduceMotion,
                    color = ApplePalette.BrandRed,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "${index + 1}",
                    color = ApplePalette.VibrancySecondary,
                    fontSize = 15.sp,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onMore)
                .semantics { contentDescription = "More options for ${item.title}" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppleVectorIcons.MoreVert,
                contentDescription = null,
                tint = ApplePalette.VibrancySecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PlaylistDetailTrackRow(
    item: AppleTrack,
    isCurrent: Boolean,
    isStarred: Boolean,
    isPlaying: Boolean,
    animateEqualizer: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isStarred) {
                Icon(
                    imageVector = AppleVectorIcons.StarFilled,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        EditorialArtwork(
            track = item,
            cornerRadius = 8.dp,
            modifier = Modifier.size(52.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.primaryArtist,
                color = ApplePalette.VibrancySecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isCurrent) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                AppleNowPlayingEqualizer(
                    isPlaying = isPlaying,
                    animate = animateEqualizer,
                    reduceMotion = reduceMotion,
                    color = ApplePalette.BrandRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMore)
                    .semantics { contentDescription = "More options for ${item.title}" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppleVectorIcons.MoreVert,
                    contentDescription = null,
                    tint = ApplePalette.VibrancySecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailTopBar(
    title: String,
    topBarTitleAlphaProvider: () -> Float,
    dockBackgroundColor: Color,
    hazeState: HazeState,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onMore: () -> Unit,
) {
    val barHazeStyle = remember(dockBackgroundColor) {
        HazeStyle(
            backgroundColor = dockBackgroundColor.copy(alpha = 0.86f),
            tint = HazeTint(dockBackgroundColor.copy(alpha = 0.62f)),
            blurRadius = 22.dp,
            noiseFactor = 0.02f,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        // Frosted/solid docked background fades in strictly in graphicsLayer over 220..285dp
        Box(modifier = Modifier.matchParentSize().graphicsLayer { alpha = topBarTitleAlphaProvider() }.background(dockBackgroundColor.copy(alpha = 0.90f)))

        Box(modifier = Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(text = title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 112.dp).graphicsLayer { alpha = topBarTitleAlphaProvider() })

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Left: 48dp touch target wrapping 38dp frosted dark circle with white `←`
            Box(
                modifier = Modifier
                    .size(AppleRuler.TopBarTouchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ApplePalette.DetailTopCircleBg)
                        .border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppleVectorIcons.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Right: Share + Overflow (`⋮`), each 48dp touch target wrapping 38dp frosted circle
            Box(
                modifier = Modifier
                    .size(AppleRuler.TopBarTouchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onShare)
                    .semantics { contentDescription = "Share" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ApplePalette.DetailTopCircleBg)
                        .border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppleVectorIcons.ShareIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(AppleRuler.TopBarTouchTarget)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMore)
                    .semantics { contentDescription = "More options" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ApplePalette.DetailTopCircleBg)
                        .border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppleVectorIcons.MoreVert,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        }
    }
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

@Composable
fun AppleGenreHubScreen(
    genreName: String,
    startColorArgb: Long,
    endColorArgb: Long,
    allTracks: List<AppleTrack>,
    currentTrack: AppleTrack,
    isPlaying: Boolean = true,
    animateEqualizer: Boolean = true,
    reduceMotion: Boolean = false,
    searchResults: List<AppleTrack> = emptyList(),
    searchPlaylists: List<AppleCollectionSummary> = emptyList(),
    searchAlbums: List<AppleCollectionSummary> = emptyList(),
    isLoading: Boolean = false,
    onLoadGenre: (String) -> Unit = {},
    onBack: () -> Unit,
    onSelectTrack: (AppleTrack) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenCollection: (AppleCollectionSummary) -> Unit = {},
    onPlayNextInQueue: ((AppleTrack) -> Unit)? = null,
    onScrollCollapseSignal: (Float, Boolean) -> Unit = { _, _ -> },
    bottomContentPadding: Dp = AppleRuler.BrowseBottomPadding,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(genreName) { onLoadGenre(genreName) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val collapsePx = with(density) { 64.dp.toPx() }
    val topBarDockAlpha by remember { derivedStateOf { if (listState.firstVisibleItemIndex > 0) 1f else (listState.firstVisibleItemScrollOffset / collapsePx).coerceIn(0f, 1f) } }
    val isAtTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 } }
    val nestedScrollConnection = remember(isAtTop) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                onScrollCollapseSignal(-available.y, isAtTop)
                return Offset.Zero
            }
        }
    }
    val featuredCollections = remember(searchPlaylists, searchAlbums) { (searchPlaylists + searchAlbums).distinctBy { it.browseId }.take(6) }
    val hubTracks = remember(searchResults, allTracks, genreName) {
        searchResults.ifEmpty {
            allTracks.filter { it.title.contains(genreName, ignoreCase = true) || it.artist.contains(genreName, ignoreCase = true) || (it.displayGenre?.contains(genreName, ignoreCase = true) == true) }.ifEmpty { allTracks.take(8) }
        }
    }
    val heroStart = Color(startColorArgb)
    val heroEnd = Color(endColorArgb)
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(ApplePalette.DarkBackground)) {
        val isCompactHeight = maxHeight < 500.dp
        val heroCardWidth = if (isCompactHeight) 280.dp else (maxWidth - 40.dp).coerceIn(280.dp, 360.dp)
        val heroArtHeight = if (isCompactHeight) 140.dp else 210.dp
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().nestedScroll(nestedScrollConnection), contentPadding = PaddingValues(top = if (isCompactHeight) 56.dp else 92.dp, bottom = bottomContentPadding)) {
            item(key = "genre_title") {
                Text(text = genreName, color = Color.White, fontSize = if (isCompactHeight) 26.sp else 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, modifier = Modifier.displayCutoutPadding().padding(horizontal = AppleRuler.BrowseGutter, vertical = 6.dp))
            }
            if (isLoading && featuredCollections.isEmpty() && searchResults.isEmpty()) {
                item(key = "genre_loading") { Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) { CupertinoActivityIndicator(color = ApplePalette.VibrancySecondary) } }
            } else {
                item(key = "genre_hero_carousel") {
                    LazyRow(contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter), horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)) {
                        if (featuredCollections.isNotEmpty()) {
                            itemsIndexed(featuredCollections.take(4), key = { idx, col -> "gh_hero_${col.browseId}_$idx" }) { _, col ->
                                Column(modifier = Modifier.width(heroCardWidth).clickable { onOpenCollection(col) }) {
                                    Text("FEATURED", color = ApplePalette.VibrancySecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                                    Text(col.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (col.subtitle.isNotBlank()) Text(col.subtitle, color = ApplePalette.VibrancySecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(8.dp))
                                    Box(modifier = Modifier.fillMaxWidth().height(heroArtHeight).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(heroStart, heroEnd)))) {
                                        NetworkArtworkBox(artUrl = col.artUrl, contentDescription = col.title, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxSize())
                                    }
                                }
                            }
                        } else {
                            items(hubTracks.take(4), key = { "gh_track_hero_${it.id}" }) { tr ->
                                Column(modifier = Modifier.width(heroCardWidth).clickable { onOpenAlbum(tr.id) }) {
                                    Text("FEATURED", color = ApplePalette.VibrancySecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                                    Text(tr.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tr.artist, color = ApplePalette.VibrancySecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(8.dp))
                                    EditorialArtwork(track = tr, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth().height(heroArtHeight))
                                }
                            }
                        }
                    }
                }
                if (featuredCollections.isNotEmpty()) {
                    item(key = "genre_playlists_hdr") { Text("Playlists", color = ApplePalette.VibrancyPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 8.dp)) }
                    item(key = "genre_playlists_row") {
                        LazyRow(contentPadding = PaddingValues(horizontal = AppleRuler.BrowseGutter), horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 18.dp)) {
                            itemsIndexed(featuredCollections, key = { idx, col -> "gh_pl_${col.browseId}_$idx" }) { _, col ->
                                Column(modifier = Modifier.width(152.dp).clickable { onOpenCollection(col) }) {
                                    NetworkArtworkBox(artUrl = col.artUrl, contentDescription = col.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(152.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text(col.title, color = ApplePalette.VibrancyPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (col.subtitle.isNotBlank()) Text(col.subtitle, color = ApplePalette.VibrancySecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                if (hubTracks.isNotEmpty()) {
                    item(key = "genre_songs_hdr") { Text("Top Songs", color = ApplePalette.VibrancyPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, modifier = Modifier.padding(horizontal = AppleRuler.BrowseGutter, vertical = 8.dp)) }
                    itemsIndexed(hubTracks.take(12), key = { idx, tr -> "gh_song_${tr.id}_$idx" }) { _, item ->
                        val isCurrent = item.id == currentTrack.id
                        Row(modifier = Modifier.fillMaxWidth().clickable { onSelectTrack(item) }.padding(horizontal = AppleRuler.BrowseGutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            EditorialArtwork(item, 8.dp, Modifier.size(48.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = if (isCurrent) ApplePalette.BrandRed else ApplePalette.VibrancyPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.artist, color = ApplePalette.VibrancySecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isCurrent) {
                                AppleNowPlayingEqualizer(isPlaying = isPlaying, animate = animateEqualizer, reduceMotion = reduceMotion, color = ApplePalette.BrandRed, modifier = Modifier.size(18.dp))
                            } else {
                                Box(modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onPlayNextInQueue?.invoke(item) }, contentAlignment = Alignment.Center) {
                                    Icon(AppleVectorIcons.MoreVert, null, tint = ApplePalette.VibrancySecondary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        CupertinoHorizontalDivider(color = ApplePalette.HairlineDark, thickness = AppleRuler.HairlineWidth, modifier = Modifier.padding(start = 80.dp, end = AppleRuler.BrowseGutter))
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            Box(modifier = Modifier.matchParentSize().graphicsLayer { alpha = topBarDockAlpha }.background(ApplePalette.DarkBackground.copy(alpha = 0.90f)))
            Box(modifier = Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(genreName, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center).padding(horizontal = 64.dp).graphicsLayer { alpha = topBarDockAlpha })
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(AppleRuler.TopBarTouchTarget).clip(CircleShape).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
                        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(ApplePalette.DetailTopCircleBg).border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(AppleVectorIcons.ArrowBack, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(modifier = Modifier.size(AppleRuler.TopBarTouchTarget).clip(CircleShape).clickable(role = Role.Button) { onLoadGenre(genreName) }.semantics { contentDescription = "More options" }, contentAlignment = Alignment.Center) {
                        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(ApplePalette.DetailTopCircleBg).border(0.5.dp, ApplePalette.DetailTopCircleBorder, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(AppleVectorIcons.MoreVert, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun formatArtistTrackSubtitle(item: AppleTrack, artistName: String): String {
    val cleanAlbum = item.displayAlbum.trim().takeIf { it.isNotEmpty() }
    val cleanYear = item.displayYear?.trim()?.takeIf { it.isNotEmpty() }
    val albumPart = when {
        cleanAlbum == null -> null
        cleanAlbum.equals(item.title, ignoreCase = true) -> "Single"
        else -> cleanAlbum
    }
    val combined = listOfNotNull(albumPart, cleanYear).joinToString(" • ")
    if (combined.isNotEmpty()) return combined
    return item.primaryArtist.takeUnless { it.equals(artistName, ignoreCase = true) }.orEmpty().ifBlank { "Single" }
}
