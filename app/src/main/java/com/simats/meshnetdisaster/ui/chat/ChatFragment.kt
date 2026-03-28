package com.simats.meshnetdisaster.ui.chat

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.entity.PeerEntity
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.data.repo.PeerRepository
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.NodeIdProvider
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChatFragment : Fragment(R.layout.fragment_chat) {

    private val adapter = ChatAdapter()
    private var directPeer: PeerEntity? = null
    private var forcedTargetNodeId: String? = null
    private var forcedTargetName: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ActiveLink.init(requireContext())

        forcedTargetNodeId = arguments?.getString("targetNodeId")
        forcedTargetName = arguments?.getString("targetName")

        val myNodeId = NodeIdProvider.getOrCreate(requireContext())

        val rv = view.findViewById<RecyclerView>(R.id.rvMessages)
        val et = view.findViewById<EditText>(R.id.etMessage)
        val btnSend = view.findViewById<ImageButton>(R.id.btnSend)
        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)
        val tvChatMode = view.findViewById<TextView>(R.id.tvChatMode)

        rv.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        rv.adapter = adapter

        btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        val db = DatabaseProvider.get(requireContext())
        val msgRepo = MessageRepository(db.messageDao())
        val peerRepo = PeerRepository(db.peerDao())

        lifecycleScope.launch {
            msgRepo.observeAll().collectLatest { list ->
                val filtered = list.filter { msg ->
                    msg.direction == "IN" ||
                            (msg.direction == "OUT" && msg.senderNodeId == myNodeId)
                }.sortedBy { it.createdAt }

                adapter.submitList(filtered) {
                    if (adapter.itemCount > 0) {
                        rv.scrollToPosition(adapter.itemCount - 1)
                    }
                }

                val combined = list.map {
                    val statusStr = when(it.status) {
                        1 -> "SENT"
                        2 -> "DELIVERED"
                        3 -> "FAILED"
                        else -> "QUEUED"
                    }
                    val dirStr = if (it.direction == "IN" || it.direction == "INBOX") "IN" else "OUT"
                    com.simats.meshnetdisaster.network.BridgeMessage(
                        messageId = it.messageId,
                        senderNodeId = it.senderNodeId,
                        receiverNodeId = it.receiverNodeId,
                        type = it.type,
                        body = it.body,
                        direction = dirStr,
                        status = statusStr,
                        ttl = it.ttl,
                        hopCount = it.hopCount,
                        createdAt = it.createdAt,
                        updatedAt = it.updatedAt
                    )
                }

                val uniqueMessages = combined.distinctBy { it.messageId }

                android.util.Log.d("ChatFragment", "ChatFragment uploading combined messages to backend: total=${uniqueMessages.size}")
                val success = com.simats.meshnetdisaster.network.BackendBridgeClient.uploadMessages(uniqueMessages)
                if (success) {
                    android.util.Log.d("ChatFragment", "ChatFragment uploaded combined messages to backend")
                } else {
                    android.util.Log.e("ChatFragment", "ChatFragment failed to upload combined messages to backend")
                }

                fetchAndDispatchWebCommands()
            }
        }

        lifecycleScope.launch {
            peerRepo.observeConnectedPeers().collectLatest { peers ->

                directPeer = when {
                    !forcedTargetNodeId.isNullOrBlank() -> {
                        peers.firstOrNull { it.nodeId == forcedTargetNodeId }
                    }
                    peers.size == 1 -> {
                        peers.first()
                    }
                    else -> null
                }

                tvChatMode.text = when {
                    directPeer != null && !directPeer!!.nodeId.isNullOrBlank() -> {
                        "Mode: Direct → ${directPeer!!.displayName}"
                    }
                    !forcedTargetNodeId.isNullOrBlank() -> {
                        "Mode: Direct → ${forcedTargetName ?: "Selected Peer"}"
                    }
                    else -> {
                        "Mode: Broadcast"
                    }
                }
            }
        }

        btnSend.setOnClickListener {
            val text = et.text?.toString()?.trim().orEmpty()
            if (text.isBlank()) return@setOnClickListener

            if (!ActiveLink.isConnected()) {
                Toast.makeText(requireContext(), "Not connected to any peer", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val targetNodeId = directPeer?.nodeId ?: forcedTargetNodeId

            if (!targetNodeId.isNullOrBlank()) {
                ActiveLink.sendDirect(text, targetNodeId)
            } else {
                ActiveLink.sendChat(text)
            }

            et.setText("")
            fetchAndDispatchWebCommands()
        }

        fetchAndDispatchWebCommands()
    }

    private fun fetchAndDispatchWebCommands() {
        lifecycleScope.launch {
            val pending = com.simats.meshnetdisaster.network.BackendBridgeClient.fetchPendingWebMessages()
            if (pending.isNotEmpty()) {
                android.util.Log.d("ChatFragment", "Fetched pending web commands: ${pending.size}")
                for (cmd in pending) {
                    val acked = com.simats.meshnetdisaster.network.BackendBridgeClient.ackPendingWebMessage(cmd.commandId)
                    if (acked) {
                        android.util.Log.d("ChatFragment", "Acked pending web command: ${cmd.commandId}")
                        android.util.Log.d("ChatFragment", "Dispatching web command into mesh: ${cmd.commandId}")
                        if (cmd.type == "DIRECT" && !cmd.receiverNodeId.isNullOrBlank()) {
                            ActiveLink.sendDirect(cmd.body, cmd.receiverNodeId)
                        } else {
                            ActiveLink.sendChat(cmd.body)
                        }
                    } else {
                        android.util.Log.e("ChatFragment", "Failed to ack pending web command: ${cmd.commandId}")
                        android.util.Log.e("ChatFragment", "Failed to dispatch web command: ${cmd.commandId}")
                    }
                }
            }
        }
    }
}