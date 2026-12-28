package com.cadence.music.applemusic

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppleMusicDirectConnectPanel(
    manager: AppleMusicDirectSessionManager,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val state by manager.state.collectAsStateWithLifecycle()
    val playbackError by manager.playbackError.collectAsStateWithLifecycle()
    val widevineReport by manager.widevineReport.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showLogin by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(manager) { manager.restoreIfConfigured() }

    val statusText = when (val connection = state) {
        AppleMusicDirectState.NotConfigured,
        AppleMusicDirectState.NeedsAuthorization -> "Not connected"
        AppleMusicDirectState.Connecting -> "Connecting…"
        AppleMusicDirectState.Authorizing -> "Authorizing…"
        is AppleMusicDirectState.Connected -> {
            val region = connection.storefront?.uppercase()?.let { " · $it" } ?: ""
            when (connection.subscriptionActive) {
                false -> "No active subscription$region"
                else -> "Connected$region"
            }
        }
        is AppleMusicDirectState.Failed -> connection.message
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Apple Music",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state is AppleMusicDirectState.Failed) {
                        Color(0xFFFF6961)
                    } else {
                        Color(0xA6FFFFFF)
                    },
                )
            }
            when (state) {
                AppleMusicDirectState.NotConfigured,
                AppleMusicDirectState.NeedsAuthorization -> {
                    FilledTonalButton(
                        onClick = { showLogin = true },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF2C2C2E),
                            contentColor = Color.White,
                        ),
                    ) { Text("Connect") }
                }
                AppleMusicDirectState.Connecting,
                AppleMusicDirectState.Authorizing -> {
                    LoadingIndicator(modifier = Modifier.size(24.dp))
                }
                else -> {}
            }
        }

        when (val connection = state) {
            is AppleMusicDirectState.Connected -> {
                if (!connection.playbackAuthorized) {
                    Button(
                        onClick = { scope.launch { manager.authorize() } },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Enable playback") }
                }
                playbackError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            val token = manager.exportSavedMediaUserToken()
                            if (!token.isNullOrBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = ClipData.newPlainText("Apple Music session token", token).apply {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        description.extras = PersistableBundle().apply {
                                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                                        }
                                    }
                                }
                                cm?.setPrimaryClip(clip)
                                copiedNotice = true
                            }
                        },
                    ) {
                        Text(if (copiedNotice) "Copied" else "Copy token")
                    }
                    TextButton(onClick = { scope.launch { manager.disconnect() } }) {
                        Text("Disconnect")
                    }
                }
            }

            is AppleMusicDirectState.Failed -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(onClick = { scope.launch { manager.disconnect() } }) {
                        Text("Clear")
                    }
                    FilledTonalButton(
                        onClick = { showLogin = true },
                        shape = RoundedCornerShape(20.dp),
                    ) { Text("Sign in") }
                }
            }

            else -> {}
        }
    }

    if (showLogin) {
        AppleMusicCookieLoginDialog(
            onDismiss = { showLogin = false },
            onUseSession = { token ->
                showLogin = false
                scope.launch { manager.connectWithMediaUserToken(token) }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AppleMusicCookieLoginDialog(
    onDismiss: () -> Unit,
    onUseSession: (String) -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var detectedCookie by remember { mutableStateOf<String?>(null) }
    var pastedToken by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun readToken(): String? {
        val cookieHeader = CookieManager.getInstance().getCookie(MUSIC_HOME)
        return cookieHeader
            ?.split(';')
            ?.asSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("media-user-token=") }
            ?.substringAfter('=')
            ?.removeSurrounding("\"")
            ?.takeIf { it.isNotBlank() }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.webChromeClient = null
            webView?.webViewClient = WebViewClient()
            webView?.destroy()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign in to Apple Music") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Apple's own sign-in page opens below. Complete sign-in and verification there, then use this session.",
                    style = MaterialTheme.typography.bodySmall,
                )
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webView = this
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.loadsImagesAutomatically = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val uri = request.url ?: return true
                                    if (!uri.scheme.equals("https", ignoreCase = true)) return true
                                    val host = uri.host?.lowercase() ?: return true
                                    val allowed = host == "apple.com" || host.endsWith(".apple.com") ||
                                        host == "icloud.com" || host.endsWith(".icloud.com") ||
                                        host.endsWith(".mzstatic.com")
                                    return !allowed
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    CookieManager.getInstance().flush()
                                    detectedCookie = readToken()
                                }
                            }
                            loadUrl("$MUSIC_HOME/login")
                        }
                    },
                    update = { webView = it },
                )
                Text(
                    if (detectedCookie != null) {
                        "Apple Music session cookie detected."
                    } else {
                        "Waiting for Apple Music sign-in…"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (detectedCookie != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pastedToken,
                    onValueChange = { pastedToken = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paste session token (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    CookieManager.getInstance().flush()
                    val token = parseMediaUserToken(pastedToken) ?: readToken()
                    if (token.isNullOrBlank()) {
                        error = "No media-user-token cookie found. Finish Apple Music sign-in or paste the cookie value."
                    } else {
                        onUseSession(token)
                    }
                },
            ) { Text("Use this Apple Music session") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun parseMediaUserToken(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isBlank()) return null
    val fromCookieHeader = trimmed.split(';')
        .asSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith("media-user-token=") }
        ?.substringAfter('=')
    return (fromCookieHeader ?: trimmed)
        .removeSurrounding("\"")
        .takeIf { it.isNotBlank() }
}

private const val MUSIC_HOME = "https://music.apple.com"
