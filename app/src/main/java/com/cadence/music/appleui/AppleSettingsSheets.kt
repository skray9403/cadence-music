package com.cadence.music.appleui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleSettingsSnapshot
import com.cadence.music.applebridge.SourceHealthUiRow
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

private val HoldPlaySleepTimers = listOf(
    "Off" to "Off",
    "15 min" to "15m",
    "30 min" to "30m",
    "45 min" to "45m",
    "End of Track" to "Track",
)
private val HoldPlaySpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
private val HoldPlayPitches = listOf(0.85f, 0.95f, 1.0f, 1.05f, 1.15f)

/** High-contrast Apple crimson for white 12sp segmented indicator text (>= 5.4:1 WCAG AA). */
private val AppleSegmentedIndicatorRed = Color(0xFFC8142B)
private val AppleSegmentedSeparator = Color(0x3DFFFFFF)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCupertinoApi::class)
@Composable
fun AppleSourcesAndQualitySheet(
    settings: AppleSettingsSnapshot,
    healthRows: List<SourceHealthUiRow>,
    actions: AppleBridgeActions,
    onDismiss: () -> Unit,
) {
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
                        text = "Sources & Audio Quality",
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

                AppleCupertinoSection(title = "AUDIO OUTPUT") {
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

                AppleCupertinoSection(title = "LOSSLESS ROUTING") {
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
                }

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
            indicatorColor = AppleSegmentedIndicatorRed,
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

                AppleCupertinoSection(title = "PLAYBACK") {
                    SectionToggleItem(
                        title = "Skip Silence",
                        subtitle = "Automatically skip silent passages",
                        checked = settings.skipSilence,
                        onCheckedChange = actions::onToggleSkipSilence,
                    )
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
