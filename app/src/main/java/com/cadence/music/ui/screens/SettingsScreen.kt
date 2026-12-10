package com.cadence.music.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.xr.projected.ProjectedContext
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import com.cadence.music.model.CadencePreferences
import com.cadence.music.model.DockStyle
import com.cadence.music.model.MotionPreset
import com.cadence.music.model.PunchHoleMode
import com.cadence.music.model.ThemePreference
import com.cadence.music.xr.ProjectedGlassesActivity

@OptIn(ExperimentalProjectedApi::class)
@Composable
fun SettingsScreen(
    preferences: CadencePreferences,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onSelectDockStyle: (DockStyle) -> Unit,
    onSelectPunchHoleMode: (PunchHoleMode) -> Unit,
    onSelectMotionPreset: (MotionPreset) -> Unit,
    onSelectThemePreference: (ThemePreference) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectBlurStrength: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glassesConnected by remember(context, scope) {
        ProjectedContext.isProjectedDeviceConnected(context, scope.coroutineContext)
    }.collectAsStateWithLifecycle(initialValue = false)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settingsHeader") {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 14.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Appearance & Chrome", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Switch bottom dock and punch-hole live",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "blurControl") {
            val pct = (preferences.nowPlayingBlurStrength * 100f).roundToInt()
            val pxApprox = (360f * preferences.nowPlayingBlurStrength).roundToInt()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Now Playing Blur Radius",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$pct% (~${pxApprox}px behind controls)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onSelectBlurStrength(0.085f) }) {
                            Text("Reset")
                        }
                    }
                    Slider(
                        value = preferences.nowPlayingBlurStrength.coerceIn(0.02f, 0.22f),
                        onValueChange = { onSelectBlurStrength(it) },
                        valueRange = 0.02f..0.22f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "dockTitle") {
            Text(
                text = "Bottom Dock & Mini-Player (3 options)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(DockStyle.entries.size, key = { "dock_$it" }) { idx ->
            val style = DockStyle.entries[idx]
            SelectableOptionCard(
                title = style.title,
                subtitle = style.subtitle,
                selected = preferences.dockStyle == style,
                onClick = { onSelectDockStyle(style) }
            )
        }

        item(key = "punchTitle") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Camera Punch-Hole Mode (4 options)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(PunchHoleMode.entries.size, key = { "punch_$it" }) { idx ->
            val mode = PunchHoleMode.entries[idx]
            SelectableOptionCard(
                title = mode.title,
                subtitle = mode.subtitle,
                selected = preferences.punchHoleMode == mode,
                onClick = { onSelectPunchHoleMode(mode) }
            )
        }

        item(key = "motionAndTheme") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "MotionScheme & Theme",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MotionPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preferences.motionPreset == preset,
                        onClick = { onSelectMotionPreset(preset) },
                        label = { Text(preset.label) },
                        shape = CircleShape
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreference.entries.forEach { theme ->
                    FilterChip(
                        selected = preferences.themePreference == theme,
                        onClick = { onSelectThemePreference(theme) },
                        label = { Text(theme.label) },
                        shape = CircleShape
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Wallpaper Dynamic Color", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Off uses album-derived tonal palettes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.dynamicColor,
                        onCheckedChange = onToggleDynamicColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Android XR Display Glasses", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (glassesConnected) "Display glasses connected" else "Connect display glasses to project Glimmer HUD",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        enabled = glassesConnected,
                        onClick = {
                            val options = ProjectedContext.createProjectedActivityOptions(context)
                            val intent = Intent(context, ProjectedGlassesActivity::class.java)
                            context.startActivity(intent, options.toBundle())
                        }
                    ) {
                        Text("Launch on Glasses")
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
