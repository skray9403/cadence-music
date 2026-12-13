package com.cadence.music.ui.screens

import androidx.compose.ui.platform.LocalContext
import com.cadence.music.download.LocalMusicDlActions
import com.cadence.music.ui.theme.tactilePress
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cadence.music.audio.dsp.CadenceDspConfig
import com.cadence.music.audio.dsp.DspRackCard
import com.cadence.music.auth.YouTubeLoginDialog
import androidx.compose.foundation.clickable
import androidx.compose.material3.OutlinedTextField
import com.cadence.music.model.AppThemeMode
import com.cadence.music.model.PlayerUiState
import kotlin.math.roundToInt

private val SettingsCardBg = Color(0xFF16161A)
private val ActiveGreen = Color(0xFF30D158)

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
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }

    if (showLoginDialog) {
        YouTubeLoginDialog(
            onCookieCaptured = { cookie ->
                showLoginDialog = false
                onYouTubeSignIn(cookie)
            },
            onDismiss = { showLoginDialog = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding + 20.dp,
            start = 18.dp,
            end = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "settingsHeader") {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalIconButton(
                    onClick = onBack,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // YouTube Music Account
        item(key = "ytAccount") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!uiState.ytAccountAvatar.isNullOrBlank()) {
                            AsyncImage(
                                model = uiState.ytAccountAvatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.isYtLoggedIn) {
                                    uiState.ytAccountName ?: "YouTube Music Connected"
                                } else {
                                    "YouTube Music Account"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (uiState.isYtLoggedIn) {
                                    uiState.ytAccountHandle ?: "Library & recommendations synced"
                                } else {
                                    "Sign in to sync your library"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (uiState.isYtLoggedIn) {
                            FilledTonalButton(
                                onClick = onYouTubeSignOut,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Sign out", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (!uiState.isYtLoggedIn) {
                        Button(
                            onClick = { showLoginDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Sign in with YouTube Music", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Apple Music Library Sync (Bring Your Own media-user-token)
        item(key = "appleMusicAccount") {
            var tokenInput by rememberSaveable(prefs.appleMusicToken) { mutableStateOf(prefs.appleMusicToken) }
            val connected = prefs.appleMusicToken.isNotBlank()
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Apple Music library",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (connected) "Token saved · playlists synced to Library" else "Paste your media-user-token to sync playlists",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (connected) {
                            FilledTonalButton(
                                onClick = {
                                    tokenInput = ""
                                    onSaveAppleMusicToken("")
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Remove", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (!connected) {
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            placeholder = { Text("Paste media-user-token cookie") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            FilledTonalButton(
                                onClick = { if (tokenInput.isNotBlank()) onSaveAppleMusicToken(tokenInput) },
                                enabled = tokenInput.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Connect & sync", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Theme Mode Picker (System / Light / Dark / AMOLED)
        item(key = "themeModeCard") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Appearance",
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
        item(key = "displayCatalogGroup") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
        item(key = "dspRack") {
            DspRackCard(
                config = dspConfig,
                isUsbBitPerfectActive = uiState.usbAudio.isBitPerfectActive,
                onUpdate = onUpdateDspConfig,
            )
        }

        // Direct USB Audio (UAC & Bit-Perfect DAC)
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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                tint = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) ActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    color = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) ActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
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
        item(key = "playbackEngineCard") {
            val musicDl = LocalMusicDlActions.current
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto-download on play (musicdl)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Stream instantly and save offline with art & .lrc", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.autoDownloadOnPlay, onCheckedChange = musicDl.onToggleAutoDownloadOnPlay)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Save to Music/Cadence", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Export audio to Music/Cadence & .lrc/art to Downloads/Cadence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.exportDownloadsToMusicFolder, onCheckedChange = musicDl.onToggleExportToMusicFolder)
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
                }
            }
        }

        // Playlist URL Importer (Spotify / Apple Music / YouTube Music)
        item(key = "playlistImportCard") {
            var importUrl by rememberSaveable { mutableStateOf("") }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Import Playlist by URL",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Paste a Spotify, Apple Music, or YouTube Music playlist link to match & queue with Apple artwork.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = { importUrl = it },
                        placeholder = { Text("https://music.apple.com/... or Spotify link") },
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
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Import", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item(key = "nectarCastPairing") {
            val nl = uiState.nectarLink
            var pairInput by rememberSaveable { mutableStateOf("") }
            var pairFeedback by rememberSaveable { mutableStateOf<String?>(null) }
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "NectarCast Pairing",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Pair devices once so they always appear in Cast & Android Sound Output across Wi-Fi LAN, Bluetooth, and Mobile Data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect over mobile data",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Allow paired devices to connect via remote relay when off Wi-Fi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = nl.mobileDataEnabled,
                            onCheckedChange = { enabled ->
                                com.cadence.music.playback.CadencePlaybackBridge.onNectarSetMobileDataEnabled?.invoke(enabled)
                            },
                        )
                    }

                    if (nl.localPairingUri.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = nl.localPairingUri,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(nl.localPairingUri))
                                    pairFeedback = "Copied this phone's pairing link"
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Copy", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = pairInput,
                        onValueChange = { pairInput = it },
                        placeholder = { Text("Paste nectar://... link or host:port") },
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
                            text = pairFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                val err = com.cadence.music.playback.CadencePlaybackBridge.onNectarPairUri?.invoke(pairInput)
                                if (err == null) {
                                    pairInput = ""
                                    pairFeedback = "Device paired and saved"
                                } else {
                                    pairFeedback = err
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Pair", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (nl.pairedDevices.isNotEmpty()) {
                        Text(
                            text = "Paired Devices (${nl.pairedDevices.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        nl.pairedDevices.forEach { dev ->
                            val paths = buildList {
                                if (dev.lanHost.isNotBlank() && dev.lanPort > 0) add("LAN")
                                if (dev.btAddress.isNotBlank()) add("BT")
                                if (dev.relayEndpoint.isNotBlank()) add("Mobile Data")
                            }.joinToString(" · ").ifBlank { "Saved" }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${dev.platform.label} · $paths",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        com.cadence.music.playback.CadencePlaybackBridge.onNectarUnpairDevice?.invoke(dev.deviceId)
                                        pairFeedback = "Unpaired ${dev.displayName}"
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Unpair", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0.0f to MaterialTheme.colorScheme.surface,
                    0.72f to MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    1.0f to Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .height(8.dp),
    )
    }
}
