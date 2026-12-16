package com.alper.trashphotos.ui

import android.app.Application
import android.app.PendingIntent
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alper.trashphotos.TrashApp
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.gallery.GallerySync
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = (app as TrashApp).db.photoDao()

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val totalCount = dao.totalCount().state(0)
    val pendingCount = dao.pendingCount().state(0)
    val queueCount = dao.queueCount().state(0)
    val queueBytes = dao.queueBytes().state(0L)
    val deck = dao.deck(DECK_SIZE).state(emptyList())
    val queue = dao.queue().state(emptyList())

    var syncing by mutableStateOf(false)
        private set
    var initialSyncDone by mutableStateOf(false)
        private set

    // ---------- Senkron ----------

    fun sync() {
        if (syncing) return
        syncing = true
        viewModelScope.launch {
            try {
                GallerySync.sync(getApplication(), dao)
            } catch (_: Exception) {
                // izin yoksa veya MediaStore hata verirse sessizce geç
            } finally {
                syncing = false
                initialSyncDone = true
            }
        }
    }

    // ---------- Kaydırma + geri al ----------

    private data class UndoEntry(val mediaId: Long, val trashed: Boolean)

    private val undoStack = ArrayDeque<UndoEntry>()
    var canUndo by mutableStateOf(false)
        private set

    private fun push(entry: UndoEntry) {
        undoStack.addLast(entry)
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        canUndo = true
    }

    fun swipeLeft(photo: PhotoEntity) {
        push(UndoEntry(photo.mediaId, trashed = true))
        viewModelScope.launch { dao.setQueued(photo.mediaId, true, System.currentTimeMillis()) }
    }

    fun swipeRight(photo: PhotoEntity) {
        push(UndoEntry(photo.mediaId, trashed = false))
        viewModelScope.launch { dao.setReviewed(photo.mediaId, true) }
    }

    fun undo() {
        val e = undoStack.removeLastOrNull() ?: return
        canUndo = undoStack.isNotEmpty()
        viewModelScope.launch {
            if (e.trashed) dao.setQueued(e.mediaId, false, null) else dao.setReviewed(e.mediaId, false)
        }
    }

    // ---------- Çöp kuyruğu ----------

    fun removeFromQueue(mediaId: Long) {
        undoStack.removeAll { it.mediaId == mediaId }
        canUndo = undoStack.isNotEmpty()
        viewModelScope.launch { dao.setQueued(mediaId, false, null) }
    }

    private var pendingTrashIds: List<Long> = emptyList()

    /** Sistem onay penceresi için PendingIntent hazırlar. Kuyruk boşsa null. */
    suspend fun createTrashRequest(): PendingIntent? {
        val ids = dao.queueIds(TRASH_BATCH)
        if (ids.isEmpty()) return null
        pendingTrashIds = ids
        val uris = ids.map { GallerySync.uriOf(it) }
        return MediaStore.createTrashRequest(getApplication<Application>().contentResolver, uris, true)
    }

    fun onTrashResult(approved: Boolean) {
        val ids = pendingTrashIds
        pendingTrashIds = emptyList()
        if (!approved || ids.isEmpty()) return
        val idSet = ids.toSet()
        undoStack.removeAll { it.mediaId in idSet }
        canUndo = undoStack.isNotEmpty()
        viewModelScope.launch { dao.markTrashed(ids, System.currentTimeMillis()) }
    }

    companion object {
        const val DECK_SIZE = 20
        const val MAX_UNDO = 50
        const val TRASH_BATCH = 500
    }
}
