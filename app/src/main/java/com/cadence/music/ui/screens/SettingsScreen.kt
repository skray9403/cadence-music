package com.cadence.music.ui.screens

import androidx.compose.material3.IconButton

import com.cadence.music.data.NowPlayingLayoutPrefs

import com.cadence.music.ui.theme.CadenceTokens
import com.cadence.music.ui.theme.edgeToEdgeBottomFade
import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.cadence.music.ui.theme.ambientLightSaturationFilter
import com.cadence.music.ui.theme.cadenceAmbientBackdrop
import com.cadence.music.ui.theme.edgeToEdgeTopFade
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.border

import androidx.compose.ui.platform.LocalContext
import com.cadence.music.applemusic.AppleMusicConnectPanel
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CancellationException
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.ui.theme.tactilePress
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import com.cadence.music.ui.theme.M3eMorphButton
import com.cadence.music.ui.theme.m3eSegmentedItemShape
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.HighQuality
import com.cadence.music.ui.theme.LocalCadenceMotion
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.audio.dsp.CadenceDspConfig
import com.cadence.music.audio.dsp.DspRackCard
import com.cadence.music.auth.YouTubeLoginDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.cadence.music.auth.LosslessVerifyDialog
import com.cadence.music.auth.SpotifyLoginDialog
import com.cadence.music.auth.clearSpotifyWebSession
import com.cadence.music.catalog.LosslessProvider
import com.cadence.music.catalog.SpotifySyncManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.cadence.music.model.AppThemeMode
import com.cadence.music.model.PlayerUiState
import kotlin.math.roundToInt



@Composable
fun SettingsScreen(
    uiState: PlayerUiState,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onSelectBlurStrength: (Float) -> Unit,
    onToggleAppleMusicCrossMatch: (Boolean) -> Unit,
    onToggleUsbDirectAudio: (Boolean) -> Unit,
    onYouTubeSignIn: (String) -> Unit,
    onYouTubeSignOut: () -> Unit,
    onRequestUsbPermission: () -> Unit = {},
    dspConfig: CadenceDspConfig = CadenceDspConfig(),
    onUpdateDspConfig: (CadenceDspConfig) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onToggleBreathingBackdrop: (Boolean) -> Unit = {},
    onSelectCrossfadeSeconds: (Int) -> Unit = {},
    onToggleGaplessPlayback: (Boolean) -> Unit = {},
    onToggleCleanStudioGuard: (Boolean) -> Unit = {},
    onSelectSmartCacheCapGb: (Int) -> Unit = {},
    onImportPlaylistUrl: (String) -> Unit = {},
    onSaveAppleMusicToken: (String) -> Unit = {},
) {
    val prefs = uiState.preferences
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var activePageName by rememberSaveable { mutableStateOf("HUB") }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val activePage = remember(activePageName) {
        runCatching { SettingsSubPage.valueOf(activePageName) }.getOrDefault(SettingsSubPage.HUB)
    }
    val subPageBackProgress = remember { Animatable(0f) }
    var subPageSwipeDir by remember { mutableFloatStateOf(1f) }
    val subPageDensity = LocalDensity.current
    val subPageMaxCornerPx = with(subPageDensity) { CadenceTokens.PredictiveBackCorner.toPx() }
    val subPageMaxShiftPx = with(subPageDensity) { CadenceTokens.PredictiveBackShift.toPx() }
    PredictiveBackHandler(enabled = activePage != SettingsSubPage.HUB) { backFlow ->
        try {
            backFlow.collect { event ->
                subPageSwipeDir = if (event.swipeEdge == 0) 1f else -1f
                subPageBackProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            activePageName = SettingsSubPage.HUB.name
            subPageBackProgress.snapTo(0f)
        } catch (_: CancellationException) {
            subPageBackProgress.animateTo(0f, CadenceTokens.PredictiveBackCancelSpring)
        }
    }

    val isOnWifi = remember(context) {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(true)
    }

    val q = searchQuery.trim().lowercase()
    val isSearching = activePage == SettingsSubPage.HUB && q.isNotEmpty()
    fun matches(vararg keywords: String): Boolean =
        isSearching && keywords.any { it.contains(q) }

    var verifyLosslessProvider by remember { mutableStateOf<LosslessProvider?>(null) }
    var showSpotifyLogin by remember { mutableStateOf(false) }
    val settingsScope = rememberCoroutineScope()
    val qobuzVerified by LosslessProvider.Qobuz.session.verified.collectAsStateWithLifecycle()
    val tidalVerified by LosslessProvider.Tidal.session.verified.collectAsStateWithLifecycle()
    val spotifyState by SpotifySyncManager.state.collectAsStateWithLifecycle()

    if (showLoginDialog) {
        YouTubeLoginDialog(
            onCookieCaptured = { cookie ->
                showLoginDialog = false
                onYouTubeSignIn(cookie)
            },
            onDismiss = { showLoginDialog = false },
        )
    }
    verifyLosslessProvider?.let { provider ->
        LosslessVerifyDialog(
            provider = provider,
            onDone = { verifyLosslessProvider = null },
        )
    }
    if (showSpotifyLogin) {
        SpotifyLoginDialog(
            onConnected = { spdc ->
                showSpotifyLogin = false
                com.cadence.music.playback.CadencePlaybackBridge.onSetSpotifyCookie?.invoke(spdc)
            },
            onDismiss = { showSpotifyLogin = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
    val settingsMotion = LocalCadenceMotion.current
    AnimatedContent(
        targetState = activePage,
        transitionSpec = {
            val forward = targetState != SettingsSubPage.HUB
            val enterSlide = slideInHorizontally(animationSpec = settingsMotion.defaultSpatial()) { w ->
                if (forward) (w * 0.16f).toInt() else -(w * 0.16f).toInt()
            }
            val exitSlide = slideOutHorizontally(animationSpec = settingsMotion.defaultSpatial()) { w ->
                if (forward) -(w * 0.10f).toInt() else (w * 0.10f).toInt()
            }
            (enterSlide + fadeIn(settingsMotion.fastEffects())) togetherWith
                (exitSlide + fadeOut(settingsMotion.fastEffects()))
        },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = subPageBackProgress.value
                if (p > 0.001f) {
                    val s = 1f - p * CadenceTokens.PredictiveBackScaleDelta
                    scaleX = s
                    scaleY = s
                    translationX = subPageSwipeDir * p * subPageMaxShiftPx
                    shape = RoundedCornerShape(p * subPageMaxCornerPx)
                    clip = true
                }
            },
        label = "settingsSubPage",
    ) { currentPage ->
    @Suppress("NAME_SHADOWING")
    val activePage = currentPage
    val settingsListState = rememberLazyListState()
    val settingsAmbientArt = uiState.currentTrack?.artUri
        ?: uiState.ytHomeTracks.firstOrNull()?.artUri
        ?: uiState.tracks.firstOrNull()?.artUri
    val settingsAmbientAlpha by remember(settingsListState) {
        derivedStateOf {
            if (settingsListState.firstVisibleItemIndex == 0) {
                (1f - settingsListState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
            } else 0f
        }
    }
    val settingsDensity = LocalDensity.current
    val settingsSurface = MaterialTheme.colorScheme.surface
    val settingsIsDark = settingsSurface.luminance() < 0.5f
    val settingsBlurEffect = remember(settingsDensity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = with(settingsDensity) { (70.dp / 8f).toPx() }
            BlurEffect(radiusX = r, radiusY = r, edgeTreatment = TileMode.Decal)
        } else null
    }
    val settingsLuminosityTint = if (settingsIsDark) Color(0xFF5E5E5E) else Color(0xFFC6C6C6)
    val settingsSatFilter = remember(settingsIsDark) { ambientLightSaturationFilter(settingsIsDark) }
    val settingsStatusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val settingsContext = LocalContext.current

    val settingsCanvasBg = if (settingsIsDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer
    val settingsCardBg = if (settingsIsDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(settingsCanvasBg),
    ) {
        if (!settingsAmbientArt.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(settingsStatusBarTop + 260.dp)
                    .cadenceAmbientBackdrop(
                        surfaceColor = settingsCanvasBg,
                        luminosityTint = settingsLuminosityTint,
                        blurEffect = settingsBlurEffect,
                        scrollAlpha = 1f,
                        maxAlpha = if (settingsIsDark) 0.34f else 0.44f,
                    ),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(settingsContext)
                        .data(settingsAmbientArt)
                        .size(100)
                        .crossfade(320)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = settingsSatFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        // Pinned Android 16 M3 Expressive Top App Bar (merged unified search pill on HUB)
        if (activePage == SettingsSubPage.HUB) {
            Surface(
                shape = CircleShape,
                color = settingsCardBg.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(52.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 6.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                "Search settings",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalIconButton(
                    onClick = { activePageName = SettingsSubPage.HUB.name },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (settingsIsDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = activePage.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

    LazyColumn(
        state = settingsListState,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .edgeToEdgeTopFade(settingsListState, fadeHeight = 12.dp)
            .edgeToEdgeBottomFade(settingsListState),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Merged into unified top pill bar on HUB
        if (false && activePage == SettingsSubPage.HUB) {
            item(key = "settingsSearch") {
                Surface(
                    shape = CircleShape,
                    color = settingsCardBg,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text("Search settings", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            M3eMorphButton(
                                onClick = { searchQuery = "" },
                                restCorner = 15.dp,
                                pressedCorner = 8.dp,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                pressedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Hub category groups (Android 16 M3 Expressive grouped containers)
        if (activePage == SettingsSubPage.HUB && !isSearching) {
            item(key = "hubCategories") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsHubGroupLabel("Look")
                    SettingsHubCard(
                        icon = Icons.Rounded.Palette,
                        title = "Appearance",
                        subtitle = "Theme, backdrop, motion covers",
                        shape = RoundedCornerShape(22.dp),
                        onClick = { activePageName = SettingsSubPage.APPEARANCE.name },
                    )

                    SettingsHubGroupLabel("Listening")
                    val hubStats = uiState.listeningStats
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingsHubCard(
                            icon = Icons.Rounded.HighQuality,
                            title = "Sources & quality",
                            subtitle = "Auto routing, lossless, USB DAC",
                            shape = m3eSegmentedItemShape(0, 5, outer = 22.dp, inner = 4.dp),
                            onClick = { activePageName = SettingsSubPage.SOURCES.name },
                        )
                        SettingsHubCard(
                            icon = Icons.Rounded.Headphones,
                            title = "Playback & loudness",
                            subtitle = "Gapless, crossfade, ReplayGain",
                            shape = m3eSegmentedItemShape(1, 5, outer = 22.dp, inner = 4.dp),
                            onClick = { activePageName = SettingsSubPage.PLAYBACK.name },
                        )
                        SettingsHubCard(
                            icon = Icons.Rounded.QueueMusic,
                            title = "Queue & lyrics",
                            subtitle = "Lyrics style, queue, player HUD",
                            shape = m3eSegmentedItemShape(2, 5, outer = 22.dp, inner = 4.dp),
                            onClick = { activePageName = SettingsSubPage.QUEUE_LYRICS.name },
                        )
                        SettingsHubCard(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Equalizer & DSP",
                            subtitle = "Tone pad, 64-bit EQ, reverb",
                            shape = m3eSegmentedItemShape(3, 5, outer = 22.dp, inner = 4.dp),
                            onClick = { activePageName = SettingsSubPage.DSP.name },
                        )
                        SettingsHubCard(
                            icon = Icons.Rounded.BarChart,
                            title = "Listening insights",
                            subtitle = if (hubStats.totalPlays > 0) {
                                "${hubStats.totalMinutes} min · ${hubStats.totalPlays} plays · ${hubStats.streakDays}d streak"
                            } else {
                                "Minutes, streaks, top artists"
                            },
                            shape = m3eSegmentedItemShape(4, 5, outer = 22.dp, inner = 4.dp),
                            onClick = { activePageName = SettingsSubPage.INSIGHTS.name },
                        )
                    }

                    SettingsHubGroupLabel("Accounts")
                    SettingsHubCard(
                        icon = Icons.Rounded.AccountCircle,
                        title = "Accounts & playlists",
                        subtitle = if (uiState.isYtLoggedIn) {
                            "${uiState.ytAccountName ?: "YouTube Music"} · Apple Music, Spotify"
                        } else {
                            "YouTube Music, Apple Music, Spotify"
                        },
                        shape = RoundedCornerShape(22.dp),
                        onClick = { activePageName = SettingsSubPage.ACCOUNT.name },
                    )
                }
            }
        }

        if (activePage == SettingsSubPage.INSIGHTS || matches("stats", "insights", "recap", "listening", "streak", "history")) {
            item(key = "listeningInsights") {
                val stats = uiState.listeningStats
                var selectedPeriod by rememberSaveable { mutableStateOf("All Time") }
                val periods = remember { listOf("All Time", "Month", "Week") }
                val avgMinPerPlay = if (stats.totalPlays > 0) {
                    String.format(java.util.Locale.US, "%.1f", stats.totalMinutes.toFloat() / stats.totalPlays)
                } else "—"
                val topArtist = stats.topArtists.firstOrNull()
                val hasStreak = stats.streakDays > 0

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Period selector pills
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(periods, key = { it }, contentType = { "period_pill" }) { period ->
                            val isSelected = selectedPeriod == period
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .tactilePress(0.95f)
                                    .clip(CircleShape)
                                    .clickable { selectedPeriod = period },
                            ) {
                                Text(
                                    text = period,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    if (stats.totalPlays == 0) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = settingsCardBg,
                            modifier = Modifier
                                .fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = "No listening stats yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Play a few tracks and your minutes, streaks, and top artists will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        // 2x2 Overview Bento Grid (Twine StatisticsScreen style)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Minutes Listened
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = settingsCardBg,
                                    modifier = Modifier
                                        .weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Minutes listened",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${stats.totalMinutes}",
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${stats.totalPlays} plays",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                // Average per play
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = settingsCardBg,
                                    modifier = Modifier
                                        .weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Avg session",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${avgMinPerPlay}m",
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "per track",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Current Streak (highlighted like Twine)
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = settingsCardBg,
                                    modifier = Modifier
                                        .weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Current streak",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = if (hasStreak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Text(
                                                text = "${stats.streakDays}d",
                                                style = MaterialTheme.typography.headlineLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (hasStreak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Text(
                                            text = if (hasStreak) "Keep it going" else "Listen today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                // Top Artist
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = settingsCardBg,
                                    modifier = Modifier
                                        .weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Top artist",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = topArtist?.name ?: "—",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (topArtist != null) "${topArtist.playCount} plays" else "No plays yet",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        // Top Artists Card (Twine TopFeedsCard style)
                        if (stats.topArtists.isNotEmpty()) {
                            val maxPlays = stats.topArtists.maxOf { it.playCount }.coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = settingsCardBg,
                                modifier = Modifier
                                    .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Your top artists",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    stats.topArtists.take(5).forEachIndexed { idx, artist ->
                                        val frac = (artist.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.08f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${idx + 1}. ${artist.name}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "${artist.playCount} plays",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(frac)
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (idx == 0) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                                        ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Top Albums Card
                        if (stats.topAlbums.isNotEmpty()) {
                            val maxAlbumPlays = stats.topAlbums.maxOf { it.playCount }.coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = settingsCardBg,
                                modifier = Modifier
                                    .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Your top albums",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    stats.topAlbums.take(5).forEachIndexed { idx, album ->
                                        val frac = (album.playCount.toFloat() / maxAlbumPlays.toFloat()).coerceIn(0.08f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${idx + 1}. ${album.name}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "${album.playCount} plays",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(frac)
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (idx == 0) MaterialTheme.colorScheme.secondary
                                                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                                        ),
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

        // YouTube Music Account
        if (activePage == SettingsSubPage.ACCOUNT || matches("youtube", "apple", "spotify", "account", "sign in", "login", "musickit", "token")) {
        item(key = "connectedServicesGroup") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Connected services")
                Spacer(Modifier.height(4.dp))

                // YouTube Music
                Surface(
                    shape = m3eSegmentedItemShape(0, 3, outer = 22.dp, inner = 4.dp),
                    color = settingsCardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (!uiState.ytAccountAvatar.isNullOrBlank()) {
                            AsyncImage(
                                model = uiState.ytAccountAvatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isYtLoggedIn) {
                                    uiState.ytAccountName ?: "YouTube Music"
                                } else {
                                    "YouTube Music"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (uiState.isYtLoggedIn) {
                                    uiState.ytAccountHandle ?: "Connected"
                                } else {
                                    "Not connected"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (uiState.isYtLoggedIn) {
                            TextButton(onClick = onYouTubeSignOut) {
                                Text("Sign out")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { showLoginDialog = true },
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text("Sign in")
                            }
                        }
                    }
                }

                // Apple Music
                Surface(
                    shape = m3eSegmentedItemShape(1, 3, outer = 22.dp, inner = 4.dp),
                    color = settingsCardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppleMusicConnectPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }

                // Spotify
                Surface(
                    shape = m3eSegmentedItemShape(2, 3, outer = 22.dp, inner = 4.dp),
                    color = settingsCardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Spotify",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (spotifyState.isConnected) {
                                        "Connected · ${spotifyState.playlists.size} playlists"
                                    } else {
                                        "Not connected"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!spotifyState.isConnected) {
                                FilledTonalButton(
                                    onClick = { showSpotifyLogin = true },
                                    shape = RoundedCornerShape(20.dp),
                                ) {
                                    Text("Sign in")
                                }
                            }
                        }
                        if (!spotifyState.error.isNullOrBlank()) {
                            Text(
                                text = spotifyState.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (spotifyState.isConnected) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = { settingsScope.launch { SpotifySyncManager.syncPlaylists() } },
                                    enabled = !spotifyState.isLoading,
                                ) {
                                    Text(if (spotifyState.isLoading) "Syncing…" else "Sync")
                                }
                                TextButton(
                                    onClick = {
                                        clearSpotifyWebSession()
                                        com.cadence.music.playback.CadencePlaybackBridge.onSetSpotifyCookie?.invoke("")
                                    },
                                ) {
                                    Text("Sign out")
                                }
                            }
                        }
                        if (spotifyState.playlists.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val shownPlaylists = spotifyState.playlists.take(12)
                                shownPlaylists.forEachIndexed { idx, pl ->
                                    Surface(
                                        shape = m3eSegmentedItemShape(idx, shownPlaylists.size, outer = 16.dp, inner = 4.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                com.cadence.music.playback.CadencePlaybackBridge.onOpenSpotifyPlaylist?.invoke(pl)
                                            },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = pl.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                )
                                                if (!pl.owner.isNullOrBlank()) {
                                                    Text(
                                                        text = pl.owner,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Play",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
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

        if (activePage == SettingsSubPage.APPEARANCE || matches("home", "shelves", "reorder", "hide", "apple", "layout")) {
        item(key = "homeShelvesCustomizeCard") {
            val shCtx = LocalContext.current
            LaunchedEffect(Unit) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(shCtx) }
            val hidden by com.cadence.music.data.CadenceFeaturePrefs.hiddenHomeShelves.collectAsStateWithLifecycle()
            val order by com.cadence.music.data.CadenceFeaturePrefs.homeShelfOrder.collectAsStateWithLifecycle()
            val allTitles = remember(uiState.appleHomeShelves, uiState.ytHomeShelves, order) {
                val raw = (uiState.appleHomeShelves + uiState.ytHomeShelves)
                    .map { it.title.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                raw.sortedBy { t ->
                    val idx = order.indexOf(t.lowercase())
                    if (idx >= 0) idx else Int.MAX_VALUE
                }
            }
            if (allTitles.isNotEmpty()) {
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Home shelves",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Reorder or hide Apple Music and YouTube Music shelves on Home",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        allTitles.forEachIndexed { idx, title ->
                            val visible = title.lowercase() !in hidden
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "↑",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (idx > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = idx > 0) {
                                            com.cadence.music.data.CadenceFeaturePrefs.moveHomeShelf(shCtx, title, -1, allTitles)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                                Text(
                                    text = "↓",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (idx < allTitles.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = idx < allTitles.lastIndex) {
                                            com.cadence.music.data.CadenceFeaturePrefs.moveHomeShelf(shCtx, title, 1, allTitles)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                                Switch(
                                    checked = visible,
                                    onCheckedChange = {
                                        com.cadence.music.data.CadenceFeaturePrefs.toggleHomeShelf(shCtx, title)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.APPEARANCE || matches("theme", "dark", "light", "system", "amoled", "appearance")) {
        item(key = "themeModeCard") {
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = prefs.themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .tactilePress(pressedScale = 0.97f).clickable { onSelectThemeMode(mode) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }


        // Display & Catalog segmented group (Android 16 M3E 24dp/6dp corners, 3dp inner gap)
        }
        if (activePage == SettingsSubPage.APPEARANCE || matches("blur", "backdrop", "breathing", "apple", "artwork", "codec", "cellular", "motion", "stats")) {
        item(key = "displayCatalogGroup") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BlurOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fluid backdrop",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Animated background on Now Playing",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.breathingBackdropEnabled,
                        onCheckedChange = onToggleBreathingBackdrop,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val settingsContext = LocalContext.current
                LaunchedEffect(settingsContext) { NowPlayingLayoutPrefs.ensureLoaded(settingsContext) }
                val activeLayout by NowPlayingLayoutPrefs.layout.collectAsStateWithLifecycle()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Now Playing style",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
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
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable { NowPlayingLayoutPrefs.setLayout(settingsContext, key) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "High-res artwork",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Match tracks with Apple Music artwork and metadata",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = prefs.appleMusicCrossMatch,
                        onCheckedChange = onToggleAppleMusicCrossMatch,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
            }
        }

        // Cadence DSP Engine (64-bit Biquad, ISO 226, BS2B, Clarity & AutoEQ)
        item(key = "playerHudAndDataCard") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "PLAYER HUD & MOTION COVERS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Show stats for nerds on player",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Codec, sample rate & active output pill directly on Now Playing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.showPlayerCodecLine,
                            onCheckedChange = { enabled ->
                                scope.launch { prefsRepo.setShowPlayerCodecLine(enabled) }
                            },
                        )
                    }
                    // Visual App Icon Carousel
                    var selectedIconStyle by rememberSaveable { mutableStateOf("Default") }
                    Text(
                        text = "APP ICON",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(
                            Triple("Default", Color(0xFF1F1F26), Color.White),
                            Triple("Expressive", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
                            Triple("OLED Dark", Color(0xFF0A0A0C), Color(0xFFE5E5EA)),
                            Triple("Monochrome", Color(0xFF2C2C34), Color(0xFFD0BCFF)),
                        ).forEach { (label, bg, fg) ->
                            val picked = selectedIconStyle == label
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedIconStyle = label }
                                    .padding(4.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = bg,
                                    tonalElevation = if (picked) 6.dp else 0.dp,
                                    modifier = Modifier.size(62.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = label,
                                            tint = fg,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                                    color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.DSP || matches("dsp", "equalizer", "eq", "tone", "reverb", "bass", "treble", "peq", "crossfeed")) {
        item(key = "dspRack") {
            DspRackCard(
                config = dspConfig,
                isUsbBitPerfectActive = uiState.usbAudio.isBitPerfectActive,
                onUpdate = onUpdateDspConfig,
            )
        }

        // Direct USB Audio (UAC & Bit-Perfect DAC)
        }
        if (activePage == SettingsSubPage.SOURCES || matches("usb", "dac", "bit-perfect", "audio", "output", "wifi", "mobile", "pipeline")) {
        item(key = "liveOutputPipelineCard") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "ACTIVE PATH & NETWORK",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Output pipeline",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val hwPath = if (uiState.usbAudio.connectedDeviceName != null) {
                                "USB DAC · ${uiState.usbAudio.connectedDeviceName}"
                            } else {
                                "AudioTrack · ${Build.MODEL}"
                            }
                            Text(
                                text = hwPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = if (isOnWifi) "WI-FI · IN USE" else "MOBILE · IN USE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
        item(key = "usbDirectAudio") {
            val usb = uiState.usbAudio
            val rateLabel = usb.activeSampleRateHz?.let { "${it / 1000f} kHz" }
            val statusLine = when {
                usb.connectedDeviceName != null && usb.isBitPerfectActive -> {
                    "${usb.connectedDeviceName} · Bit-Perfect active (${rateLabel ?: "Direct"})"
                }
                usb.connectedDeviceName != null && usb.uacExclusiveClaimed -> {
                    "${usb.connectedDeviceName} · Direct UAC ready (${usb.uacDescriptorSummary ?: rateLabel ?: "USB"})"
                }
                usb.connectedDeviceName != null -> {
                    val extra = listOfNotNull(usb.uacDescriptorSummary, rateLabel).joinToString(" · ")
                    "${usb.connectedDeviceName}${if (extra.isNotBlank()) " ($extra)" else ""}"
                }
                else -> {
                    "No device connected"
                }
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = settingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Usb,
                                contentDescription = null,
                                tint = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "USB DAC output",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = prefs.usbDirectAudio,
                            onCheckedChange = onToggleUsbDirectAudio,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        )
                    }
                    if (usb.dacVolumeAvailable && prefs.usbDirectAudio) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Hardware DAC Volume: ${String.format(java.util.Locale.US, "%.1f dB", usb.dacVolumeCurrentDb)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = usb.dacVolumeCurrentDb.coerceIn(usb.dacVolumeMinDb, usb.dacVolumeMaxDb),
                            onValueChange = { db ->
                                com.cadence.music.playback.CadencePlaybackBridge.onSetDacHardwareVolumeDb?.invoke(db)
                            },
                            valueRange = usb.dacVolumeMinDb..usb.dacVolumeMaxDb,
                        )
                    }
                    if (usb.uacDeviceDetected && !usb.uacExclusiveClaimed && prefs.usbDirectAudio) {
                        Button(
                            onClick = onRequestUsbPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Grant Direct USB (UAC) Access", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }


        // Playback Engine: Gapless, Crossfade (0-12s), Clean Studio Guard, Smart Offline Cache
        }
        if (activePage == SettingsSubPage.SOURCES || matches("auto", "source", "apple", "tidal", "qobuz", "saavn", "youtube", "dsp")) {
            item(key = "autoSourceRoutingCard") {
                val dspOrUsb = dspConfig.enabled || prefs.usbDirectAudio || uiState.usbAudio.isBitPerfectActive
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Automatic Source Priority", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = if (dspOrUsb) "Tidal → Qobuz → JioSaavn → YouTube" else "Tidal → Qobuz → Apple Music → JioSaavn → YouTube",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (dspOrUsb) {
                                "Apple Music is automatically excluded while DSP or USB Direct Output is active so audio stays in the 64-bit / Bit-Perfect pipeline."
                            } else {
                                "Normal playback automatically picks the highest-priority available source. Enable DSP or USB Direct to bypass Apple Music."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (activePage == SettingsSubPage.SOURCES || matches("jiosaavn", "320", "aac", "source", "quality")) {
        item(key = "jioSaavnUpgrade") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JioSaavn 320 kbps Audio",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Free stateless 320 kbps AAC upgrade when available (no login or cache)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = prefs.jioSaavnUpgrade,
                        onCheckedChange = { enabled ->
                            com.cadence.music.playback.CadencePlaybackBridge.onSetJioSaavnUpgrade?.invoke(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
        }

        }
        if (activePage == SettingsSubPage.SOURCES || matches("lossless", "best", "source", "pre-resolve", "queue", "flac")) {
        item(key = "waitForBestSourceCard") {
            val waitCtx = LocalContext.current
            LaunchedEffect(Unit) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(waitCtx) }
            val waitBest by com.cadence.music.data.CadenceFeaturePrefs.waitForBestSource.collectAsStateWithLifecycle()
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = waitBest,
                            role = Role.Switch,
                            onValueChange = { com.cadence.music.data.CadenceFeaturePrefs.setWaitForBestSource(waitCtx, it) },
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Start lossless (wait for best source)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Pre-resolves the next queued track and waits up to 12s for your best enabled source before starting",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = waitBest,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
        }
        }
        if (activePage == SettingsSubPage.SOURCES || matches("lossless", "offline", "download", "wifi", "online", "priority")) {
        item(key = "preferOnlineLosslessCard") {
            val prefCtx = LocalContext.current
            LaunchedEffect(Unit) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(prefCtx) }
            val preferOnline by com.cadence.music.data.CadenceFeaturePrefs.preferOnlineLosslessOverDownloads.collectAsStateWithLifecycle()
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = preferOnline,
                            role = Role.Switch,
                            onValueChange = { com.cadence.music.data.CadenceFeaturePrefs.setPreferOnlineLosslessOverDownloads(prefCtx, it) },
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Prefer online lossless over downloads",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "On Wi-Fi, stream FLAC/Hi-Res from enabled sources instead of lower-bitrate offline files",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = preferOnline,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
        }
        }
        if (activePage == SettingsSubPage.SOURCES || matches("health", "source", "latency", "failover", "cooldown", "status")) {
        item(key = "sourceHealthCard") {
            val healthMap by com.cadence.music.playback.SourceHealthTracker.statuses.collectAsStateWithLifecycle()
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Source health & failover",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Timed-out sources automatically cool down for 60s so playback stays fast",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (healthMap.isNotEmpty()) {
                            TextButton(onClick = { com.cadence.music.playback.SourceHealthTracker.resetAll() }) {
                                Text("Reset", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (healthMap.isEmpty()) {
                        Text(
                            text = "No playback checks recorded yet this session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val nowMs = System.currentTimeMillis()
                        healthMap.values.sortedBy { it.displayName }.forEach { st ->
                            val cdSec = ((st.cooldownUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
                            val detail = when {
                                cdSec > 0L -> "Cooldown · ${cdSec}s"
                                st.state == "Healthy" -> "Healthy · ${st.lastLatencyMs} ms"
                                else -> "${st.state} · ${st.lastError ?: "${st.lastLatencyMs} ms"}"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = st.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (cdSec > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.SOURCES || matches("tidal", "qobuz", "lossless", "flac", "hires", "source")) {
        item(key = "losslessSourcesCard") {
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Tidal & Qobuz Lossless Audio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Hi-Res FLAC audio streams with one-time verification (audio only — keeps Apple Motion Artwork).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Qobuz Hi-Res FLAC", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (qobuzVerified) "Verified · up to 24-bit/192kHz FLAC" else "Verification required",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (qobuzVerified) LosslessProvider.Qobuz.session.forget()
                                else verifyLosslessProvider = LosslessProvider.Qobuz
                            },
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Text(if (qobuzVerified) "Reset" else "Verify")
                        }
                        Switch(
                            checked = prefs.qobuzLosslessEnabled,
                            onCheckedChange = { enabled ->
                                com.cadence.music.playback.CadencePlaybackBridge.onSetQobuzLossless?.invoke(enabled)
                                if (enabled && !qobuzVerified) verifyLosslessProvider = LosslessProvider.Qobuz
                            },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Tidal Lossless FLAC", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (tidalVerified) "Verified · 16-bit/44.1kHz FLAC & DASH" else "Verification required",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (tidalVerified) LosslessProvider.Tidal.session.forget()
                                else verifyLosslessProvider = LosslessProvider.Tidal
                            },
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Text(if (tidalVerified) "Reset" else "Verify")
                        }
                        Switch(
                            checked = prefs.tidalLosslessEnabled,
                            onCheckedChange = { enabled ->
                                com.cadence.music.playback.CadencePlaybackBridge.onSetTidalLossless?.invoke(enabled)
                                if (enabled && !tidalVerified) verifyLosslessProvider = LosslessProvider.Tidal
                            },
                        )
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.SOURCES || matches("wifi", "mobile", "cellular", "quality", "silence", "skip", "network", "seamless", "upgrade")) {
        item(key = "networkQualityAndSilenceCard") {
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Per-Network Quality & Skip Silence",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text("Wi-Fi Audio Ceiling", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("LOSSLESS" to "Lossless", "HIGH" to "High 320k", "NORMAL" to "Normal").forEach { (key, label) ->
                            val selected = prefs.wifiAudioQuality == key
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { com.cadence.music.playback.CadencePlaybackBridge.onSetWifiAudioQuality?.invoke(key) },
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Text("Mobile Data Ceiling", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("LOSSLESS" to "Lossless", "HIGH" to "High 320k", "NORMAL" to "Normal").forEach { (key, label) ->
                            val selected = prefs.cellularAudioQuality == key
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { com.cadence.music.playback.CadencePlaybackBridge.onSetCellularAudioQuality?.invoke(key) },
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Skip silence", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Trim silent gaps automatically during playback", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.skipSilence,
                            onCheckedChange = { enabled ->
                                com.cadence.music.playback.CadencePlaybackBridge.onSetSkipSilence?.invoke(enabled)
                            },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Seamless quality upgrade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Start fast while lossless prepares in background. USB DAC stays Bit-Perfect.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.seamlessQualityUpgrade,
                            onCheckedChange = { enabled ->
                                com.cadence.music.playback.CadencePlaybackBridge.onSetSeamlessQualityUpgrade?.invoke(enabled)
                            },
                        )
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.PLAYBACK || matches("crossfade", "gapless", "playback", "cache", "studio", "guard", "replaygain", "loudness", "normalize", "speaker", "fade", "sleep", "recents")) {
        item(key = "playbackEngineCard") {
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Playback & Smart Cache",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Gapless playback", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Play tracks without pauses", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.gaplessPlayback, onCheckedChange = onToggleGaplessPlayback)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column { Text("Crossfade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface); if (prefs.gaplessPlayback && prefs.crossfadeSeconds > 0) Text("Paused on gapless albums", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Text(
                                if (prefs.crossfadeSeconds == 0) "Off" else "${prefs.crossfadeSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = prefs.crossfadeSeconds.toFloat(),
                            onValueChange = { onSelectCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Clean studio version guard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Skip lyric-video, live, and slowed uploads in radio queues", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.cleanStudioGuard, onCheckedChange = onToggleCleanStudioGuard)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Offline cache limit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Off", 2 to "2 GB", 5 to "5 GB").forEach { (gb, label) ->
                                val active = prefs.smartCacheCapGb == gb
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .tactilePress(pressedScale = 0.97f).clickable { onSelectSmartCacheCapGb(gb) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Loudness normalization (ReplayGain)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("Match track volume using ReplayGain & loudness metadata. Auto-bypassed on Bit-Perfect USB.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("OFF" to "Off", "TRACK" to "Track", "ALBUM" to "Album", "SMART" to "Smart").forEach { (key, label) ->
                                val active = prefs.replayGainMode.equals(key, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .tactilePress(pressedScale = 0.97f)
                                        .clickable { com.cadence.music.playback.CadencePlaybackBridge.onSetReplayGainMode?.invoke(key) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    if (!prefs.replayGainMode.equals("OFF", ignoreCase = true)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Disable on phone speaker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Keep full speaker loudness when headphones or Bluetooth aren't connected", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prefs.disableNormalizationOnSpeaker,
                                onCheckedChange = { com.cadence.music.playback.CadencePlaybackBridge.onSetDisableNormalizationOnSpeaker?.invoke(it) },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Fade on play & pause", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Smooth volume ramp when starting or pausing playback", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.fadeOnPlayPause,
                            onCheckedChange = { com.cadence.music.playback.CadencePlaybackBridge.onSetFadeOnPlayPause?.invoke(it) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Sleep timer 30s fade-out", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Gradually lower volume over the final 30 seconds before pausing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.sleepTimerFadeOut,
                            onCheckedChange = { com.cadence.music.playback.CadencePlaybackBridge.onSetSleepTimerFadeOut?.invoke(it) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Stop music on close from recents", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Stop playback immediately when swiped away from recent apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.stopOnTaskRemoved,
                            onCheckedChange = { com.cadence.music.playback.CadencePlaybackBridge.onSetStopOnTaskRemoved?.invoke(it) },
                        )
                    }
                    val featCtx = LocalContext.current
                    LaunchedEffect(featCtx) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(featCtx) }
                    val spatialEnabled by com.cadence.music.data.CadenceFeaturePrefs.spatialAudioEnabled.collectAsStateWithLifecycle()
                    val videoMiniEnabled by com.cadence.music.data.CadenceFeaturePrefs.videoInMiniPlayer.collectAsStateWithLifecycle()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Spatial audio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Widens stereo tracks for a more immersive feel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = spatialEnabled,
                            onCheckedChange = { com.cadence.music.data.CadenceFeaturePrefs.setSpatialAudio(featCtx, it) },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Video in mini player", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Play music video preview in the mini player at low quality to save data", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = videoMiniEnabled,
                            onCheckedChange = { com.cadence.music.data.CadenceFeaturePrefs.setVideoInMiniPlayer(featCtx, it) },
                        )
                    }
                }
            }
        }

        }
        if (activePage == SettingsSubPage.QUEUE_LYRICS || matches("blocked", "artist", "hide", "filter", "autoplay")) {
        item(key = "blockedArtistsCard") {
            val blkCtx = LocalContext.current
            LaunchedEffect(Unit) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(blkCtx) }
            val blocked by com.cadence.music.data.CadenceFeaturePrefs.blockedArtists.collectAsStateWithLifecycle()
            Surface(
                color = settingsCardBg,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Blocked artists",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (blocked.isEmpty()) {
                        Text(
                            text = "No blocked artists. Block an artist from Track Info to hide them from Home mixes and Autoplay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        blocked.sorted().forEach { artistKey ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = artistKey.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Unblock",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { com.cadence.music.data.CadenceFeaturePrefs.unblockArtist(blkCtx, artistKey) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.QUEUE_LYRICS || matches("queue", "history", "swipe", "shuffle", "repeat", "session", "lyrics", "style", "status bar", "video", "home", "balance")) {
        item(key = "lyricsStyleGroup") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Lyrics")
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Animation style",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "RISE_GLOW" to "Rise & glow",
                                "SHIMMER_SWEEP" to "Shimmer",
                                "WORD_LIFT" to "Word lift",
                                "PLAIN_SWEEP" to "Plain",
                            ).forEach { (key, label) ->
                                val active = prefs.lyricsStyle.equals(key, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                                        .tactilePress(pressedScale = 0.97f)
                                        .clickable { com.cadence.music.playback.CadencePlaybackBridge.onSetLyricsStyle?.invoke(key) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "queueBehaviorGroup") {
            val queueToggles = listOf(
                Triple("Don't repeat songs in session", "Skip played songs in AutoPlay", prefs.dontRepeatSessionSongs to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetDontRepeatSessionSongs?.invoke(v) }),
                Triple("Play resets shuffle", "Turn off shuffle when starting an album or playlist", prefs.playResetsShuffle to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetPlayResetsShuffle?.invoke(v) }),
                Triple("Show queue history", "Up to 25 previous tracks above Playing Next", prefs.showQueueHistory to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetShowQueueHistory?.invoke(v) }),
                Triple("Play next on swipe", "Off adds to end of queue", prefs.playNextOnSwipe to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetPlayNextOnSwipe?.invoke(v) }),
                Triple("Continue to next album", "", prefs.continueToNextAlbum to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetContinueToNextAlbum?.invoke(v) }),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Queue")
                Spacer(Modifier.height(4.dp))
                queueToggles.forEachIndexed { idx, (title, subtitle, stateAndCb) ->
                    Surface(
                        color = settingsCardBg,
                        shape = m3eSegmentedItemShape(idx, queueToggles.size, outer = 22.dp, inner = 4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { stateAndCb.second(!stateAndCb.first) }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (subtitle.isNotEmpty()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = stateAndCb.first,
                                onCheckedChange = { stateAndCb.second(it) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "playerFeedGroup") {
            val playerToggles = listOf(
                Triple("Hide status bar in player", "", prefs.hideStatusBarInPlayer to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetHideStatusBarInPlayer?.invoke(v) }),
                Triple("Hide song status in player", "Hide source label in Now Playing", prefs.hideSongStatus to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetHideSongStatus?.invoke(v) }),
                Triple("Hide videos from Home", "", prefs.hideVideosFromHome to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetHideVideosFromHome?.invoke(v) }),
                Triple("Prefer music-only version", "Official audio over music videos", prefs.preferMusicOnlyVersion to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetPreferMusicOnlyVersion?.invoke(v) }),
                Triple("Square video thumbnails", "", prefs.squareVideoThumbnails to { v: Boolean -> com.cadence.music.playback.CadencePlaybackBridge.onSetSquareVideoThumbnails?.invoke(v) }),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Player & feed")
                Spacer(Modifier.height(4.dp))
                playerToggles.forEachIndexed { idx, (title, subtitle, stateAndCb) ->
                    Surface(
                        color = settingsCardBg,
                        shape = m3eSegmentedItemShape(idx, playerToggles.size, outer = 22.dp, inner = 4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { stateAndCb.second(!stateAndCb.first) }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (subtitle.isNotEmpty()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = stateAndCb.first,
                                onCheckedChange = { stateAndCb.second(it) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "balanceGroup") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Audio balance")
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val balPct = (dspConfig.channelBalance * 100f).toInt()
                        val balLabel = when {
                            balPct < -2 -> "L ${-balPct}%"
                            balPct > 2 -> "R ${balPct}%"
                            else -> "Center"
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Stereo L/R balance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurface)
                            Text(balLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = dspConfig.channelBalance,
                            onValueChange = { v ->
                                val snapped = if (kotlin.math.abs(v) < 0.04f) 0f else v
                                onUpdateDspConfig(dspConfig.copy(channelBalance = snapped))
                            },
                            valueRange = -1f..1f,
                        )
                    }
                }
            }
        }
        }
        // Playlist URL Importer
        if (activePage == SettingsSubPage.ACCOUNT || matches("import", "playlist", "spotify", "apple", "url")) {
        item(key = "playlistImportCard") {
            var importUrl by rememberSaveable { mutableStateOf("") }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsHubGroupLabel("Import")
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Import playlist by URL",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = importUrl,
                            onValueChange = { importUrl = it },
                            placeholder = { Text("Spotify, Apple Music, or YouTube URL") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = uiState.importStatusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { if (importUrl.isNotBlank()) onImportPlaylistUrl(importUrl) },
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text("Import")
                            }
                        }
                    }
                }
            }
        }
        }
        if (activePage == SettingsSubPage.ACCOUNT || activePage == SettingsSubPage.HUB || matches("source", "youtube", "apple", "links", "open", "default", "spotify", "spatial", "video")) {
        item(key = "sourcesGranularCard") {
            val srcCtx = LocalContext.current
            LaunchedEffect(srcCtx) { com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(srcCtx) }
            val ytHome by com.cadence.music.data.CadenceFeaturePrefs.ytHomeEnabled.collectAsStateWithLifecycle()
            val ytSearch by com.cadence.music.data.CadenceFeaturePrefs.ytSearchEnabled.collectAsStateWithLifecycle()
            val ytRadio by com.cadence.music.data.CadenceFeaturePrefs.ytRadioEnabled.collectAsStateWithLifecycle()
            val ytVideos by com.cadence.music.data.CadenceFeaturePrefs.ytMusicVideosEnabled.collectAsStateWithLifecycle()
            val amHome by com.cadence.music.data.CadenceFeaturePrefs.appleHomeEnabled.collectAsStateWithLifecycle()
            val amSearch by com.cadence.music.data.CadenceFeaturePrefs.appleSearchEnabled.collectAsStateWithLifecycle()
            val amLyrics by com.cadence.music.data.CadenceFeaturePrefs.appleLyricsEnabled.collectAsStateWithLifecycle()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsHubGroupLabel("YouTube Music sources")
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(
                            Triple("Home shelves & mixes", "Personalized rows and quick picks on Home", ytHome to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setYtHome(srcCtx, v) }),
                            Triple("Search & suggestions", "Include YouTube Music tracks, albums and artists", ytSearch to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setYtSearch(srcCtx, v) }),
                            Triple("Autoplay & radio", "Extend queue with related YouTube Music tracks", ytRadio to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setYtRadio(srcCtx, v) }),
                            Triple("Music video playback", "Allow switching audio tracks to synced music videos", ytVideos to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setYtMusicVideos(srcCtx, v) }),
                        ).forEach { (title, sub, pair) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .toggleable(value = pair.first, role = Role.Switch, onValueChange = pair.second)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = pair.first, onCheckedChange = null)
                            }
                        }
                    }
                }
                SettingsHubGroupLabel("Apple Music sources")
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(
                            Triple("Home playlists & recommendations", "Show Apple Music shelves alongside YouTube", amHome to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setAppleHome(srcCtx, v) }),
                            Triple("Search catalog results", "Blend Apple Music catalog matches into Search", amSearch to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setAppleSearch(srcCtx, v) }),
                            Triple("Synced lyrics matching", "Fetch time-synced Apple Music lyrics when available", amLyrics to { v: Boolean -> com.cadence.music.data.CadenceFeaturePrefs.setAppleLyrics(srcCtx, v) }),
                            Triple("Cross-match library tracks", "Match local & YouTube songs to Apple metadata", prefs.appleMusicCrossMatch to onToggleAppleMusicCrossMatch),
                        ).forEach { (title, sub, pair) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .toggleable(value = pair.first, role = Role.Switch, onValueChange = pair.second)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = pair.first, onCheckedChange = null)
                            }
                        }
                    }
                }
                SettingsHubGroupLabel("Links")
                Surface(
                    color = settingsCardBg,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            val pkgUri = android.net.Uri.parse("package:${srcCtx.packageName}")
                            val intent = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                android.content.Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, pkgUri)
                            } else {
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                            }
                            runCatching { srcCtx.startActivity(intent) }
                                .onFailure {
                                    runCatching {
                                        srcCtx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
                                    }
                                }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Open supported links", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Open YouTube Music, Spotify, and Apple Music links in Cadence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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


private enum class SettingsSubPage(val title: String, val subtitle: String) {
    HUB("Settings", ""),
    APPEARANCE("Appearance", ""),
    SOURCES("Sources & quality", ""),
    PLAYBACK("Playback & loudness", ""),
    QUEUE_LYRICS("Queue & lyrics", ""),
    DSP("Equalizer & DSP", ""),
    INSIGHTS("Listening insights", ""),
    ACCOUNT("Accounts & playlists", ""),
}

@Composable
private fun SettingsHubGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingsHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardColor = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    Surface(
        shape = shape,
        color = cardColor,
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(0.98f)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
