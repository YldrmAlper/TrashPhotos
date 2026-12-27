package com.alper.trashphotos.ui

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.data.PhotoFilter

/** Kendiliğinden duran taramanın nedeni; sürerken, bitince ya da kullanıcı durdurunca null. */
@Composable
private fun stopReason(vm: MainViewModel): String? {
    val scan by vm.scan.collectAsStateWithLifecycle()
    LaunchedEffect(scan.running) { if (!scan.running) vm.refreshLastStop() }
    return vm.lastStop?.first?.takeIf { !scan.running && !scan.finished && scan.started && it.isProblem }?.label
}

private fun timeLeft(seconds: Long): String = when {
    seconds < 60 -> "1 dakikadan az"
    seconds < 3600 -> "yaklaşık ${(seconds + 30) / 60} dk"
    else -> "yaklaşık ${seconds / 3600} sa ${seconds % 3600 / 60} dk"
}

/** Ana ekrandaki özet; dokununca tarama sayfası açılır. */
@Composable
fun ScanCard(vm: MainViewModel, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val scan by vm.scan.collectAsStateWithLifecycle()
    val stop = stopReason(vm)
    if (scan.total == 0) return
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClickLabel = "Tarama ayrıntıları", onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    scan.finished -> "Tarama tamamlandı"
                    scan.running && scan.quickPhase -> "Hızlı tarama %${scan.percent}"
                    scan.running -> "Taranıyor %${scan.percent}"
                    !scan.started -> "Taramayı başlat"
                    else -> "Tarama durdu %${scan.percent}"
                },
                fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f),
            )
            scan.secondsLeft?.let { Text(timeLeft(it), fontSize = 15.sp, color = grey, maxLines = 1) }
            Icon(Glyphs.Forward, null, tint = grey, modifier = Modifier.size(16.dp))
        }
        if (stop != null) Text(stop, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
        if (!scan.finished) TickProgress(scan.fraction, 36, Modifier.height(28.dp))
    }
}

@Composable
fun ScanScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenFilter: (PhotoFilter) -> Unit,
    onOpenCandidates: () -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scan by vm.scan.collectAsStateWithLifecycle()
    val findings by vm.scanFindings.collectAsStateWithLifecycle()
    val candidates by vm.candidateCount.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val stop = stopReason(vm)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Tarama", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                if (scan.finished) "%,d".format(scan.total) else "%${scan.percent}",
                fontSize = 96.sp, lineHeight = 100.sp, letterSpacing = (-4).sp, fontWeight = FontWeight.Light, maxLines = 1,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
            Text(
                when {
                    scan.finished -> "fotoğraf tarandı"
                    stop != null -> stop
                    !scan.running && !scan.started -> "%,d fotoğraf taranacak".format(scan.total)
                    !scan.running -> "Durduruldu"
                    scan.quickPhase -> "Hızlı tarama sürüyor"
                    else -> scan.secondsLeft?.let { timeLeft(it) + " kaldı" } ?: "Derin tarama sürüyor"
                },
                fontSize = 17.sp,
                color = if (stop != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            TickProgress(scan.fraction, 40, Modifier.padding(horizontal = 20.dp, vertical = 16.dp).height(52.dp))

            if (!scan.finished) {
                Stage("Hızlı tarama", if (scan.quickPhase) "%,d / %,d".format(scan.quick, scan.total) else "Bitti")
                HorizontalDivider(Modifier.padding(horizontal = 24.dp))
                Stage("Derin tarama", "%,d / %,d".format(scan.deep, scan.total))
            }

            Text(
                if (scan.finished) "Bulunanlar" else "Şu ana kadar bulunanlar",
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp),
            )
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainViewModel.SCAN_FILTERS.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { f ->
                            val count = findings[f] ?: 0
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = count > 0, role = Role.Button) { onOpenFilter(f) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    "%,d".format(count),
                                    fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Light, maxLines = 1,
                                    color = if (count > 0) MaterialTheme.colorScheme.onSurface else grey,
                                )
                                Text(f.label, fontSize = 14.sp, color = grey, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!scan.finished) BatteryRow()
            val wide = Modifier.fillMaxWidth()
            when {
                scan.running -> PillButton("Durdur", vm::stopScan, wide)
                !scan.finished -> PillButton(
                    if (scan.started) "Devam et" else "Taramayı başlat", vm::startScan, wide, enabled = scan.total > 0,
                )
                candidates > 0 -> PillButton("%,d silinme adayına bak".format(candidates), onOpenCandidates, wide)
                pending > 0 -> PillButton("%,d fotoğrafa bak".format(pending), onOpenAll, wide)
            }
        }
    }
}

@Composable
private fun Stage(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Pil kısıtlaması arka plandaki taramayı yarıda kesebilir; kısıtlama yoksa görünmez. */
@Composable
private fun BatteryRow() {
    val context = LocalContext.current
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var unrestricted by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
    }
    if (unrestricted) return
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button) {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                    )
                }
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Pil kısıtlamasını kaldır", fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(Glyphs.Forward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}
