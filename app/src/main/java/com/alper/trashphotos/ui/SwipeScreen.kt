package com.alper.trashphotos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.alper.trashphotos.data.GridPhoto
import com.alper.trashphotos.data.JunkSignal
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.data.PhotoFilter
import com.alper.trashphotos.data.SwipeScope
import com.alper.trashphotos.ui.theme.TrashRed

private const val NO_PHOTO = -1L

/** Aynı foto kümesi iki görünümde: tek tek kaydırma ya da ızgarada toplu seçim. */
@Composable
fun SwipeScreen(
    vm: MainViewModel,
    grid: Boolean,
    onToggleGrid: () -> Unit,
    onBack: () -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pending by vm.filteredCount.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val scope by vm.scope.collectAsStateWithLifecycle()
    val queued by vm.queueCount.collectAsStateWithLifecycle()
    val mlScanned by vm.mlScanned.collectAsStateWithLifecycle()
    val total by vm.totalCount.collectAsStateWithLifecycle()
    val scanning by vm.scanRunning.collectAsStateWithLifecycle()
    val scanIncomplete = (scope == SwipeScope.Candidates || filters.any { it.needsMl }) && mlScanned < total

    // Filtre ya da görünüm değişince ekranda olmayan bir şey seçili kalmasın.
    var picked by remember(filters, scope, grid) { mutableStateOf<Set<Long>>(emptySet()) }
    BackHandler(enabled = picked.isNotEmpty()) { picked = emptySet() }

    val photos by vm.gridPhotos.collectAsStateWithLifecycle()
    val ids = remember(photos) { photos.orEmpty().map { it.mediaId } }
    val selected = remember(ids, picked) { if (picked.isEmpty()) picked else ids.filterTo(HashSet()) { it in picked } }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected.isNotEmpty()) {
                CircleButton(Glyphs.Close, "Seçimi bırak", { picked = emptySet() })
                Text(
                    "%,d seçili".format(selected.size),
                    fontSize = 18.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                if (selected.size < ids.size) TextButton(onClick = { picked = ids.toSet() }) { Text("Tümünü seç") }
            } else {
                CircleButton(Glyphs.Back, "Geri", onBack)
                Text(
                    pending?.let { "%,d kaldı".format(it) }.orEmpty(),
                    fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                if (grid && vm.canUndo) CircleButton(Glyphs.Undo, "Geri al", vm::undo)
                CircleButton(
                    if (grid) Glyphs.Cards else Glyphs.Grid,
                    if (grid) "Tek tek göster" else "Izgarada göster",
                    onToggleGrid,
                )
                BinPill(queued, onOpenTrash)
            }
        }

        FilterTabs(vm, filters, scope)

        if (scanIncomplete) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val grey = MaterialTheme.colorScheme.onSurfaceVariant
                Text("%,d / %,d tarandı".format(mlScanned, total), fontSize = 13.sp, color = grey, modifier = Modifier.weight(1f))
                if (scanning) {
                    Text("Taranıyor…", fontSize = 13.sp, color = grey)
                } else {
                    TextButton(onClick = vm::startScan) { Text(if (mlScanned == 0) "Taramayı başlat" else "Devam et") }
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                pending == null -> Unit
                pending == 0 -> EmptyResult(vm, filters, scope, scanIncomplete)
                grid -> PhotoGrid(photos.orEmpty(), ids, selected, filters to scope) { picked = it }
                else -> CardDeck(vm, filters, scope)
            }
        }

        if (selected.isNotEmpty()) {
            val bytes = remember(photos, selected) { photos.orEmpty().sumOf { if (it.mediaId in selected) it.sizeBytes else 0L } }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillButton(
                    "Sil · ${formatBytes(bytes)}",
                    { vm.mark(selected, trashed = true); picked = emptySet() },
                    Modifier.weight(1.4f), container = TrashRed, content = Color.White,
                )
                PillButton("Kalsın", { vm.mark(selected, trashed = false); picked = emptySet() }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun BinPill(count: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Çöp kuyruğu" }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Glyphs.Trash, null, Modifier.size(20.dp))
        if (count > 0) Text("%,d".format(count), fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** Birden çok filtre açılabilir; hepsine birden uyan fotolar kalır. Sayı, o filtre eklenirse kalacak foto. */
@Composable
private fun FilterTabs(vm: MainViewModel, filters: Set<PhotoFilter>, scope: SwipeScope?) {
    val counts by vm.filterCounts.collectAsStateWithLifecycle()
    val state = rememberLazyListState()
    val first = remember { filters.firstOrNull() }
    LaunchedEffect(Unit) { first?.let { state.scrollToItem(it.ordinal + 1) } }

    LazyRow(state = state, contentPadding = PaddingValues(horizontal = 14.dp)) {
        item("all") {
            FilterTab(scope?.badgeLabel ?: "Tümü", null, filters.isEmpty()) { vm.showAll(scope) }
        }
        items(PhotoFilter.entries, key = { it.name }) { f ->
            FilterTab(f.label, counts[f].takeIf { f !in filters }, f in filters) { vm.toggleFilter(f) }
        }
        if (scope != null) {
            item("every") { FilterTab("Tüm fotoğraflar", null, false) { vm.showAll(null) } }
        }
    }
}

@Composable
private fun FilterTab(label: String, count: Int?, on: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.height(48.dp).selectable(selected = on, role = Role.Checkbox, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, color = if (on) ink else grey)
            if (count != null) Text("%,d".format(count), fontSize = 12.sp, color = grey)
        }
        if (on) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).width(24.dp).height(2.dp).background(ink, CircleShape))
    }
}

@Composable
private fun EmptyResult(vm: MainViewModel, filters: Set<PhotoFilter>, scope: SwipeScope?, scanIncomplete: Boolean) {
    val narrowing = filters.filterNot { it.isOrdering }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            when {
                narrowing.size > 1 -> "Bu filtrelerin hepsine uyan fotoğraf yok"
                scanIncomplete -> "Taranan fotoğraflarda sonuç yok"
                narrowing.isEmpty() && scope == SwipeScope.Candidates -> "Silinme adayı kalmadı"
                else -> "İncelenecek fotoğraf kalmadı"
            },
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            filters.isNotEmpty() -> PillButton("Filtreleri temizle", { vm.showAll(scope) })
            scope != null -> PillButton("Tüm fotoğrafları göster", { vm.showAll(null) })
        }
        if (vm.canUndo) TextButton(onClick = vm::undo) { Text("Son işlemi geri al") }
    }
}

@Composable
private fun CardDeck(vm: MainViewModel, filters: Set<PhotoFilter>, scope: SwipeScope?) {
    val rows by vm.deck.collectAsStateWithLifecycle()
    val reasons = remember(rows) {
        rows.filter { it.junkMask != 0 }.associate { it.photo.mediaId to JunkSignal.labels(it.junkMask).joinToString(" · ") }
    }
    var viewing by remember { mutableStateOf<PhotoEntity?>(null) }

    // Tarama sürerken üste yeni foto gelirse kullanıcının baktığı kart değişmesin.
    val currentTop = remember(filters, scope) { longArrayOf(NO_PHOTO) }
    val deck = remember(rows, currentTop) {
        val photos = rows.map { it.photo }
        val top = photos.find { it.mediaId == currentTop[0] }
        val ordered = if (top == null) photos else listOf(top) + (photos - top)
        currentTop[0] = ordered.firstOrNull()?.mediaId ?: NO_PHOTO
        ordered
    }

    SwipeDeck(
        photos = deck,
        canUndo = vm.canUndo,
        onTrash = vm::swipeLeft,
        onKeep = vm::swipeRight,
        onUndo = {
            currentTop[0] = NO_PHOTO
            vm.undo()
        },
        onOpen = { viewing = it },
        reasons = reasons,
        modifier = Modifier.fillMaxSize().padding(top = 6.dp),
    )
    viewing?.let { PhotoViewer(it.mediaId) { viewing = null } }
}

@Composable
private fun PhotoGrid(
    photos: List<GridPhoto>,
    ids: List<Long>,
    selected: Set<Long>,
    resetKey: Any,
    onSelect: (Set<Long>) -> Unit,
) {
    val state = remember(resetKey) { LazyGridState() }
    var viewing by remember { mutableStateOf<Long?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize().dragSelect(state, ids, selected, onSelect),
    ) {
        items(photos, key = { it.mediaId }) { p ->
            val on = p.mediaId in selected
            SelectableTile(p.mediaId, p.dateModified, on, selecting = selected.isNotEmpty(), onOpen = { viewing = p.mediaId }) {
                onSelect(if (on) selected - p.mediaId else selected + p.mediaId)
            }
        }
    }
    viewing?.let { PhotoViewer(it) { viewing = null } }
}

/** Seçilebilir kare. Dokunmak seçer; seçim yokken sağ üstteki büyütme düğmesi fotoyu açar. */
@Composable
fun SelectableTile(
    mediaId: Long,
    dateModified: Long,
    selected: Boolean,
    selecting: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val ink = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onToggle),
    ) {
        AsyncImage(
            model = remember(mediaId, dateModified) { thumbRequest(context, mediaId, dateModified) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected) {
            Box(Modifier.fillMaxSize().border(4.dp, ink, shape))
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Glyphs.Check, "Seçili", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp)) }
        } else if (!selecting) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(44.dp).clickable(role = Role.Button, onClick = onOpen),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(26.dp).background(Color(0x990C0C0D), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Glyphs.Expand, "Büyüt", tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}
