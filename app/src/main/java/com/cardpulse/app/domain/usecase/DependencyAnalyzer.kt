package com.cardpulse.app.domain.usecase

import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CardType
import com.cardpulse.app.domain.model.CardComputedState
import com.cardpulse.app.domain.model.SimDependencyNode

object DependencyAnalyzer {
    fun buildDependencyTree(
        allComputedStates: List<CardComputedState>,
        allActiveCards: List<CardEntity>
    ): List<SimDependencyNode> {
        val bankCardsBySim = allActiveCards
            .filter { it.cardType == CardType.BANK_CARD && it.boundSimCardId != null }
            .groupBy { it.boundSimCardId!! }

        return allComputedStates
            .filter { it.card.cardType == CardType.SIM_CARD }
            .map { simState ->
                SimDependencyNode(
                    simState = simState,
                    boundBankCards = bankCardsBySim[simState.card.id].orEmpty(),
                    boundServices = simState.boundServices
                )
            }
            .sortedByDescending { it.boundBankCards.size * 2 + it.boundServices.size }
    }
}
