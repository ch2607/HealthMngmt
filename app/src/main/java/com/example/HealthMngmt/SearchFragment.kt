package com.example.HealthMngmt

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream

class SearchFragment : Fragment() {

    private lateinit var etQuery: EditText
    private lateinit var btnSearch: Button
    private val client = OkHttpClient()

    private var giGlData: JSONArray? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_search, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etQuery = view.findViewById(R.id.etQuery)
        btnSearch = view.findViewById(R.id.btnSearch)

        loadLocalGIJson()

        btnSearch.setOnClickListener {
            val query = etQuery.text.toString().trim()
            if (query.isEmpty()) {
                Toast.makeText(requireContext(), "請輸入食物名稱", Toast.LENGTH_SHORT).show()
            } else {
                fetchUSDA(query)
            }
        }
    }

    private fun loadLocalGIJson() {
        try {
            val inputStream: InputStream = requireContext().assets.open("food_data.json")
            val size = inputStream.available()
            val buffer = ByteArray(size)
            inputStream.read(buffer)
            inputStream.close()
            val jsonString = String(buffer)
            giGlData = JSONArray(jsonString)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getLocalFoodItem(query: String): JSONObject? {
        giGlData?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                if (item.optString("name", "").equals(query, true)) {
                    return item
                }
            }
        }
        return null
    }

    private fun fetchUSDA(query: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val url =
                    "https://api.nal.usda.gov/fdc/v1/foods/search?query=$query&api_key=zswAdjJY1aQf5cAVjFEt7FzWyNEA7eatD4rZjnLy"
                val request = Request.Builder().url(url).build()
                val response = client.newCall(request).execute()
                val body = response.body?.string() ?: ""

                val usdaResult = parseUSDAJSON(body)

                withContext(Dispatchers.Main) {
                    showResult(query, usdaResult)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "USDA 查詢失敗", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun parseUSDAJSON(jsonString: String): JSONObject? {
        try {
            val json = JSONObject(jsonString)
            val foods = json.optJSONArray("foods")
            if (foods != null && foods.length() > 0) {
                return foods.getJSONObject(0)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun showResult(query: String, usdaData: JSONObject?) {
        val localFood = getLocalFoodItem(query)
        val sb = SpannableStringBuilder()

        // GI / GL
        localFood?.let {
            val gi = it.optInt("gi", -1)
            val gl = it.optInt("gl", -1)

            val giColor = when {
                gi < 55 -> Color.GREEN
                gi < 70 -> Color.YELLOW
                else -> Color.RED
            }

            sb.append("GI: ")
            val start = sb.length
            sb.append(if (gi >= 0) "$gi" else "N/A")
            val end = sb.length
            sb.setSpan(ForegroundColorSpan(giColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.append("\nGL: ${if (gl >= 0) gl else "N/A"}\n\n")
        } ?: sb.append("GI/GL 資料不存在\n\n")

        // Ingredients
      //  val ingredients = usdaData?.optString("ingredients") ?: "N/A"
      //  sb.append("Ingredients:\n$ingredients\n\n")

        // Nutrition
        val nutrients = usdaData?.optJSONArray("foodNutrients")
        sb.append("Nutrition:\n")
        sb.append(parseNutritionFacts(nutrients))

        // Image URL
        val imageUrl = usdaData?.optString("imageUrl")

        // 顯示 BottomSheet
        val fragment = SearchBottomSheetFragment.newInstance(sb.toString(), imageUrl)
        fragment.show(parentFragmentManager, "searchSheet")
    }

    private fun parseNutritionFacts(nutrients: JSONArray?): String {
        var calories = "N/A"
        var protein = "N/A"
        var starch = "N/A"
        var fat = "N/A"
        // Change these variables to Double type for calculation
        var carbs = 0.0
        var fiber = 0.0
        var sugar = "N/A"

        nutrients?.let {
            for (i in 0 until it.length()) {
                val nutrient = it.getJSONObject(i)
                val name = nutrient.optString("nutrientName", "")
                val value = nutrient.optDouble("value", -1.0)
                val displayValue = if (value >= 0) String.format("%.1f", value) else "N/A"

                when {
                    name.contains("Calories", true) -> calories = "$displayValue kcal"
                    name.contains("Starch", true) -> starch = "$displayValue g"
                    name.contains("Protein", true) -> protein = "$displayValue g"
                    name.contains("Total lipid", true) -> fat = "$displayValue g"
                    name.contains("Carbohydrate", true) -> {
                        // Assign the numeric value to the carbs variable
                        if (value >= 0) carbs = value
                    }
                    name.contains("Fiber", true) -> {
                        // Assign the numeric value to the fiber variable
                        if (value >= 0) fiber = value
                    }
                    name.contains("Sugar", true) -> sugar = "$displayValue g"
                }
            }
        }

        // Now, perform the calculation on the numeric values
        val netCarbs = (carbs - fiber).coerceAtLeast(0.0)

        // Use String.format to format all numeric values for display
        val formattedCarbs = String.format("%.1f g", carbs)
        val formattedFiber = String.format("%.1f g", fiber)
        val formattedNetCarbs = String.format("%.1f g", netCarbs)

        return """
        Total Calories: $calories
           Net Carbs: $formattedNetCarbs
           Fiber: $formattedFiber
           Starch: $starch
           Sugar: $sugar
        Protein: $protein
        Fat: $fat
        Carbs: $formattedCarbs
       
       
        
    """.trimIndent()
    }
}
