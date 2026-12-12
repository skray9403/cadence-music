package com.cadence.music.applemusic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cadence.music.audio.dsp.WebViewDspBridge
import com.cadence.music.audio.dsp.WebViewDspStatus
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun AppleMusicDirectConnectPanel(
    manager: AppleMusicDirectSessionManager,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val state by manager.state.collectAsState()
    val playbackError by manager.playbackError.collectAsState()
    val widevineReport by manager.widevineReport.collectAsState()
    val dspStatus by WebViewDspBridge.status.collectAsState()
    var teamId by remember { mutableStateOf("") }
    var keyId by remember { mutableStateOf("") }
    var privateKey by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(manager) { manager.restoreIfConfigured() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Apple Music · Direct")
        Text("No Wrapper or Docker server. MusicKit handles Apple sign-in and protected playback inside Android System WebView.")

        when (val connection = state) {
            AppleMusicDirectState.NotConfigured -> {
                Text("One-time developer setup")
                Text("Apple requires a signed developer token for MusicKit. Create a Media Services private key with MusicKit enabled in your Apple Developer account. Cadence signs short-lived tokens on this device.")
                OutlinedTextField(
                    value = teamId,
                    onValueChange = { teamId = it.trim().take(10); localError = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Apple Team ID") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = keyId,
                    onValueChange = { keyId = it.trim().take(10); localError = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Media Services Key ID") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = privateKey,
                    onValueChange = { privateKey = it; localError = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Private key (.p8)") },
                    visualTransformation = PasswordVisualTransformation(),
                    minLines = 3,
                    maxLines = 6,
                )
                Text("Get these from developer.apple.com/account. The .p8 key is encrypted using Android Keystore before storage.")
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                manager.saveCredentialsAndConnect(teamId, keyId, privateKey)
                            }.onSuccess {
                                privateKey = ""
                                localError = null
                            }.onFailure {
                                localError = it.message ?: "Could not configure Apple Music."
                            }
                        }
                    },
                    enabled = teamId.length == 10 && keyId.length == 10 && privateKey.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save key and continue") }
            }
            AppleMusicDirectState.Connecting,
            AppleMusicDirectState.Authorizing -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text(if (connection == AppleMusicDirectState.Connecting) "Connecting to MusicKit…" else "Waiting for Apple authorization…")
                }
            }
            AppleMusicDirectState.NeedsAuthorization -> {
                Text("Developer key configured. Connect your Apple Music account to enable library access and full playback.")
                Button(
                    onClick = { scope.launch { manager.authorize() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Authorize with Apple") }
                TextButton(onClick = { scope.launch { manager.connectSavedCredentials() } }) {
                    Text("Reconnect")
                }
            }
            is AppleMusicDirectState.Connected -> {
                Text("Connected to Apple Music" + (connection.storefront?.let { " · " + it } ?: ""))
                Text("Your Music User Token stays inside MusicKit's WebView storage.")
                Text(
                    "DRM: " + widevineReport.summaryLine(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val dspLabel = when (val st = dspStatus) {
                    is WebViewDspStatus.Active -> st.summary
                    is WebViewDspStatus.Bypassed -> "DSP: " + st.reason
                    is WebViewDspStatus.Unavailable -> "DSP unavailable: " + st.reason
                    WebViewDspStatus.Idle -> "DSP: ready (DynamicsProcessing activates during Apple playback)"
                }
                Text(
                    "Background MediaSession & Lock-Screen: active · " + dspLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                playbackError?.let {
                    Text("Playback diagnostic: " + it, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { scope.launch { manager.disconnect() } }) { Text("Disconnect") }
                    TextButton(onClick = {
                        scope.launch {
                            manager.disconnect()
                            manager.clearSavedCredentials()
                        }
                    }) { Text("Remove developer key") }
                }
            }
            is AppleMusicDirectState.Failed -> {
                Text("Apple Music setup failed: " + connection.message)
                Button(
                    onClick = { scope.launch { manager.connectSavedCredentials() } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Retry") }
                TextButton(onClick = { scope.launch { manager.clearSavedCredentials() } }) { Text("Remove saved key") }
            }
        }

        localError?.let { Text(it) }
    }
}
