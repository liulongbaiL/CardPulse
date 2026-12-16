package com.cardpulse.app.data.repository

import androidx.room.withTransaction
import com.cardpulse.app.data.local.CardPulseDatabase
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.local.dao.KeepAliveLogDao
import com.cardpulse.app.data.local.dao.SniffDao
import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.KeepAliveLogEntity
import com.cardpulse.app.data.local.entity.SniffSuggestionEntity
import com.cardpulse.app.domain.model.CheckInResult
import com.cardpulse.app.domain.usecase.CardRuleCalculator
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CardRepository @Inject constructor(
    private val db: CardPulseDatabase,
    private val cardDao: CardDao,
    private val locationDao: CarrierLocationDao,
    private val logDao: KeepAliveLogDao,
    private val sniffDao: SniffDao
) {
    fun observeActiveCards(): Flow<List<CardEntity>> = cardDao.observeActiveCards()
    fun observeArchivedCards(): Flow<List<CardEntity>> = cardDao.observeArchivedCards()
    fun observeCard(id: Long): Flow<CardEntity?> = cardDao.observeCard(id)
    fun observeLocations(): Flow<List<CarrierLocationEntity>> = locationDao.observeAll()
    fun observeLogsForCard(cardId: Long): Flow<List<KeepAliveLogEntity>> = logDao.observeLogsForCard(cardId)
    fun observeRecentLogs(limit: Int = 50): Flow<List<KeepAliveLogEntity>> = logDao.observeRecentLogs(limit)
    fun observePendingSniffs(): Flow<List<SniffSuggestionEntity>> = sniffDao.observePending()

    suspend fun getActiveCards(): List<CardEntity> = cardDao.getActiveCards()
    suspend fun getCardById(id: Long): CardEntity? = cardDao.getCardById(id)
    suspend fun getBanksBoundToSim(simId: Long): List<CardEntity> = cardDao.getBanksBoundToSim(simId)

    suspend fun saveCard(card: CardEntity): Long {
        return if (card.id == 0L) {
            cardDao.insert(card)
        } else {
            cardDao.update(card)
            card.id
        }
    }

    suspend fun setArchived(cardId: Long, archived: Boolean) {
        val card = cardDao.getCardById(cardId) ?: return
        cardDao.update(card.copy(isArchived = archived))
    }

    suspend fun deleteCard(card: CardEntity) = cardDao.delete(card)

    suspend fun saveLocation(location: CarrierLocationEntity): Long {
        return if (location.id == 0L) locationDao.insert(location)
        else {
            locationDao.update(location)
            location.id
        }
    }

    suspend fun deleteLocation(location: CarrierLocationEntity) = locationDao.delete(location)

    suspend fun markSniffHandled(id: Long) = sniffDao.markHandled(id)

    suspend fun recordSniffIfNotRecent(cardId: Long, keyword: String, cooldownMillis: Long = 3_600_000L): Boolean {
        val now = System.currentTimeMillis()
        val last = sniffDao.getLastDetectedMillis(cardId)
        if (last != null && now - last < cooldownMillis) return false
        sniffDao.insert(
            SniffSuggestionEntity(
                cardId = cardId,
                detectedAtMillis = now,
                matchedKeyword = keyword
            )
        )
        return true
    }

    suspend fun performCheckIn(
        cardId: Long,
        actionType: ActionType,
        actionDateEpochDay: Long = LocalDate.now().toEpochDay(),
        customAmount: Double? = null,
        note: String = "",
        alsoCheckInBuddy: Boolean = false
    ): CheckInResult? {
        return db.withTransaction {
            val primary = cardDao.getCardById(cardId) ?: return@withTransaction null
            val nextPrimary = CardRuleCalculator.calculateAfterCheckIn(
                card = primary,
                actionType = actionType,
                actionDateEpochDay = actionDateEpochDay,
                customAmount = customAmount
            )

            cardDao.update(
                primary.copy(
                    lastActionEpochDay = nextPrimary.newLastActionEpochDay,
                    nextDueEpochDay = nextPrimary.newNextDueEpochDay,
                    quotaCurrent = nextPrimary.newQuotaCurrent,
                    balanceOrThreshold = nextPrimary.newBalance
                )
            )
            sniffDao.markCardHandled(primary.id)

            val primaryLogId = logDao.insert(
                KeepAliveLogEntity(
                    cardId = primary.id,
                    actionDateEpochDay = actionDateEpochDay,
                    actionType = actionType,
                    amountDelta = nextPrimary.amountDelta,
                    prevLastActionEpochDay = primary.lastActionEpochDay,
                    prevNextDueEpochDay = primary.nextDueEpochDay,
                    prevQuotaCurrent = primary.quotaCurrent,
                    prevBalance = primary.balanceOrThreshold,
                    note = note
                )
            )

            var partnerLogId: Long? = null
            var partnerTitle: String? = null
            if (alsoCheckInBuddy && primary.buddyCardId != null) {
                val partner = cardDao.getCardById(primary.buddyCardId)
                if (partner != null && !partner.isArchived) {
                    val partnerAction = if (partner.cardType == CardType.BANK_CARD) {
                        ActionType.TRANSFER_IN
                    } else {
                        ActionType.MANUAL_CHECK
                    }
                    val nextPartner = CardRuleCalculator.calculateAfterCheckIn(
                        card = partner,
                        actionType = partnerAction,
                        actionDateEpochDay = actionDateEpochDay
                    )
                    cardDao.update(
                        partner.copy(
                            lastActionEpochDay = nextPartner.newLastActionEpochDay,
                            nextDueEpochDay = nextPartner.newNextDueEpochDay,
                            quotaCurrent = nextPartner.newQuotaCurrent,
                            balanceOrThreshold = nextPartner.newBalance
                        )
                    )
                    sniffDao.markCardHandled(partner.id)
                    partnerLogId = logDao.insert(
                        KeepAliveLogEntity(
                            cardId = partner.id,
                            actionDateEpochDay = actionDateEpochDay,
                            actionType = partnerAction,
                            amountDelta = nextPartner.amountDelta,
                            prevLastActionEpochDay = partner.lastActionEpochDay,
                            prevNextDueEpochDay = partner.nextDueEpochDay,
                            prevQuotaCurrent = partner.quotaCurrent,
                            prevBalance = partner.balanceOrThreshold,
                            linkedPartnerLogId = primaryLogId,
                            note = "由 ${primary.title} 互转联动打卡"
                        )
                    )
                    val insertedPrimary = logDao.getById(primaryLogId)
                    if (insertedPrimary != null) {
                        logDao.update(insertedPrimary.copy(linkedPartnerLogId = partnerLogId))
                    }
                    partnerTitle = partner.title
                }
            }

            val nextDateStr = LocalDate.ofEpochDay(nextPrimary.newNextDueEpochDay).toString()
            val msg = when {
                !nextPrimary.expiryExtended -> "已记录消费（该卡需充值才延长有效期）"
                partnerTitle != null -> "已顺延至 $nextDateStr（连带刷新 $partnerTitle）"
                else -> "已顺延至 $nextDateStr"
            }

            CheckInResult(
                primaryLogId = primaryLogId,
                partnerLogId = partnerLogId,
                primaryCardTitle = primary.title,
                partnerCardTitle = partnerTitle,
                newNextDueEpochDay = nextPrimary.newNextDueEpochDay,
                expiryExtended = nextPrimary.expiryExtended,
                message = msg
            )
        }
    }

    suspend fun undoCheckIn(logId: Long): Boolean {
        return db.withTransaction {
            val log = logDao.getById(logId) ?: return@withTransaction false
            restoreSingleLog(log)
            if (log.linkedPartnerLogId != null) {
                val partnerLog = logDao.getById(log.linkedPartnerLogId)
                if (partnerLog != null) {
                    restoreSingleLog(partnerLog)
                }
            }
            true
        }
    }

    private suspend fun restoreSingleLog(log: KeepAliveLogEntity) {
        val card = cardDao.getCardById(log.cardId)
        if (card != null) {
            cardDao.update(
                card.copy(
                    lastActionEpochDay = log.prevLastActionEpochDay,
                    nextDueEpochDay = log.prevNextDueEpochDay,
                    quotaCurrent = log.prevQuotaCurrent,
                    balanceOrThreshold = log.prevBalance
                )
            )
        }
        logDao.delete(log)
    }
}
