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
                peerRepo.observePeers()
            ) { messages, peers ->

                val peerMap = peers.associateBy { it.deviceId }

                Pair(messages, peerMap)
            }
                .collect { pair ->

                    val messages = pair.first
                    val peerMap = pair.second

                    adapter.submitData(messages, peerMap)

                    tvEmpty.visibility =
                        if (messages.isEmpty()) View.VISIBLE else View.GONE
                }
        }
    }
}