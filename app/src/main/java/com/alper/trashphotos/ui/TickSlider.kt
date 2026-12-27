package com.alper.trashphotos.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alper.trashphotos.ui.theme.TrashRed
import kotlin.math.roundToInt

/** Çentikli seçici: iki uçta anlam, arada her değer için bir çizgi, seçilen yerde uzun kırmızı çubuk. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TickSlider(
    label: String,
    valueLabel: String,
    value: Int,
    range: IntProgression,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val last = (range.last - range.first) / range.step
    val position = ((value - range.first) / range.step.toFloat()).coerceIn(0f, last.toFloat())
    val ink = MaterialTheme.colorScheme.onSurface
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text(startLabel, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Text(endLabel, fontSize = 14.sp)
        }
        Slider(
            value = position,
            onValueChange = {
                val picked = range.first + it.roundToInt() * range.step
                if (picked != value) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(picked)
                }
            },
            valueRange = 0f..last.toFloat(),
            steps = last - 1,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = valueLabel
            },
            thumb = { Box(Modifier.size(6.dp, 32.dp).background(TrashRed, CircleShape)) },
            track = {
                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                    // Çizgiler, çubukla aynı alt hizada durur.
                    val bottom = center.y + 14.dp.toPx()
                    val top = bottom - 14.dp.toPx()
                    for (i in 0..last) {
                        if (i == position.roundToInt()) continue
                        val x = size.width * i / last
                        drawLine(
                            color = if (i < position) TrashRed.copy(alpha = 0.4f) else ink.copy(alpha = 0.8f),
                            start = Offset(x, top),
                            end = Offset(x, bottom),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
        )
    }
}

/** Aynı çizgilerle ilerleme: geçilen kısım dolu, gelinen yerde kırmızı çubuk. */
@Composable
fun TickProgress(fraction: Float, ticks: Int, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val rest = MaterialTheme.colorScheme.outline
    val done = fraction >= 1f
    val current = (fraction * (ticks - 1)).roundToInt()
    Canvas(modifier.fillMaxWidth().progressSemantics(fraction)) {
        val thick = 6.dp.toPx()
        val thin = 3.dp.toPx()
        for (i in 0 until ticks) {
            val x = thick / 2 + (size.width - thick) * i / (ticks - 1)
            val here = i == current && !done
            drawLine(
                color = if (here) TrashRed else if (done || i < current) ink else rest,
                start = Offset(x, if (here) thick / 2 else size.height / 2),
                end = Offset(x, size.height - thick / 2),
                strokeWidth = if (here) thick else thin,
                cap = StrokeCap.Round,
            )
        }
    }
}
