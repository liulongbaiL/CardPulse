package com.cardpulse.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "carrier_locations")
data class CarrierLocationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val category: LocationCategory,
    val requiresSwapAction: Boolean,
    val sortOrder: Int = 0
)
