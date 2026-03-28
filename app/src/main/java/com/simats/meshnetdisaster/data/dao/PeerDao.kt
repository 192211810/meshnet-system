package com.simats.meshnetdisaster.data.dao

import androidx.room.*
import com.simats.meshnetdisaster.data.entity.PeerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PeerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(peer: PeerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(peers: List<PeerEntity>)

    @Query("SELECT * FROM peers ORDER BY lastSeenAt DESC")
    fun observePeers(): Flow<List<PeerEntity>>

    @Query("SELECT * FROM peers WHERE isConnected = 1 ORDER BY lastSeenAt DESC")
    fun observeConnectedPeers(): Flow<List<PeerEntity>>

    @Query("SELECT COUNT(*) FROM peers WHERE isConnected = 1")
    fun observeConnectedCount(): Flow<Int>

    @Query("UPDATE peers SET isConnected = :connected, lastSeenAt = :lastSeen WHERE deviceId = :deviceId")
    suspend fun setConnected(
        deviceId: String,
        connected: Boolean,
        lastSeen: Long = System.currentTimeMillis()
    )

    @Query("UPDATE peers SET isConnected = 0")
    suspend fun clearConnectedFlags()

    @Query("UPDATE peers SET lastSeenAt = :lastSeen WHERE deviceId = :deviceId")
    suspend fun touch(deviceId: String, lastSeen: Long = System.currentTimeMillis())

    @Query("SELECT * FROM peers ORDER BY lastSeenAt DESC LIMIT 1")
    suspend fun getLatestPeer(): PeerEntity?

    @Query("DELETE FROM peers")
    suspend fun clearAll()
}