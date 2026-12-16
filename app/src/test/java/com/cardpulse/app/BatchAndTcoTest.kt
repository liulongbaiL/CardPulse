package com.cardpulse.app

import com.cardpulse.app.core.datastore.UserPreferences
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.LocationCategory
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.domain.usecase.BatchAlignmentUseCase
import com.cardpulse.app.domain.usecase.CardRuleCalculator
import com.cardpulse.app.domain.usecase.TcoCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BatchAndTcoTest {

    @Test
    fun batchAlignment_groupsDrawerCardsWithinWindow() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val drawer = CarrierLocationEntity(id = 6, name = "书桌卡册", category = LocationCategory.DRAWER_BINDER, requiresSwapAction = true)

        val cardA = CardEntity(
            id = 1, cardType = CardType.SIM_CARD, title = "giffgaff A", institutionOrCarrier = "giffgaff",
            locationId = 6, ruleModel = RuleModel.ROLLING_WINDOW, cycleDays = 180,
            lastActionEpochDay = today - 170, nextDueEpochDay = today + 10
        )
        val cardB = CardEntity(
            id = 2, cardType = CardType.SIM_CARD, title = "Vodafone B", institutionOrCarrier = "Vodafone",
            locationId = 6, ruleModel = RuleModel.ROLLING_WINDOW, cycleDays = 180,
            lastActionEpochDay = today - 145, nextDueEpochDay = today + 35
        )
        val cardC = CardEntity(
            id = 3, cardType = CardType.SIM_CARD, title = "Far Away C", institutionOrCarrier = "Other",
            locationId = 6, ruleModel = RuleModel.ROLLING_WINDOW, cycleDays = 180,
            lastActionEpochDay = today - 50, nextDueEpochDay = today + 130
        )

        val states = listOf(cardA, cardB, cardC).map {
            CardRuleCalculator.evaluate(it, todayEpochDay = today, location = drawer)
        }
        val groups = BatchAlignmentUseCase.findBatchGroups(states, triggerWindowDays = 14, batchWindowDays = 45)
        assertEquals(1, groups.size)
        assertEquals("giffgaff A", groups.first().triggerCard.card.title)
        assertEquals(1, groups.first().alignableCards.size)
        assertEquals("Vodafone B", groups.first().alignableCards.first().card.title)
    }

    @Test
    fun tcoCalculator_detectsHighCostUnusedCard() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val ultra = CardEntity(
            id = 10, cardType = CardType.SIM_CARD, title = "Ultra PayGo 吃灰号", institutionOrCarrier = "Ultra",
            currency = "USD", monthlyFixedFee = 3.0, cycleDays = 90,
            lastActionEpochDay = today, nextDueEpochDay = today + 90
        )
        val state = CardRuleCalculator.evaluate(ultra, todayEpochDay = today)
        val summary = TcoCalculator.calculate(listOf(state), UserPreferences.DEFAULT_RATES)

        assertEquals(36.0 * 7.25, summary.totalAnnualCny, 0.01)
        assertEquals(1, summary.declutterCandidates.size)
        assertTrue(summary.declutterCandidates.first().isDeclutterCandidate)
    }
}
