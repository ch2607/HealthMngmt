package com.example.HealthMngmt

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

object Utils {

    // ✅ 處理食物資料 + 計算 GI/GL
    fun processFood(json: JSONObject, context: Context): String {
        val foods = json.optJSONArray("foods") ?: return "No food found"
        if (foods.length() == 0) return "No food found"

        val food = foods.getJSONObject(0)
        val description = food.optString("description", "Unknown Food")

        val nutrients = food.optJSONArray("foodNutrients") ?: JSONArray()
        var calories = 0.0
        var carbs = 0.0
        var fiber = 0.0

        for (i in 0 until nutrients.length()) {
            val nutrient = nutrients.getJSONObject(i)
            when (nutrient.optString("nutrientName")) {
                "Energy" -> calories = nutrient.optDouble("value", 0.0)
                "Carbohydrate, by difference" -> carbs = nutrient.optDouble("value", 0.0)
                "Fiber, total dietary" -> fiber = nutrient.optDouble("value", 0.0)
            }
        }

        val netCarbs = (carbs - fiber).coerceAtLeast(0.0)

        // ✅ 從 food_data.json 找 GI
        val gi = getGiGlForFood(context, description)
        val gl = if (gi > 0) gi * netCarbs / 100.0 else 0.0

        return """
            Food: $description
            Calories: $calories kcal
            Carbs: $carbs g
            Fiber: $fiber g
            Net Carbs: $netCarbs g
            GI: $gi
            GL: ${"%.2f".format(gl)}
        """.trimIndent()
    }

    // ✅ 讀 food_data.json 並比對食物名稱
    private fun getGiGlForFood(context: Context, foodName: String): Int {
        val giGlList = loadGiGlJson(context)
        val lowerFood = foodName.lowercase()

        for (item in giGlList) {
            if (lowerFood.contains(item.name.lowercase())) {
                return item.gi
            }
        }
        return 0
    }

    // ✅ 從 assets 載入 food_data.json
    private fun loadGiGlJson(context: Context): List<GiGlItem> {
        val list = mutableListOf<GiGlItem>()
        try {
            val inputStream = context.assets.open("food_data.json")
            val reader = BufferedReader(InputStreamReader(inputStream))
            val jsonString = reader.readText()
            reader.close()

            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val name = obj.getString("name")
                val gi = obj.getInt("GI")
                list.add(GiGlItem(name, gi))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    // ✅ 資料 class
    data class GiGlItem(val name: String, val gi: Int)
}
