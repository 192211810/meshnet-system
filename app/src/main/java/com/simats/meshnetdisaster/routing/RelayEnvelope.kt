package com.simats.meshnetdisaster.routing

import org.json.JSONObject

data class RelayEnvelope(
    val messageId: String,
    val senderNodeId: String,
    val receiverNodeId: String?, // null = broadcast
    val type: String,
    val body: String,
    val ttl: Int,
    val hopCount: Int,
    val createdAt: Long
) {
    fun toJsonLine(): String {
        val o = JSONObject()
        o.put("kind", "ENVELOPE")
        o.put("messageId", messageId)
        o.put("senderNodeId", senderNodeId)
        o.put("receiverNodeId", receiverNodeId)
        o.put("type", type)
        o.put("body", body)
        o.put("ttl", ttl)
        o.put("hopCount", hopCount)
        o.put("createdAt", createdAt)
        return o.toString()
    }

    companion object {
        fun fromJsonLine(line: String): RelayEnvelope? {
            return try {
                val o = JSONObject(line)
                if (o.optString("kind") != "ENVELOPE") return null

                RelayEnvelope(
                    messageId = o.getString("messageId"),
                    senderNodeId = o.getString("senderNodeId"),
                    receiverNodeId = o.optString("receiverNodeId").takeIf { it.isNotBlank() && it != "null" },
                    type = o.getString("type"),
                    body = o.getString("body"),
                    ttl = o.getInt("ttl"),
                    hopCount = o.getInt("hopCount"),
                    createdAt = o.getLong("createdAt")
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}