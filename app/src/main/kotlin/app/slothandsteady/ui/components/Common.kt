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
 * The Goals overview (D50, D51): every goal's marker on its own short track band, all against one shared
 * on-schedule tick, with a behind / ahead legend. One picture for the group, as Material asks.
 */
@Composable
fun StaggerChart(standings: List<Standing>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = app.slothandsteady.ui.theme.Sloth.colors
    val measurer = rememberTextMeasurer()
    val markerStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = app.slothandsteady.ui.theme.BarlowBib,
        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = c.surface)
    val desc = standings.withIndex().joinToString(". ") { (i, s) -> "Lane ${i + 1}, ${s.name}: ${s.phrase}" }
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Column(modifier.testTag("StaggerChart").fillMaxWidth().semantics { contentDescription = desc }) {
        val laneH = 30.dp * scale
        Canvas(Modifier.fillMaxWidth().height(laneH * standings.size.coerceAtLeast(1) + 8.dp)) {
            val lane = laneH.toPx(); val band = 12.dp.toPx(); val r = 11.dp.toPx() * scale
            val tickX = size.width / 2
            standings.forEachIndexed { i, s ->
                val y = 4.dp.toPx() + lane * i + lane / 2
                drawRoundRect(x.track, topLeft = Offset(0f, y - band / 2), size = androidx.compose.ui.geometry.Size(size.width, band),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(band / 2))
                drawRect(x.trackLine, topLeft = Offset(6.dp.toPx(), y - band / 2 + 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), 1.5.dp.toPx()))
                drawRect(x.trackLine, topLeft = Offset(6.dp.toPx(), y + band / 2 - 3.5.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width - 12.dp.toPx(), 1.5.dp.toPx()))
            }
            // the one shared tick: where every goal should be today
            drawRect(c.onSurface, topLeft = Offset(tickX - 1.5.dp.toPx(), 0f), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
            standings.forEachIndexed { i, s ->
                val y = 4.dp.toPx() + lane * i + lane / 2
                val mx = (tickX + s.rail.toFloat() * (size.width / 2 - r - 2.dp.toPx())).coerceIn(r, size.width - r)
                drawCircle(c.onSurface, r, Offset(mx, y))
                numeral(measurer, "${i + 1}", Offset(mx, y), markerStyle)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            // words only: the legend's position already says left and right (no typed arrows, craft floor)
            Text("Behind", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Text("Tick: on schedule", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            Text("Ahead", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.numeral(m: TextMeasurer, s: String, at: Offset, style: androidx.compose.ui.text.TextStyle) {
    val r = m.measure(s, style)
    drawText(r, topLeft = Offset(at.x - r.size.width / 2f, at.y - r.size.height / 2f))
}

/**
 * A goal's trend (goal detail): one dot per completed week over a faded track band; on the band's centre line =
 * on schedule, below = behind, above = ahead. Week labels sit in their own row so they never touch a dot.
 */
@Composable
fun HistoryLine(history: List<Double>, modifier: Modifier = Modifier, labels: List<String> = emptyList()) {
    if (history.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val x = app.slothandsteady.ui.theme.Sloth.colors
    val shown = history.takeLast(8)
    val shownLabels = labels.takeLast(8)
    Column(modifier.testTag("HistoryLine").fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(52.dp).semantics { contentDescription = "Trend over the last ${shown.size} weeks" }) {
            val y = size.height / 2
            drawRoundRect(x.track.copy(alpha = 0.45f), topLeft = Offset(0f, y - 5.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 10.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
            val step = size.width / shown.size
            shown.forEachIndexed { i, v ->
                val px = step * (i + 0.5f)
                drawCircle(c.onSurface, 5.dp.toPx(), Offset(px, y - v.toFloat() * 18.dp.toPx()))
            }
        }
        // week labels under the dots; a break week names itself ("W4 · ill")
        if (shownLabels.size == shown.size) Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            shownLabels.forEach { l ->
                Text(l, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
            }
        }
    }
}
