package com.alper.trashphotos.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Basılı tutup sürüklerken seçimin nasıl değişeceği. Başlangıç ile parmak arasındaki aralık seçilir;
 * parmak geri gelince aralık da daralır. Seçili kareden başlanırsa aralık seçimden çıkarılır.
 */
class DragSelection(private val ids: List<Long>, private val before: Set<Long>, private val from: Int) {
    private val adding = ids[from] !in before

    fun at(to: Int): Set<Long> {
        val range = ids.subList(minOf(from, to), maxOf(from, to) + 1)
        return if (adding) before + range else before - range.toSet()
    }
}

/** Galerideki gibi: basılı tut, kaydırdıkça çoklu seç; kenara gelince liste kendiliğinden kayar. */
@Composable
fun Modifier.dragSelect(
    state: LazyGridState,
    ids: List<Long>,
    selected: Set<Long>,
    onSelect: (Set<Long>) -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val currentIds by rememberUpdatedState(ids)
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val maxStep = with(LocalDensity.current) { 14.dp.toPx() }
    val drag = remember { DragState() }
    var speed by remember { mutableFloatStateOf(0f) }

    fun update() {
        val selection = drag.selection ?: return
        val index = state.indexAt(drag.finger, nearest = true) ?: return
        if (index == drag.lastIndex || index >= drag.size) return
        drag.lastIndex = index
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        currentOnSelect(selection.at(index))
    }

    LaunchedEffect(speed != 0f) {
        while (speed != 0f) {
            state.scrollBy(speed)
            update()
            delay(16)
        }
    }

    return pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val list = currentIds
            val index = state.indexAt(press.position, nearest = false)
            if (index == null || index >= list.size) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            drag.finger = press.position
            drag.size = list.size
            drag.lastIndex = -1
            drag.selection = DragSelection(list, currentSelected, index)
            try {
                update()
                // Initial: hızlı harekette liste kaydırması parmağı bizden önce kapmasın.
                do {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == press.id } ?: break
                    change.consume()
                    drag.finger = change.position
                    val y = change.position.y
                    val bottom = size.height - edge
                    speed = when {
                        y < edge -> -maxStep * ((edge - y) / edge).coerceAtMost(1f)
                        y > bottom -> maxStep * ((y - bottom) / edge).coerceAtMost(1f)
                        else -> 0f
                    }
                    update()
                } while (change.pressed)
            } finally {
                drag.selection = null
                speed = 0f
            }
        }
    }
}

private class DragState {
    var selection: DragSelection? = null
    var finger = Offset.Zero
    var lastIndex = -1
    var size = 0
}

/** Parmağın altındaki kare; [nearest] ise boşlukta ve kenar dışında en yakın kare. */
private fun LazyGridState.indexAt(position: Offset, nearest: Boolean): Int? {
    val items = layoutInfo.visibleItemsInfo
    val y = position.y + layoutInfo.viewportStartOffset
    items.firstOrNull {
        position.x >= it.offset.x && position.x < it.offset.x + it.size.width &&
            y >= it.offset.y && y < it.offset.y + it.size.height
    }?.let { return it.index }
    if (!nearest) return null
    return items.minByOrNull {
        val dx = it.offset.x + it.size.width / 2f - position.x
        val dy = it.offset.y + it.size.height / 2f - y
        dx * dx + dy * dy
    }?.index
}
