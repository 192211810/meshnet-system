package com.simats.meshnetdisaster.data.repo

import com.simats.meshnetdisaster.data.dao.PeerDao
import com.simats.meshnetdisaster.data.entity.PeerEntity
import kotlinx.coroutines.flow.Flow

class PeerRepository(
    private val peerDao: PeerDao
) {

    fun observePeers(): Flow<List<PeerEntity>> = peerDao.observePeers()

    fun observeConnectedPeers(): Flow<List<PeerEntity>> = peerDao.observeConnectedPeers()

    fun observeConnectedCount(): Flow<Int> = peerDao.observeConnectedCount()

    suspend fun upsert(peer: PeerEntity) = peerDao.upsert(peer)

    suspend fun upsertAll(peers: List<PeerEntity>) = peerDao.upsertAll(peers)

    suspend fun setConnected(deviceId: String, connected: Boolean) {
        peerDao.setConnected(deviceId = deviceId, connected = connected)
    }

    suspend fun clearConnectedFlags() = peerDao.clearConnectedFlags()

    suspend fun touch(deviceId: String) {
        peerDao.touch(deviceId = deviceId)
    }

    suspend fun getLatestPeer(): PeerEntity? = peerDao.getLatestPeer()

    suspend fun clearAll() = peerDao.clearAll()
}