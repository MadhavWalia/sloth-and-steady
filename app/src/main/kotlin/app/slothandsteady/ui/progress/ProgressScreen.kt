package app.slothandsteady.ui.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.State
import app.slothandsteady.engine.hms
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.AtRiskFlag
import app.slothandsteady.ui.components.HistoryLine
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.StaggerChart
import java.time.LocalDate
import androidx.compose.ui.platform.testTag

@Composable
fun ProgressScreen(plan: Plan, state: State, today: LocalDate, onReviewGoal: () -> Unit) {
    val week = plan.weekOf(today)
    Column(Modifier.testTag("ProgressScreen").fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
            Text("Progress", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            week?.let {
                val last = it.monday.minusDays(7)
                Text("Week ${it.index} of ${plan.weeks.size} · review for ${Fmt.range(last, last.plusDays(6))}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("WHERE EACH GOAL STANDS", Modifier.padding(horizontal = 22.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StaggerChart(plan.standings, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        plan.standings.forEachIndexed { i, s ->
            LaneRow("${i + 1}", tag = "ProgressLane-${i + 1}") {
                Column {
                    Row {
                        Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(s.figure, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    HistoryLine(s.history, Modifier.padding(top = 6.dp), labels = weekLabels(plan, s.history.size, today))
                    // one paragraph, so a wrapped context returns to the left edge
                    val ink = MaterialTheme.colorScheme.onSurface
                    Text(androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(androidx.compose.ui.text.SpanStyle(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) { append(s.phrase + ".") }
                        append(" " + s.context + ".")
                    }, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.atRisk?.let { AtRiskFlag(it, onReviewGoal) }
                }
            }
        }
        LaneEnd()
        if (plan.milestones.isNotEmpty()) {
            Text("MILESTONES", Modifier.padding(start = 22.dp, top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            plan.milestones.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp)) {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(if (m.done) app.slothandsteady.R.drawable.ic_check else app.slothandsteady.R.drawable.ic_circle),
                        if (m.done) "Done" else "Not yet", Modifier.width(24.dp).padding(end = 4.dp),
                        tint = if (m.done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(m.result?.let { hms(it.sec.toDouble()) } ?: Fmt.weekdayDay.format(m.date), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.padding(bottom = 24.dp))
    }
}

/** "W1", "W2", … for the completed weeks, with breaks named: "W4 · ill", "W7 · break". */
private fun weekLabels(plan: Plan, count: Int, today: LocalDate): List<String> {
    val done = plan.weeks.filter { it.monday.plusDays(6).isBefore(today) }
    if (done.size != count) return (1..count).map { "W$it" }
    return done.map { w ->
        val b = w.days.firstNotNullOfOrNull { it.brk }
        val tag = when (b?.reason) { null -> ""; app.slothandsteady.engine.BreakReason.ILLNESS -> " · ill"; app.slothandsteady.engine.BreakReason.INJURY -> " · injured"; else -> " · break" }
        "W${w.index}$tag"
    }
}

