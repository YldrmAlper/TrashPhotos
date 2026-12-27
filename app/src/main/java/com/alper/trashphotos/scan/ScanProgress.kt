package com.alper.trashphotos.scan

/** Taramanın ekranda gösterilen durumu. Hızlı tarama bitmeden derin tarama başlamaz. */
data class ScanProgress(
    val running: Boolean = false,
    val total: Int = 0,
    val quick: Int = 0,
    val deep: Int = 0,
    val secondsLeft: Long? = null,
) {
    val quickPhase: Boolean get() = quick < total
    val finished: Boolean get() = total > 0 && !quickPhase && deep >= total
    val started: Boolean get() = quick > 0

    /** Süren aşamanın ilerlemesi. */
    val fraction: Float
        get() = if (total == 0) 0f else ((if (quickPhase) quick else deep).toFloat() / total).coerceIn(0f, 1f)

    /** Tarama bitmeden %100 yazmaz. */
    val percent: Int get() = (fraction * 100).toInt()
}

/** Son dakikadaki hıza göre kalan süre. */
class EtaEstimator {
    private val samples = ArrayDeque<Pair<Long, Int>>()

    fun reset() = samples.clear()

    /** Yeterli örnek yoksa null. */
    fun secondsLeft(nowMs: Long, done: Int, total: Int): Long? {
        if (samples.isNotEmpty() && done < samples.last().second) samples.clear()
        samples.addLast(nowMs to done)
        while (samples.size > 2 && nowMs - samples.first().first > WINDOW_MS) samples.removeFirst()
        val (firstMs, firstDone) = samples.first()
        val photos = done - firstDone
        val elapsed = nowMs - firstMs
        if (photos < MIN_PHOTOS || elapsed < MIN_ELAPSED_MS) return null
        return (total - done).coerceAtLeast(0).toLong() * elapsed / photos / 1000
    }

    private companion object {
        const val WINDOW_MS = 60_000L
        const val MIN_ELAPSED_MS = 5_000L
        const val MIN_PHOTOS = 5
    }
}
