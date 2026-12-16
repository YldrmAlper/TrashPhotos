package com.alper.trashphotos.ui

import java.text.SimpleDateFormat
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

/** "Pictures/WhatsApp/Media/WhatsApp Images/" -> "WhatsApp Images" */
fun folderName(relativePath: String): String =
    relativePath.trimEnd('/').substringAfterLast('/').ifEmpty { relativePath }

