package com.simats.meshnetdisaster.ui.outbox

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.MessageRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OutboxFragment : Fragment(R.layout.fragment_outbox) {

    private val adapter = OutboxAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val db = DatabaseProvider.get(requireContext())
        val repo = MessageRepository(db.messageDao())

        val rv = view.findViewById<RecyclerView>(R.id.rvOutbox)
        val cardEmpty = view.findViewById<MaterialCardView>(R.id.cardEmpty)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        lifecycleScope.launch {

            repo.observeOutbox().collectLatest { list ->

                adapter.submitList(list)

                cardEmpty.visibility =
                    if (list.isEmpty()) View.VISIBLE else View.GONE

                rv.visibility =
                    if (list.isEmpty()) View.GONE else View.VISIBLE
            }
        }
    }
}