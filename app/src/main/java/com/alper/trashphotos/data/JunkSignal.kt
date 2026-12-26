package com.alper.trashphotos.data

import com.alper.trashphotos.scan.FilterThresholds

/**
 * Silinme adayı işaretleri. Puanı [MIN_SCORE] ve üstü olan foto aday sayılır.
 * Yazı tek başına yetmez (belge olabilir); yüzlü ve belge fotoğrafları puan kaybeder.
 * Taranmamış foto için NULL değerler puan getirmez.
 */
enum class JunkSignal(val points: Int, val label: String?) {
    BAD_SHOT(3, "Kötü çekim"),
    SCREENSHOT(2, "Ekran görüntüsü"),
    OLD_WHATSAPP(2, "Eski WhatsApp"),
    QR(2, "QR/Barkod"),
    LOW_RES(1, "Düşük çözünürlük"),
    DOWNLOADED(1, "İndirilen"),
    FOOD(1, "Yemek"),
    TEXT(1, "Yazılı"),
    FACE(-1, null),
    DOCUMENT(-1, null);

    private fun condition(t: FilterThresholds, now: Long): String = when (this) {
        // Beyaz belge "aşırı parlak" görünür; yazısı okunmadan kötü çekim sayılmaz.
        BAD_SHOT -> "(${FilterQuery.badShot(t)} AND charCount < ${t.docMinChars})"
        SCREENSHOT -> IS_SCREENSHOT
        OLD_WHATSAPP -> FilterQuery.oldWhatsapp(t, now)
        QR -> "hasBarcode = 1"
        LOW_RES -> FilterQuery.lowRes(t)
        DOWNLOADED -> "(relativePath LIKE 'Download/%' OR relativePath LIKE '%Telegram%')"
        FOOD -> "foodScore >= ${t.foodMinScore}"
        TEXT -> "(charCount >= ${t.textMinChars} AND charCount < ${t.docMinChars})"
        FACE -> "faceCount > 0"
        // Sohbet ekran görüntüsü de çok yazılıdır; belge koruması yalnız gerçek fotoğraflara.
        DOCUMENT -> "(charCount >= ${t.docMinChars} AND NOT $IS_SCREENSHOT)"
    }

    companion object {
        const val MIN_SCORE = 2
        private const val IS_SCREENSHOT = "relativePath LIKE '%Screenshot%'"

        private fun sum(t: FilterThresholds, now: Long, value: (JunkSignal) -> Int): String =
            entries.joinToString(" + ", "(", ")") { "(CASE WHEN ${it.condition(t, now)} THEN ${value(it)} ELSE 0 END)" }

        fun scoreSql(t: FilterThresholds, now: Long): String = sum(t, now) { it.points }

        fun maskSql(t: FilterThresholds, now: Long): String = sum(t, now) { 1 shl it.ordinal }

        fun labels(mask: Int): List<String> =
            entries.filter { mask and (1 shl it.ordinal) != 0 }.mapNotNull { it.label }
    }
}
