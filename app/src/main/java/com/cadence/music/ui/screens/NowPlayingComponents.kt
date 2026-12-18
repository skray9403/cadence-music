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
import androidx.compose.material.icons.rounded.Refresh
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


@Composable
internal fun FullBleedArtwork(
    artUri: String?,
    motionPosterUrl: String?,
    paletteKey: String,
    palette: PearArtworkPalette,
    sharp: Boolean,
    isPlaying: Boolean,
    breathingBackdropEnabled: Boolean,
    artModifier: Modifier,
) {
    val sharpAlpha by animateFloatAsState(if (sharp) 1f else 0f, LocalCadenceMotion.current.defaultEffects(), label = "sharp")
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
internal fun TitleRow(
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
        val titleMotion = LocalCadenceMotion.current
        AnimatedContent(
            targetState = track,
            contentKey = { it.id },
            transitionSpec = {
                val dir = ManualSkipTracker.direction.intValue
                if (dir != 0) {
                    (slideInHorizontally(titleMotion.defaultSpatial()) { (it / 3) * dir } + fadeIn(titleMotion.fastEffects()))
                        .togetherWith(slideOutHorizontally(titleMotion.fastSpatial()) { -(it / 3) * dir } + fadeOut(titleMotion.fastEffects()))
                } else {
                    fadeIn(titleMotion.defaultEffects()).togetherWith(fadeOut(titleMotion.fastEffects()))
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
internal fun CompactHeader(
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
internal fun CircleButton(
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
internal fun Scrubber(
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
internal fun PillSlider(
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

internal val LocalOnHoldPlay = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun Transport(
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
internal fun MorphTransportButton(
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
    val skipMotion = LocalCadenceMotion.current
    val skipOffsetX = remember { Animatable(0f) }
    LaunchedEffect(skipPulse) {
        if (skipPulse > 0 && !isPrimary) {
            val dir = if (description.equals("Next", ignoreCase = true)) 1f else -1f
            skipOffsetX.snapTo(0f)
            skipOffsetX.animateTo(dir * 7.5f, skipMotion.fastSpatial())
            skipOffsetX.animateTo(0f, skipMotion.defaultSpatial())
        }
    }
    val holdPlay = LocalOnHoldPlay.current
    val haptic = LocalHapticFeedback.current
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
            .pointerInput(isPrimary, holdPlay) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            onPressChange(false)
                        }
                    },
                    onLongPress = if (isPrimary && holdPlay != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            holdPlay()
                        }
                    } else null,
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
internal fun VolumeRow() {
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
internal fun ToggleIcon(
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

internal fun Modifier.fadingEdges(): Modifier = this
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

internal fun Modifier.marqueeHorizontalFade(edgeWidth: Dp = 12.dp): Modifier = this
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

internal fun formatCodecName(raw: String): String = when (raw.trim().uppercase()) {
    "OPUS", "WEBM" -> "Opus"
    "MP4A.40.2", "MP4A-LATM", "MP4", "AAC" -> "AAC-LC"
    "MP4A.40.5" -> "HE-AAC"
    "ALAC" -> "ALAC"
    "FLAC" -> "FLAC"
    else -> raw.trim()
}

private val CompactBitrateRegex = Regex("(\\d+)(kbps|kHz)", RegexOption.IGNORE_CASE)

internal fun normalizeCodecLabel(raw: String): String =
    CompactBitrateRegex.replace(raw.trim()) { m ->
        val unit = if (m.groupValues[2].equals("kbps", ignoreCase = true)) "kbps" else "kHz"
        "${m.groupValues[1]} $unit"
    }

internal fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

@Composable
internal fun ForceLightSystemBars() {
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
    val videoAlpha by animateFloatAsState(if (videoReady) 1f else 0f, LocalCadenceMotion.current.defaultEffects(), label = "motionAlpha")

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


