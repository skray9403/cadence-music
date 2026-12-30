package com.cadence.music

import android.Manifest
import android.content.Intent
import android.widget.Toast
import com.cadence.music.recognition.RecognitionTileService
import com.cadence.music.recognition.SongRecognitionManager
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
import com.cadence.music.applebridge.rememberAppleBackendBridge
import com.cadence.music.v710ui.V710SpecPureRoot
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

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) triggerSongRecognition()
        else Toast.makeText(this, "Microphone permission required to recognize songs", Toast.LENGTH_SHORT).show()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        if (!uri.scheme.equals("https", ignoreCase = true)) return
        val host = uri.host?.lowercase() ?: return
        if (host !in ALLOWED_DEEP_LINK_HOSTS) return
        viewModel.importPlaylistFromUrl(uri.toString())
        Toast.makeText(this, "Opening link in Cadence…", Toast.LENGTH_SHORT).show()
    }

    private fun handleRecognizeIntent(intent: Intent?) {
        if (intent?.action != RecognitionTileService.ACTION_RECOGNIZE_SONG) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            triggerSongRecognition()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun triggerSongRecognition() {
        Toast.makeText(this, "Listening for song…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val match = SongRecognitionManager.listenAndIdentify()
            if (match != null) {
                Toast.makeText(this@MainActivity, "Found: ${match.title} — ${match.artist}", Toast.LENGTH_SHORT).show()
                viewModel.playRecognizedSong(match.title, match.artist)
            } else {
                Toast.makeText(this@MainActivity, "Could not identify song", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRecognizeIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private companion object {
        val ALLOWED_DEEP_LINK_HOSTS = setOf(
            "music.youtube.com",
            "www.youtube.com",
            "youtube.com",
            "youtu.be",
            "open.spotify.com",
            "music.apple.com",
        )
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
        handleRecognizeIntent(intent)
        handleDeepLinkIntent(intent)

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
                    val (appleBridgeState, appleBridgeActions) = rememberAppleBackendBridge(
                        viewModel = viewModel,
                        context = this@MainActivity,
                    )
                    V710SpecPureRoot(
                        bridgeState = appleBridgeState,
                        bridgeActions = appleBridgeActions,
                        dynamicPrimary = if (activeTrack != null) activePalette.top else null,
                        dynamicSecondary = if (activeTrack != null) activePalette.tint else null,
                        isExpandedWidth = isExpandedWidth,
                        isTabletop = isTabletop,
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
