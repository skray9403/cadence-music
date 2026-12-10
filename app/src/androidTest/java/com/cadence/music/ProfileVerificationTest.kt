package com.cadence.music

import androidx.profileinstaller.ProfileVerifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileVerificationTest {

    @Test
    fun verifyBaselineProfileCompiled() = runBlocking {
        val status = ProfileVerifier.getCompilationStatusAsync().await()
        assertEquals(
            "Expected ART to compile with shipped Baseline Profile",
            ProfileVerifier.CompilationStatus.RESULT_CODE_COMPILED_WITH_PROFILE,
            status.profileInstallResultCode,
        )
    }
}
