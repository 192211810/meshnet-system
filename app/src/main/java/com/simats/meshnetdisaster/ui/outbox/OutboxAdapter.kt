package com.simats.meshnetdisaster.ui.outbox

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.entity.MessageEntity

class OutboxAdapter(
    private val onRetryClick: (MessageEntity) -> Unit
) : ListAdapter<MessageEntity, OutboxAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return VH(v, onRetryClick)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(
        view: View,
        private val onRetryClick: (MessageEntity) -> Unit
    ) : RecyclerView.ViewHolder(view) {

        private val tvFrom: TextView = view.findViewById(R.id.tvFrom)
        private val tvBody: TextView = view.findViewById(R.id.tvBody)
        private val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        private val tvTime: TextView = view.findViewById(R.id.tvTime)
        private val btnRetry: MaterialButton = view.findViewById(R.id.btnRetry)

        fun bind(m: MessageEntity) {
            val isSos = m.type.equals("SOS", ignoreCase = true)
            val target = m.receiverNodeId ?: "Broadcast"

            tvFrom.text = if (isSos) {
                "🚨 SOS To: $target"
            } else {
                "To: $target"
            }

            tvBody.text = if (isSos) {
                "EMERGENCY: ${m.body}"
            } else {
                m.body
            }

            tvStatus.text = statusText(m.status, isSos)

            val now = System.currentTimeMillis()
            val timeText = DateUtils.getRelativeTimeSpanString(
                m.createdAt,
                now,
                DateUtils.MINUTE_IN_MILLIS
            )
            tvTime.text = timeText.toString()

            val shouldShowRetry = m.status == 0 || m.status == 3
            btnRetry.visibility = if (shouldShowRetry) View.VISIBLE else View.GONE
            btnRetry.setOnClickListener {
                onRetryClick(m)
            }
        }

        private fun statusText(status: Int, isSos: Boolean): String {
            return when (status) {
                0 -> if (isSos) "SOS QUEUED" else "QUEUED"
                1 -> if (isSos) "SOS SENT ✓" else "SENT ✓"
                2 -> if (isSos) "SOS DELIVERED ✓✓" else "DELIVERED ✓✓"
                3 -> if (isSos) "SOS FAILED ❌" else "FAILED ❌"
                else -> "UNKNOWN"
            }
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