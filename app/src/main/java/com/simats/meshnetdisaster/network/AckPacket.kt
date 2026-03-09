package com.simats.meshnetdisaster.network

import org.json.JSONObject

data class AckPacket(
    val messageId: String
) {

    fun toJsonLine(): String {
        val o = JSONObject()
        o.put("type", "ACK")
        o.put("messageId", messageId)
        return o.toString()
    }

    companion object {
        fun fromJsonLine(line: String): AckPacket? {
            return try {
                val o = JSONObject(line)
                if (o.optString("type") != "ACK") return null
                AckPacket(messageId = o.getString("messageId"))
            } catch (_: Exception) {
                null
            }
        }
    }
}