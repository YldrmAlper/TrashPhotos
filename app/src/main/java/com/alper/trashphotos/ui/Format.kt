package com.alper.trashphotos.ui

import android.content.Context
import android.content.Intent
import com.alper.trashphotos.gallery.GallerySync
import java.text.SimpleDateFormat
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private val trLocale = Locale("tr", "TR")

fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(trLocale, "%.2f GB", bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> String.format(trLocale, "%.1f MB", bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> String.format(trLocale, "%.0f KB", bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}

fun formatDate(ms: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", trLocale).format(Date(ms))

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hours > 0 -> "$hours sa $mins dk"
        mins > 0 -> "$mins dk $secs sn"
        else -> "$secs sn"
    }
}

/** "2025-11" -> "Kasım 2025" */
fun formatYearMonth(ym: String): String = runCatching {
    val parsed = YearMonth.parse(ym)
    val text = parsed.format(DateTimeFormatter.ofPattern("MMMM yyyy", trLocale))
    text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(trLocale) else it.toString() }
}.getOrDefault(ym)

fun monthRangeMs(ym: String): Pair<Long, Long> {
    val parsed = YearMonth.parse(ym)
    val zone = ZoneId.systemDefault()
    val start = parsed.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = parsed.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return start to end
}

fun sharePhoto(context: Context, mediaId: Long) {
    val uri = GallerySync.uriOf(mediaId)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Fotoğrafı paylaş"))
}

/** "Pictures/WhatsApp/Media/WhatsApp Images/" -> "WhatsApp Images" */
fun folderName(relativePath: String): String =
    relativePath.trimEnd('/').substringAfterLast('/').ifEmpty { relativePath }
