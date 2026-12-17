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
internal fun LyricsPanel(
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
                color = LocalTint.current.copy(alpha = 0.62f),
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
