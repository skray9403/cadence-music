package com.cadence.music.applemusic

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.druware.musickit.DeveloperToken
import com.druware.musickit.DeveloperTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Instant
import java.util.Base64 as JavaBase64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AppleMusicDeveloperCredentials(
    val teamId: String,
    val keyId: String,
    val privateKeyPem: String,
)

/**
 * Stores the developer private key encrypted with an AES-GCM key held by Android
 * Keystore. The Apple Account password and Music User Token are not stored here.
 */
class AppleMusicDeveloperKeyStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    fun save(credentials: AppleMusicDeveloperCredentials) {
        AppleMusicDeveloperTokenSigner.validateCredentials(credentials)
        val json = JSONObject()
            .put("teamId", credentials.teamId.trim())
            .put("keyId", credentials.keyId.trim())
            .put("privateKeyPem", credentials.privateKeyPem.trim())
            .toString()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateEncryptionKey())
        val ciphertext = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(cipher.iv.size + ciphertext.size)
        cipher.iv.copyInto(packed, 0)
        ciphertext.copyInto(packed, cipher.iv.size)
        check(preferences.edit().putString(ENCRYPTED_CREDENTIALS, Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not save encrypted Apple developer credentials."
        }
    }

    @Synchronized
    fun load(): AppleMusicDeveloperCredentials? {
        val encoded = preferences.getString(ENCRYPTED_CREDENTIALS, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > GCM_IV_BYTES) { "Saved Apple developer credentials are incomplete." }
        val iv = packed.copyOfRange(0, GCM_IV_BYTES)
        val encrypted = packed.copyOfRange(GCM_IV_BYTES, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateEncryptionKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val json = JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
        return AppleMusicDeveloperCredentials(
            teamId = json.getString("teamId"),
            keyId = json.getString("keyId"),
            privateKeyPem = json.getString("privateKeyPem"),
        ).also(AppleMusicDeveloperTokenSigner::validateCredentials)
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(ENCRYPTED_CREDENTIALS).apply()
    }

    fun hasCredentials(): Boolean = preferences.contains(ENCRYPTED_CREDENTIALS)

    private fun getOrCreateEncryptionKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES = "apple_music_direct_credentials"
        const val ENCRYPTED_CREDENTIALS = "encrypted_developer_credentials"
        const val KEY_ALIAS = "cadence.applemusic.developer-credentials.v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}

/**
 * Mints short-lived MusicKit developer tokens on-device. No token-signing
 * endpoint or Wrapper process is involved.
 */
class AppleMusicDeveloperTokenProvider(
    private val credentials: AppleMusicDeveloperCredentials,
) : DeveloperTokenProvider {
    private val gate = Any()
    @Volatile private var cached: DeveloperToken? = null
    private val privateKey: PrivateKey by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppleMusicDeveloperTokenSigner.parsePrivateKey(credentials.privateKeyPem)
    }

    override suspend fun getToken(forceRefresh: Boolean): DeveloperToken =
        withContext(Dispatchers.Default) {
            synchronized(gate) {
                val now = Instant.now()
                cached?.takeIf { !forceRefresh && it.expiresAt.isAfter(now.plusSeconds(60)) }
                    ?.let { return@synchronized it }

                val expiresAt = now.plusSeconds(TOKEN_LIFETIME_SECONDS)
                val jwt = AppleMusicDeveloperTokenSigner.sign(credentials, privateKey, now, expiresAt)
                DeveloperToken(jwt, expiresAt).also { cached = it }
            }
        }

    override fun invalidate() {
        synchronized(gate) { cached = null }
    }

    private companion object {
        const val TOKEN_LIFETIME_SECONDS = 60L * 60L
    }
}

internal object AppleMusicDeveloperTokenSigner {
    private val urlEncoder = JavaBase64.getUrlEncoder().withoutPadding()

    fun validateCredentials(credentials: AppleMusicDeveloperCredentials) {
        require(credentials.teamId.trim().matches(Regex("[A-Za-z0-9]{10}"))) {
            "Apple Team ID must contain 10 letters or numbers."
        }
        require(credentials.keyId.trim().matches(Regex("[A-Za-z0-9]{10}"))) {
            "Apple Key ID must contain 10 letters or numbers."
        }
        parsePrivateKey(credentials.privateKeyPem)
    }

    fun parsePrivateKey(pem: String): PrivateKey {
        val body = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .filterNot(Char::isWhitespace)
        require(body.isNotBlank()) { "Paste the contents of your Apple .p8 private key." }
        val der = try {
            JavaBase64.getDecoder().decode(body)
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("The Apple .p8 key is not valid Base64.", error)
        }
        val key = try {
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(der))
        } catch (error: Exception) {
            throw IllegalArgumentException("The Apple .p8 key is not a supported PKCS#8 EC key.", error)
        }
        val ecKey = key as? java.security.interfaces.ECPrivateKey
            ?: throw IllegalArgumentException("The Apple .p8 key is not an EC private key.")
        require(ecKey.params.curve.field.fieldSize == 256) {
            "Apple Music requires a P-256 (ES256) private key."
        }
        return key
    }

    fun sign(
        credentials: AppleMusicDeveloperCredentials,
        privateKey: PrivateKey,
        issuedAt: Instant,
        expiresAt: Instant,
    ): String {
        val header = JSONObject()
            .put("alg", "ES256")
            .put("kid", credentials.keyId.trim())
            .put("typ", "JWT")
            .toString()
        val claims = JSONObject()
            .put("iss", credentials.teamId.trim())
            .put("iat", issuedAt.epochSecond)
            .put("exp", expiresAt.epochSecond)
        val unsigned = base64Url(header.toByteArray(Charsets.UTF_8)) + "." +
            base64Url(claims.toString().toByteArray(Charsets.UTF_8))
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(unsigned.toByteArray(Charsets.US_ASCII))
        return unsigned + "." + urlEncoder.encodeToString(derToJose(signer.sign()))
    }

    private fun base64Url(value: ByteArray): String = urlEncoder.encodeToString(value)

    /** Converts Java ASN.1 DER ECDSA signatures into the 64-byte JOSE R || S form. */
    private fun derToJose(der: ByteArray): ByteArray {
        var cursor = 0
        require(der.getOrNull(cursor++)?.toInt()?.and(0xff) == 0x30) { "Invalid ECDSA signature." }
        val sequenceLength = readDerLength(der, cursor).also { cursor = it.second }.first
        require(cursor + sequenceLength <= der.size) { "Invalid ECDSA signature length." }

        fun readInteger(): ByteArray {
            require(der.getOrNull(cursor++)?.toInt()?.and(0xff) == 0x02) { "Invalid ECDSA integer." }
            val (length, nextCursor) = readDerLength(der, cursor)
            cursor = nextCursor
            require(length > 0 && cursor + length <= der.size) { "Invalid ECDSA integer length." }
            return der.copyOfRange(cursor, cursor + length).also { cursor += length }
        }

        val r = readInteger()
        val s = readInteger()
        val output = ByteArray(64)
        copyUnsignedInteger(r, output, 0)
        copyUnsignedInteger(s, output, 32)
        return output
    }

    private fun readDerLength(data: ByteArray, start: Int): Pair<Int, Int> {
        val first = data.getOrNull(start)?.toInt()?.and(0xff)
            ?: throw IllegalArgumentException("Invalid DER length.")
        if (first < 0x80) return first to (start + 1)
        val count = first and 0x7f
        require(count in 1..2 && start + 1 + count <= data.size) { "Invalid DER length." }
        var length = 0
        repeat(count) { index ->
            length = (length shl 8) or (data[start + 1 + index].toInt() and 0xff)
        }
        return length to (start + 1 + count)
    }

    private fun copyUnsignedInteger(value: ByteArray, target: ByteArray, offset: Int) {
        val firstSignificant = value.indexOfFirst { it.toInt() != 0 }.let {
            if (it < 0) value.size - 1 else it
        }
        val unsigned = value.copyOfRange(firstSignificant, value.size)
        require(unsigned.size <= 32) { "Apple ES256 signature integer is larger than P-256." }
        unsigned.copyInto(target, offset + 32 - unsigned.size)
    }
}
