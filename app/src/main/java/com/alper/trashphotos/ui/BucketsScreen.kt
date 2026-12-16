package com.alper.trashphotos.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.ui.theme.KeepGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BucketsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenSwipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val months by vm.monthBuckets.collectAsStateWithLifecycle()
    val folders by vm.folderBuckets.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Ay & Klasörler") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
        )

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Aylar (${months.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Klasörler (${folders.size})") })
        }

        if (tab == 0) {
            if (months.isEmpty()) {
                EmptyDeck("Gösterilecek ay yok", Modifier.fillMaxSize())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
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
                    contentPadding = PaddingValues(14.dp),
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !done, onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (!subtitle.isNullOrBlank() && subtitle != title) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(
                    if (done) "Tamamlandı 🎉" else "%$pct bitti",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (done) KeepGreen else MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                if (done) "%,d / %,d fotoğraf temizlendi".format(cleaned, total)
                else "Kalan: %,d / %,d foto · %s".format(pending, total, formatBytes(pendingBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LinearProgressIndicator(
                progress = { if (total == 0) 1f else cleaned.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )
        }
    }
}
