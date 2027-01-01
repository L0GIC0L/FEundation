package com.feundation.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.feundation.app.data.Circuit
import com.feundation.app.data.Element
import com.feundation.app.data.Part
import com.feundation.app.data.Spot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The largest step of the grid. A wide circuit gets a smaller one. */
private val STEP = 52.dp

/** How far the body of a part reaches from its line, in steps. */
private const val BODY = 0.34f

/** [circuit] as a drawing, as wide as it needs to be and centered. The question says in words what is in it. */
@Composable
fun CircuitView(circuit: Circuit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.bodyMedium.copy(color = color)
    val measurer = rememberTextMeasurer()
    val texts = remember(circuit, style, measurer) { circuit.elements.map { e -> e.label.takeIf { it.isNotEmpty() }?.let { measurer.measure(parseRich(it), style) } } }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val room = constraints.maxWidth.toFloat()
        // Labels keep their size, so the step is found by trying: smaller until all of it fits.
        val (step, bounds) = remember(circuit, texts, room, density) {
            var step = with(density) { STEP.toPx() }
            var bounds = boundsOf(circuit, texts, step)
            while (bounds.width > room && step > 8) {
                step *= 0.96f
                bounds = boundsOf(circuit, texts, step)
            }
            step to bounds
        }
        val size = with(density) { Size(bounds.width, bounds.height).toDpSize() }
        // A layer of its own, so that the open terminals can be cut out of the wires.
        Canvas(Modifier.size(size).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).semantics { contentDescription = "Drawing of the circuit in the question" }) {
            val pen = Pen(this, step, bounds.topLeft, color)
            circuit.elements.forEachIndexed { i, e ->
                pen.draw(e)
                texts[i]?.let { drawText(it, topLeft = labelAt(e, it, step).topLeft - bounds.topLeft) }
            }
            circuit.dots.forEach { drawCircle(color, 3.5.dp.toPx(), pen.at(it)) }
            circuit.elements.forEach { if (it.part == Part.TERMINAL) pen.terminal(pen.at(it.at.first())) }
        }
    }
}

private fun Spot.px(step: Float) = Offset(x * step, y * step)

/** Where the label of [e] goes, in px from the grid's origin. */
private fun labelAt(e: Element, text: TextLayoutResult, step: Float): Rect {
    val w = text.size.width.toFloat()
    val h = text.size.height.toFloat()
    val a = e.at.first().px(step)
    fun centered(c: Offset) = Rect(c.x - w / 2, c.y - h / 2, c.x + w / 2, c.y + h / 2)
    val gap = step * 0.12f
    return when (e.part) {
        Part.TERMINAL -> centered(a + if (e.aside) Offset(0f, h / 2 + gap) else Offset(0f, -h / 2 - gap))
        Part.NAME -> centered(a + Offset(0f, -h / 2 - gap))
        Part.WIRE, Part.GROUND, Part.OP_AMP, Part.OP_AMP_PLUS, Part.TRANSISTOR -> centered(a)
        else -> {
            val b = e.at[1].px(step)
            val along = (b - a) / (b - a).getDistance()
            // Across the line, to the right or, along a level line, up.
            var n = Offset(-along.y, along.x)
            if (if (abs(n.x) > 0.1f) n.x < 0 else n.y > 0) n = -n
            if (e.aside) n = -n
            val far = step * BODY + gap + abs(n.x) * w / 2 + abs(n.y) * h / 2
            centered((a + b) / 2f + n * far)
        }
    }
}

private fun boundsOf(circuit: Circuit, texts: List<TextLayoutResult?>, step: Float): Rect {
    val boxes = circuit.elements.flatMapIndexed { i, e ->
        val body = when (e.part) {
            Part.OP_AMP, Part.OP_AMP_PLUS -> e.at[0].let { Rect(it.x * step, (it.y - 0.7f) * step, (it.x + 2) * step, (it.y + 1.7f) * step) }
            Part.GROUND -> e.at[0].let { Rect((it.x - 0.3f) * step, it.y * step, (it.x + 0.3f) * step, (it.y + 0.55f) * step) }
            Part.WIRE, Part.TERMINAL, Part.NAME, Part.TRANSISTOR -> null
            else -> Rect(e.at[0].px(step), e.at[1].px(step)).let { Rect(min(it.left, it.right), min(it.top, it.bottom), maxOf(it.left, it.right), maxOf(it.top, it.bottom)) }
                .let { if (it.width == 0f) it.inflateX(step * BODY) else if (it.height == 0f) it.inflateY(step * BODY) else it }
        }
        listOfNotNull(body, texts[i]?.let { labelAt(e, it, step) }) + (e.ends.map { Rect(it.px(step), step * 0.1f) })
    }
    return Rect(boxes.minOf { it.left }, boxes.minOf { it.top }, boxes.maxOf { it.right }, boxes.maxOf { it.bottom })
}

private fun Rect.inflateX(by: Float) = Rect(left - by, top, right + by, bottom)

private fun Rect.inflateY(by: Float) = Rect(left, top - by, right, bottom + by)

/** Draws the parts on [scope]. Lengths are in steps of the grid. */
private class Pen(private val scope: DrawScope, private val step: Float, private val origin: Offset, private val color: Color) {
    private val width = with(scope) { 2.dp.toPx() }

    fun at(spot: Spot): Offset = spot.px(step) - origin

    private fun line(a: Offset, b: Offset) = scope.drawLine(color, a, b, width, StrokeCap.Round)

    private fun path(points: List<Offset>, close: Boolean = false, fill: Boolean = false) {
        val path = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            if (close) close()
        }
        scope.drawPath(path, color, style = if (fill) Fill else Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun draw(e: Element) {
        val a = at(e.at.first())
        when (e.part) {
            Part.WIRE -> path(points = e.at.map(::at))
            Part.NAME, Part.TERMINAL -> Unit
            Part.GROUND -> {
                line(a, a + Offset(0f, step * 0.25f))
                for (i in 0..2) (Offset(step * (0.26f - 0.09f * i), 0f)).let { half -> (a + Offset(0f, step * (0.25f + 0.12f * i))).let { line(it - half, it + half) } }
            }
            Part.OP_AMP, Part.OP_AMP_PLUS -> opAmp(a, e.part == Part.OP_AMP_PLUS)
            Part.TRANSISTOR -> transistor(a)
            else -> between(e.part, a, at(e.at[1]))
        }
    }

    /** An open circle. It is drawn last, over the wires that end in it. */
    fun terminal(at: Offset) {
        scope.drawCircle(Color.Black, step * 0.08f, at, blendMode = BlendMode.Clear)
        scope.drawCircle(color, step * 0.08f, at, style = Stroke(width))
    }

    private fun opAmp(a: Offset, plusOnTop: Boolean) {
        fun p(x: Float, y: Float) = a + Offset(x * step, y * step)
        line(a, p(0.3f, 0f))
        line(p(0f, 1f), p(0.3f, 1f))
        path(close = true, points = listOf(p(0.3f, -0.6f), p(0.3f, 1.6f), p(1.8f, 0.5f)))
        line(p(1.8f, 0.5f), p(2f, 0.5f))
        for ((y, plus) in listOf(0f to plusOnTop, 1f to !plusOnTop)) {
            line(p(0.42f, y), p(0.66f, y))
            if (plus) line(p(0.54f, y - 0.12f), p(0.54f, y + 0.12f))
        }
    }

    private fun transistor(a: Offset) {
        fun p(x: Float, y: Float) = a + Offset(x * step, y * step)
        line(a, p(0.5f, 0f))
        line(p(0.5f, -0.4f), p(0.5f, 0.4f))
        path(points = listOf(p(0.5f, -0.2f), p(1f, -0.55f), p(1f, -1f)))
        path(points = listOf(p(0.5f, 0.2f), p(1f, 0.55f), p(1f, 1f)))
        arrow(p(0.5f, 0.2f), p(1f, 0.55f), 0.92f)
        scope.drawCircle(color, step * 0.62f, p(0.68f, 0f), style = Stroke(width * 0.7f))
    }

    /** A filled tip on the way from [a] to [b], its point at [where] of it. */
    private fun arrow(a: Offset, b: Offset, where: Float) {
        val along = (b - a) / (b - a).getDistance()
        val across = Offset(-along.y, along.x)
        val tip = a + (b - a) * where
        path(close = true, fill = true, points = listOf(tip, tip - along * (step * 0.2f) + across * (step * 0.1f), tip - along * (step * 0.2f) - across * (step * 0.1f)))
    }

    private fun between(part: Part, a: Offset, b: Offset) {
        val middle = (a + b) / 2f
        val along = (b - a) / hypot(b.x - a.x, b.y - a.y)
        val across = Offset(-along.y, along.x)
        /** [x] along the line from its middle, [y] across it. */
        fun p(x: Float, y: Float) = middle + along * (x * step) + across * (y * step)
        fun leads(half: Float) {
            line(a, p(-half, 0f))
            line(p(half, 0f), b)
        }
        val round = Stroke(width)
        when (part) {
            Part.RESISTOR -> {
                leads(0.48f)
                path(points = listOf(p(-0.48f, 0f)) + List(6) { i -> p(-0.4f + 0.16f * i, if (i % 2 == 0) 0.18f else -0.18f) } + p(0.48f, 0f))
            }
            Part.CAPACITOR -> {
                leads(0.1f)
                line(p(-0.1f, -0.3f), p(-0.1f, 0.3f))
                line(p(0.1f, -0.3f), p(0.1f, 0.3f))
            }
            Part.INDUCTOR -> {
                leads(0.48f)
                // Four half turns, all to the same side.
                val turns = (0..48).map { i ->
                    val x = i / 12f
                    val center = -0.36f + 0.24f * min(x.toInt(), 3)
                    val angle = Math.PI * (x - min(x.toInt(), 3))
                    p(center - 0.12f * cos(angle).toFloat(), (if (abs(along.x) > 0.5f) -1 else 1) * 0.17f * sin(angle).toFloat())
                }
                path(points = turns)
            }
            Part.VOLTAGE -> {
                leads(BODY)
                scope.drawCircle(color, step * BODY, middle, style = round)
                // The signs stand upright whichever way the source is drawn.
                val s = step * 0.08f
                p(-0.17f, 0f).let { line(it - Offset(s, 0f), it + Offset(s, 0f)); line(it - Offset(0f, s), it + Offset(0f, s)) }
                p(0.17f, 0f).let { line(it - Offset(s, 0f), it + Offset(s, 0f)) }
            }
            Part.AC -> {
                leads(BODY)
                scope.drawCircle(color, step * BODY, middle, style = round)
                path(points = List(25) { i -> middle + Offset((i / 12f - 1) * 0.2f * step, -sin(i / 12f * Math.PI).toFloat() * 0.12f * step) })
            }
            Part.CURRENT, Part.DEPENDENT_CURRENT -> {
                leads(BODY)
                if (part == Part.CURRENT) scope.drawCircle(color, step * BODY, middle, style = round)
                else path(close = true, points = listOf(p(-BODY, 0f), p(0f, BODY * 0.8f), p(BODY, 0f), p(0f, -BODY * 0.8f)))
                line(p(-0.2f, 0f), p(0.1f, 0f))
                arrow(p(-0.2f, 0f), p(0.22f, 0f), 1f)
            }
            Part.DIODE, Part.ZENER -> {
                leads(0.18f)
                path(close = true, fill = true, points = listOf(p(-0.18f, 0.2f), p(-0.18f, -0.2f), p(0.18f, 0f)))
                if (part == Part.DIODE) line(p(0.18f, 0.2f), p(0.18f, -0.2f))
                else path(points = listOf(p(0.28f, 0.26f), p(0.18f, 0.2f), p(0.18f, -0.2f), p(0.08f, -0.26f)))
            }
            Part.SWITCH -> {
                leads(0.3f)
                scope.drawCircle(color, step * 0.06f, p(-0.3f, 0f))
                scope.drawCircle(color, step * 0.06f, p(0.3f, 0f))
                line(p(-0.3f, 0f), p(0.24f, -0.26f))
            }
            Part.METER -> {
                leads(BODY)
                scope.drawCircle(color, step * BODY, middle, style = round)
                path(points = listOf(middle + Offset(-0.12f * step, -0.13f * step), middle + Offset(0f, 0.15f * step), middle + Offset(0.12f * step, -0.13f * step)))
            }
            Part.BOX -> {
                leads(0.45f)
                path(close = true, points = listOf(p(-0.45f, 0.2f), p(0.45f, 0.2f), p(0.45f, -0.2f), p(-0.45f, -0.2f)))
            }
            else -> error("$part is not drawn between two spots")
        }
    }
}
