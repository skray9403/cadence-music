package com.cadence.music.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cadence.music.catalog.LosslessProvider
import com.cadence.music.catalog.ZarzSession
import kotlinx.coroutines.launch

/**
 * One-time broker verification dialog for [provider] (Tidal or Qobuz).
 * Intercepts the `mornye://session-grant` callback and exchanges the grant for a signed session.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LosslessVerifyDialog(
    provider: LosslessProvider,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf<String?>(null) }
    var finishing by remember { mutableStateOf(false) }

    fun fail(message: String?) {
        Toast.makeText(context, "Couldn't verify ${provider.label}. Try again.", Toast.LENGTH_LONG).show()
        onDone()
    }

    fun isAllowedVerificationHost(candidateUrl: String?, expectedHost: String?): Boolean {
        if (candidateUrl.isNullOrBlank() || expectedHost.isNullOrBlank()) return false
        val parsed = Uri.parse(candidateUrl)
        if (!parsed.scheme.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        val base = expectedHost.lowercase()
        return host == base || host.endsWith(".$base")
    }

    LaunchedEffect(provider) {
        runCatching { provider.session.verificationUrl() }
            .onSuccess { if (it.isEmpty()) onDone() else url = it }
            .onFailure { fail(it.message) }
    }

    fun intercept(target: String, expectedHost: String?): Boolean {
        if (target.startsWith("https://", ignoreCase = true)) {
            return !isAllowedVerificationHost(target, expectedHost)
        }
        if (target.startsWith("http://", ignoreCase = true)) {
            return true
        }
        val grant = ZarzSession.grantFrom(target) ?: target.takeIf { it.startsWith("gr_") }
        if (grant != null && !finishing) {
            finishing = true
            scope.launch {
                runCatching { provider.session.completeGrant(grant) }
                    .onSuccess {
                        Toast.makeText(context, "${provider.label} verified", Toast.LENGTH_SHORT).show()
                        onDone()
                    }
                    .onFailure { fail(it.message) }
            }
        }
        return true
    }

    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    Text(
                        text = "Verify ${provider.label} Lossless",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
                    )
                    TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text("Cancel")
                    }
                }
                val current = url
                val expectedHost = remember(current) { current?.let { Uri.parse(it).host } }
                if (current == null || finishing) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.userAgentString = settings.userAgentString.replace("; wv", "")
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun postMessage(message: String) {
                                            post {
                                                if (isAllowedVerificationHost(this@apply.url, expectedHost)) {
                                                    intercept(message, expectedHost)
                                                }
                                            }
                                        }
                                    },
                                    "MornyeGrant",
                                )
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                        intercept(request.url.toString(), expectedHost)

                                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                        if (intercept(url, expectedHost)) view.stopLoading()
                                    }
                                }
                                loadUrl(current)
                            }
                        },
                        onRelease = { it.destroy() },
                    )
                }
            }
        }
    }
}
