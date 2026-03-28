package com.simats.meshnetdisaster.ui.inbox

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class InboxFragment : Fragment(R.layout.fragment_inbox) {

    private lateinit var msgRepo: MessageRepository
    private lateinit var peerRepo: PeerRepository

    private val adapter = InboxAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val db = DatabaseProvider.get(requireContext())

        msgRepo = MessageRepository(db.messageDao())
        peerRepo = PeerRepository(db.peerDao())

        val rv = view.findViewById<RecyclerView>(R.id.rvInbox)
        val tvEmpty = view.findViewById<TextView>(R.id.tvEmpty)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        lifecycleScope.launch {

            combine(
                msgRepo.observeInbox(),
                msgRepo.observeOutbox(),
                peerRepo.observePeers()
            ) { messages, outbox, peers ->

                val peerMap = peers.associateBy { it.deviceId }

                Triple(messages, outbox, peerMap)
            }
                .collect { triple ->

                    val messages = triple.first
                    val outbox = triple.second
                    val peerMap = triple.third

                    adapter.submitData(messages, peerMap)

                    tvEmpty.visibility =
                        if (messages.isEmpty()) View.VISIBLE else View.GONE

                    val combined = mutableListOf<com.simats.meshnetdisaster.network.BridgeMessage>()

                    val mappedInbox = messages.map {
                        val statusStr = when(it.status) {
                            1 -> "SENT"
                            2 -> "DELIVERED"
                            3 -> "FAILED"
                            else -> "QUEUED"
                        }
                        com.simats.meshnetdisaster.network.BridgeMessage(
                            messageId = it.messageId,
                            senderNodeId = it.senderNodeId,
                            receiverNodeId = it.receiverNodeId,
                            type = it.type,
                            body = it.body,
                            direction = "IN",
                            status = statusStr,
                            ttl = it.ttl,
                            hopCount = it.hopCount,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt
                        )
                    }

                    val mappedOutbox = outbox.map {
                        val statusStr = when(it.status) {
                            1 -> "SENT"
                            2 -> "DELIVERED"
                            3 -> "FAILED"
                            else -> "QUEUED"
                        }
                        com.simats.meshnetdisaster.network.BridgeMessage(
                            messageId = it.messageId,
                            senderNodeId = it.senderNodeId,
                            receiverNodeId = it.receiverNodeId,
                            type = it.type,
                            body = it.body,
                            direction = "OUT",
                            status = statusStr,
                            ttl = it.ttl,
                            hopCount = it.hopCount,
                            createdAt = it.createdAt,
                            updatedAt = it.updatedAt
                        )
                    }

                    combined.addAll(mappedInbox)
                    combined.addAll(mappedOutbox)

                    val uniqueMessages = combined.distinctBy { it.messageId }

                    android.util.Log.d("InboxFragment", "Uploading combined messages to backend: total=${uniqueMessages.size} inbox=${mappedInbox.size} outbox=${mappedOutbox.size}")
                    viewLifecycleOwner.lifecycleScope.launch {
                        com.simats.meshnetdisaster.network.BackendBridgeClient.uploadMessages(uniqueMessages)
                    }
                }
        }
    }
}
