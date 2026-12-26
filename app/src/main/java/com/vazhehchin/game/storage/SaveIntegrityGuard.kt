package com.vazhehchin.game.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * Hardware-backed integrity signing contract.
 * Production uses AndroidKeystoreSigner (non-exportable HmacSHA256 key inside AndroidKeyStore —
 * zero hardcoded secret keys anywhere in the APK).
 */
interface IntegritySigner {
    fun sign(payload: String): String
    fun verify(payload: String, signatureBase64: String): Boolean
}

/**
 * Generates and manages a device-unique, non-exportable HmacSHA256 key inside AndroidKeyStore.
 * Uses constant-time digest comparison to prevent timing side-channels.
 */
object AndroidKeystoreSigner : IntegritySigner {
    private const val PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "vazhehchin_save_hmac_v3"
    private const val HMAC_ALGO = "HmacSHA256"

    @Volatile
    private var cachedFallbackKey: SecretKey? = null

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return@runCatching existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setKeySize(256)
            .build()

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, PROVIDER)
        keyGen.init(spec)
        keyGen.generateKey()
    }.getOrNull()

    private fun computeMac(payload: String, key: SecretKey): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGO)
        mac.init(key)
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8))
    }

    override fun sign(payload: String): String {
        val key = getOrCreateKey() ?: return ""
        val digest = runCatching { computeMac(payload, key) }.getOrNull() ?: return ""
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    override fun verify(payload: String, signatureBase64: String): Boolean {
        if (signatureBase64.isBlank()) return false
        val key = getOrCreateKey() ?: return false
        val expected = runCatching { computeMac(payload, key) }.getOrNull() ?: return false
        val provided = runCatching { Base64.decode(signatureBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expected, provided)
    }

    /** Returns true if AndroidKeyStore successfully provisioned a non-exportable signing key. */
    fun isHardwareStoreAvailable(): Boolean = getOrCreateKey() != null

    /**
     * Used strictly by local JVM unit tests where AndroidKeyStore is absent.
     * Production runtime always resolves AndroidKeystoreSigner.
     */
    internal fun ephemeralTestKey(): SecretKey {
        val existing = cachedFallbackKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(HMAC_ALGO).apply { init(256) }
        return gen.generateKey().also { cachedFallbackKey = it }
    }
}

/**
 * Signed backup envelope codec (`VZC3:<signature>.<payload>`).
 * Prevents casual users from editing base64 JSON to inject infinite coins or unlock all levels.
 * Legacy unsigned `VZC1:` / `VZC2:` codes are intentionally rejected to close the cheat vector.
 */
object SignedBackupCodec {
    const val PREFIX_V3 = "VZC3:"
    const val MAX_CODE_LENGTH = 512_000

    sealed class DecodeResult {
        data class Valid(val jsonPayload: String) : DecodeResult()
        data object LegacyUnsignedRejected : DecodeResult()
        data object InvalidSignature : DecodeResult()
        data object Malformed : DecodeResult()
    }

    fun encode(jsonPayload: String, signer: IntegritySigner): String? {
        if (jsonPayload.isBlank()) return null
        val encodedPayload = Base64.encodeToString(jsonPayload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val sig = signer.sign(encodedPayload)
        if (sig.isBlank()) return null
        return "$PREFIX_V3$sig.$encodedPayload"
    }

    fun decode(rawCode: String, signer: IntegritySigner): DecodeResult {
        val trimmed = rawCode.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_CODE_LENGTH) return DecodeResult.Malformed
        if (trimmed.startsWith("VZC1:") || trimmed.startsWith("VZC2:")) {
            return DecodeResult.LegacyUnsignedRejected
        }
        if (!trimmed.startsWith(PREFIX_V3)) return DecodeResult.Malformed

        val body = trimmed.removePrefix(PREFIX_V3)
        val dot = body.indexOf('.')
        if (dot <= 0 || dot >= body.lastIndex) return DecodeResult.Malformed

        val sig = body.substring(0, dot)
        val encodedPayload = body.substring(dot + 1)
        if (!signer.verify(encodedPayload, sig)) {
            return DecodeResult.InvalidSignature
        }

        val jsonBytes = runCatching { Base64.decode(encodedPayload, Base64.NO_WRAP) }.getOrNull()
            ?: return DecodeResult.Malformed
        return DecodeResult.Valid(String(jsonBytes, Charsets.UTF_8))
    }
}
