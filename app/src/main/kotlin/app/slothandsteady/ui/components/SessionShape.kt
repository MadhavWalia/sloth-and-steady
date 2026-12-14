package app.slothandsteady.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.slothandsteady.engine.Guide

/**
 * A session's shape (D64): effort over time on one scale (walk, easy, steady, brisk, hard, hill). Hard parts are solid
 * ink, easy parts a light tint of it; never clay. Under the bars, brackets name the parts ("2 km easy", "6 × 2 min, 2 min
 * jog"). [thumb] draws a small version for the guide's rows, with no axis and no words.
 */
@Composable
fun SessionShape(shape: Guide.Shape, modifier: Modifier = Modifier, thumb: Boolean = false) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val small = MaterialTheme.typography.bodySmall
    val label = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    val bars = if (thumb) 24.dp else 84.dp
    // two rows of words when there is a middle part, so the outer and middle labels never collide
    val rows = if (thumb) 0 else if (shape.marks.size > 2) 2 else 1
    val lineH = with(density) { measurer.measure("Ag", label).size.height.toDp() }
    val height = if (thumb) bars else bars + 14.dp + lineH * rows + 4.dp * (rows - 1).coerceAtLeast(0)
    val axisW = if (thumb) 0.dp else with(density) { maxOf(measurer.measure("hard", small).size.width, measurer.measure("easy", small).size.width).toDp() + 8.dp }
    val m = (if (thumb) modifier.size(72.dp, bars) else modifier.fillMaxWidth().height(height))
        .testTag(if (thumb) "SessionShapeThumb" else "SessionShape")
        .semantics { contentDescription = shape.description }
    Canvas(m) {
        val barsH = bars.toPx()
        val x0 = axisW.toPx()
        val w = size.width - x0
        val total = shape.segments.sumOf { it.minutes }.coerceAtLeast(0.01)
        val gap = if (thumb) 0.7.dp.toPx() else 1.5.dp.toPx()
        val r = CornerRadius(if (thumb) 1.dp.toPx() else 2.dp.toPx())
        val xs = ArrayList<Pair<Float, Float>>(shape.segments.size)
        var x = x0
        shape.segments.forEach { s ->
            val sw = (s.minutes / total * w).toFloat()
            val h = s.effort.level * barsH
            xs += x to x + sw
            // hard parts solid ink, a steady part (goal pace, half pace) a lighter ink, easy and walking a light tint
            drawRoundRect(when { s.effort.hard -> ink; s.effort == Guide.Effort.STEADY -> ink.copy(alpha = 0.55f); else -> muted.copy(alpha = 0.4f) }, Offset(x + gap / 2, barsH - h), Size((sw - gap).coerceAtLeast(1f), h), r)
            x += sw
        }
        if (thumb) return@Canvas
        val hard = measurer.measure("hard", small.copy(color = muted))
        val easy = measurer.measure("easy", small.copy(color = muted))
        drawText(hard, topLeft = Offset(0f, barsH * (1 - Guide.Effort.HARD.level)))
        drawText(easy, topLeft = Offset(0f, barsH - easy.size.height))
        // brackets and their words
        val n = shape.marks.size
        val stroke = Stroke(1.2.dp.toPx())
        val lh = lineH.toPx()
        shape.marks.forEachIndexed { i, mk ->
            if (mk.from >= xs.size || mk.to - 1 >= xs.size || mk.to <= mk.from) return@forEachIndexed
            val a = xs[mk.from].first + 1f; val b = xs[mk.to - 1].second - 1f
            val y = barsH + 6.dp.toPx()
            drawPath(Path().apply { moveTo(a, y); lineTo(a, y + 5.dp.toPx()); lineTo(b, y + 5.dp.toPx()); lineTo(b, y) }, muted, style = stroke)
            val row = if (rows == 2 && i != 1) 1 else 0
            val t = measurer.measure(mk.text, label.copy(color = ink), constraints = Constraints(maxWidth = size.width.toInt()), maxLines = 1)
            val tw = t.size.width.toFloat()
            val left = when {
                n > 1 && i == 0 -> a
                n > 1 && i == n - 1 -> b - tw
                else -> (a + b) / 2 - tw / 2
            }.coerceIn(0f, (size.width - tw).coerceAtLeast(0f))
            drawText(t, topLeft = Offset(left, y + 10.dp.toPx() + row * (lh + 4.dp.toPx())))
        }
    }
}
