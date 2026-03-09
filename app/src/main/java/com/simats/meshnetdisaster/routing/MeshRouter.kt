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
    private val seen: SeenMessageStore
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

        logRepo.add(
            level = "INFO",
            tag = "MESH",
            message = "Created broadcast msg=$msgId ttl=6 body=${body.take(40)}"
        )

        link.sendLine(toEnvelope(m).toJsonLine())
        msgRepo.markSent(msgId)

        logRepo.add(
            level = "INFO",
            tag = "MESH",
            message = "Broadcast forwarded to active peer msg=$msgId"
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

            logRepo.add(
                level = "INFO",
                tag = "ROUTER",
                message = "Queued message sync attempted msg=${m.messageId} ttl=${m.ttl} hop=${m.hopCount}"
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
            tag = "ROUTER",
            message = "Envelope received msg=${env.messageId} from=${env.senderNodeId.take(8)} ttl=${env.ttl} hop=${env.hopCount}"
        )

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
            tag = "DB",
            message = "Saved IN copy msg=${env.messageId}"
        )

        link.sendLine(AckPacket(env.messageId).toJsonLine())

        logRepo.add(
            level = "INFO",
            tag = "ACK",
            message = "ACK sent for msg=${env.messageId}"
        )

        // Direct message logic stays simple for now:
        // deliver locally, do not relay
        if (env.receiverNodeId != null) {
            logRepo.add(
                level = "DEBUG",
                tag = "ROUTER",
                message = "No relay: direct-target msg=${env.messageId}"
            )
            return
        }

        if (env.ttl <= 1) {
            logRepo.add(
                level = "WARN",
                tag = "ROUTER",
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

        val relayed = env.copy(
            ttl = env.ttl - 1,
            hopCount = env.hopCount + 1
        )

        msgRepo.upsert(
            MessageEntity(
                messageId = relayed.messageId,
                senderNodeId = relayed.senderNodeId,
                receiverNodeId = null,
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

        logRepo.add(
            level = "INFO",
            tag = "ROUTER",
            message = "Queued relay msg=${relayed.messageId} ttl=${relayed.ttl} hop=${relayed.hopCount}"
        )

        logRepo.add(
            level = "INFO",
            tag = "ROUTER",
            message = "Store-and-forward waiting for next connection msg=${relayed.messageId}"
        )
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