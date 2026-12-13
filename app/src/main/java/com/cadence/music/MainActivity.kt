package com.cadence.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.cadence.music.playback.PlayerViewModel
import com.cadence.music.ui.CadenceRoot
import androidx.compose.ui.graphics.Color
import com.cadence.music.ui.components.rememberPearArtworkPaletteTarget
import com.cadence.music.ui.theme.CadenceTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels()

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }

        val permission = requiredAudioPermission()
        val hasPerm = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionResult(hasPerm)
        if (intent?.getBooleanExtra("cadence.benchmark.seed_500", false) == true) {
            viewModel.seedBenchmarkCatalog()
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val adaptiveInfo = currentWindowAdaptiveInfo()
            val isExpandedWidth = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED

            var isTabletop by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                WindowInfoTracker.getOrCreate(this@MainActivity)
                    .windowLayoutInfo(this@MainActivity)
                    .collect { info ->
                        isTabletop = info.displayFeatures
                            .filterIsInstance<FoldingFeature>()
                            .any {
                                it.state == FoldingFeature.State.HALF_OPENED &&
                                    it.orientation == FoldingFeature.Orientation.HORIZONTAL
                            }
                    }
            }

            val activeTrack = uiState.currentTrack
            val activePalette = rememberPearArtworkPaletteTarget(activeTrack?.artUri, activeTrack?.paletteKey ?: "cobalt")
            val dynamicSeed = if (activeTrack != null) {
                if (activePalette.tint != Color.White) activePalette.tint else activePalette.top
            } else null

            CadenceTheme(
                themeMode = uiState.preferences.themeMode,
                accentSeed = dynamicSeed,
            ) {
                CadenceRoot(
                    uiState = uiState,
                    viewModel = viewModel,
                    isExpandedWidth = isExpandedWidth,
                    isTabletop = isTabletop,
                    onRequestAudioPermission = { audioPermissionLauncher.launch(requiredAudioPermission()) }
                )
            }
        }
    }

    private fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
}
