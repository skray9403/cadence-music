package com.cadence.music.applemusic

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface AppleMusicAuthState {
    data object Checking : AppleMusicAuthState
    data object SignedOut : AppleMusicAuthState
    data object SigningIn : AppleMusicAuthState
    data class RequiresTwoFactor(val challengeId: String) : AppleMusicAuthState
    data class SignedIn(val storefront: String?) : AppleMusicAuthState
    data class Failed(val reason: String) : AppleMusicAuthState
}

/**
 * Authentication state for a private Wrapper v2 instance.
 *
 * The Apple Account password and one-time verification code are passed to Wrapper
 * only for the corresponding request. They are never written to DataStore or files.
 */
class AppleMusicAuthRepository(
    private val wrapper: AppleMusicWrapperClient,
) {
    private val operationMutex = Mutex()
    private val mutableState = MutableStateFlow<AppleMusicAuthState>(AppleMusicAuthState.Checking)
    val state: StateFlow<AppleMusicAuthState> = mutableState.asStateFlow()

    suspend fun checkSession(): AppleMusicAuthState = operationMutex.withLock {
        mutableState.value = AppleMusicAuthState.Checking
        try {
            validateWrapper()
            var session = wrapper.getSession()
            if (session.state != "authenticated") {
                runCatching { wrapper.restoreSession() }
                session = wrapper.getSession()
            }
            val result = when {
                session.state == "authenticated" ->
                    AppleMusicAuthState.SignedIn(session.storefront)
                else -> {
                    val pending = wrapper.getPendingChallenge()
                    if (pending?.challengeId != null) {
                        AppleMusicAuthState.RequiresTwoFactor(pending.challengeId)
                    } else {
                        AppleMusicAuthState.SignedOut
                    }
                }
            }
            mutableState.value = result
            result
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            val result = AppleMusicAuthState.Failed(error.safeReason())
            mutableState.value = result
            result
        }
    }

    suspend fun signIn(username: String, password: String): AppleMusicAuthState =
        operationMutex.withLock {
            mutableState.value = AppleMusicAuthState.SigningIn
            try {
                validateWrapper()
                val reply = wrapper.login(username.trim(), password)
                val result = if (reply.status == "challenge" || reply.challengeId != null) {
                    AppleMusicAuthState.RequiresTwoFactor(
                        reply.challengeId ?: error("Wrapper omitted the two-factor challenge ID")
                    )
                } else {
                    val session = wrapper.getSession()
                    if (session.state != "authenticated") error("Apple Account authentication did not complete")
                    AppleMusicAuthState.SignedIn(session.storefront)
                }
                mutableState.value = result
                result
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                val pending = runCatching { wrapper.getPendingChallenge() }.getOrNull()
                val result = pending?.challengeId?.let(AppleMusicAuthState::RequiresTwoFactor)
                    ?: AppleMusicAuthState.Failed(error.safeReason())
                mutableState.value = result
                result
            }
        }

    suspend fun submitTwoFactor(code: String): AppleMusicAuthState =
        operationMutex.withLock {
            val pending = mutableState.value as? AppleMusicAuthState.RequiresTwoFactor
                ?: return@withLock mutableState.value
            mutableState.value = AppleMusicAuthState.SigningIn
            try {
                val reply = wrapper.submitTwoFactor(pending.challengeId, code.trim())
                if (reply.status == "challenge" && reply.challengeId != null) {
                    AppleMusicAuthState.RequiresTwoFactor(reply.challengeId)
                        .also { mutableState.value = it }
                } else {
                    val session = wrapper.getSession()
                    if (session.state != "authenticated") {
                        error("Apple Account verification did not complete")
                    }
                    AppleMusicAuthState.SignedIn(session.storefront).also { mutableState.value = it }
                }
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                val stillPending = runCatching { wrapper.getPendingChallenge() }.getOrNull()
                val nextState = stillPending?.challengeId?.let(AppleMusicAuthState::RequiresTwoFactor)
                    ?: AppleMusicAuthState.Failed(error.safeReason())
                nextState.also { mutableState.value = it }
            }
        }

    suspend fun cancelTwoFactor() = operationMutex.withLock {
        val pending = mutableState.value as? AppleMusicAuthState.RequiresTwoFactor ?: return@withLock
        runCatching { wrapper.cancelTwoFactor(pending.challengeId) }
        mutableState.value = AppleMusicAuthState.SignedOut
    }

    suspend fun signOut() = operationMutex.withLock {
        runCatching { wrapper.closeSession() }
        mutableState.value = AppleMusicAuthState.SignedOut
    }

    fun close() {
        wrapper.close()
    }

    private suspend fun validateWrapper() {
        val info = wrapper.getInfo()
        check(info.protocolVersion == 1) { "Unsupported Wrapper protocol version" }
        check(info.version.startsWith("1.")) { "Wrapper v2 1.x is required" }
        check(info.contextFormat == "temari" && info.contextSupported && info.decryption == "client_side") {
            "Wrapper does not expose the required FairPlay context API"
        }
        val expectedProfile = when (info.architecture) {
            "x86_64" -> "apple-music-1109-x86_64"
            "arm64-v8a" -> "apple-music-1109-arm64-v8a"
            else -> error("Wrapper reports an unsupported Apple Music runtime architecture")
        }
        check(info.profile == expectedProfile) {
            "Wrapper Temari profile does not match its reported architecture"
        }
    }
}

private fun Throwable.safeReason(): String = when (this) {
    is WrapperApiException -> code
    else -> "connection_failed"
}
