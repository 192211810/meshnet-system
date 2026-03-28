package com.simats.meshnetdisaster.data.repo

import com.simats.meshnetdisaster.data.dao.MessageDao
import com.simats.meshnetdisaster.data.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

class MessageRepository(
    private val messageDao: MessageDao
) {

    fun observeAll(): Flow<List<MessageEntity>> =
        messageDao.observeAll()

    fun observeInbox(): Flow<List<MessageEntity>> =
        messageDao.observeInbox()

    fun observeOutbox(): Flow<List<MessageEntity>> =
        messageDao.observeOutbox()

    fun observePendingCount(): Flow<Int> =
        messageDao.observePendingCount()

    fun observeLatestActivityTime(): Flow<Long?> =
        messageDao.observeLatestActivityTime()

    fun observeRelayedTodayCount(startOfDayMillis: Long): Flow<Int> =
        messageDao.observeRelayedTodayCount(startOfDayMillis)

    suspend fun getPendingOutbox(): List<MessageEntity> =
        messageDao.getPendingOutbox()

    suspend fun upsert(message: MessageEntity): Long =
        messageDao.upsert(message)

    suspend fun upsertAll(messages: List<MessageEntity>) =
        messageDao.upsertAll(messages)

    suspend fun updateStatus(id: Long, newStatus: Int) =
        messageDao.updateStatus(id, newStatus)

    suspend fun markSent(messageId: String) {
        messageDao.updateOutStatusByMessageId(
            messageId = messageId,
            newStatus = 1
        )
    }

    suspend fun markDelivered(messageId: String) {
        messageDao.updateOutStatusByMessageId(
            messageId = messageId,
            newStatus = 2
        )
    }

    suspend fun markAllSentOutAsFailed() =
        messageDao.markAllSentOutAsFailed()

    suspend fun clearDeliveredOutbox() =
        messageDao.clearDeliveredOutbox()

    suspend fun clearAll() =
        messageDao.clearAll()
}