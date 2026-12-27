package com.alper.trashphotos.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanProgressTest {

    @Test
    fun `deep phase starts after the quick one and only finishes at the last photo`() {
        assertTrue(ScanProgress(total = 200, quick = 100).quickPhase)
        assertEquals(50, ScanProgress(total = 200, quick = 100).percent)
        val almost = ScanProgress(total = 1000, quick = 1000, deep = 999)
        assertEquals(99, almost.percent)
        assertFalse(almost.finished)
        assertTrue(almost.copy(deep = 1000).finished)
    }

    @Test
    fun `empty gallery is neither finished nor divided by zero`() {
        assertEquals(0, ScanProgress().percent)
        assertFalse(ScanProgress().finished)
    }

    @Test
    fun `time left follows the recent speed`() {
        val eta = EtaEstimator()
        assertNull(eta.secondsLeft(0, 0, 100))
        assertNull(eta.secondsLeft(2_000, 4, 100))
        assertEquals(40L, eta.secondsLeft(10_000, 20, 100))
    }

    @Test
    fun `old slow samples are forgotten`() {
        val eta = EtaEstimator()
        eta.secondsLeft(0, 0, 1000)
        eta.secondsLeft(100_000, 10, 1000)
        assertEquals(89L, eta.secondsLeft(110_000, 110, 1000))
    }
}
