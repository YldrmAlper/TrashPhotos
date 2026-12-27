package com.alper.trashphotos.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoFilterTest {
    @Test
    fun `yuzlu ve yuzsuz birbirinin yerine gecer`() {
        val now = setOf(PhotoFilter.FACE, PhotoFilter.TEXT)
        assertEquals(setOf(PhotoFilter.NO_FACE, PhotoFilter.TEXT), PhotoFilter.NO_FACE.addedTo(now))
        assertEquals(setOf(PhotoFilter.FACE, PhotoFilter.TEXT, PhotoFilter.QR), PhotoFilter.QR.addedTo(now))
    }
}
