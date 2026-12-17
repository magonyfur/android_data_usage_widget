package com.pawbytes.tracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.util.SizeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** One bar: Wi-Fi stacked on top of mobile. [future] bars are drawn as a dot. */
data class BarEntry(val label: String, val wifi: Long, val mobile: Long, val future: Boolean = false) {
    val total get() = wifi + mobile
}

/**
 * Stacked Wi-Fi / mobile bar chart with tap-to-select. The y-axis is in MB with a "nice" top
 * value; labels under the bars are shown every [labelEvery] bars, counted from the first bar,
 * or from the last one when [labelFromEnd] is set (so "today" on a daily chart always has one).
 */
@Composable
fun StackedBarChart(
    entries: List<BarEntry>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    fmt: SizeFormatter,
    unitBase: Int,
    modifier: Modifier = Modifier,
    labelEvery: Int = 1,
    labelFromEnd: Boolean = false,
    height: Dp = 190.dp,
) {
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val pawColor = MaterialTheme.colorScheme.tertiary
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val currentOnSelect by rememberUpdatedState(onSelect)
    // Bars grow in once when the chart first appears (not on every refresh).
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }

    val mb = unitBase.toLong() * unitBase
    val rawMax = entries.maxOfOrNull { it.total } ?: 0L
    val niceTopMb = remember(rawMax, mb) { niceCeil(rawMax.toDouble() / mb) }
    val top = (niceTopMb * mb).coerceAtLeast(1.0)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(entries.size) {
                detectTapGestures { pos ->
                    if (entries.isNotEmpty()) {
                        val i = (pos.x / (size.width / entries.size.toFloat())).toInt()
                        currentOnSelect(i.coerceIn(0, entries.lastIndex))
                    }
                }
            },
    ) {
        if (entries.isEmpty()) return@Canvas
        val labelH = 18.dp.toPx()
        val topPad = 20.dp.toPx()
        val bottom = size.height - labelH
        val chartH = bottom - topPad
        val n = entries.size
        val slot = size.width / n
        val barW = (slot * 0.64f).coerceAtMost(28.dp.toPx())
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        // Grid: top and middle dashed lines, solid baseline.
        listOf(topPad to niceTopMb, topPad + chartH / 2 to niceTopMb / 2).forEach { (y, valueMb) ->
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            if (rawMax > 0) {
                val text = fmt.compact((valueMb * mb).toLong()) + " MB"
                drawText(measurer, text, Offset(0f, y - 16.dp.toPx()), labelStyle)
            }
        }
        drawLine(gridColor, Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1.5.dp.toPx())

        var peakIndex = -1
        entries.forEachIndexed { i, e ->
            if (!e.future && e.total > 0 && (peakIndex < 0 || e.total > entries[peakIndex].total)) peakIndex = i
        }

        entries.forEachIndexed { i, e ->
            val cx = i * slot + slot / 2
            val x = cx - barW / 2
            if (selected == i) {
                drawRoundRect(
                    highlight.copy(alpha = 0.6f),
                    topLeft = Offset(i * slot + slot * 0.06f, topPad - 6.dp.toPx()),
                    size = Size(slot * 0.88f, chartH + 6.dp.toPx()),
                    cornerRadius = CornerRadius(slot * 0.3f),
                )
            }
            val dim = selected != null && selected != i
            if (e.future || e.total == 0L) {
                drawCircle(gridColor, radius = (barW * 0.18f).coerceIn(1.5f, 4.dp.toPx()), center = Offset(cx, bottom - 4.dp.toPx()))
            } else {
                val h = (e.total / top * chartH).toFloat().coerceAtLeast(3.dp.toPx()) * grow.value
                val rr = RoundRect(x, bottom - h, x + barW, bottom, CornerRadius(barW / 2, barW / 2))
                val path = Path().apply { addRoundRect(rr) }
                val a = if (dim) 0.45f else 1f
                drawPath(path, wifiColor.copy(alpha = a))
                if (e.mobile > 0) {
                    val mh = (e.mobile.toFloat() / e.total) * h
                    clipPath(path) {
                        drawRect(mobileColor.copy(alpha = a), Offset(x, bottom - mh), Size(barW, mh))
                    }
                }
                if (i == peakIndex) {
                    drawPawPrint(Offset(cx, bottom - h - 10.dp.toPx()), 14.dp.toPx().coerceAtMost(slot * 1.4f), pawColor, -12f)
                }
            }
            val labelIndex = if (labelFromEnd) entries.lastIndex - i else i
            if (labelEvery > 0 && labelIndex % labelEvery == 0) {
                val layout = measurer.measure(e.label, labelStyle)
                val lx = (cx - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(lx, bottom + 3.dp.toPx()))
            }
        }
    }
}

/** Rounds up to 1, 2, 2.5 or 5 times a power of ten (minimum 1). */
fun niceCeil(value: Double): Double {
    if (value <= 1.0) return 1.0
    val exp = floor(log10(value))
    val base = 10.0.pow(exp)
    val f = value / base
    val nice = when {
        f <= 1.0 -> 1.0
        f <= 2.0 -> 2.0
        f <= 2.5 -> 2.5
        f <= 5.0 -> 5.0
        else -> 10.0
    }
    return ceil(nice * base)
}
