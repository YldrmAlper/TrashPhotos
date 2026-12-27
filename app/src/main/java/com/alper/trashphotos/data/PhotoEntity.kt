package com.alper.trashphotos.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Galerideki her fotoğraf için bir satır.
 * Tarama sonuçları boolean değil HAM değer olarak tutulur; eşikler sorguda uygulanır.
 */
@Entity(
    tableName = "photos",
    indices = [
        Index("dateTaken"),
        Index("scanStage"),
        Index("isReviewed"),
        Index("inTrashQueue"),
    ],
)
data class PhotoEntity(
    @PrimaryKey val mediaId: Long,
    val dateTaken: Long,          // ms
    val dateModified: Long,       // sn (MediaStore)
    val relativePath: String,
    val displayName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,

    // 0 = taranmadı, 1 = hızlı aşama bitti, 2 = ML aşaması bitti
    val scanStage: Int = 0,

    // Aşama 1 (thumbnail)
    val dHash: Long? = null,
    val blurVar: Float? = null,
    val brightness: Float? = null,
    val colorStd: Float? = null,
    val hasCameraExif: Boolean? = null,

    // Aşama 2 (ML)
    val charCount: Int? = null,
    val faceCount: Int? = null,
    val foodScore: Float? = null,
    val labels: String? = null,
    val hasBarcode: Boolean? = null,
    val textSnippet: String? = null,
    @ColumnInfo(defaultValue = "0") val mlAttempts: Int = 0,

    // Kullanıcı durumu
    val isReviewed: Boolean = false,
    val reviewedAt: Long? = null,
    val inTrashQueue: Boolean = false,
    val queuedAt: Long? = null,
    val trashedAt: Long? = null,

    /** Kısmi galeri izninde görünmeyen foto: satır korunur ama listelerde ve taramada yer almaz. */
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
)

/** Destedeki foto ve (yalnız aday destesinde) neden aday olduğu. */
data class DeckPhoto(
    @Embedded val photo: PhotoEntity,
    val junkMask: Int,
)

/** Izgaradaki kare; binlerce foto için tüm satırı taşımamak üzere yalnız gerekenler. */
data class GridPhoto(
    val mediaId: Long,
    val dateModified: Long,
    val sizeBytes: Long,
)

data class SyncInfo(
    val mediaId: Long,
    val dateModified: Long,
    val trashedAt: Long?,
)

/** Senkronun karar vermek için ihtiyaç duyduğu satır durumu. */
data class SyncState(
    val mediaId: Long,
    val dateModified: Long,
    val inTrashQueue: Boolean,
    val trashedAt: Long?,
    val isHidden: Boolean,
)

data class DupCandidate(
    val mediaId: Long,
    val dateTaken: Long,
    val dateModified: Long,
    val relativePath: String,
    val displayName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dHash: Long,
    val blurVar: Float?,
    val brightness: Float?,
    val colorStd: Float?,
)

data class MonthBucket(
    val yearMonth: String,
    val total: Int,
    val cleaned: Int,
    val pendingBytes: Long,
) {
    val pending: Int get() = (total - cleaned).coerceAtLeast(0)
}

data class FolderBucket(
    val relativePath: String,
    val total: Int,
    val cleaned: Int,
    val pendingBytes: Long,
) {
    val pending: Int get() = (total - cleaned).coerceAtLeast(0)
}

