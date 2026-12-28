package com.cadence.music.appleui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleSettingsSnapshot
import com.cadence.music.applebridge.SourceHealthUiRow
import com.cadence.music.applemusic.AppleMusicConnectPanel
import com.cadence.music.applemusic.LocalAppleMusicDirect
import com.cadence.music.audio.OutputMediumAnalyzer
import android.webkit.CookieManager
import androidx.compose.runtime.rememberCoroutineScope
import com.cadence.music.auth.LosslessVerifyDialog
import com.cadence.music.auth.YouTubeLoginDialog
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.model.CadencePreferences
import kotlinx.coroutines.launch
import com.cadence.music.catalog.LosslessProvider
import com.slapps.cupertino.icons.CupertinoIcons
import com.slapps.cupertino.icons.outlined.ChevronBackward
import com.slapps.cupertino.icons.outlined.ChevronForward
import com.slapps.cupertino.CupertinoBottomSheetDefaults
import com.slapps.cupertino.CupertinoButton
import com.slapps.cupertino.CupertinoButtonDefaults
import com.slapps.cupertino.CupertinoButtonSize
import com.slapps.cupertino.CupertinoSegmentedControl
import com.slapps.cupertino.CupertinoSegmentedControlDefaults
import com.slapps.cupertino.CupertinoSegmentedControlTab
import com.slapps.cupertino.CupertinoSwitch
import com.slapps.cupertino.CupertinoSwitchDefaults
import com.slapps.cupertino.ExperimentalCupertinoApi
import com.slapps.cupertino.section.CupertinoSection
import com.slapps.cupertino.section.SectionItem
import com.slapps.cupertino.section.SectionScope
import com.slapps.cupertino.section.SectionState
import com.slapps.cupertino.section.SectionStyle
import com.slapps.cupertino.theme.CupertinoTheme
import com.slapps.cupertino.theme.darkColorScheme
import java.util.Locale

private val HoldPlaySleepTimers = listOf(
    "Off" to "Off",
    "15 min" to "15m",
    "30 min" to "30m",
    "45 min" to "45m",
    "End of Track" to "Track",
)
private val HoldPlaySpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
private val HoldPlayPitches = listOf(0.85f, 0.95f, 1.0f, 1.05f, 1.15f)

private val AudioQualityOptions = listOf(
    "NORMAL" to "Normal",
    "HIGH" to "High",
    "LOSSLESS" to "Lossless",
)

private val MotionQualityOptions = listOf(
    "AUTO" to "Auto",
    "SAVER" to "Saver",
    "BALANCED" to "Balanced",
    "HIGHEST" to "Highest",
)

private const val SOURCE_PREFS_NAME = "apple_ui_source_prefs"
private const val KEY_MUSIC_ORDER = "music_source_order"
private const val KEY_LYRICS_ORDER = "lyrics_source_order"
private const val KEY_LYRICS_DISABLED = "lyrics_source_disabled"
private const val KEY_MOTION_ORDER = "motion_source_order"
private const val KEY_MOTION_WIFI_QUALITY = "motion_wifi_quality"
private const val KEY_MOTION_CELLULAR_QUALITY = "motion_cellular_quality"

private val DefaultMusicSources = listOf(
    "Local Hi-Res",
    "OpenSubsonic",
    "Tidal Lossless",
    "Qobuz Hi-Res",
    "JioSaavn (320k)",
    "YouTube Music (Fallback)",
)
private const val PINNED_MUSIC_FALLBACK = "YouTube Music (Fallback)"

private val UnofficialAppleLyricsMirrors = setOf("LyricsPlus", "PaxSenix")
private val DefaultLyricsSources = listOf(
    "LyricsPlus",
    "Apple TTML",
    "PaxSenix",
    "Musixmatch",
    "LRCLIB",
    "YouTube Music",
    "Genius",
)
private const val APPLE_MUSIC_SOURCE = "Apple Music"

private val DefaultMotionSources = listOf(
    "Apple Mirrors",
    "Tidal Canvas",
    "Community",
    "Spotify Canvas",
)

private fun loadOrderList(
    prefs: SharedPreferences?,
    key: String,
    defaults: List<String>,
): List<String> {
    val saved = prefs?.getString(key, null)
        ?.split("|")
        ?.filter { it.isNotBlank() && it in defaults }
        ?.distinct()
        .orEmpty()
    val missing = defaults.filter { it !in saved }
    return if (saved.isEmpty()) defaults else saved + missing
}

private fun saveOrderList(prefs: SharedPreferences?, key: String, order: List<String>) {
    prefs?.edit()?.putString(key, order.joinToString("|"))?.apply()
}

private fun loadDisabledSet(prefs: SharedPreferences?, key: String): Set<String> {
    return prefs?.getStringSet(key, emptySet())?.toSet().orEmpty()
}

private fun saveDisabledSet(prefs: SharedPreferences?, key: String, disabled: Set<String>) {
    prefs?.edit()?.putStringSet(key, disabled)?.apply()
}

private fun <T> List<T>.moveItem(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in indices || toIndex !in indices || fromIndex == toIndex) return this
    val mutable = toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    return mutable
}

/** Neutral iOS dark-mode segmented control thumb matching Apple Music iOS InsetGrouped style. */
private val AppleSegmentedIndicatorNeutral = Color(0xFF3A3A3C)
private val AppleSegmentedSeparator = Color(0x3DFFFFFF)

/**
 * Focused Audio Output & Quality sheet opened from the Now Playing Cast button.
 * Keeps route inspection and Bit-Perfect USB DAC controls cleanly separated from
 * account sign-ins and source priority configuration.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleAudioOutputSheet(
    settings: AppleSettingsSnapshot,
    actions: AppleBridgeActions,
    audioBadge: String = "",
    onOpenSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val outputMedium by OutputMediumAnalyzer.snapshot.collectAsStateWithLifecycle()

    CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = ApplePalette.SolidPillElevated,
            contentColor = Color.White,
            shape = CupertinoBottomSheetDefaults.shape,
            dragHandle = {
                CupertinoBottomSheetDefaults.DragHandle(
                    color = ApplePalette.VibrancyTertiary,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Audio Output",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    CupertinoButton(
                        onClick = onDismiss,
                        size = CupertinoButtonSize.Small,
                        colors = CupertinoButtonDefaults.plainButtonColors(
                            contentColor = ApplePalette.BrandRedOnPill,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = "Done",
                            color = ApplePalette.BrandRedOnPill,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                AppleCupertinoSection(title = "ACTIVE OUTPUT") {
                    SectionItem(
                        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            val khzText = String.format(Locale.US, "%.1f", outputMedium.sampleRateHz / 1000.0)
                            Text(
                                text = "${outputMedium.deviceName} · ${outputMedium.codecName} $khzText kHz",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Smart Ceiling: ${outputMedium.recommendedCeiling} · ${outputMedium.optimizationHint}",
                                color = ApplePalette.VibrancySecondary,
                                fontSize = 12.sp,
                            )
                            if (audioBadge.isNotBlank()) {
                                Text(
                                    text = "Current Stream: $audioBadge",
                                    color = ApplePalette.VibrancySecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    SectionToggleItem(
                        title = "Bit-Perfect USB DAC",
                        subtitle = settings.bitPerfectStatusLabel,
                        checked = settings.usbDirectAudio,
                        onCheckedChange = actions::onToggleUsbDirectAudio,
                    )
                }

                if (onOpenSettings != null) {
                    AppleCupertinoSection(title = "MORE") {
                        SectionItem(
                            modifier = Modifier.clickable(role = Role.Button) {
                                onDismiss()
                                onOpenSettings()
                            },
                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            trailingContent = {
                                Icon(
                                    imageVector = CupertinoIcons.Outlined.ChevronForward,
                                    contentDescription = null,
                                    tint = ApplePalette.VibrancyTertiary,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                        ) {
                            Text(
                                text = "Audio & Source Settings",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleSourcesAndQualitySheet(
    settings: AppleSettingsSnapshot,
    healthRows: List<SourceHealthUiRow>,
    actions: AppleBridgeActions,
    onDismiss: () -> Unit,
) {
    AppleSettingsSheet(
        settings = settings,
        healthRows = healthRows,
        actions = actions,
        onDismiss = onDismiss,
    )
}

private enum class AppleSettingsPage(val title: String) {
    ROOT("Settings"),
    AUDIO_QUALITY("Audio Quality"),
    SOURCES_PRIORITY("Audio Sources & Priority"),
    ARTWORK_MOTION("Album Art & Motion"),
    SOURCE_HEALTH("Source Health"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleSettingsSheet(
    settings: AppleSettingsSnapshot,
    healthRows: List<SourceHealthUiRow>,
    actions: AppleBridgeActions,
    backgroundMotionEnabled: Boolean = true,
    onToggleBackgroundMotion: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    AppleSettingsScreen(
        settings = settings,
        healthRows = healthRows,
        actions = actions,
        backgroundMotionEnabled = backgroundMotionEnabled,
        onToggleBackgroundMotion = onToggleBackgroundMotion,
        onDismiss = onDismiss,
    )
}

/**
 * Full-screen iOS-style Apple Music Settings page (#000000 canvas, circular back button,
 * centered title, #1C1C1E grouped sections, and push/pop sub-pages with left-edge swipe-back).
 */
@OptIn(ExperimentalCupertinoApi::class)
@Composable
fun AppleSettingsScreen(
    settings: AppleSettingsSnapshot,
    healthRows: List<SourceHealthUiRow>,
    actions: AppleBridgeActions,
    backgroundMotionEnabled: Boolean = true,
    onToggleBackgroundMotion: ((Boolean) -> Unit)? = null,
    reduceMotion: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        runCatching { context.getSharedPreferences(SOURCE_PREFS_NAME, Context.MODE_PRIVATE) }.getOrNull()
    }
    val appleDirect = LocalAppleMusicDirect.current
    var appleConnected by remember { mutableStateOf(false) }
    val tidalVerified by LosslessProvider.Tidal.session.verified.collectAsStateWithLifecycle()
    val qobuzVerified by LosslessProvider.Qobuz.session.verified.collectAsStateWithLifecycle()
    var verifyLosslessProvider by remember { mutableStateOf<LosslessProvider?>(null) }
    var showYouTubeLogin by remember { mutableStateOf(false) }
    val settingsScope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val cadencePrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = CadencePreferences())
    val ytSignedIn = cadencePrefs.ytCookie.isNotBlank()
    var currentPage by remember { mutableStateOf(AppleSettingsPage.ROOT) }

    var musicOrder by remember(prefs) {
        val loaded = loadOrderList(prefs, KEY_MUSIC_ORDER, DefaultMusicSources)
        val nonFallback = loaded.filter { it != PINNED_MUSIC_FALLBACK }
        mutableStateOf(nonFallback + PINNED_MUSIC_FALLBACK)
    }
    var lyricsOrder by remember(prefs) {
        mutableStateOf(loadOrderList(prefs, KEY_LYRICS_ORDER, DefaultLyricsSources))
    }
    var lyricsDisabled by remember(prefs) {
        mutableStateOf(loadDisabledSet(prefs, KEY_LYRICS_DISABLED))
    }
    var motionOrder by remember(prefs) {
        mutableStateOf(loadOrderList(prefs, KEY_MOTION_ORDER, DefaultMotionSources))
    }
    var motionWifiQuality by remember(prefs) {
        mutableStateOf(prefs?.getString(KEY_MOTION_WIFI_QUALITY, "AUTO") ?: "AUTO")
    }
    var motionCellularQuality by remember(prefs) {
        mutableStateOf(prefs?.getString(KEY_MOTION_CELLULAR_QUALITY, "BALANCED") ?: "BALANCED")
    }

    val visibleLyricsOrder = remember(lyricsOrder, appleConnected) {
        if (appleConnected) {
            listOf(APPLE_MUSIC_SOURCE) + lyricsOrder.filter { it !in UnofficialAppleLyricsMirrors && it != APPLE_MUSIC_SOURCE }
        } else {
            lyricsOrder.filter { it != APPLE_MUSIC_SOURCE }
        }
    }
    val visibleMotionOrder = remember(motionOrder, appleConnected) {
        if (appleConnected) {
            listOf(APPLE_MUSIC_SOURCE) + motionOrder.filter { it != APPLE_MUSIC_SOURCE && it != "Apple Mirrors" }
        } else {
            motionOrder.filter { it != APPLE_MUSIC_SOURCE }
        }
    }

    val handleBack: () -> Unit = {
        if (currentPage != AppleSettingsPage.ROOT) {
            currentPage = AppleSettingsPage.ROOT
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = true, onBack = handleBack)

    val wifiQualityLabel = remember(settings.wifiAudioQuality) {
        AudioQualityOptions.firstOrNull { it.first.equals(settings.wifiAudioQuality, ignoreCase = true) }?.second
            ?: settings.wifiAudioQuality
    }
    val cooldownCount = remember(healthRows) { healthRows.count { it.inCooldown } }
    val healthSummary = when {
        healthRows.isEmpty() -> "Idle"
        cooldownCount > 0 -> "$cooldownCount in cooldown"
        else -> "${healthRows.size} active"
    }

    CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
        val segmentedColors = CupertinoSegmentedControlDefaults.colors(
            containerColor = ApplePalette.SolidPillDark,
            indicatorColor = AppleSegmentedIndicatorNeutral,
            contentColor = Color.White,
            separatorColor = AppleSegmentedSeparator,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ApplePalette.DarkBackground)
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Full-screen iOS Settings Top Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ApplePalette.DarkSurface)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (currentPage == AppleSettingsPage.ROOT) "Close Settings" else "Back to Settings",
                                onClick = handleBack,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CupertinoIcons.Outlined.ChevronBackward,
                            contentDescription = if (currentPage == AppleSettingsPage.ROOT) "Close Settings" else "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Text(
                        text = currentPage.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Pushed / Popped Content Body
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                        } else if (targetState != AppleSettingsPage.ROOT) {
                            (slideInHorizontally(animationSpec = tween(240)) { it / 2 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(animationSpec = tween(240)) { -it / 4 } + fadeOut(tween(160)))
                        } else {
                            (slideInHorizontally(animationSpec = tween(240)) { -it / 3 } + fadeIn(tween(180)))
                                .togetherWith(slideOutHorizontally(animationSpec = tween(240)) { it / 2 } + fadeOut(tween(160)))
                        }
                    },
                    label = "apple_settings_page_transition",
                    modifier = Modifier.weight(1f),
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        when (page) {
                            AppleSettingsPage.ROOT -> {
                                AppleCupertinoSection(title = "ACCOUNTS") {
                                    if (appleDirect != null) {
                                        SectionItem(
                                            paddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            AppleMusicConnectPanel(
                                                modifier = Modifier.fillMaxWidth(),
                                                onConnectionChanged = { connected -> appleConnected = connected },
                                            )
                                        }
                                    } else {
                                        SectionItem(
                                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Apple Music",
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "Sign in on device to unlock Apple lyrics, motion artwork & library",
                                                    color = ApplePalette.VibrancySecondary,
                                                    fontSize = 12.sp,
                                                )
                                            }
                                        }
                                    }
                                    SectionAccountVerifyRow(
                                        title = "YouTube Music",
                                        verified = ytSignedIn,
                                        verifiedDetail = "Signed in · library, history & fallback active",
                                        unverifiedDetail = "Sign in to sync YouTube Music library & streams",
                                        onAction = {
                                            if (ytSignedIn) {
                                                settingsScope.launch {
                                                    runCatching {
                                                        CookieManager.getInstance().removeAllCookies(null)
                                                        CookieManager.getInstance().flush()
                                                    }
                                                    prefsRepo.setYtCookie("")
                                                }
                                            } else {
                                                showYouTubeLogin = true
                                            }
                                        },
                                    )
                                    SectionAccountVerifyRow(
                                        title = "Tidal Lossless",
                                        verified = tidalVerified,
                                        verifiedDetail = "Signed in · FLAC lossless ready",
                                        unverifiedDetail = "Sign in to stream Tidal FLAC",
                                        onAction = { verifyLosslessProvider = LosslessProvider.Tidal },
                                    )
                                    SectionAccountVerifyRow(
                                        title = "Qobuz Hi-Res",
                                        verified = qobuzVerified,
                                        verifiedDetail = "Signed in · Hi-Res FLAC ready",
                                        unverifiedDetail = "Sign in to stream Qobuz Hi-Res",
                                        onAction = { verifyLosslessProvider = LosslessProvider.Qobuz },
                                    )
                                }

                                AppleCupertinoSection(title = "PLAYBACK & SOURCES") {
                                    SectionNavigationRow(
                                        title = "Audio Quality",
                                        detail = wifiQualityLabel,
                                        onClick = { currentPage = AppleSettingsPage.AUDIO_QUALITY },
                                    )
                                    SectionNavigationRow(
                                        title = "Audio Sources & Priority",
                                        detail = musicOrder.firstOrNull().orEmpty(),
                                        onClick = { currentPage = AppleSettingsPage.SOURCES_PRIORITY },
                                    )
                                    SectionNavigationRow(
                                        title = "Album Art & Motion",
                                        detail = if (backgroundMotionEnabled) "On" else "Off",
                                        onClick = { currentPage = AppleSettingsPage.ARTWORK_MOTION },
                                    )
                                    SectionNavigationRow(
                                        title = "Source Health",
                                        detail = healthSummary,
                                        onClick = { currentPage = AppleSettingsPage.SOURCE_HEALTH },
                                    )
                                }

                                AppleCupertinoSection(title = "QUICK PREFERENCES") {
                                    SectionToggleItem(
                                        title = "Skip Silence",
                                        subtitle = "Trim dead air between tracks",
                                        checked = settings.skipSilence,
                                        onCheckedChange = actions::onToggleSkipSilence,
                                    )
                                    if (onToggleBackgroundMotion != null) {
                                        SectionToggleItem(
                                            title = "Background Motion",
                                            subtitle = "Subtle animated artwork backdrop in Now Playing",
                                            checked = backgroundMotionEnabled,
                                            onCheckedChange = onToggleBackgroundMotion,
                                        )
                                    }
                                }
                            }

                            AppleSettingsPage.AUDIO_QUALITY -> {
                                AppleCupertinoSection(title = "STREAMING QUALITY") {
                                    SectionSegmentedQualityItem(
                                        label = "Wi-Fi Audio Quality",
                                        selectedKey = settings.wifiAudioQuality,
                                        options = AudioQualityOptions,
                                        colors = segmentedColors,
                                        onSelect = actions::onSetWifiAudioQuality,
                                    )
                                    SectionSegmentedQualityItem(
                                        label = "Cellular Audio Quality",
                                        selectedKey = settings.cellularAudioQuality,
                                        options = AudioQualityOptions,
                                        colors = segmentedColors,
                                        onSelect = actions::onSetCellularAudioQuality,
                                    )
                                    SectionItem(
                                        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "USB DAC and wired headphones automatically allow Lossless; SBC/AAC Bluetooth caps at High.",
                                            color = ApplePalette.VibrancySecondary,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                AppleCupertinoSection(title = "PLAYBACK ENGINE") {
                                    SectionToggleItem(
                                        title = "Seamless Quality Upgrade",
                                        subtitle = "Upgrade current track when a higher-quality source resolves",
                                        checked = settings.seamlessQualityUpgrade,
                                        onCheckedChange = actions::onToggleSeamlessQualityUpgrade,
                                    )
                                    SectionToggleItem(
                                        title = "Bit-Perfect USB DAC",
                                        subtitle = settings.bitPerfectStatusLabel,
                                        checked = settings.usbDirectAudio,
                                        onCheckedChange = actions::onToggleUsbDirectAudio,
                                    )
                                    SectionToggleItem(
                                        title = "Skip Silence",
                                        subtitle = "Trim dead air between tracks",
                                        checked = settings.skipSilence,
                                        onCheckedChange = actions::onToggleSkipSilence,
                                    )
                                }
                            }

                            AppleSettingsPage.SOURCES_PRIORITY -> {
                                AppleCupertinoSection(title = "MUSIC SOURCE PRIORITY") {
                                    SectionToggleItem(
                                        title = "Wait for Best Source",
                                        subtitle = "Hold up to 12s for lossless instead of starting lossy",
                                        checked = settings.waitForBestSource,
                                        onCheckedChange = actions::onToggleWaitForBestSource,
                                    )
                                    SectionToggleItem(
                                        title = "Prefer Online Lossless on Wi-Fi",
                                        subtitle = "Stream FLAC/Hi-Res over lower-bitrate offline downloads",
                                        checked = settings.preferOnlineLosslessOverDownloads,
                                        onCheckedChange = actions::onTogglePreferOnlineLossless,
                                    )
                                    SectionItem(
                                        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Column {
                                            Text(
                                                text = "OpenSubsonic",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = if (settings.openSubsonicEnabled) "Configured (active)" else "Not configured",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                    SectionToggleItem(
                                        title = "Tidal Lossless",
                                        subtitle = "Use signed-in Tidal lossless tier",
                                        checked = settings.tidalLosslessEnabled,
                                        onCheckedChange = actions::onToggleTidal,
                                    )
                                    SectionToggleItem(
                                        title = "Qobuz Lossless",
                                        subtitle = "Use signed-in Qobuz Hi-Res tier",
                                        checked = settings.qobuzLosslessEnabled,
                                        onCheckedChange = actions::onToggleQobuz,
                                    )
                                    SectionToggleItem(
                                        title = "JioSaavn High-Bitrate Fallback",
                                        subtitle = "320 kbps AAC fallback ahead of YouTube",
                                        checked = settings.jioSaavnUpgrade,
                                        onCheckedChange = actions::onToggleJioSaavn,
                                    )
                                    val reorderableCount = (musicOrder.size - 1).coerceAtLeast(0)
                                    musicOrder.forEachIndexed { idx, provider ->
                                        val isPinnedLast = provider == PINNED_MUSIC_FALLBACK
                                        SectionPriorityRow(
                                            title = provider,
                                            subtitle = if (isPinnedLast) "Pinned fallback · Priority ${idx + 1}" else "Priority ${idx + 1}",
                                            canMoveUp = !isPinnedLast && idx > 0,
                                            canMoveDown = !isPinnedLast && idx < reorderableCount - 1,
                                            onMoveUp = {
                                                val next = musicOrder.moveItem(idx, idx - 1)
                                                musicOrder = next
                                                saveOrderList(prefs, KEY_MUSIC_ORDER, next)
                                            },
                                            onMoveDown = {
                                                val next = musicOrder.moveItem(idx, idx + 1)
                                                musicOrder = next
                                                saveOrderList(prefs, KEY_MUSIC_ORDER, next)
                                            },
                                        )
                                    }
                                }

                                AppleCupertinoSection(title = "LYRICS SOURCE PRIORITY") {
                                    var enabledRank = 0
                                    visibleLyricsOrder.forEachIndexed { idx, provider ->
                                        val isApplePrimary = appleConnected && provider == APPLE_MUSIC_SOURCE
                                        val isEnabled = isApplePrimary || provider !in lyricsDisabled
                                        val subtitle = when {
                                            isApplePrimary -> "Official Apple synced lyrics & translations"
                                            isEnabled -> {
                                                enabledRank += 1
                                                "Priority $enabledRank"
                                            }
                                            else -> "Disabled"
                                        }
                                        if (isApplePrimary) {
                                            enabledRank = 1
                                        }
                                        val minReorderIndex = if (appleConnected) 1 else 0
                                        SectionPriorityRow(
                                            title = provider,
                                            subtitle = subtitle,
                                            canMoveUp = !isApplePrimary && idx > minReorderIndex,
                                            canMoveDown = !isApplePrimary && idx < visibleLyricsOrder.lastIndex,
                                            onMoveUp = {
                                                val baseIdx = lyricsOrder.indexOf(provider)
                                                val targetProvider = visibleLyricsOrder[idx - 1]
                                                val targetIdx = lyricsOrder.indexOf(targetProvider)
                                                if (baseIdx >= 0 && targetIdx >= 0) {
                                                    val next = lyricsOrder.moveItem(baseIdx, targetIdx)
                                                    lyricsOrder = next
                                                    saveOrderList(prefs, KEY_LYRICS_ORDER, next)
                                                }
                                            },
                                            onMoveDown = {
                                                val baseIdx = lyricsOrder.indexOf(provider)
                                                val targetProvider = visibleLyricsOrder[idx + 1]
                                                val targetIdx = lyricsOrder.indexOf(targetProvider)
                                                if (baseIdx >= 0 && targetIdx >= 0) {
                                                    val next = lyricsOrder.moveItem(baseIdx, targetIdx)
                                                    lyricsOrder = next
                                                    saveOrderList(prefs, KEY_LYRICS_ORDER, next)
                                                }
                                            },
                                            toggleChecked = if (isApplePrimary) null else isEnabled,
                                            onToggleChange = if (isApplePrimary) {
                                                null
                                            } else {
                                                { checked ->
                                                    val next = if (checked) lyricsDisabled - provider else lyricsDisabled + provider
                                                    lyricsDisabled = next
                                                    saveDisabledSet(prefs, KEY_LYRICS_DISABLED, next)
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            AppleSettingsPage.ARTWORK_MOTION -> {
                                AppleCupertinoSection(title = "ALBUM ART & MOTION COVERS") {
                                    if (onToggleBackgroundMotion != null) {
                                        SectionToggleItem(
                                            title = "Background Motion",
                                            subtitle = "Subtle animated artwork backdrop in Now Playing",
                                            checked = backgroundMotionEnabled,
                                            onCheckedChange = onToggleBackgroundMotion,
                                        )
                                    }
                                    SectionToggleItem(
                                        title = "Apple Music Catalog Match & Motion Art",
                                        subtitle = "Match tracks for high-res covers and animated posters",
                                        checked = settings.appleMusicCrossMatch,
                                        onCheckedChange = actions::onToggleAppleMusicCrossMatch,
                                    )
                                    SectionSegmentedQualityItem(
                                        label = "Wi-Fi Motion Quality",
                                        selectedKey = motionWifiQuality,
                                        options = MotionQualityOptions,
                                        colors = segmentedColors,
                                        onSelect = { next ->
                                            motionWifiQuality = next
                                            prefs?.edit()?.putString(KEY_MOTION_WIFI_QUALITY, next)?.apply()
                                        },
                                    )
                                    SectionSegmentedQualityItem(
                                        label = "Cellular Motion Quality",
                                        selectedKey = motionCellularQuality,
                                        options = MotionQualityOptions,
                                        colors = segmentedColors,
                                        onSelect = { next ->
                                            motionCellularQuality = next
                                            prefs?.edit()?.putString(KEY_MOTION_CELLULAR_QUALITY, next)?.apply()
                                        },
                                    )
                                    visibleMotionOrder.forEachIndexed { idx, provider ->
                                        val isApplePrimary = appleConnected && provider == APPLE_MUSIC_SOURCE
                                        val minReorderIndex = if (appleConnected) 1 else 0
                                        SectionPriorityRow(
                                            title = provider,
                                            subtitle = if (isApplePrimary) "Official Apple motion artwork · Priority 1" else "Priority ${idx + 1}",
                                            canMoveUp = !isApplePrimary && idx > minReorderIndex,
                                            canMoveDown = !isApplePrimary && idx < visibleMotionOrder.lastIndex,
                                            onMoveUp = {
                                                val baseIdx = motionOrder.indexOf(provider)
                                                val targetProvider = visibleMotionOrder[idx - 1]
                                                val targetIdx = motionOrder.indexOf(targetProvider)
                                                if (baseIdx >= 0 && targetIdx >= 0) {
                                                    val next = motionOrder.moveItem(baseIdx, targetIdx)
                                                    motionOrder = next
                                                    saveOrderList(prefs, KEY_MOTION_ORDER, next)
                                                }
                                            },
                                            onMoveDown = {
                                                val baseIdx = motionOrder.indexOf(provider)
                                                val targetProvider = visibleMotionOrder[idx + 1]
                                                val targetIdx = motionOrder.indexOf(targetProvider)
                                                if (baseIdx >= 0 && targetIdx >= 0) {
                                                    val next = motionOrder.moveItem(baseIdx, targetIdx)
                                                    motionOrder = next
                                                    saveOrderList(prefs, KEY_MOTION_ORDER, next)
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            AppleSettingsPage.SOURCE_HEALTH -> {
                                AppleCupertinoSection(title = "SOURCE HEALTH & FAILOVER") {
                                    if (healthRows.isEmpty()) {
                                        SectionItem(
                                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        ) {
                                            Text(
                                                text = "All configured sources idle — health metrics populate as tracks resolve.",
                                                color = ApplePalette.VibrancySecondary,
                                                fontSize = 13.sp,
                                            )
                                        }
                                    } else {
                                        healthRows.forEach { row ->
                                            SectionItem(
                                                paddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                            ) {
                                                Column {
                                                    Text(
                                                        text = row.displayName,
                                                        color = Color.White,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                    Text(
                                                        text = buildString {
                                                            append(row.state)
                                                            if (row.lastLatencyMs > 0L) append(" · ${row.lastLatencyMs} ms")
                                                            if (row.inCooldown) append(" · Cooldown")
                                                        },
                                                        color = if (row.inCooldown) ApplePalette.BrandRedOnPill else ApplePalette.VibrancySecondary,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    SectionItem(
                                        paddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        CupertinoButton(
                                            onClick = { actions.onResetCircuitBreakers() },
                                            size = CupertinoButtonSize.Regular,
                                            colors = CupertinoButtonDefaults.grayButtonColors(
                                                contentColor = ApplePalette.BrandRedOnPill,
                                                containerColor = ApplePalette.SolidPillDark,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize(),
                                        ) {
                                            Text(
                                                text = "Reset Source Circuit-Breakers",
                                                color = ApplePalette.BrandRedOnPill,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            // Left-edge swipe-back gesture strip (pops sub-page or closes Settings)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(28.dp)
                    .pointerInput(currentPage) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onDragEnd = {
                                if (totalDrag > 90f) handleBack()
                                totalDrag = 0f
                            },
                            onDragCancel = { totalDrag = 0f },
                        ) { _, dragAmount ->
                            if (dragAmount > 0f) totalDrag += dragAmount
                        }
                    }
            )
        }
    }

    verifyLosslessProvider?.let { provider ->
        LosslessVerifyDialog(
            provider = provider,
            onDone = { verifyLosslessProvider = null },
        )
    }
    if (showYouTubeLogin) {
        YouTubeLoginDialog(
            onCookieCaptured = { cookie ->
                settingsScope.launch { prefsRepo.setYtCookie(cookie) }
                showYouTubeLogin = false
            },
            onDismiss = { showYouTubeLogin = false },
        )
    }
}

@OptIn(ExperimentalCupertinoApi::class)
@Composable
private fun SectionScope.SectionNavigationRow(
    title: String,
    detail: String,
    onClick: () -> Unit,
) {
    SectionItem(
        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = CupertinoIcons.Outlined.ChevronForward,
                    contentDescription = null,
                    tint = ApplePalette.VibrancyTertiary,
                    modifier = Modifier.size(15.dp),
                )
            }
        },
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalCupertinoApi::class)
@Composable
private fun SectionScope.SectionAccountVerifyRow(
    title: String,
    verified: Boolean,
    verifiedDetail: String,
    unverifiedDetail: String,
    onAction: () -> Unit,
) {
    SectionItem(
        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        trailingContent = {
            CupertinoButton(
                onClick = onAction,
                size = CupertinoButtonSize.Small,
                colors = CupertinoButtonDefaults.plainButtonColors(
                    contentColor = if (verified) ApplePalette.VibrancySecondary else ApplePalette.BrandRedOnPill,
                ),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Text(
                    text = if (verified) "Re-verify" else "Sign In",
                    color = if (verified) ApplePalette.VibrancySecondary else ApplePalette.BrandRedOnPill,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (verified) verifiedDetail else unverifiedDetail,
                color = if (verified) Color(0xFF34C759) else ApplePalette.VibrancySecondary,
                fontSize = 12.sp,
            )
        }
    }
}

@OptIn(ExperimentalCupertinoApi::class)
@Composable
private fun SectionScope.SectionSegmentedQualityItem(
    label: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    colors: com.slapps.cupertino.CupertinoSegmentedControlColors,
    onSelect: (String) -> Unit,
) {
    val selectedIndex = options.indexOfFirst { (key, _) ->
        selectedKey.equals(key, ignoreCase = true)
    }.coerceAtLeast(0)
    SectionItem(
        paddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            CupertinoSegmentedControl(
                selectedTabIndex = selectedIndex,
                colors = colors,
                paddingValues = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                options.forEachIndexed { idx, (key, title) ->
                    val isTabSelected = idx == selectedIndex
                    CupertinoSegmentedControlTab(
                        isSelected = isTabSelected,
                        onClick = { onSelect(key) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics {
                                selected = isTabSelected
                                contentDescription = "$label: $title"
                            },
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalCupertinoApi::class)
@Composable
private fun SectionScope.SectionPriorityRow(
    title: String,
    subtitle: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    toggleChecked: Boolean? = null,
    onToggleChange: ((Boolean) -> Unit)? = null,
) {
    SectionItem(
        paddingValues = PaddingValues(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                if (canMoveUp) {
                    IconButton(
                        onClick = onMoveUp,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Move $title up" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
                if (canMoveDown) {
                    IconButton(
                        onClick = onMoveDown,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Move $title down" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
                if (toggleChecked != null && onToggleChange != null) {
                    AppleCupertinoSwitch(
                        checked = toggleChecked,
                        onCheckedChange = onToggleChange,
                        wrapInTheme = false,
                        modifier = Modifier.semantics { contentDescription = title },
                    )
                }
            }
        },
    ) {
        Column(modifier = Modifier.padding(end = 8.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = ApplePalette.VibrancySecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleHoldPlayAudioSheet(
    settings: AppleSettingsSnapshot,
    actions: AppleBridgeActions,
    onDismiss: () -> Unit,
) {
    val selectedTimerIndex = HoldPlaySleepTimers.indexOfFirst { (mode, _) ->
        settings.sleepTimerMode.equals(mode, ignoreCase = true)
    }.coerceAtLeast(0)
    val selectedSpeedIndex = HoldPlaySpeeds.indexOfFirst { spd ->
        kotlin.math.abs(settings.playbackSpeed - spd) < 0.02f
    }.coerceAtLeast(0)
    val selectedPitchIndex = HoldPlayPitches.indexOfFirst { p ->
        kotlin.math.abs(settings.playbackPitch - p) < 0.02f
    }.coerceAtLeast(0)

    CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
        val segmentedColors = CupertinoSegmentedControlDefaults.colors(
            containerColor = ApplePalette.SolidPillDark,
            indicatorColor = AppleSegmentedIndicatorNeutral,
            contentColor = Color.White,
            separatorColor = AppleSegmentedSeparator,
        )
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            containerColor = ApplePalette.SolidPillElevated,
            contentColor = Color.White,
            shape = CupertinoBottomSheetDefaults.shape,
            dragHandle = {
                CupertinoBottomSheetDefaults.DragHandle(
                    color = ApplePalette.VibrancyTertiary,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Quick Audio Controls",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    CupertinoButton(
                        onClick = onDismiss,
                        size = CupertinoButtonSize.Small,
                        colors = CupertinoButtonDefaults.plainButtonColors(
                            contentColor = ApplePalette.BrandRedOnPill,
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = "Done",
                            color = ApplePalette.BrandRedOnPill,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                AppleCupertinoSection(title = "SLEEP TIMER") {
                    SectionItem(
                        paddingValues = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        CupertinoSegmentedControl(
                            selectedTabIndex = selectedTimerIndex,
                            colors = segmentedColors,
                            paddingValues = PaddingValues(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            HoldPlaySleepTimers.forEachIndexed { idx, (mode, shortLabel) ->
                                val isTabSelected = idx == selectedTimerIndex
                                CupertinoSegmentedControlTab(
                                    isSelected = isTabSelected,
                                    onClick = { actions.onSetSleepTimer(mode) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics {
                                            selected = isTabSelected
                                            contentDescription = "Sleep timer: $mode"
                                        },
                                ) {
                                    Text(
                                        text = shortLabel,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                AppleCupertinoSection(title = "SPEED") {
                    SectionItem(
                        paddingValues = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        CupertinoSegmentedControl(
                            selectedTabIndex = selectedSpeedIndex,
                            colors = segmentedColors,
                            paddingValues = PaddingValues(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            HoldPlaySpeeds.forEachIndexed { idx, spd ->
                                val isTabSelected = idx == selectedSpeedIndex
                                CupertinoSegmentedControlTab(
                                    isSelected = isTabSelected,
                                    onClick = { actions.onSetSpeedPitch(spd, settings.playbackPitch) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics {
                                            selected = isTabSelected
                                            contentDescription = "Playback speed ${spd}x"
                                        },
                                ) {
                                    Text(
                                        text = "${spd}x",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                AppleCupertinoSection(title = "PITCH") {
                    SectionItem(
                        paddingValues = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        CupertinoSegmentedControl(
                            selectedTabIndex = selectedPitchIndex,
                            colors = segmentedColors,
                            paddingValues = PaddingValues(0.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            HoldPlayPitches.forEachIndexed { idx, p ->
                                val isTabSelected = idx == selectedPitchIndex
                                CupertinoSegmentedControlTab(
                                    isSelected = isTabSelected,
                                    onClick = { actions.onSetSpeedPitch(settings.playbackSpeed, p) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .semantics {
                                            selected = isTabSelected
                                            contentDescription = "Playback pitch ${p}x"
                                        },
                                ) {
                                    Text(
                                        text = "${p}x",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                AppleCupertinoSection(title = "LYRICS SOURCE FOR THIS SONG") {
                    val songLyricsOptions = listOf(
                        null to "Automatic",
                        "LyricsPlus" to "LyricsPlus",
                        "Apple TTML" to "Apple Music TTML",
                        "PaxSenix" to "PaxSenix",
                        "Musixmatch" to "Musixmatch",
                        "LRCLIB" to "LRCLIB",
                        "YouTube Music" to "YouTube Music",
                        "Genius" to "Genius",
                    )
                    songLyricsOptions.forEach { (providerKey, displayLabel) ->
                        val isCurrent = (providerKey == null && settings.activeLyricsSource.isBlank()) ||
                            (providerKey != null && settings.activeLyricsSource.equals(providerKey, ignoreCase = true))
                        SectionItem(
                            modifier = Modifier
                                .clickable(role = Role.RadioButton) {
                                    actions.onSelectLyricsProviderForTrack(providerKey)
                                }
                                .semantics { selected = isCurrent },
                            paddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            trailingContent = {
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = ApplePalette.BrandRedOnPill,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = displayLabel,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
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

@OptIn(ExperimentalCupertinoApi::class)
@Composable
internal fun AppleCupertinoSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable SectionScope.() -> Unit,
) {
    val sectionState = remember { SectionState(initiallyCollapsed = false, canCollapse = false) }
    CupertinoSection(
        modifier = modifier,
        style = SectionStyle.InsetGrouped,
        state = sectionState,
        color = ApplePalette.DarkSurface,
        contentPadding = PaddingValues(0.dp),
        dividerPadding = PaddingValues(start = 16.dp),
        title = {
            Text(
                text = title,
                color = ApplePalette.VibrancySecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
        },
        content = content,
    )
}

@OptIn(ExperimentalCupertinoApi::class)
@Composable
internal fun SectionScope.SectionToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SectionItem(
        paddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        trailingContent = {
            AppleCupertinoSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                wrapInTheme = false,
                modifier = Modifier.semantics { contentDescription = title },
            )
        },
    ) {
        Column(modifier = Modifier.padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = ApplePalette.VibrancySecondary,
                fontSize = 12.sp,
            )
        }
    }
}

/** Hoisted dark Cupertino color scheme (zero per-recomposition allocation). */
internal val AppleCupertinoDarkColorScheme = darkColorScheme(accent = ApplePalette.BrandRed)

/** iOS HIG dark-mode unchecked switch track (systemFill, ~32% #787880 — high contrast on #1C1C1E). */
private val AppleCupertinoSwitchUncheckedTrack = Color(0x52787880)

/**
 * Shared Compose Cupertino switch with >=48dp touch target and deduplicated drag callbacks
 * (guards against upstream CupertinoSwitch emitting repeated identical values during thumb drag).
 */
@Composable
internal fun AppleCupertinoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    wrapInTheme: Boolean = true,
) {
    val switchContent: @Composable () -> Unit = {
        CupertinoSwitch(
            checked = checked,
            onCheckedChange = { next -> if (next != checked) onCheckedChange(next) },
            colors = CupertinoSwitchDefaults.colors(
                thumbColor = Color.White,
                checkedTrackColor = ApplePalette.BrandRed,
                uncheckedTrackColor = AppleCupertinoSwitchUncheckedTrack,
            ),
            modifier = modifier.minimumInteractiveComponentSize(),
        )
    }
    if (wrapInTheme) {
        CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme, content = switchContent)
    } else {
        switchContent()
    }
}
