package com.cardpulse.app.domain.model

import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import kotlinx.serialization.Serializable

enum class PulseHealthStatus {
    SAFE,
    BATCHABLE,
    URGENT,
    GRACE_RESCUE,
    EXPIRED
}

enum class ImportanceTier {
    TIER_S_CORE,
    TIER_A_BOUND,
    TIER_C_STANDALONE
}

@Serializable
data class VaultSecret(
    val pin1: String = "",
    val puk1: String = "",
    val iccid: String = "",
    val fpsId: String = "",
    val kycIdExpiry: String = "",
    val secretNote: String = ""
)

data class CardComputedState(
    val card: CardEntity,
    val location: CarrierLocationEntity? = null,
    val buddyCard: CardEntity? = null,
    val boundSimCard: CardEntity? = null,
    val boundBanksCount: Int = 0,
    val boundServices: List<String> = emptyList(),
    val remainingDays: Long,
    val graceRemainingDays: Long,
    val progressFraction: Float,
    val healthStatus: PulseHealthStatus,
    val needsTopUpFirst: Boolean,
    val cardExpWarningDays: Long?,
    val importanceTier: ImportanceTier
)

data class BatchGroup(
    val location: CarrierLocationEntity,
    val triggerCard: CardComputedState,
    val alignableCards: List<CardComputedState>
) {
    val allCards: List<CardComputedState> get() = listOf(triggerCard) + alignableCards
}

data class SimDependencyNode(
    val simState: CardComputedState,
    val boundBankCards: List<CardEntity>,
    val boundServices: List<String>
)

data class TcoCardItem(
    val card: CardEntity,
    val annualOriginalCost: Double,
    val annualCnyCost: Double,
    val isDeclutterCandidate: Boolean
)

data class TcoSummary(
    val totalAnnualCny: Double,
    val monthlyAverageCny: Double,
    val byCurrency: Map<String, Double>,
    val items: List<TcoCardItem>,
    val declutterCandidates: List<TcoCardItem>
)

data class CheckInResult(
    val primaryLogId: Long,
    val partnerLogId: Long?,
    val primaryCardTitle: String,
    val partnerCardTitle: String?,
    val newNextDueEpochDay: Long,
    val expiryExtended: Boolean,
    val message: String
)
