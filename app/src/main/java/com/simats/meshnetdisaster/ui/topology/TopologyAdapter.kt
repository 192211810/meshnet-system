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
    private val onPeerClick: ((PeerEntity) -> Unit)? = null
) : ListAdapter<PeerEntity, TopologyAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_peer, parent, false)
        return VH(view, onPeerClick)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(
        view: View,
        private val onPeerClick: ((PeerEntity) -> Unit)?
    ) : RecyclerView.ViewHolder(view) {

        private val dotStatus: View = view.findViewById(R.id.dotStatus)
        private val tvDeviceId: TextView = view.findViewById(R.id.tvDeviceId)
        private val tvConnected: TextView = view.findViewById(R.id.tvConnected)
        private val tvLastSeen: TextView = view.findViewById(R.id.tvLastSeen)

        private var current: PeerEntity? = null

        init {
            itemView.setOnClickListener {
                current?.let { peer -> onPeerClick?.invoke(peer) }
            }
        }

        fun bind(peer: PeerEntity) {
            current = peer

            val mainName = peer.displayName.ifBlank { "Unknown Device" }
            val shortId = peer.deviceId

            // ✅ Show human-friendly name first
            tvDeviceId.text = "$mainName\nID: $shortId"

            val now = System.currentTimeMillis()
            val lastSeenText = DateUtils.getRelativeTimeSpanString(
                peer.lastSeenAt,
                now,
                DateUtils.MINUTE_IN_MILLIS
            )
            tvLastSeen.text = "Last seen: $lastSeenText"

            if (peer.isConnected) {
                tvConnected.text = "CONNECTED"
                dotStatus.alpha = 1f
            } else {
                tvConnected.text = "SEEN (tap to connect)"
                dotStatus.alpha = 0.4f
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