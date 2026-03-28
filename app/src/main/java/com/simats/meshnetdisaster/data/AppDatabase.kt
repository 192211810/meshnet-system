package com.simats.meshnetdisaster.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.simats.meshnetdisaster.data.dao.LogDao
import com.simats.meshnetdisaster.data.dao.MessageDao
import com.simats.meshnetdisaster.data.dao.PeerDao
import com.simats.meshnetdisaster.data.entity.LogEntity
import com.simats.meshnetdisaster.data.entity.MessageEntity
import com.simats.meshnetdisaster.data.entity.PeerEntity

@Database(
    entities = [MessageEntity::class, PeerEntity::class, LogEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun peerDao(): PeerDao
    abstract fun logDao(): LogDao
}