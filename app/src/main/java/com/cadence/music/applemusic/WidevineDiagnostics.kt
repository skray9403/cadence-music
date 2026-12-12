package com.cadence.music.applemusic

import android.content.Context
import android.media.MediaDrm
import android.os.Build
import androidx.media3.common.C
import android.webkit.WebView

data class WidevineDeviceReport(
    val supported: Boolean,
    val securityLevel: String,
    val widevineVersion: String,
    val maxHdcpLevel: String,
    val webViewVersion: String,
    val webViewEmeReady: Boolean?,
) {
    fun summaryLine(): String {
        val drmPart = if (supported) "Widevine $securityLevel ($widevineVersion)" else "Widevine unavailable"
        val emePart = when (webViewEmeReady) {
            true -> "EME OK"
            false -> "EME blocked"
            null -> "EME pending"
        }
        return "$drmPart · WebView $webViewVersion · $emePart"
    }
}

object WidevineDiagnostics {
    fun probeDevice(context: Context, webViewEmeReady: Boolean? = null): WidevineDeviceReport {
        val webViewVersion = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WebView.getCurrentWebViewPackage()?.versionName ?: "unknown" else "legacy"
        }.getOrDefault("unknown")

        if (!MediaDrm.isCryptoSchemeSupported(C.WIDEVINE_UUID)) {
            return WidevineDeviceReport(
                supported = false,
                securityLevel = "None",
                widevineVersion = "n/a",
                maxHdcpLevel = "n/a",
                webViewVersion = webViewVersion,
                webViewEmeReady = webViewEmeReady,
            )
        }

        return runCatching {
            val drm = MediaDrm(C.WIDEVINE_UUID)
            try {
                val secLevel = runCatching { drm.getPropertyString("securityLevel") }.getOrDefault("Unknown")
                val version = runCatching { drm.getPropertyString(MediaDrm.PROPERTY_VERSION) }.getOrDefault("?")
                val maxHdcp = runCatching { drm.getPropertyString("maxHdcpLevel") }.getOrDefault("?")
                WidevineDeviceReport(
                    supported = true,
                    securityLevel = secLevel,
                    widevineVersion = version,
                    maxHdcpLevel = maxHdcp,
                    webViewVersion = webViewVersion,
                    webViewEmeReady = webViewEmeReady,
                )
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    drm.close()
                } else {
                    @Suppress("DEPRECATION")
                    drm.release()
                }
            }
        }.getOrElse {
            WidevineDeviceReport(
                supported = false,
                securityLevel = "Error",
                widevineVersion = it.message ?: "probe failed",
                maxHdcpLevel = "n/a",
                webViewVersion = webViewVersion,
                webViewEmeReady = webViewEmeReady,
            )
        }
    }
}
