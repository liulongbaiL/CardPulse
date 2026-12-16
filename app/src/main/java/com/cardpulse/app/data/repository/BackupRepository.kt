package com.cardpulse.app.data.repository

import androidx.room.withTransaction
import com.cardpulse.app.core.security.BackupCrypto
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
    private val logDao: KeepAliveLogDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportEncrypted(password: String): ByteArray {
        val payload = CardPulseBackupPayload(
            locations = locationDao.getAll(),
            cards = cardDao.getAllCards(),
            logs = logDao.getAll()
        )
        val rawJson = json.encodeToString(payload)
        return BackupCrypto.encrypt(rawJson, password)
    }

    suspend fun importEncrypted(encryptedBytes: ByteArray, password: String): Int {
        val plainJson = BackupCrypto.decrypt(encryptedBytes, password)
        val payload = json.decodeFromString<CardPulseBackupPayload>(plainJson)
        db.withTransaction {
            logDao.deleteAll()
            cardDao.deleteAll()
            locationDao.deleteAll()
            locationDao.insertAll(payload.locations)
            cardDao.insertAll(payload.cards)
            logDao.insertAll(payload.logs)
        }
        return payload.cards.size
    }
}
