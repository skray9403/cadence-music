package com.cadence.music.v710ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.appleui.AppleVectorIcons

/**
 * Pure-Compose iOS Cupertino Switch (zero boxy Material Switch).
 */
@Composable
fun V710CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colors: V710ColorScheme,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.keyBlue else colors.separator.copy(alpha = 0.7f),
        animationSpec = tween(V710Motion.ActivityFadeInMs, easing = V710Motion.FastOutSlowInEasing),
        label = "cupertino_switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = tween(V710Motion.ActivityFadeInMs, easing = V710Motion.FastOutSlowInEasing),
        label = "cupertino_switch_thumb",
    )

    Box(
        modifier = modifier
            .width(46.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                V710Haptics.scrubTick(view)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Full-Screen iOS Grouped Inset Settings Screen wiring ALL 13+ AppleBridgeActions callbacks:
 * - Audio Quality (Wi-Fi / Cellular segmented pickers, Seamless Upgrade, Prefer Online Lossless, Wait for Best Source, USB Direct Audio)
 * - Sources & Cross-Match (Apple Music Cross-Match, Tidal, Qobuz, JioSaavn, Source Health rows, Reset Circuit Breakers)
 * - Playback & Timer (Skip Silence, Sleep Timer, Playback Speed, Lyrics Source)
 */
@Composable
fun V710SettingsSheet(
    state: AppleBridgeUiState,
    actions: AppleBridgeActions,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val settings = state.settings
    val qualityOptions = remember { listOf("HIGH", "LOSSLESS", "HI_RES") }
    val sleepOptions = remember { listOf("Off", "15m", "30m", "45m", "60m", "End of Track") }
    val speedOptions = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f) }
    val lyricsOptions = remember { listOf("Auto" to null, "Apple" to "apple", "LRCLIB" to "lrclib") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Apple Music 7.1.0 Settings Top Bar: circular frosted back button + centered title
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        V710Haptics.scrubTick(view)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xCC242426) else Color(0xEEF2F2F7))
                        .border(V710Dimens.MaterialStroke, colors.materialStroke, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppleVectorIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "Settings",
                style = V710Typography.BodyLarge,
                color = colors.labelPrimary,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        HorizontalDivider(thickness = V710Dimens.HairlineDivider, color = colors.separator.copy(alpha = 0.6f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. Audio Quality Section
            item(key = "sec_audio") {
                V710InsetGroup(title = "AUDIO QUALITY", colors = colors) {
                    V710SettingsChipPickerRow(
                        label = "Wi-Fi Streaming",
                        options = qualityOptions,
                        selected = settings.wifiAudioQuality,
                        colors = colors,
                        onSelect = actions::onSetWifiAudioQuality,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsChipPickerRow(
                        label = "Cellular Streaming",
                        options = qualityOptions,
                        selected = settings.cellularAudioQuality,
                        colors = colors,
                        onSelect = actions::onSetCellularAudioQuality,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "USB Direct Audio",
                        subtitle = settings.bitPerfectStatusLabel,
                        checked = settings.usbDirectAudio,
                        colors = colors,
                        onCheckedChange = actions::onToggleUsbDirectAudio,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "Seamless Quality Upgrade",
                        subtitle = "Upgrade stream when lossless resolves",
                        checked = settings.seamlessQualityUpgrade,
                        colors = colors,
                        onCheckedChange = actions::onToggleSeamlessQualityUpgrade,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "Prefer Online Lossless Over Downloads",
                        subtitle = "Stream FLAC on Wi-Fi even if cached locally",
                        checked = settings.preferOnlineLosslessOverDownloads,
                        colors = colors,
                        onCheckedChange = actions::onTogglePreferOnlineLossless,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "Wait for Best Source",
                        subtitle = "Hold playback until highest quality responds",
                        checked = settings.waitForBestSource,
                        colors = colors,
                        onCheckedChange = actions::onToggleWaitForBestSource,
                    )
                }
            }

            // 2. Streaming Sources & Cross-Match Section
            item(key = "sec_sources") {
                V710InsetGroup(title = "SOURCES & CROSS-MATCH", colors = colors) {
                    V710SettingsToggleRow(
                        title = "Apple Music Cross-Match",
                        subtitle = "Match catalog tracks to lossless mirrors",
                        checked = settings.appleMusicCrossMatch,
                        colors = colors,
                        onCheckedChange = actions::onToggleAppleMusicCrossMatch,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "Tidal Lossless",
                        subtitle = "Enable Tidal FLAC/Hi-Res mirror",
                        checked = settings.tidalLosslessEnabled,
                        colors = colors,
                        onCheckedChange = actions::onToggleTidal,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "Qobuz Lossless",
                        subtitle = "Enable Qobuz Studio Hi-Res mirror",
                        checked = settings.qobuzLosslessEnabled,
                        colors = colors,
                        onCheckedChange = actions::onToggleQobuz,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsToggleRow(
                        title = "JioSaavn 320kbps Upgrade",
                        subtitle = "Use JioSaavn high-bitrate fallback",
                        checked = settings.jioSaavnUpgrade,
                        colors = colors,
                        onCheckedChange = actions::onToggleJioSaavn,
                    )
                }
            }

            // 3. Playback, Sleep Timer & Lyrics Section
            item(key = "sec_playback") {
                V710InsetGroup(title = "PLAYBACK & LYRICS", colors = colors) {
                    V710SettingsToggleRow(
                        title = "Skip Silence",
                        subtitle = "Trim quiet intros and outros automatically",
                        checked = settings.skipSilence,
                        colors = colors,
                        onCheckedChange = actions::onToggleSkipSilence,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsChipPickerRow(
                        label = "Sleep Timer",
                        options = sleepOptions,
                        selected = settings.sleepTimerMode,
                        colors = colors,
                        onSelect = actions::onSetSleepTimer,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsChipPickerRow(
                        label = "Playback Speed",
                        options = speedOptions.map { "${it}x" },
                        selected = "${settings.playbackSpeed}x",
                        colors = colors,
                        onSelect = { label ->
                            val speed = label.removeSuffix("x").toFloatOrNull() ?: 1.0f
                            actions.onSetSpeedPitch(speed, settings.playbackPitch)
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    V710SettingsChipPickerRow(
                        label = "Lyrics Provider",
                        options = lyricsOptions.map { it.first },
                        selected = when (settings.activeLyricsSource.lowercase()) {
                            "apple", "apple music" -> "Apple"
                            "lrclib" -> "LRCLIB"
                            else -> "Auto"
                        },
                        colors = colors,
                        onSelect = { chosen ->
                            val value = lyricsOptions.firstOrNull { it.first == chosen }?.second
                            actions.onSelectLyricsProviderForTrack(value)
                        },
                    )
                }
            }

            // 4. Source Health & Diagnostics
            item(key = "sec_health") {
                V710InsetGroup(title = "SOURCE HEALTH", colors = colors) {
                    if (state.sourceHealthRows.isEmpty()) {
                        Text(
                            text = "All streaming providers healthy.",
                            style = V710Typography.RowSubtitle,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    } else {
                        state.sourceHealthRows.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = V710Dimens.SettingsRowPaddingHoriz, vertical = V710Dimens.SettingsRowPaddingVert),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.displayName,
                                        style = V710Typography.BodyMedium,
                                        color = colors.labelPrimary,
                                    )
                                    Text(
                                        text = row.lastError ?: "${row.state} • ${row.lastLatencyMs}ms",
                                        style = V710Typography.Timestamp,
                                        color = if (row.inCooldown) colors.systemRed else colors.labelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (row.inCooldown) colors.systemRed else colors.keyBlue),
                                )
                            }
                            if (idx < state.sourceHealthRows.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 16.dp),
                                    thickness = V710Dimens.HairlineDivider,
                                    color = colors.separator.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = V710Dimens.HairlineDivider,
                        color = colors.separator.copy(alpha = 0.5f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                V710Haptics.confirm(view)
                                actions.onResetCircuitBreakers()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = colors.systemRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Reset Source Circuit Breakers",
                            style = V710Typography.BodyMedium,
                            color = colors.systemRed,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V710InsetGroup(
    title: String,
    colors: V710ColorScheme,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = V710Fonts.InterSemiBold,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 0.6.sp,
            color = colors.labelSecondary,
            modifier = Modifier.padding(start = V710Dimens.SettingsRowPaddingHoriz, bottom = 6.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(V710Dimens.RadiusXl))
                .background(colors.backgroundLayer1),
            content = content,
        )
    }
}

@Composable
private fun V710SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    colors: V710ColorScheme,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = V710Dimens.SettingsRowPaddingHoriz, vertical = V710Dimens.SettingsRowPaddingVert),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = V710Typography.BodyMedium,
                color = colors.labelPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = V710Typography.Timestamp,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        V710CupertinoSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = colors,
        )
    }
}

@Composable
private fun V710SettingsChipPickerRow(
    label: String,
    options: List<String>,
    selected: String,
    colors: V710ColorScheme,
    onSelect: (String) -> Unit,
) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = V710Dimens.SettingsRowPaddingHoriz, vertical = V710Dimens.SettingsRowPaddingVert),
    ) {
        Text(
            text = label,
            style = V710Typography.BodyMedium,
            color = colors.labelPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { opt ->
                val isSelected = opt.equals(selected, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(V710Dimens.RadiusM))
                        .background(if (isSelected) colors.accentRed else colors.tertiaryBackground)
                        .clickable {
                            V710Haptics.scrubTick(view)
                            onSelect(opt)
                        }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = opt.replace("_", " "),
                        style = V710Typography.NavLabel,
                        color = if (isSelected) Color.White else colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Icon-rich Apple Music Track Action Sheet (reachable from every `...` button app-wide).
 */
@Composable
fun V710TrackActionSheet(
    track: AppleTrack,
    isFavorite: Boolean,
    colors: V710ColorScheme,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onStartRadio: () -> Unit,
    onDownload: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val view = LocalView.current
    val sheetShape = RoundedCornerShape(topStart = V710Dimens.RadiusXxl, topEnd = V710Dimens.RadiusXxl)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(colors.secondaryBackground)
                .border(V710Dimens.MaterialStroke, colors.materialStroke, sheetShape)
                .clickable(enabled = false) {}
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = V710Dimens.SettingsRowPaddingHoriz, vertical = V710Dimens.SettingsRowPaddingVert),
        ) {
            // Top drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.labelTertiary.copy(alpha = 0.55f)),
            )
            Spacer(Modifier.height(14.dp))

            // Track Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                V710Artwork(
                    artUrl = track.artUrl,
                    artRes = track.artRes,
                    contentDescription = track.title,
                    cornerRadius = V710Dimens.RadiusM,
                    decodeSizePx = 192,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = V710Typography.BodyLarge,
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.artist}${if (track.album.isNotBlank()) " — ${track.album}" else ""}",
                        style = V710Typography.RowSubtitle,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick 3-tile Apple Music Action Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                V710QuickActionTile(
                    icon = Icons.Rounded.QueuePlayNext,
                    label = "Play Next",
                    tint = colors.swipePlayNext,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        V710Haptics.confirm(view)
                        onPlayNext()
                        onDismiss()
                    },
                )
                V710QuickActionTile(
                    icon = if (isFavorite) AppleVectorIcons.StarFilled else AppleVectorIcons.StarOutline,
                    label = if (isFavorite) "Favorited" else "Favorite",
                    tint = colors.accentRed,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        V710Haptics.confirm(view)
                        onToggleFavorite()
                        onDismiss()
                    },
                )
                V710QuickActionTile(
                    icon = Icons.Rounded.Download,
                    label = "Download",
                    tint = colors.swipeDownload,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        V710Haptics.confirm(view)
                        onDownload()
                        onDismiss()
                    },
                )
            }

            Spacer(Modifier.height(14.dp))

            // Grouped Inset Menu Rows with Icons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(V710Dimens.ActionSheetRadius))
                    .background(colors.tertiaryBackground),
            ) {
                V710ActionSheetRow(
                    icon = Icons.Rounded.Album,
                    label = "Go to Album",
                    tint = colors.labelPrimary,
                    colors = colors,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        onOpenAlbum()
                        onDismiss()
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = V710Dimens.HairlineDivider,
                    color = colors.separator.copy(alpha = 0.5f),
                )
                V710ActionSheetRow(
                    icon = Icons.Rounded.Person,
                    label = "Go to Artist",
                    tint = colors.labelPrimary,
                    colors = colors,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        onOpenArtist()
                        onDismiss()
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = V710Dimens.HairlineDivider,
                    color = colors.separator.copy(alpha = 0.5f),
                )
                V710ActionSheetRow(
                    icon = Icons.Rounded.Radio,
                    label = "Create Station",
                    tint = colors.labelPrimary,
                    colors = colors,
                    onClick = {
                        V710Haptics.confirm(view)
                        onStartRadio()
                        onDismiss()
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    thickness = V710Dimens.HairlineDivider,
                    color = colors.separator.copy(alpha = 0.5f),
                )
                V710ActionSheetRow(
                    icon = Icons.Rounded.Tune,
                    label = "Audio & Playback Settings",
                    tint = colors.keyBlue,
                    colors = colors,
                    onClick = {
                        V710Haptics.scrubTick(view)
                        onDismiss()
                        onOpenSettings()
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun V710QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    colors: V710ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(V710Dimens.RadiusL))
            .background(colors.tertiaryBackground)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = V710Typography.NavLabel,
            color = colors.labelPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun V710ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    colors: V710ColorScheme,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = V710Typography.BodyLarge,
            color = tint,
        )
    }
}
