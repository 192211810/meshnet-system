package com.simats.meshnetdisaster.ui.outbox

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.entity.MessageEntity
import com.simats.meshnetdisaster.data.repo.LogRepository
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.network.ActiveLink
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OutboxFragment : Fragment(R.layout.fragment_outbox) {

    private lateinit var repo: MessageRepository
    private lateinit var logRepo: LogRepository

    private val adapter = OutboxAdapter { message ->
        retryMessage(message)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val db = DatabaseProvider.get(requireContext())
        repo = MessageRepository(db.messageDao())
        logRepo = LogRepository(db.logDao())

        val rv = view.findViewById<RecyclerView>(R.id.rvOutbox)
        val cardEmpty = view.findViewById<MaterialCardView>(R.id.cardEmpty)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(
                repo.observeOutbox(),
                repo.observeInbox()
            ) { outboxList, inboxList ->
                Pair(outboxList, inboxList)
            }.collectLatest { pair ->
                val list = pair.first
                val inboxList = pair.second

                adapter.submitList(list)

                cardEmpty.visibility =
                    if (list.isEmpty()) View.VISIBLE else View.GONE

                rv.visibility =
                    if (list.isEmpty()) View.GONE else View.VISIBLE

                val combined = mutableListOf<com.simats.meshnetdisaster.network.BridgeMessage>()

                val mappedOutbox = list.map {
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

                val mappedInbox = inboxList.map {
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

                combined.addAll(mappedInbox)
                combined.addAll(mappedOutbox)

                val uniqueMessages = combined.distinctBy { it.messageId }

                android.util.Log.d("OutboxFragment", "Uploading combined messages to backend: total=${uniqueMessages.size} inbox=${mappedInbox.size} outbox=${mappedOutbox.size}")
                viewLifecycleOwner.lifecycleScope.launch {
                    com.simats.meshnetdisaster.network.BackendBridgeClient.uploadMessages(uniqueMessages)
                }
            }
        }
    }

    private fun retryMessage(message: MessageEntity) {
        if (!ActiveLink.isConnected()) {
            Toast.makeText(requireContext(), "Connect to a peer before retrying", Toast.LENGTH_SHORT).show()
            return
        }

        ActiveLink.retryMessage(message)

        viewLifecycleOwner.lifecycleScope.launch {
            logRepo.add(
                "INFO",
                "OUTBOX",
                "Manual retry requested for existing msg=${message.messageId}"
            )
        }

        Toast.makeText(requireContext(), "Retry sent", Toast.LENGTH_SHORT).show()
    }
}
