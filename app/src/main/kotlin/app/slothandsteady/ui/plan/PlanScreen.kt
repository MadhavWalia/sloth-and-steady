package app.slothandsteady.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.State
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.AdjustmentLine
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.day.DaySheet
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.ui.platform.testTag

@Composable
fun PlanScreen(model: AppModel, plan: Plan, state: State, today: LocalDate, snackbar: SnackbarHostState) {
    val current = plan.weekOf(today)?.index ?: if (plan.weeks.isNotEmpty() && today.isAfter(plan.weeks.last().monday)) plan.weeks.size else 1
    var index by rememberSaveable { mutableIntStateOf(current) }
    var sheet by remember { mutableStateOf<Day?>(null) }
    val scope = rememberCoroutineScope()
    if (plan.weeks.isEmpty()) return
    index = index.coerceIn(1, plan.weeks.size)
    val w = plan.weeks[index - 1]

    Column(Modifier.testTag("PlanScreen").fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        // The week is a lane block: its number in the gutter, like every lane (no label above the heading).
        LaneRow("${w.index}", tag = "WeekHeader-${w.index}") {
            Column {
                // arrows level with the date; the meta line gets the full width below
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Fmt.range(w.monday, w.monday.plusDays(6)), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    IconButton({ index-- }, Modifier.testTag("PreviousWeekButton"), enabled = index > 1) { Icon(painterResource(R.drawable.ic_chevron_left), "Previous week") }
                    IconButton({ index++ }, Modifier.testTag("NextWeekButton"), enabled = index < plan.weeks.size) { Icon(painterResource(R.drawable.ic_chevron_right), "Next week") }
                }
                Text(listOfNotNull("Week ${w.index} of ${plan.weeks.size}", w.phase.label, w.label, "${kmText(w.plannedKm)}\u00A0km".takeIf { w.plannedKm > 0 }).joinToString("\u00A0· "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (index != current) TextButton({ index = current }, Modifier.testTag("ThisWeekButton").padding(start = 62.dp)) { Text("Back to this week") }
        w.note?.let { AdjustmentLine(it, Modifier.padding(horizontal = 22.dp).padding(bottom = 8.dp)) }
        w.days.forEach { d -> DayRow(d, plan, today) { sheet = d } }
        LaneEnd()
        Spacer(Modifier.padding(bottom = 24.dp))
    }
    sheet?.let { d -> DaySheet(d, plan, model, today, onDismiss = { sheet = null }) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
}

@Composable
private fun DayRow(d: Day, plan: Plan, today: LocalDate, onClick: () -> Unit) {
    val isToday = d.date == today
    val c = MaterialTheme.colorScheme
    // Clay means "act now": only today's weekday is clay; the rest are muted.
    LaneRow(Fmt.weekday.format(d.date).uppercase(), Modifier.clickable(onClick = onClick).then(if (isToday) Modifier.background(c.primaryContainer.copy(alpha = 0.35f)) else Modifier), tag = "DayRow-${d.date}",
        small = true, gutterColor = if (isToday) c.primary else c.onSurfaceVariant) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.dayMonth.format(d.date) + if (isToday) " · today" else "", style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) c.primary else c.onSurfaceVariant)
                Text(d.session.title, style = MaterialTheme.typography.titleMedium,
                    color = if (d.session.type == SessionType.REST) c.onSurfaceVariant else c.onSurface)
                plan.paceShort(d.session).takeIf { it.isNotEmpty() && d.session.isRun }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (d.session.isRun && d.session.km > 0) Text("${kmText(d.session.km)}\u00A0km", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                when {
                    d.done -> Icon(painterResource(R.drawable.ic_check), "Done", Modifier.size(22.dp), tint = c.tertiary)
                    d.skipped -> Text("Skipped", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    d.brk != null && d.original.isRun -> Text("On break", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
        }
    }
}
