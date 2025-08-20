package com.example.HealthMngmt

import android.graphics.Color
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.squareup.picasso.Picasso

class ResultBottomSheetFragment : BottomSheetDialogFragment() {

    private lateinit var bottomSheetText: TextView
    private lateinit var bottomSheetImage: ImageView

    companion object {
        private const val ARG_CONTENT = "content"
        private const val ARG_IMAGE_URL = "image_url"

        fun newInstance(content: String, imageUrl: String?): ResultBottomSheetFragment {
            val fragment = ResultBottomSheetFragment()
            val args = Bundle()
            args.putString(ARG_CONTENT, content)
            args.putString(ARG_IMAGE_URL, imageUrl)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_result_bottom_sheet, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bottomSheetText = view.findViewById(R.id.bottomSheetText)
        bottomSheetImage = view.findViewById(R.id.bottomSheetImage)

        val content = arguments?.getString(ARG_CONTENT) ?: ""
        val imageUrl = arguments?.getString(ARG_IMAGE_URL)

        // 高亮 ingredients
        bottomSheetText.text = highlightIngredients(content)

        // 顯示圖片
        if (!imageUrl.isNullOrEmpty()) {
            bottomSheetImage.visibility = View.VISIBLE
            Picasso.get()
                .load(imageUrl)
                .placeholder(android.R.color.darker_gray)
                .error(android.R.color.darker_gray)
                .into(bottomSheetImage)
        } else {
            bottomSheetImage.visibility = View.GONE
        }
    }

    private fun highlightIngredients(ingredients: String): SpannableString {
        val spannable = SpannableString(ingredients)
        val lowerIngredients = ingredients.lowercase()

        // 關鍵字對應顏色
        val keywords = mapOf(
            "sugar" to Color.BLACK,
            "sucrose" to Color.BLACK,
            "fructose" to Color.BLACK,
            "oil" to Color.BLACK,
            "egg" to Color.BLACK,
            "organic" to Color.BLACK
        )

        // 使用空格、逗號、分號分隔詞組
        val regex = Regex("[,;]+")
        val segments = ingredients.split(regex)

        for (segment in segments) {
            val trimmedSegment = segment.trim()
            val lowerSegment = trimmedSegment.lowercase()
            for ((key, color) in keywords) {
                if (lowerSegment.contains(key)) {
                    val start = ingredients.indexOf(trimmedSegment)
                    if (start >= 0) {
                        spannable.setSpan(
                            ForegroundColorSpan(color),
                            start,
                            start + trimmedSegment.length,
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                    }
                    break // 一個片段只染一種顏色
                }
            }
        }

        return spannable
    }


}
