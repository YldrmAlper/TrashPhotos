package com.alper.trashphotos.ui

import android.os.SystemClock
import android.app.Application
import android.app.PendingIntent
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.alper.trashphotos.TrashApp
import com.alper.trashphotos.crash.CrashReport
import com.alper.trashphotos.crash.CrashReporter
import com.alper.trashphotos.data.DeckPhoto
import com.alper.trashphotos.data.FilterQuery
import com.alper.trashphotos.data.GridPhoto
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.data.PhotoFilter
import com.alper.trashphotos.data.SwipeScope
import com.alper.trashphotos.gallery.GallerySync
import com.alper.trashphotos.gallery.MediaAccess
import com.alper.trashphotos.gallery.Permissions
import com.alper.trashphotos.scan.ScanProgress
import com.alper.trashphotos.scan.EtaEstimator
import com.alper.trashphotos.scan.ContentHash
import com.alper.trashphotos.scan.DupGroup
import com.alper.trashphotos.scan.DuplicatesEngine
import com.alper.trashphotos.scan.FilterThresholds
import com.alper.trashphotos.scan.ScanSettings
import com.alper.trashphotos.scan.ScanWorker
import com.alper.trashphotos.scan.StopReason
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = (app as TrashApp).db.photoDao()
    val statsStore = (app as TrashApp).stats

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val totalCount = dao.totalCount().state(0)
    val pendingCount = dao.pendingCount().state(0)
    val queueCount = dao.queueCount().state(0)
    val queueBytes = dao.queueBytes().state(0L)
    val queue = dao.queue().state(emptyList())
    val trashedPhotos = dao.trashedPhotos().state(emptyList())
    val keptCount = dao.keptCount().state(0)
    val totalGalleryBytes = dao.totalGalleryBytes().state(0L)
    val monthBuckets = dao.monthBuckets().state(emptyList())
    val folderBuckets = dao.folderBuckets().state(emptyList())
    val quickScanned = dao.scannedCount(1).state(0)
    val mlScanned = dao.scannedCount(2).state(0)

    // ---------- Ayarlar, Kapsam & Filtreler ----------

    val thresholds = MutableStateFlow(ScanSettings.thresholds(app))

    fun updateThresholds(next: FilterThresholds) {
        ScanSettings.saveThresholds(getApplication(), next)
        thresholds.value = next
    }

    private val randomSeed = System.currentTimeMillis() % 1_000_003
    val filters = MutableStateFlow<Set<PhotoFilter>>(emptySet())
    val scope = MutableStateFlow<SwipeScope?>(null)

    fun setScope(s: SwipeScope?) {
        scope.value = s
    }

    // Ay/klasör kartındaki sayı filtresizdir; önceki filtre açık kalırsa deste boş görünebilir.
    fun openMonth(yearMonth: String) {
        filters.value = emptySet()
        val (start, end) = monthRangeMs(yearMonth)
        scope.value = SwipeScope.Month(yearMonth, formatYearMonth(yearMonth), start, end)
    }

    fun openFolder(relativePath: String) {
        filters.value = emptySet()
        val label = folderName(relativePath).ifEmpty { "Kök dizin" }
        scope.value = SwipeScope.Folder(relativePath, label)
    }

    fun toggleFilter(f: PhotoFilter) {
        filters.value = filters.value.let { if (f in it) it - f else f.addedTo(it) }
    }

    fun showAll(scope: SwipeScope?) {
        this.scope.value = scope
        filters.value = emptySet()
    }

    fun selectSingleFilter(f: PhotoFilter?) {
        filters.value = if (f == null) emptySet() else setOf(f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val deck: StateFlow<List<DeckPhoto>> = combine(filters, thresholds, scope) { f, t, s -> Triple(f, t, s) }
        .flatMapLatest { (f, t, s) ->
            dao.deckRaw(FilterQuery.deck(f, DECK_SIZE, randomSeed, System.currentTimeMillis(), t, s))
        }
        .state(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredCount = combine(filters, thresholds, scope) { f, t, s -> Triple(f, t, s) }
        .flatMapLatest { (f, t, s) ->
            dao.countRaw(FilterQuery.count(f, System.currentTimeMillis(), t, s))
        }
        .map<Int, Int?> { it }
        .state(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val gridPhotos: StateFlow<List<GridPhoto>?> = combine(filters, thresholds, scope) { f, t, s -> Triple(f, t, s) }
        .flatMapLatest { (f, t, s) ->
            dao.gridRaw(FilterQuery.grid(f, randomSeed, System.currentTimeMillis(), t, s)).throttled(GRID_REFRESH_MS) { it }
        }
        .map<List<GridPhoto>, List<GridPhoto>?> { it }
        .state(null)

    /** Tarama her fotoda tabloya yazar; pahalı sayımlar o hızda değil, en çok bu aralıkla yenilenir. */
    private val tableChanges = combine(dao.pendingCount(), dao.scannedCount(1), dao.scannedCount(2)) { a, b, c -> Triple(a, b, c) }
        .distinctUntilChanged()

    /** Her filtre için: şimdiki seçime eklenirse kaç foto kalır. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val filterCounts: StateFlow<Map<PhotoFilter, Int>> =
        combine(filters, thresholds, scope) { f, t, s -> Triple(f, t, s) }
            .flatMapLatest { (f, t, s) ->
                tableChanges.throttled {
                    val now = System.currentTimeMillis()
                    PhotoFilter.entries.filter { !it.isOrdering && it !in f }
                        .associateWith { dao.countOnce(FilterQuery.count(it.addedTo(f), now, t, s)) }
                }
            }
            .state(emptyMap())

    data class Category(val filter: PhotoFilter, val count: Int, val cover: GridPhoto)

    /** Ana ekrandaki dolu kategoriler ve kapak fotoları. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val categories: StateFlow<List<Category>> = thresholds
        .flatMapLatest { t ->
            tableChanges.throttled {
                val now = System.currentTimeMillis()
                HOME_FILTERS.mapNotNull { f ->
                    val cover = dao.gridOnce(FilterQuery.grid(setOf(f), randomSeed, now, t, limit = 1)).firstOrNull()
                        ?: return@mapNotNull null
                    Category(f, dao.countOnce(FilterQuery.count(setOf(f), now, t)), cover)
                }
            }
        }
        .state(emptyList())

    /** Ana ekrandaki büyük kart: ilk aday, aday yoksa ilk incelenmemiş foto. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val heroPhoto: StateFlow<GridPhoto?> = thresholds
        .flatMapLatest { t ->
            tableChanges.throttled {
                val now = System.currentTimeMillis()
                dao.gridOnce(FilterQuery.grid(emptySet(), randomSeed, now, t, SwipeScope.Candidates, limit = 1)).firstOrNull()
                    ?: dao.gridOnce(FilterQuery.grid(emptySet(), randomSeed, now, t, limit = 1)).firstOrNull()
            }
        }
        .state(null)

    private fun <T, R> Flow<T>.throttled(everyMs: Long = REFRESH_MS, compute: suspend (T) -> R): Flow<R> = conflate().transform {
        emit(compute(it))
        delay(everyMs)
    }

    /** Ayarlar'da puan değişince kaç fotonun aday olduğu. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val candidateCount: StateFlow<Int> = thresholds
        .flatMapLatest { dao.countRaw(FilterQuery.count(emptySet(), System.currentTimeMillis(), it, SwipeScope.Candidates)) }
        .state(0)

    // ---------- Benzerler & Birebir Kopyalar ----------

    private val contentHash = ContentHash(app.contentResolver)

    @OptIn(ExperimentalCoroutinesApi::class)
    val dupGroups: StateFlow<List<DupGroup>> = combine(
        // Derin tarama bu alanları değiştirmez; her yazmada yeniden gruplanmasın.
        dao.dupCandidates().distinctUntilChanged(),
        thresholds.map { it.dupHammingMax }.distinctUntilChanged(),
        ::Pair,
    ).mapLatest { (list, maxHamming) ->
        withContext(Dispatchers.IO) {
            DuplicatesEngine.group(list, maxHamming) {
                ensureActive()
                contentHash.of(it)
            }
        }
    }.state(emptyList())

    fun resolveDupGroup(group: DupGroup, keeperIds: Set<Long>) {
        val keep = group.photos.filter { it.mediaId in keeperIds }.map { it.mediaId }
        val trash = group.photos.filter { it.mediaId !in keeperIds }.map { it.mediaId }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            if (keep.isNotEmpty()) dao.markReviewedBatch(keep, now)
            if (trash.isNotEmpty()) dao.markQueuedBatch(trash, now)
        }
    }

    fun keepAllInGroup(group: DupGroup) {
        val ids = group.photos.map { it.mediaId }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            if (ids.isNotEmpty()) dao.markReviewedBatch(ids, now)
        }
    }

    fun resetRecentKept(onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val count = dao.resetKeptSince(System.currentTimeMillis() - 3_600_000L)
            onDone(count)
        }
    }

    fun resetAllKept(onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val count = dao.resetAllKept()
            undoStack.clear()
            canUndo = false
            onDone(count)
        }
    }

    // ---------- Tarama ----------

    val scanRunning = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWorkFlow(ScanWorker.WORK_NAME)
        .map { list -> list.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } }
        .state(false)

    private val eta = EtaEstimator()

    val scan: StateFlow<ScanProgress> =
        combine(scanRunning, dao.totalCount(), dao.scannedCount(1), dao.scannedCount(2)) { running, total, quick, deep ->
            val now = ScanProgress(running, total, quick, deep)
            if (running && !now.quickPhase) {
                now.copy(secondsLeft = eta.secondsLeft(SystemClock.elapsedRealtime(), deep, total))
            } else {
                eta.reset()
                now
            }
        }.state(ScanProgress())

    /** Tarama sayfasındaki kutular: taramanın bulduğu, henüz incelenmemiş fotoğraflar. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val scanFindings: StateFlow<Map<PhotoFilter, Int>> = thresholds
        .flatMapLatest { t ->
            tableChanges.throttled {
                val now = System.currentTimeMillis()
                SCAN_FILTERS.associateWith { dao.countOnce(FilterQuery.count(setOf(it), now, t)) }
            }
        }
        .state(emptyMap())

    var lastStop by mutableStateOf(ScanSettings.lastStop(app))
        private set

    fun startScan() = ScanWorker.start(getApplication())

    fun stopScan() {
        ScanWorker.stop(getApplication())
        ScanSettings.setLastStop(getApplication(), StopReason.CANCELLED, 0)
        refreshLastStop()
    }

    fun refreshLastStop() {
        lastStop = ScanSettings.lastStop(getApplication())
    }

    var syncing by mutableStateOf(false)
        private set
    var initialSyncDone by mutableStateOf(false)
        private set

    // ---------- Çökme kaydı ----------

    var crash by mutableStateOf<CrashReport?>(null)
        private set

    init {
        viewModelScope.launch {
            crash = withContext(Dispatchers.IO) { runCatching { CrashReporter.pending(app) }.getOrNull() }
        }
    }

    fun dismissCrash() {
        crash?.let { CrashReporter.dismiss(getApplication(), it) }
        crash = null
    }

    // ---------- Senkron ----------

    fun sync() {
        if (syncing) return
        syncing = true
        viewModelScope.launch {
            try {
                GallerySync.sync(getApplication(), dao, statsStore)
            } catch (_: Exception) {
                // izin yoksa veya MediaStore hata verirse sessizce geç
            } finally {
                syncing = false
                initialSyncDone = true
            }
        }
    }

    // ---------- Kaydırma + geri al ----------

    private data class UndoEntry(val ids: Set<Long>, val trashed: Boolean)

    private val undoStack = ArrayDeque<UndoEntry>()
    var canUndo by mutableStateOf(false)
        private set

    private fun push(entry: UndoEntry) {
        undoStack.addLast(entry)
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        canUndo = true
    }

    /** Artık geri alınamayacak fotoları geçmişten çıkarır. */
    private fun forget(ids: Set<Long>) {
        val left = undoStack.map { it.copy(ids = it.ids - ids) }.filter { it.ids.isNotEmpty() }
        undoStack.clear()
        undoStack.addAll(left)
        canUndo = undoStack.isNotEmpty()
    }

    fun swipeLeft(photo: PhotoEntity) = mark(setOf(photo.mediaId), trashed = true)

    fun swipeRight(photo: PhotoEntity) = mark(setOf(photo.mediaId), trashed = false)

    /** Kuyruğa atar ya da "kalsın" işaretler; toplu işaretleme tek adımda geri alınır. */
    fun mark(ids: Set<Long>, trashed: Boolean) {
        if (ids.isEmpty()) return
        push(UndoEntry(ids, trashed))
        viewModelScope.launch { dao.markBatch(ids.toList(), trashed, System.currentTimeMillis()) }
    }

    fun undo() {
        val e = undoStack.removeLastOrNull() ?: return
        canUndo = undoStack.isNotEmpty()
        viewModelScope.launch { dao.unmarkBatch(e.ids.toList(), e.trashed) }
    }

    // ---------- Çöp kuyruğu & Geri yükleme ----------

    fun removeFromQueue(mediaId: Long) {
        forget(setOf(mediaId))
        viewModelScope.launch { dao.setQueued(mediaId, false, null) }
    }

    private var pendingTrashIds: List<Long> = emptyList()
    private var pendingRestoreIds: List<Long> = emptyList()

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
        forget(ids.toSet())
        viewModelScope.launch {
            statsStore.recordTrashed(dao.moveQueuedToTrashed(ids, System.currentTimeMillis()))
        }
    }

    /** Çöpten geri yükleme isteği hazırlar. Sistem dışından silinmiş olanları DB'den temizler. */
    suspend fun createRestoreRequest(requestedIds: List<Long>): PendingIntent? = withContext(Dispatchers.IO) {
        if (requestedIds.isEmpty()) return@withContext null
        val cr = getApplication<Application>().contentResolver
        val existingIds = HashSet<Long>()
        val args = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
            putString(
                android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Images.Media._ID} IN (${requestedIds.joinToString(",")})",
            )
        }
        cr.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            args,
            null,
        )?.use { c ->
            val idx = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (c.moveToNext()) existingIds += c.getLong(idx)
        }

        val valid = requestedIds.filter { it in existingIds }
        val missing = requestedIds.filter { it !in existingIds }
        // Kısmi izinde görünmeyen foto kalıcı silinmiş sayılmaz.
        if (missing.isNotEmpty() && Permissions.status(getApplication()) == MediaAccess.FULL) {
            dao.deleteIds(missing)
        }
        if (valid.isEmpty()) return@withContext null

        pendingRestoreIds = valid
        val uris = valid.map { GallerySync.uriOf(it) }
        MediaStore.createTrashRequest(cr, uris, false)
    }

    fun onRestoreResult(approved: Boolean) {
        val ids = pendingRestoreIds
        pendingRestoreIds = emptyList()
        if (!approved || ids.isEmpty()) return
        viewModelScope.launch {
            val entities = dao.getByIds(ids)
            statsStore.recordRestored(entities)
            dao.markRestored(ids, System.currentTimeMillis())
        }
    }

    companion object {
        const val DECK_SIZE = 20
        const val MAX_UNDO = 50
        private const val REFRESH_MS = 1_500L
        val SCAN_FILTERS = listOf(
            PhotoFilter.TEXT, PhotoFilter.FACE, PhotoFilter.DOCUMENT, PhotoFilter.FOOD, PhotoFilter.QR, PhotoFilter.BAD_SHOT,
        )
        private const val GRID_REFRESH_MS = 300L
        private val HOME_FILTERS = listOf(
            PhotoFilter.SCREENSHOT, PhotoFilter.BAD_SHOT, PhotoFilter.OLD_WHATSAPP, PhotoFilter.QR,
            PhotoFilter.TEXT, PhotoFilter.DOCUMENT, PhotoFilter.FACE, PhotoFilter.NO_FACE, PhotoFilter.FOOD,
            PhotoFilter.WHATSAPP, PhotoFilter.LOW_RES, PhotoFilter.BIG,
        )
        const val TRASH_BATCH = 500
    }
}
