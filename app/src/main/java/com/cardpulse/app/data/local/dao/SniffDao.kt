package com.cardpulse.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cardpulse.app.data.local.entity.SniffSuggestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SniffDao {
    @Query("SELECT * FROM sniff_suggestions WHERE isHandled = 0 ORDER BY detectedAtMillis DESC")
    fun observePending(): Flow<List<SniffSuggestionEntity>>

    @Query("SELECT MAX(detectedAtMillis) FROM sniff_suggestions WHERE cardId = :cardId")
    suspend fun getLastDetectedMillis(cardId: Long): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SniffSuggestionEntity): Long

    @Query("UPDATE sniff_suggestions SET isHandled = 1 WHERE id = :id")
    suspend fun markHandled(id: Long)

    @Query("UPDATE sniff_suggestions SET isHandled = 1 WHERE cardId = :cardId")
    suspend fun markCardHandled(cardId: Long)

    @Query("DELETE FROM sniff_suggestions")
    suspend fun deleteAll()
}
