package com.example.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedEnvelope(
    val cipherPayload: String,
    val iv: String,
    val keyFingerprint: String,
    val cipherSuite: String = "PQ-HYBRID-AES256-GCM",
)

/**
 * Zero-Knowledge client-side encryption vault.
 *
 * Uses hardware-backed AndroidKeyStore AES-256-GCM (128-bit post-quantum symmetric security
 * against Grover search) and SHA-512 (256-bit quantum collision bound), with optional
 * user-supplied zero-knowledge passphrase derivation via PBKDF2-HMAC-SHA512 + HKDF-SHA512.
 * Plaintext bookmark titles/URLs never leave the device unencrypted.
 */
class ZeroKnowledgeVault {

    private val secureRandom = SecureRandom()

    @Volatile
    private var sessionEphemeralSecret: ByteArray = generateRandomBytes(32)

    @Volatile
    private var unlockedPassphraseKey: SecretKey? = null

    @Volatile
    private var activeFingerprint: String = computeFingerprint(sessionEphemeralSecret)

    fun isPassphraseUnlocked(): Boolean = unlockedPassphraseKey != null

    fun currentKeyFingerprint(): String {
        val key = unlockedPassphraseKey
        return if (key != null) {
            "zk_pbkdf2_${computeFingerprint(key.encoded ?: sessionEphemeralSecret)}"
        } else {
            "hw_aes256_${computeFingerprint(getOrCreateKeystoreFingerprintSeed())}"
        }
    }

    fun generateSaltBase64(): String {
        return Base64.encodeToString(generateRandomBytes(24), Base64.NO_WRAP)
    }

    fun derivePassphraseVerifier(passphrase: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val derived = pbkdf2Sha512(passphrase.toCharArray(), salt, iterations = 120_000, keyBits = 256)
        val verifier = sha512(derived + "qryptweb-zk-verifier-v1".toByteArray(Charsets.UTF_8))
        derived.fill(0)
        return Base64.encodeToString(verifier, Base64.NO_WRAP)
    }

    fun unlockWithPassphrase(passphrase: String, saltBase64: String, expectedVerifier: String?): Boolean {
        if (passphrase.isBlank()) return false
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val derived = pbkdf2Sha512(passphrase.toCharArray(), salt, iterations = 120_000, keyBits = 256)
        if (expectedVerifier != null) {
            val verifier = Base64.encodeToString(
                sha512(derived + "qryptweb-zk-verifier-v1".toByteArray(Charsets.UTF_8)),
                Base64.NO_WRAP,
            )
            if (!MessageDigest.isEqual(verifier.toByteArray(), expectedVerifier.toByteArray())) {
                derived.fill(0)
                return false
            }
        }
        val hkdfKey = hkdfSha512(
            ikm = derived,
            salt = salt,
            info = "qryptweb-aes256-gcm-vault-v1".toByteArray(Charsets.UTF_8),
            length = 32,
        )
        derived.fill(0)
        unlockedPassphraseKey = SecretKeySpec(hkdfKey, "AES")
        activeFingerprint = "zk_pbkdf2_${computeFingerprint(hkdfKey)}"
        hkdfKey.fill(0)
        return true
    }

    fun lockPassphraseSession() {
        unlockedPassphraseKey = null
        activeFingerprint = currentKeyFingerprint()
    }

    fun encryptBookmark(title: String, url: String): EncryptedEnvelope {
        val payloadJson = JSONObject().apply {
            put("t", title.take(240))
            put("u", url.take(2048))
        }.toString().toByteArray(Charsets.UTF_8)

        val passphraseKey = unlockedPassphraseKey
        return if (passphraseKey != null) {
            val iv = generateRandomBytes(12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, passphraseKey, GCMParameterSpec(128, iv))
            cipher.updateAAD("QRYPTWEB_ZK_V1".toByteArray(Charsets.UTF_8))
            val encrypted = cipher.doFinal(payloadJson)
            EncryptedEnvelope(
                cipherPayload = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                iv = Base64.encodeToString(iv, Base64.NO_WRAP),
                keyFingerprint = activeFingerprint,
                cipherSuite = "PQ-ZK-PBKDF2-AES256-GCM",
            )
        } else {
            val ksKey = getOrCreateHardwareAesKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, ksKey)
            cipher.updateAAD("QRYPTWEB_HW_V1".toByteArray(Charsets.UTF_8))
            val encrypted = cipher.doFinal(payloadJson)
            val iv = cipher.iv
            EncryptedEnvelope(
                cipherPayload = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                iv = Base64.encodeToString(iv, Base64.NO_WRAP),
                keyFingerprint = currentKeyFingerprint(),
                cipherSuite = "PQ-HW-AES256-GCM",
            )
        }
    }

    fun decryptBookmark(cipherPayload: String, ivBase64: String, cipherSuite: String): Pair<String, String>? {
        return try {
            val encryptedBytes = Base64.decode(cipherPayload, Base64.NO_WRAP)
            val ivBytes = Base64.decode(ivBase64, Base64.NO_WRAP)
            val key: SecretKey
            val aad: ByteArray

            if (cipherSuite.contains("PBKDF2")) {
                key = unlockedPassphraseKey ?: return null
                aad = "QRYPTWEB_ZK_V1".toByteArray(Charsets.UTF_8)
            } else {
                key = getOrCreateHardwareAesKey()
                aad = "QRYPTWEB_HW_V1".toByteArray(Charsets.UTF_8)
            }

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, ivBytes))
            cipher.updateAAD(aad)
            val plainBytes = cipher.doFinal(encryptedBytes)
            val json = JSONObject(String(plainBytes, Charsets.UTF_8))
            plainBytes.fill(0)
            json.optString("t", "Encrypted Link") to json.optString("u", "https://www.startpage.com")
        } catch (_: Exception) {
            null
        }
    }

    fun encryptSecretPayload(plainUtf8: String): EncryptedEnvelope {
        val plainBytes = plainUtf8.toByteArray(Charsets.UTF_8)
        val passphraseKey = unlockedPassphraseKey
        return try {
            if (passphraseKey != null) {
                val iv = generateRandomBytes(12)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, passphraseKey, GCMParameterSpec(128, iv))
                cipher.updateAAD("QRYPTWEB_W3_ZK_V1".toByteArray(Charsets.UTF_8))
                val encrypted = cipher.doFinal(plainBytes)
                EncryptedEnvelope(
                    cipherPayload = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                    iv = Base64.encodeToString(iv, Base64.NO_WRAP),
                    keyFingerprint = activeFingerprint,
                    cipherSuite = "PQ-ZK-PBKDF2-AES256-GCM",
                )
            } else {
                val ksKey = getOrCreateHardwareAesKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, ksKey)
                cipher.updateAAD("QRYPTWEB_W3_HW_V1".toByteArray(Charsets.UTF_8))
                val encrypted = cipher.doFinal(plainBytes)
                EncryptedEnvelope(
                    cipherPayload = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                    iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
                    keyFingerprint = currentKeyFingerprint(),
                    cipherSuite = "PQ-HW-AES256-GCM",
                )
            }
        } finally {
            plainBytes.fill(0)
        }
    }

    fun decryptSecretPayload(cipherPayload: String, ivBase64: String, cipherSuite: String): String? {
        return try {
            val encryptedBytes = Base64.decode(cipherPayload, Base64.NO_WRAP)
            val ivBytes = Base64.decode(ivBase64, Base64.NO_WRAP)
            val key: SecretKey
            val aad: ByteArray
            if (cipherSuite.contains("PBKDF2")) {
                key = unlockedPassphraseKey ?: return null
                aad = "QRYPTWEB_W3_ZK_V1".toByteArray(Charsets.UTF_8)
            } else {
                key = getOrCreateHardwareAesKey()
                aad = "QRYPTWEB_W3_HW_V1".toByteArray(Charsets.UTF_8)
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, ivBytes))
            cipher.updateAAD(aad)
            val plainBytes = cipher.doFinal(encryptedBytes)
            val result = String(plainBytes, Charsets.UTF_8)
            plainBytes.fill(0)
            result
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Zeroes out ephemeral session entropy and rotates session key material during NUKE.
     */
    fun wipeAndRotateSessionKeys() {
        sessionEphemeralSecret.fill(0)
        sessionEphemeralSecret = generateRandomBytes(32)
        unlockedPassphraseKey = null
        activeFingerprint = computeFingerprint(sessionEphemeralSecret)
    }

    private fun getOrCreateHardwareAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun getOrCreateKeystoreFingerprintSeed(): ByteArray {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val cert = keyStore.getCertificate(KEY_ALIAS)
            cert?.encoded
        }.getOrNull() ?: sessionEphemeralSecret
    }

    private fun pbkdf2Sha512(password: CharArray, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, keyBits)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
        return factory.generateSecret(spec).encoded
    }

    private fun hkdfSha512(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val extractMac = Mac.getInstance("HmacSHA512")
        extractMac.init(SecretKeySpec(salt, "HmacSHA512"))
        val prk = extractMac.doFinal(ikm)

        val expandMac = Mac.getInstance("HmacSHA512")
        expandMac.init(SecretKeySpec(prk, "HmacSHA512"))
        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            expandMac.reset()
            expandMac.update(t)
            expandMac.update(info)
            expandMac.update(counter.toByte())
            t = expandMac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, result, offset, copyLen)
            offset += copyLen
            counter++
        }
        prk.fill(0)
        return result
    }

    private fun sha512(input: ByteArray): ByteArray {
        return MessageDigest.getInstance("SHA-512").digest(input)
    }

    private fun computeFingerprint(bytes: ByteArray): String {
        val digest = sha512(bytes)
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }

    private fun generateRandomBytes(size: Int): ByteArray {
        return ByteArray(size).also { secureRandom.nextBytes(it) }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "qryptweb_zk_aes256_master_v1"
    }
}
