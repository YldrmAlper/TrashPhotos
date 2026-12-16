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

    @Query("SELECT mediaId, dateModified, trashedAt FROM photos")
    abstract suspend fun getSyncInfo(): List<SyncInfo>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(items: List<PhotoEntity>)

    @Query(
        """UPDATE photos SET dateModified = :dateModified, sizeBytes = :size, width = :w, height = :h,
           relativePath = :path, displayName = :name,
           scanStage = 0, dHash = NULL, blurVar = NULL, brightness = NULL, colorStd = NULL,
           hasCameraExif = NULL, charCount = NULL, faceCount = NULL, foodScore = NULL,
           labels = NULL, hasBarcode = NULL
           WHERE mediaId = :id"""
    )
    abstract suspend fun resetModified(
        id: Long, dateModified: Long, size: Long, w: Int, h: Int, path: String, name: String,
    )

    @Query("DELETE FROM photos WHERE mediaId IN (:ids)")
    abstract suspend fun deleteIds(ids: List<Long>)

    /** Uygulama dışından çöpten geri alınanlar: tekrar karşına çıkmasın diye reviewed. */
    @Query("UPDATE photos SET trashedAt = NULL, isReviewed = 1 WHERE mediaId IN (:ids)")
    abstract suspend fun markRestored(ids: List<Long>)

    @Transaction
    open suspend fun applySync(
        inserts: List<PhotoEntity>,
        modified: List<PhotoEntity>,
        deletes: List<Long>,
        restored: List<Long>,
    ) {
        inserts.chunked(500).forEach { insertAll(it) }
        modified.forEach {
            resetModified(it.mediaId, it.dateModified, it.sizeBytes, it.width, it.height, it.relativePath, it.displayName)
        }
        deletes.chunked(500).forEach { deleteIds(it) }
        restored.chunked(500).forEach { markRestored(it) }
    }

    // ---------- Sayılar ----------

    @Query("SELECT COUNT(*) FROM photos WHERE trashedAt IS NULL")
    abstract fun totalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photos WHERE trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0")
    abstract fun pendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photos WHERE inTrashQueue = 1")
    abstract fun queueCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM photos WHERE inTrashQueue = 1")
    abstract fun queueBytes(): Flow<Long>

    // ---------- Deste ----------

    @Query(
        """SELECT * FROM photos
           WHERE trashedAt IS NULL AND isReviewed = 0 AND inTrashQueue = 0
           ORDER BY dateTaken DESC LIMIT :limit"""
    )
    abstract fun deck(limit: Int): Flow<List<PhotoEntity>>

    @Query("UPDATE photos SET isReviewed = :value WHERE mediaId = :id")
    abstract suspend fun setReviewed(id: Long, value: Boolean)

    @Query("UPDATE photos SET inTrashQueue = :value, queuedAt = :time WHERE mediaId = :id")
    abstract suspend fun setQueued(id: Long, value: Boolean, time: Long?)

    // ---------- Filtreli deste (dinamik SQL) ----------

    @RawQuery(observedEntities = [PhotoEntity::class])
    abstract fun deckRaw(query: SupportSQLiteQuery): Flow<List<PhotoEntity>>

    @RawQuery(observedEntities = [PhotoEntity::class])
    abstract fun countRaw(query: SupportSQLiteQuery): Flow<Int>

    // ---------- Tarama ----------

    @Query("SELECT COUNT(*) FROM photos WHERE scanStage = :stage AND trashedAt IS NULL")
    abstract suspend fun countAtStage(stage: Int): Int

    @Query(
        """SELECT mediaId, dateModified, trashedAt FROM photos
           WHERE scanStage = :stage AND trashedAt IS NULL
           ORDER BY dateTaken DESC LIMIT :limit"""
    )
    abstract suspend fun nextAtStage(stage: Int, limit: Int): List<SyncInfo>

    @Query(
        """UPDATE photos SET scanStage = 1, dHash = :dHash, blurVar = :blurVar, brightness = :brightness,
           colorStd = :colorStd, hasCameraExif = :hasExif WHERE mediaId = :id"""
    )
    abstract suspend fun updateQuick(
        id: Long, dHash: Long?, blurVar: Float?, brightness: Float?, colorStd: Float?, hasExif: Boolean?,
    )

    @Query("SELECT COUNT(*) FROM photos WHERE scanStage >= :stage AND trashedAt IS NULL")
    abstract fun scannedCount(stage: Int): Flow<Int>

    // ---------- Çöp kuyruğu ----------

    @Query("SELECT * FROM photos WHERE inTrashQueue = 1 ORDER BY queuedAt DESC")
    abstract fun queue(): Flow<List<PhotoEntity>>

    @Query("SELECT mediaId FROM photos WHERE inTrashQueue = 1 ORDER BY queuedAt ASC LIMIT :limit")
    abstract suspend fun queueIds(limit: Int): List<Long>

    @Query("UPDATE photos SET inTrashQueue = 0, queuedAt = NULL, trashedAt = :time WHERE mediaId IN (:ids)")
    abstract suspend fun markTrashed(ids: List<Long>, time: Long)
}
