package app.slothandsteady.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Standing
import androidx.compose.ui.platform.testTag

fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = clickable(onClick = onClick)

/**
 * A test tag from a visible label: "Go to today" -> "GoToToday". Every screen and component carries a tag
 * matching its Kotlin name, and repeated items a suffix (lld/12-ui-testing.md, phase 5; rule in CLAUDE.md).
 */
fun tagOf(label: String): String = label.split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }.joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }

fun typeLabel(t: SessionType): String = when (t) {
    SessionType.EASY -> "EASY"; SessionType.LONG -> "LONG RUN"; SessionType.QUALITY -> "WORKOUT"
    SessionType.TIME_TRIAL -> "TIME TRIAL"; SessionType.RACE -> "RACE"; SessionType.STRENGTH -> "STRENGTH"
    SessionType.WALK -> "WALK"; SessionType.RUN_WALK -> "RUN-WALK"; SessionType.BREAK -> "BREAK"; SessionType.REST -> "REST"
}

/** The sloth mark (icon level). Decorative unless [description] is given. */
@Composable
fun SlothMark(size: Dp, modifier: Modifier = Modifier, full: Boolean = false, description: String? = null) {
    Image(painterResource(if (full) R.drawable.sloth_full else R.drawable.sloth_mark), description, modifier.testTag("SlothMark").size(size))
}

/**
 * The curved staggered-start chart for Progress: every goal's marker against its
 * on-schedule tick on curving lanes, with a behind / ahead legend.
 */
@Composable
fun StaggerChart(standings: List<Standing>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall
    val desc = standings.withIndex().joinToString(". ") { (i, s) -> "Lane ${i + 1}, ${s.name}: ${s.phrase}" }
    Column(modifier.testTag("StaggerChart").fillMaxWidth().semantics { contentDescription = desc }) {
        // extra height so the last curve ends above the legend instead of touching it
        Canvas(Modifier.fillMaxWidth().height((44 + 34 * standings.size.coerceAtLeast(1)).dp)) {
            val laneGap = 34.dp.toPx()
            val top = 18.dp.toPx()
            val bend = size.width * 0.66f
            standings.forEachIndexed { i, s ->
                val y = top + i * laneGap
                // a lane: straight, then curving away like the bend of a track
                val path = Path().apply {
                    moveTo(0f, y); lineTo(bend - i * 10.dp.toPx(), y)
                    quadraticTo(size.width - 20.dp.toPx() - i * 16.dp.toPx(), y, size.width - 4.dp.toPx() - i * 24.dp.toPx(), y + laneGap * 1.4f)
                }
                drawPath(path, c.outline, style = Stroke(2.dp.toPx()))
                val tickX = bend * 0.78f - i * 6.dp.toPx()
                drawLine(c.onSurface, Offset(tickX, y - 12.dp.toPx()), Offset(tickX, y + 12.dp.toPx()), strokeWidth = 3.dp.toPx())
                val mx = (tickX + s.rail.toFloat() * bend * 0.6f).coerceIn(12.dp.toPx(), bend)
                drawCircle(c.onSurface, 11.dp.toPx(), Offset(mx, y))
                numeral(measurer, "${i + 1}", Offset(mx, y), label.copy(color = c.surface))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("← behind", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Text("tick = on schedule", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Text("ahead →", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.numeral(m: TextMeasurer, s: String, at: Offset, style: androidx.compose.ui.text.TextStyle) {
    val r = m.measure(s, style)
    drawText(r, topLeft = Offset(at.x - r.size.width / 2f, at.y - r.size.height / 2f))
}

/** A row of week-by-week history dots: on the line = on schedule, below = behind. */
@Composable
fun HistoryLine(history: List<Double>, modifier: Modifier = Modifier, labels: List<String> = emptyList()) {
    if (history.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val shown = history.takeLast(12)
    val shownLabels = labels.takeLast(12)
    Column(modifier.testTag("HistoryLine").fillMaxWidth()) {
    Canvas(Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "History of the last ${shown.size} weeks" }) {
        val y = 14.dp.toPx()
        drawLine(c.outline, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        val step = size.width / shown.size
        shown.forEachIndexed { i, v ->
            val x = step * (i + 0.5f)
            drawCircle(c.onSurface, 4.5.dp.toPx(), Offset(x, y - v.toFloat() * 24.dp.toPx() * (if (v < 0) 1f else 0.5f)))
        }
    }
    // week labels under the dots; a break week names itself ("W4 · ill")
    if (shownLabels.size == shown.size) Row(Modifier.fillMaxWidth()) {
        shownLabels.forEach { l ->
            Text(l, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
    }
}
