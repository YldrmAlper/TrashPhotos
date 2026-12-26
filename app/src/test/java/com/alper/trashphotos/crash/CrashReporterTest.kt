package com.alper.trashphotos.crash

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReporterTest {
    private val foreground = 100
    private val cached = 400

    @Test
    fun `cokme ve donma her zaman, bellek kapatmasi yalniz kullanilirken sayilir`() {
        assertTrue(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_CRASH, cached))
        assertTrue(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_CRASH_NATIVE, cached))
        assertTrue(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_ANR, foreground))
        assertTrue(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_LOW_MEMORY, foreground))
        assertFalse(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_LOW_MEMORY, cached))
        assertFalse(CrashReporter.isUnexpected(ApplicationExitInfo.REASON_USER_REQUESTED, foreground))
    }

    @Test
    fun `yerel kayitta yalniz sinyal ve kitaplik adlari kalir`() {
        val raw = "\u0001SIGSEGV\u0002\u0003/data/app/lib/libmlkit.so\u0000gizli metin parcasi\u0001SIGSEGV\u0000"
        assertEquals("SIGSEGV\n/data/app/lib/libmlkit.so", CrashReporter.nativeSummary(raw))
    }
}
