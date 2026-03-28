package com.simats.meshnetdisaster.ui.topology

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.entity.PeerEntity

class TopologyAdapter(
    private val onPeerClick: ((PeerEntity) -> Unit)? = null,
    private val onPeerLongClick: ((PeerEntity) -> Unit)? = null
) : ListAdapter<PeerEntity, TopologyAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_peer, parent, false)
        return VH(view, onPeerClick, onPeerLongClick)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(
        view: View,
        private val onPeerClick: ((PeerEntity) -> Unit)?,
        private val onPeerLongClick: ((PeerEntity) -> Unit)?
    ) : RecyclerView.ViewHolder(view) {

        private val dotStatus: View = view.findViewById(R.id.dotStatus)
        private val tvDeviceName: TextView = view.findViewById(R.id.tvDeviceName)
        private val tvNodeId: TextView = view.findViewById(R.id.tvNodeId)
        private val tvConnected: TextView = view.findViewById(R.id.tvConnected)
        private val tvRole: TextView = view.findViewById(R.id.tvRole)
        private val tvLastSeen: TextView = view.findViewById(R.id.tvLastSeen)
        private val tvHint: TextView = view.findViewById(R.id.tvHint)

        private var current: PeerEntity? = null

        init {
            itemView.setOnClickListener {
                current?.let { peer -> onPeerClick?.invoke(peer) }
            }

            itemView.setOnLongClickListener {
                current?.let { peer ->
                    onPeerLongClick?.invoke(peer)
                }
                true
            }
        }

        fun bind(peer: PeerEntity) {
            current = peer

            val mainName = peer.displayName.ifBlank { "Unknown Device" }
            val shortNode = peer.nodeId?.take(8) ?: "—"

            tvDeviceName.text = mainName
            tvNodeId.text = "Node: $shortNode"
            tvRole.text = "Role: ${peer.role}"

            val now = System.currentTimeMillis()
            val lastSeenText = DateUtils.getRelativeTimeSpanString(
                peer.lastSeenAt,
                now,
                DateUtils.MINUTE_IN_MILLIS
            )
            tvLastSeen.text = "Last seen: $lastSeenText"

            if (peer.isConnected) {
                tvConnected.text = "CONNECTED"
                tvHint.text = "Long press for direct chat"
                dotStatus.alpha = 1f
            } else {
                tvConnected.text = "SEEN"
                tvHint.text = "Tap to connect"
                dotStatus.alpha = 0.45f
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<PeerEntity>() {
            override fun areItemsTheSame(oldItem: PeerEntity, newItem: PeerEntity): Boolean =
                oldItem.deviceId == newItem.deviceId

            override fun areContentsTheSame(oldItem: PeerEntity, newItem: PeerEntity): Boolean =
                oldItem == newItem
        }
    }
}