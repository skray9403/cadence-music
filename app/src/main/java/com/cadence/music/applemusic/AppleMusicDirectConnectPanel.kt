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
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
    val state by manager.state.collectAsState()
    val playbackError by manager.playbackError.collectAsState()
    val widevineReport by manager.widevineReport.collectAsState()
    val context = LocalContext.current
    var showLogin by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(manager) { manager.restoreIfConfigured() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Apple Music · Direct",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            "No Apple Developer account, private signing key, Wrapper or Docker server. Cadence reads the media-user-token from your Apple Music web session.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (val connection = state) {
            AppleMusicDirectState.NotConfigured,
            AppleMusicDirectState.NeedsAuthorization -> {
                Button(
                    onClick = { showLogin = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Connect Apple Music") }
                Text(
                    "Sign in on music.apple.com inside Apple's own web page. Cadence stores only the media-user-token cookie, encrypted with Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AppleMusicDirectState.Connecting,
            AppleMusicDirectState.Authorizing -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LoadingIndicator(modifier = Modifier.size(28.dp))
                    Text(
                        if (connection == AppleMusicDirectState.Connecting) {
                            "Validating Apple Music web session…"
                        } else {
                            "Waiting for Apple Music authorization…"
                        },
                    )
                }
            }

            is AppleMusicDirectState.Connected -> {
                Text(
                    "Connected" + (connection.storefront?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    when (connection.subscriptionActive) {
                        true -> "Apple Music subscription active"
                        false -> "Apple Music account found, but no active subscription was reported"
                        null -> "Apple Music account session validated"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!connection.playbackAuthorized) {
                    Button(
                        onClick = { scope.launch { manager.authorize() } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Enable protected playback") }
                    Text(
                        "Apple handles protected playback in Android System WebView. The first playback authorization may open Apple's sign-in sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "Protected playback is authorized · " + widevineReport.summaryLine(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                playbackError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Your encrypted session stays saved across app updates. Copy the token if you ever want to restore it on a fresh install without creating a new Apple login.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Text(if (copiedNotice) "Token copied" else "Copy session token")
                    }
                    TextButton(onClick = { scope.launch { manager.disconnect() } }) {
                        Text("Disconnect")
                    }
                }
            }

            is AppleMusicDirectState.Failed -> {
                Text(connection.message, color = MaterialTheme.colorScheme.error)
                Button(
                    onClick = { showLogin = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Sign in again") }
                TextButton(onClick = { scope.launch { manager.disconnect() } }) {
                    Text("Clear saved session")
                }
            }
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
                            settings.loadsImagesAutomatically = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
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
                        "Waiting for media-user-token cookie…"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (detectedCookie != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pastedToken,
                    onValueChange = { pastedToken = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paste media-user-token (optional)") },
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
