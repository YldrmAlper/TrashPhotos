package com.alper.trashphotos.scan

import android.content.Context
import com.alper.trashphotos.data.JunkSignal

enum class StopReason(val label: String) {
    FINISHED("Tarama tamamlandı"),
    CANCELLED("Durduruldu"),
    TIME_LIMIT("Süre limiti doldu, telefon dinlensin"),
    HOT("Telefon çok ısındı, durduruldu"),
    LOW_BATTERY("Pil düşük, durduruldu");

    /** Kullanıcının istemediği duruş; nedeni ana ekranda yazılır. */
    val isProblem: Boolean get() = this != FINISHED && this != CANCELLED
}

data class FilterThresholds(
    val timeLimitMinutes: Int = 20,
    val textMinChars: Int = 25,
    val docMinChars: Int = 120,
    val foodMinScore: Float = 0.60f,
    val blurMax: Float = 40f,
    val lowResMax: Int = 600,
    val oldWhatsappDays: Int = 180,
    val dupHammingMax: Int = 5,
    val junkMinScore: Int = JunkSignal.DEFAULT_MIN_SCORE,
    val junkPoints: Map<JunkSignal, Int> = JunkSignal.DEFAULT_POINTS,
) {
    fun pointsOf(s: JunkSignal): Int = junkPoints[s] ?: s.defaultPoints
}

object ScanSettings {
    private const val PREFS = "scan"

    private fun junkKey(s: JunkSignal) = "junk_points_${s.name}"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun timeLimitMinutes(c: Context): Int = prefs(c).getInt("limit_min", 20)
    fun setTimeLimitMinutes(c: Context, v: Int) = prefs(c).edit().putInt("limit_min", v).apply()

    fun thresholds(c: Context): FilterThresholds {
        val p = prefs(c)
        return FilterThresholds(
            timeLimitMinutes = p.getInt("limit_min", 20),
            textMinChars = p.getInt("text_min_chars", 25),
            docMinChars = p.getInt("doc_min_chars", 120),
            foodMinScore = p.getFloat("food_min_score", 0.60f),
            blurMax = p.getFloat("blur_max", 40f),
            lowResMax = p.getInt("low_res_max", 600),
            oldWhatsappDays = p.getInt("old_wa_days", 180),
            dupHammingMax = p.getInt("dup_hamming_max", 5),
            junkMinScore = p.getInt("junk_min_score", JunkSignal.DEFAULT_MIN_SCORE),
            junkPoints = JunkSignal.entries.associateWith { p.getInt(junkKey(it), it.defaultPoints) },
        )
    }

    fun saveThresholds(c: Context, t: FilterThresholds) {
        prefs(c).edit()
            .putInt("limit_min", t.timeLimitMinutes)
            .putInt("text_min_chars", t.textMinChars)
            .putInt("doc_min_chars", t.docMinChars)
            .putFloat("food_min_score", t.foodMinScore)
            .putFloat("blur_max", t.blurMax)
            .putInt("low_res_max", t.lowResMax)
            .putInt("old_wa_days", t.oldWhatsappDays)
            .putInt("dup_hamming_max", t.dupHammingMax)
            .putInt("junk_min_score", t.junkMinScore)
            .apply { JunkSignal.entries.forEach { putInt(junkKey(it), t.pointsOf(it)) } }
            .apply()
    }

    fun setLastStop(c: Context, reason: StopReason, done: Int) {
        prefs(c).edit()
            .putString("last_reason", reason.name)
            .putInt("last_done", done)
            .putLong("last_time", System.currentTimeMillis())
            .apply()
    }

    fun lastStop(c: Context): Pair<StopReason, Int>? {
        val p = prefs(c)
        val r = p.getString("last_reason", null) ?: return null
        val reason = runCatching { StopReason.valueOf(r) }.getOrNull() ?: return null
        return reason to p.getInt("last_done", 0)
    }
}
