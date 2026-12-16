package com.alper.trashphotos.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PhotoSource(val label: String) {
    WHATSAPP("WhatsApp"),
    SCREENSHOT("Ekran görüntüsü"),
    CAMERA("Kamera"),
    TELEGRAM("Telegram"),
    SOCIAL("Sosyal medya"),
    DOWNLOAD("İndirilenler"),
    OTHER("Diğer");

    companion object {
        fun fromPath(relativePath: String): PhotoSource {
            val p = relativePath.lowercase()
            return when {
                "whatsapp" in p -> WHATSAPP
                "screenshot" in p -> SCREENSHOT
                "telegram" in p -> TELEGRAM
                p.startsWith("dcim/camera") || "/camera/" in p -> CAMERA
                "instagram" in p || "twitter" in p || "reddit" in p || "facebook" in p || "tiktok" in p -> SOCIAL
                p.startsWith("download") -> DOWNLOAD
                else -> OTHER
            }
        }
    }
}

data class StatsSnapshot(
    val totalActiveMs: Long = 0L,
    val deletedCount: Int = 0,
    val deletedBytes: Long = 0L,
    val sourceCounts: Map<PhotoSource, Int> = emptyMap(),
    val sourceBytes: Map<PhotoSource, Long> = emptyMap(),
)

/**
 * 30 gün sonra sistem çöpü temizlense bile silinen fotoğraf istatistiklerini
 * ve uygulamada geçirilen toplam aktif süreyi kalıcı olarak saklar.
 */
class StatsStore(context: Context) {

    private val prefs = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
    private val lock = Any()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<StatsSnapshot> = _state.asStateFlow()

    private fun load(): StatsSnapshot {
        val counts = HashMap<PhotoSource, Int>()
        val bytes = HashMap<PhotoSource, Long>()
        for (src in PhotoSource.entries) {
            val c = prefs.getInt("src_cnt_${src.name}", 0)
            val b = prefs.getLong("src_bytes_${src.name}", 0L)
            if (c > 0 || b > 0L) {
                counts[src] = c
                bytes[src] = b
            }
        }
        return StatsSnapshot(
            totalActiveMs = prefs.getLong("active_ms", 0L),
            deletedCount = prefs.getInt("del_count", 0),
            deletedBytes = prefs.getLong("del_bytes", 0L),
            sourceCounts = counts,
            sourceBytes = bytes,
        )
    }

    fun addActiveTime(deltaMs: Long) {
        if (deltaMs <= 0L) return
        synchronized(lock) {
            val next = prefs.getLong("active_ms", 0L) + deltaMs
            prefs.edit().putLong("active_ms", next).apply()
            _state.value = load()
        }
    }

    fun recordTrashed(photos: List<PhotoEntity>) {
        if (photos.isEmpty()) return
        synchronized(lock) {
            val ed = prefs.edit()
            val curCount = prefs.getInt("del_count", 0)
            val curBytes = prefs.getLong("del_bytes", 0L)
            ed.putInt("del_count", curCount + photos.size)
            ed.putLong("del_bytes", curBytes + photos.sumOf { it.sizeBytes })

            val bySource = photos.groupBy { PhotoSource.fromPath(it.relativePath) }
            for ((src, list) in bySource) {
                val c = prefs.getInt("src_cnt_${src.name}", 0) + list.size
                val b = prefs.getLong("src_bytes_${src.name}", 0L) + list.sumOf { it.sizeBytes }
                ed.putInt("src_cnt_${src.name}", c)
                ed.putLong("src_bytes_${src.name}", b)
            }
            ed.apply()
            _state.value = load()
        }
    }

    fun recordRestored(photos: List<PhotoEntity>) {
        if (photos.isEmpty()) return
        synchronized(lock) {
            val ed = prefs.edit()
            val curCount = (prefs.getInt("del_count", 0) - photos.size).coerceAtLeast(0)
            val curBytes = (prefs.getLong("del_bytes", 0L) - photos.sumOf { it.sizeBytes }).coerceAtLeast(0L)
            ed.putInt("del_count", curCount)
            ed.putLong("del_bytes", curBytes)

            val bySource = photos.groupBy { PhotoSource.fromPath(it.relativePath) }
            for ((src, list) in bySource) {
                val c = (prefs.getInt("src_cnt_${src.name}", 0) - list.size).coerceAtLeast(0)
                val b = (prefs.getLong("src_bytes_${src.name}", 0L) - list.sumOf { it.sizeBytes }).coerceAtLeast(0L)
                ed.putInt("src_cnt_${src.name}", c)
                ed.putLong("src_bytes_${src.name}", b)
            }
            ed.apply()
            _state.value = load()
        }
    }
}

