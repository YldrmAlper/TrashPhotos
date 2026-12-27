package com.alper.trashphotos.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.ui.theme.TrashRed
import kotlinx.coroutines.launch

@Composable
fun TrashScreen(vm: MainViewModel, onBack: (() -> Unit)?, modifier: Modifier = Modifier) {
    val queue by vm.queue.collectAsStateWithLifecycle()
    val bytes by vm.queueBytes.collectAsStateWithLifecycle()
    val trashed by vm.trashedPhotos.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    var selectedRestore by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var viewing by remember { mutableStateOf<PhotoEntity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        vm.onTrashResult(res.resultCode == Activity.RESULT_OK)
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val ok = res.resultCode == Activity.RESULT_OK
        vm.onRestoreResult(ok)
        if (ok) selectedRestore = emptySet()
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Çöp", onBack)
        if (tab == 0 && queue.isNotEmpty()) {
            Text(
                formatBytes(bytes),
                fontSize = 60.sp, lineHeight = 64.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.Light, maxLines = 1,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        SegmentedTabs(
            listOf("Kuyruk · %,d".format(queue.size), "Çöptekiler · %,d".format(trashed.size)), tab, { tab = it },
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (tab == 0) {
            if (queue.isEmpty()) {
                EmptyDeck("Kuyruk boş", Modifier.weight(1f).fillMaxWidth())
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(queue, key = { it.mediaId }) { p ->
                        QueueTile(p, onOpen = { viewing = p }, onRemove = { vm.removeFromQueue(p.mediaId) })
                    }
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }

            PillButton(
                text = when {
                    queue.size > MainViewModel.TRASH_BATCH -> "İlk %,d fotoğrafı çöpe taşı".format(MainViewModel.TRASH_BATCH)
                    queue.isEmpty() -> "Çöpe taşı"
                    else -> "%,d fotoğrafı çöpe taşı".format(queue.size)
                },
                onClick = {
                    scope.launch {
                        try {
                            val pi = vm.createTrashRequest() ?: return@launch
                            trashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                            error = null
                        } catch (e: Exception) {
                            error = "Çöpe taşıma başlatılamadı: ${e.message}"
                        }
                    }
                },
                enabled = queue.isNotEmpty(),
                container = TrashRed,
                content = Color.White,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        } else {
            if (trashed.isEmpty()) {
                EmptyDeck("Son 30 günde çöpe taşınan foto yok", Modifier.weight(1f).fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            selectedRestore = if (selectedRestore.size == trashed.size) emptySet()
                            else trashed.map { it.mediaId }.toSet()
                        },
                    ) {
                        Text(if (selectedRestore.size == trashed.size) "Seçimi kaldır" else "Tümünü seç")
                    }
                }

                val ids = remember(trashed) { trashed.map { it.mediaId } }
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).dragSelect(gridState, ids, selectedRestore) { selectedRestore = it },
                ) {
                    items(trashed, key = { it.mediaId }) { p ->
                        val isSelected = p.mediaId in selectedRestore
                        SelectableTile(
                            p.mediaId, p.dateModified, isSelected,
                            selecting = selectedRestore.isNotEmpty(),
                            onOpen = { viewing = p },
                        ) {
                            selectedRestore = if (isSelected) selectedRestore - p.mediaId else selectedRestore + p.mediaId
                        }
                    }
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }

            PillButton(
                text = if (selectedRestore.isEmpty()) "Geri yükle" else "%,d fotoğrafı geri yükle".format(selectedRestore.size),
                onClick = {
                    scope.launch {
                        try {
                            val pi = vm.createRestoreRequest(selectedRestore.toList())
                            if (pi == null) {
                                selectedRestore = emptySet()
                                error = "Seçilen fotoğraflar sistem tarafından kalıcı silinmiş."
                            } else {
                                restoreLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                                error = null
                            }
                        } catch (e: Exception) {
                            error = "Geri yükleme başlatılamadı: ${e.message}"
                        }
                    }
                },
                enabled = selectedRestore.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }

    viewing?.let { PhotoViewer(it.mediaId) { viewing = null } }
}

@Composable
private fun QueueTile(photo: PhotoEntity, onOpen: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = remember(photo.mediaId) {
                thumbRequest(context, photo.mediaId, photo.dateModified)
            },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.align(Alignment.TopEnd).size(44.dp).clickable(role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(26.dp).background(Color(0x990C0C0D), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Glyphs.Close, "Kuyruktan çıkar", tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}
