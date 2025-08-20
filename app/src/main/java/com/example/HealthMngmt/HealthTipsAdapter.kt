package  com.example.HealthMngmt


import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class HealthTip(
    val title: String,
    val content: String,
    val source: String
)

class HealthTipsAdapter(private val tips: List<HealthTip>) :
    RecyclerView.Adapter<HealthTipsAdapter.TipViewHolder>() {

    class TipViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tipTitle)
        val content: TextView = view.findViewById(R.id.tipContent)
        val source: TextView = view.findViewById(R.id.tipSource)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TipViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_health_tip, parent, false)
        return TipViewHolder(view)
    }

    override fun onBindViewHolder(holder: TipViewHolder, position: Int) {
        val tip = tips[position]
        holder.title.text = tip.title
        holder.content.text = tip.content
        holder.source.text = "來源"
        holder.source.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(tip.source))
            it.context.startActivity(intent)
        }
    }

    override fun getItemCount() = tips.size
}
