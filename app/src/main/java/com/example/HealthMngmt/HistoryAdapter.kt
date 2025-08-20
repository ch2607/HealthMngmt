package com.example.HealthMngmt

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.squareup.picasso.Picasso


class HistoryAdapter(
    private var historyList: List<HistoryItem>,
    private val onItemClick: ((HistoryItem) -> Unit)? = null,
    private val onItemLongClick: ((HistoryItem) -> Unit)? = null
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    inner class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val historyImage: ImageView = view.findViewById(R.id.historyImage)
        val historyText: TextView = view.findViewById(R.id.historyText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = historyList[position]

        holder.historyText.text = item.name
        if (!item.imageUrl.isNullOrEmpty()) {
            Picasso.get().load(item.imageUrl).into(holder.historyImage)
        } else {
            holder.historyImage.setImageResource(android.R.color.darker_gray)
        }

        holder.itemView.setOnClickListener { onItemClick?.invoke(item) }

        // 長按刪除
        holder.itemView.setOnLongClickListener { onItemLongClick?.invoke(item); true }
    }

    override fun getItemCount(): Int = historyList.size

    fun updateList(newList: List<HistoryItem>) {
        historyList = newList
        notifyDataSetChanged()
    }
}
