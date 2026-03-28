package com.simats.meshnetdisaster.ui.inbox

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.entity.MessageEntity
import com.simats.meshnetdisaster.data.entity.PeerEntity

class InboxAdapter : ListAdapter<MessageEntity, InboxAdapter.VH>(DIFF) {

    private var peerMap: Map<String, PeerEntity> = emptyMap()

    fun submitData(messages: List<MessageEntity>, peers: Map<String, PeerEntity>) {
        this.peerMap = peers
        submitList(messages)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), peerMap)
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {

        private val tvFrom: TextView = view.findViewById(R.id.tvFrom)
        private val tvBody: TextView = view.findViewById(R.id.tvBody)
        private val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        private val tvTime: TextView = view.findViewById(R.id.tvTime)

        fun bind(m: MessageEntity, peers: Map<String, PeerEntity>) {
            val isSos = m.type.equals("SOS", ignoreCase = true)
            val displayName = peers[m.senderNodeId]?.displayName ?: m.senderNodeId

            tvFrom.text = if (isSos) {
                "🚨 SOS From: $displayName"
            } else {
                "From: $displayName"
            }

            tvBody.text = if (isSos) {
                "EMERGENCY: ${m.body}"
            } else {
                m.body
            }

            tvStatus.text = if (m.direction == "IN") {
                if (isSos) "EMERGENCY RECEIVED ✓" else "RECEIVED ✓"
            } else {
                when (m.status) {
                    0 -> if (isSos) "SOS QUEUED" else "QUEUED"
                    1 -> if (isSos) "SOS SENT ✓" else "SENT ✓"
                    2 -> if (isSos) "SOS DELIVERED ✓✓" else "DELIVERED ✓✓"
                    3 -> if (isSos) "SOS FAILED ❌" else "FAILED ❌"
                    else -> "UNKNOWN"
                }
            }

            val now = System.currentTimeMillis()
            val timeText = DateUtils.getRelativeTimeSpanString(
                m.createdAt,
                now,
                DateUtils.MINUTE_IN_MILLIS
            )
            tvTime.text = timeText.toString()
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<MessageEntity>() {
            override fun areItemsTheSame(oldItem: MessageEntity, newItem: MessageEntity): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: MessageEntity, newItem: MessageEntity): Boolean =
                oldItem == newItem
        }
    }
}