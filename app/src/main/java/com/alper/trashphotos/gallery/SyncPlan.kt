package com.alper.trashphotos.gallery

import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.data.SyncState

data class SyncPlan(
    val inserts: List<PhotoEntity>,
    val modified: List<PhotoEntity>,
    val restored: List<Long>,
    val trashed: List<Long>,
    val deletes: List<Long>,
    val hide: List<Long>,
    val show: List<Long>,
) {
    val hasRowChanges: Boolean
        get() = listOf(inserts, modified, restored, deletes, hide, show).any { it.isNotEmpty() }
}

/**
 * MediaStore'da görünenlerle kayıtlı satırları karşılaştırır.
 *
 * Kısmi izinde görünmeyen foto silinmiş sayılmaz, sadece gizlenir. Kuyruktayken kaybolan foto sistem
 * çöpündeyse çöpe taşınmış sayılır: onay sonucu, süreç öldüğü için bize ulaşmamış olabilir.
 */
fun planSync(
    found: Map<Long, PhotoEntity>,
    existing: List<SyncState>,
    fullAccess: Boolean,
    trashedIds: () -> Set<Long>,
): SyncPlan {
    val known = existing.associateBy { it.mediaId }
    val inserts = ArrayList<PhotoEntity>()
    val modified = ArrayList<PhotoEntity>()
    val restored = ArrayList<Long>()
    val show = ArrayList<Long>()
    for ((id, e) in found) {
        val old = known[id]
        if (old == null) {
            inserts += e
            continue
        }
        if (old.isHidden) show += id
        if (old.trashedAt != null) {
            restored += id
        } else if (old.dateModified != e.dateModified) {
            modified += e
        }
    }

    // Bizim çöpe attıklarımız hariç; onları "son taşınanlar" için tutuyoruz.
    val missing = existing.filter { it.mediaId !in found && it.trashedAt == null }
    val inTrash = if (missing.any { it.inTrashQueue }) trashedIds() else emptySet()
    val (trashed, gone) = missing.partition { it.inTrashQueue && it.mediaId in inTrash }

    return SyncPlan(
        inserts = inserts,
        modified = modified,
        restored = restored,
        trashed = trashed.map { it.mediaId },
        deletes = if (fullAccess) gone.map { it.mediaId } else emptyList(),
        hide = if (fullAccess) emptyList() else gone.filter { !it.isHidden }.map { it.mediaId },
        show = show,
    )
}
