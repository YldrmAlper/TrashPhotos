package com.alper.trashphotos.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.Closeable
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class MlResult(
    val charCount: Int,
    val faceCount: Int,
    val foodScore: Float,
    val labels: String?,
    val hasBarcode: Boolean,
    val textSnippet: String?,
)

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/**
 * %100 cihaz üzerinde (bundled) ML Kit analizcisi:
 * OCR (yazı) + Yüz tespiti + Görüntü etiketleme (yemek) + QR/Barkod.
 */
class MlAnalyzer(private val context: Context) : Closeable {

    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val faceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setMinFaceSize(0.12f)
            .build(),
    )
    private val imageLabeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.5f)
            .build(),
    )
    private val barcodeScanner = BarcodeScanning.getClient()

    suspend fun analyze(uri: Uri): MlResult {
        val (bmp, rotation) = decodeDownscaled(uri, MAX_DIM)
            ?: return MlResult(0, 0, 0f, null, false, null)

        return try {
            val image = InputImage.fromBitmap(bmp, rotation)

            val text = runCatching { textRecognizer.process(image).awaitResult() }.getOrNull()
            val rawText = text?.text.orEmpty()
            val charCount = rawText.count { !it.isWhitespace() }
            val textSnippet = if (charCount >= 10) {
                rawText.replace(Regex("\\s+"), " ").trim().take(100).ifEmpty { null }
            } else {
                null
            }

            val faces = runCatching { faceDetector.process(image).awaitResult() }.getOrNull()
            val faceCount = faces?.size ?: 0

            val labelList = runCatching { imageLabeler.process(image).awaitResult() }.getOrNull().orEmpty()
            var foodScore = 0f
            for (lbl in labelList) {
                if (lbl.text.lowercase(Locale.US) in FOOD_LABELS) {
                    if (lbl.confidence > foodScore) foodScore = lbl.confidence
                }
            }
            val labels = if (labelList.isEmpty()) null
            else labelList.take(5).joinToString(",") { it.text }

            val barcodes = runCatching { barcodeScanner.process(image).awaitResult() }.getOrNull()
            val hasBarcode = !barcodes.isNullOrEmpty()

            MlResult(
                charCount = charCount,
                faceCount = faceCount,
                foodScore = foodScore,
                labels = labels,
                hasBarcode = hasBarcode,
                textSnippet = textSnippet,
            )
        } finally {
            bmp.recycle()
        }
    }

    private fun decodeDownscaled(uri: Uri, maxDim: Int): Pair<Bitmap, Int>? {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        var longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > maxDim * 2) {
            sample *= 2
        }

        val rotation = runCatching {
            cr.openInputStream(uri)?.use { s ->
                when (ExifInterface(s).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        val curMax = maxOf(decoded.width, decoded.height)
        val finalBmp = if (curMax > maxDim) {
            val scale = maxDim.toFloat() / curMax
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        return finalBmp to rotation
    }

    override fun close() {
        runCatching { textRecognizer.close() }
        runCatching { faceDetector.close() }
        runCatching { imageLabeler.close() }
        runCatching { barcodeScanner.close() }
    }

    companion object {
        private const val MAX_DIM = 720
        private val FOOD_LABELS = setOf(
            "food", "cuisine", "dish", "meal", "ingredient", "fast food", "dessert",
            "baked goods", "fruit", "vegetable", "beverage", "drink", "coffee",
            "cake", "pizza", "meat", "bread", "salad", "soup", "snack", "seafood",
            "ice cream", "sushi", "pasta", "sandwich", "breakfast", "lunch", "dinner",
        )
    }
}

