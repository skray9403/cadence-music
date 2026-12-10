package com.cadence.music.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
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
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import coil3.request.transformations
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.SyncedLyricLine
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import android.os.Build
import android.view.RoundedCorner
import android.view.TextureView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.cadence.music.nectar.NectarLinkInlinePanel
import com.cadence.music.nectar.NectarPeer
import com.cadence.music.ui.components.ArtworkThumb
import com.cadence.music.ui.components.PearArtworkPalette
import com.cadence.music.ui.components.PearBlurredImage
import com.cadence.music.ui.components.ProgressiveArtTransformation
import com.cadence.music.ui.components.editorialCoverRes
import com.cadence.music.ui.components.rememberPearArtworkPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val LocalTint = compositionLocalOf { Color.White }

private val Dim: Color
    @Composable get() = LocalTint.current.copy(alpha = 0.62f)

private enum class PanelMode { Artwork, Lyrics, Queue, NectarLink }

private const val CoverAspect = 0.76f

@Composable
fun NowPlayingSheet(
    uiState: PlayerUiState,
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
    containerModifier: Modifier = Modifier,
    artModifier: Modifier = Modifier,
    shown: Boolean = true,
) {
    val current = uiState.currentTrack ?: return
    val isFavorite = current.id in uiState.favoriteIds
    val palette = rememberPearArtworkPalette(current.artUri, current.paletteKey)

    var mode by rememberSaveable { mutableStateOf(PanelMode.Artwork) }
    var lyricsFull by rememberSaveable { mutableStateOf(false) }
    var showLyricsTools by rememberSaveable { mutableStateOf(false) }
    var editingLineIndex by remember { mutableIntStateOf(-1) }

    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val dismissPx = with(LocalDensity.current) { 150.dp.toPx() }

    LaunchedEffect(shown) {
        if (shown && offsetY.value != 0f) {
            offsetY.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 380f))
        }
    }

    ForceLightSystemBars()
    BackHandler {
        if (mode != PanelMode.Artwork) mode = PanelMode.Artwork else onDismiss()
    }

    val topColor = palette.top
    val videoId = current.ytVideoId
    val dlProgress = videoId?.let { uiState.downloadProgress[it] }
    val isDownloaded = videoId != null && videoId in uiState.downloadedVideoIds

    val rootView = LocalView.current
    val density = LocalDensity.current
    val deviceCornerDp = remember(rootView, density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = rootView.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            if (r > 0) with(density) { r.toDp() } else 44.dp
        } else 36.dp
    }

    CompositionLocalProvider(LocalTint provides palette.tint) {
        Box(
            containerModifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY.value
                    val dragging = offsetY.value > 1f
                    shape = if (dragging) RoundedCornerShape(deviceCornerDp) else RoundedCornerShape(0.dp)
                    clip = dragging
                }
                .background(palette.bottom)
                .pointerInput(Unit) { detectTapGestures { } }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch { offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f)) }
                    },
                    onDragStopped = { velocity ->
                        if (offsetY.value > dismissPx || velocity > 1800f) onDismiss()
                        else offsetY.animateTo(0f, spring(dampingRatio = 0.85f))
                    },
                ),
        ) {
            FullBleedArtwork(
                artUri = current.artUri,
                motionPosterUrl = current.motionPosterUrl,
                paletteKey = current.paletteKey,
                palette = palette,
                sharp = mode == PanelMode.Artwork,
                blurStrength = uiState.preferences.nowPlayingBlurStrength,
                artModifier = if (mode == PanelMode.Artwork) artModifier else Modifier,
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 30.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 6.dp)
                        .size(width = 40.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(palette.tint.copy(alpha = 0.55f))
                        .clickable { onDismiss() },
                )

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    modifier = Modifier.weight(1f),
                    label = "pearPanel",
                ) { panel ->
                    val headerArt = if (mode != PanelMode.Artwork) artModifier else Modifier
                    when (panel) {
                        PanelMode.Artwork -> Column(Modifier.fillMaxSize()) {
                            Spacer(Modifier.weight(1f))
                            TitleRow(
                                track = current,
                                isFavorite = isFavorite,
                                dlProgress = dlProgress,
                                isDownloaded = isDownloaded,
                                onFavorite = { onToggleFavorite(current.id) },
                                onDownload = { onDownloadTrack(current) },
                                onMore = { mode = PanelMode.Queue },
                            )
                        }

                        PanelMode.Lyrics -> Column(Modifier.fillMaxSize()) {
                            CompactHeader(
                                track = current,
                                isFavorite = isFavorite,
                                onFavorite = { onToggleFavorite(current.id) },
                                artModifier = headerArt,
                            ) {
                                CircleButton(
                                    icon = Icons.Rounded.Translate,
                                    description = "Pronunciation",
                                    modifier = Modifier.graphicsLayer {
                                        alpha = if (uiState.showPronunciation) 1f else 0.55f
                                    },
                                    onClick = onTogglePronunciation,
                                )
                                Spacer(Modifier.width(10.dp))
                                CircleButton(
                                    icon = if (lyricsFull) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                    description = if (lyricsFull) "Exit Full Screen" else "Full Screen",
                                    onClick = { lyricsFull = !lyricsFull },
                                )
                                Spacer(Modifier.width(10.dp))
                            }

                            val doc = uiState.lyricsDoc
                            if (doc != null) {
                                LyricsSourcePillRow(
                                    doc = doc,
                                    expanded = showLyricsTools,
                                    onToggleExpand = { showLyricsTools = !showLyricsTools },
                                    onNudgeOffset = onNudgeLyricsOffset,
                                    onExport = onExportLyrics,
                                    onReset = onResetLyricsEdits,
                                )
                            }

                            LyricsPanel(
                                doc = doc,
                                isLoading = uiState.isLoadingLyrics,
                                fallbackLines = current.lyrics,
                                fallbackSynced = current.syncedLyrics,
                                showPronunciation = uiState.showPronunciation,
                                positionMs = uiState.positionMs,
                                durationMs = uiState.durationMs.coerceAtLeast(current.durationMs),
                                isPlaying = uiState.isPlaying,
                                onSeek = onSeek,
                                onLongPressLine = { idx -> editingLineIndex = idx },
                            )
                        }

                        PanelMode.Queue -> Column(Modifier.fillMaxSize()) {
                            CompactHeader(
                                track = current,
                                isFavorite = isFavorite,
                                onFavorite = { onToggleFavorite(current.id) },
                                artModifier = headerArt,
                            )
                            QueuePanel(
                                upNext = uiState.upNextTracks,
                                shuffle = uiState.isShuffleEnabled,
                                repeatMode = uiState.repeatMode,
                                accent = topColor,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onPlayTrack = onPlayTrack,
                            )
                        }

                        PanelMode.NectarLink -> Column(Modifier.fillMaxSize()) {
                            CompactHeader(
                                track = current,
                                isFavorite = isFavorite,
                                onFavorite = { onToggleFavorite(current.id) },
                                artModifier = headerArt,
                            )
                            NectarLinkInlinePanel(
                                state = uiState.nectarLink,
                                onSelectPeer = onNectarSelectPeer,
                                onReturnToPhone = onNectarReturnToPhone,
                                onRescan = onNectarRescan,
                                onManualConnect = onNectarManualConnect,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !(mode == PanelMode.Lyrics && lyricsFull),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        Spacer(Modifier.height(22.dp))
                        Scrubber(
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs.coerceAtLeast(current.durationMs),
                            onSeek = onSeek,
                            badge = if (current.isLossless) current.codecLabel.ifBlank { "Lossless" } else null,
                        )
                        Spacer(Modifier.height(18.dp))
                        Transport(
                            isPlaying = uiState.isPlaying,
                            onPrevious = onSkipPrevious,
                            onToggle = onTogglePlayPause,
                            onNext = onSkipNext,
                        )
                        Spacer(Modifier.height(22.dp))
                        VolumeRow()
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val hasAnyLyrics = uiState.lyricsDoc != null || current.lyrics.isNotEmpty() || current.syncedLyrics.isNotEmpty()
                    ToggleIcon(
                        icon = Icons.Rounded.FormatQuote,
                        description = "Lyrics",
                        active = mode == PanelMode.Lyrics,
                        accent = topColor,
                        dimmed = !uiState.isLoadingLyrics && !hasAnyLyrics,
                    ) {
                        mode = if (mode == PanelMode.Lyrics) PanelMode.Artwork else PanelMode.Lyrics
                    }
                    OutputButton(
                        active = mode == PanelMode.NectarLink || uiState.nectarLink.activePeer != null,
                        accent = topColor,
                        onClick = {
                            mode = if (mode == PanelMode.NectarLink) PanelMode.Artwork else PanelMode.NectarLink
                        },
                    )
                    ToggleIcon(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        description = "Playing Next",
                        active = mode == PanelMode.Queue,
                        accent = topColor,
                    ) {
                        mode = if (mode == PanelMode.Queue) PanelMode.Artwork else PanelMode.Queue
                    }
                }
                Spacer(Modifier.height(8.dp))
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
                listOf(-500L to "-0.5s", -100L to "-0.1s", 100L to "+0.1s", 500L to "+0.5s").forEach { (d, lbl) ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onNudgeOffset(d) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = Color.White)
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
                        cursorBrush = SolidColor(Color(0xFFFF2D55)),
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
                Text("Save", color = Color(0xFFFF2D55), fontWeight = FontWeight.Bold)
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
    blurStrength: Float,
    artModifier: Modifier,
) {
    val sharpAlpha by animateFloatAsState(if (sharp) 1f else 0f, tween(420), label = "sharp")
    val context = LocalContext.current
    val data: Any = artUri?.takeIf { it.isNotBlank() } ?: editorialCoverRes(paletteKey)
    val quantizedBlur = (blurStrength * 1000f).roundToInt() / 1000f
    val backdrop = remember(data, quantizedBlur) {
        ImageRequest.Builder(context)
            .data(data)
            .size(544)
            .transformations(ProgressiveArtTransformation(CoverAspect, blurFraction = quantizedBlur))
            .build()
    }

    Box(Modifier.fillMaxSize().background(palette.bottom)) {
        AsyncImage(
            model = backdrop,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopCenter,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
        )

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
                            0.58f to Color.Black,
                            0.72f to Color.Black.copy(alpha = 0.55f),
                            0.82f to Color.Black.copy(alpha = 0.12f),
                            0.88f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            AsyncImage(
                model = data,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!motionPosterUrl.isNullOrBlank() && sharp) {
                MotionPosterLayer(
                    url = motionPosterUrl,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        val bright = maxOf(palette.bottom.luminance(), palette.top.luminance()).coerceIn(0f, 1f)
        val dim = 0.18f + 0.50f * bright
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.56f to Color.Black.copy(alpha = dim * 0.7f),
                        1f to Color.Black.copy(alpha = dim),
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.75f to palette.bottom.copy(alpha = 0.22f * (1f - bright)),
                        1f to palette.bottom.copy(alpha = 0.50f * (1f - bright)),
                    ),
                ),
        )

        if (sharpAlpha < 1f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - sharpAlpha }) {
                PearBlurredImage(artUri, paletteKey, Modifier.fillMaxSize()) {
                    scaleX = 1.3f
                    scaleY = 1.3f
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to palette.bottom.copy(alpha = 0.50f),
                                0.5f to palette.bottom.copy(alpha = 0.60f),
                                1f to palette.bottom.copy(alpha = 0.85f),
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
    onMore: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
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
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    letterSpacing = (-0.45).sp,
                ),
                color = LocalTint.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                    icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    description = if (isDownloaded) "Downloaded" else "Download",
                    onClick = onDownload,
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        CircleButton(
            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
            description = "Favorite",
            onClick = onFavorite,
        )
        Spacer(Modifier.width(10.dp))
        CircleButton(
            icon = Icons.Rounded.MoreHoriz,
            description = "More",
            onClick = onMore,
        )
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
            icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
            description = "Favorite",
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
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Scrubber(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    badge: String? = null,
) {
    var preview by remember { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(1L)
    val currentFraction = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val shownFraction = preview ?: currentFraction
    val shownMs = (shownFraction * duration).toLong().coerceIn(0L, duration)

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
    Box(Modifier.fillMaxWidth()) {
        Text(
            formatMs(shownMs),
            style = timeStyle,
            color = Dim,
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
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = Dim, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    badge.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Dim,
                )
            }
        }
        Text(
            if (durationMs > 0) "-" + formatMs((duration - shownMs).coerceAtLeast(0L)) else "--:--",
            style = timeStyle,
            color = Dim,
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
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    val shown = if (dragging) dragValue else value
    val trackHeight by animateDpAsState(if (dragging) 12.dp else 7.dp, label = "track")
    val tint = LocalTint.current

    Box(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o ->
                        dragging = true
                        dragValue = (o.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        change(dragValue)
                    },
                    onDragEnd = {
                        dragging = false
                        finish(dragValue)
                    },
                    onDragCancel = { dragging = false },
                ) { pointer, amount ->
                    pointer.consume()
                    dragValue = (dragValue + amount / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    change(dragValue)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val v = (o.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    change(v)
                    finish(v)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(trackHeight)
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

@Composable
private fun Transport(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportButton(Icons.Rounded.FastRewind, "Previous", 54.dp, onPrevious)
        TransportButton(
            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (isPlaying) "Pause" else "Play",
            74.dp,
            onToggle,
        )
        TransportButton(Icons.Rounded.FastForward, "Next", 54.dp, onNext)
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    onClick: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.82f else 1f, label = "tp")
    val bg by animateColorAsState(
        if (pressed) Color.White.copy(alpha = 0.12f) else Color.Transparent,
        label = "tpbg",
    )
    Box(
        Modifier
            .size(size + 26.dp)
            .clip(CircleShape)
            .background(bg)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            description,
            tint = Color.White,
            modifier = Modifier
                .size(size)
                .graphicsLayer { scaleX = scale; scaleY = scale },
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
private fun OutputButton(
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    ToggleIcon(
        icon = Icons.Rounded.Cast,
        description = "NectarLink Streaming",
        active = active,
        accent = accent,
        onClick = onClick,
    )
}

@Composable
private fun ToggleIcon(
    icon: ImageVector,
    description: String,
    active: Boolean,
    accent: Color,
    dimmed: Boolean = false,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (active) Color.White.copy(alpha = 0.92f) else Color.Transparent,
        label = "tbg",
    )
    val tint by animateColorAsState(
        when {
            active -> accent
            dimmed -> LocalTint.current.copy(alpha = 0.30f)
            else -> LocalTint.current.copy(alpha = 0.90f)
        },
        label = "ttint",
    )
    Box(
        Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(27.dp))
    }
}

private val LyricStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 37.sp,
    letterSpacing = (-0.6).sp,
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
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    onLongPressLine: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val safeDuration = durationMs.coerceAtLeast(1L)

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
    val adjustedPos = (positionMs - offsetMs).coerceAtLeast(0L)

    var smoothPos by remember { mutableLongStateOf(adjustedPos) }
    val anchor = remember(adjustedPos, isPlaying) { adjustedPos to android.os.SystemClock.uptimeMillis() }
    LaunchedEffect(anchor, isPlaying) {
        if (!isPlaying) {
            smoothPos = adjustedPos
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis { }
            val elapsed = (android.os.SystemClock.uptimeMillis() - anchor.second).coerceAtMost(400L)
            smoothPos = anchor.first + elapsed
        }
    }

    val active = resolvedLines.indexOfLast { it.startMs <= smoothPos + 250L }.coerceAtLeast(0)
    val listState = rememberLazyListState()
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    LaunchedEffect(dragged) { if (dragged) lastUserScroll = System.currentTimeMillis() }

    LaunchedEffect(active) {
        if (System.currentTimeMillis() - lastUserScroll > 3000) {
            val viewport = listState.layoutInfo.viewportSize.height
            listState.animateScrollToItem(active, scrollOffset = -(viewport * 0.22f).toInt())
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 280.dp),
    ) {
        itemsIndexed(resolvedLines, key = { i, l -> "$i-${l.startMs}" }) { i, line ->
            val isActive = i == active
            val alpha by animateFloatAsState(
                when {
                    isActive -> 1f
                    i < active -> 0.32f
                    else -> 0.45f
                },
                tween(350),
                label = "la",
            )
            val scale by animateFloatAsState(
                if (isActive) 1f else 0.95f,
                spring(stiffness = Spring.StiffnessLow),
                label = "ls",
            )

            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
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
                    .padding(vertical = 10.dp),
            ) {
                val displayAnnotated = when {
                    isActive && line.words.isNotEmpty() && (isPlaying || positionMs > 0L) ->
                        karaokeWithWords(line, smoothPos)
                    isActive && line.text.isNotBlank() && (isPlaying || positionMs > 0L) ->
                        karaoke(line.text, line.startMs, line.endMs, smoothPos)
                    else -> AnnotatedString(line.text.ifBlank { "• • •" })
                }

                Text(
                    text = displayAnnotated,
                    style = LyricStyle,
                    color = Color.White.copy(alpha = alpha),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (showPronunciation && !line.romanization.isNullOrBlank()) {
                    Text(
                        text = line.romanization,
                        style = RomanizationStyle,
                        color = Color.White.copy(alpha = alpha * 0.65f),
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

@Composable
private fun QueuePanel(
    upNext: List<Track>,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    accent: Color,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayTrack: (Track) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
        }
        Text(
            "Playing Next",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
            color = Color.White,
        )
        Text(
            if (upNext.isEmpty()) "Nothing queued" else "${upNext.size} songs",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = Dim,
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .fadingEdges(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(upNext, key = { idx, t -> "$idx-${t.id}" }) { _, track ->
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
    val bg by animateColorAsState(
        if (active) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f),
        label = "qbg",
    )
    val fg by animateColorAsState(
        if (active) accent else Color.White,
        label = "qfg",
    )
    Box(
        modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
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
                0.06f to Color.Black,
                0.82f to Color.Black,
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


@Composable
private fun MotionPosterLayer(
    url: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var videoReady by remember(url) { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(if (videoReady) 1f else 0f, tween(380), label = "motionAlpha")

    val exoPlayer = remember(url) {
        ExoPlayer.Builder(context).build().apply {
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
            TextureView(ctx).also { tv ->
                exoPlayer.setVideoTextureView(tv)
            }
        },
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
    )
}
