package com.simats.meshnetdisaster.routing

import com.simats.meshnetdisaster.data.entity.MessageEntity
import com.simats.meshnetdisaster.data.repo.LogRepository
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.network.AckPacket
import com.simats.meshnetdisaster.network.WifiConnectionManager
import java.util.UUID

class MeshRouter(
    private val myNodeId: String,
    private val msgRepo: MessageRepository,
    private val logRepo: LogRepository,
    private val link: WifiConnectionManager,
    private val seen: SeenMessageStore,
    private val shouldRelay: () -> Boolean
) {

    suspend fun sendBroadcast(body: String, type: String = "CHAT") {
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()

        val m = MessageEntity(
            messageId = msgId,
            senderNodeId = myNodeId,
            receiverNodeId = null,
            type = type,
            body = body,
            direction = "OUT",
            status = 0,
            ttl = 6,
            hopCount = 0,
            createdAt = now,
            updatedAt = now
        )

        msgRepo.upsert(m)
        seen.markSeen(msgId)

        val tag = if (type == "SOS") "SOS" else "MESH"
        val kind = if (type == "SOS") "SOS broadcast" else "broadcast"

        logRepo.add(
            level = "INFO",
            tag = tag,
            message = "Created $kind msg=$msgId ttl=6 body=${body.take(40)}"
        )

        link.sendLine(toEnvelope(m).toJsonLine())
        msgRepo.markSent(msgId)

        logRepo.add(
            level = "INFO",
            tag = tag,
            message = "${if (type == "SOS") "SOS" else "Broadcast"} forwarded to active peer msg=$msgId"
        )
    }

    suspend fun sendDirect(body: String, receiverNodeId: String, type: String = "CHAT") {
        val now = System.currentTimeMillis()
        val msgId = UUID.randomUUID().toString()

        val m = MessageEntity(
            messageId = msgId,
            senderNodeId = myNodeId,
            receiverNodeId = receiverNodeId,
            type = type,
            body = body,
            direction = "OUT",
            status = 0,
            ttl = 6,
            hopCount = 0,
            createdAt = now,
            updatedAt = now
        )

        msgRepo.upsert(m)
        seen.markSeen(msgId)

        logRepo.add(
            level = "INFO",
            tag = "DIRECT",
            message = "Created direct msg=$msgId to=${receiverNodeId.take(8)} ttl=6 body=${body.take(40)}"
        )

        link.sendLine(toEnvelope(m).toJsonLine())
        msgRepo.markSent(msgId)

        logRepo.add(
            level = "INFO",
            tag = "DIRECT",
            message = "Direct message forwarded to active peer msg=$msgId"
        )
    }

    suspend fun retryExisting(message: MessageEntity) {
        val retryMessage = message.copy(
            senderNodeId = myNodeId,
            status = 0,
            updatedAt = System.currentTimeMillis()
        )

        msgRepo.upsert(retryMessage)

        link.sendLine(toEnvelope(retryMessage).toJsonLine())
        msgRepo.markSent(retryMessage.messageId)

        logRepo.add(
            level = "INFO",
            tag = "OUTBOX",
            message = "Retried existing msg=${retryMessage.messageId} type=${retryMessage.type} receiver=${retryMessage.receiverNodeId ?: "broadcast"}"
        )
    }

    suspend fun onConnectedSync() {
        val pending = msgRepo.getPendingOutbox()

        logRepo.add(
            level = "INFO",
            tag = "ROUTER",
            message = "Link connected. Pending outbox count=${pending.size}"
        )

        pending.forEach { m ->
            link.sendLine(toEnvelope(m).toJsonLine())
            msgRepo.markSent(m.messageId)

            val prefix = if (m.type == "SOS") "SOS queued sync attempted" else "Queued message sync attempted"

            logRepo.add(
                level = "INFO",
                tag = if (m.type == "SOS") "SOS" else "ROUTER",
                message = "$prefix msg=${m.messageId} ttl=${m.ttl} hop=${m.hopCount}"
            )
        }
    }

    suspend fun onAckReceived(ack: AckPacket) {
        msgRepo.markDelivered(ack.messageId)

        logRepo.add(
            level = "INFO",
            tag = "ACK",
            message = "ACK received for msg=${ack.messageId}"
        )
    }

    suspend fun onEnvelopeReceived(env: RelayEnvelope) {

        if (seen.hasSeen(env.messageId)) {
            logRepo.add(
                level = "DEBUG",
                tag = "ROUTER",
                message = "Duplicate ignored msg=${env.messageId}"
            )
            return
        }

        seen.markSeen(env.messageId)

        logRepo.add(
            level = "INFO",
            tag = if (env.type == "SOS") "SOS" else "ROUTER",
            message = "Envelope received msg=${env.messageId} type=${env.type} from=${env.senderNodeId.take(8)} ttl=${env.ttl} hop=${env.hopCount}"
        )

        val isBroadcast = env.receiverNodeId == null
        val isDirectForMe = env.receiverNodeId == myNodeId
        val isDirectForOther = env.receiverNodeId != null && env.receiverNodeId != myNodeId
        val relayAllowed = shouldRelay()

        if (isBroadcast || isDirectForMe) {
            msgRepo.upsert(
                MessageEntity(
                    messageId = env.messageId,
                    senderNodeId = env.senderNodeId,
                    receiverNodeId = env.receiverNodeId,
                    type = env.type,
                    body = env.body,
                    direction = "IN",
                    status = 2,
                    ttl = env.ttl,
                    hopCount = env.hopCount,
                    createdAt = env.createdAt,
                    updatedAt = System.currentTimeMillis()
                )
            )

            logRepo.add(
                level = "INFO",
                tag = if (env.type == "SOS") "SOS" else "DB",
                message = "Saved IN copy msg=${env.messageId}"
            )
        }

        link.sendLine(AckPacket(env.messageId).toJsonLine())

        logRepo.add(
            level = "INFO",
            tag = "ACK",
            message = "ACK sent for msg=${env.messageId}"
        )

        if (isDirectForMe) {
            logRepo.add(
                level = "INFO",
                tag = "ROUTER",
                message = "Direct message reached destination msg=${env.messageId}"
            )
            return
        }

        if (env.ttl <= 1) {
            logRepo.add(
                level = "WARN",
                tag = if (env.type == "SOS") "SOS" else "ROUTER",
                message = "TTL exhausted msg=${env.messageId}"
            )
            return
        }

        if (env.senderNodeId == myNodeId) {
            logRepo.add(
                level = "DEBUG",
                tag = "ROUTER",
                message = "No relay: self-origin msg=${env.messageId}"
            )
            return
        }

        if (!relayAllowed) {
            logRepo.add(
                level = "INFO",
                tag = "ROUTER",
                message = "Relay disabled by setting. Not forwarding msg=${env.messageId}"
            )
            return
        }

        val relayed = env.copy(
            ttl = env.ttl - 1,
            hopCount = env.hopCount + 1
        )

        msgRepo.upsert(
            MessageEntity(
                messageId = relayed.messageId,
                senderNodeId = relayed.senderNodeId,
                receiverNodeId = relayed.receiverNodeId,
                type = relayed.type,
                body = relayed.body,
                direction = "OUT",
                status = 0,
                ttl = relayed.ttl,
                hopCount = relayed.hopCount,
                createdAt = relayed.createdAt,
                updatedAt = System.currentTimeMillis()
            )
        )

        if (isBroadcast) {
            logRepo.add(
                level = "INFO",
                tag = if (relayed.type == "SOS") "SOS" else "ROUTER",
                message = "Queued relay msg=${relayed.messageId} ttl=${relayed.ttl} hop=${relayed.hopCount}"
            )
            logRepo.add(
                level = "INFO",
                tag = if (relayed.type == "SOS") "SOS" else "ROUTER",
                message = "Store-and-forward waiting for next connection msg=${relayed.messageId}"
            )
        } else if (isDirectForOther) {
            logRepo.add(
                level = "INFO",
                tag = "ROUTER",
                message = "Queued direct relay msg=${relayed.messageId} to=${relayed.receiverNodeId?.take(8)} ttl=${relayed.ttl} hop=${relayed.hopCount}"
            )
            logRepo.add(
                level = "INFO",
                tag = "ROUTER",
                message = "Direct store-and-forward waiting for next connection msg=${relayed.messageId}"
            )
        }
    }

    private fun toEnvelope(m: MessageEntity): RelayEnvelope {
        return RelayEnvelope(
            messageId = m.messageId,
            senderNodeId = m.senderNodeId,
            receiverNodeId = m.receiverNodeId,
            type = m.type,
            body = m.body,
            ttl = m.ttl,
            hopCount = m.hopCount,
            createdAt = m.createdAt
        )
    }
}