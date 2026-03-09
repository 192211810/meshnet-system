package com.simats.meshnetdisaster.ui.chat

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.MessageRepository
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.NodeIdProvider
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChatFragment : Fragment(R.layout.fragment_chat) {

    private val adapter = ChatAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ActiveLink.init(requireContext())

        val myNodeId = NodeIdProvider.getOrCreate(requireContext())

        val rv = view.findViewById<RecyclerView>(R.id.rvMessages)
        val et = view.findViewById<EditText>(R.id.etMessage)
        val btnSend = view.findViewById<ImageButton>(R.id.btnSend)
        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)

        rv.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        rv.adapter = adapter

        btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        val db = DatabaseProvider.get(requireContext())
        val repo = MessageRepository(db.messageDao())

        lifecycleScope.launch {
            repo.observeAll().collectLatest { list ->

                // ✅ FIX:
                // Show:
                // 1) all IN messages
                // 2) only my own OUT messages
                // Hide relay OUT copies from other devices
                val filtered = list.filter { msg ->
                    msg.direction == "IN" ||
                            (msg.direction == "OUT" && msg.senderNodeId == myNodeId)
                }.sortedBy { it.createdAt }

                adapter.submitList(filtered) {
                    if (adapter.itemCount > 0) {
                        rv.scrollToPosition(adapter.itemCount - 1)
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

            ActiveLink.sendChat(text)
            et.setText("")
        }
    }
}