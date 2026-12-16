package com.cardpulse.app.core.security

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
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun encrypt(plainJson: String, password: String): ByteArray {
        require(password.isNotEmpty()) { "备份密码不能为空" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_SIZE).also { random.nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        return MAGIC + salt + iv + cipherText
    }

    fun decrypt(payload: ByteArray, password: String): String {
        val headerLen = MAGIC.size + SALT_SIZE + IV_SIZE
        require(payload.size > headerLen) { "备份文件格式无效或已损坏" }
        val fileMagic = payload.copyOfRange(0, MAGIC.size)
        require(fileMagic.contentEquals(MAGIC)) { "非卡脉加密备份文件 (.cpbak)" }

        val salt = payload.copyOfRange(MAGIC.size, MAGIC.size + SALT_SIZE)
        val iv = payload.copyOfRange(MAGIC.size + SALT_SIZE, headerLen)
        val cipherText = payload.copyOfRange(headerLen, payload.size)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherText)
        return plainBytes.toString(Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val secret = factory.generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }
}
