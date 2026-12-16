package com.cardpulse.app.data.repository

import androidx.room.withTransaction
import com.cardpulse.app.core.security.BackupCrypto
import com.cardpulse.app.core.security.KeystoreManager
import com.cardpulse.app.data.local.CardPulseDatabase
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.local.dao.KeepAliveLogDao
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.KeepAliveLogEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class CardPulseBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val locations: List<CarrierLocationEntity>,
    val cards: List<CardEntity>,
    val logs: List<KeepAliveLogEntity>
)

@Singleton
class BackupRepository @Inject constructor(
    private val db: CardPulseDatabase,
    private val locationDao: CarrierLocationDao,
    private val cardDao: CardDao,
    private val logDao: KeepAliveLogDao,
    private val keystoreManager: KeystoreManager
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportEncrypted(password: String): ByteArray {
        // Unwrap hardware-bound secondary vault ciphertexts in memory so the AES-256-GCM .cpbak is portable across devices
        val portableCards = cardDao.getAllCards().map { card ->
            card.copy(vaultSecretJson = keystoreManager.decryptVaultToRawJson(card.vaultSecretJson))
        }
        val payload = CardPulseBackupPayload(
            locations = locationDao.getAll(),
            cards = portableCards,
            logs = logDao.getAll()
        )
        val rawJson = json.encodeToString(payload)
        return BackupCrypto.encrypt(rawJson, password)
    }

    suspend fun importEncrypted(encryptedBytes: ByteArray, password: String): Int {
        val plainJson = BackupCrypto.decrypt(encryptedBytes, password)
        val payload = json.decodeFromString<CardPulseBackupPayload>(plainJson)
        require(payload.schemaVersion <= 1) { "备份文件版本过高，请升级卡脉后再导入" }

        // Re-encrypt vault secrets using this device's hardware Keystore vault key before persisting
        val rewrappedCards = payload.cards.map { card ->
            card.copy(vaultSecretJson = keystoreManager.encryptVaultRawJson(card.vaultSecretJson))
        }

        db.withTransaction {
            logDao.deleteAll()
            cardDao.deleteAll()
            locationDao.deleteAll()
            locationDao.insertAll(payload.locations)
            cardDao.insertAll(rewrappedCards)
            logDao.insertAll(payload.logs)
        }
        return rewrappedCards.size
    }
}
