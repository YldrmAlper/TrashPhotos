package com.alper.trashphotos.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.alper.trashphotos.data.PhotoEntity
import com.alper.trashphotos.gallery.GallerySync
import com.alper.trashphotos.ui.theme.KeepGreen
import com.alper.trashphotos.ui.theme.TrashRed
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val CARD_IMAGE_SIZE = 1280

fun cardImageRequest(context: android.content.Context, photo: PhotoEntity): ImageRequest =
    ImageRequest.Builder(context)
        .data(GallerySync.uriOf(photo.mediaId))
        .size(CARD_IMAGE_SIZE)
        .memoryCacheKey("card_${photo.mediaId}_${photo.dateModified}")
        .crossfade(true)
        .build()

/**
 * Tinder tarzı deste. Sola = çöp kuyruğu, sağa = kalsın.
 */
@Composable
fun SwipeDeck(
    photos: List<PhotoEntity>,
    canUndo: Boolean,
    onTrash: (PhotoEntity) -> Unit,
    onKeep: (PhotoEntity) -> Unit,
    onUndo: () -> Unit,
    onOpen: (PhotoEntity) -> Unit,
    modifier: Modifier = Modifier,
    reasons: Map<Long, String> = emptyMap(),
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Sonraki kartları önceden yükle
    LaunchedEffect(photos.take(5).map { it.mediaId }) {
        photos.drop(1).take(4).forEach { context.imageLoader.enqueue(cardImageRequest(context, it)) }
    }

    val top = photos.firstOrNull()
    val offset = remember(top?.mediaId) { Animatable(0f) }
    var animating by remember(top?.mediaId) { mutableStateOf(false) }
    var crossedThreshold by remember(top?.mediaId) { mutableStateOf(false) }

    Column(modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val threshold = widthPx * 0.28f

            fun fling(toRight: Boolean, photo: PhotoEntity) {
                if (animating) return
                animating = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    offset.animateTo(if (toRight) widthPx * 1.6f else -widthPx * 1.6f, tween(180))
                    if (toRight) onKeep(photo) else onTrash(photo)
                }
            }

            // Alttaki kart
            photos.getOrNull(1)?.let { next ->
                key(next.mediaId) {
                    val progress = (abs(offset.value) / threshold).coerceIn(0f, 1f)
                    PhotoCard(
                        photo = next,
                        reason = reasons[next.mediaId],
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 0.92f + 0.08f * progress
                                scaleX = s; scaleY = s
                            },
                    )
                }
            }

            // Üstteki kart
            if (top != null) {
                key(top.mediaId) {
                    val tracker = remember { VelocityTracker() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(top.mediaId) {
                                detectTapGestures(onTap = { if (!animating) onOpen(top) })
                            }
                            .pointerInput(top.mediaId) {
                                detectHorizontalDragGestures(
                                    onDragStart = { tracker.resetTracking() },
                                    onDragEnd = {
                                        if (!animating) {
                                            val v = tracker.calculateVelocity().x
                                            val o = offset.value
                                            when {
                                                o > threshold || (v > 2500f && o > 0) -> fling(true, top)
                                                o < -threshold || (v < -2500f && o < 0) -> fling(false, top)
                                                else -> scope.launch { offset.animateTo(0f, spring()) }
                                            }
                                        }
                                    },
                                    onDragCancel = { scope.launch { offset.animateTo(0f, spring()) } },
                                    onHorizontalDrag = { change, amount ->
                                        if (!animating) {
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            val nextOffset = offset.value + amount
                                            val nowCrossed = abs(nextOffset) >= threshold
                                            if (nowCrossed && !crossedThreshold) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            crossedThreshold = nowCrossed
                                            scope.launch { offset.snapTo(nextOffset) }
                                        }
                                    },
                                )
                            }
                            .graphicsLayer {
                                translationX = offset.value
                                rotationZ = (offset.value / widthPx) * 14f
                            },
                    ) {
                        PhotoCard(photo = top, reason = reasons[top.mediaId], modifier = Modifier.fillMaxSize())
                        val p = (offset.value / threshold).coerceIn(-1f, 1f)
                        if (p > 0.05f) SwipeStamp("KALSIN", KeepGreen, p, Alignment.TopStart, -12f)
                        if (p < -0.05f) SwipeStamp("SİL", TrashRed, -p, Alignment.TopEnd, 12f)
                    }
                }
            }
        }

        // Butonlar (tek el erişimi: Sil, Geri al, Paylaş, Kalsın)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = {
                    top?.let {
                        if (!animating) {
                            animating = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { offset.animateTo(-2000f, tween(180)); onTrash(it) }
                        }
                    }
                },
                enabled = top != null,
                modifier = Modifier.size(66.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = TrashRed, contentColor = Color.White),
            ) { Icon(Icons.Filled.Close, "Sil", Modifier.size(32.dp)) }

            FilledTonalIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUndo()
                },
                enabled = canUndo,
                modifier = Modifier.size(50.dp),
            ) { Icon(Icons.Filled.Refresh, "Geri al") }

            FilledTonalIconButton(
                onClick = { top?.let { sharePhoto(context, it.mediaId) } },
                enabled = top != null,
                modifier = Modifier.size(50.dp),
            ) { Icon(Icons.Filled.Share, "Paylaş") }

            FilledIconButton(
                onClick = {
                    top?.let {
                        if (!animating) {
                            animating = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { offset.animateTo(2000f, tween(180)); onKeep(it) }
                        }
                    }
                },
                enabled = top != null,
                modifier = Modifier.size(66.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = KeepGreen, contentColor = Color.White),
            ) { Icon(Icons.Filled.Favorite, "Kalsın", Modifier.size(28.dp)) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SwipeStamp(
    text: String, color: Color, alpha: Float, align: Alignment, angle: Float,
) {
    Text(
        text = text,
        color = color,
        fontSize = 34.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .align(align)
            .padding(28.dp)
            .rotate(angle)
            .graphicsLayer { this.alpha = alpha }
            .border(4.dp, color, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
fun PhotoCard(photo: PhotoEntity, modifier: Modifier = Modifier, reason: String? = null) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black),
    ) {
        AsyncImage(
            model = remember(photo.mediaId, photo.dateModified) { cardImageRequest(context, photo) },
            contentDescription = photo.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            if (reason != null) {
                Text(
                    reason,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .background(TrashRed, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Text(folderName(photo.relativePath), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(
                "${formatDate(photo.dateTaken)} · ${formatBytes(photo.sizeBytes)}" +
                    if (photo.width > 0) " · ${photo.width}×${photo.height}" else "",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
            )
            val tags = buildList {
                if (photo.scanStage >= 2) {
                    photo.charCount?.let { if (it > 0) add("📝 $it kr") }
                    photo.faceCount?.let { add("👤 $it yüz") }
                    photo.foodScore?.let { if (it >= 0.5f) add("🍔 %${(it * 100).toInt()}") }
                    if (photo.hasBarcode == true) add("🔳 QR")
                }
                photo.blurVar?.let { if (it < 40f) add("🌫️ Bulanık") }
            }
            if (tags.isNotEmpty()) {
                Text(
                    tags.joinToString(" · "),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (!photo.textSnippet.isNullOrBlank()) {
                Text(
                    "“${photo.textSnippet}”",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyDeck(text: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
