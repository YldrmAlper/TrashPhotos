package com.alper.trashphotos.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.gallery.GallerySync
import com.alper.trashphotos.ui.theme.KeepGreen
import com.alper.trashphotos.ui.theme.TrashRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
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
        TopAppBar(
            title = { Text("Çöp yönetimi") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
        )

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Kuyruk (${queue.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Çöptekiler (${trashed.size})") })
        }

        if (tab == 0) {
            if (queue.isEmpty()) {
                EmptyDeck("Kuyruk boş", Modifier.weight(1f).fillMaxWidth())
            } else {
                Text(
                    "Dokunarak büyüt, ✕ ile kuyruktan çıkar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(8.dp),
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

            Button(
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
                colors = ButtonDefaults.buttonColors(containerColor = TrashRed, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(56.dp),
            ) {
                Icon(Icons.Filled.Delete, null)
                Spacer(Modifier.size(8.dp))
                val n = queue.size
                Text(
                    if (n > MainViewModel.TRASH_BATCH) "İlk ${MainViewModel.TRASH_BATCH} fotoğrafı çöpe taşı"
                    else "Çöpe taşı ($n · ${formatBytes(bytes)})",
                )
            }
        } else {
            if (trashed.isEmpty()) {
                EmptyDeck("Son 30 günde çöpe taşınan foto yok", Modifier.weight(1f).fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "MIUI galeride görünmeyebilen çöpü buradan kurtar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            selectedRestore = if (selectedRestore.size == trashed.size) emptySet()
                            else trashed.map { it.mediaId }.toSet()
                        },
                    ) {
                        Text(if (selectedRestore.size == trashed.size) "Seçimi kaldır" else "Tümünü seç")
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(trashed, key = { it.mediaId }) { p ->
                        val isSelected = p.mediaId in selectedRestore
                        RestoreTile(
                            photo = p,
                            selected = isSelected,
                            onClick = {
                                selectedRestore = if (isSelected) selectedRestore - p.mediaId
                                else selectedRestore + p.mediaId
                            },
                        )
                    }
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }

            Button(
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
                colors = ButtonDefaults.buttonColors(containerColor = KeepGreen, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(56.dp),
            ) {
                Icon(Icons.Filled.Refresh, null)
                Spacer(Modifier.size(8.dp))
                Text("Seçilileri geri yükle (${selectedRestore.size})")
            }
        }
    }

    viewing?.let { PhotoViewer(it) { viewing = null } }
}

@Composable
private fun QueueTile(photo: PhotoEntity, onOpen: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.DarkGray)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = remember(photo.mediaId) {
                ImageRequest.Builder(context).data(GallerySync.uriOf(photo.mediaId)).size(360).build()
            },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(28.dp)
                .background(Color.Black.copy(alpha = 0.6f), CircleShape),
        ) { Icon(Icons.Filled.Close, "Kuyruktan çıkar", tint = Color.White, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun RestoreTile(photo: PhotoEntity, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (selected) 3.dp else 0.dp,
                color = if (selected) KeepGreen else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .background(Color.DarkGray)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = remember(photo.mediaId) {
                ImageRequest.Builder(context).data(GallerySync.uriOf(photo.mediaId)).size(360).build()
            },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .background(if (selected) KeepGreen else Color.Black.copy(alpha = 0.55f), CircleShape)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, "Seçili", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}
