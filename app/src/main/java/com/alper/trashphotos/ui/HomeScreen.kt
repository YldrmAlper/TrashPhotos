package com.alper.trashphotos.ui

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alper.trashphotos.crash.CrashReporter
import com.alper.trashphotos.data.GridPhoto
import com.alper.trashphotos.data.PhotoFilter
import com.alper.trashphotos.gallery.GallerySync
import com.alper.trashphotos.gallery.MediaAccess

/** Kart dışındaki sabit bölümlerin yaklaşık yüksekliği; kart kalan yeri doldurur. */
private val FIXED_HEIGHT = 330.dp
private val MIN_HERO_HEIGHT = 280.dp

@Composable
fun HomeScreen(
    vm: MainViewModel,
    access: MediaAccess,
    onStartSwipe: (PhotoFilter) -> Unit,
    onStartCandidates: () -> Unit,
    onStartAll: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onFixAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pending by vm.pendingCount.collectAsStateWithLifecycle()
    val candidates by vm.candidateCount.collectAsStateWithLifecycle()
    val hero by vm.heroPhoto.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val heroHeight = (maxHeight - FIXED_HEIGHT).coerceAtLeast(MIN_HERO_HEIGHT)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("TrashPhotos", fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (vm.syncing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                CircleButton(Glyphs.Stats, "İstatistikler", onOpenStats)
                CircleButton(Glyphs.Settings, "Ayarlar", onOpenSettings)
            }

            vm.crash?.let { crash ->
                Notice("Uygulama beklenmedik şekilde kapandı", crash.title) {
                    TextButton(onClick = { CrashReporter.share(context, crash) }) { Text("Hata kaydını gönder") }
                    TextButton(onClick = vm::dismissCrash) { Text("Kapat") }
                }
            }
            if (access == MediaAccess.PARTIAL) {
                Notice("Sadece seçili fotoğraflara erişim var", null) {
                    TextButton(onClick = onFixAccess) { Text("İzni düzelt") }
                }
            }

            Hero(
                photo = hero,
                count = if (candidates > 0) candidates else pending,
                label = when {
                    candidates > 0 -> "silinme adayı"
                    pending > 0 || !vm.initialSyncDone -> "incelenmemiş fotoğraf"
                    else -> "fotoğraf kaldı"
                },
                enabled = pending > 0,
                onClick = if (candidates > 0) onStartCandidates else onStartAll,
                modifier = Modifier.height(heroHeight),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 22.dp).height(118.dp),
            ) {
                items(categories, key = { it.filter }) { c ->
                    CategoryCircle(c) { onStartSwipe(c.filter) }
                }
            }

            ScanRow(vm)
        }
    }
}

@Composable
private fun Notice(title: String, detail: String?, actions: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
    ) {
        Text(title, fontWeight = FontWeight.Medium)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
        Row { actions() }
    }
}

@Composable
private fun Hero(
    photo: GridPhoto?,
    count: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(
        modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFF2C2C30))
            .clickable(enabled = enabled, onClickLabel = "Kaydırmaya başla", role = Role.Button, onClick = onClick),
    ) {
        if (photo != null) {
            AsyncImage(
                model = remember(photo.mediaId, photo.dateModified) {
                    ImageRequest.Builder(context)
                        .data(GallerySync.uriOf(photo.mediaId))
                        .size(1080)
                        .crossfade(true)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.65f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD90C0C0D)))),
        )
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 24.dp, end = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                val text = "%,d".format(count)
                Text(
                    text,
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = if (text.length > 5) 60.sp else 80.sp,
                    lineHeight = 80.sp,
                    letterSpacing = (-3).sp,
                    maxLines = 1,
                )
                Text(label, color = Color.White, fontSize = 18.sp)
            }
            if (enabled) {
                Box(Modifier.size(64.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Glyphs.Forward, null, tint = Color(0xFF0C0C0D), modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryCircle(c: MainViewModel.Category, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = remember(c.cover.mediaId, c.cover.dateModified) { thumbRequest(context, c.cover.mediaId, c.cover.dateModified) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Text(
            c.filter.label,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (!c.filter.isOrdering) {
            Text("%,d".format(c.count), fontSize = 13.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScanRow(vm: MainViewModel) {
    val context = LocalContext.current
    val running by vm.scanRunning.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val quick by vm.quickScanned.collectAsStateWithLifecycle()
    val ml by vm.mlScanned.collectAsStateWithLifecycle()
    val quickPhase = quick < total
    val done = if (quickPhase) quick else ml
    val finished = total > 0 && !quickPhase && ml >= total

    LaunchedEffect(running) { if (!running) vm.refreshLastStop() }

    val power = remember { context.getSystemService(PowerManager::class.java) }
    var batteryOk by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        batteryOk = power.isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (finished) "Tarama tamamlandı"
                    else (if (quickPhase) "Hızlı tarama %,d / %,d" else "Derin tarama %,d / %,d").format(done, total),
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val stop = vm.lastStop?.first
                if (!running && !finished && stop != null && stop.isProblem) {
                    Text(stop.label, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            if (running) {
                TextButton(onClick = vm::stopScan) { Text("Durdur") }
            } else if (!finished && total > 0) {
                TextButton(onClick = vm::startScan) { Text(if (quick == 0) "Taramayı başlat" else "Devam et") }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant)) {
            val part = if (total == 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth(part).height(2.dp).background(MaterialTheme.colorScheme.primary))
        }
        if (!batteryOk && !finished) {
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
                    )
                }
            }) { Text("Tarama yarıda kalmasın: pil kısıtlamasını kaldır") }
        }
    }
}
