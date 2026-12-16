package com.alper.trashphotos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.data.PhotoSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val stats by vm.statsStore.state.collectAsStateWithLifecycle()
    val kept by vm.keptCount.collectAsStateWithLifecycle()
    val totalPhotos by vm.totalCount.collectAsStateWithLifecycle()
    val galleryBytes by vm.totalGalleryBytes.collectAsStateWithLifecycle()

    val reviewedTotal = stats.deletedCount + kept
    val deleteRate = if (reviewedTotal > 0) (stats.deletedCount * 100f / reviewedTotal).toInt() else 0

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("İstatistikler") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    title = "Açılan alan",
                    value = formatBytes(stats.deletedBytes),
                    highlighted = true,
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    title = "Silinen foto",
                    value = "%,d".format(stats.deletedCount),
                    highlighted = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    title = "Harcanan süre",
                    value = formatDuration(stats.totalActiveMs),
                    highlighted = false,
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    title = "Silme oranı",
                    value = "%$deleteRate",
                    highlighted = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Genel durum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    StatLine("Galeride kalan foto", "%,d (%s)".format(totalPhotos, formatBytes(galleryBytes)))
                    StatLine("Kalsın işaretlenen", "%,d".format(kept))
                    StatLine("Toplam incelenen", "%,d".format(reviewedTotal))
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Nereden silindi?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val entries = PhotoSource.entries
                        .map { src -> Triple(src, stats.sourceCounts[src] ?: 0, stats.sourceBytes[src] ?: 0L) }
                        .filter { it.second > 0 }
                        .sortedByDescending { it.second }

                    if (entries.isEmpty()) {
                        Text(
                            "Henüz çöpe taşınan fotoğraf yok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val maxCount = entries.maxOf { it.second }.coerceAtLeast(1)
                        entries.forEach { (src, count, bytes) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(src.label, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "%,d · %s".format(count, formatBytes(bytes)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCount },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = if (highlighted) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

