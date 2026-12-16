package com.cardpulse.app

import com.cardpulse.app.core.security.BackupCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

class BackupCryptoAndManifestTest {

    @Test
    fun backupCrypto_roundTripAndWrongPasswordFails() {
        val sample = """{"schemaVersion":1,"cards":[{"id":1,"title":"HSBC HK"}]}"""
        val encrypted = BackupCrypto.encrypt(sample, "StrongPass#2026")
        assertTrue(encrypted.copyOfRange(0, 6).contentEquals("CPBAK1".toByteArray()))

        val decrypted = BackupCrypto.decrypt(encrypted, "StrongPass#2026")
        assertEquals(sample, decrypted)

        try {
            BackupCrypto.decrypt(encrypted, "WrongPassword123")
            fail("Expected AEADBadTagException for wrong password")
        } catch (_: Exception) {
            // Expected
        }
    }

    @Test
    fun backupCrypto_rejectsWeakPasswordAndOversizedStream() {
        try {
            BackupCrypto.encrypt("{}", "1234")
            fail("Expected weak password (<8 chars) to be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("8"))
        }

        val oversizedStream = ByteArrayInputStream(ByteArray(1024))
        try {
            BackupCrypto.readBoundedBytes(oversizedStream, maxBytes = 512)
            fail("Expected oversized stream to be rejected before OOM")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("限制"))
        }
    }

    @Test
    fun manifest_mustNotDeclareInternetPermissions() {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        val manifestFile = candidates.firstOrNull { it.exists() }
            ?: error("AndroidManifest.xml not found from working directory: ${File(".").absolutePath}")

        val xml = manifestFile.readText()
        assertFalse(
            "Zero-network contract violated: INTERNET permission found",
            xml.contains("android.permission.INTERNET")
        )
        assertFalse(
            "Zero-network contract violated: ACCESS_NETWORK_STATE permission found",
            xml.contains("android.permission.ACCESS_NETWORK_STATE")
        )
    }
}
