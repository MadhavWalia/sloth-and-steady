package app.slothandsteady.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.drawText
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.theme.Sloth
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The shape of the whole plan (D62): one bar per week, as tall as its planned km, in neutral ink (a quantity, not
 * progress: the Painted-Ground rule keeps track colours off measures). This week is green, the week on screen is
 * outlined, the race week is an open outline; phases are named beneath. Tapping a bar opens that week.
 */
@Composable
fun PlanProfile(plan: Plan, current: Int, shown: Int, today: LocalDate, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val weeks = plan.weeks
    val max = weeks.maxOfOrNull { it.plannedKm } ?: 0.0
    if (weeks.size < 3 || max <= 0) return
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val good = Sloth.colors.good
    val race = plan.goal as? RaceGoal
    val gap = if (weeks.size > 30) 2.dp else 5.dp
    val min = weeks.filter { it.plannedKm > 0 }.minOf { it.plannedKm }
    Column(modifier.testTag("PlanProfile").fillMaxWidth().semantics {
        contentDescription = "The plan: ${weeks.size} weeks, ${kmText(Math.round(min).toDouble())} to ${kmText(Math.round(max).toDouble())} km a week. This is week $current."
    }) {
        Row(Modifier.fillMaxWidth()) {
            Text("The plan", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = muted)
            if (race != null) Text("Race ${Fmt.date(race.raceDate, today)}", style = MaterialTheme.typography.bodyMedium, color = ink)
        }
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelSmall.copy(color = muted)
        val spans = buildList {
            var start = 0
            for (i in 1..weeks.size) if (i == weeks.size || weeks[i].phase != weeks[start].phase) { add(Triple(phaseName(weeks[start].phase), start, i - start)); start = i }
        }.takeIf { it.size > 1 }.orEmpty()
        val barsH = 64.dp
        val labelH = if (spans.isEmpty()) 0.dp else with(androidx.compose.ui.platform.LocalDensity.current) { (labelStyle.fontSize.toDp() * 1.6f) + 8.dp }
        Canvas(Modifier.padding(top = 10.dp).fillMaxWidth().height(barsH + labelH).pointerInput(weeks.size) {
            detectTapGestures { p -> onPick(((p.x / size.width) * weeks.size).toInt().coerceIn(0, weeks.size - 1) + 1) }
        }) {
            val g = gap.toPx()
            val bh = barsH.toPx()
            val w = (size.width - g * (weeks.size - 1)) / weeks.size
            val r = CornerRadius(minOf(3.dp.toPx(), w / 2))
            weeks.forEachIndexed { i, wk ->
                val h = (bh * (wk.plannedKm / max)).toFloat().coerceAtLeast(3.dp.toPx())
                val x = i * (w + g)
                val top = Offset(x, bh - h)
                val raceWeek = race != null && i == weeks.lastIndex
                when {
                    raceWeek -> drawRoundRect(ink, top, Size(w, h), r, style = Stroke(2.dp.toPx()))
                    wk.index == current -> drawRoundRect(good, top, Size(w, h), r)
                    else -> drawRoundRect(muted.copy(alpha = if (wk.index < current) 0.7f else 0.35f), top, Size(w, h), r)
                }
                // the week on screen, when it isn't this week: an ink line under its bar
                if (wk.index == shown && shown != current) drawRect(ink, Offset(x, bh + 3.dp.toPx()), Size(w, 3.dp.toPx()))
            }
            // phases beneath their weeks, each named only where its name fits under its bars
            spans.forEach { (label, start, n) ->
                val x0 = start * (w + g); val width = n * (w + g) - g
                val t = measurer.measure(label, labelStyle)
                if (t.size.width <= width) drawText(t, topLeft = Offset(x0, bh + 8.dp.toPx()))
            }
        }
    }
}

/** The phase as the profile names it: short words that fit under a few weeks. */
private fun phaseName(p: app.slothandsteady.engine.Phase) = when (p) {
    app.slothandsteady.engine.Phase.SPECIFIC -> "Peak"
    else -> p.label
}
