package com.alper.trashphotos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JunkSignalTest {

    @Test
    fun `mask is decoded to reasons and protections stay hidden`() {
        val mask = listOf(JunkSignal.SCREENSHOT, JunkSignal.TEXT, JunkSignal.FACE).sumOf { 1 shl it.ordinal }
        assertEquals(listOf("Ekran görüntüsü", "Yazılı"), JunkSignal.labels(mask))
        assertEquals(emptyList<String>(), JunkSignal.labels(0))
    }

    @Test
    fun `text alone is not enough to be a candidate`() {
        assertTrue(JunkSignal.TEXT.points < JunkSignal.MIN_SCORE)
    }
}
