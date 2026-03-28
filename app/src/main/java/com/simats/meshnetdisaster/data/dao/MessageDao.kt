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

    @Query("SELECT COUNT(*) FROM messages WHERE direction = 'OUT' AND status IN (0,1)")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT MAX(updatedAt) FROM messages")
    fun observeLatestActivityTime(): Flow<Long?>

    @Query(
        """
        SELECT COUNT(*) FROM messages
        WHERE direction = 'OUT'
          AND hopCount > 0
          AND createdAt >= :startOfDayMillis
        """
    )
    fun observeRelayedTodayCount(startOfDayMillis: Long): Flow<Int>

    @Query(
        """
        UPDATE messages
        SET status = 3,
            updatedAt = :updatedAt
        WHERE direction = 'OUT'
          AND status = 1
        """
    )
    suspend fun markAllSentOutAsFailed(
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        DELETE FROM messages
        WHERE direction = 'OUT'
          AND status = 2
        """
    )
    suspend fun clearDeliveredOutbox()

    @Query("DELETE FROM messages")
    suspend fun clearAll()
}