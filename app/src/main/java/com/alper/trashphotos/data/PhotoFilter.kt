package com.alper.trashphotos.data

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * Kaydırma ekranındaki filtre çipleri. Birden fazla seçilirse AND ile birleşir.
 * Eşikler şimdilik sabit; ham değerler DB'de olduğu için ileride ayarlardan değiştirilebilir.
 */
enum class PhotoFilter(val label: String, val needsMl: Boolean = false) {
    TEXT("📝 Yazılı", needsMl = true),
    NO_FACE("🙈 Yüzsüz", needsMl = true),
    FOOD("🍔 Yemek", needsMl = true),
    QR("🔳 QR/Barkod", needsMl = true),
    WHATSAPP("💬 WhatsApp"),
    TELEGRAM("✈️ Telegram"),
    DOWNLOAD("⬇️ İndirilenler"),
    SCREENSHOT("📱 Ekran görüntüsü"),
    BAD_SHOT("🌫️ Kötü çekim"),
    LOW_RES("🖼️ Düşük çözünürlük"),
    OLD_WHATSAPP("🕰️ Eski WhatsApp"),
    BIG("💾 Büyük dosyalar"),
    RANDOM("🎲 Karışık");

    companion object {
        const val TEXT_MIN_CHARS = 25
        const val FOOD_MIN_SCORE = 0.6f
        const val BLUR_MAX = 40f
        const val DARK_MAX = 22f
        const val BRIGHT_MIN = 240f
        const val FLAT_STD_MAX = 10f
        const val LOW_RES_MAX = 600
        const val OLD_DAYS = 180L
    }
}

object FilterQuery {

    private const val BASE = "trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0"

    private fun where(filters: Set<PhotoFilter>, now: Long): String {
        val parts = mutableListOf(BASE)
        for (f in filters) {
            when (f) {
                PhotoFilter.TEXT -> parts += "charCount >= ${PhotoFilter.TEXT_MIN_CHARS}"
                PhotoFilter.NO_FACE -> parts += "faceCount = 0"
                PhotoFilter.FOOD -> parts += "foodScore >= ${PhotoFilter.FOOD_MIN_SCORE}"
                PhotoFilter.QR -> parts += "hasBarcode = 1"
                PhotoFilter.WHATSAPP -> parts += "relativePath LIKE '%WhatsApp%'"
                PhotoFilter.TELEGRAM -> parts += "relativePath LIKE '%Telegram%'"
                PhotoFilter.DOWNLOAD -> parts += "relativePath LIKE 'Download/%'"
                PhotoFilter.SCREENSHOT -> parts += "relativePath LIKE '%Screenshot%'"
                PhotoFilter.BAD_SHOT -> parts += "(blurVar < ${PhotoFilter.BLUR_MAX} OR brightness < ${PhotoFilter.DARK_MAX} " +
                    "OR brightness > ${PhotoFilter.BRIGHT_MIN} OR colorStd < ${PhotoFilter.FLAT_STD_MAX})"
                PhotoFilter.LOW_RES -> parts += "(width > 0 AND height > 0 AND (width < ${PhotoFilter.LOW_RES_MAX} OR height < ${PhotoFilter.LOW_RES_MAX}))"
                PhotoFilter.OLD_WHATSAPP -> parts += "(relativePath LIKE '%WhatsApp%' AND dateTaken < " +
                    "${now - PhotoFilter.OLD_DAYS * 86_400_000L})"
                PhotoFilter.BIG, PhotoFilter.RANDOM -> Unit // sadece sıralama
            }
        }
        return parts.joinToString(" AND ")
    }

    private fun order(filters: Set<PhotoFilter>, seed: Long): String = when {
        PhotoFilter.RANDOM in filters -> "((mediaId * 2654435761 + $seed) % 1000003)"
        PhotoFilter.BIG in filters -> "sizeBytes DESC"
        else -> "dateTaken DESC"
    }

    fun deck(filters: Set<PhotoFilter>, limit: Int, seed: Long, now: Long): SupportSQLiteQuery =
        SimpleSQLiteQuery("SELECT * FROM photos WHERE ${where(filters, now)} ORDER BY ${order(filters, seed)} LIMIT $limit")

    fun count(filters: Set<PhotoFilter>, now: Long): SupportSQLiteQuery =
        SimpleSQLiteQuery("SELECT COUNT(*) FROM photos WHERE ${where(filters, now)}")
}

