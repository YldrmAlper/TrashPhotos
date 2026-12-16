package com.alper.trashphotos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.BuildConfig
import com.alper.trashphotos.gallery.MediaAccess

@Composable
fun HomeScreen(
    vm: MainViewModel,
    access: MediaAccess,
    onStartSwipe: () -> Unit,
    onOpenTrash: () -> Unit,
    onFixAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val queued by vm.queueCount.collectAsStateWithLifecycle()
    val queuedBytes by vm.queueBytes.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TrashPhotos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (vm.syncing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }

        if (access == MediaAccess.PARTIAL) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Sadece seçili fotoğraflara erişim var", fontWeight = FontWeight.SemiBold)
                    Text("Tüm galeriyi tarayabilmem için \"Tümüne izin ver\" seçmelisin.")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onFixAccess) { Text("İzni düzelt") }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatRow("Galerideki fotoğraf", if (!vm.initialSyncDone && total == 0) "…" else "%,d".format(total))
                StatRow("İncelenmemiş", "%,d".format(pending))
                StatRow("Çöp kuyruğunda", "%,d  (%s)".format(queued, formatBytes(queuedBytes)))
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Akıllı tarama", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Yazılı, yüzsüz, yemek, bulanık ve benzer foto filtreleri bir sonraki sürümde geliyor.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onStartSwipe,
            enabled = pending > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Icon(Icons.Filled.PlayArrow, null)
            Spacer(Modifier.size(8.dp))
            Text("Kaydırmaya başla")
        }
        OutlinedButton(
            onClick = onOpenTrash,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Icon(Icons.Filled.Delete, null)
            Spacer(Modifier.size(8.dp))
            Text("Çöp kuyruğu ($queued)")
        }
        Text(
            "v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
