package com.alper.trashphotos.scan

import android.content.ContentResolver
import com.alper.trashphotos.data.DupCandidate
import com.alper.trashphotos.gallery.GallerySync
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Dosya içeriğinin SHA-256 özeti; dosya değişmedikçe bir kez hesaplanır. */
class ContentHash(private val resolver: ContentResolver) {

    private val cache = ConcurrentHashMap<Pair<Long, Long>, String>()

    fun of(p: DupCandidate): String? {
        val key = p.mediaId to p.dateModified
        cache[key]?.let { return it }
        val hash = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            resolver.openInputStream(GallerySync.uriOf(p.mediaId))?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        }.getOrNull() ?: return null
        cache[key] = hash
        return hash
    }
}
