
package com.example.HealthMngmt

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * ScanOverlayView 是一個自定義 View，用於在 CameraX 預覽上方繪製掃描框和檢測到的物體邊界框。
 * 它提供了一個半透明的背景，中間挖空一個掃描區域，並且能夠顯示多個檢測到的 RectF 框。
 */
class ScanOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // 用於繪製掃描框邊界的畫筆
    private val framePaint = Paint().apply {
        color = Color.WHITE // 框線顏色
        strokeWidth = 5f // 框線粗細
        style = Paint.Style.STROKE // 空心框
        isAntiAlias = true // 抗鋸齒，使線條更平滑
    }

    // 用於在半透明背景中「挖空」掃描區域的畫筆
    private val transparentPaint = Paint().apply {
        color = Color.TRANSPARENT
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) // 使用清除模式，使繪製區域透明
        isAntiAlias = true
    }

    // 用於繪製半透明背景的畫筆
    private val overlayPaint = Paint().apply {
        color = Color.argb(150, 0, 0, 0) // 半透明黑色背景 (alpha 150, RGB 0,0,0)
        isAntiAlias = true
    }

    // 用於繪製檢測到的物體邊界框的畫筆
    private val detectedBoxPaint = Paint().apply {
        color = Color.GREEN // 檢測框顏色
        strokeWidth = 8f // 檢測框粗細
        style = Paint.Style.STROKE // 空心框
        isAntiAlias = true
    }

    // 掃描框的比例或固定大小定義
    private val frameWidthRatio = 0.8f // 框的寬度佔 View 寬度的比例
    private val frameHeightRatio = 0.4f // 框的高度佔 View 高度的比例
    private var scanRect: RectF? = null // 實際計算出的掃描框矩形

    // 用於儲存需要繪製的檢測框列表
    private val detectedBoxes: MutableList<RectF> = mutableListOf()

    /**
     * 當 View 的大小改變時調用。用於計算掃描框的實際位置和大小。
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // 計算掃描框的實際尺寸
        val frameWidth = w * frameWidthRatio
        val frameHeight = h * frameHeightRatio
        // 計算掃描框的中心位置
        val left = (w - frameWidth) / 2
        val top = (h - frameHeight) / 2
        val right = left + frameWidth
        val bottom = top + frameHeight
        // 創建掃描框的 RectF 物件
        scanRect = RectF(left, top, right, bottom)
    }

    /**
     * 繪製 View 的內容。
     * 1. 繪製全屏半透明背景。
     * 2. 在背景中「挖空」掃描區域。
     * 3. 繪製掃描區域的邊界框。
     * 4. 繪製所有檢測到的物體邊界框。
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        scanRect?.let { rect ->
            // 1. 繪製半透明疊加層（全屏）
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)

            // 2. 在疊加層中 "挖空" 掃描框區域
            // 這裡使用 saveLayer 和 restoreToCount 來確保透明效果只應用於當前繪製層
            val layerId = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            canvas.drawRect(rect, transparentPaint)
            canvas.restoreToCount(layerId)

            // 3. 繪製掃描框的邊界線
            canvas.drawRect(rect, framePaint)
        }

        // 4. 繪製所有檢測到的物體邊界框
        for (box in detectedBoxes) {
            canvas.drawRect(box, detectedBoxPaint)
        }
    }

    /**
     * 清除所有當前顯示的檢測框。
     * 調用此方法後，View 會重新繪製，不再顯示之前的檢測框。
     */
    fun clearBoxes() {
        detectedBoxes.clear()
        invalidate() // 請求 View 重新繪製
    }

    /**
     * 設置新的檢測框列表。
     * @param boxes 一個包含 RectF 物件的列表，每個 RectF 代表一個檢測到的物體邊界。
     * 調用此方法後，View 會重新繪製，顯示新的檢測框。
     */
    fun setBoxes(boxes: List<RectF>) {
        detectedBoxes.clear()
        detectedBoxes.addAll(boxes)
        invalidate() // 請求 View 重新繪製
    }
}  