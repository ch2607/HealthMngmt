package com.example.HealthMngmt

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ReasonAdapter(private val reasons: List<String>) :
    RecyclerView.Adapter<ReasonAdapter.ReasonViewHolder>() {

    class ReasonViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icon: ImageView = itemView.findViewById(R.id.reasonIcon)
        val text: TextView = itemView.findViewById(R.id.reasonText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReasonViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reason, parent, false)
        return ReasonViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReasonViewHolder, position: Int) {
        holder.text.text = reasons[position]
        // ❌ icon 已經在 XML 設定紅色，不用另外改
    }

    override fun getItemCount(): Int = reasons.size
}
