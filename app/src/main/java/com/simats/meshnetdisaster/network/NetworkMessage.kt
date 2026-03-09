package com.simats.meshnetdisaster.network

import org.json.JSONObject

data class HelloMessage(
    val deviceId: String,
    val name: String,
    val role: String
) {
    fun toJsonLine(): String {
        val o = JSONObject()
        o.put("type", "HELLO")
        o.put("deviceId", deviceId)
        o.put("name", name)
        o.put("role", role)
        return o.toString()
    }

    companion object {
        fun fromJsonLine(line: String): HelloMessage? {
            return try {
                val o = JSONObject(line)
                if (o.optString("type") != "HELLO") return null
                HelloMessage(
                    deviceId = o.getString("deviceId"),
                    name = o.getString("name"),
                    role = o.optString("role", "Civilian")
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}