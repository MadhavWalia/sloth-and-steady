package app.slothandsteady.ui.goal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.draw.drawBehind
import app.slothandsteady.ui.components.LoopTrack
import app.slothandsteady.ui.components.LoopLane
import app.slothandsteady.ui.components.LoopInfield
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.BreakReason
import app.slothandsteady.engine.Fact
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.State
import app.slothandsteady.engine.hms
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.AdjustmentLine
import app.slothandsteady.ui.components.AtRiskFlag
import app.slothandsteady.ui.components.BackBar
import app.slothandsteady.ui.components.GoalPhrase
import app.slothandsteady.ui.components.HistoryLine
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.SectionTitle
import app.slothandsteady.ui.components.SettingRow
import app.slothandsteady.ui.components.StaggerRail
import app.slothandsteady.ui.components.TextAction
import app.slothandsteady.ui.forms.GoalForm
import app.slothandsteady.ui.forms.GoalKind
import app.slothandsteady.ui.forms.kindOf
import app.slothandsteady.ui.theme.bib
import java.time.LocalDate

private sealed interface Mode {
    data object View : Mode
    data object Edit : Mode
    data object PickMainKind : Mode
    data class NewMain(val kind: GoalKind) : Mode
}

/**
 * One goal, everything about it (D50): the hero lane, at most three plain facts, what changed, the one at-risk
 * block, the trend and milestones; then the goal's own actions (edit, remove, change main goal), which used to sit
 * on You (D52). Opened from a Today lane, the Goals list, or You.
 */
@Composable
fun GoalDetailScreen(model: AppModel, plan: Plan, state: State, today: LocalDate, goalId: String, onBack: () -> Unit, showBack: Boolean = true,
                     /** The Goals tab itself, when there is only one goal (D62): titled "Goals", with last week at the end. */
                     asGoalsTab: Boolean = false) {
    val goal = state.goals.firstOrNull { it.id == goalId }
    val index = state.goals.indexOfFirst { it.id == goalId }
    val s = plan.standing(goalId)
    if (goal == null || s == null) { onBack(); return }
    var mode by remember(goalId) { mutableStateOf<Mode>(Mode.View) }
    var confirmRemove by remember { mutableStateOf(false) }
    BackHandler(enabled = mode != Mode.View) { mode = Mode.View }
    val number = index + 1
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val main = goal.role == Role.MAIN

    Column(Modifier.testTag(if (asGoalsTab) "GoalsScreen" else "GoalDetailScreen").fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
        .then(if (asGoalsTab) Modifier.statusBarsPadding() else Modifier)) {
        if (asGoalsTab && mode == Mode.View) app.slothandsteady.ui.components.ScreenTitle("Goals")
        if (showBack || mode != Mode.View) BackBar(if (mode == Mode.View) "Goal" else if (mode == Mode.Edit) "Edit goal" else "New main goal",
            { if (mode == Mode.View) onBack() else mode = Mode.View })
        when (val m = mode) {
            Mode.Edit -> Column(Modifier.padding(horizontal = 22.dp)) {
                GoalForm(kindOf(goal), goal, goal.role, today, onSave = { g -> model.update { Actions.upsertGoal(it, g) }; mode = Mode.View }, onCancel = { mode = Mode.View })
            }
            Mode.PickMainKind -> Column {
                Text("Replacing your main goal rebuilds the plan. Your log, breaks and side goals stay.", Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GoalKind.entries.forEach { k -> SettingRow(k.title, sub = k.blurb, onClick = { mode = Mode.NewMain(k) }) }
                LaneEnd()
            }
            is Mode.NewMain -> Column(Modifier.padding(horizontal = 22.dp)) {
                GoalForm(m.kind, null, Role.MAIN, today, onSave = { g -> model.update { st -> Actions.upsertGoal(Actions.removeGoal(st, goal.id), g) }; onBack() },
                    onCancel = { mode = Mode.View })
            }
            Mode.View -> {
                // hero lane: the full name, the phrase, a larger band
                LaneRow("$number", tag = "GoalHero") {
                    Column {
                        Text(goal.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                        GoalPhrase(s, Modifier.padding(top = 4.dp))
                    }
                }
                // the goal's whole plan as one lap of the track, every week marked (D62)
                s.lap?.let { lap ->
                    val c = lap.countdown(today)
                    val sub = if (lap.kind == app.slothandsteady.engine.LapKind.MONTH || c.figure == "Today" || c.figure == "Done") null else Fmt.date(lap.end, today)
                    Box(Modifier.fillMaxWidth().drawBehind { drawRect(lineColor, size = size.copy(height = 2.dp.toPx())) }.padding(start = 10.dp, end = 10.dp, top = 6.dp)) {
                        LoopTrack(listOf(LoopLane(number, lap.at, s.rail)), "Lane $number: ${s.phrase}. ${c.figure} ${c.words}.", big = true,
                            weeks = lap.weeks.takeIf { it in 2..30 } ?: 0,
                            startLabel = if (lap.kind == app.slothandsteady.engine.LapKind.RACE) "Start · race day" else null,
                            finishLabel = app.slothandsteady.ui.today.finishLabel(lap.kind)) { LoopInfield(c.figure, c.words, sub, big = true) }
                    }
                    Text("One lap is the whole plan. The flag is where you should be today; your marker is " + when (s.trend) {
                        app.slothandsteady.engine.Trend.AHEAD -> "ahead of it."; app.slothandsteady.engine.Trend.BEHIND -> "behind it."; else -> "on it." },
                        Modifier.padding(horizontal = 22.dp).padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LaneEnd()
                Column(Modifier.padding(horizontal = 22.dp)) {
                    s.facts.forEachIndexed { i, f ->
                        FactRow(f)
                        if (i < s.facts.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val note = if (main) plan.weekOf(today)?.note else null
                    if (note != null) { SectionTitle("What changed"); AdjustmentLine(note, Modifier.padding(top = 0.dp)) }
                    s.atRisk?.let { AtRiskFlag(it, onAction = { mode = Mode.Edit }, modifier = Modifier.padding(top = 18.dp)) }
                    if (s.history.isNotEmpty()) {
                        SectionTitle("Trend")
                        HistoryLine(s.history, labels = weekLabels(plan, s.history.size, today))
                    }
                    if (main && plan.milestones.isNotEmpty()) {
                        SectionTitle("Milestones")
                        plan.milestones.forEach { ms ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(if (ms.done) R.drawable.ic_check else R.drawable.ic_circle), if (ms.done) "Done" else "Not yet",
                                    Modifier.size(20.dp), tint = if (ms.done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(ms.label, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                                Text(ms.result?.let { hms(it.sec.toDouble()) } ?: Fmt.date(ms.date, today), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    // the goal's own actions, quiet (D52): text buttons in ink
                    // text buttons carry 8 dp of their own padding: pull them back to the content edge
                    Column(Modifier.padding(top = 16.dp).offset(x = (-8).dp)) {
                        TextAction("Edit goal", { mode = Mode.Edit }, Modifier.padding(start = 0.dp))
                        if (main) TextAction("Change main goal", { mode = Mode.PickMainKind })
                        else TextAction("Remove goal", { confirmRemove = true })
                    }
                    Spacer(Modifier.height(24.dp))
                }
                if (asGoalsTab) { LastWeek(plan, state, today); Spacer(Modifier.height(24.dp)) }
            }
        }
    }
    if (confirmRemove) AlertDialog(onDismissRequest = { confirmRemove = false },
        title = { Text("Remove ${goal.name}?") },
        text = { Text("Your logged runs stay. Only this goal's lane goes.") },
        confirmButton = { TextAction("Remove", { confirmRemove = false; model.update { Actions.removeGoal(it, goal.id) }; onBack() }, tag = "ConfirmRemoveButton") },
        dismissButton = { TextAction("Keep", { confirmRemove = false }) })
}

/** A plain label and one rounded value, with an optional muted line under the value. */
@Composable
private fun FactRow(f: Fact) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("Fact-${app.slothandsteady.ui.components.tagOf(f.label)}"), verticalAlignment = Alignment.CenterVertically) {
        Text(f.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(horizontalAlignment = Alignment.End) {
            Text(f.value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
            f.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End) }
        }
    }
}

/** "W1", "W2", … for the completed weeks, with breaks named: "W4 · ill", "W7 · break". */
internal fun weekLabels(plan: Plan, count: Int, today: LocalDate): List<String> {
    val done = plan.weeks.filter { it.monday.plusDays(6).isBefore(today) }
    if (done.size < count) return (1..count).map { "W$it" }
    return done.takeLast(count).map { w ->
        val b = w.days.firstNotNullOfOrNull { it.brk }
        val tag = when (b?.reason) { null -> ""; BreakReason.ILLNESS -> " · ill"; BreakReason.INJURY -> " · injured"; else -> " · break" }
        "W${w.index}$tag"
    }
}
