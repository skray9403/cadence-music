package com.cadence.music.applemusic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun AppleMusicConnectPanel(
    modifier: Modifier = Modifier,
    onConnectionChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savedUrl by rememberSaveable { mutableStateOf(AppleMusicWrapperSettings.getBaseUrl(context)) }
    var urlDraft by rememberSaveable { mutableStateOf(savedUrl) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var verificationCode by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val authRepository = remember(savedUrl) {
        AppleMusicAuthRepository(AppleMusicWrapperSettings.createClient(context))
    }
    val authState by authRepository.state.collectAsState()

    LaunchedEffect(authRepository) { authRepository.checkSession() }
    DisposableEffect(authRepository) { onDispose { authRepository.close() } }
    LaunchedEffect(authState) {
        onConnectionChanged(authState is AppleMusicAuthState.SignedIn)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Apple Music")
        OutlinedTextField(
            value = urlDraft,
            onValueChange = { urlDraft = it; localError = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Wrapper server URL") },
            supportingText = { Text("Use HTTPS for remote servers. Loopback HTTP is allowed.") },
            singleLine = true,
        )
        if (urlDraft.trim().trimEnd('/') != savedUrl) {
            Button(
                onClick = {
                    runCatching { AppleMusicWrapperSettings.setBaseUrl(context, urlDraft) }
                        .onSuccess {
                            savedUrl = urlDraft.trim().trimEnd('/')
                            localError = null
                        }
                        .onFailure { localError = it.message ?: "Invalid Wrapper URL" }
                },
                enabled = urlDraft.isNotBlank(),
            ) { Text("Save server") }
        }

        when (val state = authState) {
            AppleMusicAuthState.Checking,
            AppleMusicAuthState.SigningIn -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(if (state == AppleMusicAuthState.Checking) "Checking Apple Music session" else "Signing in")
                }
            }
            AppleMusicAuthState.SignedOut -> {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Apple Account email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Button(
                    onClick = {
                        scope.launch {
                            authRepository.signIn(username, password)
                            password = ""
                        }
                    },
                    enabled = username.isNotBlank() && password.isNotEmpty(),
                ) { Text("Connect Apple Account") }
            }
            is AppleMusicAuthState.RequiresTwoFactor -> {
                Text("Enter the six-digit verification code sent by Apple.")
                OutlinedTextField(
                    value = verificationCode,
                    onValueChange = { value -> verificationCode = value.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Verification code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                authRepository.submitTwoFactor(verificationCode)
                                verificationCode = ""
                            }
                        },
                        enabled = verificationCode.length == 6,
                    ) { Text("Verify") }
                    TextButton(onClick = {
                        scope.launch {
                            authRepository.cancelTwoFactor()
                            verificationCode = ""
                        }
                    }) { Text("Cancel") }
                }
            }
            is AppleMusicAuthState.SignedIn -> {
                Text(if (state.storefront == null) "Connected" else "Connected · " + state.storefront)
                TextButton(onClick = { scope.launch { authRepository.signOut() } }) {
                    Text("Disconnect")
                }
            }
            is AppleMusicAuthState.Failed -> {
                Text("Apple Music connection failed: " + state.reason)
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Apple Account email") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Button(onClick = {
                    scope.launch {
                        authRepository.signIn(username, password)
                        password = ""
                    }
                }, enabled = username.isNotBlank() && password.isNotEmpty()) {
                    Text("Try again")
                }
            }
        }
        localError?.let { Text(it) }
    }
}
