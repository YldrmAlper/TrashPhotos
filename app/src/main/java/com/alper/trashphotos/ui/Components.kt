package com.alper.trashphotos.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.request.ImageRequest
import com.alper.trashphotos.gallery.GallerySync

/** İnce çizgili ikon takımı (24 birimlik ızgara, 1,7 kalınlık). */
object Glyphs {
    private fun glyph(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.7f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Back = glyph("back", "M19 12H5M11 6l-6 6 6 6")
    val Forward = glyph("forward", "M9 5l7 7-7 7")
    val Down = glyph("down", "M6 9.5l6 6 6-6")
    val Close = glyph("close", "M6 6l12 12M18 6L6 18")
    val Check = glyph("check", "M5 12.5l4.5 4.5L19 7.5")
    val Undo = glyph("undo", "M9 7L4 12l5 5", "M4 12h10a6 6 0 0 1 6 6v1")
    val Share = glyph(
        "share",
        "M15.5 5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0", "M3.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
        "M15.5 19a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0", "M8.3 10.8l7.4-4.4M8.3 13.2l7.4 4.4",
    )
    val Trash = glyph("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Settings = glyph(
        "settings", "M4 7h9M19 7h1M4 17h1M11 17h9",
        "M13.4 7a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0", "M5.4 17a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0",
    )
    val Stats = glyph("stats", "M5 20v-7M12 20V5M19 20v-10")
    val Similar = glyph("similar", "M4 4h11v11H4z", "M19 9v11H8")
    val Calendar = glyph("calendar", "M4 5h16v15H4z", "M4 10h16M9 3v4M15 3v4")
    val Grid = glyph("grid", "M4 4h6.5v6.5H4z", "M13.5 4H20v6.5h-6.5z", "M4 13.5h6.5V20H4z", "M13.5 13.5H20V20h-6.5z")
    val Expand = glyph("expand", "M14 4h6v6M20 4l-7 7", "M10 20H4v-6M4 20l7-7")
    val Cards = glyph("cards", "M7 4h10v16H7z", "M3.5 7v10M20.5 7v10")
}

/** Küçük kare önizleme; ızgara, kategori ve kuyruk aynı önbelleği paylaşır. */
fun thumbRequest(context: Context, mediaId: Long, dateModified: Long): ImageRequest =
    ImageRequest.Builder(context)
        .data(GallerySync.uriOf(mediaId))
        .size(THUMB_SIZE)
        .memoryCacheKey("thumb_${mediaId}_$dateModified")
        .build()

private const val THUMB_SIZE = 360

@Composable
fun CircleButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    iconSize: Dp = 21.dp,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = content, modifier = Modifier.size(iconSize)) }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(
        modifier
            .height(60.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = content, fontWeight = FontWeight.Medium, fontSize = 17.sp, maxLines = 1) }
}

/** İçerik kutusu. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) { content() }
}

/** Alt ekranların üst satırı: geri, başlık, sağda düğmeler. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) CircleButton(Glyphs.Back, "Geri", onBack)
        Text(
            title,
            fontWeight = FontWeight.Medium,
            fontSize = if (onBack != null) 18.sp else 28.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 6.dp),
        )
        actions()
    }
}

/** Hap içinde iki ya da üç seçenek. */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

data class NavItem(val icon: ImageVector, val label: String, val selected: Boolean, val onClick: () -> Unit)

/** Altta yüzen menü. */
@Composable
fun FloatingNav(items: List<NavItem>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            Box(
                Modifier
                    .width(60.dp)
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(if (item.selected) MaterialTheme.colorScheme.onPrimary else Color.Transparent)
                    .selectable(selected = item.selected, role = Role.Tab, onClick = item.onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon,
                    item.label,
                    tint = if (item.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
