@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.cadence.music.ui.screens

import androidx.compose.foundation.layout.WindowInsets

import androidx.compose.material.icons.rounded.Info

import androidx.compose.animation.animateContentSize

import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import com.cadence.music.audio.OutputMediumKind
import com.cadence.music.data.NowPlayingLayoutPrefs

import com.cadence.music.audio.OutputMediumAnalyzer
import com.cadence.music.playback.CadencePlaybackBridge

import com.cadence.music.ui.theme.CadenceTokens

import com.cadence.music.catalog.AppleMusicMatcher

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.graphics.Matrix
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.SizeTransform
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
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Album
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.cadence.music.audio.dsp.CadenceDspStore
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
import com.cadence.music.ui.components.rememberPearArtworkPalette
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.zIndex
import androidx.compose.material3.Surface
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
import com.enes.innertube.InnerTube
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
private val LocalLyricsStyle = compositionLocalOf { "RISE_GLOW" }

private val Dim: Color
    @Composable get() = LocalTint.current.copy(alpha = 0.62f)

private enum class PanelMode { Artwork, Lyrics, Video }

private object ManualSkipTracker {
    val direction = mutableIntStateOf(0)
}

private object SharedNowPlayingPanelHolder {
    val modeState = mutableStateOf(PanelMode.Artwork)
    val isFullscreenVideoState = mutableStateOf(false)
    val isImmersiveSplitState = mutableStateOf(false)
    val videoStreamCache = mutableMapOf<String, Pair<String, String>?>()
}

private const val CoverAspect = 0.76f

@OptIn(ExperimentalMaterial3Api::class)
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
    isLandscapeFullscreen: Boolean = false,
    onExpandFromSidePane: (() -> Unit)? = null,
) {
    val current = uiState.currentTrack ?: return
    val liveStats by com.cadence.music.playback.CadencePlaybackBridge.audioStats.collectAsStateWithLifecycle()
    val resolvedCodecBadge = remember(current.id, current.isLossless, current.codecLabel, current.ytVideoId, liveStats) {
        when {
            current.isLossless -> current.codecLabel.ifBlank { "Lossless" }
            liveStats.bitDepth > 0 && liveStats.sampleRateHz > 0 -> {
                val srKhz = liveStats.sampleRateHz / 1000.0
                val sr = if (srKhz % 1.0 == 0.0) "${srKhz.toInt()}kHz" else "${"%.1f".format(srKhz)}kHz"
                val tag = if (liveStats.codec.contains("FLAC", ignoreCase = true) ||
                    liveStats.mimeType.contains("flac", ignoreCase = true) ||
                    liveStats.mimeType.contains("dash", ignoreCase = true)
                ) "FLAC" else liveStats.codec.ifBlank { "Lossless" }
                "$tag ${liveStats.bitDepth}-bit/$sr"
            }
            liveStats.codec.isNotBlank() && liveStats.bitrateKbps > 0 -> {
                val niceCodec = when (liveStats.codec.uppercase()) {
                    "OPUS", "WEBM" -> "Opus"
                    "MP4A-LATM", "MP4", "MP4A.40.2", "AAC" -> "AAC"
                    else -> liveStats.codec
                }
                "$niceCodec ${liveStats.bitrateKbps}k"
            }
            current.ytVideoId != null -> "Stream"
            else -> current.codecLabel.ifBlank { "AAC" }
        }
    }
    val isFavorite = current.id in uiState.favoriteIds
    val palette = rememberPearArtworkPalette(current.artUri, current.paletteKey)
    val albumAccent by animateColorAsState(
        targetValue = run {
            val base = if (palette.tint != Color.White) palette.tint else palette.top
            if (base.luminance() < 0.24f) lerp(base, Color.White, 0.48f) else base
        },
        animationSpec = LocalCadenceMotion.current.defaultEffects(),
        label = "albumAccent",
    )

    var mode by SharedNowPlayingPanelHolder.modeState
    var lyricsFull by rememberSaveable { mutableStateOf(false) }
    var showLyricsTools by rememberSaveable { mutableStateOf(false) }
    var showSignalPathSheet by rememberSaveable { mutableStateOf(false) }
    var showNectarLinkSheet by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showTrackInfoSheet by rememberSaveable { mutableStateOf(false) }
    var showDownloadQualitySheet by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteDownload by rememberSaveable { mutableStateOf(false) }
    var showSleepSpeedDialog by rememberSaveable { mutableStateOf(false) }
    var editingLineIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(current.id) {
        editingLineIndex = -1
        confirmDeleteDownload = false
    }

    ForceLightSystemBars()
    val hideStatusBarNow = uiState.preferences.hideStatusBarInPlayer && shown
    val hostView = LocalView.current
    DisposableEffect(hideStatusBarNow) {
        val window = (hostView.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, hostView) }
        if (hideStatusBarNow) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }
    val panelBackProgress = remember { Animatable(0f) }
    var panelBackSwipeDir by remember { mutableFloatStateOf(1f) }
    PredictiveBackHandler(enabled = mode != PanelMode.Artwork) { backFlow ->
        try {
            backFlow.collect { event ->
                panelBackSwipeDir = if (event.swipeEdge == 0) 1f else -1f
                panelBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            mode = PanelMode.Artwork
            panelBackProgress.snapTo(0f)
        } catch (_: CancellationException) {
            panelBackProgress.animateTo(0f, CadenceTokens.PredictiveBackCancelSpring)
        }
    }

    val topColor = palette.top
    val videoId = current.ytVideoId
    val dlProgress = videoId?.let { uiState.downloadProgress[it] }
    val isDownloaded = videoId != null && videoId in uiState.downloadedVideoIds

    CompositionLocalProvider(LocalTint provides Color.White.copy(alpha = 0.72f), LocalLyricsStyle provides uiState.preferences.lyricsStyle) {
        Box(
            containerModifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = panelBackProgress.value
                    if (p > 0.001f && mode != PanelMode.Artwork) {
                        val s = 1f - p * 0.06f
                        scaleX = s
                        scaleY = s
                        translationX = panelBackSwipeDir * p * 18.dp.toPx()
                        shape = RoundedCornerShape(p * 24.dp.toPx())
                        clip = true
                    }
                }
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
            BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
            val isCompactSidePane = !isLandscapeFullscreen && (maxHeight < 520.dp || maxWidth < 380.dp)
            val hasMotionHeroBg = !current.motionPosterUrl.isNullOrBlank()
            val lyricsBackdropLum = remember(palette.top, palette.bottom, palette.tint) {
                maxOf(palette.top.luminance(), palette.bottom.luminance(), palette.tint.luminance())
            }
            val lyricsContrastScrimAlpha by animateFloatAsState(
                targetValue = if (mode == PanelMode.Lyrics) {
                    (0.18f + lyricsBackdropLum * 0.48f).coerceIn(0.18f, 0.54f)
                } else {
                    0f
                },
                animationSpec = tween(260),
                label = "lyrics_contrast_scrim",
            )
            Box(Modifier.fillMaxSize().clipToBounds()) {
                FullBleedArtwork(
                    artUri = current.artUri,
                    motionPosterUrl = current.motionPosterUrl,
                    paletteKey = current.paletteKey,
                    palette = palette,
                    sharp = mode == PanelMode.Artwork && !isCompactSidePane && !isLandscapeFullscreen,
                    isPlaying = uiState.isPlaying,
                    breathingBackdropEnabled = uiState.preferences.breathingBackdropEnabled,
                    artModifier = if (mode == PanelMode.Artwork) artModifier else Modifier,
                )
                if (lyricsContrastScrimAlpha > 0.005f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0B0F).copy(alpha = lyricsContrastScrimAlpha)),
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = if (isLandscapeFullscreen) 28.dp else if (isCompactSidePane) 16.dp else 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isLandscapeFullscreen) Modifier.clickable { onDismiss() } else Modifier)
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
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    modifier = Modifier.weight(1f),
                    label = "pearPanel",
                ) { panel ->
                    val headerArt = if (mode != PanelMode.Artwork) artModifier else Modifier
                    when (panel) {
                        PanelMode.Artwork -> if (isLandscapeFullscreen) {
                            val context = LocalContext.current
                            val hasMotionHero = !current.motionPosterUrl.isNullOrBlank()
                            val artData: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                            val cardRequest = remember(artData) {
                                ImageRequest.Builder(context)
                                    .data(artData)
                                    .size(1080)
                                    .transformations(TrimBlackBarsTransformation())
                                    .crossfade(true)
                                    .build()
                            }
                            var lastCardPainter by remember { mutableStateOf<Painter?>(null) }
                            val scrubberPosState = playbackPositionFlow.collectAsStateWithLifecycle()
                            val scrubberDurationMs by remember(current.durationMs) {
                                derivedStateOf { scrubberPosState.value.durationMs.coerceAtLeast(current.durationMs) }
                            }
                            val liveLyricPreview = remember(uiState.lyricsDoc, scrubberPosState.value.positionMs) {
                                val doc = uiState.lyricsDoc
                                if (doc == null || !doc.isSynced || doc.lines.isEmpty()) null
                                else {
                                    val pos = scrubberPosState.value.positionMs + doc.offsetMs
                                    doc.lines.lastOrNull { !it.isInterlude && it.text.isNotBlank() && it.startMs <= pos }?.text
                                }
                            }
                            val outputDeviceLabel = when {
                                uiState.nectarLink.activePeer != null -> uiState.nectarLink.activePeer.displayName
                                uiState.usbAudio.connectedDeviceName != null -> uiState.usbAudio.connectedDeviceName
                                else -> "This phone"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Left Column: Large square artwork + codec + utility row (Lyrics | Output | Queue)
                                Column(
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val cardShape = RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = artModifier
                                            .weight(1f, fill = false)
                                            .aspectRatio(1f)
                                            .shadow(22.dp, shape = cardShape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.55f))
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
                                        if (hasMotionHero && !current.motionPosterUrl.isNullOrBlank()) {
                                            MotionPosterLayer(
                                                url = current.motionPosterUrl,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }

                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ToggleIcon(
                                            icon = Icons.Rounded.MoreHoriz,
                                            description = "More options",
                                            active = showMoreMenu,
                                            accentColor = albumAccent,
                                        ) {
                                            showMoreMenu = true
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.White.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .tactilePress(0.95f)
                                                    .clip(CircleShape)
                                                    .clickable { showNectarLinkSheet = true },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Icon(Icons.Rounded.SpeakerGroup, contentDescription = "Output", tint = Color.White, modifier = Modifier.size(18.dp))
                                                    Text(
                                                        text = outputDeviceLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White.copy(alpha = 0.9f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                        ToggleIcon(
                                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                            description = "Playing next",
                                            active = showQueueSheet,
                                            accentColor = albumAccent,
                                        ) {
                                            showQueueSheet = !showQueueSheet
                                        }
                                    }
                                }

                                // Right Column: Title + More, Live Lyric, Scrubber, Transport, Shuffle/Repeat
                                Column(
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    TitleRow(
                                        track = current,
                                        isFavorite = isFavorite,
                                        dlProgress = dlProgress,
                                        isDownloaded = isDownloaded,
                                        onFavorite = { onToggleFavorite(current.id) },
                                        onDownload = { if (isDownloaded) confirmDeleteDownload = true else showDownloadQualitySheet = true },
                                        onArtistClick = { onGoToArtist(current) },
                                        onMore = { mode = PanelMode.Lyrics },
                                        moreMenuContent = {},
                                    )
                                    if (!liveLyricPreview.isNullOrBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = liveLyricPreview,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { mode = PanelMode.Lyrics },
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Scrubber(
                                        positionProvider = { scrubberPosState.value.positionMs },
                                        durationMs = scrubberDurationMs,
                                        onSeek = { onSeek(it) },
                                        badge = resolvedCodecBadge,
                                        onBadgeClick = { showSignalPathSheet = true },
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    Transport(
                                        isPlaying = uiState.isPlaying,
                                        onPrevious = onSkipPrevious,
                                        onToggle = onTogglePlayPause,
                                        onNext = onSkipNext,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ToggleIcon(
                                            icon = Icons.Rounded.Shuffle,
                                            description = "Shuffle",
                                            active = uiState.isShuffleEnabled,
                                            accentColor = albumAccent,
                                            onClick = onToggleShuffle,
                                        )
                                        ToggleIcon(
                                            icon = if (uiState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                            description = "Repeat",
                                            active = uiState.repeatMode != RepeatMode.OFF,
                                            accentColor = albumAccent,
                                            onClick = onCycleRepeat,
                                        )
                                    }
                                }
                            }
                        } else if (isCompactSidePane) {
                            val context = LocalContext.current
                            val artData: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                            val cardRequest = remember(artData) {
                                ImageRequest.Builder(context)
                                    .data(artData)
                                    .size(320)
                                    .transformations(TrimBlackBarsTransformation())
                                    .crossfade(true)
                                    .build()
                            }
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onExpandFromSidePane?.invoke() }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AsyncImage(
                                        model = cardRequest,
                                        contentDescription = current.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = artModifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.top),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = current.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = current.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (onExpandFromSidePane != null) {
                                        CircleButton(
                                            icon = Icons.Rounded.KeyboardArrowDown,
                                            description = "Collapse to miniplayer",
                                            onClick = { com.cadence.music.playback.CadencePlaybackBridge.onCollapseLandscapeSidePane?.invoke() },
                                        )
                                        CircleButton(
                                            icon = Icons.Rounded.OpenInFull,
                                            description = "Expand player",
                                            onClick = onExpandFromSidePane,
                                        )
                                    } else {
                                        CircleButton(
                                            icon = Icons.Rounded.MoreHoriz,
                                            description = "More options",
                                            onClick = { showMoreMenu = true },
                                        )
                                    }
                                }

                                Spacer(Modifier.weight(1f))
                            }
                        } else Column(Modifier.fillMaxSize()) {
                            val context = LocalContext.current
                            LaunchedEffect(context) { NowPlayingLayoutPrefs.ensureLoaded(context) }
                            val portraitLayout by NowPlayingLayoutPrefs.layout.collectAsStateWithLifecycle()
                            val hasMotionHero = !current.motionPosterUrl.isNullOrBlank()
                            if (!hasMotionHero && portraitLayout == NowPlayingLayoutPrefs.LAYOUT_VINYL) {
                                // 1:1 Laya Vinyl Turntable Layout: oversized half-off-screen vinyl + brushed aluminum tonearm + right circular action stack
                                val vinylAngle = remember { mutableFloatStateOf(0f) }
                                LaunchedEffect(uiState.isPlaying) {
                                    if (!uiState.isPlaying) return@LaunchedEffect
                                    var lastFrameNs = 0L
                                    while (true) {
                                        withFrameNanos { frameNs ->
                                            if (lastFrameNs != 0L) {
                                                val dtSec = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                                                vinylAngle.floatValue = (vinylAngle.floatValue + dtSec * 30f) % 360f
                                            }
                                            lastFrameNs = frameNs
                                        }
                                    }
                                }
                                val tonearmAngle by animateFloatAsState(
                                    targetValue = if (uiState.isPlaying) 0f else -14f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
                                    label = "layaTonearmAngle",
                                )
                                val artDataVinyl: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                                val vinylArtReq = remember(artDataVinyl) {
                                    ImageRequest.Builder(context)
                                        .data(artDataVinyl)
                                        .size(1080)
                                        .transformations(TrimBlackBarsTransformation())
                                        .crossfade(true)
                                        .build()
                                }
                                val vinylPosState by playbackPositionFlow.collectAsStateWithLifecycle()
                                val vinylDurMs = vinylPosState.durationMs.coerceAtLeast(current.durationMs).coerceAtLeast(1L)
                                val vinylFrac = (vinylPosState.positionMs.toFloat() / vinylDurMs.toFloat()).coerceIn(0f, 1f)
                                val vinylLyricLine = remember(uiState.lyricsDoc, vinylPosState.positionMs) {
                                    val doc = uiState.lyricsDoc
                                    if (doc == null || !doc.isSynced || doc.lines.isEmpty()) null
                                    else {
                                        val pos = vinylPosState.positionMs + doc.offsetMs
                                        doc.lines.lastOrNull { !it.isInterlude && it.text.isNotBlank() && it.startMs <= pos }?.text
                                    }
                                }
                                val liveMediumVinyl by OutputMediumAnalyzer.snapshot.collectAsStateWithLifecycle()
                                val vinylOutputLabel = when {
                                    uiState.nectarLink.activePeer != null -> uiState.nectarLink.activePeer.displayName
                                    uiState.usbAudio.connectedDeviceName != null -> uiState.usbAudio.connectedDeviceName
                                    liveMediumVinyl.kind != OutputMediumKind.SPEAKER -> liveMediumVinyl.summaryLabel
                                    else -> "This phone"
                                }
                                val vinylScope = rememberCoroutineScope()

                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val vinylDiscSize = minOf(maxWidth * 1.02f, maxHeight * 0.60f).coerceIn(280.dp, 540.dp)
                                    val vinylOffsetX = -vinylDiscSize * 0.28f
                                    val vinylOffsetY = (-6).dp
                                    // Top-left oversized spinning vinyl extending past the left edge (scales proportionally to any screen)
                                    Box(
                                        modifier = artModifier
                                            .size(vinylDiscSize)
                                            .offset(x = vinylOffsetX, y = vinylOffsetY)
                                            .align(Alignment.TopStart)
                                            .graphicsLayer { rotationZ = vinylAngle.floatValue }
                                            .shadow(
                                                elevation = 28.dp,
                                                shape = CircleShape,
                                                ambientColor = Color.Black.copy(alpha = 0.65f),
                                                spotColor = Color.Black.copy(alpha = 0.75f),
                                            )
                                            .clip(CircleShape)
                                            .background(Color(0xFF0A0A0D)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val r = size.minDimension * 0.5f
                                            val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(Color(0xFF1A1A20), Color(0xFF0A0A0D), Color(0xFF16161B), Color(0xFF09090C)),
                                                    center = c,
                                                    radius = r,
                                                ),
                                                radius = r,
                                                center = c,
                                            )
                                            // Outer rim subtle bevel highlight
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.14f),
                                                radius = r * 0.992f,
                                                center = c,
                                                style = Stroke(width = 2.0f),
                                            )
                                            // Dense realistic vinyl micro-grooves
                                            val grooveSteps = 22
                                            for (i in 0..grooveSteps) {
                                                val frac = 0.56f + (i.toFloat() / grooveSteps) * 0.40f
                                                val alpha = if (i % 5 == 0) 0.11f else 0.045f
                                                drawCircle(
                                                    color = Color.White.copy(alpha = alpha),
                                                    radius = r * frac,
                                                    center = c,
                                                    style = Stroke(width = if (i % 5 == 0) 1.4f else 0.9f),
                                                )
                                            }
                                            // Diagonal vinyl specular sheen
                                            drawCircle(
                                                brush = Brush.sweepGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = 0.11f),
                                                        Color.Transparent,
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = 0.09f),
                                                        Color.Transparent,
                                                    ),
                                                    center = c,
                                                ),
                                                radius = r * 0.96f,
                                                center = c,
                                            )
                                        }
                                        // Center circular artwork label
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize(0.55f)
                                                .clip(CircleShape)
                                                .background(palette.top),
                                        ) {
                                            AsyncImage(
                                                model = vinylArtReq,
                                                contentDescription = current.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        // Center metallic spindle
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF141418)),
                                        )
                                    }

                                    // Proportional brushed-aluminum tonearm mathematically locked onto the vinyl's outer grooves
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val discPx = vinylDiscSize.toPx()
                                        val discR = discPx * 0.5f
                                        val discCx = vinylOffsetX.toPx() + discR
                                        val discCy = vinylOffsetY.toPx() + discR
                                        val pivot = Offset(
                                            x = (discCx + discR * 1.12f).coerceAtMost(size.width - 34.dp.toPx()),
                                            y = (vinylOffsetY.toPx() + discR * 0.36f).coerceAtLeast(48.dp.toPx()),
                                        )
                                        val tip = Offset(
                                            x = discCx + discR * 0.72f,
                                            y = discCy + discR * 0.44f,
                                        )
                                        val elbow = Offset(
                                            x = tip.x + (pivot.x - tip.x) * 0.16f,
                                            y = tip.y - (tip.y - pivot.y) * 0.14f,
                                        )
                                        // Dark rounded pivot housing base
                                        drawRoundRect(
                                            color = Color(0xFF141418).copy(alpha = 0.85f),
                                            topLeft = Offset(pivot.x - 26.dp.toPx(), pivot.y - 24.dp.toPx()),
                                            size = Size(52.dp.toPx(), 76.dp.toPx()),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                                        )
                                        rotate(degrees = tonearmAngle, pivot = pivot) {
                                            // Counterweight cylinder behind pivot
                                            val cwStart = Offset(pivot.x + 4.dp.toPx(), pivot.y - 12.dp.toPx())
                                            val cwEnd = Offset(pivot.x + 15.dp.toPx(), pivot.y - 38.dp.toPx())
                                            drawLine(
                                                brush = Brush.linearGradient(listOf(Color(0xFFBFC4CC), Color(0xFFEFF2F6), Color(0xFF9EA4AE))),
                                                start = cwStart,
                                                end = cwEnd,
                                                strokeWidth = 17.dp.toPx(),
                                                cap = StrokeCap.Butt,
                                            )
                                            // Gimbal metallic ring + housing
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(Color(0xFFF0F2F5), Color(0xFFC2C7D0), Color(0xFF8C929C)),
                                                    center = pivot,
                                                    radius = 22.dp.toPx(),
                                                ),
                                                radius = 21.dp.toPx(),
                                                center = pivot,
                                            )
                                            drawCircle(
                                                color = Color(0xFF282B30),
                                                radius = 3.2.dp.toPx(),
                                                center = Offset(pivot.x - 2.dp.toPx(), pivot.y - 4.dp.toPx()),
                                            )
                                            drawCircle(
                                                color = Color(0xFF565B64),
                                                radius = 2.0.dp.toPx(),
                                                center = Offset(pivot.x - 3.dp.toPx(), pivot.y + 6.dp.toPx()),
                                            )
                                            // Soft drop shadow under wand
                                            drawLine(
                                                color = Color.Black.copy(alpha = 0.32f),
                                                start = Offset(pivot.x + 3.dp.toPx(), pivot.y + 10.dp.toPx()),
                                                end = Offset(elbow.x + 5.dp.toPx(), elbow.y + 8.dp.toPx()),
                                                strokeWidth = 7.dp.toPx(),
                                                cap = StrokeCap.Round,
                                            )
                                            drawLine(
                                                brush = Brush.linearGradient(listOf(Color(0xFFE8ECF2), Color(0xFFB7BDC7), Color(0xFFF4F6FA))),
                                                start = Offset(pivot.x - 2.dp.toPx(), pivot.y + 6.dp.toPx()),
                                                end = elbow,
                                                strokeWidth = 5.5.dp.toPx(),
                                                cap = StrokeCap.Round,
                                            )
                                            // Angled black headshell cartridge
                                            drawLine(
                                                color = Color(0xFF15161A),
                                                start = elbow,
                                                end = tip,
                                                strokeWidth = 13.dp.toPx(),
                                                cap = StrokeCap.Round,
                                            )
                                            // White curved finger-lift hook + stylus needle dot
                                            drawLine(
                                                color = Color(0xFFE6EAF0),
                                                start = Offset(elbow.x - 8.dp.toPx(), elbow.y + 14.dp.toPx()),
                                                end = Offset(elbow.x - 26.dp.toPx(), elbow.y + 30.dp.toPx()),
                                                strokeWidth = 2.2.dp.toPx(),
                                                cap = StrokeCap.Round,
                                            )
                                            drawCircle(
                                                color = Color.White,
                                                radius = 2.2.dp.toPx(),
                                                center = Offset(tip.x + 2.dp.toPx(), tip.y - 2.dp.toPx()),
                                            )
                                        }
                                    }

                                    // Lower section: Track Info (left) + 6 Vertical Circular Buttons (right) + Scrubber + Bottom 3-icon bar
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Bottom,
                                        ) {
                                            // Bottom-left track metadata & live lyric preview
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 14.dp, bottom = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = current.title,
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 22.sp,
                                                        letterSpacing = (-0.4).sp,
                                                    ),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .marqueeHorizontalFade()
                                                        .basicMarquee(initialDelayMillis = 2000),
                                                )
                                                Text(
                                                    text = current.artist,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                                    color = Color.White.copy(alpha = 0.72f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.clickable { onGoToArtist(current) },
                                                )
                                                Text(
                                                    text = "Playing ${current.album.ifBlank { current.artist }}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                                    color = Color.White.copy(alpha = 0.56f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            lyricsTouchTick++
                                                            mode = PanelMode.Lyrics
                                                        }
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MusicNote,
                                                        contentDescription = null,
                                                        tint = Color.White.copy(alpha = 0.72f),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Text(
                                                        text = vinylLyricLine ?: "Lyrics",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                                        color = Color.White.copy(alpha = 0.68f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.ChevronRight,
                                                        contentDescription = null,
                                                        tint = Color.White.copy(alpha = 0.50f),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }

                                            // Right-hand 6-button vertical circular action stack (1:1 Laya)
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                val vBtnBg = Color.White.copy(alpha = 0.12f)
                                                val vBtnPressed = Color.White.copy(alpha = 0.24f)
                                                M3eMorphButton(
                                                    onClick = {
                                                        vinylScope.launch {
                                                            NowPlayingLayoutPrefs.setLayout(context, NowPlayingLayoutPrefs.LAYOUT_DEFAULT)
                                                        }
                                                    },
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(Icons.Rounded.Album, "Switch player style", tint = Color.White, modifier = Modifier.size(21.dp))
                                                }
                                                M3eMorphButton(
                                                    onClick = { showMoreMenu = true },
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(Icons.Rounded.MoreHoriz, "More options", tint = Color.White, modifier = Modifier.size(21.dp))
                                                }
                                                M3eMorphButton(
                                                    onClick = { onToggleFavorite(current.id) },
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                        contentDescription = "Favorite",
                                                        tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White,
                                                        modifier = Modifier.size(21.dp),
                                                    )
                                                }
                                                M3eMorphButton(
                                                    onClick = onSkipPrevious,
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(Icons.Rounded.FastRewind, "Previous", tint = Color.White, modifier = Modifier.size(21.dp))
                                                }
                                                M3eMorphButton(
                                                    onClick = onTogglePlayPause,
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(23.dp),
                                                    )
                                                }
                                                M3eMorphButton(
                                                    onClick = onSkipNext,
                                                    restCorner = 22.dp,
                                                    pressedCorner = 12.dp,
                                                    containerColor = vBtnBg,
                                                    pressedContainerColor = vBtnPressed,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Icon(Icons.Rounded.FastForward, "Next", tint = Color.White, modifier = Modifier.size(21.dp))
                                                }
                                            }
                                        }

                                        // Slim horizontal scrubber
                                        Scrubber(
                                            positionProvider = { vinylPosState.positionMs },
                                            durationMs = vinylDurMs,
                                            onSeek = onSeek,
                                            badge = resolvedCodecBadge,
                                            onBadgeClick = { showSignalPathSheet = true },
                                        )

                                        // Bottom 3-icon row + subtle output label (1:1 Laya footer)
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceAround,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                ToggleIcon(
                                                    icon = Icons.Rounded.Info,
                                                    description = "Track info",
                                                    active = showTrackInfoSheet,
                                                    accentColor = albumAccent,
                                                ) { showTrackInfoSheet = true }
                                                ToggleIcon(
                                                    icon = Icons.Rounded.Usb,
                                                    description = "Audio output",
                                                    active = showNectarLinkSheet,
                                                    accentColor = albumAccent,
                                                ) { showNectarLinkSheet = true }
                                                ToggleIcon(
                                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                                    description = "Playing next",
                                                    active = showQueueSheet,
                                                    accentColor = albumAccent,
                                                ) { showQueueSheet = !showQueueSheet }
                                            }
                                            Text(
                                                text = vinylOutputLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.56f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable { showNectarLinkSheet = true },
                                            )
                                        }
                                    }
                                }
                            } else if (hasMotionHero) {
                                Box(
                                    modifier = artModifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                )
                            } else {
                                LaunchedEffect(context) { NowPlayingLayoutPrefs.ensureLoaded(context) }
                                val nowPlayingLayout by NowPlayingLayoutPrefs.layout.collectAsStateWithLifecycle()
                                val staticArtScale by animateFloatAsState(
                                    targetValue = if (uiState.isPlaying) 1f else 0.85f,
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
                                    label = "staticArtScale",
                                )
                                val artData: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                                val cardRequest = remember(artData) {
                                    ImageRequest.Builder(context)
                                        .data(artData)
                                        .size(1080)
                                        .transformations(TrimBlackBarsTransformation())
                                        .crossfade(true)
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
                                    when (nowPlayingLayout) {
                                        NowPlayingLayoutPrefs.LAYOUT_VINYL -> {
                                            val vinylAngle = remember { mutableFloatStateOf(0f) }
                                            LaunchedEffect(uiState.isPlaying) {
                                                if (!uiState.isPlaying) return@LaunchedEffect
                                                var lastFrameNs = 0L
                                                while (true) {
                                                    withFrameNanos { frameNs ->
                                                        if (lastFrameNs != 0L) {
                                                            val dtSec = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                                                            vinylAngle.floatValue = (vinylAngle.floatValue + dtSec * 28f) % 360f
                                                        }
                                                        lastFrameNs = frameNs
                                                    }
                                                }
                                            }
                                            Box(
                                                modifier = artModifier
                                                    .fillMaxWidth(0.92f)
                                                    .aspectRatio(1f)
                                                    .graphicsLayer {
                                                        scaleX = staticArtScale
                                                        scaleY = staticArtScale
                                                        rotationZ = vinylAngle.floatValue
                                                    }
                                                    .shadow(
                                                        elevation = 24.dp,
                                                        shape = CircleShape,
                                                        ambientColor = Color.Black.copy(alpha = 0.55f),
                                                        spotColor = Color.Black.copy(alpha = 0.65f),
                                                    )
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF101014)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    val r = size.minDimension * 0.5f
                                                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                                    drawCircle(
                                                        brush = Brush.radialGradient(
                                                            colors = listOf(Color(0xFF1E1E24), Color(0xFF0C0C10), Color(0xFF191920)),
                                                            center = c,
                                                            radius = r,
                                                        ),
                                                        radius = r,
                                                        center = c,
                                                    )
                                                    val grooveFracs = listOf(0.56f, 0.62f, 0.68f, 0.74f, 0.80f, 0.86f, 0.92f)
                                                    grooveFracs.forEach { frac ->
                                                        drawCircle(
                                                            color = Color.White.copy(alpha = 0.06f),
                                                            radius = r * frac,
                                                            center = c,
                                                            style = Stroke(width = 1.2f),
                                                        )
                                                    }
                                                    drawCircle(
                                                        brush = Brush.sweepGradient(
                                                            colors = listOf(
                                                                Color.Transparent,
                                                                Color.White.copy(alpha = 0.12f),
                                                                Color.Transparent,
                                                                albumAccent.copy(alpha = 0.14f),
                                                                Color.Transparent,
                                                            ),
                                                            center = c,
                                                        ),
                                                        radius = r * 0.96f,
                                                        center = c,
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize(0.48f)
                                                        .clip(CircleShape)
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
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF111116)),
                                                )
                                            }
                                        }

                                        NowPlayingLayoutPrefs.LAYOUT_POSTER -> {
                                            val posterShape = RoundedCornerShape(22.dp)
                                            val posterPosState = playbackPositionFlow.collectAsStateWithLifecycle()
                                            val posterLines = uiState.lyricsDoc?.lines.orEmpty()
                                            val posterOffsetMs = uiState.lyricsDoc?.offsetMs ?: 0L
                                            val livePosterLine by remember(posterLines, posterOffsetMs) {
                                                derivedStateOf {
                                                    if (posterLines.isEmpty()) null
                                                    else {
                                                        val adj = (posterPosState.value.positionMs - posterOffsetMs).coerceAtLeast(0L)
                                                        posterLines.lastOrNull { it.startMs <= adj + 180L }?.text?.takeIf { it.isNotBlank() }
                                                    }
                                                }
                                            }
                                            Box(
                                                modifier = artModifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .graphicsLayer {
                                                        scaleX = staticArtScale
                                                        scaleY = staticArtScale
                                                    }
                                                    .drawBehind {
                                                        val glowRadius = size.maxDimension * 0.64f
                                                        drawCircle(
                                                            brush = Brush.radialGradient(
                                                                colors = listOf(
                                                                    albumAccent.copy(alpha = 0.42f),
                                                                    albumAccent.copy(alpha = 0.12f),
                                                                    Color.Transparent,
                                                                ),
                                                                center = center,
                                                                radius = glowRadius,
                                                            ),
                                                            radius = glowRadius,
                                                            center = center,
                                                        )
                                                    }
                                                    .shadow(
                                                        elevation = 24.dp,
                                                        shape = posterShape,
                                                        ambientColor = albumAccent.copy(alpha = 0.45f),
                                                        spotColor = albumAccent.copy(alpha = 0.55f),
                                                    )
                                                    .clip(posterShape)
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
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .fillMaxWidth()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                colors = listOf(
                                                                    Color.Transparent,
                                                                    Color.Black.copy(alpha = 0.78f),
                                                                ),
                                                            ),
                                                        )
                                                        .clickable { mode = PanelMode.Lyrics }
                                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                                ) {
                                                    Text(
                                                        text = livePosterLine ?: current.album.ifBlank { current.artist },
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 18.sp,
                                                            lineHeight = 23.sp,
                                                            letterSpacing = (-0.3).sp,
                                                        ),
                                                        color = Color.White,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }

                                        else -> {
                                            val cardShape = RoundedCornerShape(12.dp)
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
                                            }
                                        }
                                    }
                                }
                            }
                            if (!(!hasMotionHero && portraitLayout == NowPlayingLayoutPrefs.LAYOUT_VINYL)) {
                            val dspCfg = remember { CadenceDspStore.current() }
                            val audioPathLabel = remember(current.id, uiState.usbAudio, dspCfg, uiState.isAutoMixing, resolvedCodecBadge) {
                                if (uiState.isAutoMixing) return@remember "Mixing… · AutoMix"
                                val codec = resolvedCodecBadge
                                val path = when {
                                    uiState.usbAudio.isBitPerfectActive -> "Bit-Perfect USB"
                                    uiState.usbAudio.uacExclusiveClaimed -> "Direct UAC"
                                    dspCfg.enabled -> "DSP Active"
                                    else -> ""
                                }
                                if (path.isBlank()) codec else "$codec · $path"
                            }
                            if (uiState.preferences.showPlayerCodecLine) {
                                val liveMedium by OutputMediumAnalyzer.snapshot.collectAsStateWithLifecycle()
                                val outputDeviceLabel = when {
                                    uiState.nectarLink.activePeer != null -> "NectarLink · ${uiState.nectarLink.activePeer.displayName}"
                                    uiState.usbAudio.connectedDeviceName != null -> uiState.usbAudio.connectedDeviceName
                                    liveMedium.kind != OutputMediumKind.SPEAKER -> liveMedium.summaryLabel
                                    else -> "This phone"
                                }
                                val pillText = outputDeviceLabel
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showNectarLinkSheet = true },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Usb,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.88f),
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = pillText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White.copy(alpha = 0.92f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            TitleRow(
                                track = current,
                                isFavorite = isFavorite,
                                dlProgress = dlProgress,
                                isDownloaded = isDownloaded,
                                onFavorite = { onToggleFavorite(current.id) },
                                onDownload = { if (isDownloaded) confirmDeleteDownload = true else showDownloadQualitySheet = true },
                                onArtistClick = { onGoToArtist(current) },
                                onMore = { mode = PanelMode.Lyrics },
                                moreMenuContent = {},
                            )
                            }
                        }

                        PanelMode.Lyrics -> if (isLandscapeFullscreen) {
                            val context = LocalContext.current
                            var showLyricsMenu by remember { mutableStateOf(false) }
                            val doc = uiState.lyricsDoc
                            var showSingSlider by remember { mutableStateOf(false) }
                            val dspLive by CadenceDspStore.config.collectAsStateWithLifecycle()
                            val singAmount = dspLive.vocalReductionAmount
                            val artData: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                            val outputDeviceLabel = when {
                                uiState.nectarLink.activePeer != null -> uiState.nectarLink.activePeer.displayName
                                uiState.usbAudio.connectedDeviceName != null -> uiState.usbAudio.connectedDeviceName
                                else -> "This phone"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Apple Music iPad-style Left Pane: Artwork + Title/Artist/... + Scrubber + Transport + Volume + Output
                                val landPosState = playbackPositionFlow.collectAsStateWithLifecycle()
                                val landDurMs = landPosState.value.durationMs.coerceAtLeast(current.durationMs).coerceAtLeast(1L)
                                val audioMgr = remember(context) {
                                    context.getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager
                                }
                                val maxVol = remember(audioMgr) {
                                    (audioMgr?.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                                }
                                var landVolFrac by remember {
                                    mutableFloatStateOf(
                                        ((audioMgr?.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) ?: maxVol / 2).toFloat() / maxVol.toFloat()).coerceIn(0f, 1f),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(0.44f)
                                        .fillMaxHeight()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    val cardShape = RoundedCornerShape(16.dp)
                                    Box(
                                        modifier = artModifier
                                            .weight(1f, fill = false)
                                            .aspectRatio(1f)
                                            .shadow(22.dp, shape = cardShape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.55f))
                                            .clip(cardShape)
                                            .background(palette.top)
                                            .clickable { onTogglePlayPause() },
                                    ) {
                                        AsyncImage(
                                            model = artData,
                                            contentDescription = current.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = current.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = current.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        CircleButton(
                                            icon = Icons.Rounded.MoreHoriz,
                                            description = "More options",
                                            modifier = Modifier.size(34.dp),
                                            onClick = { showMoreMenu = true },
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Scrubber(
                                        positionProvider = { landPosState.value.positionMs },
                                        durationMs = landDurMs,
                                        onSeek = onSeek,
                                        badge = if (singAmount > 0.05f) "Sing" else resolvedCodecBadge,
                                        onBadgeClick = { showSignalPathSheet = true },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircleButton(
                                            icon = Icons.Rounded.Shuffle,
                                            description = "Shuffle",
                                            modifier = Modifier.size(36.dp),
                                            onClick = onToggleShuffle,
                                        )
                                        CircleButton(
                                            icon = Icons.Rounded.FastRewind,
                                            description = "Previous",
                                            modifier = Modifier.size(44.dp),
                                            onClick = onSkipPrevious,
                                        )
                                        CircleButton(
                                            icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            description = if (uiState.isPlaying) "Pause" else "Play",
                                            modifier = Modifier.size(50.dp),
                                            onClick = onTogglePlayPause,
                                        )
                                        CircleButton(
                                            icon = Icons.Rounded.FastForward,
                                            description = "Next",
                                            modifier = Modifier.size(44.dp),
                                            onClick = onSkipNext,
                                        )
                                        CircleButton(
                                            icon = Icons.Rounded.Repeat,
                                            description = "Repeat",
                                            modifier = Modifier.size(36.dp),
                                            onClick = onCycleRepeat,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                                        androidx.compose.material3.Slider(
                                            value = landVolFrac,
                                            onValueChange = { f ->
                                                landVolFrac = f.coerceIn(0f, 1f)
                                                val targetIdx = (landVolFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                                                audioMgr?.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, targetIdx, 0)
                                            },
                                            modifier = Modifier.weight(1f).height(24.dp),
                                            colors = androidx.compose.material3.SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White.copy(alpha = 0.85f),
                                                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                            ),
                                        )
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Start,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier
                                                .tactilePress(0.95f)
                                                .clip(CircleShape)
                                                .clickable { showNectarLinkSheet = true },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Rounded.SpeakerGroup, contentDescription = "Output", tint = Color.White, modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = outputDeviceLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                // Apple Music iPad-style Right Pane: Full-height synced lyrics + floating top-right Sing pill + bottom-right Lyrics/Queue toggles
                                Column(
                                    modifier = Modifier
                                        .weight(0.56f)
                                        .fillMaxHeight(),
                                ) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                                                lyricsTouchTick++
                                            },
                                            onLongPressLine = { idx ->
                                                lyricsTouchTick++
                                                editingLineIndex = idx
                                            },
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = if (singAmount > 0.05f) Color.White else Color.Black.copy(alpha = 0.36f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 12.dp, end = 4.dp)
                                                .width(42.dp)
                                                .height(if (showSingSlider) 132.dp else 72.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .clickable {
                                                    if (singAmount > 0.05f) {
                                                        onSetVocalReduction(0f)
                                                        showSingSlider = false
                                                    } else {
                                                        onSetVocalReduction(0.68f)
                                                        showSingSlider = true
                                                    }
                                                },
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Bottom,
                                            ) {
                                                if (showSingSlider) {
                                                    Text(
                                                        text = "${((1f - singAmount) * 100f).roundToInt()}%",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (singAmount > 0.05f) Color(0xFF141418) else Color.White,
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.Mic,
                                                    contentDescription = "Sing vocal reduction",
                                                    tint = if (singAmount > 0.05f) Color(0xFF141418) else Color.White,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            CircleButton(
                                                icon = Icons.Rounded.Translate,
                                                description = "Toggle pronunciation",
                                                modifier = Modifier.size(36.dp),
                                                onClick = onTogglePronunciation,
                                            )
                                            ToggleIcon(
                                                icon = Icons.Rounded.FormatQuote,
                                                description = "Lyrics",
                                                active = true,
                                                accentColor = albumAccent,
                                            ) {
                                                mode = PanelMode.Artwork
                                            }
                                            ToggleIcon(
                                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                                description = "Playing next",
                                                active = showQueueSheet,
                                                accentColor = albumAccent,
                                            ) {
                                                showQueueSheet = !showQueueSheet
                                            }
                                        }
                                    }
                                }
                            }
                        } else Column(Modifier.fillMaxSize()) {
                            val context = LocalContext.current
                            var showLyricsMenu by remember { mutableStateOf(false) }
                            val doc = uiState.lyricsDoc
                            var showSingSlider by remember { mutableStateOf(false) }
                            val dspLive by CadenceDspStore.config.collectAsStateWithLifecycle()
                            val singAmount = dspLive.vocalReductionAmount
                            if (isCompactSidePane) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MaterialTheme(
                                        colorScheme = MaterialTheme.colorScheme.copy(
                                            surfaceContainer = Color(0xFF1A1D26),
                                            onSurfaceVariant = Color.White,
                                        ),
                                    ) {
                                        ArtworkThumb(
                                            artUri = current.artUri,
                                            paletteKey = current.paletteKey,
                                            contentDescription = current.title,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = headerArt.size(40.dp),
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = current.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = current.artist,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = Dim,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    CircleButton(
                                        icon = Icons.Rounded.KeyboardArrowDown,
                                        description = "Collapse to miniplayer",
                                        onClick = { com.cadence.music.playback.CadencePlaybackBridge.onCollapseLandscapeSidePane?.invoke() },
                                    )
                                    CircleButton(
                                        icon = Icons.Rounded.OpenInFull,
                                        description = "Expand full-screen player",
                                        onClick = { onExpandFromSidePane?.invoke() },
                                    )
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
                                                    text = { Text("Reset timing", color = Color.White) },
                                                    onClick = {
                                                        onResetLyricsEdits()
                                                        showLyricsMenu = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else CompactHeader(
                                track = current,
                                isFavorite = isFavorite,
                                onFavorite = { onToggleFavorite(current.id) },
                                artModifier = headerArt.clickable { mode = PanelMode.Artwork },
                            ) {
                                CircleButton(
                                    icon = if (lyricsFull) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                    description = if (lyricsFull) "Show player controls" else "Hide controls for full-screen lyrics",
                                    modifier = Modifier.size(40.dp),
                                    onClick = {
                                        lyricsFull = !lyricsFull
                                        lyricsTouchTick++
                                    },
                                )
                                Spacer(Modifier.width(6.dp))
                                CircleButton(
                                    icon = Icons.Rounded.Mic,
                                    description = "Sing vocal reduction",
                                    modifier = Modifier.size(40.dp),
                                    onClick = {
                                        lyricsTouchTick++
                                        showSingSlider = !showSingSlider
                                        if (showSingSlider && singAmount < 0.05f) onSetVocalReduction(0.65f)
                                    },
                                )
                                Spacer(Modifier.width(6.dp))
                                Box {
                                    CircleButton(
                                        icon = Icons.Rounded.Tune,
                                        description = "Lyrics options",
                                        modifier = Modifier.size(40.dp),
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
                                Spacer(Modifier.width(6.dp))
                            }

                            if (showSingSlider) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Vocals", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    androidx.compose.material3.Slider(
                                        value = 1f - singAmount,
                                        onValueChange = { onSetVocalReduction((1f - it).coerceIn(0f, 1f)) },
                                        valueRange = 0.12f..1f,
                                        modifier = Modifier.weight(1f),
                                        colors = androidx.compose.material3.SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                                        ),
                                    )
                                    Text("${((1f - singAmount) * 100f).roundToInt()}%", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                                }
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

                        PanelMode.Video -> {
                            val videoContext = LocalContext.current
                            val videoPosState by playbackPositionFlow.collectAsStateWithLifecycle()
                            val videoPositionMs = videoPosState.positionMs
                            val videoIsPlaying = uiState.isPlaying
                            val videoKey = current.ytVideoId ?: "${current.title}|${current.artist}"
                            var streamPair by remember(videoKey) {
                                mutableStateOf(SharedNowPlayingPanelHolder.videoStreamCache[videoKey])
                            }
                            var isResolvingVideo by remember(videoKey) {
                                mutableStateOf(!SharedNowPlayingPanelHolder.videoStreamCache.containsKey(videoKey))
                            }

                            LaunchedEffect(videoKey, current.title, current.artist, current.ytVideoId) {
                                if (SharedNowPlayingPanelHolder.videoStreamCache.containsKey(videoKey)) {
                                    streamPair = SharedNowPlayingPanelHolder.videoStreamCache[videoKey]
                                    isResolvingVideo = false
                                    return@LaunchedEffect
                                }
                                isResolvingVideo = true
                                val resolved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    InnerTube.findMusicVideoUrl(current.title, current.artist, current.ytVideoId)
                                }
                                SharedNowPlayingPanelHolder.videoStreamCache[videoKey] = resolved
                                streamPair = resolved
                                isResolvingVideo = false
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val pair = streamPair
                                when {
                                    isResolvingVideo -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            LoadingIndicator(
                                                color = Color.White,
                                                modifier = Modifier.size(32.dp),
                                            )
                                            Text(
                                                text = "Loading music video…",
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 13.sp,
                                            )
                                        }
                                    }
                                    pair == null -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SmartDisplay,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.45f),
                                                modifier = Modifier.size(40.dp),
                                            )
                                            Text(
                                                text = "No music video found for this track",
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 14.sp,
                                            )
                                            Text(
                                                text = "Tap to return to artwork",
                                                color = Color.White.copy(alpha = 0.48f),
                                                fontSize = 12.sp,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { mode = PanelMode.Artwork }
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                    else -> {
                                        val (videoUrl, ua) = pair
                                        var mvReady by remember(videoUrl) { mutableStateOf(false) }
                                        var isFullscreen by SharedNowPlayingPanelHolder.isFullscreenVideoState
                                        var isImmersiveSplit by SharedNowPlayingPanelHolder.isImmersiveSplitState
                                        val isHorizontal = isLandscapeFullscreen ||
                                            LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                        val mvAlpha by animateFloatAsState(if (mvReady) 1f else 0f, tween(280), label = "mvAlpha")
                                        val videoPlayer = remember(videoUrl) {
                                            val factory = DefaultHttpDataSource.Factory()
                                                .setUserAgent(ua)
                                                .setAllowCrossProtocolRedirects(true)
                                            ExoPlayer.Builder(videoContext)
                                                .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
                                                .build()
                                                .apply {
                                                    volume = 0f
                                                    repeatMode = Player.REPEAT_MODE_ONE
                                                    setMediaItem(MediaItem.fromUri(videoUrl))
                                                    addListener(object : Player.Listener {
                                                        override fun onRenderedFirstFrame() {
                                                            mvReady = true
                                                        }
                                                        override fun onPlaybackStateChanged(playbackState: Int) {
                                                            if (playbackState == Player.STATE_READY) {
                                                                mvReady = true
                                                            }
                                                        }
                                                    })
                                                    prepare()
                                                    if (videoPositionMs > 1500L) seekTo(videoPositionMs)
                                                    playWhenReady = videoIsPlaying
                                                }
                                        }
                                        LaunchedEffect(videoPlayer, videoIsPlaying, mvReady, isImmersiveSplit, isFullscreen) {
                                            if (mvReady && videoPlayer.duration > 0L && videoPositionMs < videoPlayer.duration) {
                                                val d = kotlin.math.abs(videoPlayer.currentPosition - videoPositionMs)
                                                if (d > 500L) videoPlayer.seekTo(videoPositionMs)
                                            }
                                            videoPlayer.playWhenReady = videoIsPlaying
                                            if (videoIsPlaying && videoPlayer.playbackState == Player.STATE_READY) {
                                                videoPlayer.play()
                                            }
                                        }
                                        LaunchedEffect(videoPlayer, videoPositionMs / 1000L, videoIsPlaying) {
                                            if (videoIsPlaying && !videoPlayer.isPlaying && videoPlayer.playbackState == Player.STATE_READY) {
                                                videoPlayer.playWhenReady = true
                                                videoPlayer.play()
                                            }
                                            val drift = kotlin.math.abs(videoPlayer.currentPosition - videoPositionMs)
                                            if (drift > 750L && videoPlayer.duration > 0L && videoPositionMs < videoPlayer.duration) {
                                                videoPlayer.seekTo(videoPositionMs)
                                            }
                                        }
                                        DisposableEffect(videoPlayer) {
                                            onDispose { videoPlayer.release() }
                                        }
                                        BoxWithConstraints(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                        val fitByHeight = maxHeight * (16f / 9f)
                                        val videoCardModifier = if (fitByHeight < maxWidth) {
                                            Modifier.fillMaxHeight().aspectRatio(16f / 9f)
                                        } else {
                                            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                        }
                                        Box(
                                            modifier = videoCardModifier
                                                .clip(RoundedCornerShape(CadenceTokens.VideoCardCorner))
                                                .background(Color.Black.copy(alpha = 0.28f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!isFullscreen && !isImmersiveSplit) {
                                                AndroidView(
                                                    factory = { ctx ->
                                                        (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                                                            useController = false
                                                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                            visibility = android.view.View.INVISIBLE
                                                            alpha = 0f
                                                            player = videoPlayer
                                                        }
                                                    },
                                                    update = { view ->
                                                        if (view.player !== videoPlayer) view.player = videoPlayer
                                                        val targetVis = if (mvReady) android.view.View.VISIBLE else android.view.View.INVISIBLE
                                                        if (view.visibility != targetVis) view.visibility = targetVis
                                                        view.alpha = mvAlpha
                                                    },
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            if (!mvReady) {
                                                LoadingIndicator(
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(30.dp),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.52f))
                                                    .clickable { mode = PanelMode.Artwork },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Back to artwork",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            if (mvReady) {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    run {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color.Black.copy(alpha = 0.62f),
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .clickable { isImmersiveSplit = true },
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.FormatQuote,
                                                                    contentDescription = "Immersive video and lyrics",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                                Text(
                                                                    text = "Immersive",
                                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                                        fontWeight = FontWeight.SemiBold,
                                                                    ),
                                                                    color = Color.White,
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.Black.copy(alpha = 0.56f))
                                                            .clickable { isFullscreen = true },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.OpenInFull,
                                                            contentDescription = "Fullscreen video",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        }
                                        if (isFullscreen) {
                                            Dialog(
                                                onDismissRequest = { isFullscreen = false },
                                                properties = DialogProperties(
                                                    usePlatformDefaultWidth = false,
                                                    decorFitsSystemWindows = false,
                                                ),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    AndroidView(
                                                        factory = { ctx ->
                                                            (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                                                                useController = false
                                                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                                player = videoPlayer
                                                            }
                                                        },
                                                        update = { view ->
                                                            if (view.player !== videoPlayer) view.player = videoPlayer
                                                        },
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .statusBarsPadding()
                                                            .padding(16.dp)
                                                            .size(40.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.Black.copy(alpha = 0.62f))
                                                            .clickable { isFullscreen = false },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.CloseFullscreen,
                                                            contentDescription = "Exit fullscreen",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (isImmersiveSplit) {
                                            Dialog(
                                                onDismissRequest = { isImmersiveSplit = false },
                                                properties = DialogProperties(
                                                    usePlatformDefaultWidth = false,
                                                    decorFitsSystemWindows = false,
                                                ),
                                            ) {
                                                val dialogView = LocalView.current
                                                DisposableEffect(dialogView) {
                                                    val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
                                                    val controller = dialogWindow?.let { WindowCompat.getInsetsController(it, dialogView) }
                                                    controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                                    controller?.hide(WindowInsetsCompat.Type.systemBars())
                                                    onDispose {
                                                        controller?.show(WindowInsetsCompat.Type.systemBars())
                                                    }
                                                }
                                                val immersiveBg = lerp(palette.bottom, Color(0xFF09090D), 0.56f)
                                                var immersiveControlsVisible by remember { mutableStateOf(true) }
                                                var immersiveTouchTick by remember { mutableIntStateOf(0) }
                                                LaunchedEffect(immersiveTouchTick, immersiveControlsVisible, uiState.isPlaying) {
                                                    if (immersiveControlsVisible && uiState.isPlaying) {
                                                        kotlinx.coroutines.delay(3500L)
                                                        immersiveControlsVisible = false
                                                    }
                                                }
                                                BoxWithConstraints(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(immersiveBg)
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null,
                                                        ) {
                                                            immersiveControlsVisible = !immersiveControlsVisible
                                                            immersiveTouchTick++
                                                        },
                                                ) {
                                                    val isLandscapeImmersive = maxWidth > maxHeight
                                                    val immersiveLyricsBottomPad by animateDpAsState(
                                                        targetValue = if (immersiveControlsVisible) 144.dp else 20.dp,
                                                        animationSpec = LocalCadenceMotion.current.defaultSpatial(),
                                                        label = "immersiveLyricsBottomPad",
                                                    )
                                                    if (isLandscapeImmersive) {
                                                        // Landscape: clipped left video with horizontal feather into right lyrics
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.CenterStart)
                                                                .fillMaxHeight()
                                                                .fillMaxWidth(CadenceTokens.ImmersiveVideoWidthFraction)
                                                                .clipToBounds(),
                                                        ) {
                                                            AndroidView(
                                                                factory = { ctx ->
                                                                    (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                                                                        useController = false
                                                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                                        clipToOutline = true
                                                                        clipChildren = true
                                                                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                                        player = videoPlayer
                                                                    }
                                                                },
                                                                update = { view ->
                                                                    if (view.player !== videoPlayer) view.player = videoPlayer
                                                                },
                                                                modifier = Modifier.fillMaxSize().clipToBounds(),
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .background(
                                                                        Brush.horizontalGradient(
                                                                            0.00f to Color.Transparent,
                                                                            0.54f to Color.Transparent,
                                                                            0.76f to immersiveBg.copy(alpha = 0.62f),
                                                                            0.92f to immersiveBg.copy(alpha = 0.94f),
                                                                            1.00f to immersiveBg,
                                                                        )
                                                                    ),
                                                            )
                                                        }

                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.CenterEnd)
                                                                .fillMaxHeight()
                                                                .fillMaxWidth(CadenceTokens.ImmersiveLyricsWidthFraction)
                                                                .navigationBarsPadding()
                                                                .padding(start = 14.dp, end = 24.dp, top = 52.dp, bottom = immersiveLyricsBottomPad),
                                                        ) {
                                                            LyricsPanel(
                                                                doc = uiState.lyricsDoc,
                                                                isLoading = uiState.isLoadingLyrics,
                                                                fallbackLines = current.lyrics,
                                                                fallbackSynced = current.syncedLyrics,
                                                                showPronunciation = uiState.showPronunciation,
                                                                playbackPositionFlow = playbackPositionFlow,
                                                                durationMs = current.durationMs,
                                                                isPlaying = uiState.isPlaying,
                                                                onSeek = { frac ->
                                                                    immersiveTouchTick++
                                                                    onSeek(frac)
                                                                },
                                                                onTapBackground = {
                                                                    immersiveControlsVisible = !immersiveControlsVisible
                                                                    immersiveTouchTick++
                                                                },
                                                                onLongPressLine = { idx -> editingLineIndex = idx },
                                                            )
                                                        }
                                                    } else {
                                                        // Portrait: clipped top video with vertical bottom feather into full-width lyrics below
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopCenter)
                                                                .fillMaxWidth()
                                                                .fillMaxHeight(0.42f)
                                                                .clipToBounds(),
                                                        ) {
                                                            AndroidView(
                                                                factory = { ctx ->
                                                                    (LayoutInflater.from(ctx).inflate(R.layout.player_view_texture, null) as PlayerView).apply {
                                                                        useController = false
                                                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                                        clipToOutline = true
                                                                        clipChildren = true
                                                                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                                        player = videoPlayer
                                                                    }
                                                                },
                                                                update = { view ->
                                                                    if (view.player !== videoPlayer) view.player = videoPlayer
                                                                },
                                                                modifier = Modifier.fillMaxSize().clipToBounds(),
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .background(
                                                                        Brush.verticalGradient(
                                                                            0.00f to Color.Transparent,
                                                                            0.52f to Color.Transparent,
                                                                            0.78f to immersiveBg.copy(alpha = 0.68f),
                                                                            0.94f to immersiveBg.copy(alpha = 0.95f),
                                                                            1.00f to immersiveBg,
                                                                        )
                                                                    ),
                                                            )
                                                        }

                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomCenter)
                                                                .fillMaxWidth()
                                                                .fillMaxHeight(0.58f)
                                                                .navigationBarsPadding()
                                                                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = immersiveLyricsBottomPad),
                                                        ) {
                                                            LyricsPanel(
                                                                doc = uiState.lyricsDoc,
                                                                isLoading = uiState.isLoadingLyrics,
                                                                fallbackLines = current.lyrics,
                                                                fallbackSynced = current.syncedLyrics,
                                                                showPronunciation = uiState.showPronunciation,
                                                                playbackPositionFlow = playbackPositionFlow,
                                                                durationMs = current.durationMs,
                                                                isPlaying = uiState.isPlaying,
                                                                onSeek = { frac ->
                                                                    immersiveTouchTick++
                                                                    onSeek(frac)
                                                                },
                                                                onTapBackground = {
                                                                    immersiveControlsVisible = !immersiveControlsVisible
                                                                    immersiveTouchTick++
                                                                },
                                                                onLongPressLine = { idx -> editingLineIndex = idx },
                                                            )
                                                        }
                                                    }

                                                    // Auto-hiding top-right Exit button
                                                    androidx.compose.animation.AnimatedVisibility(
                                                        visible = immersiveControlsVisible,
                                                        enter = fadeIn(tween(180)),
                                                        exit = fadeOut(tween(220)),
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .statusBarsPadding()
                                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                                    ) {
                                                        M3eMorphButton(
                                                            onClick = { isImmersiveSplit = false },
                                                            restCorner = 20.dp,
                                                            pressedCorner = 12.dp,
                                                            containerColor = Color.Black.copy(alpha = 0.54f),
                                                            pressedContainerColor = Color.White.copy(alpha = 0.24f),
                                                            modifier = Modifier.size(40.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.CloseFullscreen,
                                                                contentDescription = "Exit immersive mode",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(20.dp),
                                                            )
                                                        }
                                                    }

                                                    // Auto-hiding bottom Play/Pause + Seekbar overlay
                                                    androidx.compose.animation.AnimatedVisibility(
                                                        visible = immersiveControlsVisible,
                                                        enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = 500f)) { it / 2 },
                                                        exit = fadeOut(tween(220)) + slideOutVertically(spring(dampingRatio = 0.90f, stiffness = 500f)) { it / 2 },
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .fillMaxWidth(),
                                                    ) {
                                                        val immDurMs = videoPosState.durationMs.coerceAtLeast(current.durationMs).coerceAtLeast(1L)
                                                        val immFrac = (videoPositionMs.toFloat() / immDurMs.toFloat()).coerceIn(0f, 1f)
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .navigationBarsPadding()
                                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                        Column(
                                                            modifier = Modifier
                                                                .widthIn(max = 560.dp)
                                                                .fillMaxWidth()
                                                                .clip(RoundedCornerShape(24.dp))
                                                                .background(Color.Black.copy(alpha = 0.68f))
                                                                .padding(horizontal = 18.dp, vertical = 10.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                                        ) {
                                                            androidx.compose.material3.Slider(
                                                                value = immFrac,
                                                                onValueChange = { f ->
                                                                    immersiveTouchTick++
                                                                    onSeek(f.coerceIn(0f, 1f))
                                                                },
                                                                modifier = Modifier.fillMaxWidth(),
                                                                colors = androidx.compose.material3.SliderDefaults.colors(
                                                                    thumbColor = Color.White,
                                                                    activeTrackColor = Color.White,
                                                                    inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                                                                ),
                                                            )
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                val elSec = (videoPositionMs / 1000L).coerceAtLeast(0L)
                                                                val remSec = ((immDurMs - videoPositionMs) / 1000L).coerceAtLeast(0L)
                                                                Text(
                                                                    text = "%d:%02d".format(elSec / 60L, elSec % 60L),
                                                                    fontSize = 11.5.sp,
                                                                    color = Color.White.copy(alpha = 0.72f),
                                                                )
                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                ) {
                                                                    M3eMorphButton(
                                                                        onClick = {
                                                                            immersiveTouchTick++
                                                                            onSkipPrevious()
                                                                        },
                                                                        restCorner = 22.dp,
                                                                        pressedCorner = 12.dp,
                                                                        containerColor = Color.White.copy(alpha = 0.14f),
                                                                        pressedContainerColor = Color.White.copy(alpha = 0.28f),
                                                                        modifier = Modifier.size(42.dp),
                                                                    ) {
                                                                        Icon(Icons.Rounded.FastRewind, "Previous", tint = Color.White, modifier = Modifier.size(22.dp))
                                                                    }
                                                                    M3eMorphButton(
                                                                        onClick = {
                                                                            immersiveTouchTick++
                                                                            onTogglePlayPause()
                                                                        },
                                                                        restCorner = 26.dp,
                                                                        pressedCorner = 14.dp,
                                                                        containerColor = Color.White.copy(alpha = 0.22f),
                                                                        pressedContainerColor = Color.White.copy(alpha = 0.36f),
                                                                        modifier = Modifier.size(52.dp),
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                                                            tint = Color.White,
                                                                            modifier = Modifier.size(28.dp),
                                                                        )
                                                                    }
                                                                    M3eMorphButton(
                                                                        onClick = {
                                                                            immersiveTouchTick++
                                                                            onSkipNext()
                                                                        },
                                                                        restCorner = 22.dp,
                                                                        pressedCorner = 12.dp,
                                                                        containerColor = Color.White.copy(alpha = 0.14f),
                                                                        pressedContainerColor = Color.White.copy(alpha = 0.28f),
                                                                        modifier = Modifier.size(42.dp),
                                                                    ) {
                                                                        Icon(Icons.Rounded.FastForward, "Next", tint = Color.White, modifier = Modifier.size(22.dp))
                                                                    }
                                                                }
                                                                Text(
                                                                    text = "-%d:%02d".format(remSec / 60L, remSec % 60L),
                                                                    fontSize = 11.5.sp,
                                                                    color = Color.White.copy(alpha = 0.72f),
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
                            }
                        }

                    }
                }

                val activeVinylLayout by NowPlayingLayoutPrefs.layout.collectAsStateWithLifecycle()
                val isLayaVinylPortrait = !isCompactSidePane && !isLandscapeFullscreen && mode == PanelMode.Artwork && activeVinylLayout == NowPlayingLayoutPrefs.LAYOUT_VINYL && current.motionPosterUrl.isNullOrBlank()
                val showBottomDeck = !(mode == PanelMode.Lyrics && (lyricsFull || isCompactSidePane)) && !isLandscapeFullscreen && !isLayaVinylPortrait
                if (isCompactSidePane && mode == PanelMode.Lyrics) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToggleIcon(
                            icon = Icons.Rounded.FormatQuote,
                            description = "Back to player controls",
                            active = true,
                            accentColor = albumAccent,
                            modifier = Modifier.testTag("lyrics_tab_button"),
                        ) {
                            mode = PanelMode.Artwork
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircleButton(
                                icon = Icons.Rounded.SkipPrevious,
                                description = "Previous",
                                onClick = { onSkipPrevious() },
                            )
                            CircleButton(
                                icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                description = if (uiState.isPlaying) "Pause" else "Play",
                                onClick = { onTogglePlayPause() },
                            )
                            CircleButton(
                                icon = Icons.Rounded.SkipNext,
                                description = "Next",
                                onClick = { onSkipNext() },
                            )
                        }
                        ToggleIcon(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            description = "Playing next",
                            active = showQueueSheet,
                            accentColor = albumAccent,
                        ) {
                            showQueueSheet = !showQueueSheet
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showBottomDeck,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeIn(tween(220)),
                    exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 340f)) + fadeOut(tween(200)),
                ) {
                    Column {
                        Spacer(Modifier.height(18.dp))
                        val scrubberPosState = playbackPositionFlow.collectAsStateWithLifecycle()
                        val scrubberDurationMs by remember(current.durationMs) {
                            derivedStateOf { scrubberPosState.value.durationMs.coerceAtLeast(current.durationMs) }
                        }
                        val liveLyricPreview = remember(uiState.lyricsDoc, scrubberPosState.value.positionMs, mode) {
                            val doc = uiState.lyricsDoc
                            if (mode == PanelMode.Lyrics || doc == null || !doc.isSynced || doc.lines.isEmpty()) {
                                null
                            } else {
                                val pos = scrubberPosState.value.positionMs + doc.offsetMs
                                doc.lines.lastOrNull { !it.isInterlude && it.text.isNotBlank() && it.startMs <= pos }?.text
                            }
                        }
                        if (!liveLyricPreview.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        lyricsTouchTick++
                                        mode = PanelMode.Lyrics
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = liveLyricPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "Lyrics",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.55f),
                                    )
                                }
                            }
                        }
                        Scrubber(
                            positionProvider = { scrubberPosState.value.positionMs },
                            durationMs = scrubberDurationMs,
                            onSeek = {
                                lyricsTouchTick++
                                onSeek(it)
                            },
                            badge = buildString {
                                append(resolvedCodecBadge)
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
                        Spacer(Modifier.height(if (isCompactSidePane) 14.dp else 56.dp))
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
                        Spacer(Modifier.height(if (isCompactSidePane) 14.dp else 58.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val hasAnyLyrics = uiState.lyricsDoc != null || current.lyrics.isNotEmpty() || current.syncedLyrics.isNotEmpty()
                            val lyricsActive = mode == PanelMode.Lyrics
                            val queueActive = showQueueSheet

                            ToggleIcon(
                                icon = Icons.Rounded.Info,
                                description = "Track info",
                                active = showTrackInfoSheet,
                                accentColor = albumAccent,
                            ) {
                                showTrackInfoSheet = true
                            }
                            ToggleIcon(
                                icon = Icons.Rounded.MoreHoriz,
                                description = "More options",
                                active = showMoreMenu,
                                accentColor = albumAccent,
                            ) {
                                showMoreMenu = true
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
                        Spacer(Modifier.height(if (isCompactSidePane) 8.dp else 26.dp))
                    }
                }
            }
            }

            val sheetBaseBg = Color(0xFF141418)
            val sheetTopGlow = lerp(
                if (palette.top.luminance() > 0.45f) lerp(palette.top, Color(0xFF1C1C22), 0.48f) else palette.top,
                albumAccent,
                0.30f,
            )
            val sheetTopContainer = lerp(sheetBaseBg, sheetTopGlow, 0.44f)
            val sheetGradientBrush = Brush.verticalGradient(
                0.0f to sheetTopContainer,
                0.30f to lerp(sheetBaseBg, sheetTopGlow, 0.22f),
                0.68f to lerp(sheetBaseBg, palette.bottom, 0.14f),
                1.0f to sheetBaseBg,
            )

            if (showDownloadQualitySheet) {
            ModalBottomSheet(
                onDismissRequest = { showDownloadQualitySheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = sheetTopContainer,
                contentWindowInsets = { WindowInsets(0) },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                    val sheetDialogView = LocalView.current
                    SideEffect {
                        (sheetDialogView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                            val controller = WindowCompat.getInsetsController(dialogWindow, sheetDialogView)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sheetGradientBrush)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Download quality",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    MoreSheetRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Lossless (FLAC)",
                        subtitle = "Tidal / Qobuz Hi-Res FLAC · falls back to 320 kbps",
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                        onClick = {
                            showDownloadQualitySheet = false
                            com.cadence.music.playback.CadencePlaybackBridge.onDownloadTrackWithQuality?.invoke(current, "LOSSLESS")
                        },
                    )
                    MoreSheetRow(
                        icon = Icons.Rounded.Download,
                        title = "High (320 kbps)",
                        subtitle = "Best lossy audio · balanced file size",
                        shape = RoundedCornerShape(6.dp),
                        onClick = {
                            showDownloadQualitySheet = false
                            com.cadence.music.playback.CadencePlaybackBridge.onDownloadTrackWithQuality?.invoke(current, "HIGH")
                        },
                    )
                    MoreSheetRow(
                        icon = Icons.Rounded.DownloadDone,
                        title = "Standard (~128 kbps)",
                        subtitle = "Smallest storage footprint · fast download",
                        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                        onClick = {
                            showDownloadQualitySheet = false
                            com.cadence.music.playback.CadencePlaybackBridge.onDownloadTrackWithQuality?.invoke(current, "STANDARD")
                        },
                    )
                }
            }
        }
        if (showMoreMenu) {
                val moreContext = LocalContext.current
                val isDownloadedRoot = current.ytVideoId != null && current.ytVideoId in uiState.downloadedVideoIds
                val moreSuffix = if (uiState.sleepTimerMode != "Off") " (${uiState.sleepTimerMode})" else ""
                val moreOutputLabel = uiState.usbAudio.connectedDeviceName
                    ?: uiState.nectarLink.activePeer?.displayName
                    ?: "Phone / Bluetooth Output"
                ModalBottomSheet(
                    onDismissRequest = { showMoreMenu = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = sheetTopContainer,
                    contentWindowInsets = { WindowInsets(0) },
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    val sheetDialogView = LocalView.current
                    SideEffect {
                        (sheetDialogView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                            val controller = WindowCompat.getInsetsController(dialogWindow, sheetDialogView)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(sheetGradientBrush)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = current.artUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${current.artist} · $resolvedCodecBadge",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MoreQuickTile(
                                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                label = if (isFavorite) "Liked" else "Like",
                                tint = if (isFavorite) albumAccent else Color.White,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showMoreMenu = false
                                    onToggleFavorite(current.id)
                                },
                            )
                            MoreQuickTile(
                                icon = Icons.Rounded.Radio,
                                label = "Radio",
                                tint = Color.White,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showMoreMenu = false
                                    onStartSongRadio(current)
                                },
                            )
                            MoreQuickTile(
                                icon = Icons.Rounded.GraphicEq,
                                label = "Audio",
                                tint = Color.White,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showMoreMenu = false
                                    showSignalPathSheet = true
                                },
                            )
                            MoreQuickTile(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                tint = Color.White,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showMoreMenu = false
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${current.title} — ${current.artist}")
                                    }
                                    moreContext.startActivity(Intent.createChooser(sendIntent, "Share track"))
                                },
                            )
                        }

                        run {
                            LaunchedEffect(moreContext) { NowPlayingLayoutPrefs.ensureLoaded(moreContext) }
                            val activeLayout by NowPlayingLayoutPrefs.layout.collectAsStateWithLifecycle()
                            val onAccentPill = if (albumAccent.luminance() > 0.36f) Color(0xFF141418) else Color.White
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Player style",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.74f),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        NowPlayingLayoutPrefs.LAYOUT_DEFAULT to "Default",
                                        NowPlayingLayoutPrefs.LAYOUT_POSTER to "Poster",
                                        NowPlayingLayoutPrefs.LAYOUT_VINYL to "Vinyl",
                                    ).forEach { (key, label) ->
                                        val selected = activeLayout == key
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (selected) albumAccent else Color.White.copy(alpha = 0.10f))
                                                .clickable {
                                                    NowPlayingLayoutPrefs.setLayout(moreContext, key)
                                                    if (mode != PanelMode.Artwork) mode = PanelMode.Artwork
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (selected) onAccentPill else Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MoreSheetRow(
                                icon = Icons.Rounded.SmartDisplay,
                                title = if (mode == PanelMode.Video) "Back to artwork" else "Watch music video",
                                subtitle = if (mode == PanelMode.Video) "Return to album cover" else "Synced with current track",
                                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                                onClick = {
                                    showMoreMenu = false
                                    mode = if (mode == PanelMode.Video) PanelMode.Artwork else PanelMode.Video
                                },
                            )
                            MoreSheetRow(
                                icon = Icons.Rounded.Usb,
                                title = "Audio output & NectarLink",
                                subtitle = moreOutputLabel,
                                shape = RoundedCornerShape(6.dp),
                                onClick = {
                                    showMoreMenu = false
                                    showNectarLinkSheet = true
                                },
                            )
                            MoreSheetRow(
                                icon = Icons.Rounded.Bedtime,
                                title = "Sleep timer & speed$moreSuffix",
                                subtitle = "Playback speed ${"%.1fx".format(uiState.playbackSpeed)}",
                                shape = if (current.ytVideoId != null) RoundedCornerShape(6.dp) else RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                                onClick = {
                                    showMoreMenu = false
                                    showSleepSpeedDialog = true
                                },
                            )
                            if (current.ytVideoId != null) {
                                MoreSheetRow(
                                    icon = if (isDownloadedRoot) Icons.Rounded.CheckCircle else Icons.Rounded.DownloadForOffline,
                                    title = if (isDownloadedRoot) "Downloaded" else "Download track",
                                    subtitle = if (isDownloadedRoot) "Saved for offline playback" else "Save locally with artwork & lyrics",
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                                    onClick = {
                                        showMoreMenu = false
                                        if (isDownloadedRoot) confirmDeleteDownload = true else showDownloadQualitySheet = true
                                    },
                                )
                            }
                        }
                    }
                }
        }
        val showAudioOutputSheet = showSignalPathSheet || showNectarLinkSheet
        var audioOutputTab by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(showSignalPathSheet, showNectarLinkSheet) {
            when {
                showSignalPathSheet && !showNectarLinkSheet -> audioOutputTab = 1
                showNectarLinkSheet && !showSignalPathSheet -> audioOutputTab = 0
            }
        }
        if (showAudioOutputSheet) {
            val dspState = CadenceDspStore.current()
            val sourceCodec = when {
                liveStats.sourceLabel != "Idle" -> liveStats.sourceLabel
                liveStats.bitrateKbps > 0 -> "${liveStats.codec} ${liveStats.bitrateKbps} kbps"
                current.isLossless -> current.codecLabel.ifBlank { "FLAC / Lossless" }
                current.ytVideoId != null -> current.codecLabel.ifBlank { "YouTube Audio" }
                else -> current.codecLabel.ifBlank { "AAC 256 kbps" }
            }
            val srStr = if (liveStats.sampleRateHz > 0) "${"%.1f".format(liveStats.sampleRateHz / 1000.0)} kHz" else "—"
            val bdStr = if (liveStats.bitDepth > 0) "${liveStats.bitDepth}-bit" else "—"
            val brStr = if (liveStats.bitrateKbps > 0) "${liveStats.bitrateKbps} kbps" else "—"
            val chStr = when (liveStats.channels) {
                1 -> "Mono"
                2 -> "Stereo"
                else -> if (liveStats.channels > 2) "${liveStats.channels}ch" else "—"
            }
            val outputMedium by OutputMediumAnalyzer.snapshot.collectAsStateWithLifecycle()
            val availableSources by CadencePlaybackBridge.availableSources.collectAsStateWithLifecycle()
            val isCheckingSources by CadencePlaybackBridge.isCheckingSources.collectAsStateWithLifecycle()
            LaunchedEffect(current.id, current.ytVideoId, showAudioOutputSheet) {
                if (showAudioOutputSheet) {
                    CadencePlaybackBridge.onRefreshAvailableSources?.invoke()
                }
            }
            val outputRoute = when {
                uiState.usbAudio.isBitPerfectActive -> "${outputMedium.deviceName} · USB Bit-Perfect"
                uiState.nectarLink.activePeer != null -> "NectarLink · ${uiState.nectarLink.activePeer.displayName}"
                else -> "${outputMedium.summaryLabel} (${outputMedium.optimizationHint})"
            }
            val hwRateStr = "${"%.1f".format(outputMedium.sampleRateHz / 1000.0)} kHz"
            val hwBadge = when {
                uiState.usbAudio.isBitPerfectActive -> "Bit-Perfect USB · $hwRateStr"
                uiState.usbAudio.connectedDeviceName != null -> "USB DAC · $hwRateStr"
                uiState.nectarLink.activePeer != null -> "NectarLink LAN"
                outputMedium.kind == OutputMediumKind.BT_HI_RES -> "Hi-Res Bluetooth · ${outputMedium.codecName} $hwRateStr"
                outputMedium.kind == OutputMediumKind.BT_APTX ||
                    outputMedium.kind == OutputMediumKind.BT_AAC ||
                    outputMedium.kind == OutputMediumKind.BT_SBC -> "Bluetooth · ${outputMedium.codecName} $hwRateStr"
                outputMedium.kind == OutputMediumKind.WIRED_ANALOG -> "Wired · $hwRateStr"
                else -> "Speaker · ${outputMedium.codecName} $hwRateStr"
            }
            @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = {
                    showSignalPathSheet = false
                    showNectarLinkSheet = false
                },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = sheetTopContainer,
                contentColor = Color.White,
                contentWindowInsets = { WindowInsets(0) },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            ) {
                    val sheetDialogView = LocalView.current
                    SideEffect {
                        (sheetDialogView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                            val controller = WindowCompat.getInsetsController(dialogWindow, sheetDialogView)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                val onAlbumAccent = if (albumAccent.luminance() > 0.36f) Color(0xFF141418) else Color.White
                val sheetMotion = LocalCadenceMotion.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sheetGradientBrush)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 6.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Audio output & quality",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    // Unified live hardware / Bluetooth codec & USB DAC readout banner
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = uiState.nectarLink.activePeer?.displayName
                                    ?: uiState.usbAudio.connectedDeviceName
                                    ?: outputMedium.deviceName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = CircleShape,
                                color = albumAccent.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = hwBadge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = listOfNotNull(sourceCodec.takeIf { it.isNotBlank() }, liveStats.bitDepth.takeIf { it > 0 }?.let { "${it}-bit" }, srStr.takeIf { it != "—" }, brStr.takeIf { it != "—" }).joinToString(" · "),
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // 2-pill M3E tab bar: Output & Devices | Signal Path & Quality
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Output & Devices", "Signal Path & Quality").forEachIndexed { tabIdx, tabLabel ->
                            val selected = audioOutputTab == tabIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) albumAccent else Color.White.copy(alpha = 0.10f))
                                    .clickable { audioOutputTab = tabIdx }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tabLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) onAlbumAccent else Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = audioOutputTab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            ((slideInHorizontally(sheetMotion.fastSpatial()) { (it / 10) * dir } + fadeIn(sheetMotion.fastEffects()))
                                .togetherWith(slideOutHorizontally(sheetMotion.fastSpatial()) { -(it / 10) * dir } + fadeOut(sheetMotion.fastEffects())))
                                .using(
                                    SizeTransform(clip = false) { _, _ ->
                                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)
                                    },
                                )
                        },
                        label = "audioOutputTabMorph",
                    ) { activeTab ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (activeTab == 0) {
                        NectarLinkInlinePanel(
                            state = uiState.nectarLink,
                            onSelectPeer = {
                                onNectarSelectPeer(it)
                                showSignalPathSheet = false
                                showNectarLinkSheet = false
                            },
                            onReturnToPhone = {
                                onNectarReturnToPhone()
                                showSignalPathSheet = false
                                showNectarLinkSheet = false
                            },
                            onRescan = onNectarRescan,
                            onManualConnect = onNectarManualConnect,
                            accentColor = albumAccent,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Source · $sourceCodec", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text("Codec · ${liveStats.codec} (${liveStats.mimeType})", fontSize = 13.sp, color = Color.White.copy(alpha = 0.86f))
                            Text("Format · " + listOfNotNull(liveStats.bitDepth.takeIf { it > 0 }?.let { "${it}-bit" }, srStr.takeIf { it != "—" }, brStr.takeIf { it != "—" }, chStr.takeIf { it != "—" }).joinToString(" · ").ifBlank { "—" }, fontSize = 13.sp, color = Color.White.copy(alpha = 0.86f))
                            Text("Network · ${liveStats.networkLabel} (ceiling: ${liveStats.qualityCeiling})", fontSize = 13.sp, color = Color.White.copy(alpha = 0.82f))
                            Text(
                                "Playback · ${"%.2fx".format(uiState.playbackSpeed)} · Skip silence: ${if (uiState.preferences.skipSilence) "On" else "Off"}",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Text(
                                "Loudness · ${liveStats.normalizationLabel}",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Text(
                                "DSP · ${if (dspState.enabled) "Active (Bass ${"%.1f".format(dspState.bassDb)} dB · Treble ${"%.1f".format(dspState.trebleDb)} dB)" else "Off"}",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Text("Output · $outputRoute", fontSize = 13.sp, color = Color.White.copy(alpha = 0.82f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Available sources", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                            if (isCheckingSources) {
                                Text("Checking…", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f))
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableSources.chunked(2).forEach { rowSources ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowSources.forEach { srcOpt ->
                                        val pillBg = when {
                                            srcOpt.isCurrent -> albumAccent
                                            srcOpt.available -> Color.White.copy(alpha = 0.11f)
                                            else -> Color.White.copy(alpha = 0.04f)
                                        }
                                        val pillText = when {
                                            srcOpt.isCurrent -> onAlbumAccent
                                            srcOpt.available -> Color.White
                                            else -> Color.White.copy(alpha = 0.38f)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(pillBg)
                                                .then(
                                                    if (srcOpt.available && !srcOpt.isCurrent) {
                                                        Modifier.clickable {
                                                            CadencePlaybackBridge.onSwitchCurrentTrackSource?.invoke(srcOpt.id)
                                                        }
                                                    } else Modifier
                                                )
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                        ) {
                                            Text(
                                                text = if (srcOpt.isCurrent) "${srcOpt.label} · Active" else srcOpt.label,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pillText,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = srcOpt.detail,
                                                fontSize = 11.sp,
                                                color = pillText.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (rowSources.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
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
                                            showNectarLinkSheet = false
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
                    }
                    }
                    }
                }
            }
        }

            if (showTrackInfoSheet) {
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showTrackInfoSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = sheetTopContainer,
                    contentColor = Color.White,
                    contentWindowInsets = { WindowInsets(0) },
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    val sheetDialogView = LocalView.current
                    SideEffect {
                        (sheetDialogView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                            val controller = WindowCompat.getInsetsController(dialogWindow, sheetDialogView)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                    val infoDurSec = (current.durationMs / 1000L).coerceAtLeast(0L)
                    val infoDurStr = "%d:%02d".format(infoDurSec / 60L, infoDurSec % 60L)
                    val infoFormat = listOfNotNull(
                        liveStats.codec.takeIf { it.isNotBlank() && it != "—" },
                        liveStats.bitDepth.takeIf { it > 0 }?.let { "${it}-bit" },
                        liveStats.sampleRateHz.takeIf { it > 0 }?.let { "${"%.1f".format(it / 1000.0)} kHz" },
                        liveStats.bitrateKbps.takeIf { it > 0 }?.let { "${it} kbps" },
                    ).joinToString(" · ").ifBlank { current.codecLabel.ifBlank { "Stream" } }
                    val infoSource = liveStats.sourceLabel.takeIf { it.isNotBlank() && it != "Idle" }
                        ?: if (current.ytVideoId != null && current.ytVideoId in uiState.downloadedVideoIds) "Offline download" else "Streaming"
                    val infoArt: Any = current.artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(current.paletteKey)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(sheetGradientBrush)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 22.dp, vertical = 6.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AsyncImage(
                                model = infoArt,
                                contentDescription = current.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = current.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.74f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "Album" to current.album.ifBlank { "Single" },
                                "Artist" to current.artist,
                                "Duration" to infoDurStr,
                                "Source" to infoSource,
                                "Format" to infoFormat,
                                "Offline" to if (current.ytVideoId != null && current.ytVideoId in uiState.downloadedVideoIds) "Saved on device" else "Streaming",
                            ).forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = k,
                                        fontSize = 13.sp,
                                        color = Color.White.copy(alpha = 0.58f),
                                        modifier = Modifier.width(84.dp),
                                    )
                                    Text(
                                        text = v,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MoreSheetRow(
                                icon = Icons.Rounded.Person,
                                title = "Go to artist",
                                subtitle = current.artist,
                                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                                onClick = {
                                    showTrackInfoSheet = false
                                    onGoToArtist(current)
                                },
                            )
                            MoreSheetRow(
                                icon = Icons.Rounded.Album,
                                title = "Go to album",
                                subtitle = current.album.ifBlank { "Open album" },
                                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                                onClick = {
                                    showTrackInfoSheet = false
                                    onGoToAlbum(current)
                                },
                            )
                        }
                    }
                }
            }

            if (showQueueSheet) {
                @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
                ModalBottomSheet(
                    onDismissRequest = { showQueueSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = sheetTopContainer,
                    contentColor = Color.White,
                    contentWindowInsets = { WindowInsets(0) },
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ) {
                    val sheetDialogView = LocalView.current
                    SideEffect {
                        (sheetDialogView.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                            val controller = WindowCompat.getInsetsController(dialogWindow, sheetDialogView)
                            controller.isAppearanceLightStatusBars = false
                            controller.isAppearanceLightNavigationBars = false
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(sheetGradientBrush)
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
                            Text("Playback Speed · ${"%.2fx".format(uiState.playbackSpeed)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            listOf(listOf(0.5f, 0.75f, 1.0f), listOf(1.25f, 1.5f, 2.0f)).forEach { rowSpeeds ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowSpeeds.forEach { spd ->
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
                            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (uiState.preferences.skipSilence) topColor.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.08f))
                                    .clickable {
                                        com.cadence.music.playback.CadencePlaybackBridge.onSetSkipSilence?.invoke(!uiState.preferences.skipSilence)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Skip silence", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Text(
                                    if (uiState.preferences.skipSilence) "On" else "Off",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.preferences.skipSilence) Color(0xFFD0BCFF) else Color.White.copy(alpha = 0.65f),
                                )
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

            if (confirmDeleteDownload) {
                AlertDialog(
                    onDismissRequest = { confirmDeleteDownload = false },
                    containerColor = Color(0xFF1C1C1E),
                    titleContentColor = Color.White,
                    textContentColor = Color.White.copy(alpha = 0.82f),
                    title = { Text("Remove offline download?", fontWeight = FontWeight.Bold) },
                    text = { Text("Delete the saved offline copy of “${current.title}”?") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                confirmDeleteDownload = false
                                onDownloadTrack(current)
                            },
                        ) {
                            Text("Remove", color = Color(0xFFFF6961), fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDeleteDownload = false }) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.75f))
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

@Composable
private fun LyricsSourcePillRow(
    doc: LyricsDocument,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onNudgeOffset: (Long) -> Unit,
    onExport: () -> Unit,
    onReset: () -> Unit,
) {
    val offsetSec = doc.offsetMs / 1000f
    val offsetTag = if (doc.offsetMs == 0L) "" else " · %+.1fs".format(offsetSec)
    val wordTag = if (doc.isWordSynced) " · Word" else ""

    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    "${doc.source}$wordTag$offsetTag",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            Text(
                "Hold line to edit",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Dim,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val nudges = listOf(-500L to "-0.5s", -100L to "-0.1s", 100L to "+0.1s", 500L to "+0.5s")
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    nudges.forEachIndexed { idx, (d, lbl) ->
                        val shape = RoundedCornerShape(
                            topStart = if (idx == 0) 20.dp else 6.dp,
                            bottomStart = if (idx == 0) 20.dp else 6.dp,
                            topEnd = if (idx == nudges.lastIndex) 20.dp else 6.dp,
                            bottomEnd = if (idx == nudges.lastIndex) 20.dp else 6.dp,
                        )
                        Box(
                            Modifier
                                .tactilePress(0.94f)
                                .clip(shape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { onNudgeOffset(d) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(onClick = onExport)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(".LRC", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
                if (doc.source.contains("Edited")) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFF453A).copy(alpha = 0.3f))
                            .clickable(onClick = onReset)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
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
    val backdrop = remember(data, effectiveBackdropBlur) {
        ImageRequest.Builder(context)
            .data(data)
            .size(544)
            .transformations(
                TrimBlackBarsTransformation(),
                ProgressiveArtTransformation(CoverAspect, blurFraction = effectiveBackdropBlur),
            )
            .build()
    }

    var lastBgPainter by remember { mutableStateOf<Painter?>(null) }
    var lastFgPainter by remember { mutableStateOf<Painter?>(null) }

    val isMotionHero = !motionPosterUrl.isNullOrBlank()
    val motionPreviewUrl = remember(motionPosterUrl) {
        AppleMusicMatcher.cachedMotionPreviewUrl(motionPosterUrl)
    }
    val motionBgColor = remember(motionPosterUrl) {
        AppleMusicMatcher.cachedMotionBgColorHex(motionPosterUrl)?.let { hex ->
            runCatching { Color(android.graphics.Color.parseColor("#$hex")) }.getOrNull()
        }
    }
    val effectiveBottomColor = if (isMotionHero && motionBgColor != null) motionBgColor else palette.bottom

    Box(Modifier.fillMaxSize().background(effectiveBottomColor)) {
        if (!isMotionHero || motionBgColor == null) {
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
        }
        AgslFluidNowPlayingBackdrop(
            topColor = if (isMotionHero) effectiveBottomColor else palette.top,
            bottomColor = effectiveBottomColor,
            accentColor = if (isMotionHero) effectiveBottomColor else palette.tint,
            isPlaying = isPlaying,
            animateMotion = breathingBackdropEnabled && !isMotionHero,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (isMotionHero) 0.48f else if (breathingBackdropEnabled) 0.76f else 0.48f },
        )

        if (!motionPosterUrl.isNullOrBlank()) {
            val fgData: Any = motionPreviewUrl ?: data
            val fgRequest = remember(fgData) {
                ImageRequest.Builder(context)
                    .data(fgData)
                    .size(1080)
                    .transformations(TrimBlackBarsTransformation())
                    .crossfade(true)
                    .build()
            }
            Box(
                artModifier
                    .fillMaxWidth()
                    .aspectRatio(CoverAspect)
                    .graphicsLayer {
                        alpha = sharpAlpha
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black,
                                0.56f to Color.Black,
                                0.74f to Color.Black.copy(alpha = 0.48f),
                                0.88f to Color.Black.copy(alpha = 0.08f),
                                0.96f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                AsyncImage(
                    model = fgRequest,
                    contentDescription = null,
                    placeholder = lastFgPainter,
                    error = lastFgPainter,
                    onSuccess = { lastFgPainter = it.painter },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Soft top scrim so status bar icons remain legible over tall motion artwork
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                            ),
                        ),
                )
                if (sharp) {
                    MotionPosterLayer(
                        url = motionPosterUrl,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val bottomLum = effectiveBottomColor.luminance()
        val bright = maxOf(bottomLum, palette.bottom.luminance(), palette.top.luminance()).coerceIn(0f, 1f)
        val dim = 0.14f + 0.34f * bright
        val safeBottomTint = if (bottomLum > 0.32f) {
            lerp(effectiveBottomColor, Color(0xFF141416), ((bottomLum - 0.32f) * 0.85f).coerceIn(0f, 0.58f))
        } else {
            effectiveBottomColor
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.16f),
                        0.22f to Color.Black.copy(alpha = 0.03f),
                        0.48f to Color.Black.copy(alpha = dim * 0.38f),
                        0.64f to Color.Black.copy(alpha = dim * 0.86f),
                        1f to Color.Black.copy(alpha = dim),
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        0.76f to safeBottomTint.copy(alpha = 0.28f),
                        1f to safeBottomTint.copy(alpha = 0.46f),
                    ),
                ),
        )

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
                    rotationZ = rot1State.value
                }
                PearBlurredImage(artUri, paletteKey, Modifier.fillMaxSize()) {
                    scaleX = 2.95f
                    scaleY = 2.95f
                    alpha = 0.65f
                    rotationZ = rot2State.value
                    translationX = driftXState.value
                    translationY = driftYState.value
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
    dlProgress: Float?,
    isDownloaded: Boolean,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    onArtistClick: () -> Unit = {},
    onMore: () -> Unit,
    moreMenuContent: @Composable () -> Unit = {},
) {
    LaunchedEffect(track.id) {
        delay(340)
        ManualSkipTracker.direction.intValue = 0
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = track,
            contentKey = { it.id },
            transitionSpec = {
                val dir = ManualSkipTracker.direction.intValue
                if (dir != 0) {
                    (slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = 360f)) { (it / 3) * dir } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(150)) { -(it / 3) * dir } + fadeOut(tween(130)))
                } else {
                    fadeIn(tween(240)).togetherWith(fadeOut(tween(180)))
                }
            },
            modifier = Modifier.weight(1f),
            label = "songInfoTransition",
        ) { targetTrack ->
            Column(Modifier.fillMaxWidth()) {
                Text(
                    targetTrack.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.45).sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .marqueeHorizontalFade()
                        .basicMarquee(initialDelayMillis = 2500),
                )
                Text(
                    targetTrack.artist,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        letterSpacing = (-0.45).sp,
                    ),
                    color = LocalTint.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onArtistClick),
                )
            }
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
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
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
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    tint = if (isFavorite) favOnPrimary else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.width(2.dp))
        Box(modifier = Modifier.testTag("lyrics_tab_button")) {
            CircleButton(
                icon = Icons.Rounded.FormatQuote,
                description = "Lyrics",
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
            .padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                surfaceContainer = Color(0xFF1A1D26),
                onSurfaceVariant = Color.White,
            ),
        ) {
            ArtworkThumb(
                artUri = track.artUri,
                paletteKey = track.paletteKey,
                contentDescription = track.title,
                shape = RoundedCornerShape(8.dp),
                modifier = artModifier.size(48.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .marqueeHorizontalFade()
                    .basicMarquee(initialDelayMillis = 2500),
            )
            Text(
                track.artist,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    letterSpacing = (-0.2).sp,
                ),
                color = Dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .marqueeHorizontalFade()
                    .basicMarquee(initialDelayMillis = 2500),
            )
        }
        Spacer(Modifier.width(6.dp))
        extra()
        CircleButton(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            description = "Favorite",
            modifier = Modifier.size(40.dp),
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
                .size(34.dp)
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
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "elasticScale",
    )
    val elasticShiftX by animateFloatAsState(
        targetValue = overshoot * 140f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "elasticShift",
    )
    val tint = LocalTint.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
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
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                    setProgress { targetValue ->
                        val clamped = targetValue.coerceIn(0f, 1f)
                        change(clamped)
                        finish(clamped)
                        true
                    }
                }
                .pointerInput(isRtl) {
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
                        val rawStart = down.position.x / w
                        dragValue = (if (isRtl) 1f - rawStart else rawStart).coerceIn(0f, 1f)
                        lastHapticBucket = (dragValue * 20f).toInt()
                        change(dragValue)

                        var cancelled = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pt = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: run { cancelled = true; break }
                            if (pt.isConsumed && !pt.pressed) {
                                cancelled = true
                                break
                            }
                            if (!pt.pressed) {
                                pt.consume()
                                break
                            }
                            val rawDx = pt.position.x - pt.previousPosition.x
                            val dx = if (isRtl) -rawDx else rawDx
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
                    .background(Color.White.copy(alpha = 0.24f)),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(shown.coerceIn(0f, 1f))
                        .background(if (dragging) Color.White else Color.White.copy(alpha = 0.76f)),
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
                ManualSkipTracker.direction.intValue = -1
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
                ManualSkipTracker.direction.intValue = 1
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
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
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
    // Play/Pause morphing pinch spring
    val playMorphScale = remember { Animatable(1f) }
    LaunchedEffect(isPlaying, isPrimary) {
        if (isPrimary) {
            playMorphScale.snapTo(0.76f)
            playMorphScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }
    // Capped-cycle directional Skip bounce
    var skipPulse by remember { mutableIntStateOf(0) }
    val skipOffsetX = remember { Animatable(0f) }
    LaunchedEffect(skipPulse) {
        if (skipPulse > 0 && !isPrimary) {
            val dir = if (description.equals("Next", ignoreCase = true)) 1f else -1f
            skipOffsetX.snapTo(0f)
            skipOffsetX.animateTo(dir * 7.5f, tween(durationMillis = 85))
            skipOffsetX.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
            )
        }
    }
    val triggerClick: () -> Unit = {
        if (!isPrimary) skipPulse = (skipPulse % 64) + 1
        onClick()
    }
    Box(
        modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                onClick(label = description) {
                    triggerClick()
                    true
                }
            }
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
                    onTap = { triggerClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            description,
            tint = Color.White,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val s = if (isPrimary) playMorphScale.value else 1f
                    scaleX = s
                    scaleY = s
                    translationX = if (!isPrimary) skipOffsetX.value.dp.toPx() else 0f
                },
        )
    }
}

@Composable
private fun VolumeRow() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val max = remember { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }
    var volume by remember {
        mutableFloatStateOf(
            (audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (max / 2)) / max.toFloat(),
        )
    }

    LaunchedEffect(audio) {
        while (true) {
            if (audio != null) {
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
            }
            delay(500)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Dim, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        PillSlider(
            value = volume,
            onValueChange = {
                volume = it
                audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (it * max).roundToInt(), 0)
            },
            onValueChangeFinished = {},
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Dim, modifier = Modifier.size(24.dp))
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
        val shimmerTransition = rememberInfiniteTransition(label = "lyricsSkeleton")
        val shimmerShift by shimmerTransition.animateFloat(
            initialValue = -280f,
            targetValue = 920f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
            ),
            label = "lyricsSkeletonShift",
        )
        val shimmerBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
            ),
            start = Offset(shimmerShift, 0f),
            end = Offset(shimmerShift + 280f, 80f),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            listOf(0.84f, 0.62f, 0.90f, 0.54f, 0.78f, 0.46f).forEach { frac ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(26.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(shimmerBrush),
                )
            }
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
    // Continuous 60-120fps monotonic drift-corrected clock (eliminates 1-second MusicKit stutter/freezes)
    val smoothPosMs = remember(resolvedLines) { mutableLongStateOf(playbackPosState.value.positionMs) }
    LaunchedEffect(isPlaying, resolvedLines) {
        var anchorPos = playbackPosState.value.positionMs
        var anchorUptime = android.os.SystemClock.uptimeMillis()
        var lastRawPos = anchorPos
        smoothPosMs.longValue = anchorPos
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            withFrameMillis {
                val now = android.os.SystemClock.uptimeMillis()
                val rawPos = playbackPosState.value.positionMs
                val elapsed = (now - anchorUptime).coerceAtLeast(0L)
                val est = anchorPos + elapsed
                if (rawPos != lastRawPos) {
                    lastRawPos = rawPos
                    val drift = rawPos - est
                    anchorPos = if (kotlin.math.abs(drift) > 350L) {
                        rawPos
                    } else {
                        est + (drift * 0.50f).toLong()
                    }
                    anchorUptime = now
                }
                val nextPos = (anchorPos + (now - anchorUptime).coerceAtLeast(0L)).coerceAtLeast(0L)
                smoothPosMs.longValue = if (kotlin.math.abs(nextPos - smoothPosMs.longValue) > 450L) {
                    nextPos
                } else {
                    maxOf(smoothPosMs.longValue, nextPos)
                }
            }
        }
    }
    LaunchedEffect(playbackPosState.value.positionMs, isPlaying) {
        if (!isPlaying) {
            smoothPosMs.longValue = playbackPosState.value.positionMs
        }
    }

    val active by remember(resolvedLines, offsetMs) {
        derivedStateOf {
            val adj = (smoothPosMs.longValue - offsetMs).coerceAtLeast(0L)
            resolvedLines.indexOfLast { it.startMs <= adj + 180L }.coerceAtLeast(0)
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
            // Apple Music top-anchored reading slot (~16% below header) so the previous line fades cleanly
            listState.animateScrollToItem(active, scrollOffset = -(viewportHeight * 0.16f).toInt())
        }
    }

    LazyColumn(
        state = listState,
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
        itemsIndexed(resolvedLines, key = { i, l -> "$i-${l.startMs}" }, contentType = { _, _ -> "lyric_line" }) { i, line ->
            val isActive = i == active
            val distance = abs(i - active)
            val isManualScrolling = dragged || userPausedFollow
            val alphaState = animateFloatAsState(
                when {
                    isActive -> 1f
                    isManualScrolling -> 0.76f
                    i < active -> 0.28f
                    distance == 1 -> 0.40f
                    distance == 2 -> 0.30f
                    else -> 0.22f
                },
                spring(dampingRatio = 0.88f, stiffness = 260f),
                label = "la",
            )
            val lyricStyleMode = LocalLyricsStyle.current
            val accentTint = LocalTint.current
            val lyricDensity = LocalDensity.current
            val waveStiffness = (240f - distance.coerceAtMost(4) * 24f).coerceAtLeast(130f)
            // Never scale active line above 1.0f so wrapped full-width text never clips on the right edge
            val targetScale = when (lyricStyleMode) {
                "PLAIN_SWEEP" -> if (isActive) 1.0f else 0.97f
                "SHIMMER_SWEEP" -> if (isActive) 1.0f else 0.92f
                "WORD_LIFT" -> if (isActive) 1.0f else 0.88f
                else -> if (isActive) 1.0f else 0.91f
            }
            val targetLiftY = 0f
            val scaleDamping = if (lyricStyleMode == "WORD_LIFT") 0.68f else 0.78f
            val scaleStiffness = if (lyricStyleMode == "WORD_LIFT") 280f else waveStiffness
            val scaleState = animateFloatAsState(
                targetScale,
                spring(dampingRatio = scaleDamping, stiffness = scaleStiffness),
                label = "ls",
            )
            val liftYState = animateFloatAsState(
                targetLiftY,
                spring(dampingRatio = scaleDamping, stiffness = scaleStiffness),
                label = "ly",
            )
            val blurDpState = animateDpAsState(
                targetValue = when {
                    lyricStyleMode != "RISE_GLOW" || isActive || isManualScrolling -> 0.dp
                    distance == 1 -> 1.8.dp
                    distance == 2 -> 3.2.dp
                    else -> 4.8.dp
                },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 240f),
                label = "lblur",
            )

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
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val bPx = blurDpState.value.toPx()
                            renderEffect = if (bPx > 0.5f) {
                                BlurEffect(bPx, bPx, TileMode.Decal)
                            } else null
                        }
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
                val activeShadow = if (isActive) {
                    when (lyricStyleMode) {
                        "RISE_GLOW" -> Shadow(color = Color.White.copy(alpha = 0.52f), blurRadius = 22f)
                        "SHIMMER_SWEEP" -> Shadow(color = accentTint.copy(alpha = 0.65f), blurRadius = 20f)
                        else -> null
                    }
                } else null
                val baseLyricStyle = if (line.isBackgroundVocal) {
                    LyricStyle.copy(fontSize = 20.sp, lineHeight = 28.sp, shadow = activeShadow)
                } else {
                    LyricStyle.copy(shadow = activeShadow)
                }
                val dimWhite = Color.White.copy(alpha = 0.36f)

                if (isActive && line.words.isNotEmpty() && lyricStyleMode != "PLAIN_SWEEP") {
                    // Draw-Phase SweptLyricLine Engine: single-Text TextLayoutResult horizontal sweep
                    // mapped to exact character spans on one GPU Offscreen layer (zero FlowRow/recomposition overhead)
                    val wordSweepData = remember(line.words) {
                        val sb = StringBuilder()
                        val spans = ArrayList<Triple<Int, Int, com.cadence.music.lyrics.WordTiming>>(line.words.size)
                        for (w in line.words) {
                            val start = sb.length
                            sb.append(w.text)
                            val end = sb.length
                            if (end > start) {
                                spans.add(Triple(start, end, w))
                            }
                        }
                        sb.toString() to spans
                    }
                    val sweptText = wordSweepData.first
                    val wordSpans = wordSweepData.second
                    var sweptLayout by remember(sweptText) { mutableStateOf<TextLayoutResult?>(null) }
                    val maxLiftDp = when (lyricStyleMode) {
                        "WORD_LIFT" -> 3.6.dp
                        "SHIMMER_SWEEP" -> 2.4.dp
                        else -> 2.6.dp
                    }
                    val maxScaleBoost = when (lyricStyleMode) {
                        "WORD_LIFT" -> 0.022f
                        "SHIMMER_SWEEP" -> 0.014f
                        else -> 0.012f
                    }
                    val sweptFilledColor = if (lyricStyleMode == "WORD_LIFT") accentTint else Color.White
                    val sweptGradientColors = when (lyricStyleMode) {
                        "SHIMMER_SWEEP" -> listOf(
                            accentTint,
                            Color.White,
                            accentTint.copy(alpha = 0.85f),
                            dimWhite,
                        )
                        "WORD_LIFT" -> listOf(
                            accentTint,
                            Color.White,
                            dimWhite,
                        )
                        else -> listOf(Color.White, dimWhite)
                    }
                    Text(
                        text = sweptText,
                        style = baseLyricStyle,
                        color = if (line.isBackgroundVocal) Color.White.copy(alpha = 0.72f) else Color.White,
                        onTextLayout = { sweptLayout = it },
                        modifier = (if (line.isBackgroundVocal) {
                            Modifier.fillMaxWidth().padding(start = 16.dp)
                        } else {
                            Modifier.fillMaxWidth()
                        })
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                scaleX = 1.02f
                                scaleY = 1.02f
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .drawWithContent {
                                drawContent()
                                val layout = sweptLayout ?: return@drawWithContent
                                val adjPos = (smoothPosMs.longValue - offsetMs).coerceAtLeast(0L)
                                // Tint entire single-layout text to dimWhite first on the Offscreen layer
                                drawRect(dimWhite, blendMode = BlendMode.SrcIn)
                                val textLen = sweptText.length
                                if (textLen == 0) return@drawWithContent
                                for (lineIdx in 0 until layout.lineCount) {
                                    val lineStart = layout.getLineStart(lineIdx)
                                    val lineEnd = layout.getLineEnd(lineIdx, visibleEnd = true)
                                    if (lineEnd <= lineStart) continue
                                    val top = layout.getLineTop(lineIdx)
                                    val bottom = layout.getLineBottom(lineIdx)
                                    val hPx = (bottom - top).coerceAtLeast(1f)
                                    for (spanIdx in wordSpans.indices) {
                                        val (wStart, wEnd, w) = wordSpans[spanIdx]
                                        if (wEnd <= lineStart || wStart >= lineEnd) continue
                                        if (adjPos < w.startMs) continue
                                        val segStart = maxOf(wStart, lineStart).coerceIn(0, textLen)
                                        val segEnd = minOf(wEnd, lineEnd).coerceIn(0, textLen)
                                        if (segEnd <= segStart) continue
                                        val lineLeft = layout.getLineLeft(lineIdx)
                                        val lineRight = layout.getLineRight(lineIdx)
                                        val startBox = layout.getBoundingBox(segStart)
                                        val endBox = layout.getBoundingBox((segEnd - 1).coerceAtLeast(segStart))
                                        val left = minOf(startBox.left, endBox.left).coerceIn(lineLeft, lineRight)
                                        val right = maxOf(startBox.right, endBox.right).coerceIn(left, lineRight)
                                        val wPx = right - left
                                        if (wPx < 0.5f) continue
                                        val wDur = (w.endMs - w.startMs).coerceAtLeast(120L).toFloat()
                                        val rawWf = ((adjPos - w.startMs) / wDur).coerceIn(0f, 1f)
                                        val wf = rawWf * rawWf * (3f - 2f * rawWf)
                                        if (rawWf >= 1f) {
                                            drawRect(
                                                color = sweptFilledColor,
                                                topLeft = Offset(left, top),
                                                size = Size(wPx, hPx),
                                                blendMode = BlendMode.SrcIn,
                                            )
                                        } else {
                                            val f = (wPx * 0.55f).coerceIn(18.dp.toPx(), 48.dp.toPx())
                                            val edge = left - f * 0.5f + (wPx + f) * wf
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    0.00f to sweptFilledColor,
                                                    0.38f to sweptFilledColor.copy(alpha = 0.94f),
                                                    0.66f to sweptFilledColor.copy(alpha = 0.68f),
                                                    0.86f to dimWhite.copy(alpha = 0.46f),
                                                    1.00f to dimWhite,
                                                    startX = edge - f,
                                                    endX = edge + f,
                                                ),
                                                topLeft = Offset(left, top),
                                                size = Size(wPx, hPx),
                                                blendMode = BlendMode.SrcIn,
                                            )
                                            if (lyricStyleMode == "RISE_GLOW" || lyricStyleMode == "SHIMMER_SWEEP") {
                                                val glowR = (hPx * if (lyricStyleMode == "SHIMMER_SWEEP") 1.2f else 0.9f).coerceAtLeast(18f)
                                                drawRect(
                                                    brush = Brush.radialGradient(
                                                        colors = listOf(
                                                            Color.White.copy(alpha = if (lyricStyleMode == "SHIMMER_SWEEP") 0.34f else 0.22f),
                                                            Color.Transparent,
                                                        ),
                                                        center = Offset(edge.coerceIn(left, right), top + hPx * 0.5f),
                                                        radius = glowR,
                                                    ),
                                                    topLeft = Offset(left, top),
                                                    size = Size(wPx, hPx),
                                                    blendMode = BlendMode.SrcAtop,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                    )
                } else {
                    var layoutResult by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
                    val sweepModifier = if (isActive && line.text.isNotBlank() && lyricStyleMode != "PLAIN_SWEEP") {
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val adjPos = (smoothPosMs.longValue - offsetMs).coerceAtLeast(0L)
                                val layout = layoutResult
                                if (layout != null && layout.lineCount > 0) {
                                    val featherPx = when (lyricStyleMode) {
                                        "SHIMMER_SWEEP" -> 42.dp.toPx()
                                        "WORD_LIFT" -> 20.dp.toPx()
                                        else -> 32.dp.toPx()
                                    }
                                    val singMs = ((line.endMs - line.startMs) * 0.90f).coerceIn(600f, 9000f)
                                    val frac = ((adjPos - line.startMs) / singMs).coerceIn(0f, 1f)
                                    var totalW = 0f
                                    for (r in 0 until layout.lineCount) {
                                        totalW += (layout.getLineRight(r) - layout.getLineLeft(r)).coerceAtLeast(1f)
                                    }
                                    val sweptPx = -featherPx + (totalW + 2f * featherPx) * frac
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
                                                drawRect(if (lyricStyleMode == "WORD_LIFT") accentTint else Color.White, Offset(l, t), Size(rowW, rowH), blendMode = BlendMode.SrcIn)
                                            }
                                            localX <= -featherPx -> {
                                                drawRect(dimWhite, Offset(l, t), Size(rowW, rowH), blendMode = BlendMode.SrcIn)
                                            }
                                            else -> {
                                                val lineColors = when (lyricStyleMode) {
                                                    "SHIMMER_SWEEP" -> listOf(
                                                        accentTint,
                                                        Color.White,
                                                        accentTint.copy(alpha = 0.85f),
                                                        dimWhite,
                                                    )
                                                    "WORD_LIFT" -> listOf(accentTint, Color.White, dimWhite)
                                                    else -> listOf(Color.White, dimWhite)
                                                }
                                                drawRect(
                                                    brush = Brush.horizontalGradient(
                                                        colors = lineColors,
                                                        startX = l + localX - featherPx,
                                                        endX = l + localX + featherPx,
                                                    ),
                                                    topLeft = Offset(l, t),
                                                    size = Size(rowW, rowH),
                                                    blendMode = BlendMode.SrcIn,
                                                )
                                                if (lyricStyleMode == "RISE_GLOW" || lyricStyleMode == "SHIMMER_SWEEP") {
                                                    val glowR = (rowH * if (lyricStyleMode == "SHIMMER_SWEEP") 1.25f else 0.90f).coerceAtLeast(20f)
                                                    drawRect(
                                                        brush = Brush.radialGradient(
                                                            colors = listOf(
                                                                Color.White.copy(alpha = if (lyricStyleMode == "SHIMMER_SWEEP") 0.34f else 0.22f),
                                                                Color.Transparent,
                                                            ),
                                                            center = Offset(l + localX.coerceIn(0f, rowW), t + rowH * 0.5f),
                                                            radius = glowR,
                                                        ),
                                                        topLeft = Offset(l, t),
                                                        size = Size(rowW, rowH),
                                                        blendMode = BlendMode.SrcAtop,
                                                    )
                                                }
                                            }
                                        }
                                        cumW += rowW
                                    }
                                }
                            }
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Text(
                        text = line.text.ifBlank { "• • •" },
                        style = baseLyricStyle,
                        color = if (line.isBackgroundVocal) Color.White.copy(alpha = 0.72f) else Color.White,
                        onTextLayout = { layoutResult = it },
                        modifier = if (line.isBackgroundVocal) {
                            sweepModifier.padding(start = 16.dp)
                        } else {
                            sweepModifier
                        },
                    )
                }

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

private fun karaokeWithWords(line: SyncedLyricLine, pos: Long): AnnotatedString = buildAnnotatedString {
    for (w in line.words) {
        val dur = (w.endMs - w.startMs).coerceAtLeast(80L).toFloat()
        val f = ((pos - w.startMs) / dur).coerceIn(0f, 1f)
        val alpha = 0.42f + 0.58f * f
        pushStyle(SpanStyle(color = Color.White.copy(alpha = alpha)))
        append(w.text)
        pop()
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
        var selectMode by remember { mutableStateOf(false) }
        var selectedKeys by remember { mutableStateOf(setOf<Long>()) }
        val historyTracks = if (com.cadence.music.playback.CadencePlaybackBridge.showQueueHistory) {
            com.cadence.music.playback.CadencePlaybackBridge.queueHistorySnapshot
        } else {
            emptyList()
        }
        var showHistoryExpanded by remember { mutableStateOf(false) }
        if (historyTracks.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showHistoryExpanded = !showHistoryExpanded },
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Previously Played (${historyTracks.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                        Text(
                            text = if (showHistoryExpanded) "Hide" else "Show",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                    }
                    if (showHistoryExpanded) {
                        Spacer(Modifier.height(6.dp))
                        historyTracks.take(8).forEach { hist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onPlayTrack(hist) }
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = hist.artUri,
                                    contentDescription = hist.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color.White.copy(alpha = 0.1f)),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = hist.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = hist.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Dim,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
            }
            if (upNext.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectMode && selectedKeys.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFF453A).copy(alpha = 0.22f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    upNext.filter { it.id in selectedKeys }.forEach { onRemoveItem(it) }
                                    selectedKeys = emptySet()
                                    selectMode = false
                                },
                        ) {
                            Text(
                                text = "Remove (${selectedKeys.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFF6961),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (selectMode) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                selectMode = !selectMode
                                if (!selectMode) selectedKeys = emptySet()
                            },
                    ) {
                        Text(
                            text = if (selectMode) "Done" else "Select",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        val queueListState = rememberLazyListState()
        val queueScope = rememberCoroutineScope()
        val queueHaptic = LocalHapticFeedback.current
        val queueDensity = LocalDensity.current
        val rowHeightPx = with(queueDensity) { 62.dp.toPx() }
        var draggingKey by remember { mutableStateOf<String?>(null) }
        val dragOffsetY = remember { Animatable(0f) }
        val queueItemKeys = remember(upNext) {
            val counts = HashMap<String, Int>(upNext.size)
            upNext.map { t ->
                val base = "${t.id}-${t.ytVideoId.orEmpty()}"
                val seen = (counts[base] ?: 0) + 1
                counts[base] = seen
                "$base#$seen"
            }
        }
        val queueSheetGuard = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset = if (draggingKey != null || available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                    if (draggingKey != null || available.y > 0f) {
                        Velocity(0f, available.y)
                    } else {
                        Velocity.Zero
                    }
            }
        }
        LazyColumn(
            state = queueListState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .nestedScroll(queueSheetGuard)
                .fadingEdges(),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            itemsIndexed(upNext, key = { i, _ -> queueItemKeys[i] }, contentType = { _, _ -> "queue_track" }) { idx, track ->
                val itemKey = queueItemKeys[idx]
                val latestIdx by rememberUpdatedState(idx)
                val latestLastIdx by rememberUpdatedState(upNext.lastIndex)
                val isDragging = draggingKey == itemKey
                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.025f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "queue_drag_scale",
                )
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (!isDragging && value == SwipeToDismissBoxValue.EndToStart) {
                            queueHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRemoveItem(track)
                            true
                        } else false
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 2f else 0f)
                        .then(
                            if (!isDragging) {
                                Modifier.animateItem(
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY.value else 0f
                            scaleX = dragScale
                            scaleY = dragScale
                        },
                ) {
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        gesturesEnabled = draggingKey == null,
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
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDragging) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { onPlayTrack(track) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaterialTheme(
                                colorScheme = MaterialTheme.colorScheme.copy(
                                    surfaceContainer = Color(0xFF1A1D26),
                                    onSurfaceVariant = Color.White,
                                ),
                            ) {
                                ArtworkThumb(
                                    artUri = track.artUri,
                                    paletteKey = track.paletteKey,
                                    contentDescription = track.title,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier.size(46.dp),
                                )
                            }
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .pointerInput(itemKey) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingKey = itemKey
                                                queueScope.launch { dragOffsetY.snapTo(0f) }
                                                queueHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragEnd = {
                                                queueScope.launch {
                                                    dragOffsetY.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow,
                                                        ),
                                                    )
                                                    if (draggingKey == itemKey) draggingKey = null
                                                }
                                            },
                                            onDragCancel = {
                                                queueScope.launch {
                                                    dragOffsetY.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow,
                                                        ),
                                                    )
                                                    if (draggingKey == itemKey) draggingKey = null
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                var nextOffset = dragOffsetY.value + dragAmount.y
                                                var curIdx = latestIdx
                                                val curLast = latestLastIdx
                                                val swapThreshold = rowHeightPx * 0.5f
                                                if (nextOffset <= -swapThreshold && curIdx > 0) {
                                                    nextOffset += rowHeightPx
                                                    queueHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onMoveItem(curIdx, curIdx - 1)
                                                    if (curIdx - 1 <= queueListState.firstVisibleItemIndex) {
                                                        queueScope.launch {
                                                            queueListState.animateScrollToItem((curIdx - 1).coerceAtLeast(0))
                                                        }
                                                    }
                                                } else if (nextOffset >= swapThreshold && curIdx < curLast) {
                                                    nextOffset -= rowHeightPx
                                                    queueHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onMoveItem(curIdx, curIdx + 1)
                                                    val lastVis = queueListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: curLast
                                                    if (curIdx + 1 >= lastVis) {
                                                        queueScope.launch {
                                                            queueListState.animateScrollToItem((curIdx + 1 - 3).coerceAtLeast(0))
                                                        }
                                                    }
                                                }
                                                queueScope.launch { dragOffsetY.snapTo(nextOffset) }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag to reorder",
                                    tint = if (isDragging) Color.White else Dim,
                                    modifier = Modifier.size(20.dp),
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
                0.14f to Color.Black,
                0.80f to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

private fun Modifier.marqueeHorizontalFade(edgeWidth: Dp = 12.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edgePx = edgeWidth.toPx().coerceAtMost(size.width * 0.15f)
        if (edgePx > 1f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = edgePx,
                ),
                blendMode = BlendMode.DstIn,
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startX = size.width - edgePx,
                    endX = size.width,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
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
        val prevLightStatus = controller?.isAppearanceLightStatusBars ?: false
        val prevLightNav = controller?.isAppearanceLightNavigationBars ?: false
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = prevLightStatus
            controller?.isAppearanceLightNavigationBars = prevLightNav
        }
    }
}


@Composable
internal fun MotionPosterLayer(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var videoReady by remember(url) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(if (videoReady) 1f else 0f, tween(340), label = "motionAlpha")

    val exoPlayer = remember(url) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(1920, 1080))
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                setMediaItem(MediaItem.fromUri(url))
                addListener(object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        videoReady = true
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
                visibility = android.view.View.VISIBLE
                alpha = 0f
                player = exoPlayer
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) {
                view.player = exoPlayer
            }
            if (view.visibility != android.view.View.VISIBLE) {
                view.visibility = android.view.View.VISIBLE
            }
            view.alpha = videoAlpha
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
    )
}


@Composable
private fun MoreQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MoreSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Surface(
        shape = shape,
        color = Color.White.copy(alpha = 0.07f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

