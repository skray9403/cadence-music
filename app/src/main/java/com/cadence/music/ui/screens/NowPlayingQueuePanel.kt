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
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowRgb565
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


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun QueuePanel(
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
    val queueContext = LocalContext.current
    LaunchedEffect(upNext) {
        val loader = SingletonImageLoader.get(queueContext)
        upNext.asSequence()
            .mapNotNull { it.artUri?.takeIf(String::isNotBlank) }
            .distinct()
            .take(10)
            .forEach { uri ->
                loader.enqueue(
                    ImageRequest.Builder(queueContext)
                        .data(uri)
                        .size(144)
                        .allowRgb565(true)
                        .build(),
                )
            }
    }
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
                                        color = LocalTint.current.copy(alpha = 0.62f),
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
                    color = LocalTint.current.copy(alpha = 0.62f),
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
                                    color = LocalTint.current.copy(alpha = 0.62f),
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
                                    tint = if (isDragging) Color.White else LocalTint.current.copy(alpha = 0.62f),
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

