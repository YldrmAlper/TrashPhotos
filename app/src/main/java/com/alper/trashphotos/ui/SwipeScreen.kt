package com.alper.trashphotos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.data.PhotoFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val deck by vm.deck.collectAsStateWithLifecycle()
    val pending by vm.filteredCount.collectAsStateWithLifecycle()
    val selected by vm.filters.collectAsStateWithLifecycle()
    val activeScope by vm.scope.collectAsStateWithLifecycle()
    val queued by vm.queueCount.collectAsStateWithLifecycle()
    val mlScanned by vm.mlScanned.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val scanning by vm.scanRunning.collectAsStateWithLifecycle()
    val scanIncomplete = selected.any { it.needsMl } && mlScanned < total
    var viewing by remember { mutableStateOf<PhotoEntity?>(null) }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Kalan: %,d".format(pending)) },
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            },
            actions = {
                IconButton(onClick = onOpenTrash) {
                    BadgedBox(badge = { if (queued > 0) Badge { Text("$queued") } }) {
                        Icon(Icons.Filled.Delete, "Çöp kuyruğu")
                    }
                }
            },
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            activeScope?.let { scopeItem ->
                item("scope_${scopeItem.badgeLabel}") {
                    FilterChip(
                        selected = true,
                        onClick = { vm.setScope(null) },
                        label = { Text("${scopeItem.badgeLabel} ✕") },
                    )
                }
            }
            items(PhotoFilter.entries) { f ->
                FilterChip(
                    selected = f in selected,
                    onClick = { vm.toggleFilter(f) },
                    label = { Text(f.label) },
                )
            }
        }

        if (scanIncomplete) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "%,d / %,d tarandı".format(mlScanned, total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (scanning) {
                    Text("Taranıyor…", style = MaterialTheme.typography.bodySmall)
                } else {
                    TextButton(onClick = vm::startScan) {
                        Text(if (mlScanned == 0) "Taramayı başlat" else "Devam et")
                    }
                }
            }
        }

        if (deck.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                EmptyDeck(
                    if (scanIncomplete) "Taranan fotolarda sonuç yok" else "Bu filtrede incelenecek foto kalmadı 🎉",
                    Modifier.fillMaxSize(),
                )
                if (vm.canUndo) {
                    TextButton(
                        onClick = vm::undo,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(32.dp),
                    ) { Text("Son kaydırmayı geri al") }
                }
            }
        } else {
            SwipeDeck(
                photos = deck,
                canUndo = vm.canUndo,
                onTrash = vm::swipeLeft,
                onKeep = vm::swipeRight,
                onUndo = vm::undo,
                onOpen = { viewing = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp),
            )
        }
    }

    viewing?.let { PhotoViewer(it) { viewing = null } }
}
