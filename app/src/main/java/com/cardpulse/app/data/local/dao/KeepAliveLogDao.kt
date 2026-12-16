package com.cardpulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.cardpulse.app.data.local.entity.KeepAliveLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeepAliveLogDao {
    @Query("SELECT * FROM keep_alive_logs WHERE cardId = :cardId ORDER BY actionEpochMillis DESC")
    fun observeLogsForCard(cardId: Long): Flow<List<KeepAliveLogEntity>>

    @Query("SELECT * FROM keep_alive_logs ORDER BY actionEpochMillis DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 50): Flow<List<KeepAliveLogEntity>>

    @Query("SELECT * FROM keep_alive_logs WHERE id = :id")
    suspend fun getById(id: Long): KeepAliveLogEntity?

    @Query("SELECT * FROM keep_alive_logs ORDER BY id ASC")
    suspend fun getAll(): List<KeepAliveLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: KeepAliveLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<KeepAliveLogEntity>)

    @Update
    suspend fun update(log: KeepAliveLogEntity)

    @Delete
    suspend fun delete(log: KeepAliveLogEntity)

    @Query("DELETE FROM keep_alive_logs")
    suspend fun deleteAll()
}
