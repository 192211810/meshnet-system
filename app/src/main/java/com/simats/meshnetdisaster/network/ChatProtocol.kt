package com.simats.meshnetdisaster.network

import org.json.JSONObject
import java.util.UUID

data class ChatPacket(
    val messageId: String = UUID.randomUUID().toString(),
    val senderNodeId: String,
    val receiverNodeId: String? = null,
    val type: String = "CHAT",
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toJsonLine(): String {
        val o = JSONObject()
        o.put("type", "CHAT")
        o.put("messageId", messageId)
        o.put("senderNodeId", senderNodeId)
        if (receiverNodeId != null) o.put("receiverNodeId", receiverNodeId)
        o.put("body", body)
        o.put("createdAt", createdAt)
        return o.toString()
    }

    companion object {
        fun fromJsonLine(line: String): ChatPacket? {
            return try {
                val o = JSONObject(line)
                if (o.optString("type") != "CHAT") return null
                ChatPacket(
                    messageId = o.getString("messageId"),
                    senderNodeId = o.getString("senderNodeId"),
                    receiverNodeId = o.optString("receiverNodeId").ifBlank { null },
                    body = o.getString("body"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}