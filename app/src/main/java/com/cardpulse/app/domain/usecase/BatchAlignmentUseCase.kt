package com.cardpulse.app.domain.usecase

import com.cardpulse.app.data.local.entity.RuleModel
import com.cardpulse.app.domain.model.BatchGroup
import com.cardpulse.app.domain.model.CardComputedState

object BatchAlignmentUseCase {
    fun findBatchGroups(
        states: List<CardComputedState>,
        triggerWindowDays: Int = 14,
        batchWindowDays: Int = 45
    ): List<BatchGroup> {
        val swapStates = states.filter { it.location?.requiresSwapAction == true }
        val byLocation = swapStates.groupBy { it.location!!.id }

        val groups = mutableListOf<BatchGroup>()
        for ((_, locCards) in byLocation) {
            if (locCards.size < 2) continue
            val sorted = locCards.sortedBy { it.remainingDays }
            val trigger = sorted.first()
            if (trigger.remainingDays > triggerWindowDays) continue

            val alignable = sorted.drop(1).filter { candidate ->
                candidate.card.ruleModel == RuleModel.ROLLING_WINDOW &&
                    candidate.remainingDays in -30L..batchWindowDays.toLong()
            }
            if (alignable.isNotEmpty()) {
                groups.add(
                    BatchGroup(
                        location = trigger.location!!,
                        triggerCard = trigger,
                        alignableCards = alignable
                    )
                )
            }
        }
        return groups.sortedBy { it.triggerCard.remainingDays }
    }
}
