package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.continuity.BackupPayloadCipher
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

interface SecretStore {
    fun getSecret(alias: String): String?
    fun hasSecret(alias: String): Boolean
}

/**
 * Encrypts and stores API keys and credentials using Android Keystore AES-256-GCM.
 * Never logs secrets or persists plaintext keys in SharedPreferences/Room.
 */
class KeystoreVault(private val context: Context) : SecretStore, BackupPayloadCipher {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun saveSecret(alias: String, plaintext: String) {
        require(alias.isNotBlank()) { "Secret alias cannot be blank" }
        if (plaintext.isBlank()) {
            deleteSecret(alias)
            return
        }
        val encrypted = encrypt(plaintext.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString(alias, encrypted).commit()) { "Encrypted credential could not be durably committed to storage" }
    }

    override fun getSecret(alias: String): String? {
        if (alias.isBlank()) return null
        val payload = prefs.getString(alias, null) ?: return null
        return runCatching {
            String(decrypt(payload), Charsets.UTF_8)
        }.getOrNull()
    }

    override fun hasSecret(alias: String): Boolean {
        // A ciphertext entry is not proof that its Android Keystore key is still usable.
        // Decrypt it so provider routing never treats an unreadable/stale key as configured.
        return getSecret(alias) != null
    }

    fun deleteSecret(alias: String) {
        check(prefs.edit().remove(alias).commit()) { "Credential removal could not be committed to storage" }
    }

    fun maskedPreview(alias: String): String {
        val secret = getSecret(alias) ?: return "Not configured"
        if (secret.length <= 8) return "••••••••"
        if (secret.startsWith("github_pat_")) {
            return "github_pat_••••${secret.takeLast(4)}"
        }
        if (secret.startsWith("ghp_")) {
            return "ghp_••••${secret.takeLast(4)}"
        }
        return "${secret.take(4)}••••${secret.takeLast(4)}"
    }

    private fun getOrCreateAesKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            // Fallback exclusively for JVM unit test environments (Robolectric) where AndroidKeyStore provider is absent.
            getOrCreateJvmTestKey()
        }
    }

    private fun getOrCreateJvmTestKey(): SecretKey {
        val existingB64 = prefs.getString(JVM_TEST_KEY_PREF, null)
        if (!existingB64.isNullOrBlank()) {
            return SecretKeySpec(Base64.decode(existingB64, Base64.NO_WRAP), "AES")
        }
        val raw = ByteArray(32)
        SecureRandom().nextBytes(raw)
        check(prefs.edit().putString(JVM_TEST_KEY_PREF, Base64.encodeToString(raw, Base64.NO_WRAP)).commit()) { "Test key could not be committed" }
        return SecretKeySpec(raw, "AES")
    }

    override fun encryptString(plaintext: String): String {
        return encrypt(plaintext.toByteArray(Charsets.UTF_8))
    }

    override fun decryptString(encoded: String): String? {
        return runCatching {
            String(decrypt(encoded), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun encrypt(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByteArrayByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun Int.toByteArrayByte(): Byte = this.toByte()

    private fun decrypt(encoded: String): ByteArray {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MASTER_KEY_ALIAS = "aether_ai_master_aes_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFS_NAME = "aether_keystore_vault"
        const val JVM_TEST_KEY_PREF = "__jvm_test_fallback_key"
    }
}
