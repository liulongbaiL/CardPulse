package com.cardpulse.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = CarrierLocationEntity::class,
            parentColumns = ["id"],
            childColumns = ["locationId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["nextDueEpochDay"]),
        Index(value = ["locationId"]),
        Index(value = ["boundSimCardId"]),
        Index(value = ["buddyCardId"])
    ]
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cardType: CardType,
    val title: String,
    val institutionOrCarrier: String,
    val regionCode: String = "HK",
    val currency: String = "HKD",
    val identifier: String = "",
    val subCategory: String = "",
    val locationId: Long? = null,
    val slotDetail: String = "",
    val ruleModel: RuleModel = RuleModel.ROLLING_WINDOW,
    val cycleDays: Int = 180,
    val topUpExtendMode: TopUpExtendMode = TopUpExtendMode.FROM_ACTION_DATE,
    val quotaTarget: Int = 6,
    val quotaCurrent: Int = 0,
    val quotaPeriodUnit: QuotaPeriodUnit = QuotaPeriodUnit.CALENDAR_YEAR,
    val graceDays: Int = 30,
    val lastActionEpochDay: Long,
    val nextDueEpochDay: Long,
    val cardExpiryYearMonth: String? = null,
    val balanceOrThreshold: Double = 0.0,
    val singleActionCost: Double = 0.0,
    val monthlyFixedFee: Double = 0.0,
    val annualFixedFee: Double = 0.0,
    val minTopUpAmount: Double = 0.0,
    val topUpGuide: String = "",
    val recommendedActionText: String = "",
    val buddyCardId: Long? = null,
    val inboundCountsAsActive: Boolean = true,
    val chargesOnIncomingSms: Boolean = false,
    val smsSendMode: SmsSendMode = SmsSendMode.SYSTEM_INTENT,
    val smsRecipientOverride: String = "",
    val smsTemplate: String = "KeepAlive {date}",
    val ussdCode: String = "",
    val targetAppPackage: String = "",
    val sniffKeywords: String = "",
    val boundSimCardId: Long? = null,
    val boundServicesJson: String = "[]",
    val vaultSecretJson: String = "{}",
    val calendarEventId: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
