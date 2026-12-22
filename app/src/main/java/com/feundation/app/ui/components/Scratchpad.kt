package com.feundation.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Finger/stylus scratch paper — the CBT exam gives you a reusable booklet; this is the on-device
 * equivalent. On the unfolded Fold it sits beside the question.
 */
@Composable
fun Scratchpad(strokes: SnapshotStateList<List<Offset>>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Scratchpad", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }, enabled = strokes.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo stroke")
            }
            IconButton(onClick = { strokes.clear() }, enabled = strokes.isNotEmpty()) {
                Icon(Icons.Outlined.Delete, contentDescription = "Clear scratchpad")
            }
        }
        Box(
            Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainerLow)
                .pointerInput(strokes) {
                    detectDragGestures(
                        onDragStart = { current = listOf(it) },
                        onDrag = { change, _ ->
                            change.consume()
                            current = current + change.position
                        },
                        onDragEnd = {
                            if (current.size > 1) strokes.add(current)
                            current = emptyList()
                        },
                        onDragCancel = { current = emptyList() },
                    )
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
                val style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                (strokes + listOf(current)).forEach { pts ->
                    if (pts.size < 2) return@forEach
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    }
                    drawPath(path, scheme.onSurface, style = style)
                }
            }
        }
    }
}

@Composable
fun rememberStrokes(): SnapshotStateList<List<Offset>> = remember { mutableStateListOf() }
