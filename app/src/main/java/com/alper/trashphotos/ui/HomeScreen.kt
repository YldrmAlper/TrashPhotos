package com.alper.trashphotos.ui

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.BuildConfig
import com.alper.trashphotos.crash.CrashReporter
import com.alper.trashphotos.data.PhotoFilter
import com.alper.trashphotos.gallery.MediaAccess

@Composable
fun HomeScreen(
    vm: MainViewModel,
    access: MediaAccess,
    onStartSwipe: (PhotoFilter) -> Unit,
    onStartCandidates: () -> Unit,
    onOpenBuckets: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onFixAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val queued by vm.queueCount.collectAsStateWithLifecycle()
    val queuedBytes by vm.queueBytes.collectAsStateWithLifecycle()
    val dupGroups by vm.dupGroups.collectAsStateWithLifecycle()
    val stats by vm.statsStore.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TrashPhotos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (vm.syncing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            IconButton(onClick = onOpenStats) { Icon(Icons.Filled.Info, "İstatistikler") }
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Ayarlar") }
        }

        vm.crash?.let { crash ->
            val context = LocalContext.current
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Uygulama beklenmedik şekilde kapandı", fontWeight = FontWeight.SemiBold)
                    Text(crash.title)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { CrashReporter.share(context, crash) }) { Text("Hata kaydını gönder") }
                        TextButton(onClick = vm::dismissCrash) { Text("Kapat") }
                    }
                }
            }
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
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("Galerideki fotoğraf", if (!vm.initialSyncDone && total == 0) "…" else "%,d".format(total))
                StatRow("İncelenmemiş", "%,d".format(pending))
                StatRow("Çöp kuyruğunda", "%,d (%s)".format(queued, formatBytes(queuedBytes)))
                if (stats.deletedCount > 0) {
                    StatRow(
                        "Şimdiye kadar açılan",
                        "%,d foto (%s)".format(stats.deletedCount, formatBytes(stats.deletedBytes)),
                    )
                }
            }
        }

        ScanCard(vm)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Hızlı kategoriler", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    listOf(
                        PhotoFilter.TEXT,
                        PhotoFilter.DOCUMENT,
                        PhotoFilter.FACE,
                        PhotoFilter.NO_FACE,
                        PhotoFilter.FOOD,
                        PhotoFilter.WHATSAPP,
                        PhotoFilter.BAD_SHOT,
                        PhotoFilter.LOW_RES,
                        PhotoFilter.QR,
                        PhotoFilter.BIG,
                    ),
                ) { filter ->
                    AssistChip(
                        onClick = { onStartSwipe(filter) },
                        label = { Text(filter.label) },
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f, fill = false))

        Button(
            onClick = onStartCandidates,
            enabled = pending > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Icon(Icons.Filled.PlayArrow, null)
            Spacer(Modifier.size(8.dp))
            Text("Kaydırmaya başla")
        }

        OutlinedButton(
            onClick = onOpenBuckets,
            enabled = total > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text("Ay & Klasörlere göre temizle")
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenDuplicates,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text("Benzerler (${dupGroups.size})")
            }
            OutlinedButton(
                onClick = onOpenTrash,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Çöp ($queued)")
            }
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
private fun ScanCard(vm: MainViewModel) {
    val context = LocalContext.current
    val running by vm.scanRunning.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val quick by vm.quickScanned.collectAsStateWithLifecycle()
    val ml by vm.mlScanned.collectAsStateWithLifecycle()

    LaunchedEffect(running) { if (!running) vm.refreshLastStop() }

    val power = remember { context.getSystemService(PowerManager::class.java) }
    var batteryOk by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        batteryOk = power.isIgnoringBatteryOptimizations(context.packageName)
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Akıllı tarama", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ProgressRow("Hızlı (bulanık, benzer)", quick, total)
            ProgressRow("Derin (yazı, yüz, yemek, QR)", ml, total)
            if (!running) {
                vm.lastStop?.let { (reason, _) ->
                    Text(reason.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (running) {
                OutlinedButton(onClick = vm::stopScan, modifier = Modifier.fillMaxWidth()) { Text("Taramayı durdur") }
            } else {
                Button(
                    onClick = vm::startScan,
                    enabled = quick < total || ml < total,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (quick == 0) "Taramayı başlat" else "Taramaya devam et") }
            }
            if (!batteryOk) {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                        )
                    }
                }) { Text("⚠️ MIUI taramayı öldürmesin: pil kısıtlamasını kaldır") }
            }
        }
    }
}

@Composable
private fun ProgressRow(label: String, done: Int, total: Int) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.weight(1f))
            Text("%,d / %,d".format(done, total), style = MaterialTheme.typography.bodySmall)
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
