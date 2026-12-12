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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.lifecycleScope
import com.cadence.music.applemusic.AppleMusicDirectActions
import com.cadence.music.applemusic.AppleMusicDirectSessionManager
import com.cadence.music.applemusic.LocalAppleMusicDirect
import com.cadence.music.playback.PlayerViewModel
import kotlinx.coroutines.launch
import com.cadence.music.ui.CadenceRoot
import androidx.compose.ui.graphics.Color
import com.cadence.music.ui.components.rememberPearArtworkPalette
import com.cadence.music.ui.theme.CadenceTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels()
    private lateinit var appleMusicManager: AppleMusicDirectSessionManager

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        appleMusicManager = AppleMusicDirectSessionManager(this)
        viewModel.attachAppleMusicDirectManager(appleMusicManager)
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
            val activePalette = rememberPearArtworkPalette(activeTrack?.artUri, activeTrack?.paletteKey ?: "cobalt")
            val dynamicSeed = if (activeTrack != null) {
                if (activePalette.tint != Color.White) activePalette.tint else activePalette.top
            } else null

            CadenceTheme(
                themeMode = uiState.preferences.themeMode,
                accentSeed = dynamicSeed,
            ) {
                val appleDirectActions = remember(appleMusicManager, viewModel) {
                    AppleMusicDirectActions(
                        manager = appleMusicManager,
                        onOpenPlaylist = viewModel::openAppleMusicPlaylist,
                        onPlayPlaylistTrack = viewModel::playAppleMusicLibraryTrack,
                        onRefreshLibrary = viewModel::refreshAppleMusicLibrary,
                        onClosePlaylist = viewModel::closeAppleMusicPlaylist,
                    )
                }
                CompositionLocalProvider(LocalAppleMusicDirect provides appleDirectActions) {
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
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { appleMusicManager.restoreIfConfigured() }
    }

    override fun onDestroy() {
        if (::appleMusicManager.isInitialized) appleMusicManager.dispose()
        super.onDestroy()
    }

    private fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
}
