package com.cadence.music.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.graphics.Matrix
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.music.model.PlaybackPosition
import com.cadence.music.model.PlayerUiState
import kotlinx.coroutines.flow.StateFlow
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import android.os.Build
import android.view.RoundedCorner
import android.view.TextureView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.playback.CadencePlaybackBridge
import androidx.media3.exoplayer.ExoPlayer
import com.cadence.music.nectar.NectarLinkInlinePanel
import com.cadence.music.nectar.NectarPeer
import com.cadence.music.ui.components.AgslFluidNowPlayingBackdrop
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.PearArtworkPalette
import com.cadence.music.ui.components.PearBlurredImage
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.TrimBlackBarsTransformation
import com.cadence.music.ui.components.editorialCoverRes
import com.cadence.music.ui.components.rememberPearArtworkPaletteTarget
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.cadence.music.ui.theme.tactilePress
import com.cadence.music.ui.theme.LocalCadenceMotion
import com.cadence.music.ui.theme.M3eMorphButton
import com.cadence.music.R
import android.view.LayoutInflater
import kotlin.math.abs
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val LocalTint = compositionLocalOf { Color.White }

private val Dim: Color
    @Composable get() = LocalTint.current.copy(alpha = 0.62f)

private enum class PanelMode { Artwork, Lyrics }

private const val CoverAspect = 0.76f

private val LocalTallMotionFailed = staticCompositionLocalOf<MutableState<Boolean>?> { null }

@Composable
fun NowPlayingSheet(
    uiState: PlayerUiState,
    playbackPositionFlow: StateFlow<PlaybackPosition>,
    @Suppress("UNUSED_PARAMETER") isTabletop: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onTogglePronunciation: () -> Unit = {},
    onNudgeLyricsOffset: (Long) -> Unit = {},
    onEditLyricLine: (Int, String, Long, Boolean) -> Unit = { _, _, _, _ -> },
    onResetLyricsEdits: () -> Unit = {},
    onExportLyrics: () -> Unit = {},
    onDownloadTrack: (Track) -> Unit = {},
    onNectarSelectPeer: (NectarPeer) -> Unit = {},
    onNectarReturnToPhone: () -> Unit = {},
    onNectarRescan: () -> Unit = {},
    onNectarManualConnect: (String) -> Unit = {},
    onGoToArtist: (Track) -> Unit = {},
    onGoToAlbum: (Track) -> Unit = {},
    containerModifier: Modifier = Modifier,
    artModifier: Modifier = Modifier,
    shown: Boolean = true,
    onDragCollapseDelta: (Float) -> Unit = {},
    onDragCollapseEnd: (Float) -> Unit = {},
    onSetSleepTimer: (String) -> Unit = {},
    onSetSpeedPitch: (Float, Float) -> Unit = { _, _ -> },
    onToggleAutoplayInfinity: (Boolean) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveFromQueue: (Track) -> Unit = {},
    onStartSongRadio: (Track) -> Unit = {},
    onSetVocalReduction: (Float) -> Unit = {},
) {
    val current = uiState.currentTrack ?: return
    val isFavorite = current.id in uiState.favoriteIds
    val palette = rememberPearArtworkPaletteTarget(current.artUri, current.paletteKey)
    val resolvedAudioMap by CadencePlaybackBridge.resolvedAudioByVideo.collectAsState()
    val activeResolvedAudio = current.ytVideoId?.let { resolvedAudioMap[it] }
    val activeShortCodec = activeResolvedAudio?.shortLabel
    val activeDetailCodec = activeResolvedAudio?.detailLabel
    // Song-by-song luminous glass accent harmonized to the artwork's edge/sky color
    // (crisp ice-white on blue skies, soft blush-white on pastel covers — never muddy peach/salmon)
    val albumAccent by animateColorAsState(
        targetValue = lerp(Color.White, palette.edgeColor, 0.16f),
        animationSpec = LocalCadenceMotion.current.defaultEffects(),
        label = "albumAccent",
    )

    var mode by rememberSaveable { mutableStateOf(PanelMode.Artwork) }
    var lyricsFull by rememberSaveable { mutableStateOf(false) }
    var showLyricsTools by rememberSaveable { mutableStateOf(false) }
    var showSignalPathSheet by rememberSaveable { mutableStateOf(false) }
    var showNectarLinkSheet by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showLikeLibrarySheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSpeedDialog by rememberSaveable { mutableStateOf(false) }
    var editingLineIndex by remember { mutableIntStateOf(-1) }

    ForceLightSystemBars()
    BackHandler(enabled = mode != PanelMode.Artwork) {
        mode = PanelMode.Artwork
    }

    val topColor = palette.top
    val videoId = current.ytVideoId
    val dlProgress = videoId?.let { uiState.downloadProgress[it] }
    val isDownloaded = videoId != null && videoId in uiState.downloadedVideoIds

    CompositionLocalProvider(LocalTint provides Color.White) {
        Box(
            containerModifier
                .fillMaxSize()
                .testTag("now_playing_sheet")
                .background(palette.bottom)
                .pointerInput(mode) {
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        velocityTracker.resetTracking()
                        var isVerticalDown = false
                        val drag = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                            if (abs(overSlop.y) > abs(overSlop.x) && overSlop.y > 0f) {
                                isVerticalDown = true
                                velocityTracker.addPointerInputChange(change)
                                change.consume()
                                onDragCollapseDelta(overSlop.y)
                            }
                        } ?: return@awaitEachGesture
                        if (!isVerticalDown) return@awaitEachGesture
                        try {
                            verticalDrag(drag.id) { change ->
                                velocityTracker.addPointerInputChange(change)
                                onDragCollapseDelta(change.positionChange().y)
                                change.consume()
                            }
                        } finally {
                            // Always settle cleanly to 0 or 1 even if gesture is interrupted!
                            val velocityUp = -velocityTracker.calculateVelocity().y
                            velocityTracker.resetTracking()
                            onDragCollapseEnd(velocityUp)
                        }
                    }
                },
        ) {
            val tallMotionFailed = remember(current.motionPosterUrl) { mutableStateOf(false) }
            CompositionLocalProvider(LocalTallMotionFailed provides tallMotionFailed) {
            FullBleedArtwork(
                artUri = current.artUri,
                motionPosterUrl = current.motionPosterUrl,
                paletteKey = current.paletteKey,
                palette = palette,
                sharp = mode == PanelMode.Artwork,
                isPlaying = uiState.isPlaying,
                breathingBackdropEnabled = uiState.preferences.breathingBackdropEnabled,
                artModifier = if (mode == PanelMode.Artwork) artModifier else Modifier,
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f)),
                    )
                }
                var lyricsControlsVisible by remember { mutableStateOf(true) }
                var lyricsTouchTick by remember { mutableLongStateOf(0L) }
                LaunchedEffect(mode, uiState.isPlaying, lyricsTouchTick) {
                    if (mode == PanelMode.Lyrics && uiState.isPlaying) {
                        lyricsControlsVisible = true
                        delay(4200L)
                        lyricsControlsVisible = false
                    } else {
                        lyricsControlsVisible = true
                    }
                }
                Spacer(Modifier.height(6.dp))

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (fadeIn(tween(190)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.80f, stiffness = 700f))) togetherWith
                            (fadeOut(tween(130)) + scaleOut(targetScale = 0.96f, animationSpec = spring(dampingRatio = 0.84f, stiffness = 900f)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "pearPanel",
                ) { panel ->
                    val headerArt = if (mode != PanelMode.Artwork) artModifier else Modifier
                    when (panel) {
                        PanelMode.Artwork -> Column(Modifier.fillMaxSize()) {
                            val context = LocalContext.current
                            val isTallMotion = com.cadence.music.catalog.AppleMusicMatcher.isTallMotionPoster(current.motionPosterUrl)
                            val isSquareMotion = !current.motionPosterUrl.isNullOrBlank() && !isTallMotion
                            val tallHeroVisible = isTallMotion && !tallMotionFailed.value
                            if (tallHeroVisible) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val staticArtScale by animateFloatAsState(
                                    targetValue = if (!uiState.preferences.breathingBackdropEnabled || uiState.isPlaying) 1f else 0.88f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
                                    label = "staticArtScale",
                                )
                                val artData: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                                val cardKey = "cadence_np_card_$artData"
                                val cardRequest = remember(artData) {
                                    ImageRequest.Builder(context)
                                        .data(artData)
                                        .size(1080)
                                        .memoryCacheKey(cardKey)
                                        .placeholderMemoryCacheKey(cardKey)
                                        .transformations(TrimBlackBarsTransformation())
                                        .crossfade(false)
                                        .build()
                                }
                                var lastCardPainter by remember { mutableStateOf<Painter?>(null) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val cardShape = RoundedCornerShape(18.dp)
                                    Box(
                                        modifier = artModifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .graphicsLayer {
                                                scaleX = staticArtScale
                                                scaleY = staticArtScale
                                            }
                                            .shadow(
                                                elevation = 22.dp,
                                                shape = cardShape,
                                                ambientColor = Color.Black.copy(alpha = 0.45f),
                                                spotColor = Color.Black.copy(alpha = 0.55f),
                                            )
                                            .clip(cardShape)
                                            .background(palette.top),
                                    ) {
                                        AsyncImage(
                                            model = cardRequest,
                                            contentDescription = current.title,
                                            placeholder = lastCardPainter,
                                            error = lastCardPainter,
                                            onSuccess = { lastCardPainter = it.painter },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (isSquareMotion && current.motionPosterUrl != null) {
                                            MotionPosterLayer(
                                                url = current.motionPosterUrl,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                            val dspCfg = remember { CadenceDspStore.current() }
                            var showMoreMenu by remember { mutableStateOf(false) }
                            val audioPathLabel = remember(current.id, uiState.usbAudio, dspCfg, uiState.isAutoMixing, activeShortCodec) {
                                if (uiState.isAutoMixing) return@remember "Mixing… · AutoMix"
                                val codec = when {
                                    current.isLossless -> current.codecLabel.ifBlank { "Lossless" }
                                    current.ytVideoId != null -> activeShortCodec ?: "Opus 160k"
                                    else -> current.codecLabel.ifBlank { "AAC" }
                                }
                                val path = when {
                                    uiState.usbAudio.isBitPerfectActive -> "Bit-Perfect USB"
                                    uiState.usbAudio.uacExclusiveClaimed -> "Direct UAC"
                                    dspCfg.enabled -> "DSP Active"
                                    else -> ""
                                }
                                if (path.isBlank()) codec else "$codec · $path"
                            }
                            TitleRow(
                                track = current,
                                isFavorite = (mode == PanelMode.Lyrics),
                                isLiked = isFavorite,
                                dlProgress = dlProgress,
                                isDownloaded = isDownloaded,
                                onFavorite = {
                                    mode = if (mode == PanelMode.Lyrics) PanelMode.Artwork else PanelMode.Lyrics
                                },
                                onToggleLike = { onToggleFavorite(current.id) },
                                onDownload = { onDownloadTrack(current) },
                                onArtistClick = { onGoToArtist(current) },
                                onMore = { showMoreMenu = true },
                                moreMenuContent = {
                                    val menuBg = Color(0xFF202028)
                                    DropdownMenu(
                                        expanded = showMoreMenu,
                                        onDismissRequest = { showMoreMenu = false },
                                        containerColor = menuBg,
                                        shape = RoundedCornerShape(22.dp),
                                    ) {
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(audioPathLabel, color = Color.White, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    uiState.usbAudio.connectedDeviceName ?: "Phone / Bluetooth Output",
                                                    color = Color.White.copy(alpha = 0.6f),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Usb, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = { showMoreMenu = false },
                                    )
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    DropdownMenuItem(
                                        text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites", color = Color.White) },
                                        leadingIcon = {
                                            Icon(
                                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                null,
                                                tint = if (isFavorite) albumAccent else Color.White.copy(alpha = 0.85f),
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleFavorite(current.id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Go to artist", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.Person, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onGoToArtist(current)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Go to album", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.Album, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onGoToAlbum(current)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val suffix = if (uiState.sleepTimerMode != "Off") " (${uiState.sleepTimerMode})" else ""
                                            Text("Sleep timer & speed$suffix", color = Color.White)
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Bedtime, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            showSleepSpeedDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Start song radio", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.Radio, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            onStartSongRadio(current)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Audio effects & signal path", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.GraphicEq, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            showSignalPathSheet = true
                                        },
                                    )
                                    if (current.ytVideoId != null) {
                                        DropdownMenuItem(
                                            text = { Text(if (isDownloaded) "Downloaded" else "Download", color = Color.White) },
                                            leadingIcon = { Icon(if (isDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.DownloadForOffline, null, tint = Color.White.copy(alpha = 0.85f)) },
                                            onClick = {
                                                showMoreMenu = false
                                                onDownloadTrack(current)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Share track", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.Share, null, tint = Color.White.copy(alpha = 0.85f)) },
                                        onClick = {
                                            showMoreMenu = false
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "${current.title} — ${current.artist}")
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share track"))
                                        },
                                    )
                                    }
                                },
                            )
                        }

                        PanelMode.Lyrics -> Column(Modifier.fillMaxSize()) {
                            val context = LocalContext.current
                            var showLyricsMenu by remember { mutableStateOf(false) }
                            val doc = uiState.lyricsDoc
                            CompactHeader(
                                track = current,
                                isFavorite = true,
                                onFavorite = { mode = PanelMode.Artwork },
                                artModifier = headerArt,
                            ) {
                                CircleButton(
                                    icon = if (lyricsFull) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                    description = if (lyricsFull) "Show player controls" else "Hide controls for full-screen lyrics",
                                    onClick = {
                                        lyricsFull = !lyricsFull
                                        lyricsTouchTick++
                                    },
                                )

                                Spacer(Modifier.width(8.dp))
                                Box {
                                    CircleButton(
                                        icon = Icons.Rounded.MoreHoriz,
                                        description = "Lyrics options",
                                        onClick = {
                                            lyricsTouchTick++
                                            showLyricsMenu = true
                                        },
                                    )
                                    val menuBg = Color(0xFF202028)
                                    DropdownMenu(
                                        expanded = showLyricsMenu,
                                        onDismissRequest = { showLyricsMenu = false },
                                        containerColor = menuBg,
                                        shape = RoundedCornerShape(22.dp),
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (uiState.showPronunciation) "Hide pronunciation" else "Show pronunciation", color = Color.White) },
                                            leadingIcon = { Icon(Icons.Rounded.Translate, null, tint = Color.White.copy(alpha = 0.85f)) },
                                            onClick = {
                                                onTogglePronunciation()
                                                showLyricsMenu = false
                                            },
                                        )
                                        if (doc != null) {
                                            DropdownMenuItem(
                                                text = { Text("Sync earlier (−0.25s)", color = Color.White) },
                                                onClick = { onNudgeLyricsOffset(-250L) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Sync later (+0.25s)", color = Color.White) },
                                                onClick = { onNudgeLyricsOffset(250L) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Export lyrics (.lrc)", color = Color.White) },
                                                onClick = {
                                                    onExportLyrics()
                                                    showLyricsMenu = false
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Share active lyric card", color = Color.White) },
                                                leadingIcon = { Icon(Icons.Rounded.Share, null, tint = Color.White.copy(alpha = 0.85f)) },
                                                onClick = {
                                                    showLyricsMenu = false
                                                    val quote = uiState.activeLyricLineAt(playbackPositionFlow.value.positionMs, playbackPositionFlow.value.durationMs.coerceAtLeast(current.durationMs)).ifBlank { current.title }
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, "$quote — ${current.title} (${current.artist})")
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "Share Lyric"))
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Reset timing", color = Color.White) },
                                                onClick = {
                                                    onResetLyricsEdits()
                                                    showLyricsMenu = false
                                                },
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                            }


                            LyricsPanel(
                                doc = doc,
                                isLoading = uiState.isLoadingLyrics,
                                fallbackLines = current.lyrics,
                                fallbackSynced = current.syncedLyrics,
                                showPronunciation = uiState.showPronunciation,
                                playbackPositionFlow = playbackPositionFlow,
                                durationMs = current.durationMs,
                                isPlaying = uiState.isPlaying,
                                onSeek = { frac ->
                                    lyricsTouchTick++
                                    onSeek(frac)
                                },
                                onTapBackground = {
                                    if (lyricsFull) {
                                        lyricsFull = false
                                    } else {
                                        lyricsControlsVisible = !lyricsControlsVisible
                                    }
                                    lyricsTouchTick++
                                },
                                onLongPressLine = { idx ->
                                    lyricsTouchTick++
                                    editingLineIndex = idx
                                },
                            )
                        }

                    }
                }

                val showBottomDeck = !(mode == PanelMode.Lyrics && lyricsFull)
                AnimatedVisibility(
                    visible = showBottomDeck,
                    enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = 680f)) + fadeIn(tween(150)),
                    exit = shrinkVertically(spring(dampingRatio = 0.86f, stiffness = 680f)) + fadeOut(tween(140)),
                ) {
                    Column {
                        Spacer(Modifier.height(18.dp))
                        val scrubberPosState = playbackPositionFlow.collectAsStateWithLifecycle()
                        val scrubberDurationMs by remember(current.durationMs) {
                            derivedStateOf { scrubberPosState.value.durationMs.coerceAtLeast(current.durationMs) }
                        }
                        Scrubber(
                            positionProvider = { scrubberPosState.value.positionMs },
                            durationMs = scrubberDurationMs,
                            onSeek = {
                                lyricsTouchTick++
                                onSeek(it)
                            },
                            badge = buildString {
                                append(
                                    when {
                                        current.isLossless -> current.codecLabel.ifBlank { "Lossless" }
                                        current.ytVideoId != null -> activeShortCodec ?: "Opus 160k"
                                        else -> current.codecLabel.ifBlank { "AAC" }
                                    }
                                )
                                val dspOn = CadenceDspStore.current().enabled
                                val autoBypass = dspOn && CadenceDspStore.current().bypassOnBitPerfectUsb && uiState.usbAudio.isBitPerfectActive
                                val modeTag = when {
                                    uiState.usbAudio.isBitPerfectActive -> "Bit-Perfect USB"
                                    uiState.usbAudio.uacExclusiveClaimed -> "USB DAC"
                                    dspOn && !autoBypass -> "EQ"
                                    else -> null
                                }
                                if (modeTag != null) {
                                    append(" · ")
                                    append(modeTag)
                                }
                            },
                            onBadgeClick = { showSignalPathSheet = true },
                        )
                        Spacer(Modifier.height(56.dp))
                        Transport(
                            isPlaying = uiState.isPlaying,
                            onPrevious = {
                                lyricsTouchTick++
                                onSkipPrevious()
                            },
                            onToggle = {
                                lyricsTouchTick++
                                onTogglePlayPause()
                            },
                            onNext = {
                                lyricsTouchTick++
                                onSkipNext()
                            },
                        )
                        Spacer(Modifier.height(58.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val infoFlyoutActive = showLikeLibrarySheet
                            val nectarActive = showNectarLinkSheet || uiState.nectarLink.activePeer != null
                            val queueActive = showQueueSheet

                            ToggleIcon(
                                icon = Icons.Rounded.Info,
                                description = "Song Info",
                                active = infoFlyoutActive,
                                accentColor = albumAccent,
                                modifier = Modifier.testTag("song_info_flyout_button"),
                            ) {
                                lyricsTouchTick++
                                showLikeLibrarySheet = !showLikeLibrarySheet
                            }
                            ToggleIcon(
                                icon = Icons.Rounded.SpeakerGroup,
                                description = "NectarLink Streaming",
                                active = nectarActive,
                                accentColor = albumAccent,
                            ) {
                                showNectarLinkSheet = !showNectarLinkSheet
                            }
                            ToggleIcon(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                description = "Playing next",
                                active = queueActive,
                                accentColor = albumAccent,
                            ) {
                                lyricsTouchTick++
                                showQueueSheet = !showQueueSheet
                            }
                        }
                        Spacer(Modifier.height(26.dp))
                    }
                }
            }

            if (showSignalPathSheet) {
                val dspState = CadenceDspStore.current()
                val sourceCodec = when {
                    current.isLossless -> current.codecLabel.ifBlank { "FLAC / Lossless" }
                    current.ytVideoId != null -> activeDetailCodec ?: "Opus 160 kbps (48 kHz)"
                    else -> current.codecLabel.ifBlank { "AAC 256 kbps" }
                }
                val outputRoute = when {
                    uiState.usbAudio.isBitPerfectActive -> "USB DAC · Bit-Perfect Direct"
                    uiState.nectarLink.activePeer != null -> "NectarLink · ${uiState.nectarLink.activePeer.displayName}"
                    else -> "System output"
                }
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showSignalPathSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Color(0xFF1C1C22),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    val onAlbumAccent = if (albumAccent.luminance() > 0.36f) Color(0xFF141418) else Color.White
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 22.dp, vertical = 6.dp)
                            .padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Audio effects & signal path",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Source · $sourceCodec", fontSize = 13.5.sp, color = Color.White.copy(alpha = 0.90f))
                            Text(
                                "Audio effects · ${if (dspState.enabled) "Active (Bass ${"%.1f".format(dspState.bassDb)} dB · Treble ${"%.1f".format(dspState.trebleDb)} dB)" else "Off"}",
                                fontSize = 13.5.sp,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                            Text("Output · $outputRoute", fontSize = 13.5.sp, color = Color.White.copy(alpha = 0.84f))
                        }
                        Text("Quick preset", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Flat", "Warm bass", "Clarity & air", "Late night").forEach { preset ->
                                val selected = when (preset) {
                                    "Flat" -> !dspState.enabled
                                    "Warm bass" -> dspState.enabled && dspState.bassDb > 1.5f && dspState.trebleDb < 0f
                                    "Clarity & air" -> dspState.enabled && dspState.clarityEnabled
                                    "Late night" -> dspState.enabled && dspState.bassDb >= 4.0f
                                    else -> false
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) albumAccent else Color.White.copy(alpha = 0.10f))
                                        .clickable {
                                            val nextCfg = when (preset) {
                                                "Warm bass" -> dspState.copy(enabled = true, bassDb = 2.5f, trebleDb = -1.0f, clarityEnabled = false)
                                                "Clarity & air" -> dspState.copy(enabled = true, bassDb = -0.5f, trebleDb = 2.0f, clarityEnabled = true)
                                                "Late night" -> dspState.copy(enabled = true, bassDb = 4.5f, trebleDb = 0.5f, clarityEnabled = false)
                                                else -> dspState.copy(enabled = false, bassDb = 0f, trebleDb = 0f, clarityEnabled = false)
                                            }
                                            CadenceDspStore.update(nextCfg)
                                            showSignalPathSheet = false
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        preset,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) onAlbumAccent else Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable { showSignalPathSheet = false }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Close", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(albumAccent)
                                    .clickable {
                                        showSignalPathSheet = false
                                        showNectarLinkSheet = true
                                    }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Output switcher", color = onAlbumAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            if (showLikeLibrarySheet) {
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showLikeLibrarySheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Color(0xFF1C1C22),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    val sheetContext = LocalContext.current
                    val sourceLabel = when {
                        current.ytVideoId != null && isDownloaded -> "YouTube Music · Saved Offline"
                        current.ytVideoId != null -> "YouTube Music · Streaming"
                        current.isLossless -> "Local Library · Hi-Res Lossless"
                        else -> "Local Library"
                    }
                    val resolvedInfo = current.ytVideoId?.let { resolvedAudioMap[it] }
                    val codecDetail = when {
                        current.isLossless -> current.codecLabel.ifBlank { "Lossless" }
                        resolvedInfo != null -> resolvedInfo.detailLabel
                        current.ytVideoId != null -> activeDetailCodec ?: "Opus · YouTube Music"
                        else -> current.codecLabel.ifBlank { "Audio" }
                    }
                    val loudnessLabel = resolvedInfo?.loudnessDb?.let { db ->
                        " · Loudness ${"%.1f".format(db)} dB"
                    }.orEmpty()
                    val albumLabel = current.album.takeIf { it.isNotBlank() } ?: "Single / Unknown Album"
                    val yearMatch = Regex("\\b(19\\d{2}|20\\d{2})\\b").find(current.album)
                        ?: Regex("\\b(19\\d{2}|20\\d{2})\\b").find(current.title)
                    val releaseMeta = buildString {
                        append(albumLabel)
                        yearMatch?.value?.let { yr ->
                            if (!albumLabel.contains(yr)) append(" · $yr")
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Song Info",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        // 1. Artist (tap opens Artist page)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .tactilePress(0.96f)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    showLikeLibrarySheet = false
                                    onGoToArtist(current)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Artist", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    current.artist.ifBlank { "Unknown Artist" },
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                        }
                        // 2. Release / Album (tap opens Album page)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .tactilePress(0.96f)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    showLikeLibrarySheet = false
                                    onGoToAlbum(current)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(Icons.Rounded.Album, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Release · Album", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    releaseMeta,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                        }
                        // 3. Source & Audio Details
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Source & Audio", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                                Text(sourceLabel, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "$codecDetail$loudnessLabel",
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                val extras = buildList {
                                    if (current.formattedDuration.isNotBlank()) add("Duration ${current.formattedDuration}")
                                    if (!current.motionPosterUrl.isNullOrBlank()) add("Apple Motion Cover")
                                    if (current.ytVideoId != null) add("ID ${current.ytVideoId}")
                                }.joinToString(" · ")
                                if (extras.isNotBlank()) {
                                    Text(
                                        extras,
                                        color = Color.White.copy(alpha = 0.48f),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        // 4. Quick Radio & Share row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple(Icons.Rounded.Radio, "Start Radio") {
                                    showLikeLibrarySheet = false
                                    onStartSongRadio(current)
                                },
                                Triple(Icons.Rounded.Share, "Share") {
                                    showLikeLibrarySheet = false
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${current.title} — ${current.artist}")
                                    }
                                    sheetContext.startActivity(Intent.createChooser(sendIntent, "Share track"))
                                },
                            ).forEach { (icon, label, action) ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .tactilePress(0.95f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable(onClick = action)
                                        .padding(vertical = 12.dp, horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(label, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (showNectarLinkSheet) {
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showNectarLinkSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Color(0xFF1C1C22),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp),
                    ) {
                        NectarLinkInlinePanel(
                            state = uiState.nectarLink,
                            onSelectPeer = {
                                onNectarSelectPeer(it)
                                showNectarLinkSheet = false
                            },
                            onReturnToPhone = {
                                onNectarReturnToPhone()
                                showNectarLinkSheet = false
                            },
                            onRescan = onNectarRescan,
                            onManualConnect = onNectarManualConnect,
                            accentColor = albumAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (showQueueSheet) {
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showQueueSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = Color(0xFF1C1C22),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        QueuePanel(
                            upNext = uiState.upNextTracks,
                            shuffle = uiState.isShuffleEnabled,
                            repeatMode = uiState.repeatMode,
                            autoplayInfinity = uiState.preferences.autoplayInfinity,
                            accent = albumAccent,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleAutoplay = { onToggleAutoplayInfinity(!uiState.preferences.autoplayInfinity) },
                            onMoveItem = onMoveQueueItem,
                            onRemoveItem = onRemoveFromQueue,
                            onPlayTrack = {
                                onPlayTrack(it)
                                showQueueSheet = false
                            },
                        )
                    }
                }
            }

            if (showSleepSpeedDialog) {
                AlertDialog(
                    onDismissRequest = { showSleepSpeedDialog = false },
                    containerColor = Color(0xFF211F26),
                    titleContentColor = Color.White,
                    textContentColor = Color.White.copy(alpha = 0.85f),
                    title = { Text("Sleep timer & speed", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                if (uiState.sleepTimerRemainingMs > 0L)
                                    "Sleep timer · ${formatMs(uiState.sleepTimerRemainingMs)} left"
                                else
                                    "Sleep timer · ${uiState.sleepTimerMode}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color.White,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("Off", "15m", "30m", "End of track").forEach { opt ->
                                    val active = uiState.sleepTimerMode == opt
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) topColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f))
                                            .clickable { onSetSleepTimer(opt) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(if (opt == "End of track") "Track" else opt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                            Text("Playback Speed · ${"%.1fx".format(uiState.playbackSpeed)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                                    val active = abs(uiState.playbackSpeed - spd) < 0.04f
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) topColor.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f))
                                            .clickable { onSetSpeedPitch(spd, uiState.playbackPitch) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("${spd}x", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSleepSpeedDialog = false }) {
                            Text("Done", color = Color(0xFFD0BCFF))
                        }
                    },
                )
            }

            val editLine = uiState.lyricsDoc?.lines?.getOrNull(editingLineIndex)
            if (editLine != null && editingLineIndex >= 0) {
                LyricsLineEditorDialog(
                    line = editLine,
                    onDismiss = { editingLineIndex = -1 },
                    onSave = { text, deltaMs, addInterlude ->
                        onEditLyricLine(editingLineIndex, text, deltaMs, addInterlude)
                        editingLineIndex = -1
                    },
                )
            }
            }
        }
    }
}

@Composable
private fun LyricsLineEditorDialog(
    line: SyncedLyricLine,
    onDismiss: () -> Unit,
    onSave: (String, Long, Boolean) -> Unit,
) {
    var text by remember(line) { mutableStateOf(line.text) }
    var deltaMs by remember(line) { mutableLongStateOf(0L) }
    var addInterlude by remember(line) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Edit Lyric Line", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2C2C2E))
                        .padding(12.dp),
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Time: ${formatMs((line.startMs + deltaMs).coerceAtLeast(0L))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF2C2C2E))
                                .clickable { deltaMs -= 250L }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text("-250ms", style = MaterialTheme.typography.labelSmall, color = Color.White) }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF2C2C2E))
                                .clickable { deltaMs += 250L }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text("+250ms", style = MaterialTheme.typography.labelSmall, color = Color.White) }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { addInterlude = !addInterlude },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = addInterlude, onCheckedChange = { addInterlude = it })
                    Spacer(Modifier.width(6.dp))
                    Text("Insert • • • interlude after line", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text, deltaMs, addInterlude) }) {
                Text("Save", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White.copy(alpha = 0.7f))
            }
        },
    )
}

@Composable
private fun FullBleedArtwork(
    artUri: String?,
    motionPosterUrl: String?,
    paletteKey: String,
    palette: PearArtworkPalette,
    sharp: Boolean,
    isPlaying: Boolean,
    breathingBackdropEnabled: Boolean,
    artModifier: Modifier,
) {
    val sharpAlpha by animateFloatAsState(if (sharp) 1f else 0f, tween(420), label = "sharp")
    val context = LocalContext.current
    val data: Any = artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(paletteKey)
    val effectiveBackdropBlur = 0.068f
    val bgKey = "cadence_np_bg_${data}_$effectiveBackdropBlur"
    val backdrop = remember(data, effectiveBackdropBlur) {
        ImageRequest.Builder(context)
            .data(data)
            .size(544)
            .memoryCacheKey(bgKey)
            .placeholderMemoryCacheKey(bgKey)
            .transformations(
                TrimBlackBarsTransformation(),
                ProgressiveArtTransformation(CoverAspect, blurFraction = effectiveBackdropBlur),
            )
            .crossfade(false)
            .build()
    }

    var lastBgPainter by remember { mutableStateOf<Painter?>(null) }
    var lastFgPainter by remember { mutableStateOf<Painter?>(null) }

    Box(Modifier.fillMaxSize().background(palette.bottom)) {
        AsyncImage(
            model = backdrop,
            contentDescription = null,
            placeholder = lastBgPainter,
            error = lastBgPainter,
            onSuccess = { lastBgPainter = it.painter },
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopCenter,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
        )
        AgslFluidNowPlayingBackdrop(
            topColor = palette.top,
            bottomColor = palette.bottom,
            accentColor = palette.tint,
            isPlaying = isPlaying,
            animateMotion = breathingBackdropEnabled,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (breathingBackdropEnabled) 0.64f else 0.42f },
        )

        val isTallMotion = com.cadence.music.catalog.AppleMusicMatcher.isTallMotionPoster(motionPosterUrl) && motionPosterUrl != null
        // Preserve the true perimeter/sky hue at balanced mid-tone luminance (never crushed to charcoal)
        val motionDissolveColor = remember(palette.edgeColor, palette.bottom) {
            val lum = palette.edgeColor.luminance()
            when {
                lum > 0.36f -> lerp(palette.edgeColor, Color(0xFF2B3136), 0.32f)
                lum > 0.22f -> lerp(palette.edgeColor, Color(0xFF1F2429), 0.16f)
                else -> palette.edgeColor
            }
        }

        // Solid edgeColor canvas behind tall motion poster so the poster's bottom edge
        // dissolves into the exact same color with zero possible horizontal seam on any aspect ratio.
        if (isTallMotion) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(motionDissolveColor),
            )
            val cleanMotionUrl = remember(motionPosterUrl) {
                com.cadence.music.catalog.AppleMusicMatcher.stripMotionTag(motionPosterUrl.orEmpty())
            }
            val cachedVideoFrame = remember(cleanMotionUrl, sharp) {
                MotionPosterFrameCache.get(cleanMotionUrl)
            }
            val previewFrameUrl = remember(motionPosterUrl) {
                com.cadence.music.catalog.AppleMusicMatcher.getPreviewFrameUrl(motionPosterUrl)
            }
            val heroSource: Any = previewFrameUrl ?: data
            val heroKey = if (previewFrameUrl != null) {
                "cadence_np_motion_preview_$previewFrameUrl"
            } else {
                "cadence_np_card_$data"
            }
            val heroStaticRequest = remember(heroSource, heroKey) {
                ImageRequest.Builder(context)
                    .data(heroSource)
                    .size(1080)
                    .memoryCacheKey(heroKey)
                    .placeholderMemoryCacheKey(heroKey)
                    .apply {
                        if (previewFrameUrl == null) transformations(TrimBlackBarsTransformation())
                    }
                    .crossfade(false)
                    .build()
            }
            Box(
                artModifier
                    .fillMaxWidth()
                    .aspectRatio(CoverAspect)
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                // Pixel-exact frozen video frame (after 1st play) or Apple Music 3:4 previewFrame (1st open) — matches RESIZE_MODE_ZOOM with zero jump
                if (cachedVideoFrame != null) {
                    Image(
                        bitmap = cachedVideoFrame,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AsyncImage(
                        model = heroStaticRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Starts animating the moment sheet reaches full screen; blends seamlessly from frozen frame -> motion
                if (sharp) {
                    MotionPosterLayer(
                        url = motionPosterUrl!!,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // Whisper-light top feather only (never dims the sky or subject)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.18f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
                // Reaches 100% opaque motionDissolveColor at 0.84 (above TextureView bottom edge),
                // matching the solid motionDissolveColor canvas below it with zero seam.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.44f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.36f to motionDissolveColor.copy(alpha = 0.44f),
                                0.64f to motionDissolveColor.copy(alpha = 0.88f),
                                0.80f to motionDissolveColor,
                                1f to motionDissolveColor,
                            ),
                        ),
                )
                // 4.dp solid bottom lip inside clipped Box eliminates any 1px subpixel TextureView hairline
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .align(Alignment.BottomCenter)
                        .background(motionDissolveColor),
                )
            }
        }
        val bright = maxOf(palette.bottom.luminance(), palette.top.luminance()).coerceIn(0f, 1f)
        // Only apply full-screen ambient scrim for non-tall-motion covers; tall motion stays at 100% native brightness
        if (!isTallMotion) {
            val dim = 0.12f + 0.14f * bright
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.14f),
                            0.22f to Color.Black.copy(alpha = 0.03f),
                            0.56f to Color.Black.copy(alpha = dim * 0.65f),
                            1f to Color.Black.copy(alpha = dim),
                        ),
                    )
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.52f to Color.Transparent,
                            0.76f to palette.bottom.copy(alpha = 0.26f),
                            1f to palette.bottom.copy(alpha = 0.44f),
                        ),
                    ),
            )
        }

        if (sharpAlpha < 1f) {
            val panelDarkAlpha = (0.14f + 0.14f * bright).coerceIn(0.14f, 0.28f)
            val meshTransition = rememberInfiniteTransition(label = "lyricsMesh")
            val rot1State = meshTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 32_000, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Restart,
                ),
                label = "meshRot1",
            )
            val rot2State = meshTransition.animateFloat(
                initialValue = 360f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 44_000, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Restart,
                ),
                label = "meshRot2",
            )
            val driftXState = meshTransition.animateFloat(
                initialValue = -48f,
                targetValue = 48f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 19_000, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Reverse,
                ),
                label = "meshDriftX",
            )
            val driftYState = meshTransition.animateFloat(
                initialValue = 36f,
                targetValue = -36f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 23_000, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Reverse,
                ),
                label = "meshDriftY",
            )
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - sharpAlpha }) {
                PearBlurredImage(artUri, paletteKey, Modifier.fillMaxSize()) {
                    scaleX = 2.70f
                    scaleY = 2.70f
                    if (isPlaying) rotationZ = rot1State.value
                }
                PearBlurredImage(artUri, paletteKey, Modifier.fillMaxSize()) {
                    scaleX = 2.95f
                    scaleY = 2.95f
                    alpha = 0.65f
                    if (isPlaying) {
                        rotationZ = rot2State.value
                        translationX = driftXState.value
                        translationY = driftYState.value
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = panelDarkAlpha))
                        .background(
                            Brush.verticalGradient(
                                0f to palette.top.copy(alpha = 0.14f),
                                0.5f to Color.Transparent,
                                1f to palette.bottom.copy(alpha = 0.28f),
                            ),
                        ),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TitleRow(
    track: Track,
    isFavorite: Boolean,
    isLiked: Boolean = false,
    dlProgress: Float?,
    isDownloaded: Boolean,
    onFavorite: () -> Unit,
    onToggleLike: () -> Unit = {},
    onDownload: () -> Unit,
    onArtistClick: () -> Unit = {},
    onMore: () -> Unit,
    moreMenuContent: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    letterSpacing = (-0.45).sp,
                ),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.basicMarquee(initialDelayMillis = 2500),
            )
            Text(
                track.artist,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    letterSpacing = (-0.45).sp,
                ),
                color = LocalTint.current.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.tactilePress(0.96f).clickable(onClick = onArtistClick),
            )
        }
        Spacer(Modifier.width(10.dp))
        if (track.ytVideoId != null) {
            if (dlProgress != null) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { dlProgress },
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                CircleButton(
                    icon = if (isDownloaded) Icons.Rounded.CheckCircle else Icons.Rounded.DownloadForOffline,
                    description = if (isDownloaded) "Downloaded" else "Download",
                    onClick = onDownload,
                )
            }
            Spacer(Modifier.width(2.dp))
        }
        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            val favPrimary = MaterialTheme.colorScheme.primary
            val favOnPrimary = MaterialTheme.colorScheme.onPrimary
            M3eMorphButton(
                onClick = onToggleLike,
                active = isLiked,
                restCorner = 18.dp,
                pressedCorner = 9.dp,
                activeCorner = 11.dp,
                containerColor = Color.White.copy(alpha = 0.15f),
                pressedContainerColor = Color.White.copy(alpha = 0.28f),
                activeContainerColor = favPrimary,
                pressedScale = 0.88f,
                modifier = Modifier.size(36.dp).testTag("like_button"),
            ) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) favOnPrimary else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.width(2.dp))
        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            val favPrimary = MaterialTheme.colorScheme.primary
            val favOnPrimary = MaterialTheme.colorScheme.onPrimary
            M3eMorphButton(
                onClick = onFavorite,
                active = isFavorite,
                restCorner = 18.dp,
                pressedCorner = 9.dp,
                activeCorner = 11.dp,
                containerColor = Color.White.copy(alpha = 0.15f),
                pressedContainerColor = Color.White.copy(alpha = 0.28f),
                activeContainerColor = favPrimary,
                pressedScale = 0.88f,
                modifier = Modifier.size(36.dp).testTag("lyrics_tab_button"),
            ) {
                Icon(
                    Icons.Rounded.FormatQuote,
                    contentDescription = "Lyrics",
                    tint = if (isFavorite) favOnPrimary else Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Spacer(Modifier.width(2.dp))
        Box {
            CircleButton(
                icon = Icons.Rounded.MoreHoriz,
                description = "More",
                onClick = onMore,
            )
            moreMenuContent()
        }
    }
}

@Composable
private fun CompactHeader(
    track: Track,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    artModifier: Modifier,
    extra: @Composable () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkThumb(
            artUri = track.artUri,
            paletteKey = track.paletteKey,
            contentDescription = track.title,
            shape = RoundedCornerShape(8.dp),
            modifier = artModifier.size(64.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    letterSpacing = (-0.4).sp,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    letterSpacing = (-0.25).sp,
                ),
                color = Dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        extra()
        CircleButton(
            icon = Icons.Rounded.FormatQuote,
            description = "Close lyrics",
            onClick = onFavorite,
        )
    }
}

@Composable
private fun CircleButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .tactilePress(0.88f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Scrubber(
    positionProvider: () -> Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    badge: String? = null,
    onBadgeClick: () -> Unit = {},
) {
    var preview by remember { mutableStateOf<Float?>(null) }
    val latestPositionProvider by rememberUpdatedState(positionProvider)
    val positionMs by remember {
        derivedStateOf { (latestPositionProvider() / 1000L) * 1000L }
    }
    val duration = durationMs.coerceAtLeast(1L)
    val currentFraction = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val shownFraction = preview ?: currentFraction
    val shownMs = (shownFraction * duration).toLong().coerceIn(0L, duration)

    AnimatedVisibility(visible = preview != null, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    formatMs(shownMs),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White,
                )
            }
        }
    }

    PillSlider(
        value = shownFraction,
        onValueChange = { preview = it },
        onValueChangeFinished = {
            onSeek(it)
            preview = null
        },
    )
    Spacer(Modifier.height(4.dp))
    val timeStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    val dimColor = Dim
    Box(Modifier.fillMaxWidth()) {
        Text(
            formatMs(shownMs),
            style = timeStyle,
            color = dimColor,
            modifier = Modifier.align(Alignment.CenterStart),
        )
        AnimatedVisibility(
            visible = badge != null,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBadgeClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = dimColor, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    badge.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = dimColor,
                )
            }
        }
        Text(
            if (durationMs > 1000L) "-" + formatMs((duration - shownMs).coerceAtLeast(0L)) else "--:--",
            style = timeStyle,
            color = dimColor,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun PillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var startY by remember { mutableFloatStateOf(0f) }
    var scrubMode by remember { mutableStateOf<String?>(null) }
    var overshoot by remember { mutableFloatStateOf(0f) }
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val shown = if (dragging) dragValue else value
    val trackHeight by animateDpAsState(if (dragging) 12.dp else 7.dp, label = "track")
    val elasticScaleX by animateFloatAsState(
        targetValue = 1f + abs(overshoot).coerceIn(0f, 0.035f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 1300f),
        label = "elasticScale",
    )
    val elasticShiftX by animateFloatAsState(
        targetValue = overshoot * 140f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 1300f),
        label = "elasticShift",
    )
    val tint = LocalTint.current
    val haptic = LocalHapticFeedback.current
    var lastHapticBucket by remember { mutableIntStateOf(-1) }
    var hitEdge by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (dragging && scrubMode != null) {
            Text(
                text = scrubMode.orEmpty(),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.34f))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .testTag("playback_scrubber")
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        dragging = true
                        startY = down.position.y
                        scrubMode = null
                        overshoot = 0f
                        hitEdge = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val w = size.width.coerceAtLeast(1).toFloat()
                        dragValue = (down.position.x / w).coerceIn(0f, 1f)
                        lastHapticBucket = (dragValue * 20f).toInt()
                        change(dragValue)

                        var cancelled = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pt = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!pt.pressed) {
                                pt.consume()
                                break
                            }
                            val dx = pt.position.x - pt.previousPosition.x
                            val dy = abs(pt.position.y - startY)
                            val speed = when {
                                dy > 180f -> { scrubMode = "Fine Scrubbing"; 0.25f }
                                dy > 85f -> { scrubMode = "Half-Speed"; 0.50f }
                                else -> { scrubMode = null; 1.0f }
                            }
                            if (dx != 0f || dy > 6f) {
                                pt.consume()
                            }
                            if (dx != 0f) {
                                val rawNext = dragValue + (dx * speed) / w
                                if (rawNext < 0f || rawNext > 1f) {
                                    overshoot = (rawNext - rawNext.coerceIn(0f, 1f)).coerceIn(-0.04f, 0.04f)
                                    if (!hitEdge) {
                                        hitEdge = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                } else {
                                    overshoot = 0f
                                    hitEdge = false
                                }
                                dragValue = rawNext.coerceIn(0f, 1f)
                                val bucket = (dragValue * 20f).toInt()
                                if (bucket != lastHapticBucket) {
                                    lastHapticBucket = bucket
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                change(dragValue)
                            }
                        }
                        dragging = false
                        scrubMode = null
                        overshoot = 0f
                        if (!cancelled) finish(dragValue)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .graphicsLayer {
                        scaleX = elasticScaleX
                        translationX = elasticShiftX
                    }
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.24f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(shown.coerceIn(0f, 1f))
                        .background(if (dragging) Color.White else tint.copy(alpha = 0.92f)),
                )
            }
        }
    }
}

@Composable
private fun Transport(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var pressedIdx by remember { mutableIntStateOf(-1) }
    val morphSpring = spring<Float>(dampingRatio = 0.66f, stiffness = 380f)
    val wPrev by animateFloatAsState(
        when (pressedIdx) { 0 -> 1.55f; 1, 2 -> 0.72f; else -> 0.88f },
        morphSpring,
        label = "tPrevW",
    )
    val wPlay by animateFloatAsState(
        when (pressedIdx) { 1 -> 1.65f; 0, 2 -> 0.92f; else -> if (isPlaying) 1.42f else 1.18f },
        morphSpring,
        label = "tPlayW",
    )
    val wNext by animateFloatAsState(
        when (pressedIdx) { 2 -> 1.55f; 0, 1 -> 0.72f; else -> 0.88f },
        morphSpring,
        label = "tNextW",
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(54.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MorphTransportButton(
            icon = Icons.Rounded.SkipPrevious,
            description = "Previous",
            iconSize = 30.dp,
            isPrimary = false,
            isPlaying = false,
            pressed = pressedIdx == 0,
            modifier = Modifier.weight(wPrev).fillMaxHeight().testTag("prev_button"),
            onPressChange = { pr -> pressedIdx = if (pr) 0 else -1 },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPrevious()
            },
        )
        MorphTransportButton(
            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            description = if (isPlaying) "Pause" else "Play",
            iconSize = 34.dp,
            isPrimary = true,
            isPlaying = isPlaying,
            pressed = pressedIdx == 1,
            modifier = Modifier.weight(wPlay).fillMaxHeight().testTag("play_pause_button"),
            onPressChange = { pr -> pressedIdx = if (pr) 1 else -1 },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        )
        MorphTransportButton(
            icon = Icons.Rounded.SkipNext,
            description = "Next",
            iconSize = 30.dp,
            isPrimary = false,
            isPlaying = false,
            pressed = pressedIdx == 2,
            modifier = Modifier.weight(wNext).fillMaxHeight().testTag("next_button"),
            onPressChange = { pr -> pressedIdx = if (pr) 2 else -1 },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNext()
            },
        )
    }
    }
}

@Composable
private fun MorphTransportButton(
    icon: ImageVector,
    description: String,
    iconSize: Dp,
    isPrimary: Boolean,
    isPlaying: Boolean,
    pressed: Boolean,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val radius by animateDpAsState(
        when {
            pressed -> 16.dp
            isPrimary && isPlaying -> 18.dp
            else -> 27.dp
        },
        spring(dampingRatio = 0.70f, stiffness = 400f),
        label = "mtRad",
    )
    val bg by animateColorAsState(
        when {
            pressed -> Color.White.copy(alpha = 0.40f)
            isPrimary -> Color.White.copy(alpha = 0.30f)
            else -> Color.White.copy(alpha = 0.12f)
        },
        LocalCadenceMotion.current.fastEffects(),
        label = "mtBg",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(bg)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            onPressChange(false)
                        }
                    },
                    onTap = { onClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun ToggleIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val onAccent = if (accentColor.luminance() > 0.36f) Color(0xFF141418) else Color.White
    val tint by animateColorAsState(
        when {
            active -> onAccent
            dimmed -> Color.White.copy(alpha = 0.52f)
            else -> Color.White.copy(alpha = 0.88f)
        },
        LocalCadenceMotion.current.fastEffects(),
        label = "ttint",
    )
    Box(modifier = modifier.size(48.dp), contentAlignment = Alignment.Center) {
        M3eMorphButton(
            onClick = onClick,
            active = active,
            restCorner = 20.dp,
            pressedCorner = 10.dp,
            activeCorner = 12.dp,
            containerColor = if (dimmed) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.14f),
            pressedContainerColor = Color.White.copy(alpha = 0.28f),
            activeContainerColor = accentColor,
            pressedScale = 0.88f,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

private val LyricStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 32.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.65).sp,
)

private val RomanizationStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = (-0.2).sp,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsPanel(
    doc: LyricsDocument?,
    isLoading: Boolean,
    fallbackLines: List<String>,
    fallbackSynced: List<Pair<Long, String>>,
    showPronunciation: Boolean,
    playbackPositionFlow: StateFlow<PlaybackPosition>,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    onTapBackground: () -> Unit = {},
    onLongPressLine: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val playbackPosState = playbackPositionFlow.collectAsStateWithLifecycle()
    val safeDuration by remember(durationMs) {
        derivedStateOf { playbackPosState.value.durationMs.coerceAtLeast(durationMs).coerceAtLeast(1L) }
    }

    val resolvedLines = remember(doc, fallbackLines, fallbackSynced, safeDuration) {
        when {
            doc != null && doc.lines.isNotEmpty() -> doc.lines
            fallbackSynced.isNotEmpty() -> fallbackSynced.mapIndexed { idx, (ms, txt) ->
                val end = fallbackSynced.getOrNull(idx + 1)?.first ?: (ms + 4500L)
                SyncedLyricLine(startMs = ms, endMs = end, text = txt)
            }
            fallbackLines.isNotEmpty() -> {
                val step = (safeDuration / fallbackLines.size.coerceAtLeast(1)).coerceAtLeast(1000L)
                fallbackLines.mapIndexed { idx, txt ->
                    SyncedLyricLine(startMs = idx * step, endMs = (idx + 1) * step, text = txt)
                }
            }
            else -> emptyList()
        }
    }

    if (isLoading && resolvedLines.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Dim, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        return
    }

    if (resolvedLines.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Lyrics aren't available for this song.",
                style = MaterialTheme.typography.bodyLarge,
                color = Dim,
            )
        }
        return
    }

    val offsetMs = doc?.offsetMs ?: 0L
    val active by remember(resolvedLines, offsetMs) {
        derivedStateOf {
            val adj = (playbackPosState.value.positionMs - offsetMs).coerceAtLeast(0L)
            resolvedLines.indexOfLast { it.startMs <= adj + 150L }.coerceAtLeast(0)
        }
    }
    val listState = rememberLazyListState()
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    var lastUserScroll by remember { mutableLongStateOf(0L) }
        var userPausedFollow by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) {
        if (dragged) {
            lastUserScroll = System.currentTimeMillis()
            userPausedFollow = true
        }
    }
    LaunchedEffect(lastUserScroll) {
        if (userPausedFollow) {
            delay(4000)
            userPausedFollow = false
        }
    }

    val viewportHeight by remember {
        derivedStateOf { listState.layoutInfo.viewportSize.height }
    }
    LaunchedEffect(active, userPausedFollow, viewportHeight) {
        if (!userPausedFollow && viewportHeight > 0 && System.currentTimeMillis() - lastUserScroll > 3500) {
            // Apple Music top-anchored reading slot (~10% below header) so every line glides cleanly up
            listState.animateScrollToItem(active, scrollOffset = -(viewportHeight * 0.10f).toInt())
        }
    }

    val iosFling = remember { com.cadence.music.ui.theme.iosFlingBehavior() }
    LazyColumn(
        state = listState,
        flingBehavior = iosFling,
        modifier = Modifier
            .fillMaxSize()
            .testTag("lyrics_list")
            .fadingEdges()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBackground,
            ),
        contentPadding = PaddingValues(top = 24.dp, bottom = 320.dp),
    ) {
        itemsIndexed(resolvedLines, key = { i, l -> "$i-${l.startMs}" }) { i, line ->
            val isActive = i == active
            val distance = abs(i - active)
            val isManualScrolling = dragged || userPausedFollow
            val alphaState = animateFloatAsState(
                when {
                    isActive -> 1f
                    isManualScrolling -> 0.76f
                    i < active -> 0.34f
                    distance == 1 -> 0.52f
                    distance == 2 -> 0.40f
                    else -> 0.30f
                },
                spring(dampingRatio = 0.80f, stiffness = 620f),
                label = "la",
            )
            val waveStiffness = (240f - distance.coerceAtMost(4) * 24f).coerceAtLeast(130f)
            val scaleState = animateFloatAsState(
                if (isActive) 1.025f else 0.96f,
                spring(dampingRatio = 0.74f, stiffness = waveStiffness),
                label = "ls",
            )
            val liftYState = animateFloatAsState(
                if (isActive) -5f else 0f,
                spring(dampingRatio = 0.72f, stiffness = waveStiffness),
                label = "ly",
            )

            // Draw-phase-only 60-120fps fluid karaoke clock (zero Compose recompositions per frame)
            val karaokeTickState = remember { mutableLongStateOf(0L) }
            val anchorPosMs = remember { mutableLongStateOf(0L) }
            val anchorUptimeMs = remember { mutableLongStateOf(0L) }
            LaunchedEffect(isActive, isPlaying) {
                if (!isActive || !isPlaying) return@LaunchedEffect
                var lastSeenPos = -1L
                while (true) {
                    withFrameMillis {
                        val curPos = playbackPosState.value.positionMs
                        val nowUp = android.os.SystemClock.uptimeMillis()
                        if (curPos != lastSeenPos) {
                            lastSeenPos = curPos
                            anchorPosMs.longValue = curPos
                            anchorUptimeMs.longValue = nowUp
                        }
                        karaokeTickState.longValue = nowUp
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .testTag("lyric_line_$i")
                    .tactilePress(0.98f)
                    .graphicsLayer {
                        this.alpha = alphaState.value
                        scaleX = scaleState.value
                        scaleY = scaleState.value
                        translationY = liftYState.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .combinedClickable(
                        onClick = {
                            val targetMs = (line.startMs + offsetMs).coerceAtLeast(0L)
                            onSeek((targetMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f))
                        },
                        onLongClick = {
                            if (doc != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressLine(i)
                            }
                        },
                    )
                    .padding(vertical = 14.dp),
            ) {
                var layoutResult by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
                val sweepModifier = if (isActive && line.text.isNotBlank()) {
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val tickNow = karaokeTickState.longValue
                            val basePos = playbackPosState.value.positionMs
                            val interpolatedPos = if (isPlaying && anchorUptimeMs.longValue > 0L && tickNow >= anchorUptimeMs.longValue) {
                                anchorPosMs.longValue + (tickNow - anchorUptimeMs.longValue).coerceAtMost(350L)
                            } else {
                                basePos
                            }
                            val adjPos = (interpolatedPos + 130L - offsetMs).coerceAtLeast(0L)
                            val layout = layoutResult
                            if (layout != null && layout.lineCount > 0) {
                                val dimWhite = Color.White.copy(alpha = 0.38f)
                                val featherPx = 22.dp.toPx()
                                if (line.words.isNotEmpty()) {
                                    // Exact pixel-accurate per-word/syllable TTML sweep (zero guessing!)
                                    val textLen = line.text.length
                                    var cursor = 0
                                    for (w in line.words) {
                                        val wLen = w.text.length
                                        val startIdx = cursor.coerceIn(0, textLen)
                                        val endIdx = (cursor + wLen).coerceIn(startIdx, textLen)
                                        cursor += wLen
                                        if (endIdx <= startIdx) continue
                                        val visibleEnd = (endIdx - 1).coerceAtLeast(startIdx)
                                        val wDur = (w.endMs - w.startMs).coerceAtLeast(60L).toFloat()
                                        val wf = ((adjPos - w.startMs) / wDur).coerceIn(0f, 1f)
                                        val firstRow = layout.getLineForOffset(startIdx)
                                        val lastRow = layout.getLineForOffset(visibleEnd)
                                        for (r in firstRow..lastRow) {
                                            val rowStartChar = if (r == firstRow) startIdx else layout.getLineStart(r)
                                            val rowEndChar = if (r == lastRow) visibleEnd else (layout.getLineEnd(r, visibleEnd = true) - 1).coerceAtLeast(rowStartChar)
                                            val boxL = layout.getBoundingBox(rowStartChar.coerceIn(0, (textLen - 1).coerceAtLeast(0)))
                                            val boxR = layout.getBoundingBox(rowEndChar.coerceIn(0, (textLen - 1).coerceAtLeast(0)))
                                            val wl = minOf(boxL.left, boxR.left)
                                            val wr = maxOf(boxL.right, boxR.right)
                                            val wt = layout.getLineTop(r)
                                            val wb = layout.getLineBottom(r)
                                            val ww = (wr - wl).coerceAtLeast(1f)
                                            val wh = (wb - wt).coerceAtLeast(1f)
                                            when {
                                                wf >= 1f -> drawRect(Color.White, Offset(wl, wt), Size(ww, wh), blendMode = BlendMode.SrcIn)
                                                wf <= 0f -> drawRect(dimWhite, Offset(wl, wt), Size(ww, wh), blendMode = BlendMode.SrcIn)
                                                else -> {
                                                    val edge = wl + ww * wf
                                                    val f = (featherPx * 0.65f).coerceAtMost(ww * 0.55f).coerceAtLeast(6f)
                                                    drawRect(
                                                        brush = Brush.horizontalGradient(
                                                            colors = listOf(Color.White, dimWhite),
                                                            startX = edge - f,
                                                            endX = edge + f,
                                                        ),
                                                        topLeft = Offset(wl, wt),
                                                        size = Size(ww, wh),
                                                        blendMode = BlendMode.SrcIn,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val singMs = ((line.endMs - line.startMs) * 0.88f).coerceIn(600f, 9000f)
                                    val frac = ((adjPos - line.startMs) / singMs).coerceIn(0f, 1f)
                                    var totalW = 0f
                                    for (r in 0 until layout.lineCount) {
                                        totalW += (layout.getLineRight(r) - layout.getLineLeft(r)).coerceAtLeast(1f)
                                    }
                                    val sweptPx = frac * totalW
                                    var cumW = 0f
                                    for (r in 0 until layout.lineCount) {
                                        val l = layout.getLineLeft(r)
                                        val rt = layout.getLineRight(r)
                                        val t = layout.getLineTop(r)
                                        val b = layout.getLineBottom(r)
                                        val rowW = (rt - l).coerceAtLeast(1f)
                                        val rowH = (b - t).coerceAtLeast(1f)
                                        val localX = sweptPx - cumW
                                        when {
                                            localX >= rowW + featherPx -> {
                                                drawRect(Color.White, Offset(l, t), Size(rowW, rowH), blendMode = BlendMode.SrcIn)
                                            }
                                            localX <= -featherPx -> {
                                                drawRect(dimWhite, Offset(l, t), Size(rowW, rowH), blendMode = BlendMode.SrcIn)
                                            }
                                            else -> {
                                                drawRect(
                                                    brush = Brush.horizontalGradient(
                                                        colors = listOf(Color.White, dimWhite),
                                                        startX = l + localX - featherPx,
                                                        endX = l + localX + featherPx,
                                                    ),
                                                    topLeft = Offset(l, t),
                                                    size = Size(rowW, rowH),
                                                    blendMode = BlendMode.SrcIn,
                                                )
                                            }
                                        }
                                        cumW += rowW
                                    }
                                }
                            }
                        }
                } else {
                    Modifier.fillMaxWidth()
                }

                Text(
                    text = line.text.ifBlank { "• • •" },
                    style = LyricStyle,
                    color = Color.White,
                    onTextLayout = { layoutResult = it },
                    modifier = sweepModifier,
                )

                if (showPronunciation && !line.romanization.isNullOrBlank()) {
                    Text(
                        text = line.romanization,
                        style = RomanizationStyle,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

private fun karaoke(text: String, start: Long, end: Long, pos: Long): AnnotatedString {
    val words = Regex("""\S+\s*""").findAll(text).map { it.value }.toList()
    val total = words.sumOf { it.trim().length.coerceAtLeast(1) }.coerceAtLeast(1)
    val singMs = ((end - start) * 0.85f).coerceIn(600f, 9000f)
    val t = ((pos - start) / singMs).coerceIn(0f, 1f) * total
    return buildAnnotatedString {
        var acc = 0f
        for (w in words) {
            val len = w.trim().length.coerceAtLeast(1)
            val f = ((t - acc) / len).coerceIn(0f, 1f)
            acc += len
            val alpha = 0.42f + 0.58f * f
            pushStyle(SpanStyle(color = Color.White.copy(alpha = alpha)))
            append(w)
            pop()
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QueuePanel(
    upNext: List<Track>,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    autoplayInfinity: Boolean,
    accent: Color,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Track) -> Unit,
    onPlayTrack: (Track) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QueueToggle(
                icon = Icons.Rounded.Shuffle,
                label = "Shuffle",
                active = shuffle,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = onToggleShuffle,
            )
            QueueToggle(
                icon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = "Repeat",
                active = repeatMode != RepeatMode.OFF,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = onCycleRepeat,
            )
            QueueToggle(
                icon = Icons.Rounded.AllInclusive,
                label = "Autoplay",
                active = autoplayInfinity,
                accent = accent,
                modifier = Modifier.weight(1f),
                onClick = onToggleAutoplay,
            )
        }
        Text(
            "Playing Next",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
            color = Color.White,
        )
        Text(
            when (upNext.size) { 0 -> "Nothing queued"; 1 -> "1 song"; else -> "${upNext.size} songs" },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = Dim,
        )
        Spacer(Modifier.height(8.dp))
        val queueFling = remember { com.cadence.music.ui.theme.iosFlingBehavior() }
        LazyColumn(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .fadingEdges(),
            contentPadding = PaddingValues(bottom = 12.dp),
            flingBehavior = queueFling,
        ) {
            itemsIndexed(upNext, key = { idx, t -> "$idx-${t.id}" }) { idx, track ->
                val haptic = LocalHapticFeedback.current
                val density = LocalDensity.current
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRemoveItem(track)
                            true
                        } else false
                    },
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSwiping) Color(0xFFD93848).copy(alpha = 0.85f) else Color.Transparent)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            if (isSwiping) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove from queue",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                ) {
                    var dragAccumPx by remember(idx, track.id) { mutableFloatStateOf(0f) }
                    val stepPx = with(density) { 52.dp.toPx() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPlayTrack(track) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkThumb(
                            artUri = track.artUri,
                            paletteKey = track.paletteKey,
                            contentDescription = track.title,
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                track.artist,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = Dim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .pointerInput(idx, upNext.size) {
                                    detectDragGestures(
                                        onDragStart = { dragAccumPx = 0f },
                                        onDragEnd = { dragAccumPx = 0f },
                                        onDragCancel = { dragAccumPx = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumPx += dragAmount.y
                                            if (dragAccumPx <= -stepPx && idx > 0) {
                                                dragAccumPx = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onMoveItem(idx, idx - 1)
                                            } else if (dragAccumPx >= stepPx && idx < upNext.lastIndex) {
                                                dragAccumPx = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onMoveItem(idx, idx + 1)
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = Dim,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueToggle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val onAccent = if (accent.luminance() > 0.36f) Color(0xFF141418) else Color.White
    val fg by animateColorAsState(
        if (active) onAccent else Color.White,
        LocalCadenceMotion.current.fastEffects(),
        label = "qfg",
    )
    M3eMorphButton(
        onClick = onClick,
        active = active,
        restCorner = 22.dp,
        pressedCorner = 10.dp,
        activeCorner = 12.dp,
        containerColor = Color.White.copy(alpha = 0.14f),
        pressedContainerColor = Color.White.copy(alpha = 0.28f),
        activeContainerColor = accent,
        pressedScale = 0.94f,
        modifier = modifier.height(44.dp),
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(22.dp))
    }
}

private fun Modifier.fadingEdges(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.10f to Color.Black,
                0.80f to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun ForceLightSystemBars() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
    }
}


private object MotionPosterFrameCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(6)
    fun get(url: String): ImageBitmap? = if (url.isBlank()) null else cache.get(url)
    fun put(url: String, frame: ImageBitmap) {
        if (url.isNotBlank()) cache.put(url, frame)
    }
}

@Composable
internal fun MotionPosterLayer(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cleanUrl = remember(url) { com.cadence.music.catalog.AppleMusicMatcher.stripMotionTag(url) }
    val isTall = remember(url) { com.cadence.music.catalog.AppleMusicMatcher.isTallMotionPoster(url) }
    val hasExactPoster = remember(cleanUrl, url) {
        MotionPosterFrameCache.get(cleanUrl) != null ||
            com.cadence.music.catalog.AppleMusicMatcher.getPreviewFrameUrl(url) != null
    }
    val tallFailedState = LocalTallMotionFailed.current
    var videoReady by remember(cleanUrl) { mutableStateOf(false) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (videoReady) 1f else 0f,
        animationSpec = tween(if (hasExactPoster) 90 else 220),
        label = "motionAlpha",
    )

    val exoPlayer = remember(cleanUrl) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setForceHighestSupportedBitrate(true))
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                setMediaItem(MediaItem.fromUri(cleanUrl))
                addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        videoReady = true
                        val pv = playerViewRef
                        if (pv != null && MotionPosterFrameCache.get(cleanUrl) == null) {
                            pv.post {
                                runCatching {
                                    val tv = pv.videoSurfaceView as? TextureView
                                    val tvW = tv?.width ?: 0
                                    val tvH = tv?.height ?: 0
                                    val bmp = if (tv != null && tvW > 0 && tvH > 0) {
                                        val scale = (720f / tvW.coerceAtLeast(1)).coerceAtMost(1f)
                                        tv.getBitmap((tvW * scale).toInt().coerceAtLeast(64), (tvH * scale).toInt().coerceAtLeast(64))
                                    } else {
                                        null
                                    }
                                    if (bmp != null) {
                                        MotionPosterFrameCache.put(cleanUrl, bmp.asImageBitmap())
                                    }
                                }
                            }
                        }
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY && !isPlaying) {
                            play()
                        }
                    }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        if (isTall) tallFailedState?.value = true
                    }
                })
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            runCatching { exoPlayer.release() }
        }
    }

    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                clipChildren = true
                clipToPadding = true
                player = exoPlayer
                playerViewRef = this
            }
        },
        update = { view ->
            playerViewRef = view
            if (view.player !== exoPlayer) {
                view.player = exoPlayer
            }
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
    )
}
