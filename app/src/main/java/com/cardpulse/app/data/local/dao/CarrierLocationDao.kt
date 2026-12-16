package com.cardpulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.cardpulse.app.data.local.entity.CarrierLocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CarrierLocationDao {
    @Query("SELECT * FROM carrier_locations ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CarrierLocationEntity>>

    @Query("SELECT * FROM carrier_locations ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CarrierLocationEntity>

    @Query("SELECT * FROM carrier_locations WHERE id = :id")
    suspend fun getById(id: Long): CarrierLocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(location: CarrierLocationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(locations: List<CarrierLocationEntity>)

    @Update
    suspend fun update(location: CarrierLocationEntity)

    @Delete
    suspend fun delete(location: CarrierLocationEntity)

    @Query("DELETE FROM carrier_locations")
    suspend fun deleteAll()
}
