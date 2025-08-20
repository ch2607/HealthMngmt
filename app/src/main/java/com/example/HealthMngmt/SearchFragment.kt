package com.example.HealthMngmt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import androidx.fragment.app.Fragment
import okhttp3.*
import org.json.JSONObject
import java.io.IOException

class SearchFragment : Fragment() {

    private val client = OkHttpClient()
    private val apiKey = "zswAdjJY1aQf5cAVjFEt7FzWyNEA7eatD4rZjnLy"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_search, container, false)
        val input = view.findViewById<EditText>(R.id.inputFood)
        val btn = view.findViewById<Button>(R.id.searchBtn)

        btn.setOnClickListener {
            val query = input.text.toString()
            if (query.isNotEmpty()) {
                fetchUSDA(query) { result ->
                    val bottomSheet = ResultBottomSheetFragment.newInstance(result,"")
                    bottomSheet.show(parentFragmentManager, "resultSheet")
                }
            }
        }
        return view
    }

    private fun fetchUSDA(query: String, callback: (String) -> Unit) {
        val url = "https://api.nal.usda.gov/fdc/v1/foods/search?query=$query&api_key=$apiKey"
        val request = Request.Builder().url(url).build()
        client.newCall(request).enqueue(object: Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback("Error: ${e.message}")
            }
            override fun onResponse(call: Call, response: Response) {
                val json = JSONObject(response.body!!.string())
                val foods = json.optJSONArray("foods")
                if (foods != null && foods.length() > 0) {
                    val first = foods.getJSONObject(0)
                    val desc = first.optString("description","No description")
                    val nutrients = first.optJSONArray("foodNutrients")
                    val sb = StringBuilder("Food: $desc\n")
                    if (nutrients != null) {
                        for (i in 0 until nutrients.length()) {
                            val n = nutrients.getJSONObject(i)
                            sb.append("${n.optString("nutrientName")}: ${n.optDouble("value",0.0)} ${n.optString("unitName")}\n")
                        }
                    }
                    callback(sb.toString())
                } else {
                    callback("No results")
                }
            }
        })
    }
}
