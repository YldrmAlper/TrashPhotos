package com.alper.trashphotos.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DragSelectionTest {
    private val ids = (10L..19L).toList()

    @Test
    fun `parmak ilerledikce secim buyur, geri gelince daralir`() {
        val drag = DragSelection(ids, emptySet(), from = 2)
        assertEquals(setOf(12L), drag.at(2))
        assertEquals(setOf(12L, 13L, 14L, 15L), drag.at(5))
        assertEquals(setOf(12L, 13L), drag.at(3))
        assertEquals(setOf(10L, 11L, 12L), drag.at(0))
    }

    @Test
    fun `onceki secim korunur`() {
        val drag = DragSelection(ids, setOf(19L), from = 0)
        assertEquals(setOf(10L, 11L, 19L), drag.at(1))
        assertEquals(setOf(10L, 19L), drag.at(0))
    }

    @Test
    fun `secili kareden baslayinca aralik secimden cikar`() {
        val drag = DragSelection(ids, setOf(11L, 12L, 13L, 18L), from = 1)
        assertEquals(setOf(13L, 18L), drag.at(2))
        assertEquals(setOf(12L, 13L, 18L), drag.at(1))
    }
}
