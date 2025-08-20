package com.example.HealthMngmt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch
import android.widget.Toast
import com.example.HealthMngmt.db.AppDatabase

class HistoryFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var historyAdapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_history, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        recyclerView = view.findViewById(R.id.historyRecyclerView)
        recyclerView.layoutManager = GridLayoutManager(requireContext(), 2) // 兩列
        historyAdapter = HistoryAdapter(emptyList(),
            onItemClick = { item ->
                // 顯示 BottomSheet
                val sheet = ResultBottomSheetFragment.newInstance(
                    "📦 ${item.name}\n\n${item.ingredients}\n\nNutrition:\n${item.nutrition}",
                    item.imageUrl
                )
                sheet.show(parentFragmentManager, "historySheet")
            },
            onItemLongClick = { item ->
                // 長按刪除
                lifecycleScope.launch {
                    AppDatabase.getDatabase(requireContext()).historyDao().delete(item)
                    loadHistory()
                    Toast.makeText(requireContext(), "已刪除此紀錄", Toast.LENGTH_SHORT).show()
                }
            }
        )
        recyclerView.adapter = historyAdapter

        loadHistory()
    }

    private fun loadHistory() {
        lifecycleScope.launch {
            val list = AppDatabase.getDatabase(requireContext()).historyDao().getAll()
            historyAdapter.updateList(list)
        }
    }
}
