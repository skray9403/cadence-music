package com.cadence.music

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cadence.music.appleui.AppleMusicFluidRoot

/**
 * Pure UI/UX entry point for the Apple Music 1:1 Fluid & Adaptive Compose branch.
 * No backend injection, playback services, or runtime permissions required.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            AppleMusicFluidRoot()
        }
    }
}
