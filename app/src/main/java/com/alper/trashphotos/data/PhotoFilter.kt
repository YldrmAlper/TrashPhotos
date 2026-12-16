package com.alper.trashphotos.data

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.alper.trashphotos.scan.FilterThresholds

/**
 * Kaydırma ekranındaki filtre çipleri. Birden fazla seçilirse AND ile birleşir.
 * Eşikler Ayarlar'dan dinamik olarak değiştirilebilir.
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
    NO_EXIF("📤 Kamera dışı"),
    BAD_SHOT("🌫️ Kötü çekim"),
    LOW_RES("🖼️ Düşük çözünürlük"),
    OLD_WHATSAPP("🕰️ Eski WhatsApp"),
    BIG("💾 Büyük dosyalar"),
    RANDOM("🎲 Karışık");
}

object FilterQuery {

    private const val BASE = "trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0"

    private fun where(
        filters: Set<PhotoFilter>,
        thresholds: FilterThresholds,
        now: Long,
    ): String {
        val parts = mutableListOf(BASE)
        for (f in filters) {
            when (f) {
                PhotoFilter.TEXT -> parts += "charCount >= ${thresholds.textMinChars}"
                PhotoFilter.NO_FACE -> parts += "faceCount = 0"
                PhotoFilter.FOOD -> parts += "foodScore >= ${thresholds.foodMinScore}"
                PhotoFilter.QR -> parts += "hasBarcode = 1"
                PhotoFilter.WHATSAPP -> parts += "relativePath LIKE '%WhatsApp%'"
                PhotoFilter.TELEGRAM -> parts += "relativePath LIKE '%Telegram%'"
                PhotoFilter.DOWNLOAD -> parts += "relativePath LIKE 'Download/%'"
                PhotoFilter.SCREENSHOT -> parts += "relativePath LIKE '%Screenshot%'"
                PhotoFilter.NO_EXIF -> parts += "hasCameraExif = 0"
                PhotoFilter.BAD_SHOT -> parts += "(scanStage >= 1 AND (blurVar < ${thresholds.blurMax} " +
                    "OR brightness < 22.0 OR brightness > 240.0 OR colorStd < 10.0))"
                PhotoFilter.LOW_RES -> parts += "(width > 0 AND height > 0 AND " +
                    "(width < ${thresholds.lowResMax} OR height < ${thresholds.lowResMax}))"
                PhotoFilter.OLD_WHATSAPP -> parts += "(relativePath LIKE '%WhatsApp%' AND dateTaken < " +
                    "${now - thresholds.oldWhatsappDays.toLong() * 86_400_000L})"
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

    fun deck(
        filters: Set<PhotoFilter>,
        limit: Int,
        seed: Long,
        now: Long,
        thresholds: FilterThresholds = FilterThresholds(),
    ): SupportSQLiteQuery =
        SimpleSQLiteQuery(
            "SELECT * FROM photos WHERE ${where(filters, thresholds, now)} ORDER BY ${order(filters, seed)} LIMIT $limit",
        )

    fun count(
        filters: Set<PhotoFilter>,
        now: Long,
        thresholds: FilterThresholds = FilterThresholds(),
    ): SupportSQLiteQuery =
        SimpleSQLiteQuery("SELECT COUNT(*) FROM photos WHERE ${where(filters, thresholds, now)}")
}
