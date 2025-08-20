package com.example.HealthMngmt

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.HealthMngmt.db.AppDatabase
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

class BarcodeFragment : Fragment() {

    private lateinit var previewView: PreviewView
    private lateinit var overlayView: ScanOverlayView
    private lateinit var resultText: TextView
    private lateinit var scanButton: Button
    private lateinit var cameraContainer: View
    private lateinit var cameraExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null
    private var isScanning = false
    private var imageAnalysis: ImageAnalysis? = null

    private val client = OkHttpClient()
    private val handler = Handler(Looper.getMainLooper())
    private var scannedBarcode: String? = null
    var unkownStr = "No information about this product can be found, Please see the information attached to the product\""
    var chinesestr = "\n請參考 產品公司 貼在 瓶子上 或者 盒子上 有 這些 資料 請參考 "
    companion object {
        private const val TAG = "BarcodeFragment"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
        private const val USDA_API_KEY = "YOUR_USDA_API_KEY"
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_barcode, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        previewView = view.findViewById(R.id.previewView)
        overlayView = view.findViewById(R.id.scanFrameOverlay)
        resultText = view.findViewById(R.id.resultText)
        scanButton = view.findViewById(R.id.scanButton)
        cameraContainer = view.findViewById(R.id.cameraContainer)

        cameraExecutor = Executors.newSingleThreadExecutor()
        cameraContainer.visibility = View.VISIBLE
        resultText.text = "📷 正在檢查相機權限..."

        if (allPermissionsGranted()) {
            previewView.post { startCamera() }
        } else {
            requestPermissions(REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS)
        }

        scanButton.text = "重新掃描"
        scanButton.setOnClickListener {
            isScanning = true
            overlayView.clearBoxes()
            resultText.text = "📷 正在掃描..."
            imageAnalysis?.setAnalyzer(cameraExecutor) { imageProxy ->
                processImageProxy(imageProxy)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraExecutor.shutdown()
        handler.removeCallbacksAndMessages(null)
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            imageAnalysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(previewView.width, previewView.height))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        processImageProxy(imageProxy)
                    }
                }

            isScanning = true
            try {
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview, imageAnalysis!!)
            } catch (exc: Exception) {
                Log.e(TAG, "相機啟動失敗", exc)
                requireActivity().runOnUiThread {
                    Toast.makeText(requireContext(), "相機啟動失敗", Toast.LENGTH_SHORT).show()
                    cameraContainer.visibility = View.GONE
                    resultText.text = "相機啟動失敗，請重試。"
                }
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }
    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    private fun processImageProxy(imageProxy: ImageProxy) {
        if (!isScanning) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
            val scanner = BarcodeScanning.getClient(options)

            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    var barcodeFound = false
                    val detectedBoxes = mutableListOf<RectF>()
                    for (barcode in barcodes) {
                        val rawValue = barcode.rawValue
                        val boundingBox = barcode.boundingBox
                        if (!rawValue.isNullOrEmpty() && boundingBox != null) {
                            barcodeFound = true
                            scannedBarcode = rawValue
                            val transformedRect = transformBoundingBox(
                                boundingBox,
                                imageProxy.width,
                                imageProxy.height,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            transformedRect?.let { detectedBoxes.add(it) }

                            isScanning = false
                            onBarcodeScanned(rawValue)
                            break
                        }
                    }
                    requireActivity().runOnUiThread {
                        if (barcodeFound) overlayView.setBoxes(detectedBoxes)
                        else overlayView.clearBoxes()
                    }
                }
                .addOnCompleteListener { imageProxy.close() }
        } else {
            imageProxy.close()
        }
    }

    private fun transformBoundingBox(
        boundingBox: Rect,
        imageWidth: Int,
        imageHeight: Int,
        rotationDegrees: Int
    ): RectF? {
        val matrix = Matrix()
        val rotationMatrix = Matrix()
        rotationMatrix.postRotate(rotationDegrees.toFloat())
        val rotatedRect = RectF(0f, 0f, imageWidth.toFloat(), imageHeight.toFloat())
        rotationMatrix.mapRect(rotatedRect)
        val rotatedWidth = rotatedRect.width()
        val rotatedHeight = rotatedRect.height()
        val scaleX = previewView.width / rotatedWidth
        val scaleY = previewView.height / rotatedHeight
        val scale = max(scaleX, scaleY)
        val finalWidth = rotatedWidth * scale
        val finalHeight = rotatedHeight * scale
        val offsetX = (previewView.width - finalWidth) / 2
        val offsetY = (previewView.height - finalHeight) / 2
        matrix.postRotate(rotationDegrees.toFloat())
        matrix.postScale(scale, scale)
        matrix.postTranslate(offsetX, offsetY)
        val boundingBoxF = RectF(boundingBox)
        matrix.mapRect(boundingBoxF)
        return boundingBoxF
    }

    private fun onBarcodeScanned(barcode: String) {
        fetchUSDAProductInfo(barcode)
    }

    private fun fetchUSDAProductInfo(barcode: String) {
        val url = "https://api.nal.usda.gov/fdc/v1/foods/search?query=$barcode&api_key=$USDA_API_KEY"
        val request = Request.Builder().url(url).build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "USDA API 錯誤", e)
                queryOpenFoodFacts(barcode)
            }

            override fun onResponse(call: Call, response: Response) {
                val jsonData = response.body?.string()
                if (response.isSuccessful && jsonData != null) {
                    val json = JSONObject(jsonData)
                    val foods = json.optJSONArray("foods")
                    if (foods != null && foods.length() > 0) {
                        val firstFood = foods.getJSONObject(0)
                        val description = firstFood.optString("description", "未知產品")
                        val brandOwner = firstFood.optString("brandOwner", "未知品牌")
                        val ingredients = firstFood.optString("ingredients", "無成分資料")
                        val nutrients = firstFood.optJSONArray("foodNutrients")
                        val imageUrl = firstFood.optString("labelNutrientImage", "")
                            .takeIf { it.isNotBlank() } ?: firstFood.optString("image_url", "")
                            .takeIf { it.isNotBlank() } ?: null
                        val nutrition = StringBuilder()
                        nutrients?.let {
                            for (i in 0 until it.length()) {
                                val n = it.getJSONObject(i)
                                val nutrientName = n.optString("nutrientName", "")
                                val value = n.optDouble("value", 0.0)
                                val unit = n.optString("unitName", "")
                                nutrition.append("$nutrientName: $value $unit\n")
                            }
                        }

                        val resultString = """
                            📦 產品名稱: $description
                            🏷️ Brand: $brandOwner
                            🧾 INGREDIENTS: $ingredients
                        """.trimIndent()

                        saveHistoryItem(
                            barcode,
                            description,
                            brandOwner,
                            ingredients,
                            nutrition.toString(),
                            imageUrl
                        )

                        showResultBottomSheet(
                            resultString + "\n\nNutrition Facts:\n\n" + nutrition.toString(),
                            imageUrl
                        )
                    } else {
                        queryOpenFoodFacts(barcode)
                    }
                } else {
                    queryOpenFoodFacts(barcode)
                }
            }
        })
    }

    private fun queryOpenFoodFacts(barcode: String) {
        val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "Open Food Facts API 錯誤或網絡問題", e)
                showResultBottomSheet("所有API查詢失敗，找不到產品資料。", null)
            }

            override fun onResponse(call: Call, response: Response) {
                val jsonData = response.body?.string()
                if (response.isSuccessful && jsonData != null) {
                    val json = JSONObject(jsonData)
                    val status = json.optInt("status")
                    if (status == 1) {
                        val product = json.getJSONObject("product")
                        val name = product.optString("product_name", "未知產品")
                        val brand = product.optString("brands", "未知品牌")
                        val ingredientsText = product.optString("ingredients_text", "無成分資料")
                        val imageUrl = product.optJSONObject("image_front")?.optString("small")
                            ?: product.optString("image_url", null)

                        val nutriments = product.optJSONObject("nutriments")
                        val calories = nutriments?.optDouble("energy-kcal_100g", 0.0)
                        val protein = nutriments?.optDouble("proteins_100g", 0.0)
                        val fat = nutriments?.optDouble("fat_100g", 0.0)
                        val carbs = nutriments?.optDouble("carbohydrates_100g", 0.0)
                        val fiber = nutriments?.optDouble("fiber_100g", 0.0) ?: 0.0
                        val sugar = nutriments?.optDouble("sugars_100g", 0.0) ?: 0.0
                        val salt = nutriments?.optDouble("salt_100g", 0.0) ?: 0.0
                    //    val calories = nutriments?.optDouble("energy-kcal_100g", -1.0)
                    //    val fat = nutriments?.optDouble("fat_100g", -1.0)
                        val cholesterol = nutriments?.optDouble("cholesterol_100g", -1.0)
                     //   val carbs = nutriments?.optDouble("carbohydrates_100g", -1.0)
                     //   val fiber = nutriments?.optDouble("fiber_100g", -1.0)
                    //    val sugar = nutriments?.optDouble("sugars_100g", -1.0)
                        val proteins = nutriments?.optDouble("proteins_100g", -1.0)
                        val sodium = nutriments?.optDouble("sodium_100g", -1.0) // 鈉通常以mg為單位，但API可能以g為單位



                        val servingSize = product.optString("serving_size", "100 g").toLowerCase()
                        val servingSizeValue = servingSize.substringBefore(" ").toDoubleOrNull() ?: 100.0
                        val servingSizeUnit = servingSize.substringAfter(" ").trim()
                        val servingSizeInG = servingSize.replace("g", "").trim().toDoubleOrNull() ?: 32.0 // 預設值為32g，與你的產品相符
                        val perServingCalories = calculatePerServing(calories, servingSizeInG)
                        val perServingFat = calculatePerServing(fat, servingSizeInG)
                        val perServingCholesterol = calculatePerServing(cholesterol, servingSizeInG)?.times(1000) // 膽固醇通常以毫克(mg)為單位
                        val perServingCarbs = calculatePerServing(carbs, servingSizeInG)
                        val perServingFiber = calculatePerServing(fiber, servingSizeInG)
                        val perServingSugar = calculatePerServing(sugar, servingSizeInG)
                        val perServingProteins = calculatePerServing(proteins, servingSizeInG)
                        val perServingSodium = calculatePerServing(sodium, servingSizeInG)?.times(1000) // 鈉通常以毫克(mg)為單位
                        val sb = StringBuilder()
                        sb.append("📦 產品名稱: $name\n🏷️ 品牌: $brand\n\n")

                        sb.append("📊 營養成分 (每份 $servingSizeInG g):\n")

                        if (perServingCalories != null && perServingCalories >= 0) sb.append("🔥 熱量: $perServingCalories kcal\n")
                        if (perServingFat != null && perServingFat >= 0) sb.append("🥑 總脂肪: $perServingFat g\n")
                        if (perServingCholesterol != null && perServingCholesterol >= 0) sb.append("🫀 膽固醇: $perServingCholesterol mg\n")
                        if (perServingCarbs != null && perServingCarbs >= 0) sb.append("🍚 碳水化合物: $perServingCarbs g\n")
                        if (perServingFiber != null && perServingFiber >= 0) sb.append("🌾 膳食纖維: $perServingFiber g\n")
                        if (perServingSugar != null && perServingSugar >= 0) sb.append("🍬 糖: $perServingSugar g\n")
                        if (perServingProteins != null && perServingProteins >= 0) sb.append("💪 蛋白質: $perServingProteins g\n")
                        if (perServingSodium != null && perServingSodium >= 0) sb.append("🧂 鈉: $perServingSodium mg\n")

                        val nutrition = """
                            Calories: $perServingCalories
                            Total Fat: $perServingFat
                            Cholesterol: $perServingCholesterol
                            Sodium: $perServingSodium
                            Total Carbohydrate: $perServingCarbs
                            Fiber: $perServingFiber
                            Sugar: $perServingSugar
                            Protein: $perServingProteins
                            
                            
                        """.trimIndent()
                        saveHistoryItem(barcode, name, brand, ingredientsText, nutrition, imageUrl)

                        val resultString = """
                            📦 產品名稱: $name
                            🏷️ Brand: $brand
                            🧾 INGREDIENTS: $ingredientsText
                        """.trimIndent()

                        showResultBottomSheet(resultString + "\n\nNutrition Facts:\n" + nutrition, imageUrl)
                    } else {
                        showResultBottomSheet("❌ 找不到產品資料。", null)
                    }
                } else {
                    val code = getCountryFromBarcode(barcode)
                    val label = "                             " +   code + "\n\n" + unkownStr + chinesestr

                    showResultBottomSheet(label, null)

                }
            }
        })
    }

    private fun saveHistoryItem(
        barcode: String,
        productName: String,
        brand: String,
        ingredients: String,
        nutrition: String,
        imageUrl: String?
    ) {
        val historyItem = HistoryItem(
          //  barcodeValue = barcode,   // <- 這裡改成 HistoryItem 裡的實際屬性名
            name = productName,
            ingredients = ingredients,
            nutrition = nutrition,
            imageUrl = imageUrl
        )

        viewLifecycleOwner.lifecycleScope.launch {
            AppDatabase.getDatabase(requireContext()).historyDao().insert(historyItem)
        }
    }

    private fun showResultBottomSheet(content: String, imageUrl: String?) {
        requireActivity().runOnUiThread {
            val sheet = ResultBottomSheetFragment.newInstance(content, imageUrl)
            sheet.show(parentFragmentManager, "barcodeSheet")
        }
    }
    private fun calculatePerServing(valuePer100g: Double?, servingSizeInG: Double): Double? {
        if (valuePer100g == null || valuePer100g < 0) {
            return null // 如果數據無效，則返回null
        }
        // 計算並保留一位小數
        return String.format("%.1f", (valuePer100g / 100.0) * servingSizeInG).toDouble()
    }
    private fun getCountryFromBarcode(barcode: String): String {
        // 國家前綴碼列表
        // 參考資料來源：GS1 國際組織
        val countryPrefixes = mapOf(
            "000" to "USA/Canada",
            "013" to "USA/Canada",
            "030" to "USA",
            "050" to "UK",
            "060" to "USA",
            "070" to "USA",
            "090" to "USA",
            "300" to "France",
            "380" to "Bulgaria",
            "400" to "Germany",
            "471" to "Taiwan",
            "489" to "Hong Kong",
            "490" to "Japan",
            "500" to "UK",
            "690" to "China",
            "760" to "Switzerland",
            "840" to "Spain",
            "880" to "South Korea",
            "885" to "Thailand",
            "888" to "Singapore",
            "930" to "Australia",
            "955" to "Malaysia"
        )

        // 檢查條碼長度是否足夠
        if (barcode.length < 3) {
            return "Invalid Barcode"
        }

        // 提取前三位數字
        val prefix = barcode.substring(0, 3)

        // 檢查前綴碼是否存在於我們的列表中
        return countryPrefixes[prefix] ?: "Unknown Country"
    }

}
