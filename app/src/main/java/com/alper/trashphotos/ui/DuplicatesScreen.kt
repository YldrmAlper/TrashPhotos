package com.alper.trashphotos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alper.trashphotos.data.DupCandidate
import com.alper.trashphotos.gallery.GallerySync
import com.alper.trashphotos.scan.DupGroup
import com.alper.trashphotos.scan.DupKind
import com.alper.trashphotos.ui.theme.TrashRed

private val KeepInk = Color(0xFF0C0C0D)

private enum class DupTabFilter(val label: String) {
    ALL("Tümü"),
    SIMILAR("Yakın çekim"),
    EXACT("Kopya"),
}

@Composable
fun DuplicatesScreen(
    vm: MainViewModel,
    onOpenTrash: () -> Unit,
    onGroupOpen: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allGroups by vm.dupGroups.collectAsStateWithLifecycle()
    val queued by vm.queueCount.collectAsStateWithLifecycle()
    val quickScanned by vm.quickScanned.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(DupTabFilter.ALL) }

    // Grup ID -> seçili kalsın ID kümesi
    val keepersMap = remember { mutableStateMapOf<Long, Set<Long>>() }
    var inspecting by remember { mutableStateOf<Pair<DupGroup, Long>?>(null) }

    val groups = remember(allGroups, filter) {
        when (filter) {
            DupTabFilter.ALL -> allGroups
            DupTabFilter.SIMILAR -> allGroups.filter { it.kind == DupKind.SIMILAR }
            DupTabFilter.EXACT -> allGroups.filter { it.kind == DupKind.EXACT }
        }
    }
    val totalSavings = remember(groups) { groups.sumOf { it.potentialSavingsBytes } }

    fun keepersFor(group: DupGroup): Set<Long> =
        keepersMap[group.id] ?: setOf(group.defaultKeeperId)

    fun toggleKeeper(group: DupGroup, mediaId: Long) {
        val current = keepersFor(group)
        keepersMap[group.id] = if (mediaId in current) current - mediaId else current + mediaId
    }

    // Grup sayfasından dönünce liste kaldığı yerde dursun.
    val listState = rememberLazyListState()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    val openGroup = openId?.let { id -> allGroups.firstOrNull { it.id == id } }
    BackHandler(enabled = openGroup != null) { openId = null }
    LaunchedEffect(openGroup != null) { onGroupOpen(openGroup != null) }
    DisposableEffect(Unit) { onDispose { onGroupOpen(false) } }

    fun keepAll(group: DupGroup) {
        keepersMap.remove(group.id)
        vm.keepAllInGroup(group)
        openId = null
    }

    fun trashUnselected(group: DupGroup) {
        val keepers = keepersFor(group)
        keepersMap.remove(group.id)
        vm.resolveDupGroup(group, keepers)
        openId = null
    }

    if (openGroup != null) {
        DupGroupPage(
            group = openGroup,
            keepers = keepersFor(openGroup),
            onBack = { openId = null },
            onToggleKeeper = { id -> toggleKeeper(openGroup, id) },
            onInspect = { id -> inspecting = openGroup to id },
            onKeepAll = { keepAll(openGroup) },
            onTrashUnselected = { trashUnselected(openGroup) },
            modifier = modifier,
        )
    } else Column(modifier.fillMaxSize()) {
        ScreenHeader("Benzerler", null) { BinPill(queued, onOpenTrash) }

        SegmentedTabs(
            DupTabFilter.entries.map { it.label }, filter.ordinal, { filter = DupTabFilter.entries[it] },
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )

        if (groups.isNotEmpty()) {
            Text(
                "${groups.size} grup · ${formatBytes(totalSavings)} açılabilir",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }

        if (groups.isEmpty()) {
            val msg = if (quickScanned == 0) {
                "Henüz hızlı tarama yapılmadı.\nTemizle ekranından taramayı başlat."
            } else {
                "İncelenecek benzer veya kopya fotoğraf yok"
            }
            EmptyDeck(msg, Modifier.fillMaxSize().padding(24.dp))
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(groups, key = { it.id }) { group ->
                    val keepers = keepersFor(group)
                    DupGroupCard(
                        group = group,
                        keepers = keepers,
                        onToggleKeeper = { id -> toggleKeeper(group, id) },
                        onInspect = { id -> inspecting = group to id },
                        onOpen = { openId = group.id },
                        onKeepAll = { keepAll(group) },
                        onTrashUnselected = { trashUnselected(group) },
                    )
                }
            }
        }
    }

    inspecting?.let { (group, initialId) ->
        val liveGroup = allGroups.firstOrNull { it.id == group.id } ?: group
        DupDetailDialog(
            group = liveGroup,
            initialMediaId = initialId,
            keepers = keepersFor(liveGroup),
            onToggleKeeper = { id -> toggleKeeper(liveGroup, id) },
            onDismiss = { inspecting = null },
        )
    }
}

@Composable
private fun DupGroupCard(
    group: DupGroup,
    keepers: Set<Long>,
    onToggleKeeper: (Long) -> Unit,
    onInspect: (Long) -> Unit,
    onOpen: () -> Unit,
    onKeepAll: () -> Unit,
    onTrashUnselected: () -> Unit,
) {
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = "Izgarada aç", onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(group.kind.label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(
                    "${group.photos.size} foto · ${formatDate(group.photos.first().dateTaken)}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(Glyphs.Forward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(group.photos, key = { it.mediaId }) { p ->
                    val isKeep = p.mediaId in keepers
                    DupThumbTile(
                        photo = p,
                        isKeeper = isKeep,
                        isBest = p.mediaId == group.defaultKeeperId,
                        onOpen = { onInspect(p.mediaId) },
                        onToggle = { onToggleKeeper(p.mediaId) },
                    )
                }
            }

            DupActions(group, keepers, onKeepAll, onTrashUnselected)
        }
    }
}

@Composable
private fun DupActions(
    group: DupGroup,
    keepers: Set<Long>,
    onKeepAll: () -> Unit,
    onTrashUnselected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val delete = group.photos.filter { it.mediaId !in keepers }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(
            "Hepsi kalsın", onKeepAll, Modifier.weight(1f),
            container = MaterialTheme.colorScheme.outlineVariant,
            content = MaterialTheme.colorScheme.onSurface,
        )
        PillButton(
            if (delete.isEmpty()) "Sil" else "${delete.size} sil · ${formatBytes(delete.sumOf { it.sizeBytes })}",
            onTrashUnselected, Modifier.weight(1.2f),
            enabled = delete.isNotEmpty(), container = TrashRed, content = Color.White,
        )
    }
}

/** Tek grubun bütün fotoları ızgarada; dokunmak büyütür, köşedeki düğme kalsın/sil arasında değiştirir. */
@Composable
private fun DupGroupPage(
    group: DupGroup,
    keepers: Set<Long>,
    onBack: () -> Unit,
    onToggleKeeper: (Long) -> Unit,
    onInspect: (Long) -> Unit,
    onKeepAll: () -> Unit,
    onTrashUnselected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(group.kind.label, onBack) {
            Text(
                "${group.photos.size} foto",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(group.photos, key = { it.mediaId }) { p ->
                DupThumbTile(
                    photo = p,
                    isKeeper = p.mediaId in keepers,
                    isBest = p.mediaId == group.defaultKeeperId,
                    onOpen = { onInspect(p.mediaId) },
                    onToggle = { onToggleKeeper(p.mediaId) },
                    large = true,
                )
            }
        }
        DupActions(group, keepers, onKeepAll, onTrashUnselected, Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    }
}

@Composable
private fun DupThumbTile(
    photo: DupCandidate,
    isKeeper: Boolean,
    isBest: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    large: Boolean = false,
) {
    val context = LocalContext.current
    val borderColor = if (isKeeper) KeepInk else TrashRed
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = (if (large) Modifier.fillMaxWidth().aspectRatio(0.8f) else Modifier.size(124.dp))
                .clip(RoundedCornerShape(18.dp))
                .border(3.dp, borderColor, RoundedCornerShape(18.dp))
                .background(Color.Black)
                .clickable(onClick = onOpen),
        ) {
            AsyncImage(
                model = remember(photo.mediaId, photo.dateModified) {
                    ImageRequest.Builder(context)
                        .data(GallerySync.uriOf(photo.mediaId))
                        .size(if (large) 720 else 360)
                        .build()
                },
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                onClick = onToggle,
                shape = RoundedCornerShape(bottomStart = 8.dp),
                color = borderColor,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Row(
                    modifier = if (large) Modifier.padding(horizontal = 14.dp, vertical = 14.dp) else Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isKeeper) Glyphs.Check else Glyphs.Close,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (isKeeper) "Kalsın" else "Sil",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (isBest) {
                Surface(
                    shape = RoundedCornerShape(topEnd = 8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.BottomStart),
                ) {
                    Text(
                        "En net",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${folderName(photo.relativePath)} · ${formatBytes(photo.sizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        if (large) {
            Text(
                "${photo.width}×${photo.height} · ${formatDate(photo.dateTaken)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DupDetailDialog(
    group: DupGroup,
    initialMediaId: Long,
    keepers: Set<Long>,
    onToggleKeeper: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var currentId by remember(group.id) { mutableStateOf(initialMediaId) }
    val current = group.photos.firstOrNull { it.mediaId == currentId } ?: group.photos.first()
    val isKeep = current.mediaId in keepers

    var scale by remember(current.mediaId) { mutableFloatStateOf(1f) }
    var pan by remember(current.mediaId) { mutableStateOf(Offset.Zero) }

    FullScreenDialog(onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(current.mediaId) {
                        detectTapGestures(
                            onDoubleTap = { tap ->
                                if (scale > 1.05f) {
                                    scale = 1f
                                    pan = Offset.Zero
                                } else {
                                    scale = 2.6f
                                    pan = Offset(
                                        (size.width / 2f - tap.x) * 1.6f,
                                        (size.height / 2f - tap.y) * 1.6f,
                                    )
                                }
                            },
                        )
                    }
                    .pointerInput(current.mediaId) {
                        detectTransformGestures { _, panChange, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            pan = if (scale == 1f) Offset.Zero else pan + panChange
                        }
                    },
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(GallerySync.uriOf(current.mediaId))
                        .size(2560)
                        .build(),
                    contentDescription = current.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale; scaleY = scale
                            translationX = pan.x; translationY = pan.y
                        },
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(8.dp),
                ) { Icon(Glyphs.Close, "Kapat", tint = Color.White) }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(12.dp),
                ) {
                    Text(
                        "${folderName(current.relativePath)} · ${current.width}×${current.height} · ${formatBytes(current.sizeBytes)}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "Netlik skoru: ${current.blurVar?.toInt() ?: 0}" +
                            if (current.mediaId == group.defaultKeeperId) " · Önerilen" else "",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                    )
                }
            }

            // Alt film şeridi + durum değiştirme butonu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121216))
                    .navigationBarsPadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(group.photos, key = { it.mediaId }) { p ->
                        val selected = p.mediaId == current.mediaId
                        val pKeep = p.mediaId in keepers
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) Color.White else if (pKeep) Color.Gray else TrashRed,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { currentId = p.mediaId },
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(GallerySync.uriOf(p.mediaId))
                                    .size(200)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                Button(
                    onClick = { onToggleKeeper(current.mediaId) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isKeep) Color.White else TrashRed,
                        contentColor = if (isKeep) KeepInk else Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(if (isKeep) Glyphs.Check else Glyphs.Close, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isKeep) "Kalacak" else "Silinecek")
                }
            }
        }
    }
}

