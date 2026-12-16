package com.cardpulse.app.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.cardpulse.app.domain.model.VaultSecret
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeystoreManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dbKeyAlias = "cardpulse_master_key"
    private val vaultKeyAlias = "cardpulse_vault_key"
    private val json = Json { ignoreUnknownKeys = true }

    private val keyFile: File
        get() = File(context.noBackupFilesDir, "db_key.bin")

    fun getOrCreateDatabasePassphrase(): ByteArray {
        val secretKey = getOrCreateAesKey(dbKeyAlias)
        if (keyFile.exists()) {
            val raw = keyFile.readBytes()
            if (raw.size > IV_SIZE) {
                val iv = raw.copyOfRange(0, IV_SIZE)
                val cipherText = raw.copyOfRange(IV_SIZE, raw.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                return cipher.doFinal(cipherText)
            }
        }
        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(passphrase)
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(iv + encrypted)
        return passphrase
    }

    fun encryptVaultSecret(secret: VaultSecret): String {
        if (secret.isEmpty()) return ""
        val plainJson = json.encodeToString(secret)
        return encryptVaultRawJson(plainJson)
    }

    fun encryptVaultRawJson(plainJson: String): String {
        if (plainJson.isBlank() || plainJson == "{}") return ""
        if (plainJson.startsWith(VAULT_PREFIX)) return plainJson
        val parsed = runCatching { json.decodeFromString<VaultSecret>(plainJson) }.getOrNull()
        if (parsed != null && parsed.isEmpty()) return ""

        val key = getOrCreateAesKey(vaultKeyAlias)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val plainBytes = plainJson.toByteArray(Charsets.UTF_8)
        val cipherBytes = try {
            cipher.doFinal(plainBytes)
        } finally {
            plainBytes.fill(0)
        }
        val combined = iv + cipherBytes
        return VAULT_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptVaultSecret(stored: String): VaultSecret {
        val rawJson = decryptVaultToRawJson(stored)
        if (rawJson.isBlank()) return VaultSecret()
        return runCatching { json.decodeFromString<VaultSecret>(rawJson) }.getOrDefault(VaultSecret())
    }

    fun decryptVaultToRawJson(stored: String): String {
        if (stored.isBlank() || stored == "{}") return ""
        if (!stored.startsWith(VAULT_PREFIX)) {
            // Seamless backward compatibility for unprefixed legacy JSON
            return stored
        }
        return runCatching {
            val b64 = stored.removePrefix(VAULT_PREFIX)
            val combined = Base64.decode(b64, Base64.NO_WRAP)
            require(combined.size > IV_SIZE) { "Invalid vault payload" }
            val iv = combined.copyOfRange(0, IV_SIZE)
            val cipherText = combined.copyOfRange(IV_SIZE, combined.size)
            val key = getOrCreateAesKey(vaultKeyAlias)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(cipherText)
            try {
                plainBytes.toString(Charsets.UTF_8)
            } finally {
                plainBytes.fill(0)
            }
        }.getOrDefault("")
    }

    private fun getOrCreateAesKey(alias: String): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val hasStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

        if (hasStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val strongBoxKey = runCatching { generateKeyInternal(alias, useStrongBox = true) }.getOrNull()
            if (strongBoxKey != null) return strongBoxKey
        }
        return generateKeyInternal(alias, useStrongBox = false)
    }

    private fun generateKeyInternal(alias: String, useStrongBox: Boolean): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun VaultSecret.isEmpty(): Boolean {
        return pin1.isBlank() && puk1.isBlank() && iccid.isBlank() &&
            fpsId.isBlank() && kycIdExpiry.isBlank() && secretNote.isBlank()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val GCM_TAG_BITS = 128
        const val VAULT_PREFIX = "ENC1:"
    }
}
