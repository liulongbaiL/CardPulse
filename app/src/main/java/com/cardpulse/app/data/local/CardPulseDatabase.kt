package com.cardpulse.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.local.dao.KeepAliveLogDao
import com.cardpulse.app.data.local.dao.SniffDao
import com.cardpulse.app.data.local.entity.CardEntity
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import com.cardpulse.app.data.local.entity.KeepAliveLogEntity
import com.cardpulse.app.data.local.entity.SniffSuggestionEntity

@Database(
    entities = [
        CarrierLocationEntity::class,
        CardEntity::class,
        KeepAliveLogEntity::class,
        SniffSuggestionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class CardPulseDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun carrierLocationDao(): CarrierLocationDao
    abstract fun keepAliveLogDao(): KeepAliveLogDao
    abstract fun sniffDao(): SniffDao
}
