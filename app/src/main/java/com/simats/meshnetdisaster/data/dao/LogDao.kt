package com.simats.meshnetdisaster.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.simats.meshnetdisaster.data.entity.LogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {

    @Query("""
        SELECT * FROM logs
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun observeLatest(limit: Int): Flow<List<LogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: LogEntity)

    @Query("DELETE FROM logs")
    suspend fun clearAll()
}