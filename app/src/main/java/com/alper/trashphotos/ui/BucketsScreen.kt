package com.alper.trashphotos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BucketsScreen(
    vm: MainViewModel,
    onOpenSwipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val months by vm.monthBuckets.collectAsStateWithLifecycle()
    val folders by vm.folderBuckets.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Ay ve klasörler", null)

        SegmentedTabs(
            listOf("Aylar", "Klasörler"), tab, { tab = it },
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (tab == 0) {
            if (months.isEmpty()) {
                EmptyDeck("Gösterilecek ay yok", Modifier.fillMaxSize())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(months, key = { it.yearMonth }) { m ->
                        BucketCard(
                            title = formatYearMonth(m.yearMonth),
                            subtitle = null,
                            total = m.total,
                            cleaned = m.cleaned,
                            pending = m.pending,
                            pendingBytes = m.pendingBytes,
                            onClick = {
                                if (m.pending > 0) {
                                    vm.openMonth(m.yearMonth)
                                    onOpenSwipe()
                                }
                            },
                        )
                    }
                }
            }
        } else {
            if (folders.isEmpty()) {
                EmptyDeck("Gösterilecek klasör yok", Modifier.fillMaxSize())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(folders, key = { it.relativePath }) { f ->
                        val title = folderName(f.relativePath).ifEmpty { "Kök dizin" }
                        BucketCard(
                            title = title,
                            subtitle = f.relativePath.trimEnd('/'),
                            total = f.total,
                            cleaned = f.cleaned,
                            pending = f.pending,
                            pendingBytes = f.pendingBytes,
                            onClick = {
                                if (f.pending > 0) {
                                    vm.openFolder(f.relativePath)
                                    onOpenSwipe()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BucketCard(
    title: String,
    subtitle: String?,
    total: Int,
    cleaned: Int,
    pending: Int,
    pendingBytes: Long,
    onClick: () -> Unit,
) {
    val pct = if (total > 0) (cleaned * 100f / total).toInt().coerceIn(0, 100) else 100
    val done = pending == 0
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = !done, role = Role.Button, onClick = onClick)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = if (done) grey else MaterialTheme.colorScheme.onSurface)
                if (!subtitle.isNullOrBlank() && subtitle != title) Text(subtitle, fontSize = 13.sp, color = grey, maxLines = 1)
            }
            Text(if (done) "Bitti" else "%$pct", fontSize = 15.sp, color = grey, modifier = Modifier.padding(start = 12.dp))
        }
        Text(
            if (done) "%,d / %,d fotoğraf temizlendi".format(cleaned, total)
            else "%,d / %,d foto kaldı · %s".format(pending, total, formatBytes(pendingBytes)),
            fontSize = 13.sp,
            color = grey,
        )
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
            val part = if (total == 0) 1f else cleaned.toFloat() / total
            Box(Modifier.fillMaxWidth(part).height(2.dp).background(MaterialTheme.colorScheme.primary))
        }
    }
}
