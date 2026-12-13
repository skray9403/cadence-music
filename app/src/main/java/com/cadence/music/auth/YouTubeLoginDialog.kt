package com.cadence.music.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private const val YT_MUSIC_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginDialog(
    onCookieCaptured: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var delivered by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141416))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Sign in to YouTube Music",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(start = 8.dp),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                    )
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    WebView(context).apply {
                        cookieManager.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

                        webViewClient = object : WebViewClient() {
                            private fun isTrustedAuthUrl(rawUrl: String?): Boolean {
                                val uri = runCatching { android.net.Uri.parse(rawUrl.orEmpty()) }.getOrNull() ?: return false
                                if (!uri.scheme.equals("https", ignoreCase = true)) return false
                                val h = uri.host?.lowercase() ?: return false
                                return h == "youtube.com" || h.endsWith(".youtube.com") ||
                                    h == "google.com" || h.endsWith(".google.com") ||
                                    h == "gstatic.com" || h.endsWith(".gstatic.com") ||
                                    h == "googleapis.com" || h.endsWith(".googleapis.com")
                            }

                            private fun inspectCookies(url: String?) {
                                if (delivered) return
                                val uri = runCatching { android.net.Uri.parse(url.orEmpty()) }.getOrNull() ?: return
                                if (!uri.scheme.equals("https", ignoreCase = true)) return
                                if (!uri.host.equals("music.youtube.com", ignoreCase = true)) return
                                val cookie = cookieManager.getCookie("https://music.youtube.com").orEmpty()
                                if (cookie.contains("SAPISID=") || cookie.contains("__Secure-3PAPISID=")) {
                                    delivered = true
                                    cookieManager.flush()
                                    onCookieCaptured(cookie)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                inspectCookies(url)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val target = request?.url?.toString()
                                if (!isTrustedAuthUrl(target)) return true
                                inspectCookies(target)
                                return false
                            }
                        }
                        loadUrl(YT_MUSIC_LOGIN_URL)
                    }
                },
            )
        }
    }
}
