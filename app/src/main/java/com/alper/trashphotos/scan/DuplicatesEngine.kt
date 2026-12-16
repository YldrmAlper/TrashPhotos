package com.alper.trashphotos.scan

import com.alper.trashphotos.data.DupCandidate
import kotlin.math.sqrt

enum class DupKind(val label: String) {
    EXACT("Birebir kopya"),
    SIMILAR("Benzer çekim"),
}

data class DupGroup(
    val id: Long,
    val kind: DupKind,
    val photos: List<DupCandidate>,
    val defaultKeeperId: Long,
) {
    val potentialSavingsBytes: Long
        get() = photos.filter { it.mediaId != defaultKeeperId }.sumOf { it.sizeBytes }
}

object DuplicatesEngine {

    private const val ONE_HOUR_MS = 3_600_000L
    private const val MAX_BUCKET_LOOKBACK = 48

    /**
     * `candidates` dateTaken DESC sıralı gelir.
     * 1) Birebir kopyalar (hamming <= 1, tarih farkı gözetmeden - çoklu 16-bit dilim indekslemesi)
     * 2) Yakın zamanlı benzer çekimler (<= 1 saat fark, hamming <= maxHamming)
     */
    fun group(candidates: List<DupCandidate>, maxHamming: Int): List<DupGroup> {
        val n = candidates.size
        if (n < 2) return emptyList()

        val parent = IntArray(n) { it }
        val rank = IntArray(n)

        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }

        fun union(a: Int, b: Int) {
            var ra = find(a)
            var rb = find(b)
            if (ra == rb) return
            if (rank[ra] < rank[rb]) {
                val t = ra; ra = rb; rb = t
            }
            parent[rb] = ra
            if (rank[ra] == rank[rb]) rank[ra]++
        }

        // 1) Birebir kopyalar (hamming <= 1): güvercin yuvası ilkesiyle 4 adet 16-bit dilimden en az 3'ü eşleşir.
        val buckets = Array(4) { HashMap<Int, MutableList<Int>>() }
        for (i in 0 until n) {
            val h = candidates[i].dHash
            // Tamamen düz siyah/beyaz kareleri tarih bağımsız birleştirmemek için 0 ve -1 hariç tutulur.
            if (h == 0L || h == -1L) continue
            for (slice in 0 until 4) {
                val key = ((h ushr (slice * 16)) and 0xFFFFL).toInt()
                val list = buckets[slice].getOrPut(key) { ArrayList(4) }
                val start = (list.size - MAX_BUCKET_LOOKBACK).coerceAtLeast(0)
                for (k in start until list.size) {
                    val j = list[k]
                    if (ImageMetrics.hamming(h, candidates[j].dHash) <= 1) {
                        union(i, j)
                    }
                }
                list.add(i)
            }
        }

        // 2) Yakın zamanlı benzer çekimler (<= 1 saat ve hamming <= maxHamming)
        for (i in 0 until n) {
            val ti = candidates[i].dateTaken
            val hi = candidates[i].dHash
            for (j in i + 1 until n) {
                if (ti - candidates[j].dateTaken > ONE_HOUR_MS) break
                if (ImageMetrics.hamming(hi, candidates[j].dHash) <= maxHamming) {
                    union(i, j)
                }
            }
        }

        val components = HashMap<Int, MutableList<DupCandidate>>()
        for (i in 0 until n) {
            val root = find(i)
            components.getOrPut(root) { ArrayList(2) }.add(candidates[i])
        }

        val groups = ArrayList<DupGroup>()
        for (items in components.values) {
            if (items.size < 2) continue
            val sorted = items.sortedByDescending { it.dateTaken }
            val isExact = isExactGroup(sorted)
            val kind = if (isExact) DupKind.EXACT else DupKind.SIMILAR
            val keeperId = pickKeeper(sorted, kind)
            groups += DupGroup(
                id = sorted.first().mediaId,
                kind = kind,
                photos = sorted,
                defaultKeeperId = keeperId,
            )
        }

        return groups.sortedByDescending { it.photos.first().dateTaken }
    }

    private fun isExactGroup(photos: List<DupCandidate>): Boolean {
        val sample = photos.take(12)
        for (i in sample.indices) {
            for (j in i + 1 until sample.size) {
                if (ImageMetrics.hamming(sample[i].dHash, sample[j].dHash) > 1) return false
            }
        }
        return true
    }

    private fun pickKeeper(photos: List<DupCandidate>, kind: DupKind): Long {
        if (kind == DupKind.EXACT) {
            return photos.maxWith(
                compareBy<DupCandidate> { it.width.toLong() * it.height }
                    .thenBy { !it.relativePath.contains("WhatsApp", ignoreCase = true) }
                    .thenBy { it.sizeBytes },
            ).mediaId
        }
        return photos.maxBy { p ->
            val blur = (p.blurVar ?: 1f).coerceAtLeast(1f).toDouble()
            val pixels = (p.width.toLong() * p.height).coerceAtLeast(1L).toDouble()
            blur * sqrt(pixels)
        }.mediaId
    }
}

