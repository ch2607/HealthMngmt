package com.example.HealthMngmt

import java.io.Serializable


// 確保所有相關資料類別都實現 Serializable
// 這對於在 Fragment 之間安全地傳遞物件至關重要
data class Product(
    val product_name: String?,
    val brands: String?,
    val nutriments: Nutriments,
    val image_url: String? = null,
    val ingredients_text: String? = null, // 新增的欄位
    var suggestion: String? = null
)

data class Nutriments(
    val `energy-kcal_100g`: Double?,
    val fat_100g: Double?,
    val sugars_100g: Double?,
    val sodium_100g: Double?,
    val cholesterol_100g: Double?,
    val carbohydrates_100g: Double?,
    val fiber_100g: Double?
)

data class ApiResponse(
    val code: String,
    val status: Int,
    val product: Product?
)

data class IngredientInfo(val name: String, val reason: String)
data class BadIngredient(val name: String, val reason: String)