package app.slothandsteady.ui.plan

import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

import app.slothandsteady.ui.theme.bib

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
import androidx.compose.ui.draw.drawBehind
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
fun PlanScreen(model: AppModel, plan: Plan, state: State, today: LocalDate, snackbar: SnackbarHostState, onOpenGuide: () -> Unit = {}) {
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
                    Text(Fmt.range(w.monday, w.monday.plusDays(6), today), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    IconButton({ index-- }, Modifier.testTag("PreviousWeekButton"), enabled = index > 1) { Icon(painterResource(R.drawable.ic_chevron_left), "Previous week") }
                    IconButton({ index++ }, Modifier.testTag("NextWeekButton"), enabled = index < plan.weeks.size) { Icon(painterResource(R.drawable.ic_chevron_right), "Next week") }
                }
                // two facts; the phase only when it changes the week (taper, race week), D50
                Text(weekFacts(w, plan),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // a control names its action: on its own, "This week" read as a heading over the week it isn't (D58)
        if (index != current) app.slothandsteady.ui.components.TextAction("Go to this week", { index = current }, Modifier.padding(start = 62.dp))
        // the shape of the whole plan; tap a week to open it (D62)
        PlanProfile(plan, current, index, today, { index = it }, Modifier.drawTopLine().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 14.dp))
        w.note?.let { AdjustmentLine(it, Modifier.padding(horizontal = 22.dp).padding(bottom = 8.dp)) }
        w.days.forEach { d -> DayRow(d, plan, today) { sheet = d } }
        // the list carries on into the next two weeks instead of stopping at Sunday (D62)
        plan.weeks.drop(index).take(2).forEach { next ->
            WeekHeader(next, plan, today)
            next.days.forEach { d -> DayRow(d, plan, today) { sheet = d } }
        }
        LaneEnd()
        Spacer(Modifier.padding(bottom = 24.dp))
    }
    sheet?.let { d -> DaySheet(d, plan, model, today, onDismiss = { sheet = null }, onGuide = onOpenGuide) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
}

/** A following week's header in the scrolling list: its number, dates and facts, without the arrows. */
@Composable
private fun WeekHeader(w: app.slothandsteady.engine.Week, plan: Plan, today: LocalDate) {
    LaneRow("${w.index}", tag = "WeekHeader-${w.index}") {
        Column {
            Text(Fmt.range(w.monday, w.monday.plusDays(6), today), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(weekFacts(w, plan), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun weekFacts(w: app.slothandsteady.engine.Week, plan: Plan): String {
    val phase = w.label?.takeIf { it == "Race week" } ?: w.phase.label.takeIf { w.phase == app.slothandsteady.engine.Phase.TAPER }
    return listOfNotNull("Week ${w.index}\u00A0of ${plan.weeks.size}", phase, "${kmText(w.plannedKm)}\u00A0km".takeIf { w.plannedKm > 0 }).joinToString(" · ")
}

@Composable
private fun Modifier.drawTopLine(): Modifier {
    val c = MaterialTheme.colorScheme.outlineVariant
    return this.then(Modifier.drawBehind { drawRect(c, size = size.copy(height = 2.dp.toPx())) })
}

@Composable
private fun DayRow(d: Day, plan: Plan, today: LocalDate, onClick: () -> Unit) {
    val isToday = d.date == today
    val c = MaterialTheme.colorScheme
    val x = app.slothandsteady.ui.theme.Sloth.colors
    val rest = d.session.type == SessionType.REST
    val wd = Fmt.weekday.format(d.date)
    // weekday and date once, in the gutter (D50); today on the infield with its label in green (D51)
    LaneRow(wd, Modifier.clickable(onClick = onClick), tag = "DayRow-${d.date}", small = true, background = if (isToday) x.infield else androidx.compose.ui.graphics.Color.Transparent,
        vertical = if (rest) 8.dp else 14.dp, gutterContent = {
            if (rest) Text("$wd ${d.date.dayOfMonth}", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(wd, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = if (isToday) x.good else c.onSurfaceVariant)
                Text("${d.date.dayOfMonth}", style = MaterialTheme.typography.titleLarge.bib(), color = c.onSurface)
            }
        }) {
        if (rest) { Text(d.session.title, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant); return@LaneRow }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(d.session.title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                // a break day names its break once, under the title, as Today does ("On break · Tokyo"); the title
                // already says "On break", "Ill" or "Injured", so a default name that repeats it is left out (D58)
                val brk = d.brk
                val second = when {
                    brk != null && d.session.type == SessionType.BREAK -> brk.name.takeIf { it.isNotBlank() && it != d.session.title && it != "Break" }
                    // the optional easy run or strength a break leaves in place (a race keeps its own line)
                    brk != null && d.session.optional -> "On break · ${brk.name}"
                    else -> plan.paceShort(d.session).takeIf { it.isNotEmpty() && d.session.isRun }
                }
                if (isToday || second != null) Text(androidx.compose.ui.text.buildAnnotatedString {
                    if (isToday) withStyle(androidx.compose.ui.text.SpanStyle(color = x.good, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) {
                        append(if (second != null) "Today · " else "Today")
                    }
                    second?.let { append(it) }
                // a break name repeats on every day of the break, so it's cut to one line; a pace always wraps whole
                }, style = MaterialTheme.typography.bodySmall, color = if (isToday) x.infieldMuted else c.onSurfaceVariant,
                    maxLines = if (brk != null) 1 else Int.MAX_VALUE, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (d.session.isRun && d.session.km > 0) Text("${kmText(d.session.km)}\u00A0km", style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                // status in words with a drawn mark, never colour alone (D52)
                when {
                    d.done -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = x.good)
                        Text(" Done", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = x.good)
                    }
                    d.skipped -> Text("Skipped", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = c.onSurfaceVariant)
                }
            }
        }
    }
}
