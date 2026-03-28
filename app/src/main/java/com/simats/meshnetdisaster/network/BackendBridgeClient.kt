package com.simats.meshnetdisaster.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class BridgePeer(
    val deviceId: String,
    val nodeId: String?,
    val displayName: String,
    val role: String,
    val isConnected: Boolean,
    val lastSeenAt: Long
)

data class BridgeStatusSummary(
    val meshStatus: String,
    val connectedPeerCount: Int,
    val connectedPeerSummary: String,
    val pendingMessages: Int,
    val lastActivity: String,
    val relayedMessages: Int
)

data class BridgeMessage(
    val messageId: String,
    val senderNodeId: String,
    val receiverNodeId: String?,
    val type: String,
    val body: String,
    val direction: String,
    val status: String,
    val ttl: Int,
    val hopCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

data class PendingWebMessageCommand(
    val commandId: String,
    val body: String,
    val type: String,
    val receiverNodeId: String?,
    val createdAt: Long,
    val status: String
)

data class PendingCommandAckRequest(
    val commandId: String
)

object BackendBridgeClient {
    // Use 10.0.2.2 for Android Emulator to reach host's localhost
    // For physical devices, use your developer laptop's IPv4 address (e.g., 192.168.x.x)
    private const val BASE_URL = "http://127.0.0.1:8000"
    
    private const val BRIDGE_URL = "$BASE_URL/sync/peers"
    private const val STATUS_URL = "$BASE_URL/sync/status"
    private const val MESSAGES_URL = "$BASE_URL/sync/messages"
    private const val PENDING_MESSAGES_URL = "$BASE_URL/bridge/pending-messages"
    private const val ACK_MESSAGE_URL = "$BASE_URL/bridge/pending-messages/ack"
    private const val TAG = "BackendBridgeClient"

    suspend fun uploadPeers(peers: List<BridgePeer>): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(BRIDGE_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true

            val jsonPeers = JSONArray()
            for (peer in peers) {
                val jsonPeer = JSONObject().apply {
                    put("deviceId", peer.deviceId)
                    put("nodeId", peer.nodeId ?: JSONObject.NULL)
                    put("displayName", peer.displayName)
                    put("role", peer.role)
                    put("isConnected", peer.isConnected)
                    put("lastSeenAt", peer.lastSeenAt)
                }
                jsonPeers.put(jsonPeer)
            }

            val jsonBody = JSONObject()
            jsonBody.put("peers", jsonPeers)

            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(jsonBody.toString())
            }

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                Log.d(TAG, "Successfully uploaded peers. Response code: $responseCode")
                return@withContext true
            } else {
                Log.e(TAG, "Failed to upload peers. Response code: $responseCode")
                return@withContext false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception while uploading peers", e)
            return@withContext false
        }
    }

    suspend fun uploadStatus(status: BridgeStatusSummary): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(STATUS_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true

            val statusJson = JSONObject().apply {
                put("meshStatus", status.meshStatus)
                put("connectedPeerCount", status.connectedPeerCount)
                put("connectedPeerSummary", status.connectedPeerSummary)
                put("pendingMessages", status.pendingMessages)
                put("lastActivity", status.lastActivity)
                put("relayedMessages", status.relayedMessages)
            }

            val jsonBody = JSONObject()
            jsonBody.put("status", statusJson)

            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(jsonBody.toString())
            }

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                Log.d(TAG, "Successfully uploaded status. Response code: $responseCode")
                return@withContext true
            } else {
                Log.e(TAG, "Failed to upload status. Response code: $responseCode")
                return@withContext false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception while uploading status", e)
            return@withContext false
        }
    }

    suspend fun uploadMessages(messages: List<BridgeMessage>): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(MESSAGES_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true

            val jsonMessages = JSONArray()
            for (msg in messages) {
                val jsonMsg = JSONObject().apply {
                    put("messageId", msg.messageId)
                    put("senderNodeId", msg.senderNodeId)
                    put("receiverNodeId", msg.receiverNodeId ?: JSONObject.NULL)
                    put("type", msg.type)
                    put("body", msg.body)
                    put("direction", msg.direction)
                    put("status", msg.status)
                    put("ttl", msg.ttl)
                    put("hopCount", msg.hopCount)
                    put("createdAt", msg.createdAt)
                    put("updatedAt", msg.updatedAt)
                }
                jsonMessages.put(jsonMsg)
            }

            val jsonBody = JSONObject()
            jsonBody.put("messages", jsonMessages)

            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(jsonBody.toString())
            }

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                Log.d(TAG, "Uploaded combined messages to backend")
                return@withContext true
            } else {
                Log.e(TAG, "Failed to upload combined messages to backend")
                return@withContext false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception while uploading messages", e)
            return@withContext false
        }
    }

    suspend fun fetchPendingWebMessages(): List<PendingWebMessageCommand> = withContext(Dispatchers.IO) {
        val list = mutableListOf<PendingWebMessageCommand>()
        try {
            val url = URL(PENDING_MESSAGES_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")

            val responseCode = connection.responseCode
            if (responseCode in 200..299) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(response)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(
                        PendingWebMessageCommand(
                            commandId = obj.getString("commandId"),
                            body = obj.getString("body"),
                            type = obj.getString("type"),
                            receiverNodeId = if (obj.isNull("receiverNodeId")) null else obj.getString("receiverNodeId"),
                            createdAt = obj.getLong("createdAt"),
                            status = obj.getString("status")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception while fetching pending web messages", e)
        }
        return@withContext list
    }

    suspend fun ackPendingWebMessage(commandId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(ACK_MESSAGE_URL)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json; utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true

            val jsonBody = JSONObject()
            jsonBody.put("commandId", commandId)

            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(jsonBody.toString())
            }

            return@withContext connection.responseCode in 200..299
        } catch (e: Exception) {
            Log.e(TAG, "Exception while acking pending web message", e)
            return@withContext false
        }
    }
}
