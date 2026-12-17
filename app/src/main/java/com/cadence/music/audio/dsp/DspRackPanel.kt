package com.cadence.music.audio.dsp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    var expanded by remember { mutableStateOf(true) }
    var useTonePad by remember { mutableStateOf(true) }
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
                    // Dynamic (Tone Pad) vs Manual (Pro Rack) segmented switcher
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(true to "Dynamic", false to "Manual").forEach { (isPad, label) ->
                                val selected = useTonePad == isPad
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) accent else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { useTonePad = isPad },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) cs.onPrimary else onCard.copy(alpha = 0.78f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (useTonePad) {
                        TonePadSection(
                            config = config,
                            accent = accent,
                            surfaceBg = cs.surfaceContainerHigh,
                            onCard = onCard,
                            muted = muted,
                            onUpdate = onUpdate,
                        )
                    } else {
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


@Composable
private fun TonePadSection(
    config: CadenceDspConfig,
    accent: Color,
    surfaceBg: Color,
    onCard: Color,
    muted: Color,
    onUpdate: (CadenceDspConfig) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale = if (focused) 1.15f else 0.78f

    val tilt = remember(config.bassDb, config.trebleDb, scale) {
        ((config.trebleDb - config.bassDb) / (12f * scale)).coerceIn(-1f, 1f)
    }
    val contour = remember(config.graphicBandsDb, config.clarityEnabled, config.clarityStrength) {
        val midAvg = if (config.graphicBandsDb.size >= 6) {
            (config.graphicBandsDb[3] + config.graphicBandsDb[4] + config.graphicBandsDb[5]) / 3f
        } else 0f
        (midAvg / 5f).coerceIn(-1f, 1f)
    }

    fun applyPad(nx: Float, ny: Float, isFocused: Boolean) {
        val s = if (isFocused) 1.15f else 0.78f
        val cx = nx.coerceIn(-1f, 1f)
        val cy = ny.coerceIn(-1f, 1f)
        val newBass = (-cx * 6f * s).coerceIn(-9f, 9f)
        val newTreble = (cx * 6f * s).coerceIn(-9f, 9f)
        val midGain = (cy * 5f * s).coerceIn(-7f, 7f)
        val bands = if (config.graphicBandsDb.size == 9) {
            config.graphicBandsDb.toMutableList()
        } else {
            MutableList(9) { 0f }
        }
        bands[3] = (midGain * 0.75f).coerceIn(-9f, 9f)
        bands[4] = midGain.coerceIn(-9f, 9f)
        bands[5] = (midGain * 0.75f).coerceIn(-9f, 9f)
        onUpdate(
            config.copy(
                enabled = true,
                bassDb = newBass,
                trebleDb = newTreble,
                clarityEnabled = cy > 0.12f,
                clarityStrength = if (cy > 0.12f) (cy * 0.75f).coerceIn(0.1f, 0.85f) else config.clarityStrength,
                graphicBandsDb = bands,
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TONE",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tilt ${(tilt * 10f).roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = onCard.copy(alpha = 0.8f),
                )
                Text(
                    text = "Contour ${(contour * 10f).roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = onCard.copy(alpha = 0.8f),
                )
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier.clickable { applyPad(0f, 0f, focused) },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(surfaceBg)
                .pointerInput(focused) {
                    detectTapGestures { offset ->
                        val nx = ((offset.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = (1f - (offset.y / size.height) * 2f).coerceIn(-1f, 1f)
                        applyPad(nx, ny, focused)
                    }
                }
                .pointerInput(focused) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val pos = change.position
                        val nx = ((pos.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = (1f - (pos.y / size.height) * 2f).coerceIn(-1f, 1f)
                        applyPad(nx, ny, focused)
                    }
                },
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .semantics {
                        contentDescription = "2D tone pad. Drag left for warmer sound, right for brighter, down to scoop mids."
                    },
            ) {
                val cols = 9
                val rows = 7
                val padX = 22.dp.toPx()
                val padY = 22.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

                drawLine(
                    color = onCard.copy(alpha = 0.12f),
                    start = Offset(size.width / 2f, padY),
                    end = Offset(size.width / 2f, size.height - padY),
                    strokeWidth = 1.dp.toPx(),
                )
                drawLine(
                    color = onCard.copy(alpha = 0.12f),
                    start = Offset(padX, size.height / 2f),
                    end = Offset(size.width - padX, size.height / 2f),
                    strokeWidth = 1.dp.toPx(),
                )

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val x = padX + (c.toFloat() / (cols - 1)) * usableW
                        val y = padY + (r.toFloat() / (rows - 1)) * usableH
                        drawCircle(
                            color = onCard.copy(alpha = 0.16f),
                            radius = 1.8.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }

                val puckX = ((tilt + 1f) / 2f) * size.width
                val puckY = ((1f - contour) / 2f) * size.height
                val clampedX = puckX.coerceIn(padX, size.width - padX)
                val clampedY = puckY.coerceIn(padY, size.height - padY)
                drawCircle(
                    color = accent.copy(alpha = 0.24f),
                    radius = 22.dp.toPx(),
                    center = Offset(clampedX, clampedY),
                )
                drawCircle(
                    color = accent,
                    radius = 9.dp.toPx(),
                    center = Offset(clampedX, clampedY),
                )
            }

            Text(
                text = "Forward",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
            )
            Text(
                text = "Scooped",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            )
            Text(
                text = "Warm",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp),
            )
            Text(
                text = "Bright",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(false to "Broad", true to "Focused").forEach { (isFoc, label) ->
                val selected = focused == isFoc
                Surface(
                    shape = CircleShape,
                    color = if (selected) accent.copy(alpha = 0.20f) else surfaceBg,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable {
                            focused = isFoc
                            applyPad(tilt, contour, isFoc)
                        },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accent else onCard.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }

        Text(
            text = "Drag left for a warmer sound and right for a brighter one; down scoops the middle.",
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
    }
}
