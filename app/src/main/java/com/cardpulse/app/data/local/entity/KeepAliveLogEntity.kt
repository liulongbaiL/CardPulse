package com.cardpulse.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "keep_alive_logs",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cardId"]),
        Index(value = ["actionEpochMillis"])
    ]
)
data class KeepAliveLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cardId: Long,
    val actionEpochMillis: Long = System.currentTimeMillis(),
    val actionDateEpochDay: Long,
    val actionType: ActionType,
    val amountDelta: Double = 0.0,
    val prevLastActionEpochDay: Long,
    val prevNextDueEpochDay: Long,
    val prevQuotaCurrent: Int,
    val prevBalance: Double,
    val linkedPartnerLogId: Long? = null,
    val note: String = ""
)
