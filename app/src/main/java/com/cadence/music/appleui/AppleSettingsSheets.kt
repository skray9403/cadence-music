package com.cadence.music.appleui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.slapps.cupertino.CupertinoSwitch
import com.slapps.cupertino.CupertinoSwitchDefaults
import com.slapps.cupertino.theme.CupertinoTheme
import com.slapps.cupertino.theme.darkColorScheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleSettingsSnapshot
import com.cadence.music.applebridge.SourceHealthUiRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleSourcesAndQualitySheet(
    settings: AppleSettingsSnapshot,
    healthRows: List<SourceHealthUiRow>,
    actions: AppleBridgeActions,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ApplePalette.SolidPillElevated,
        contentColor = Color.White,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sources & Audio Quality",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Done",
                    color = ApplePalette.BrandRed,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            SheetSectionCard(title = "AUDIO OUTPUT") {
                SheetToggleRow(
                    title = "Bit-Perfect USB DAC",
                    subtitle = settings.bitPerfectStatusLabel,
                    checked = settings.usbDirectAudio,
                    onCheckedChange = actions::onToggleUsbDirectAudio,
                )
                SheetToggleRow(
                    title = "Skip Silence",
                    subtitle = "Trim dead air between tracks",
                    checked = settings.skipSilence,
                    onCheckedChange = actions::onToggleSkipSilence,
                )
            }

            SheetSectionCard(title = "LOSSLESS ROUTING") {
                SheetToggleRow(
                    title = "Wait for Best Source",
                    subtitle = "Hold up to 12s for lossless instead of starting lossy",
                    checked = settings.waitForBestSource,
                    onCheckedChange = actions::onToggleWaitForBestSource,
                )
                SheetToggleRow(
                    title = "Prefer Online Lossless on Wi-Fi",
                    subtitle = "Stream FLAC/Hi-Res over lower-bitrate offline downloads",
                    checked = settings.preferOnlineLosslessOverDownloads,
                    onCheckedChange = actions::onTogglePreferOnlineLossless,
                )
                SheetToggleRow(
                    title = "Tidal Lossless",
                    subtitle = "Use signed-in Tidal lossless tier",
                    checked = settings.tidalLosslessEnabled,
                    onCheckedChange = actions::onToggleTidal,
                )
                SheetToggleRow(
                    title = "Qobuz Lossless",
                    subtitle = "Use signed-in Qobuz Hi-Res tier",
                    checked = settings.qobuzLosslessEnabled,
                    onCheckedChange = actions::onToggleQobuz,
                )
                SheetToggleRow(
                    title = "JioSaavn High-Bitrate Fallback",
                    subtitle = "320 kbps AAC fallback ahead of YouTube",
                    checked = settings.jioSaavnUpgrade,
                    onCheckedChange = actions::onToggleJioSaavn,
                )
            }

            SheetSectionCard(title = "SOURCE HEALTH & FAILOVER") {
                if (healthRows.isEmpty()) {
                    Text(
                        text = "All configured sources idle — health metrics populate as tracks resolve.",
                        color = ApplePalette.VibrancySecondary,
                        fontSize = 13.sp,
                    )
                } else {
                    healthRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.displayName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = buildString {
                                        append(row.state)
                                        if (row.lastLatencyMs > 0L) append(" · ${row.lastLatencyMs} ms")
                                        if (row.inCooldown) append(" · Cooldown")
                                    },
                                    color = if (row.inCooldown) ApplePalette.BrandRed else ApplePalette.VibrancySecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ApplePalette.SolidPillDark)
                        .border(0.5.dp, ApplePalette.SpecularBorder, RoundedCornerShape(12.dp))
                        .clickable { actions.onResetCircuitBreakers() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Reset Source Circuit-Breakers",
                        color = ApplePalette.BrandRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppleHoldPlayAudioSheet(
    settings: AppleSettingsSnapshot,
    actions: AppleBridgeActions,
    onDismiss: () -> Unit,
) {
    val timers = listOf("Off", "15 min", "30 min", "45 min", "End of Track")
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val pitches = listOf(0.85f, 0.95f, 1.0f, 1.05f, 1.15f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ApplePalette.SolidPillElevated,
        contentColor = Color.White,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Quick Audio Controls", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Done",
                    color = ApplePalette.BrandRed,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp),
                )
            }

            SheetSectionCard(title = "SLEEP TIMER") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    timers.forEach { mode ->
                        val active = settings.sleepTimerMode.equals(mode, ignoreCase = true)
                        OptionPill(
                            label = mode,
                            selected = active,
                            onClick = { actions.onSetSleepTimer(mode) },
                        )
                    }
                }
            }

            SheetSectionCard(title = "SPEED") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    speeds.forEach { spd ->
                        val active = kotlin.math.abs(settings.playbackSpeed - spd) < 0.02f
                        OptionPill(
                            label = "${spd}x",
                            selected = active,
                            onClick = { actions.onSetSpeedPitch(spd, settings.playbackPitch) },
                        )
                    }
                }
            }

            SheetSectionCard(title = "PITCH") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pitches.forEach { p ->
                        val active = kotlin.math.abs(settings.playbackPitch - p) < 0.02f
                        OptionPill(
                            label = "${p}x",
                            selected = active,
                            onClick = { actions.onSetSpeedPitch(settings.playbackSpeed, p) },
                        )
                    }
                }
            }

            SheetToggleRow(
                title = "Skip Silence",
                subtitle = "Automatically skip silent passages",
                checked = settings.skipSilence,
                onCheckedChange = actions::onToggleSkipSilence,
            )
        }
    }
}

@Composable
private fun SheetSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ApplePalette.DarkSurface)
            .border(0.5.dp, ApplePalette.SpecularBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            color = ApplePalette.VibrancySecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        )
        content()
    }
}

@Composable
private fun SheetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = ApplePalette.VibrancySecondary, fontSize = 12.sp)
        }
        AppleCupertinoSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ApplePalette.BrandRed else ApplePalette.SolidPillDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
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
) {
    CupertinoTheme(colorScheme = AppleCupertinoDarkColorScheme) {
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
}
