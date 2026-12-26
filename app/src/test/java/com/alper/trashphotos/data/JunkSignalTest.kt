package com.alper.trashphotos.data

import com.alper.trashphotos.scan.FilterThresholds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JunkSignalTest {

    @Test
    fun `mask is decoded to reasons`() {
        val mask = listOf(JunkSignal.SCREENSHOT, JunkSignal.TEXT).sumOf { 1 shl it.ordinal }
        assertEquals(listOf("Ekran görüntüsü", "Kısa yazı"), JunkSignal.labels(mask))
        assertEquals(emptyList<String>(), JunkSignal.labels(0))
    }

    @Test
    fun `text alone is not enough to be a candidate`() {
        assertTrue(JunkSignal.TEXT.defaultPoints < JunkSignal.DEFAULT_MIN_SCORE)
    }

    @Test
    fun `custom points and limit reach the query`() {
        val t = FilterThresholds(junkMinScore = 4, junkPoints = JunkSignal.DEFAULT_POINTS + (JunkSignal.QR to -5))
        assertTrue(JunkSignal.scoreSql(t, 0L).contains("WHEN hasBarcode = 1 THEN -5"))
        assertTrue(JunkSignal.maskSql(t, 0L).contains("WHEN hasBarcode = 1 THEN 0"))
        assertTrue(FilterQuery.count(emptySet(), 0L, t, SwipeScope.Candidates).sql.endsWith(">= 4"))
    }
}
