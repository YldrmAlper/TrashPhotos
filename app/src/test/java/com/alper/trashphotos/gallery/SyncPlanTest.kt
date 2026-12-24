package com.alper.trashphotos.gallery

import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.data.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SyncPlanTest {

    private fun photo(id: Long, modified: Long = 1L) = PhotoEntity(
        mediaId = id, dateTaken = 0L, dateModified = modified, relativePath = "", displayName = "",
        width = 1, height = 1, sizeBytes = 1L,
    )

    private fun row(id: Long, queued: Boolean = false, trashedAt: Long? = null, hidden: Boolean = false) =
        SyncState(id, dateModified = 1L, inTrashQueue = queued, trashedAt = trashedAt, isHidden = hidden)

    private fun plan(
        found: List<PhotoEntity>,
        existing: List<SyncState>,
        full: Boolean = true,
        trash: Set<Long> = emptySet(),
    ) = planSync(found.associateBy { it.mediaId }, existing, full) { trash }

    @Test
    fun partialAccessHidesMissingRowsInsteadOfDeleting() {
        val p = plan(listOf(photo(1)), listOf(row(1), row(2), row(3, hidden = true)), full = false)
        assertEquals(emptyList<Long>(), p.deletes)
        assertEquals(listOf(2L), p.hide)
    }

    @Test
    fun fullAccessShowsHiddenRowsAndDeletesMissingOnes() {
        val p = plan(listOf(photo(1)), listOf(row(1, hidden = true), row(2), row(3, hidden = true)))
        assertEquals(listOf(1L), p.show)
        assertEquals(listOf(2L, 3L), p.deletes)
        assertEquals(emptyList<Long>(), p.hide)
    }

    @Test
    fun queuedPhotoFoundInSystemTrashIsMarkedTrashed() {
        val p = plan(emptyList(), listOf(row(1, queued = true), row(2, queued = true), row(3)), trash = setOf(1L, 3L))
        assertEquals(listOf(1L), p.trashed)
        assertEquals(listOf(2L, 3L), p.deletes)
    }

    @Test
    fun alreadyTrashedRowsAreKeptAndRestoredOnesDetected() {
        val p = plan(listOf(photo(1)), listOf(row(1, trashedAt = 5L), row(2, trashedAt = 5L)))
        assertEquals(listOf(1L), p.restored)
        assertEquals(emptyList<Long>(), p.deletes)
    }

    @Test
    fun detectsNewAndModifiedPhotos() {
        val p = plan(listOf(photo(1, modified = 2L), photo(2)), listOf(row(1)))
        assertEquals(listOf(1L), p.modified.map { it.mediaId })
        assertEquals(listOf(2L), p.inserts.map { it.mediaId })
    }

    @Test
    fun unchangedGalleryNeedsNoWrites() {
        assertFalse(plan(listOf(photo(1)), listOf(row(1))).hasRowChanges)
    }
}
