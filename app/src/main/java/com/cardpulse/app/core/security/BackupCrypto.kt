package com.cardpulse.app.core.security

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private val MAGIC = "CPBAK1".toByteArray(Charsets.UTF_8)
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_BACKUP_BYTES = 20 * 1024 * 1024 // 20 MB hard cap against OOM DoS

    fun encrypt(plainJson: String, password: String): ByteArray {
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "备份密码长度不能少于 $MIN_PASSWORD_LENGTH 位"
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT_SIZE).also { random.nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { random.nextBytes(it) }
        val keyBytes = deriveKeyBytes(password.toCharArray(), salt)
        val plainBytes = plainJson.toByteArray(Charsets.UTF_8)
        return try {
            val keySpec = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            val cipherText = cipher.doFinal(plainBytes)
            MAGIC + salt + iv + cipherText
        } finally {
            keyBytes.fill(0)
            plainBytes.fill(0)
        }
    }

    fun decrypt(payload: ByteArray, password: String): String {
        require(password.isNotEmpty()) { "解密密码不能为空" }
        require(payload.size <= MAX_BACKUP_BYTES) { "备份文件超过 20 MB 安全上限" }
        val headerLen = MAGIC.size + SALT_SIZE + IV_SIZE
        require(payload.size > headerLen) { "备份文件格式无效或已损坏" }
        val fileMagic = payload.copyOfRange(0, MAGIC.size)
        require(fileMagic.contentEquals(MAGIC)) { "非卡脉加密备份文件 (.cpbak)" }

        val salt = payload.copyOfRange(MAGIC.size, MAGIC.size + SALT_SIZE)
        val iv = payload.copyOfRange(MAGIC.size + SALT_SIZE, headerLen)
        val cipherText = payload.copyOfRange(headerLen, payload.size)

        val keyBytes = deriveKeyBytes(password.toCharArray(), salt)
        var plainBytes: ByteArray? = null
        return try {
            val keySpec = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            plainBytes = cipher.doFinal(cipherText)
            plainBytes.toString(Charsets.UTF_8)
        } finally {
            keyBytes.fill(0)
            plainBytes?.fill(0)
        }
    }

    fun readBoundedBytes(input: InputStream, maxBytes: Int = MAX_BACKUP_BYTES): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("备份文件体积超过 ${maxBytes / (1024 * 1024)} MB 安全限制")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun deriveKeyBytes(passwordChars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passwordChars, salt, ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            passwordChars.fill('\u0000')
        }
    }
}
