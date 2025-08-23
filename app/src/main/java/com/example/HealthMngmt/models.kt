package com.example.HealthMngmt.models

import java.io.Serializable

data class FoodItem(
    val name: String,
    val gi: Int,
    val gl: Int,
    val carbs: Double,
    val fiber: Double,
    val vitaminC: Double
) : Serializable

data class USDAResult(
    val name: String?,
    val energy: String?,
    val protein: String?,
    val fat: String?,
    val carbs: String?,
    val fiber: String?,
    val sugar: String?,
    val netCarbs: String?,
    val imageUrl: String?,
    val ingredients: String?
) : Serializable
