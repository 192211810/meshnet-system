package com.simats.meshnetdisaster.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [
        // ✅ allow same messageId to exist once in IN and once in OUT
        Index(value = ["messageId", "direction"], unique = true),
        Index(value = ["direction"]),
        Index(value = ["status"]),
        Index(value = ["createdAt"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val messageId: String,

    val senderNodeId: String,
    val receiverNodeId: String? = null,

    val type: String,
    val body: String,

    // "IN" or "OUT"
    val direction: String,

    // 0=QUEUED, 1=SENT, 2=DELIVERED, 3=FAILED
    val status: Int = 0,

    val ttl: Int = 6,
    val hopCount: Int = 0,

    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)