package com.cardpulse.app.domain.usecase

import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.domain.model.CardComputedState
import java.time.LocalDate

object CardStateMapper {
    fun mapAll(
        cards: List<CardEntity>,
        locations: List<CarrierLocationEntity>,
        prefs: UserPreferences,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): List<CardComputedState> {
        val locById = locations.associateBy { it.id }
        val cardById = cards.associateBy { it.id }
        val boundBankCounts = cards
            .filter { it.cardType == CardType.BANK_CARD && it.boundSimCardId != null }
            .groupingBy { it.boundSimCardId!! }
            .eachCount()

        return cards.map { card ->
            CardRuleCalculator.evaluate(
                card = card,
                todayEpochDay = todayEpochDay,
                warningDays = prefs.warningDays,
                urgentDays = prefs.urgentDays,
                location = card.locationId?.let { locById[it] },
                buddyCard = card.buddyCardId?.let { cardById[it] },
                boundSimCard = card.boundSimCardId?.let { cardById[it] },
                boundBanksCount = boundBankCounts[card.id] ?: 0
            )
        }.sortedBy { it.remainingDays }
    }
}
