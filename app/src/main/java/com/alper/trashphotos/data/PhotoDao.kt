package com.alper.trashphotos.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PhotoDao {

    // ---------- Senkronizasyon ----------

    @Query("SELECT mediaId, dateModified, inTrashQueue, trashedAt, isHidden FROM photos")
    abstract suspend fun getSyncStates(): List<SyncState>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(items: List<PhotoEntity>)

    @Query(
        """UPDATE photos SET dateModified = :dateModified, sizeBytes = :size, width = :w, height = :h,
           relativePath = :path, displayName = :name,
           scanStage = 0, dHash = NULL, blurVar = NULL, brightness = NULL, colorStd = NULL,
           hasCameraExif = NULL, charCount = NULL, faceCount = NULL, foodScore = NULL,
           labels = NULL, hasBarcode = NULL, textSnippet = NULL, mlAttempts = 0
           WHERE mediaId = :id"""
    )
    abstract suspend fun resetModified(
        id: Long, dateModified: Long, size: Long, w: Int, h: Int, path: String, name: String,
    )

    @Query("DELETE FROM photos WHERE mediaId IN (:ids)")
    abstract suspend fun deleteIds(ids: List<Long>)

    /** Senkron sürerken çöpe taşınan satır silinmesin diye trashedAt yeniden kontrol edilir. */
    @Query("DELETE FROM photos WHERE trashedAt IS NULL AND mediaId IN (:ids)")
    abstract suspend fun deleteMissing(ids: List<Long>)

    /** Uygulama dışından çöpten geri alınanlar: tekrar karşına çıkmasın diye reviewed. */
    @Query("UPDATE photos SET trashedAt = NULL, isReviewed = 1, reviewedAt = :time WHERE mediaId IN (:ids)")
    abstract suspend fun markRestored(ids: List<Long>, time: Long)

    @Query("UPDATE photos SET isHidden = :hidden WHERE mediaId IN (:ids)")
    abstract suspend fun setHidden(ids: List<Long>, hidden: Boolean)

    @Transaction
    open suspend fun applySync(
        inserts: List<PhotoEntity>,
        modified: List<PhotoEntity>,
        deletes: List<Long>,
        restored: List<Long>,
        hide: List<Long>,
        show: List<Long>,
    ) {
        inserts.chunked(500).forEach { insertAll(it) }
        modified.forEach {
            resetModified(it.mediaId, it.dateModified, it.sizeBytes, it.width, it.height, it.relativePath, it.displayName)
        }
        deletes.chunked(500).forEach { deleteMissing(it) }
        val now = System.currentTimeMillis()
        restored.chunked(500).forEach { markRestored(it, now) }
        hide.chunked(500).forEach { setHidden(it, true) }
        show.chunked(500).forEach { setHidden(it, false) }
    }

    // ---------- Sayılar ----------

    @Query("SELECT COUNT(*) FROM photos WHERE isHidden = 0 AND trashedAt IS NULL")
    abstract fun totalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photos WHERE isHidden = 0 AND trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0")
    abstract fun pendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photos WHERE isHidden = 0 AND inTrashQueue = 1")
    abstract fun queueCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM photos WHERE isHidden = 0 AND inTrashQueue = 1")
    abstract fun queueBytes(): Flow<Long>

    // ---------- Deste ----------

    @Query(
        """SELECT * FROM photos
           WHERE isHidden = 0 AND trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0
           ORDER BY dateTaken DESC LIMIT :limit"""
    )
    abstract fun deck(limit: Int): Flow<List<PhotoEntity>>

    @Query("UPDATE photos SET inTrashQueue = :value, queuedAt = :time WHERE mediaId = :id")
    abstract suspend fun setQueued(id: Long, value: Boolean, time: Long?)

    // ---------- Filtreli deste (dinamik SQL) ----------

    @RawQuery(observedEntities = [PhotoEntity::class])
    abstract fun deckRaw(query: SupportSQLiteQuery): Flow<List<DeckPhoto>>

    @RawQuery(observedEntities = [PhotoEntity::class])
    abstract fun countRaw(query: SupportSQLiteQuery): Flow<Int>

    @RawQuery(observedEntities = [PhotoEntity::class])
    abstract fun gridRaw(query: SupportSQLiteQuery): Flow<List<GridPhoto>>

    @RawQuery
    abstract suspend fun countOnce(query: SupportSQLiteQuery): Int

    @RawQuery
    abstract suspend fun gridOnce(query: SupportSQLiteQuery): List<GridPhoto>

    /** Toplu işaretleme; SQLite değişken sınırı aşılmasın diye parçalı, yarım kalmasın diye tek işlem. */
    @Transaction
    open suspend fun markBatch(ids: List<Long>, trashed: Boolean, time: Long) {
        ids.chunked(500).forEach { if (trashed) markQueuedBatch(it, time) else markReviewedBatch(it, time) }
    }

    @Transaction
    open suspend fun unmarkBatch(ids: List<Long>, trashed: Boolean) {
        ids.chunked(500).forEach { if (trashed) unqueueBatch(it) else unreviewBatch(it) }
    }

    @Query("UPDATE photos SET inTrashQueue = 0, queuedAt = NULL WHERE mediaId IN (:ids)")
    abstract suspend fun unqueueBatch(ids: List<Long>)

    @Query("UPDATE photos SET isReviewed = 0, reviewedAt = NULL WHERE mediaId IN (:ids)")
    abstract suspend fun unreviewBatch(ids: List<Long>)

    // ---------- Tarama ----------

    @Query("SELECT COUNT(*) FROM photos WHERE scanStage = :stage AND isHidden = 0 AND trashedAt IS NULL")
    abstract suspend fun countAtStage(stage: Int): Int

    @Query(
        """SELECT mediaId, dateModified, trashedAt FROM photos
           WHERE scanStage = :stage AND isHidden = 0 AND trashedAt IS NULL
           ORDER BY mlAttempts, dateTaken DESC LIMIT :limit"""
    )
    abstract suspend fun nextAtStage(stage: Int, limit: Int): List<SyncInfo>

    @Query(
        """UPDATE photos SET scanStage = 1, dHash = :dHash, blurVar = :blurVar, brightness = :brightness,
           colorStd = :colorStd, hasCameraExif = :hasExif WHERE mediaId = :id"""
    )
    abstract suspend fun updateQuick(
        id: Long, dHash: Long?, blurVar: Float?, brightness: Float?, colorStd: Float?, hasExif: Boolean?,
    )

    @Query("SELECT COUNT(*) FROM photos WHERE scanStage >= :stage AND isHidden = 0 AND trashedAt IS NULL")
    abstract fun scannedCount(stage: Int): Flow<Int>

    /** Eksik sonuçta foto aşama 1'de kalır ve sona atılıp yeniden denenir; deneme hakkı bitince bırakılır. */
    @Query(
        """UPDATE photos SET charCount = :charCount, faceCount = :faceCount, foodScore = :foodScore,
           labels = :labels, hasBarcode = :hasBarcode, textSnippet = :textSnippet,
           mlAttempts = mlAttempts + 1,
           scanStage = CASE WHEN :complete OR mlAttempts + 1 >= :maxAttempts THEN 2 ELSE 1 END
           WHERE mediaId = :id"""
    )
    abstract suspend fun updateMl(
        id: Long,
        charCount: Int?,
        faceCount: Int?,
        foodScore: Float?,
        labels: String?,
        hasBarcode: Boolean?,
        textSnippet: String?,
        complete: Boolean,
        maxAttempts: Int,
    )

    // ---------- Benzerler ----------

    @Query(
        """SELECT mediaId, dateTaken, dateModified, relativePath, displayName, width, height, sizeBytes, dHash, blurVar, brightness, colorStd
           FROM photos
           WHERE isHidden = 0 AND trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0 AND dHash IS NOT NULL
           ORDER BY dateTaken DESC"""
    )
    abstract fun dupCandidates(): Flow<List<DupCandidate>>

    @Query("UPDATE photos SET isReviewed = 1, reviewedAt = :time WHERE mediaId IN (:ids)")
    abstract suspend fun markReviewedBatch(ids: List<Long>, time: Long)

    @Query("UPDATE photos SET inTrashQueue = 1, queuedAt = :time WHERE mediaId IN (:ids)")
    abstract suspend fun markQueuedBatch(ids: List<Long>, time: Long)

    // ---------- Çöp kuyruğu & istatistik ----------

    @Query("SELECT * FROM photos WHERE mediaId IN (:ids)")
    abstract suspend fun getByIds(ids: List<Long>): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE trashedAt IS NOT NULL ORDER BY trashedAt DESC")
    abstract fun trashedPhotos(): Flow<List<PhotoEntity>>

    @Query("DELETE FROM photos WHERE trashedAt IS NOT NULL AND trashedAt < :before")
    abstract suspend fun purgeExpiredTrash(before: Long)

    @Query("SELECT COUNT(*) FROM photos WHERE isReviewed = 1 AND isHidden = 0 AND trashedAt IS NULL")
    abstract fun keptCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM photos WHERE isHidden = 0 AND trashedAt IS NULL")
    abstract fun totalGalleryBytes(): Flow<Long>

    // ---------- İnceleme sıfırlama & Ay/Klasör ----------

    @Query("UPDATE photos SET isReviewed = 0, reviewedAt = NULL WHERE isReviewed = 1 AND trashedAt IS NULL AND reviewedAt >= :since")
    abstract suspend fun resetKeptSince(since: Long): Int

    @Query("UPDATE photos SET isReviewed = 0, reviewedAt = NULL WHERE isReviewed = 1 AND trashedAt IS NULL")
    abstract suspend fun resetAllKept(): Int

    @Query(
        """SELECT strftime('%Y-%m', dateTaken / 1000, 'unixepoch', 'localtime') AS yearMonth,
                  COUNT(*) AS total,
                  SUM(CASE WHEN isReviewed = 1 OR inTrashQueue = 1 THEN 1 ELSE 0 END) AS cleaned,
                  COALESCE(SUM(CASE WHEN isReviewed = 0 AND inTrashQueue = 0 THEN sizeBytes ELSE 0 END), 0) AS pendingBytes
           FROM photos
           WHERE isHidden = 0 AND trashedAt IS NULL AND dateTaken > 0
           GROUP BY yearMonth
           ORDER BY yearMonth DESC"""
    )
    abstract fun monthBuckets(): Flow<List<MonthBucket>>

    @Query(
        """SELECT relativePath,
                  COUNT(*) AS total,
                  SUM(CASE WHEN isReviewed = 1 OR inTrashQueue = 1 THEN 1 ELSE 0 END) AS cleaned,
                  COALESCE(SUM(CASE WHEN isReviewed = 0 AND inTrashQueue = 0 THEN sizeBytes ELSE 0 END), 0) AS pendingBytes
           FROM photos
           WHERE isHidden = 0 AND trashedAt IS NULL
           GROUP BY relativePath
           ORDER BY (COUNT(*) - SUM(CASE WHEN isReviewed = 1 OR inTrashQueue = 1 THEN 1 ELSE 0 END)) DESC"""
    )
    abstract fun folderBuckets(): Flow<List<FolderBucket>>

    @Query("SELECT * FROM photos WHERE isHidden = 0 AND inTrashQueue = 1 ORDER BY queuedAt DESC")
    abstract fun queue(): Flow<List<PhotoEntity>>

    @Query("SELECT mediaId FROM photos WHERE isHidden = 0 AND inTrashQueue = 1 ORDER BY queuedAt ASC LIMIT :limit")
    abstract suspend fun queueIds(limit: Int): List<Long>

    @Query("UPDATE photos SET inTrashQueue = 0, queuedAt = NULL, trashedAt = :time WHERE mediaId IN (:ids)")
    abstract suspend fun markTrashed(ids: List<Long>, time: Long)

    @Query("SELECT * FROM photos WHERE inTrashQueue = 1 AND mediaId IN (:ids)")
    abstract suspend fun getQueuedByIds(ids: List<Long>): List<PhotoEntity>

    /**
     * Kuyruktakileri çöpe taşınmış işaretler ve yalnızca bu çağrının işaretlediklerini döner.
     * Onay sonucu ile senkron aynı fotoyu görürse istatistiğe iki kez yazılmaz.
     */
    @Transaction
    open suspend fun moveQueuedToTrashed(ids: List<Long>, time: Long): List<PhotoEntity> =
        ids.chunked(500).flatMap { chunk ->
            getQueuedByIds(chunk).also { found ->
                if (found.isNotEmpty()) markTrashed(found.map { it.mediaId }, time)
            }
        }
}
