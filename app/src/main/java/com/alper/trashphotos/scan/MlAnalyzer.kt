package com.alper.trashphotos.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.Closeable
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** null alan = o dedektör hata verdi; "bulunamadı" (0/false) ile karıştırılmaz. */
data class MlResult(
    val charCount: Int? = null,
    val faceCount: Int? = null,
    val foodScore: Float? = null,
    val labels: String? = null,
    val hasBarcode: Boolean? = null,
    val textSnippet: String? = null,
) {
    val isComplete: Boolean
        get() = charCount != null && faceCount != null && foodScore != null && hasBarcode != null
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { if (cont.isActive) cont.resumeWithException(IllegalStateException("ML Kit işi iptal etti")) }
}

private suspend fun <T> detect(name: String, task: () -> Task<T>): T? = try {
    task().awaitResult()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w("MlAnalyzer", "$name başarısız", e)
    null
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
        val (bmp, rotation) = decodeDownscaled(uri, TEXT_DIM)
            ?: return MlResult()

        val small = scaleToMax(bmp, MAX_DIM)
        return try {
            val textImage = InputImage.fromBitmap(bmp, rotation)
            val image = InputImage.fromBitmap(small, rotation)

            val rawText = detect("Yazı") { textRecognizer.process(textImage) }?.text
            val charCount = rawText?.count { !it.isWhitespace() }
            val textSnippet = if (rawText != null && charCount != null && charCount >= 10) {
                rawText.replace(Regex("\\s+"), " ").trim().take(100).ifEmpty { null }
            } else {
                null
            }

            val faceCount = detect("Yüz") { faceDetector.process(image) }?.size

            val labelList = detect("Etiket") { imageLabeler.process(image) }
            val foodScore = labelList?.let { list ->
                list.filter { it.text.lowercase(Locale.US) in FOOD_LABELS }.maxOfOrNull { it.confidence } ?: 0f
            }
            val labels = labelList?.take(5)?.joinToString(",") { it.text }?.ifEmpty { null }

            val hasBarcode = detect("QR") { barcodeScanner.process(image) }?.isNotEmpty()

            MlResult(
                charCount = charCount,
                faceCount = faceCount,
                foodScore = foodScore,
                labels = labels,
                hasBarcode = hasBarcode,
                textSnippet = textSnippet,
            )
        } finally {
            if (small !== bmp) small.recycle()
            bmp.recycle()
        }
    }

    private fun scaleToMax(src: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxDim) return src
        val scale = maxDim.toFloat() / longest
        return Bitmap.createScaledBitmap(
            src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true,
        )
    }

    private fun decodeDownscaled(uri: Uri, maxDim: Int): Pair<Bitmap, Int>? {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // inJustDecodeBounds ile decodeStream HER ZAMAN null döner; sonucu yalnız bounds'tan okunur.
        val stream = cr.openInputStream(uri) ?: return null
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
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

        val finalBmp = scaleToMax(decoded, maxDim)
        if (finalBmp !== decoded) decoded.recycle()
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
        /** Sık yazılı A4 fotoğrafında harfler 720 px'te okunamayacak kadar küçülüyor. */
        private const val TEXT_DIM = 1600
        private val FOOD_LABELS = setOf(
            "food", "cuisine", "dish", "meal", "ingredient", "fast food", "dessert",
            "baked goods", "fruit", "vegetable", "beverage", "drink", "coffee",
            "cake", "pizza", "meat", "bread", "salad", "soup", "snack", "seafood",
            "ice cream", "sushi", "pasta", "sandwich", "breakfast", "lunch", "dinner",
        )
    }
}

