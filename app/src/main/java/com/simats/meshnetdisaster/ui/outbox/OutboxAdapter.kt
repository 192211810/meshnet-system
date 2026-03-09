package com.simats.meshnetdisaster.ui.outbox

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

class OutboxAdapter : ListAdapter<MessageEntity, OutboxAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {

        private val tvFrom: TextView = view.findViewById(R.id.tvFrom)
        private val tvBody: TextView = view.findViewById(R.id.tvBody)
        private val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        private val tvTime: TextView = view.findViewById(R.id.tvTime)

        fun bind(m: MessageEntity) {

            tvFrom.text = "To: ${m.receiverNodeId ?: "Broadcast"}"
            tvBody.text = m.body

            tvStatus.text = statusText(m.status)

            val now = System.currentTimeMillis()
            val timeText = DateUtils.getRelativeTimeSpanString(
                m.createdAt,
                now,
                DateUtils.MINUTE_IN_MILLIS
            )
            tvTime.text = timeText.toString()
        }

        private fun statusText(status: Int): String {
            return when (status) {
                0 -> "QUEUED"
                1 -> "SENT ✓"
                2 -> "DELIVERED ✓✓"
                3 -> "FAILED ❌"
                else -> "UNKNOWN"
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<MessageEntity>() {
            override fun areItemsTheSame(oldItem: MessageEntity, newItem: MessageEntity): Boolean =
                oldItem.messageId == newItem.messageId

            override fun areContentsTheSame(oldItem: MessageEntity, newItem: MessageEntity): Boolean =
                oldItem == newItem
        }
    }
}