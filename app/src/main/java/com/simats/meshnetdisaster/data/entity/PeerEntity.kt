package com.simats.meshnetdisaster.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "peers")
data class PeerEntity(
    @PrimaryKey
    val deviceId: String,   // Wi-Fi Direct deviceAddress

    val nodeId: String? = null,  // app-level logical node id from HELLO

    val displayName: String = "Unknown",
    val role: String = "Civilian",

    val isConnected: Boolean = false,
    val lastSeenAt: Long = System.currentTimeMillis()
)