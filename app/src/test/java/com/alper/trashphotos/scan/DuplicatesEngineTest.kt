package com.alper.trashphotos.scan

import com.alper.trashphotos.data.DupCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicatesEngineTest {

    private val hash = 0x1234_5678_9ABC_DEF0L
    private val day = 86_400_000L

    private fun photo(id: Long, takenDay: Long, size: Long = 1000, brightness: Float = 100f, w: Int = 1080, h: Int = 1920) =
        DupCandidate(id, takenDay * day, 0, "DCIM/", "$id.jpg", w, h, size, hash, 50f, brightness, 40f)

    private fun kinds(vararg photos: DupCandidate, content: (DupCandidate) -> String?) =
        DuplicatesEngine.group(photos.sortedByDescending { it.dateTaken }, 5, content).map { it.kind }

    @Test
    fun `same bytes are an exact copy`() {
        assertEquals(listOf(DupKind.EXACT), kinds(photo(1, 1), photo(2, 90)) { "a" })
    }

    @Test
    fun `same look but different bytes is only similar`() {
        assertEquals(listOf(DupKind.SIMILAR), kinds(photo(1, 1), photo(2, 90)) { "${it.mediaId}" })
    }

    @Test
    fun `different size is never read or called exact`() {
        assertEquals(listOf(DupKind.SIMILAR), kinds(photo(1, 1), photo(2, 90, size = 900)) { error("okunmamalı") })
    }

    @Test
    fun `unreadable file is not an exact copy`() {
        assertEquals(listOf(DupKind.SIMILAR), kinds(photo(1, 1), photo(2, 90)) { null })
    }

    @Test
    fun `far apart photos that differ in light or shape are not grouped`() {
        assertTrue(kinds(photo(1, 1), photo(2, 90, brightness = 140f)) { "a" }.isEmpty())
        assertTrue(kinds(photo(1, 1), photo(2, 90, h = 1080)) { "a" }.isEmpty())
    }

    @Test
    fun `rotated copy still matches`() {
        assertEquals(1, kinds(photo(1, 1), photo(2, 90, size = 900, w = 1920, h = 1080)) { "a" }.size)
    }
}
