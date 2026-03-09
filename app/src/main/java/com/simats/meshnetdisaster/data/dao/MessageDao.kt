package com.simats.meshnetdisaster.data.dao

import androidx.room.*
import com.simats.meshnetdisaster.data.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE direction = 'IN' ORDER BY createdAt DESC")
    fun observeInbox(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE direction = 'OUT' ORDER BY createdAt DESC")
    fun observeOutbox(): Flow<List<MessageEntity>>

    @Query("UPDATE messages SET status = :newStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        newStatus: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    // ✅ ACK should update only the OUT copy
    @Query(
        """
        UPDATE messages
        SET status = :newStatus,
            updatedAt = :updatedAt
        WHERE messageId = :messageId
          AND direction = 'OUT'
        """
    )
    suspend fun updateOutStatusByMessageId(
        messageId: String,
        newStatus: Int,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM messages WHERE direction = 'OUT' AND status IN (0,1) ORDER BY createdAt ASC")
    suspend fun getPendingOutbox(): List<MessageEntity>

    @Query("DELETE FROM messages")
    suspend fun clearAll()
}