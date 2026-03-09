package com.simats.meshnetdisaster.ui.logs

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.entity.LogEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LogsAdapter : ListAdapter<LogEntity, LogsAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_log, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvTime: TextView = itemView.findViewById(R.id.tvLogTime)
        private val tvLevel: TextView = itemView.findViewById(R.id.tvLogLevel)
        private val tvTag: TextView = itemView.findViewById(R.id.tvLogTag)
        private val tvMsg: TextView = itemView.findViewById(R.id.tvLogMessage)

        private val sdf = SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault())

        fun bind(item: LogEntity) {
            tvTime.text = sdf.format(Date(item.timestamp))
            tvLevel.text = item.level
            tvTag.text = item.tag
            tvMsg.text = item.message
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<LogEntity>() {
            override fun areItemsTheSame(oldItem: LogEntity, newItem: LogEntity) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: LogEntity, newItem: LogEntity) = oldItem == newItem
        }
    }
}