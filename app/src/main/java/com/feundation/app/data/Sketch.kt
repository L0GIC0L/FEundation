package com.feundation.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.hypot
import kotlin.math.roundToInt

/** A point on the scratchpad in dp, so that a drawing looks the same on another screen. */
data class Point(val x: Float, val y: Float)

/** One line drawn without lifting the finger or pen. A single point is a dot. */
class Stroke(points: List<Point>) {
    /** Without the points that are too close to the one before to be seen. */
    val points: List<Point> = buildList {
        for (p in points) if (isEmpty() || hypot(p.x - last().x, p.y - last().y) >= CLOSE) add(p)
    }

    /** As it is saved: tenths of a dp, each point as the step from the one before. */
    val text: String by lazy {
        var x = 0
        var y = 0
        this.points.joinToString(" ") { p ->
            val toX = (p.x * 10).roundToInt()
            val toY = (p.y * 10).roundToInt()
            "${toX - x},${toY - y}".also { x = toX; y = toY }
        }
    }

    /** Whether the line passes within [reach] of [at]. */
    fun touches(at: Point, reach: Float): Boolean =
        if (points.size == 1) hypot(points[0].x - at.x, points[0].y - at.y) <= reach
        else (1 until points.size).any { distance(at, points[it - 1], points[it]) <= reach }

    private fun distance(p: Point, a: Point, b: Point): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val along = (((p.x - a.x) * dx + (p.y - a.y) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        return hypot(a.x + along * dx - p.x, a.y + along * dy - p.y)
    }

    companion object {
        private const val CLOSE = 0.8f

        /** The line saved as [text], or null if it is not one. */
        fun read(text: String): Stroke? {
            var x = 0
            var y = 0
            val points = text.split(" ").map { step ->
                x += step.substringBefore(",").toIntOrNull() ?: return null
                y += step.substringAfter(",").toIntOrNull() ?: return null
                Point(x / 10f, y / 10f)
            }
            return Stroke(points)
        }
    }
}

/** What is drawn on the scratchpad for one question. Every change can be undone, clearing and erasing too. */
class Sketch(strokes: List<Stroke> = emptyList()) {
    var strokes by mutableStateOf(strokes)
        private set
    private var past by mutableStateOf<List<List<Stroke>>>(emptyList())

    val canUndo: Boolean get() = past.isNotEmpty() || strokes.isNotEmpty()

    private fun change(to: List<Stroke>) {
        past = past + listOf(strokes)
        strokes = to
    }

    fun draw(points: List<Point>) {
        if (points.isNotEmpty()) change(strokes + Stroke(points))
    }

    /** Takes away [gone], the lines that one sweep of the eraser went over. */
    fun erase(gone: Set<Stroke>) {
        if (gone.isNotEmpty()) change(strokes.filter { it !in gone })
    }

    fun clear() {
        if (strokes.isNotEmpty()) change(emptyList())
    }

    /** One step back. In a drawing that was saved the steps are not known, so there the last line goes. */
    fun undo() {
        strokes = past.lastOrNull() ?: strokes.dropLast(1)
        past = past.dropLast(1)
    }
}
