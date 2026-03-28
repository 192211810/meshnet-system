package com.simats.meshnetdisaster.ui.chat

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.entity.MessageEntity

class ChatAdapter : ListAdapter<MessageEntity, ChatAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_chat_message, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {

        private val bubble: MaterialCardView = view.findViewById(R.id.bubble)
        private val tvMeta: TextView = view.findViewById(R.id.tvMeta)
        private val tvBody: TextView = view.findViewById(R.id.tvBody)
        private val tvTime: TextView = view.findViewById(R.id.tvTime)

        fun bind(m: MessageEntity) {
            val typeLabel = if (m.type == "SOS") "SOS" else "CHAT"
            tvMeta.text = "$typeLabel • ${m.direction} • ${m.senderNodeId}"

            tvBody.text = if (m.type == "SOS") {
                "🆘 ${m.body}"
            } else {
                m.body
            }

            val now = System.currentTimeMillis()
            tvTime.text = DateUtils.getRelativeTimeSpanString(
                m.createdAt, now, DateUtils.MINUTE_IN_MILLIS
            ).toString()

            val params = bubble.layoutParams as ConstraintLayout.LayoutParams
            if (m.direction == "OUT") {
                params.startToStart = ConstraintLayout.LayoutParams.UNSET
                params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            } else {
                params.endToEnd = ConstraintLayout.LayoutParams.UNSET
                params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            }
            bubble.layoutParams = params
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