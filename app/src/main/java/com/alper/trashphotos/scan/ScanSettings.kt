package com.alper.trashphotos.scan

import android.content.Context

enum class StopReason(val label: String) {
    FINISHED("Tarama tamamlandı"),
    CANCELLED("Durduruldu"),
    TIME_LIMIT("Süre limiti doldu, telefon dinlensin"),
    HOT("Telefon çok ısındı, durduruldu"),
    LOW_BATTERY("Pil düşük, durduruldu"),
}

object ScanSettings {
    private const val PREFS = "scan"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun timeLimitMinutes(c: Context): Int = prefs(c).getInt("limit_min", 20)
    fun setTimeLimitMinutes(c: Context, v: Int) = prefs(c).edit().putInt("limit_min", v).apply()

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

