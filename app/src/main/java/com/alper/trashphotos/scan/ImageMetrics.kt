package com.alper.trashphotos.scan

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Thumbnail üzerinde ucuz görüntü metrikleri (ML yok).
 */
object ImageMetrics {

    data class Quick(
        val dHash: Long,
        val blurVar: Float,
        val brightness: Float,
        val colorStd: Float,
    )

    private const val ANALYSIS_SIZE = 256

    fun analyze(src: Bitmap): Quick {
        val bmp = scaleToMax(src, ANALYSIS_SIZE)
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = FloatArray(w * h)
        var sum = 0.0
        for (i in pixels.indices) {
            val p = pixels[i]
            val g = 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
            gray[i] = g
            sum += g
        }
        val mean = sum / gray.size
        var sq = 0.0
        for (g in gray) {
            val d = g - mean
            sq += d * d
        }
        val std = kotlin.math.sqrt(sq / gray.size)

        val result = Quick(
            dHash = dHash(src),
            blurVar = laplacianVariance(gray, w, h),
            brightness = mean.toFloat(),
            colorStd = std.toFloat(),
        )
        if (bmp !== src) bmp.recycle()
        return result
    }

    /** 64-bit difference hash: 9x8 gri görüntüde yatay komşu karşılaştırması. */
    fun dHash(src: Bitmap): Long {
        val small = Bitmap.createScaledBitmap(src, 9, 8, true)
        val px = IntArray(72)
        small.getPixels(px, 0, 9, 0, 0, 9, 8)
        if (small !== src) small.recycle()
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val a = luma(px[y * 9 + x])
                val b = luma(px[y * 9 + x + 1])
                if (a < b) hash = hash or (1L shl bit)
                bit++
            }
        }
        return hash
    }

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    private fun luma(p: Int): Int = (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000

    /** 4-komşu Laplacian'ın varyansı. Düşük = bulanık. */
    private fun laplacianVariance(g: FloatArray, w: Int, h: Int): Float {
        if (w < 3 || h < 3) return 0f
        var sum = 0.0
        var sq = 0.0
        var n = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val l = (g[i - 1] + g[i + 1] + g[i - w] + g[i + w] - 4f * g[i]).toDouble()
                sum += l
                sq += l * l
                n++
            }
        }
        val mean = sum / n
        return (sq / n - mean * mean).toFloat()
    }

    private fun scaleToMax(src: Bitmap, max: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= max) return src
        val s = max.toFloat() / longest
        return Bitmap.createScaledBitmap(
            src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true,
        )
    }
}

