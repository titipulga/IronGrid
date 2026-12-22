package com.irongrid.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.irongrid.app.domain.Format
import com.irongrid.app.ui.theme.IronColors
import com.irongrid.app.ui.theme.NumberStyles

/** Follows the colors of competition plates as far as they exist in the palette. */
fun plateColor(kg: Double): Color = when {
    kg >= 25 -> IronColors.Red
    kg >= 20 -> IronColors.Blue
    kg >= 15 -> IronColors.Amber
    kg >= 10 -> IronColors.Green
    kg >= 5 -> Color(0xFFE2E8F0)
    kg >= 2.5 -> Color(0xFFA5B4FC)
    kg >= 1.25 -> Color(0xFF94A3B8)
    else -> Color(0xFF7C8BA1)
}

private fun plateHeight(kg: Double): Float = when {
    kg >= 20 -> 1f
    kg >= 15 -> 0.88f
    kg >= 10 -> 0.76f
    kg >= 5 -> 0.6f
    kg >= 2.5 -> 0.48f
    kg >= 1.25 -> 0.4f
    else -> 0.34f
}

/** One loaded sleeve with the plates from the inside (left) to the outside. */
@Composable
fun PlateGraphic(perSide: List<Double>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val description = if (perSide.isEmpty()) "Keine Scheiben" else "Scheiben: " + perSide.joinToString(" + ") { Format.kg(it) }
    Canvas(modifier.fillMaxWidth().height(132.dp).semantics { contentDescription = description }) {
        val labelStyle = NumberStyles.Tiny.copy(color = IronColors.TextSecondary, fontWeight = FontWeight.SemiBold)
        val labelHeight = 18.dp.toPx()
        val centerY = (size.height - labelHeight) / 2
        val maxHeight = size.height - labelHeight - 4.dp.toPx()

        val barStart = 0f
        val collarX = 34.dp.toPx()
        val collarWidth = 8.dp.toPx()
        val sleeveStart = collarX + collarWidth + 2.dp.toPx()
        val steel = Color(0xFF475569)
        // Shaft, collar and sleeve
        drawRoundRect(steel, Offset(barStart, centerY - 4.dp.toPx()), Size(collarX, 8.dp.toPx()), CornerRadius(3.dp.toPx()))
        drawRoundRect(Color(0xFF64748B), Offset(collarX, centerY - 13.dp.toPx()), Size(collarWidth, 26.dp.toPx()), CornerRadius(2.dp.toPx()))
        drawRoundRect(steel, Offset(sleeveStart, centerY - 7.dp.toPx()), Size(size.width - sleeveStart, 14.dp.toPx()), CornerRadius(4.dp.toPx()))

        if (perSide.isEmpty()) return@Canvas
        val gap = 3.dp.toPx()
        val available = size.width - sleeveStart - 14.dp.toPx()
        val width = ((available - gap * (perSide.size - 1)) / perSide.size).coerceAtMost(26.dp.toPx())
        // Labels need room, with many thin plates only the first of each kind is labeled.
        val labelAll = width >= 24.dp.toPx()
        var x = sleeveStart + 4.dp.toPx()
        perSide.forEachIndexed { index, kg ->
            val height = maxHeight * plateHeight(kg)
            val color = plateColor(kg)
            val topLeft = Offset(x, centerY - height / 2)
            drawRoundRect(color, topLeft, Size(width, height), CornerRadius(4.dp.toPx()))
            drawRoundRect(
                Color.Black.copy(alpha = 0.18f),
                Offset(x + width * 0.62f, topLeft.y),
                Size(width * 0.38f, height),
                CornerRadius(4.dp.toPx()),
            )
            if (labelAll || index == 0 || perSide[index - 1] != kg) {
                val text = measurer.measure(Format.kg(kg), labelStyle)
                drawText(
                    text,
                    topLeft = Offset(
                        (x + width / 2 - text.size.width / 2f).coerceIn(0f, size.width - text.size.width),
                        size.height - text.size.height,
                    ),
                )
            }
            x += width + gap
        }
    }
}
