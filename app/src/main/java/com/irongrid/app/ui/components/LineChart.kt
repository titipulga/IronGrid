package com.irongrid.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

data class ChartPoint(val date: LocalDate, val value: Double)

/**
 * Time series with one line. X is proportional to the date, so breaks stay visible.
 * Tapping or dragging horizontally shows the exact value, vertical drags still scroll the page.
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    formatValue: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = IronColors.Green,
    height: Dp = 190.dp,
) {
    val measurer = rememberTextMeasurer()
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val description = points.lastOrNull()
        ?.let { "Verlauf mit ${points.size} Werten, zuletzt ${formatValue(it.value)} am ${Format.numericDate(it.date)}" }
        ?: "Noch keine Werte"

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .pointerInput(points) {
                if (points.isEmpty()) return@pointerInput
                fun select(x: Float) {
                    val left = LEFT_AXIS.toPx()
                    val right = size.width - RIGHT_INSET.toPx()
                    selected = points.indices.minByOrNull { abs(xOf(points, it, left, right) - x) }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    select(down.position.x)
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        select(change.position.x)
                    }
                    if (drag != null) {
                        horizontalDrag(drag.id) {
                            it.consume()
                            select(it.position.x)
                        }
                    }
                }
            },
    ) {
        if (points.isEmpty()) return@Canvas
        val axisStyle = NumberStyles.Tiny.copy(color = IronColors.TextMuted)
        val left = LEFT_AXIS.toPx()
        val right = size.width - RIGHT_INSET.toPx()
        val top = 28.dp.toPx()
        val bottom = size.height - 22.dp.toPx()
        val ticks = axisTicks(points.minOf { it.value }, points.maxOf { it.value })
        val min = ticks.first()
        val max = ticks.last()
        fun y(value: Double) = (bottom - (value - min) / (max - min) * (bottom - top)).toFloat()

        ticks.forEach { tick ->
            drawLine(IronColors.Border, Offset(left, y(tick)), Offset(right, y(tick)), 1.dp.toPx())
            val text = measurer.measure(Format.volume(tick).takeIf { tick >= 1000 } ?: Format.kg(tick), axisStyle)
            drawText(text, topLeft = Offset(left - text.size.width - 6.dp.toPx(), y(tick) - text.size.height / 2f))
        }

        val offsets = points.indices.map { Offset(xOf(points, it, left, right), y(points[it].value)) }
        val labelIndices = if (points.first().date == points.last().date) listOf(0) else listOf(0, points.lastIndex)
        labelIndices.forEach { index ->
            val text = measurer.measure(Format.dayMonth(points[index].date), axisStyle)
            val x = (offsets[index].x - text.size.width / 2f).coerceIn(left, size.width - text.size.width)
            drawText(text, topLeft = Offset(x, size.height - text.size.height))
        }

        if (offsets.size > 1) {
            val line = Path().apply {
                moveTo(offsets.first().x, offsets.first().y)
                offsets.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(offsets.last().x, bottom)
                lineTo(offsets.first().x, bottom)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.18f), Color.Transparent), top, bottom))
            drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val marker = selected ?: points.lastIndex
        if (selected != null) {
            drawLine(IronColors.SilhouetteOutline, Offset(offsets[marker].x, top), Offset(offsets[marker].x, bottom), 1.dp.toPx())
        }
        drawCircle(IronColors.Card, 6.dp.toPx(), offsets[marker])
        drawCircle(color, 4.dp.toPx(), offsets[marker])

        // The latest value is labeled by default, the touched one while exploring.
        val label = measurer.measure(
            "${formatValue(points[marker].value)} · ${Format.dayMonth(points[marker].date)}",
            NumberStyles.Small.copy(color = IronColors.TextPrimary),
        )
        val padding = 8.dp.toPx()
        val boxWidth = label.size.width + padding * 2
        val boxX = (offsets[marker].x - boxWidth / 2).coerceIn(left, (size.width - boxWidth).coerceAtLeast(left))
        drawRoundRect(IronColors.Elevated, Offset(boxX, 0f), Size(boxWidth, label.size.height + 4.dp.toPx()), CornerRadius(6.dp.toPx()))
        drawText(label, topLeft = Offset(boxX + padding, 2.dp.toPx()))
    }
}

private val LEFT_AXIS = 40.dp
private val RIGHT_INSET = 12.dp

private fun xOf(points: List<ChartPoint>, index: Int, left: Float, right: Float): Float {
    val first = points.first().date.toEpochDay()
    val span = points.last().date.toEpochDay() - first
    if (span == 0L) return if (points.size == 1) (left + right) / 2 else left + (right - left) * index / (points.size - 1)
    return left + (right - left) * (points[index].date.toEpochDay() - first) / span
}

/** Three to five round axis values that enclose the data. */
internal fun axisTicks(min: Double, max: Double): List<Double> {
    val range = (max - min).takeIf { it > 1e-9 } ?: (abs(max) * 0.1).coerceAtLeast(1.0)
    val low = if (max - min > 1e-9) min else min - range / 2
    val high = if (max - min > 1e-9) max else max + range / 2
    val rough = (high - low) / 3
    val magnitude = 10.0.pow(floor(log10(rough)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * magnitude >= rough - 1e-9 } * magnitude
    // Weights and volumes are never negative.
    val start = (floor(low / step) * step).let { if (min >= 0) it.coerceAtLeast(0.0) else it }
    return generateSequence(0) { it + 1 }.map { start + it * step }.let { sequence ->
        val ticks = mutableListOf<Double>()
        for (tick in sequence) {
            ticks += tick
            if (tick >= high - 1e-9) break
        }
        if (ticks.size == 1) ticks += ticks.first() + step
        ticks
    }
}
