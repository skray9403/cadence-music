package com.cadence.music.audio.dsp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DspRackCard(
    config: CadenceDspConfig,
    isUsbBitPerfectActive: Boolean,
    onUpdate: (CadenceDspConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var showGeq by remember { mutableStateOf(false) }
    var showAutoEqDialog by remember { mutableStateOf(false) }

    val cs = MaterialTheme.colorScheme
    val accent = cs.primary
    val cardBg = cs.surfaceContainerLow
    val onCard = cs.onSurface
    val muted = cs.onSurfaceVariant
    val activeGreen = Color(0xFF34C759)

    val autoBypassed = config.enabled && config.bypassOnBitPerfectUsb && isUsbBitPerfectActive
    val statusText = when {
        !config.enabled -> "Off"
        autoBypassed -> "Auto-bypassed · Bit-Perfect USB DAC active"
        else -> buildString {
            append("Active · 64-bit Biquad")
            if (config.activePeqCount > 0) append(" · ${config.activePeqCount} PEQ")
            if (config.clarityEnabled) append(" · Clarity")
            if (config.crossfeedEnabled) append(" · BS2B")
            if (config.equalLoudnessEnabled) append(" · ISO 226")
            append(String.format(Locale.US, " · Preamp %.1f dB", config.effectivePreampDb()))
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (config.enabled && !autoBypassed) accent else muted,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Audio effects",
                            style = MaterialTheme.typography.titleMedium,
                            color = onCard,
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                autoBypassed -> activeGreen
                                config.enabled -> accent
                                else -> muted
                            },
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = muted,
                    modifier = Modifier.padding(end = 6.dp),
                )
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { on ->
                        onUpdate(config.copy(enabled = on))
                        if (on) expanded = true
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = cs.onPrimary,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = onCard.copy(alpha = 0.7f),
                        uncheckedTrackColor = onCard.copy(alpha = 0.16f),
                    ),
                )
            }

            AnimatedVisibility(visible = expanded) {
            Box(modifier = Modifier.graphicsLayer { alpha = if (config.enabled) 1f else 0.45f }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Quick Presets Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PresetChip("Flat", accent, cs.surfaceContainerHigh, onCard) {
                            onUpdate(
                                config.copy(
                                    enabled = true,
                                    bassDb = 0f,
                                    trebleDb = 0f,
                                    clarityEnabled = false,
                                    crossfeedEnabled = false,
                                    equalLoudnessEnabled = false,
                                    graphicBandsDb = List(9) { 0f },
                                )
                            )
                        }
                        PresetChip("Clarity & air", accent, cs.surfaceContainerHigh, onCard) {
                            onUpdate(
                                config.copy(
                                    enabled = true,
                                    bassDb = 1.5f,
                                    trebleDb = 1.0f,
                                    clarityEnabled = true,
                                    clarityStrength = 0.55f,
                                    crossfeedEnabled = true,
                                    crossfeedStrength = 0.35f,
                                )
                            )
                        }
                        PresetChip("Warm bass", accent, cs.surfaceContainerHigh, onCard) {
                            onUpdate(
                                config.copy(
                                    enabled = true,
                                    bassDb = 4.0f,
                                    trebleDb = -0.5f,
                                    clarityEnabled = false,
                                    equalLoudnessEnabled = false,
                                )
                            )
                        }
                        PresetChip("Late night", accent, cs.surfaceContainerHigh, onCard) {
                            onUpdate(
                                config.copy(
                                    enabled = true,
                                    equalLoudnessEnabled = true,
                                    equalLoudnessStrength = 0.75f,
                                    crossfeedEnabled = true,
                                    crossfeedStrength = 0.45f,
                                )
                            )
                        }
                    }

                    // Bass & Treble Shelves
                    DspSliderRow(
                        label = "Bass Shelf (95 Hz)",
                        valueText = String.format(Locale.US, "%+.1f dB", config.bassDb),
                        value = config.bassDb,
                        range = -9f..9f,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChange = { onUpdate(config.copy(bassDb = (it * 2f).roundToInt() / 2f)) },
                    )
                    DspSliderRow(
                        label = "Treble Shelf (8 kHz)",
                        valueText = String.format(Locale.US, "%+.1f dB", config.trebleDb),
                        value = config.trebleDb,
                        range = -9f..9f,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChange = { onUpdate(config.copy(trebleDb = (it * 2f).roundToInt() / 2f)) },
                    )

                    // Lossy Stream Clarity & Air (Cider Adrenaline equivalent)
                    DspToggleRow(
                        title = "Clarity & air",
                        subtitle = "Enhances vocal presence and detail",
                        checked = config.clarityEnabled,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(clarityEnabled = it)) },
                    )
                    if (config.clarityEnabled) {
                        DspSliderRow(
                            label = "Clarity Amount",
                            valueText = "${(config.clarityStrength * 100).roundToInt()}%",
                            value = config.clarityStrength,
                            range = 0.1f..1f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(clarityStrength = it)) },
                        )
                    }

                    // BS2B Stereo Crossfeed
                    DspToggleRow(
                        title = "BS2B Stereo Crossfeed",
                        subtitle = "Blends left and right channels for natural headphone staging",
                        checked = config.crossfeedEnabled,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(crossfeedEnabled = it)) },
                    )
                    if (config.crossfeedEnabled) {
                        DspSliderRow(
                            label = "Crossfeed Width",
                            valueText = "${(config.crossfeedStrength * 100).roundToInt()}%",
                            value = config.crossfeedStrength,
                            range = 0.1f..1f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(crossfeedStrength = it)) },
                        )
                    }

                    // ISO 226:2003 Equal-Loudness Contour
                    DspToggleRow(
                        title = "ISO 226 Equal Loudness",
                        subtitle = "Balances bass and treble at low volume",
                        checked = config.equalLoudnessEnabled,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(equalLoudnessEnabled = it)) },
                    )
                    if (config.equalLoudnessEnabled) {
                        DspSliderRow(
                            label = "Contour Strength",
                            valueText = "${(config.equalLoudnessStrength * 100).roundToInt()}%",
                            value = config.equalLoudnessStrength,
                            range = 0.1f..1f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(equalLoudnessStrength = it)) },
                        )
                    }

                    // 64-Bit Schroeder Algorithmic Reverb
                    DspToggleRow(
                        title = "Algorithmic Reverb",
                        subtitle = "64-bit studio room tank (${config.reverbPreset.label} · ${(config.reverbMix * 100).roundToInt()}% wet)",
                        checked = config.reverbEnabled,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(reverbEnabled = it)) },
                    )
                    if (config.reverbEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReverbPreset.entries.forEach { preset ->
                                val selected = config.reverbPreset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) accent else cs.surfaceContainerHigh)
                                        .clickable {
                                            onUpdate(
                                                config.copy(
                                                    reverbPreset = preset,
                                                    reverbDecaySec = preset.decaySec,
                                                    reverbPreDelayMs = preset.preDelayMs,
                                                    reverbDampingHz = preset.dampingHz,
                                                ),
                                            )
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) cs.onPrimary else onCard,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        DspSliderRow(
                            label = "Reverb Mix",
                            valueText = "${(config.reverbMix * 100).roundToInt()}%",
                            value = config.reverbMix,
                            range = 0.05f..0.85f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(reverbMix = it)) },
                        )
                        DspSliderRow(
                            label = "Room Decay (RT60)",
                            valueText = String.format(Locale.US, "%.1f s", config.reverbDecaySec),
                            value = config.reverbDecaySec,
                            range = 0.2f..6.0f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(reverbDecaySec = it)) },
                        )
                        DspSliderRow(
                            label = "Stereo Width",
                            valueText = "${(config.reverbWidth * 100).roundToInt()}%",
                            value = config.reverbWidth,
                            range = 0f..1f,
                            accent = accent,
                            onCard = onCard,
                            muted = muted,
                            onChange = { onUpdate(config.copy(reverbWidth = it)) },
                        )
                    }

                    // Safety & Bit-Perfect Toggles
                    DspToggleRow(
                        title = "Bypass on Bit-Perfect USB",
                        subtitle = "Zero-touch pass-through whenever Direct USB Bit-Perfect is active",
                        checked = config.bypassOnBitPerfectUsb,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(bypassOnBitPerfectUsb = it)) },
                    )
                    DspToggleRow(
                        title = "Auto Preamp & Soft Limiter",
                        subtitle = "Prevents digital clipping (${String.format(Locale.US, "%.1f dB", config.effectivePreampDb())} headroom)",
                        checked = config.autoPreampEnabled && config.limiterEnabled,
                        accent = accent,
                        onCard = onCard,
                        muted = muted,
                        onChecked = { onUpdate(config.copy(autoPreampEnabled = it, limiterEnabled = it)) },
                    )

                    // Collapsible 9-band GEQ
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surfaceContainerHigh)
                            .clickable { showGeq = !showGeq }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "9-Band Graphic EQ (63 Hz – 16 kHz)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = onCard,
                        )
                        Icon(
                            imageVector = if (showGeq) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = muted,
                        )
                    }
                    AnimatedVisibility(visible = showGeq) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CadenceDspStore.GRAPHIC_LABELS.forEachIndexed { idx, label ->
                                val db = config.graphicBandsDb.getOrElse(idx) { 0f }
                                DspSliderRow(
                                    label = "$label Hz",
                                    valueText = String.format(Locale.US, "%+.1f dB", db),
                                    value = db,
                                    range = -10f..10f,
                                    accent = accent,
                                    onCard = onCard,
                                    muted = muted,
                                    onChange = { v ->
                                        val next = config.graphicBandsDb.toMutableList()
                                        while (next.size < 9) next.add(0f)
                                        next[idx] = (v * 2f).roundToInt() / 2f
                                        onUpdate(config.copy(graphicBandsDb = next))
                                    },
                                )
                            }
                        }
                    }

                    // AutoEQ / Squiglink PEQ Import
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showAutoEqDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.surfaceContainerHigh,
                                contentColor = onCard,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.UploadFile, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = config.peqProfileName?.let { "$it (${config.activePeqCount} bands)" }
                                    ?: "Import Squiglink / AutoEQ PEQ",
                                maxLines = 1,
                            )
                        }
                        if (config.peqFilters.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onUpdate(config.copy(peqProfileName = null, peqPreampDb = 0f, peqFilters = emptyList()))
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear PEQ", tint = muted)
                            }
                        }
                    }
                }
            }
                    }
        }
    }

    if (showAutoEqDialog) {
        AutoEqImportDialog(
            onDismiss = { showAutoEqDialog = false },
            onImported = { parsed ->
                onUpdate(
                    config.copy(
                        enabled = true,
                        peqProfileName = parsed.name,
                        peqPreampDb = parsed.preampDb,
                        peqFilters = parsed.filters,
                    )
                )
                showAutoEqDialog = false
            },
        )
    }
}

@Composable
private fun PresetChip(
    label: String,
    accent: Color,
    bg: Color,
    onCard: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = onCard)
        }
    }
}

@Composable
private fun DspToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCard: Color,
    muted: Color,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = onCard)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = accent,
                uncheckedThumbColor = onCard.copy(alpha = 0.7f),
                uncheckedTrackColor = onCard.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onCard: Color,
    muted: Color,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = onCard)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = onCard,
                activeTrackColor = accent,
                inactiveTrackColor = muted.copy(alpha = 0.25f),
            ),
            modifier = Modifier.fillMaxWidth().height(32.dp),
        )
    }
}

@Composable
private fun AutoEqImportDialog(
    onDismiss: () -> Unit,
    onImported: (AutoEqParser.ParsedProfile) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Squiglink / AutoEQ PEQ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste EqualizerAPO / Squiglink Parametric EQ text (Preamp + Filter lines).",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("PEQ Text") },
                    placeholder = { Text("Preamp: -4.2 dB\nFilter 1: ON PK Fc 105 Hz Gain 3.5 dB Q 0.7") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = AutoEqParser.parse(text, name.ifBlank { "Imported AutoEQ" })
                    if (parsed != null) {
                        onImported(if (name.isNotBlank()) parsed.copy(name = name.trim()) else parsed)
                    } else {
                        error = "No valid Filter lines found (expected 'Filter 1: ON PK Fc ... Gain ... Q ...')."
                    }
                }
            ) {
                Text("Apply PEQ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
