package com.feundation.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.feundation.app.data.DayLog
import com.feundation.app.ui.motion.DRAWING
import com.feundation.app.ui.motion.entrance
import com.feundation.app.ui.theme.LocalCorners
import com.feundation.app.ui.theme.corner
import java.time.LocalDate

/**
 * GitHub-style activity grid: one column per week, one cell per day, shaded by
 * questions + flashcards + focus minutes.
 */
@Composable
fun ActivityHeatmap(days: Map<Long, DayLog>, today: Long, weeks: Int = 16, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val corners = LocalCorners.current
    // Columns are Sunday-start weeks; the last column is the current week.
    val start = today - LocalDate.ofEpochDay(today).dayOfWeek.value % 7 - (weeks - 1) * 7L
    val activeDays = days.count { it.key in start..today && it.value.active }
    // The weeks appear one after the other.
    val drawn by entrance(DRAWING)
    Column(modifier) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(weeks / 7f)
                .semantics { contentDescription = "Activity over the last $weeks weeks: $activeDays active days" },
        ) {
            val cell = size.width / weeks
            val gap = cell * 0.14f
            for (w in 0 until weeks) for (d in 0 until 7) {
                val day = start + w * 7 + d
                if (day > today) continue
                val here = (drawn * (weeks + 4) - w).coerceIn(0f, 4f) / 4f
                val log = days[day]
                val amount = log?.let { it.answered + it.cards + it.focusMin / 5 } ?: 0
                val level = when {
                    amount == 0 -> 0f
                    amount < 10 -> 0.35f
                    amount < 25 -> 0.6f
                    amount < 50 -> 0.8f
                    else -> 1f
                }
                val color = if (level == 0f) scheme.surfaceContainerHighest else scheme.primary.copy(alpha = level * here)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * cell + gap / 2, d * cell + gap / 2),
                    size = Size(cell - gap, cell - gap),
                    cornerRadius = CornerRadius(cell * 0.2f * corners),
                )
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            listOf(0f, 0.35f, 0.6f, 0.8f, 1f).forEach { a ->
                Spacer(Modifier.width(4.dp))
                Surface(
                    color = if (a == 0f) scheme.surfaceContainerHighest else scheme.primary.copy(alpha = a),
                    shape = corner(3.dp),
                    modifier = Modifier.size(12.dp),
                ) {}
            }
            Spacer(Modifier.width(4.dp))
            Text("More", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** Score (%) per session as a line with points and a 70% reference line. */
@Composable
fun ScoreTrend(scores: List<Int>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val drawn by entrance(DRAWING)
    Canvas(
        modifier.fillMaxWidth().height(160.dp)
            .semantics { contentDescription = "Recent scores: ${scores.joinToString { "$it%" }}" },
    ) {
        val pad = 8.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        fun y(v: Int) = pad + h * (1f - v / 100f)
        // grid
        listOf(0, 50, 100).forEach { v ->
            drawLine(scheme.outlineVariant, Offset(pad, y(v)), Offset(pad + w, y(v)), strokeWidth = 1.dp.toPx())
        }
        drawLine(
            scheme.tertiary, Offset(pad, y(70)), Offset(pad + w, y(70)), strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
        if (scores.isEmpty()) return@Canvas
        val step = if (scores.size == 1) 0f else w / (scores.size - 1)
        val pts = scores.mapIndexed { i, s -> Offset(pad + i * step, y(s)) }
        val path = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(pts.last().x, y(0))
            lineTo(pts.first().x, y(0))
            close()
        }
        clipRect(right = size.width * drawn) {
            drawPath(fill, Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.28f), scheme.primary.copy(alpha = 0.02f)), y(100), y(0)))
            drawPath(path, scheme.primary, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            pts.forEach { drawCircle(scheme.primary, radius = 4.dp.toPx(), center = it) }
        }
    }
}
