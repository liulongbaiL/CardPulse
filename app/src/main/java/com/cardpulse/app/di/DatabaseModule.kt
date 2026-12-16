package com.cardpulse.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cardpulse.app.core.security.KeystoreManager
import com.cardpulse.app.data.local.CardPulseDatabase
import com.cardpulse.app.data.local.dao.CardDao
import com.cardpulse.app.data.local.dao.CarrierLocationDao
import com.cardpulse.app.data.local.dao.KeepAliveLogDao
import com.cardpulse.app.data.local.dao.SniffDao
import com.cardpulse.app.data.preset.PresetTemplates
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keystoreManager: KeystoreManager
    ): CardPulseDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = keystoreManager.getOrCreateDatabasePassphrase()
        // clearPassphrase = true instructs SQLCipher to zeroize the byte array immediately after opening
        val factory = SupportOpenHelperFactory(passphrase, null, true)

        return Room.databaseBuilder(
            context,
            CardPulseDatabase::class.java,
            "cardpulse_encrypted.db"
        )
            .openHelperFactory(factory)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    PresetTemplates.defaultLocations.forEach { loc ->
                        db.execSQL(
                            "INSERT INTO carrier_locations (name, category, requiresSwapAction, sortOrder) VALUES (?, ?, ?, ?)",
                            arrayOf(
                                loc.name,
                                loc.category.name,
                                if (loc.requiresSwapAction) 1 else 0,
                                loc.sortOrder
                            )
                        )
                    }
                }
            })
            .build()
    }

    @Provides fun provideCardDao(db: CardPulseDatabase): CardDao = db.cardDao()
    @Provides fun provideCarrierLocationDao(db: CardPulseDatabase): CarrierLocationDao = db.carrierLocationDao()
    @Provides fun provideKeepAliveLogDao(db: CardPulseDatabase): KeepAliveLogDao = db.keepAliveLogDao()
    @Provides fun provideSniffDao(db: CardPulseDatabase): SniffDao = db.sniffDao()
}
