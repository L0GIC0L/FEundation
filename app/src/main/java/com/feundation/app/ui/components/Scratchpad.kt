package com.feundation.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as Line
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.feundation.app.data.Point
import com.feundation.app.data.Sketch
import com.feundation.app.data.Stroke
import com.feundation.app.ui.theme.corner

/** How near the eraser has to come to a line, in dp. */
private const val REACH = 12f

/** A tilted eraser on a line. The Material icons have none. */
private val Eraser: ImageVector = ImageVector.Builder("Eraser", 24.dp, 24.dp, 24f, 24f).apply {
    path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
        moveTo(8f, 20f); lineTo(3.5f, 15.5f); lineTo(15f, 4f); lineTo(21f, 10f); lineTo(11f, 20f); close()
        moveTo(9f, 10f); lineTo(15f, 16f)
        moveTo(11f, 20f); lineTo(21f, 20f)
    }
}.build()

/**
 * Finger/stylus scratch paper — the CBT exam gives you a reusable booklet; this is the on-device
 * equivalent. On the unfolded Fold it sits beside the question.
 */
@Composable
fun Scratchpad(sketch: Sketch, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    var current by remember(sketch) { mutableStateOf<List<Point>>(emptyList()) }
    var erasing by remember { mutableStateOf(false) }
    // What the eraser has touched since it was put down.
    var gone by remember(sketch) { mutableStateOf<Set<Stroke>>(emptySet()) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Scratchpad", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            IconToggleButton(checked = erasing, onCheckedChange = { erasing = it }, colors = IconButtonDefaults.iconToggleButtonColors(checkedContainerColor = scheme.primary, checkedContentColor = scheme.onPrimary)) {
                Icon(Eraser, contentDescription = "Eraser")
            }
            IconButton(onClick = sketch::undo, enabled = sketch.canUndo) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = sketch::clear, enabled = sketch.strokes.isNotEmpty()) {
                Icon(Icons.Outlined.Delete, contentDescription = "Clear scratchpad")
            }
        }
        Box(
            Modifier.fillMaxSize().padding(8.dp).clip(corner(16.dp))
                .background(scheme.surfaceContainerLow)
                .testTag("scratchpad")
                // From the first touch on, not only once it has become a drag: a decimal point is a tap.
                .pointerInput(sketch, erasing) {
                    fun go(at: Offset) {
                        val point = Point(at.x / density, at.y / density)
                        if (erasing) gone = gone + sketch.strokes.filter { it !in gone && it.touches(point, REACH) } else current = current + point
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        try {
                            go(down.position)
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.historical.forEach { go(it.position) }
                                go(change.position)
                                change.consume()
                            }
                            if (erasing) sketch.erase(gone) else sketch.draw(current)
                        } finally {
                            current = emptyList()
                            gone = emptySet()
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // light grid like engineering paper
                val step = 24.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(scheme.outlineVariant.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height))
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(scheme.outlineVariant.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y))
                    y += step
                }
                sketch.strokes.forEach { if (it !in gone) line(it.points, scheme.onSurface) }
                line(current, scheme.onSurface)
            }
        }
    }
}

private fun DrawScope.line(points: List<Point>, color: Color) {
    val width = 2.5.dp.toPx()
    when (points.size) {
        0 -> Unit
        1 -> drawCircle(color, width * 0.8f, Offset(points[0].x * density, points[0].y * density))
        else -> {
            val path = Path().apply {
                moveTo(points[0].x * density, points[0].y * density)
                for (i in 1 until points.size) lineTo(points[i].x * density, points[i].y * density)
            }
            drawPath(path, color, style = Line(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
