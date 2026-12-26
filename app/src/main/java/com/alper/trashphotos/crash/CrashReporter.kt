package com.alper.trashphotos.crash

import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.alper.trashphotos.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CrashReport(val title: String, val text: String, val time: Long)

/**
 * Son beklenmedik kapanışın nedenini saklar; kullanıcı isterse metin olarak paylaşır, kendiliğinden bir yere gitmez.
 * Kotlin/Java hatalarının izini kendimiz yazarız; donma ve yerel (ML Kit) çökmelerini Android'in kaydından okuruz.
 */
object CrashReporter {
    private const val PREFS = "crash"
    private const val KEY_SEEN = "seen_time"
    private const val MAX_TRACE = 12_000

    /** Android'in kaydındaki zaman ile bizim yazdığımız iz aynı olaya ait sayılabilecek en büyük fark. */
    private const val SAME_EVENT_MS = 30_000L

    private fun traceFile(c: Context) = File(c.filesDir, "last_crash.txt")
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                traceFile(app).writeText("Sürüm: ${BuildConfig.VERSION_NAME}\nİş parçacığı: ${thread.name}\n" + Log.getStackTraceString(error))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Kullanıcının henüz görmediği son çökme. Disk okur, ana iş parçacığında çağrılmamalı. */
    fun pending(context: Context): CrashReport? {
        val seen = prefs(context).getLong(KEY_SEEN, 0L)
        val exit = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 20)
            .filter { it.processName == context.packageName }
            .firstOrNull { isUnexpected(it.reason, it.importance) }
        val file = traceFile(context).takeIf { it.exists() }
        val time = maxOf(exit?.timestamp ?: 0L, file?.lastModified() ?: 0L)
        if (time == 0L || time <= seen) return null

        val ownTrace = file?.takeIf { time - it.lastModified() <= SAME_EVENT_MS }?.readText()?.take(MAX_TRACE)
        val current = exit?.takeIf { time - it.timestamp <= SAME_EVENT_MS }
        val title = label(current?.reason ?: ApplicationExitInfo.REASON_CRASH)
        val text = buildString {
            appendLine("TrashPhotos hata kaydı")
            appendLine("Neden: $title")
            appendLine("Zaman: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(time))}")
            appendLine("Şu anki sürüm: ${BuildConfig.VERSION_NAME}")
            appendLine("Telefon: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})")
            current?.let {
                appendLine("Kayıt: reason=${it.reason} status=${it.status} importance=${it.importance} pss=${it.pss / 1024} MB rss=${it.rss / 1024} MB")
                it.description?.let { d -> appendLine("Açıklama: $d") }
            }
            (ownTrace ?: current?.let(::systemTrace))?.let {
                appendLine()
                append(it)
            }
        }
        return CrashReport(title, text, time)
    }

    fun dismiss(context: Context, report: CrashReport) {
        prefs(context).edit().putLong(KEY_SEEN, report.time).apply()
    }

    fun share(context: Context, report: CrashReport) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report.text)
        context.startActivity(Intent.createChooser(send, "Hata kaydını gönder"))
    }

    internal fun isUnexpected(reason: Int, importance: Int): Boolean = when (reason) {
        ApplicationExitInfo.REASON_CRASH,
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        -> true
        // Sistem arka plandaki uygulamayı sık sık kapatır; yalnız kullanılırken ya da taranırken olanı çökmedir.
        ApplicationExitInfo.REASON_LOW_MEMORY,
        ApplicationExitInfo.REASON_SIGNALED,
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
        -> importance <= RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
        else -> false
    }

    private fun label(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Yerel kod çökmesi"
        ApplicationExitInfo.REASON_ANR -> "Uygulama dondu"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "Bellek yetmedi"
        ApplicationExitInfo.REASON_SIGNALED -> "Sistem kapattı"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "Aşırı kaynak kullanımı"
        else -> "Uygulama hatası"
    }

    private fun systemTrace(exit: ApplicationExitInfo): String? = runCatching {
        val bytes = exit.traceInputStream?.use { it.readBytes() } ?: return null
        val text = String(bytes, Charsets.ISO_8859_1)
        if (exit.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) nativeSummary(text) else mainThreadFirst(text)
    }.getOrNull()

    /** Yerel çökme kaydı ikili biçimdedir ve bellek dökümü içerir; yalnız sinyal ve kitaplık adları alınır. */
    internal fun nativeSummary(raw: String): String =
        Regex("[\\x20-\\x7E]{5,}").findAll(raw).map { it.value }
            .filter { s -> s.contains(".so") || s.startsWith("SIG") || s.startsWith("SEGV_") || s.contains("Abort", ignoreCase = true) }
            .distinct().take(60).joinToString("\n").take(MAX_TRACE)

    private fun mainThreadFirst(trace: String): String {
        val start = trace.indexOf("\"main\"")
        return (if (start > 0) trace.substring(start) else trace).take(MAX_TRACE)
    }
}
