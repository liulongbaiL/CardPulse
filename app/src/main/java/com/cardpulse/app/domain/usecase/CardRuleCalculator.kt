package com.cardpulse.app.domain.usecase

import com.cardpulse.app.data.local.entity.ActionType
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.QuotaPeriodUnit
import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.data.local.entity.TopUpExtendMode
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.ImportanceTier
import com.cardpulse.app.domain.model.PulseHealthStatus
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max

object CardRuleCalculator {
    private val json = Json { ignoreUnknownKeys = true }

    data class NextStateAfterCheckIn(
        val newLastActionEpochDay: Long,
        val newNextDueEpochDay: Long,
        val newQuotaCurrent: Int,
        val newBalance: Double,
        val amountDelta: Double,
        val expiryExtended: Boolean
    )

    fun evaluate(
        card: CardEntity,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        warningDays: Int = 30,
        urgentDays: Int = 7,
        location: CarrierLocationEntity? = null,
        buddyCard: CardEntity? = null,
        boundSimCard: CardEntity? = null,
        boundBanksCount: Int = 0
    ): CardComputedState {
        val remainingDays = card.nextDueEpochDay - todayEpochDay
        val graceRemainingDays = (card.nextDueEpochDay + card.graceDays) - todayEpochDay

        val baseStatus = when {
            remainingDays > warningDays -> PulseHealthStatus.SAFE
            remainingDays > urgentDays -> PulseHealthStatus.BATCHABLE
            remainingDays >= 0 -> PulseHealthStatus.URGENT
            card.graceDays > 0 && graceRemainingDays >= 0 -> PulseHealthStatus.GRACE_RESCUE
            else -> PulseHealthStatus.EXPIRED
        }

        val needsTopUpFirst = card.cardType == CardType.SIM_CARD &&
            card.singleActionCost > 0.0 &&
            card.balanceOrThreshold < card.singleActionCost

        val finalStatus = if (needsTopUpFirst && baseStatus == PulseHealthStatus.SAFE) {
            PulseHealthStatus.BATCHABLE
        } else if (needsTopUpFirst && baseStatus == PulseHealthStatus.BATCHABLE) {
            PulseHealthStatus.URGENT
        } else {
            baseStatus
        }

        val totalSpan = max(1L, card.nextDueEpochDay - card.lastActionEpochDay)
        val elapsed = (todayEpochDay - card.lastActionEpochDay).coerceIn(0L, totalSpan)
        val progress = when (card.ruleModel) {
            RuleModel.PERIOD_QUOTA -> {
                if (card.quotaTarget > 0) (card.quotaCurrent.toFloat() / card.quotaTarget.toFloat()).coerceIn(0f, 1f)
                else 1f
            }
            else -> (1f - elapsed.toFloat() / totalSpan.toFloat()).coerceIn(0f, 1f)
        }

        val expWarnDays = computeCardExpiryWarningDays(card.cardExpiryYearMonth, todayEpochDay)
        val boundServices = parseBoundServices(card.boundServicesJson)
        val totalDeps = boundBanksCount + boundServices.size
        val tier = when {
            card.cardType == CardType.SIM_CARD && (totalDeps >= 3 || boundBanksCount >= 2) -> ImportanceTier.TIER_S_CORE
            card.cardType == CardType.SIM_CARD && totalDeps >= 1 -> ImportanceTier.TIER_A_BOUND
            else -> ImportanceTier.TIER_C_STANDALONE
        }

        return CardComputedState(
            card = card,
            location = location,
            buddyCard = buddyCard,
            boundSimCard = boundSimCard,
            boundBanksCount = boundBanksCount,
            boundServices = boundServices,
            remainingDays = remainingDays,
            graceRemainingDays = graceRemainingDays,
            progressFraction = progress,
            healthStatus = finalStatus,
            needsTopUpFirst = needsTopUpFirst,
            cardExpWarningDays = expWarnDays,
            importanceTier = tier
        )
    }

    fun calculateAfterCheckIn(
        card: CardEntity,
        actionType: ActionType,
        actionDateEpochDay: Long = LocalDate.now().toEpochDay(),
        customAmount: Double? = null
    ): NextStateAfterCheckIn {
        var newBalance = card.balanceOrThreshold
        var amountDelta = 0.0

        if (card.cardType == CardType.SIM_CARD) {
            when (actionType) {
                ActionType.TOP_UP -> {
                    val recharge = customAmount ?: card.minTopUpAmount
                    if (recharge > 0.0) {
                        newBalance += recharge
                        amountDelta = recharge
                    }
                }
                ActionType.SMS_OUT, ActionType.CALL_OUT, ActionType.DATA_USE -> {
                    val cost = customAmount ?: card.singleActionCost
                    if (cost > 0.0) {
                        newBalance = max(0.0, newBalance - cost)
                        amountDelta = -cost
                    }
                }
                else -> Unit
            }
        }

        val cycle = max(1, card.cycleDays)
        return when (card.ruleModel) {
            RuleModel.ROLLING_WINDOW -> {
                NextStateAfterCheckIn(
                    newLastActionEpochDay = actionDateEpochDay,
                    newNextDueEpochDay = actionDateEpochDay + cycle,
                    newQuotaCurrent = card.quotaCurrent,
                    newBalance = newBalance,
                    amountDelta = amountDelta,
                    expiryExtended = true
                )
            }
            RuleModel.TOPUP_EXPIRY -> {
                if (actionType == ActionType.TOP_UP) {
                    val baseDay = when (card.topUpExtendMode) {
                        TopUpExtendMode.FROM_ACTION_DATE -> actionDateEpochDay
                        TopUpExtendMode.FROM_CURRENT_EXPIRY -> max(actionDateEpochDay, card.nextDueEpochDay)
                    }
                    NextStateAfterCheckIn(
                        newLastActionEpochDay = actionDateEpochDay,
                        newNextDueEpochDay = baseDay + cycle,
                        newQuotaCurrent = card.quotaCurrent,
                        newBalance = newBalance,
                        amountDelta = amountDelta,
                        expiryExtended = true
                    )
                } else {
                    // Non-top-up action on a hard-expiry SIM logs consumption without extending expiry
                    NextStateAfterCheckIn(
                        newLastActionEpochDay = card.lastActionEpochDay,
                        newNextDueEpochDay = card.nextDueEpochDay,
                        newQuotaCurrent = card.quotaCurrent,
                        newBalance = newBalance,
                        amountDelta = amountDelta,
                        expiryExtended = false
                    )
                }
            }
            RuleModel.PERIOD_QUOTA -> {
                val target = max(1, card.quotaTarget)
                val nextQuota = card.quotaCurrent + 1
                val reached = nextQuota >= target
                val nextDue = if (reached) {
                    computeNextQuotaPeriodEnd(actionDateEpochDay, card.quotaPeriodUnit, cycle)
                } else {
                    card.nextDueEpochDay
                }
                NextStateAfterCheckIn(
                    newLastActionEpochDay = actionDateEpochDay,
                    newNextDueEpochDay = nextDue,
                    newQuotaCurrent = if (reached) target else nextQuota,
                    newBalance = newBalance,
                    amountDelta = amountDelta,
                    expiryExtended = reached
                )
            }
            RuleModel.STATIC_MILESTONE -> {
                val nextDue = if (cycle > 1) actionDateEpochDay + cycle else card.nextDueEpochDay
                NextStateAfterCheckIn(
                    newLastActionEpochDay = actionDateEpochDay,
                    newNextDueEpochDay = nextDue,
                    newQuotaCurrent = card.quotaCurrent,
                    newBalance = newBalance,
                    amountDelta = amountDelta,
                    expiryExtended = cycle > 1
                )
            }
        }
    }

    private fun computeNextQuotaPeriodEnd(
        actionDateEpochDay: Long,
        unit: QuotaPeriodUnit,
        fallbackCycleDays: Int
    ): Long {
        val date = LocalDate.ofEpochDay(actionDateEpochDay)
        return when (unit) {
            QuotaPeriodUnit.CALENDAR_MONTH -> date.plusMonths(1).withDayOfMonth(
                date.plusMonths(1).lengthOfMonth()
            ).toEpochDay()
            QuotaPeriodUnit.CALENDAR_YEAR -> LocalDate.of(date.year + 1, 12, 31).toEpochDay()
            QuotaPeriodUnit.ANNIVERSARY_YEAR -> actionDateEpochDay + max(30, fallbackCycleDays)
        }
    }

    fun computeCardExpiryWarningDays(yearMonthStr: String?, todayEpochDay: Long): Long? {
        if (yearMonthStr.isNullOrBlank()) return null
        val ym = runCatching { YearMonth.parse(yearMonthStr.trim()) }.getOrNull() ?: return null
        val endOfMonth = ym.atEndOfMonth().toEpochDay()
        val daysLeft = endOfMonth - todayEpochDay
        return if (daysLeft <= 60L) daysLeft else null
    }

    fun parseBoundServices(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(rawJson) }.getOrDefault(emptyList())
    }
}
