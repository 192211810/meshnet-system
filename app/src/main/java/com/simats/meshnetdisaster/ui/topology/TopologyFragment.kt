package com.simats.meshnetdisaster.ui.topology

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.PeerRepository
import com.simats.meshnetdisaster.network.ActiveLink
import com.simats.meshnetdisaster.network.MeshRuntimeManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TopologyFragment : Fragment(R.layout.fragment_topology) {

    private lateinit var repo: PeerRepository
    private val adapter = TopologyAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        MeshRuntimeManager.init(requireContext())

        val db = DatabaseProvider.get(requireContext())
        repo = PeerRepository(db.peerDao())

        val rvPeers = view.findViewById<RecyclerView>(R.id.rvPeers)
        val tvEmpty = view.findViewById<TextView>(R.id.tvEmpty)
        val tvMyNode = view.findViewById<TextView>(R.id.tvMyNode)
        val tvMeshLink = view.findViewById<TextView>(R.id.tvMeshLink)
        val tvConnectedCount = view.findViewById<TextView>(R.id.tvConnectedCount)
        val tvTotalCount = view.findViewById<TextView>(R.id.tvTotalCount)
        val btnBack = view.findViewById<ImageButton>(R.id.btnBack)
        val graph = view.findViewById<TopologyGraphView>(R.id.topologyGraph)

        rvPeers.adapter = adapter

        val myNodeId = MeshRuntimeManager.getMyNodeId()
        tvMyNode.text = "My Node: ${myNodeId.take(8)}"
        tvMeshLink.text = if (ActiveLink.isConnected()) {
            "Mesh Link: ACTIVE"
        } else {
            "Mesh Link: INACTIVE"
        }

        btnBack.setOnClickListener { findNavController().navigateUp() }

        lifecycleScope.launch {
            repo.observePeers().collectLatest { peers ->
                adapter.submitList(peers)
                graph.submitPeers(peers)

                val connectedCount = peers.count { it.isConnected }

                tvConnectedCount.text = "Connected Peers: $connectedCount"
                tvTotalCount.text = "Discovered Peers: ${peers.size}"
                tvMeshLink.text = if (ActiveLink.isConnected()) {
                    "Mesh Link: ACTIVE"
                } else {
                    "Mesh Link: INACTIVE"
                }

                tvEmpty.visibility = if (peers.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }
}