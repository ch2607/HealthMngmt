package com.example.HealthMngmt.db

import androidx.room.*
import com.example.HealthMngmt.HistoryItem
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HistoryItem)

    @Delete
    suspend fun delete(item: HistoryItem)

    @Query("DELETE FROM history")
    suspend fun deleteAll()

    @Query("SELECT * FROM history ORDER BY id DESC")
    fun getAllFlow(): Flow<List<HistoryItem>>

    @Query("SELECT * FROM history ORDER BY id DESC")
    suspend fun getAll(): List<HistoryItem>

}
