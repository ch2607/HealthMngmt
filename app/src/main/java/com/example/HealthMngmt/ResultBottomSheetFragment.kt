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

    private lateinit var imageView: ImageView
    private lateinit var contentTextView: TextView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_result_bottom_sheet, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imageView = view.findViewById(R.id.imageView)
        contentTextView = view.findViewById(R.id.contentTextView)

        val content = arguments?.getString("content") ?: ""
        val imageUrl = arguments?.getString("imageUrl")

        // 顯示成分與營養資訊 + 高亮
        contentTextView.text = highlightIngredients(content)

        // 顯示圖片
        if (!imageUrl.isNullOrEmpty()) {
            imageView.visibility = View.VISIBLE
            Picasso.get()
                .load(imageUrl)
                .placeholder(R.drawable.ic_placeholder)
                .error(R.drawable.ic_placeholder)
                .fit()
                .centerCrop()
                .into(imageView)
        } else {
            imageView.visibility = View.GONE
        }
    }

    /**
     * 高亮特定關鍵字 (例如 Coconut, Organic)
     */
    private fun highlightIngredients(text: String): SpannableString {
        val spannable = SpannableString(text)
        val keywords = listOf("coconut", "organic") // 可自行擴充

        for (keyword in keywords) {
            val regex = Regex(keyword, RegexOption.IGNORE_CASE)
            regex.findAll(text).forEach { match ->
                spannable.setSpan(
                    ForegroundColorSpan(Color.parseColor("#2E7D32")), // 綠色
                    match.range.first,
                    match.range.last + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        return spannable
    }

    companion object {
        fun newInstance(content: String, imageUrl: String?): ResultBottomSheetFragment {
            val fragment = ResultBottomSheetFragment()
            val args = Bundle()
            args.putString("content", content)
            args.putString("imageUrl", imageUrl)
            fragment.arguments = args
            return fragment
        }
    }
}
