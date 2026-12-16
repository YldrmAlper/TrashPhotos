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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.alper.trashphotos.ui.theme.TrashRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val queue by vm.queue.collectAsStateWithLifecycle()
    val bytes by vm.queueBytes.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<PhotoEntity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        vm.onTrashResult(res.resultCode == Activity.RESULT_OK)
    }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Çöp kuyruğu") },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
        )

        if (queue.isEmpty()) {
            EmptyDeck("Kuyruk boş", Modifier.weight(1f).fillMaxWidth())
        } else {
            Text(
                "Dokunarak büyüt, ✕ ile kuyruktan çıkar",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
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
                        launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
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
                else "Çöpe taşı ($n · ${formatBytes(bytes)})"
            )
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
