package com.alper.trashphotos.data

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.alper.trashphotos.scan.FilterThresholds

/**
 * Kaydırma ekranındaki filtre çipleri. Birden fazla seçilirse AND ile birleşir.
 * Eşikler Ayarlar'dan dinamik olarak değiştirilebilir.
 */
enum class PhotoFilter(val label: String, val needsMl: Boolean = false) {
    TEXT("Yazılı", needsMl = true),
    DOCUMENT("Belge/Afiş", needsMl = true),
    FACE("Yüzlü", needsMl = true),
    NO_FACE("Yüzsüz", needsMl = true),
    FOOD("Yemek", needsMl = true),
    QR("QR/Barkod", needsMl = true),
    WHATSAPP("WhatsApp"),
    TELEGRAM("Telegram"),
    DOWNLOAD("İndirilenler"),
    SCREENSHOT("Ekran görüntüsü"),
    NO_EXIF("Kamera dışı"),
    BAD_SHOT("Kötü çekim"),
    LOW_RES("Düşük çözünürlük"),
    OLD_WHATSAPP("Eski WhatsApp"),
    BIG("Büyük dosyalar"),
    RANDOM("Karışık");

    /** Yalnız sıralamayı değiştirir, foto elemez. */
    val isOrdering: Boolean get() = this == BIG || this == RANDOM

    /** Birlikte hep boş sonuç veren karşıtı. */
    val opposite: PhotoFilter?
        get() = when (this) {
            FACE -> NO_FACE
            NO_FACE -> FACE
            else -> null
        }

    /** Bu filtre açılınca geçerli olacak küme. */
    fun addedTo(current: Set<PhotoFilter>): Set<PhotoFilter> = current + this - setOfNotNull(opposite)
}

sealed interface SwipeScope {
    val badgeLabel: String

    /** Silinme ihtimali yüksek fotoğraflar, en güçlü aday önce. */
    data object Candidates : SwipeScope {
        override val badgeLabel = "Silinme adayları"
    }

    data class Month(
        val yearMonth: String,
        override val badgeLabel: String,
        val startMs: Long,
        val endExclusiveMs: Long,
    ) : SwipeScope

    data class Folder(
        val relativePath: String,
        override val badgeLabel: String,
    ) : SwipeScope
}

object FilterQuery {

    private const val BASE = "isHidden = 0 AND trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0"

    fun badShot(t: FilterThresholds): String =
        "(scanStage >= 1 AND (blurVar < ${t.blurMax} OR brightness < 22.0 OR brightness > 240.0 OR colorStd < 10.0))"

    fun lowRes(t: FilterThresholds): String =
        "(width > 0 AND height > 0 AND (width < ${t.lowResMax} OR height < ${t.lowResMax}))"

    fun oldWhatsapp(t: FilterThresholds, now: Long): String =
        "(relativePath LIKE '%WhatsApp%' AND dateTaken < ${now - t.oldWhatsappDays.toLong() * 86_400_000L})"

    private fun buildWhere(
        filters: Set<PhotoFilter>,
        thresholds: FilterThresholds,
        scope: SwipeScope?,
        now: Long,
    ): Pair<String, Array<Any>> {
        val parts = mutableListOf(BASE)
        val args = mutableListOf<Any>()

        when (scope) {
            is SwipeScope.Month -> {
                parts += "dateTaken >= ${scope.startMs} AND dateTaken < ${scope.endExclusiveMs}"
            }
            is SwipeScope.Folder -> {
                parts += "relativePath = ?"
                args += scope.relativePath
            }
            SwipeScope.Candidates -> parts += "${JunkSignal.scoreSql(thresholds, now)} >= ${thresholds.junkMinScore}"
            null -> Unit
        }

        for (f in filters) {
            when (f) {
                PhotoFilter.TEXT -> parts += "charCount >= ${thresholds.textMinChars}"
                PhotoFilter.DOCUMENT -> parts += "charCount >= ${thresholds.docMinChars}"
                PhotoFilter.FACE -> parts += "faceCount > 0"
                PhotoFilter.NO_FACE -> parts += "faceCount = 0"
                PhotoFilter.FOOD -> parts += "foodScore >= ${thresholds.foodMinScore}"
                PhotoFilter.QR -> parts += "hasBarcode = 1"
                PhotoFilter.WHATSAPP -> parts += "relativePath LIKE '%WhatsApp%'"
                PhotoFilter.TELEGRAM -> parts += "relativePath LIKE '%Telegram%'"
                PhotoFilter.DOWNLOAD -> parts += "relativePath LIKE 'Download/%'"
                PhotoFilter.SCREENSHOT -> parts += "relativePath LIKE '%Screenshot%'"
                PhotoFilter.NO_EXIF -> parts += "hasCameraExif = 0"
                PhotoFilter.BAD_SHOT -> parts += badShot(thresholds)
                PhotoFilter.LOW_RES -> parts += lowRes(thresholds)
                PhotoFilter.OLD_WHATSAPP -> parts += oldWhatsapp(thresholds, now)
                PhotoFilter.BIG, PhotoFilter.RANDOM -> Unit
            }
        }
        return parts.joinToString(" AND ") to args.toTypedArray()
    }

    private fun order(filters: Set<PhotoFilter>, seed: Long, candidateScore: String?): String = when {
        PhotoFilter.RANDOM in filters -> "((mediaId * 2654435761 + $seed) % 1000003)"
        PhotoFilter.BIG in filters -> "sizeBytes DESC"
        candidateScore != null -> "$candidateScore DESC, dateTaken DESC"
        else -> "dateTaken DESC"
    }

    fun deck(
        filters: Set<PhotoFilter>,
        limit: Int,
        seed: Long,
        now: Long,
        thresholds: FilterThresholds = FilterThresholds(),
        scope: SwipeScope? = null,
    ): SupportSQLiteQuery {
        val (whereSql, args) = buildWhere(filters, thresholds, scope, now)
        val candidates = scope == SwipeScope.Candidates
        val mask = if (candidates) JunkSignal.maskSql(thresholds, now) else "0"
        val score = if (candidates) JunkSignal.scoreSql(thresholds, now) else null
        return SimpleSQLiteQuery(
            "SELECT *, $mask AS junkMask FROM photos WHERE $whereSql " +
                "ORDER BY ${order(filters, seed, score)} LIMIT $limit",
            args,
        )
    }

    fun grid(
        filters: Set<PhotoFilter>,
        seed: Long,
        now: Long,
        thresholds: FilterThresholds = FilterThresholds(),
        scope: SwipeScope? = null,
        limit: Int? = null,
    ): SupportSQLiteQuery {
        val (whereSql, args) = buildWhere(filters, thresholds, scope, now)
        val score = if (scope == SwipeScope.Candidates) JunkSignal.scoreSql(thresholds, now) else null
        return SimpleSQLiteQuery(
            "SELECT mediaId, dateModified, sizeBytes FROM photos WHERE $whereSql " +
                "ORDER BY ${order(filters, seed, score)}" + (limit?.let { " LIMIT $it" } ?: ""),
            args,
        )
    }

    fun count(
        filters: Set<PhotoFilter>,
        now: Long,
        thresholds: FilterThresholds = FilterThresholds(),
        scope: SwipeScope? = null,
    ): SupportSQLiteQuery {
        val (whereSql, args) = buildWhere(filters, thresholds, scope, now)
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM photos WHERE $whereSql", args)
    }
}
