package com.alper.trashphotos.gallery

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.alper.trashphotos.data.PhotoDao
import com.alper.trashphotos.data.PhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GallerySync {

    data class Result(val added: Int, val modified: Int, val removed: Int)

    fun uriOf(mediaId: Long): Uri =
        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaId)

    /**
     * "Aşama 0": MediaStore ile Room'u karşılaştırır. Görsel açmaz, sadece metadata okur.
     * 18k foto için ~1-2 sn.
     */
    suspend fun sync(context: Context, dao: PhotoDao): Result = withContext(Dispatchers.IO) {
        val found = HashMap<Long, PhotoEntity>(20_000)
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE,
        )
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, null, null, null,
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val iTaken = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val iMod = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val iPath = c.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
            val iName = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val iW = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val taken = if (c.isNull(iTaken)) 0L else c.getLong(iTaken)
                val added = if (c.isNull(iAdded)) 0L else c.getLong(iAdded) * 1000L
                found[id] = PhotoEntity(
                    mediaId = id,
                    dateTaken = if (taken > 0) taken else added,
                    dateModified = if (c.isNull(iMod)) 0L else c.getLong(iMod),
                    relativePath = c.getString(iPath) ?: "",
                    displayName = c.getString(iName) ?: "",
                    width = if (c.isNull(iW)) 0 else c.getInt(iW),
                    height = if (c.isNull(iH)) 0 else c.getInt(iH),
                    sizeBytes = if (c.isNull(iSize)) 0L else c.getLong(iSize),
                )
            }
        }

        val existing = dao.getSyncInfo().associateBy { it.mediaId }

        val inserts = ArrayList<PhotoEntity>()
        val modified = ArrayList<PhotoEntity>()
        val restored = ArrayList<Long>()
        for ((id, e) in found) {
            val old = existing[id]
            when {
                old == null -> inserts += e
                old.trashedAt != null -> restored += id
                old.dateModified != e.dateModified -> modified += e
            }
        }
        // Galeriden silinenler (bizim çöpe attıklarımız hariç; onları "son taşınanlar" için tutuyoruz)
        val deletes = existing.values
            .filter { it.mediaId !in found && it.trashedAt == null }
            .map { it.mediaId }

        if (inserts.isNotEmpty() || modified.isNotEmpty() || deletes.isNotEmpty() || restored.isNotEmpty()) {
            dao.applySync(inserts, modified, deletes, restored)
        }
        dao.purgeExpiredTrash(System.currentTimeMillis() - 30L * 86_400_000L)
        Result(inserts.size, modified.size, deletes.size)
    }
}

