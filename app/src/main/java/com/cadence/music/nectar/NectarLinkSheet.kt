package com.cadence.music.nectar

import com.cadence.music.ui.theme.tactilePress
import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SegmentSurface = Color.White.copy(alpha = 0.10f)
private val ActiveSegmentSurface = Color.White.copy(alpha = 0.22f)

private fun segmentShape(index: Int, total: Int): RoundedCornerShape {
    val outer = 20.dp
    val inner = 6.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun NectarLinkInlinePanel(
    state: NectarLinkUiState,
    onSelectPeer: (NectarPeer) -> Unit,
    onReturnToPhone: () -> Unit,
    onRescan: () -> Unit,
    onManualConnect: (String) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val onAccentColor = if (accentColor.luminance() > 0.36f) Color(0xFF141418) else Color.White
    val context = LocalContext.current
    var manualHostPort by remember { mutableStateOf("") }
    var showManualIp by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!state.isScanning && state.localEndpoint.isBlank()) {
            onRescan()
        }
    }

    // Total rows in the segmented output group:
    // Row 0 = This Phone & Bluetooth, Rows 1..N = discovered peers (or 1 compact status row when empty)
    val peerRowCount = if (state.peers.isEmpty()) 1 else state.peers.size
    val totalSegments = 1 + peerRowCount
    val phoneActive = state.activePeer == null

    LazyColumn(
        modifier = modifier.fillMaxWidth().heightIn(max = 420.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "nl_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Output & NectarLink",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                letterSpacing = (-0.35).sp,
                            ),
                            color = Color.White,
                        )
                        if (state.isScanning) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (state.localEndpoint.isNotBlank()) {
                        Text(
                            text = "${state.deviceName} · ${state.localEndpoint}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color.White.copy(alpha = 0.56f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = onRescan,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Rescan devices",
                        tint = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
        }

        state.lastError?.let { err ->
            item(key = "nl_err") {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        item(key = "nl_segmented_outputs") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Segment 0: This Phone & Bluetooth
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(segmentShape(0, totalSegments))
                        .background(if (phoneActive) ActiveSegmentSurface else SegmentSurface)
                        .tactilePress(pressedScale = 0.97f).clickable {
                            if (!phoneActive) {
                                onReturnToPhone()
                            } else {
                                openSystemMediaOutputSwitcher(context)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speaker,
                        contentDescription = null,
                        tint = if (phoneActive) accentColor else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "This phone & Bluetooth",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (phoneActive) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (phoneActive) "Active · Tap to switch audio device" else "Switch playback here",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (phoneActive) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active output",
                                tint = onAccentColor,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Segments 1..N: Nearby NectarLink peers or compact 1-line empty state
                if (state.peers.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(segmentShape(1, totalSegments))
                            .background(SegmentSurface)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (state.isScanning) "Scanning Wi-Fi for nearby devices…" else "No nearby devices found · Open NectarLink on the same Wi-Fi network",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    state.peers.forEachIndexed { idx, peer ->
                        val isActive = state.activePeer?.deviceId == peer.deviceId
                        val isTransferring = state.transferringDeviceId == peer.deviceId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(segmentShape(idx + 1, totalSegments))
                                .background(if (isActive) ActiveSegmentSurface else SegmentSurface)
                                .tactilePress(pressedScale = 0.97f).clickable { onSelectPeer(peer) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = when (peer.platform) {
                                    NectarPlatform.ANDROID -> Icons.Rounded.PhoneAndroid
                                    NectarPlatform.WINDOWS, NectarPlatform.LINUX -> Icons.Rounded.Computer
                                    NectarPlatform.TIZEN -> Icons.Rounded.Tv
                                    NectarPlatform.UNKNOWN -> Icons.Rounded.Devices
                                },
                                contentDescription = null,
                                tint = if (isActive) accentColor else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.displayName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${peer.transportLabel} · ${peer.host}:${peer.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.60f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            when {
                                isTransferring -> CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                isActive -> Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(accentColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Active output",
                                        tint = onAccentColor,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action chips: Android System Audio Output Switcher + Connect by IP
        if (state.activePeer != null) {
            item(key = "nl_remote_volume") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speaker,
                        contentDescription = "Cast volume",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                    androidx.compose.material3.Slider(
                        value = state.remoteVolume,
                        onValueChange = { v ->
                            com.cadence.music.playback.CadencePlaybackBridge.onRemoteSetVolume?.invoke(v)
                        },
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(state.remoteVolume * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }

        item(key = "nl_manual_toggle") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SegmentSurface)
                            .tactilePress(pressedScale = 0.97f)
                            .clickable { openSystemMediaOutputSwitcher(context) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speaker,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Audio devices",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (showManualIp) ActiveSegmentSurface else SegmentSurface)
                            .tactilePress(pressedScale = 0.97f).clickable { showManualIp = !showManualIp }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lan,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Connect by IP",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showManualIp,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SegmentSurface)
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (manualHostPort.isEmpty()) {
                                Text(
                                    text = "192.168.1.42:41234",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.42f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = manualHostPort,
                                onValueChange = { manualHostPort = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                cursorBrush = SolidColor(accentColor),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor)
                                .tactilePress(pressedScale = 0.97f).clickable {
                                    if (manualHostPort.isNotBlank()) {
                                        onManualConnect(manualHostPort.trim())
                                        manualHostPort = ""
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Link",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = onAccentColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openSystemMediaOutputSwitcher(context: Context) {
    val shown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching { MediaRouter2.getInstance(context).showSystemOutputSwitcher() }.getOrDefault(false)
    } else {
        false
    }
    if (!shown) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
