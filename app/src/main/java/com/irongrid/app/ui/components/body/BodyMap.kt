package com.irongrid.app.ui.components.body

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.domain.hypertrophy.MuscleVolume
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.theme.IronColors

private class BodyDrawing(side: BodySide) {
    val silhouette: List<Path> = BodyGeometry.silhouette.map { it.toPath() }
    val details: List<Path> = BodyGeometry.details(side).map { it.toPath() }
    val muscles: Map<MuscleGroup, List<Path>> =
        BodyGeometry.muscles(side).mapValues { (_, shapes) -> shapes.map { it.toPath() } }
}

/** One view of the body, every muscle region is colored by its weekly volume. */
@Composable
fun BodyMap(
    side: BodySide,
    volumes: Map<MuscleGroup, MuscleVolume>,
    onMuscleClick: (MuscleGroup) -> Unit,
    modifier: Modifier = Modifier,
    selected: MuscleGroup? = null,
) {
    val drawing = remember(side) { BodyDrawing(side) }
    val currentOnClick = rememberUpdatedState(onMuscleClick)
    Canvas(
        modifier
            .aspectRatio(BodyGeometry.WIDTH / BodyGeometry.HEIGHT)
            .semantics { contentDescription = "Muskelkarte ${side.label}" }
            .pointerInput(side) {
                detectTapGestures { tap ->
                    val unit = size.width / BodyGeometry.WIDTH
                    BodyGeometry.hitTest(
                        side,
                        x = tap.x / unit - BodyGeometry.WIDTH / 2,
                        y = tap.y / unit + BodyGeometry.TOP,
                        slop = 14.dp.toPx() / unit,
                    )?.let { currentOnClick.value(it) }
                }
            },
    ) {
        val unit = size.width / BodyGeometry.WIDTH
        withTransform({
            scale(unit, unit, Offset.Zero)
            translate(BodyGeometry.WIDTH / 2, -BodyGeometry.TOP)
        }) {
            // Outlines first: the fills cover their inner half, so the parts merge into one figure.
            mirrored { drawing.silhouette.forEach { drawPath(it, IronColors.SilhouetteOutline, style = Stroke(2.4f, join = StrokeJoin.Round)) } }
            mirrored { drawing.silhouette.forEach { drawPath(it, IronColors.Silhouette) } }
            mirrored {
                drawing.details.forEach {
                    drawPath(it, DetailFill)
                    drawPath(it, DetailOutline, style = Stroke(0.8f))
                }
            }
            drawing.muscles.forEach { (muscle, paths) ->
                drawMuscle(paths, volumes[muscle]?.zone ?: VolumeZone.UNTRAINED, muscle == selected)
            }
        }
    }
}

private val DetailFill = Color(0xFF18212F)
private val DetailOutline = Color(0xFF273449)

private fun DrawScope.drawMuscle(paths: List<Path>, zone: VolumeZone, selected: Boolean) {
    val color = IronColors.zone(zone)
    val trained = zone != VolumeZone.UNTRAINED
    if (trained) {
        // Stacked translucent strokes instead of a blur, which hardware canvases do not support before API 31.
        mirrored { paths.forEach { drawPath(it, color.copy(alpha = 0.10f), style = Stroke(8f, join = StrokeJoin.Round)) } }
        mirrored { paths.forEach { drawPath(it, color.copy(alpha = 0.16f), style = Stroke(4f, join = StrokeJoin.Round)) } }
    }
    val fill = if (trained) lerp(IronColors.Silhouette, color, 0.92f) else color
    val outline = when {
        selected -> IronColors.TextPrimary
        trained -> lerp(color, Color.White, 0.18f)
        else -> IronColors.MuscleOutline
    }
    mirrored {
        paths.forEach {
            drawPath(it, fill)
            drawPath(it, outline, style = Stroke(if (selected) 1.8f else 0.9f, join = StrokeJoin.Round))
        }
    }
}

private inline fun DrawScope.mirrored(crossinline block: DrawScope.() -> Unit) {
    block()
    scale(-1f, 1f, Offset.Zero) { block() }
}
