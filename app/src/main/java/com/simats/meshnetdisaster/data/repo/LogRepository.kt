package com.simats.meshnetdisaster.data.repo

import com.simats.meshnetdisaster.data.dao.LogDao
import com.simats.meshnetdisaster.data.entity.LogEntity
import kotlinx.coroutines.flow.Flow

class LogRepository(
    private val logDao: LogDao
) {

    fun observeLatest(limit: Int): Flow<List<LogEntity>> =
        logDao.observeLatest(limit)

    suspend fun insert(log: LogEntity) =
        logDao.insert(log)

    suspend fun add(level: String, tag: String, message: String) {
        insert(LogEntity(level = level, tag = tag, message = message))
    }

    suspend fun clearAll() =
        logDao.clearAll()
}