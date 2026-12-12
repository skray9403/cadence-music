package com.cadence.music.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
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
import com.cadence.music.applemusic.AppleMusicDirectConnectPanel
import com.cadence.music.applemusic.AppleMusicDirectSessionManager
import com.cadence.music.audio.dsp.CadenceDspConfig
import com.cadence.music.audio.dsp.DspRackCard
import com.cadence.music.auth.YouTubeLoginDialog
import com.cadence.music.model.PlayerUiState
import kotlin.math.roundToInt

private val SettingsCardBg = Color(0xFF16161A)
private val ActiveGreen = Color(0xFF30D158)

@Composable
fun SettingsScreen(
    uiState: PlayerUiState,
    appleMusicManager: AppleMusicDirectSessionManager,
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding + 20.dp,
            start = 18.dp,
            end = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        containerColor = SettingsCardBg,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = "Account, catalog matching, blur & USB audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
            }
        }

        // YouTube Music Account
        item(key = "ytAccount") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SettingsCardBg,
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
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (uiState.isYtLoggedIn) {
                                    uiState.ytAccountHandle ?: "Personalized library, playlists & recommendations active"
                                } else {
                                    "Sign in to sync your YouTube Music library & recommendations"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (uiState.isYtLoggedIn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onYouTubeSignOut) {
                                Text("Sign Out", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        Button(
                            onClick = { showLoginDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White,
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

        // Apple Music direct MusicKit connection
        item(key = "appleMusicAccount") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SettingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppleMusicDirectConnectPanel(
                    manager = appleMusicManager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
        }

        // Now Playing Blur Radius Slider
        item(key = "blurControl") {
            val pct = (prefs.nowPlayingBlurStrength * 100f).roundToInt()
            val pxApprox = (360f * prefs.nowPlayingBlurStrength).roundToInt()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SettingsCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Now Playing Blur Radius",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            Text(
                                text = "$pct% (~${pxApprox}px behind controls)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }
                        TextButton(onClick = { onSelectBlurStrength(0.085f) }) {
                            Text("Reset", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Slider(
                        value = prefs.nowPlayingBlurStrength.coerceIn(0.02f, 0.22f),
                        onValueChange = onSelectBlurStrength,
                        valueRange = 0.02f..0.22f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Apple Music Catalog Cross-Matching
        item(key = "appleCrossMatch") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SettingsCardBg,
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
                                text = "Apple Music Cross-Matching",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            Text(
                                text = "Upgrades YouTube tracks with square 1200px Apple Music artwork & clean metadata",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = prefs.appleMusicCrossMatch,
                        onCheckedChange = onToggleAppleMusicCrossMatch,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                        ),
                    )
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
                    "No USB DAC attached · UAC1/UAC2 & Bit-Perfect ready"
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SettingsCardBg,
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
                                tint = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) ActiveGreen else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Direct USB Audio (UAC)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (usb.isBitPerfectActive || usb.uacExclusiveClaimed) ActiveGreen else Color.White.copy(alpha = 0.6f),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = prefs.usbDirectAudio,
                            onCheckedChange = onToggleUsbDirectAudio,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }
                    if (usb.uacDeviceDetected && !usb.uacExclusiveClaimed && prefs.usbDirectAudio) {
                        Button(
                            onClick = onRequestUsbPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.12f),
                                contentColor = Color.White,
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
    }
}
