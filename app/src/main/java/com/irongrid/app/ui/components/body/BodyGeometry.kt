package com.irongrid.app.ui.components.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import com.irongrid.app.data.model.MuscleGroup
import kotlin.math.abs
import kotlin.math.hypot

enum class BodySide(val label: String) { FRONT("Vorderseite"), BACK("Rückseite") }

/** Closed outline made of lines and cubic curves. */
internal class BodyShape(pathData: String) {
    private sealed interface Command {
        data class Move(val to: Offset) : Command
        data class Line(val to: Offset) : Command
        data class Cubic(val c1: Offset, val c2: Offset, val to: Offset) : Command
    }

    private val commands: List<Command> = buildList {
        TOKEN.findAll(pathData).forEach { match ->
            val points = match.groupValues[2].trim().split(SEPARATOR).filter { it.isNotEmpty() }
                .map { it.toFloat() }.chunked(2) { (x, y) -> Offset(x, y) }
            when (match.groupValues[1]) {
                "M" -> add(Command.Move(points.single()))
                "L" -> points.forEach { add(Command.Line(it)) }
                "C" -> points.chunked(3) { (c1, c2, to) -> add(Command.Cubic(c1, c2, to)) }
            }
        }
    }

    /** Outline as a polygon, precise enough for hit testing. */
    val polygon: List<Offset> = buildList {
        commands.forEach { command ->
            when (command) {
                is Command.Move -> add(command.to)
                is Command.Line -> add(command.to)
                is Command.Cubic -> {
                    val from = last()
                    for (step in 1..CURVE_STEPS) {
                        val t = step / CURVE_STEPS.toFloat()
                        val u = 1 - t
                        add(from * (u * u * u) + command.c1 * (3 * u * u * t) + command.c2 * (3 * u * t * t) + command.to * (t * t * t))
                    }
                }
            }
        }
    }

    fun toPath(): Path = Path().apply {
        commands.forEach { command ->
            when (command) {
                is Command.Move -> moveTo(command.to.x, command.to.y)
                is Command.Line -> lineTo(command.to.x, command.to.y)
                is Command.Cubic -> cubicTo(command.c1.x, command.c1.y, command.c2.x, command.c2.y, command.to.x, command.to.y)
            }
        }
        close()
    }

    operator fun contains(point: Offset): Boolean {
        var inside = false
        var previous = polygon.last()
        polygon.forEach { current ->
            if ((current.y > point.y) != (previous.y > point.y) &&
                point.x < (previous.x - current.x) * (point.y - current.y) / (previous.y - current.y) + current.x
            ) inside = !inside
            previous = current
        }
        return inside
    }

    fun distanceTo(point: Offset): Float {
        var best = Float.MAX_VALUE
        var previous = polygon.last()
        polygon.forEach { current ->
            val edge = current - previous
            val length = edge.x * edge.x + edge.y * edge.y
            val t = if (length == 0f) 0f
            else (((point.x - previous.x) * edge.x + (point.y - previous.y) * edge.y) / length).coerceIn(0f, 1f)
            val nearest = previous + edge * t
            best = minOf(best, hypot(point.x - nearest.x, point.y - nearest.y))
            previous = current
        }
        return best
    }

    private companion object {
        val TOKEN = Regex("([MLCZ])([^MLCZ]*)")
        val SEPARATOR = Regex("[ ,]+")
        const val CURVE_STEPS = 12
    }
}

internal object BodyGeometry {
    const val WIDTH = 220f
    const val HEIGHT = 512f

    /** Design coordinates of the top edge. */
    const val TOP = 4f

    val silhouette: List<BodyShape> = BodyPaths.silhouette.map(::BodyShape)
    private val details = mapOf(
        BodySide.FRONT to BodyPaths.frontDetails.map(::BodyShape),
        BodySide.BACK to BodyPaths.backDetails.map(::BodyShape),
    )
    private val muscles = mapOf(
        BodySide.FRONT to BodyPaths.front.mapValues { (_, paths) -> paths.map(::BodyShape) },
        BodySide.BACK to BodyPaths.back.mapValues { (_, paths) -> paths.map(::BodyShape) },
    )

    fun details(side: BodySide): List<BodyShape> = details.getValue(side)
    fun muscles(side: BodySide): Map<MuscleGroup, List<BodyShape>> = muscles.getValue(side)

    /**
     * Muscle at a point, [x] relative to the centre line. If the tap misses every muscle, the
     * closest one within [slop] counts, which makes narrow regions easy to hit.
     */
    fun hitTest(side: BodySide, x: Float, y: Float, slop: Float): MuscleGroup? {
        val point = Offset(abs(x), y)
        val shapes = muscles(side)
        shapes.forEach { (muscle, parts) -> if (parts.any { point in it }) return muscle }
        return shapes
            .map { (muscle, parts) -> muscle to parts.minOf { it.distanceTo(point) } }
            .minBy { it.second }
            .takeIf { it.second <= slop }
            ?.first
    }
}
