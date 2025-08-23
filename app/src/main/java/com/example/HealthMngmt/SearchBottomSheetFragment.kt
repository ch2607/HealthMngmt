package com.example.HealthMngmt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.squareup.picasso.Picasso

class SearchBottomSheetFragment : BottomSheetDialogFragment() {

    private var content: String? = null
    private var imageUrl: String? = null

    companion object {
        fun newInstance(content: String, imageUrl: String?): SearchBottomSheetFragment {
            val fragment = SearchBottomSheetFragment()
            val args = Bundle()
            args.putString("content", content)
            args.putString("imageUrl", imageUrl)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            content = it.getString("content")
            imageUrl = it.getString("imageUrl")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_search_bottom_sheet, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val tvContent = view.findViewById<TextView>(R.id.tvResult)
        val ivImage = view.findViewById<ImageView>(R.id.foodImage)

        tvContent.text = content

        if (!imageUrl.isNullOrEmpty()) {
            ivImage.visibility = View.VISIBLE
            Picasso.get()
                .load(imageUrl)
                .placeholder(R.drawable.ic_placeholder)
                .error(R.drawable.ic_placeholder)
                .into(ivImage)
        } else {
            ivImage.visibility = View.GONE
        }
    }
}
