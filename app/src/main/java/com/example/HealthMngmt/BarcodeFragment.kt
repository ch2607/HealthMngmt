package com.example.HealthMngmt

import android.Manifest
import android.content.Context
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
import org.json.JSONArray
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

    private var goodList: List<String> = emptyList()
    private var badList: List<BadIngredient> = emptyList()


    companion object {
        private const val TAG = "BarcodeFragment"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
        private const val USDA_API_KEY = "swAdjJY1aQf5cAVjFEt7FzWyNEA7eatD4rZjnLy"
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
        val goodList = loadIngredientsFromAssets(requireContext(), "good_ingredients.json", "good_ingredients")
        val badList = loadIngredientsFromAssets(requireContext(), "bad_ingredients.json", "bad_ingredients")

        Log.d("BarcodeFragment", "Good list size: ${goodList.size}")
        Log.d("BarcodeFragment", "Bad list size: ${badList.size}")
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
                fetchOpenFoodFacts(barcode, "")
            }

            override fun onResponse(call: Call, response: Response) {
                val jsonData = response.body?.string()
                if (response.isSuccessful && jsonData != null) {
                    val json = JSONObject(jsonData)
                    val foods = json.optJSONArray("foods")
                    val ingredientsUSDA = if (foods != null && foods.length() > 0) {
                        val firstFood = foods.getJSONObject(0)
                        firstFood.optString("ingredients", "")
                    } else ""
                    fetchOpenFoodFacts(barcode, ingredientsUSDA)
                } else {
                    fetchOpenFoodFacts(barcode, "")
                }
            }

    })
    }

    private fun fetchOpenFoodFacts(barcode: String, usdaIngredients: String) {
        val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e(TAG, "OpenFoodFacts API 錯誤", e)
                showResultBottomSheet("❌ 查詢失敗", null)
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
                        val ingredientsTextOFF = product.optString("ingredients_text", "")
                        val imageUrl = product.optJSONObject("image_front")?.optString("small")
                            ?: product.optString("image_url", null)

                        val nutriments = product.optJSONObject("nutriments")
                        val calories = nutriments?.optDouble("energy-kcal_100g", 0.0) ?: 0.0
                        val protein = nutriments?.optDouble("proteins_100g", 0.0) ?: 0.0
                        val fat = nutriments?.optDouble("fat_100g", 0.0) ?: 0.0
                        val carbs = nutriments?.optDouble("carbohydrates_100g", 0.0) ?: 0.0
                        val fiber = nutriments?.optDouble("fiber_100g", 0.0) ?: 0.0
                        val sugar = nutriments?.optDouble("sugars_100g", 0.0) ?: 0.0
                        val salt = nutriments?.optDouble("salt_100g", 0.0) ?: 0.0
                        val cholesterol = nutriments?.optDouble("cholesterol_100g", -1.0)

                        val servingSize = product.optString("serving_size", "100 g").toLowerCase()
                        val servingSizeValue = servingSize.substringBefore(" ").toDoubleOrNull() ?: 100.0
                        val servingSizeUnit = servingSize.substringAfter(" ").trim()
                        val servingSizeInG = servingSize.replace("g", "").trim().toDoubleOrNull() ?: 32.0
                        val perServingCalories = calculatePerServing(calories, servingSizeInG)
                        val perServingFat = calculatePerServing(fat, servingSizeInG)
                        val perServingCholesterol = calculatePerServing(cholesterol, servingSizeInG)?.times(1000)
                        val perServingCarbs = calculatePerServing(carbs, servingSizeInG)
                        val perServingFiber = calculatePerServing(fiber, servingSizeInG)
                        val perServingSugar = calculatePerServing(sugar, servingSizeInG)
                        val perServingProteins = calculatePerServing(protein, servingSizeInG)
                        val perServingSodium = calculatePerServing(salt, servingSizeInG)?.times(1000)

                        // ------------------- BAD INGREDIENT PROCESS -------------------
                        // 載入 bad_ingredients.json
                        val badList = loadBadIngredientsFromAssets(requireContext(), "bad_ingredients.json")

                        // 合併 ingredients
                        val rawIngredients = usdaIngredients + "," + ingredientsTextOFF

                        // 移除不必要 keyword
                        val keywordsToRemove = listOf("salt")
                        val allIngredients = rawIngredients.split(",", ";")
                            .map { it.trim().lowercase() }
                            .filter { it.isNotEmpty() }
                            .map { ingredient ->
                                var clean = ingredient
                                for (kw in keywordsToRemove) {
                                    clean = clean.replace(kw.lowercase(), "").trim()
                                }
                                clean
                            }
                            .filter { it.isNotEmpty() }

                        // 偵測 bad ingredient
                        val detectedBadIngredients = allIngredients.mapNotNull { ing ->
                            badList.find { badItem ->
                                ing.contains(badItem.name.lowercase())
                            }
                        }

                        val badIngredientsText = if (detectedBadIngredients.isNotEmpty()) {
                            detectedBadIngredients.joinToString("\n") { bad ->
                                "❌ ${bad.name}: ${bad.reason}"
                            }
                        } else {
                            ""
                        }

                        // ------------------- RESULT TEXT -------------------
                        val nutritionText = """
                         Calories: $perServingCalories
                         Total Fat: $perServingFat
                         Cholesterol: $perServingCholesterol
                         Sodium: $perServingSodium
                         Total Carbohydrate: $perServingCarbs
                         Fiber: $perServingFiber
                         Sugar: $perServingSugar
                         Protein: $perServingProteins
                    """.trimIndent()

                        val resultText = """
                        Name: $name
                        Brand: $brand
                        Ingredients: ${allIngredients.joinToString(", ")}

                        $badIngredientsText

                        Nutrition Facts: $nutritionText
                    """.trimIndent()

                        // ------------------- SAVE & DISPLAY -------------------
                        saveHistoryItem(
                            barcode, name, brand, allIngredients.joinToString(","),
                            nutritionText, imageUrl
                        )
                        showResultBottomSheet(resultText, imageUrl)
                        // -------------------------------------------------------
                    } else {
                        showResultBottomSheet("❌ 查無產品資料", null)
                    }
                } else {
                    showResultBottomSheet("❌ 查詢失敗", null)
                }
            }
        })
    }
    fun loadBadIngredientsFromAssets(context: Context, fileName: String): List<BadIngredient> {
        val jsonString = context.assets.open(fileName).bufferedReader().use { it.readText() }
        val jsonObject = JSONObject(jsonString)
        val jsonArray = jsonObject.getJSONArray("bad_ingredients")

        val badIngredients = mutableListOf<BadIngredient>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            badIngredients.add(BadIngredient(
                name = obj.getString("name"),
                reason = obj.getString("reason")
            ))
        }
        return badIngredients
    }
    fun loadIngredientsFromAssets(context: Context, fileName: String, key: String): List<IngredientInfo> {
        return try {
            val json = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(json)
            val jsonArray = jsonObject.getJSONArray(key)
            List(jsonArray.length()) { index ->
                val obj = jsonArray.getJSONObject(index)
                IngredientInfo(
                    name = obj.getString("name").lowercase(),
                    reason = obj.getString("reason")
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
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
          //  Log.d("DEBUG", "Before pass imageUrl = $imageUrl") // 在 BarcodeFragment showResultBottomSheet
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
