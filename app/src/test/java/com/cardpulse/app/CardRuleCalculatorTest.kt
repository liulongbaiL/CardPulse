package com.cardpulse.app

import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.QuotaPeriodUnit
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.data.local.entity.TopUpExtendMode
import com.cardpulse.app.domain.model.PulseHealthStatus
import com.cardpulse.app.domain.usecase.CardRuleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CardRuleCalculatorTest {

    @Test
    fun rollingWindow_extendsFromActionDayAndDeductsSmsCost() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val giffgaff = CardEntity(
            id = 1,
            cardType = CardType.SIM_CARD,
            title = "giffgaff",
            institutionOrCarrier = "giffgaff",
            currency = "GBP",
            ruleModel = RuleModel.ROLLING_WINDOW,
            cycleDays = 180,
            lastActionEpochDay = today - 150,
            nextDueEpochDay = today + 30,
            balanceOrThreshold = 5.0,
            singleActionCost = 0.30
        )

        val next = CardRuleCalculator.calculateAfterCheckIn(giffgaff, ActionType.SMS_OUT, today)
        assertTrue(next.expiryExtended)
        assertEquals(today + 180, next.newNextDueEpochDay)
        assertEquals(4.70, next.newBalance, 0.001)
        assertEquals(-0.30, next.amountDelta, 0.001)
    }

    @Test
    fun topUpHardExpiry_smsDoesNotExtend_topUpExtends() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val sosim = CardEntity(
            id = 2,
            cardType = CardType.SIM_CARD,
            title = "SoSIM",
            institutionOrCarrier = "3HK",
            currency = "HKD",
            ruleModel = RuleModel.TOPUP_EXPIRY,
            cycleDays = 365,
            topUpExtendMode = TopUpExtendMode.FROM_CURRENT_EXPIRY,
            lastActionEpochDay = today - 300,
            nextDueEpochDay = today + 65,
            balanceOrThreshold = 20.0,
            singleActionCost = 2.0,
            minTopUpAmount = 50.0
        )

        val smsResult = CardRuleCalculator.calculateAfterCheckIn(sosim, ActionType.SMS_OUT, today)
        assertFalse(smsResult.expiryExtended)
        assertEquals(today + 65, smsResult.newNextDueEpochDay)
        assertEquals(18.0, smsResult.newBalance, 0.001)

        val topUpResult = CardRuleCalculator.calculateAfterCheckIn(sosim, ActionType.TOP_UP, today, 50.0)
        assertTrue(topUpResult.expiryExtended)
        assertEquals(today + 65 + 365, topUpResult.newNextDueEpochDay)
        assertEquals(70.0, topUpResult.newBalance, 0.001)
    }

    @Test
    fun periodQuota_reachesTargetAndAdvancesNextYear() {
        val today = LocalDate.of(2026, 6, 15).toEpochDay()
        val creditCard = CardEntity(
            id = 3,
            cardType = CardType.BANK_CARD,
            title = "招商信用卡",
            institutionOrCarrier = "CMB",
            ruleModel = RuleModel.PERIOD_QUOTA,
            cycleDays = 365,
            quotaTarget = 6,
            quotaCurrent = 5,
            quotaPeriodUnit = QuotaPeriodUnit.CALENDAR_YEAR,
            lastActionEpochDay = today - 10,
            nextDueEpochDay = LocalDate.of(2026, 12, 31).toEpochDay()
        )

        val res = CardRuleCalculator.calculateAfterCheckIn(creditCard, ActionType.CARD_SWIPE, today)
        assertTrue(res.expiryExtended)
        assertEquals(6, res.newQuotaCurrent)
        assertEquals(LocalDate.of(2027, 12, 31).toEpochDay(), res.newNextDueEpochDay)
    }

    @Test
    fun evaluate_gracePeriodRescueAndLowBalance() {
        val today = LocalDate.of(2026, 12, 16).toEpochDay()
        val overdueSim = CardEntity(
            id = 4,
            cardType = CardType.SIM_CARD,
            title = "Vodafone UK",
            institutionOrCarrier = "Vodafone",
            ruleModel = RuleModel.ROLLING_WINDOW,
            cycleDays = 180,
            graceDays = 30,
            lastActionEpochDay = today - 190,
            nextDueEpochDay = today - 10,
            balanceOrThreshold = 0.10,
            singleActionCost = 0.30
        )

        val evaluated = CardRuleCalculator.evaluate(overdueSim, today)
        assertEquals(PulseHealthStatus.GRACE_RESCUE, evaluated.healthStatus)
        assertEquals(20L, evaluated.graceRemainingDays)
        assertTrue(evaluated.needsTopUpFirst)
    }
}
