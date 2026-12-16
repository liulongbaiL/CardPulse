package com.cardpulse.app.domain.usecase

import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.TcoCardItem
import com.cardpulse.app.domain.model.TcoSummary
import kotlin.math.max

object TcoCalculator {
    fun calculate(
        states: List<CardComputedState>,
        exchangeRatesToCny: Map<String, Double>,
        declutterCnyThreshold: Double = 50.0
    ): TcoSummary {
        val byCurrency = mutableMapOf<String, Double>()
        val items = states.map { state ->
            val card = state.card
            val cycle = max(1, card.cycleDays)
            val actionAnnual = when (card.ruleModel) {
                RuleModel.TOPUP_EXPIRY -> {
                    val base = if (card.singleActionCost > 0.0) card.singleActionCost else card.minTopUpAmount
                    (365.0 / cycle) * base
                }
                else -> (365.0 / cycle) * card.singleActionCost
            }
            val annualOriginal = card.monthlyFixedFee * 12.0 + card.annualFixedFee + actionAnnual
            val rate = exchangeRatesToCny[card.currency.uppercase()] ?: 1.0
            val annualCny = annualOriginal * rate

            if (annualOriginal > 0.0) {
                byCurrency[card.currency] = (byCurrency[card.currency] ?: 0.0) + annualOriginal
            }

            val isDeclutter = annualCny >= declutterCnyThreshold &&
                state.boundBanksCount == 0 &&
                state.boundServices.isEmpty()

            TcoCardItem(
                card = card,
                annualOriginalCost = annualOriginal,
                annualCnyCost = annualCny,
                isDeclutterCandidate = isDeclutter
            )
        }.sortedByDescending { it.annualCnyCost }

        val totalCny = items.sumOf { it.annualCnyCost }
        return TcoSummary(
            totalAnnualCny = totalCny,
            monthlyAverageCny = totalCny / 12.0,
            byCurrency = byCurrency.toMap(),
            items = items,
            declutterCandidates = items.filter { it.isDeclutterCandidate }
        )
    }
}
