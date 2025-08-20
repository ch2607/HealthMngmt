package com.example.HealthMngmt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.gson.Gson
import java.lang.StringBuilder
import android.widget.ImageView
import com.bumptech.glide.Glide
import android.util.Log

class BarcodeResultBottomSheetFragment : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_PRODUCT_JSON = "product_json"

        fun newInstance(product: Product): BarcodeResultBottomSheetFragment {
            val fragment = BarcodeResultBottomSheetFragment()
            val args = Bundle()
            val gson = Gson()
            args.putString(ARG_PRODUCT_JSON, gson.toJson(product))
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // 創建一個簡單的 LinearLayout 作為根視圖
        val rootLayout = LinearLayout(context)
        rootLayout.orientation = LinearLayout.VERTICAL
        rootLayout.setPadding(16, 16, 16, 16)

        // 從參數中獲取 Product 物件
        val productJson = arguments?.getString(ARG_PRODUCT_JSON)
        Log.d("BottomSheet", "Received JSON: $productJson")
        val product = Gson().fromJson(productJson, Product::class.java)

        // 設置標題
        val titleView = TextView(context)
        titleView.text = "📦 產品資訊"
        titleView.textSize = 24f
        titleView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        rootLayout.addView(titleView)

        // 顯示產品圖片
        product.image_url?.let {
            val imageView = ImageView(context)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 16, 0, 16)
            imageView.layoutParams = params
            imageView.adjustViewBounds = true

            // 使用 Glide 載入圖片，並增加日誌和錯誤處理
            Glide.with(this)
                .load(it)
                .placeholder(android.R.drawable.ic_menu_gallery) // 圖片載入時的佔位符
                .error(android.R.drawable.ic_menu_close_clear_cancel) // 圖片載入失敗時的顯示圖標
                .into(imageView)

            rootLayout.addView(imageView)
        }

        // 顯示產品名稱
        val productNameView = TextView(context)
        productNameView.text = "產品名稱：${product.product_name}"
        productNameView.textSize = 18f
        rootLayout.addView(productNameView)

        // 顯示品牌
        val brandView = TextView(context)
        brandView.text = "品牌：${product.brands}"
        brandView.textSize = 18f
        rootLayout.addView(brandView)

        // 顯示營養成分
        val nutriments = product.nutriments
        val nutrimentsStringBuilder = StringBuilder()

        nutrimentsStringBuilder.append("\n📊 營養成分 (每100g):\n")
        nutriments.`energy-kcal_100g`?.let { nutrimentsStringBuilder.append("熱量: ${it} kcal\n") }
        nutriments.fat_100g?.let { nutrimentsStringBuilder.append("總脂肪: ${it} g\n") }
        nutriments.cholesterol_100g?.let { nutrimentsStringBuilder.append("膽固醇: ${it} mg\n") }
        nutriments.carbohydrates_100g?.let { nutrimentsStringBuilder.append("碳水化合物: ${it} g\n") }
        nutriments.fiber_100g?.let { nutrimentsStringBuilder.append("膳食纖維: ${it} g\n") }
        nutriments.sugars_100g?.let { nutrimentsStringBuilder.append("糖: ${it} g\n") }

        val nutrimentsView = TextView(context)
        nutrimentsView.text = nutrimentsStringBuilder.toString()
        nutrimentsView.textSize = 16f
        rootLayout.addView(nutrimentsView)

        return rootLayout
    }
}
