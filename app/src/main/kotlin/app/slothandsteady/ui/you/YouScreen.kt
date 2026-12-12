package app.slothandsteady.ui.you

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Break
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakMode
import app.slothandsteady.engine.Goal
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Reminder
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.State
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.forms.BreakForm
import app.slothandsteady.ui.forms.Chips
import app.slothandsteady.ui.forms.GoalForm
import app.slothandsteady.ui.forms.GoalKind
import app.slothandsteady.ui.forms.SectionTitle
import app.slothandsteady.ui.forms.SwitchRow
import app.slothandsteady.ui.forms.TrainingForm
import app.slothandsteady.ui.forms.kindOf
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.ui.platform.testTag
import app.slothandsteady.ui.components.tagOf

private sealed interface Editing {
    data class GoalEdit(val goal: Goal?, val kind: GoalKind, val role: Role) : Editing
    data class BreakEdit(val brk: Break?) : Editing
    data object NewMainKind : Editing
}

/** Extra settings rows a later phase plugs in (Health Connect). */
var youExtras: @Composable (AppModel, State) -> Unit = { _, _ -> }

@Composable
fun YouScreen(model: AppModel, plan: Plan, state: State, today: LocalDate) {
    var editing by remember { mutableStateOf<Editing?>(null) }
    var confirmRemove by remember { mutableStateOf<Goal?>(null) }
    BackHandler(enabled = editing != null) { editing = null }

    Column(Modifier.testTag("YouScreen").fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().imePadding()) {
        when (val e = editing) {
            is Editing.GoalEdit -> Column(Modifier.padding(22.dp)) {
                Text(if (e.goal == null) "New ${if (e.role == Role.MAIN) "main" else "side"} goal" else "Edit goal", Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                if (e.role == Role.MAIN && e.goal == null) Text("Replacing your main goal rebuilds the plan. Your log, breaks and side goals stay.",
                    Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GoalForm(e.kind, e.goal, e.role, today, onSave = { g -> model.update { Actions.upsertGoal(it, g) }; editing = null }, onCancel = { editing = null })
            }
            is Editing.BreakEdit -> Column(Modifier.padding(22.dp)) {
                Text(if (e.brk == null) "New break" else "Edit break", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                BreakForm(e.brk, today, onSave = { b -> model.update { Actions.upsertBreak(it, b) }; editing = null },
                    onDelete = e.brk?.let { b -> { model.update { Actions.removeBreak(it, b.id) }; editing = null } }, onCancel = { editing = null })
            }
            Editing.NewMainKind -> Column(Modifier.padding(22.dp)) {
                Text("New main goal", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Chips(GoalKind.entries, null, { it.title }) { editing = Editing.GoalEdit(null, it, Role.MAIN) }
                PillButton("Cancel", { editing = null }, Modifier.padding(top = 16.dp), filled = false)
            }
            null -> Overview(model, plan, state, today, onEdit = { editing = it }, onRemove = { confirmRemove = it })
        }
    }
    confirmRemove?.let { g ->
        AlertDialog(onDismissRequest = { confirmRemove = null }, title = { Text("Remove ${g.name}?") }, text = { Text("Your log stays; only this goal's lane goes.") },
            confirmButton = { TextButton({ model.update { Actions.removeGoal(it, g.id) }; confirmRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton({ confirmRemove = null }) { Text("Keep") } })
    }
}

@Composable
private fun Overview(model: AppModel, plan: Plan, state: State, today: LocalDate, onEdit: (Editing) -> Unit, onRemove: (Goal) -> Unit) {
    Text("You", Modifier.padding(start = 22.dp, top = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
    SectionTitle("Goals", Modifier.padding(horizontal = 22.dp))
    state.goals.forEachIndexed { i, g ->
        LaneRow("${i + 1}", Modifier.clickable { onEdit(Editing.GoalEdit(g, kindOf(g), g.role)) }, tag = "GoalRow-${i + 1}") {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (g.role == Role.MAIN) "Main goal · drives the plan" else "Side goal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (g.role == Role.SIDE) TextButton({ onRemove(g) }, Modifier.testTag("RemoveGoalButton-${i + 1}"), colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) { Text("Remove") }
            }
        }
    }
    LaneEnd()
    // goal actions grouped together as plain outlined buttons
    Column(Modifier.padding(horizontal = 22.dp, vertical = 12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        PillButton("Add a distance goal", { onEdit(Editing.GoalEdit(null, GoalKind.VOLUME, Role.SIDE)) }, Modifier.fillMaxWidth(), filled = false, height = 48.dp)
        PillButton("Add a habit goal", { onEdit(Editing.GoalEdit(null, GoalKind.CONSISTENCY, Role.SIDE)) }, Modifier.fillMaxWidth(), filled = false, height = 48.dp)
        PillButton("Change main goal", { onEdit(Editing.NewMainKind) }, Modifier.fillMaxWidth(), filled = false, height = 48.dp)
    }

    SectionTitle("Breaks", Modifier.padding(horizontal = 22.dp))
    state.breaks.sortedBy { it.start }.forEach { b ->
        LaneRow("${b.days}d", Modifier.clickable { onEdit(Editing.BreakEdit(b)) }, small = true, tag = "BreakRow-${b.start}") {
            Column {
                Text(b.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("${Fmt.range(b.start, b.end)} · " + when {
                    b.kind == BreakKind.AFTER -> b.reason.name.lowercase().replaceFirstChar { it.uppercase() }
                    b.mode == BreakMode.NO_RUNNING -> "No running"
                    else -> "Easy runs if possible"
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (state.breaks.isNotEmpty()) LaneEnd()
    PillButton("Add a break", { onEdit(Editing.BreakEdit(null)) }, Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), filled = false, height = 48.dp)

    Column(Modifier.padding(horizontal = 22.dp)) {
        SectionTitle("Running days")
        TrainingForm(state.training) { t -> model.update { Actions.setTraining(it, t) } }
        SectionTitle("Reminders")
        ReminderRow("Morning: today's session", state.settings.morning) { r -> model.update { Actions.setSettings(it, it.settings.copy(morning = r)) } }
        ReminderRow("Evening: check in", state.settings.evening) { r -> model.update { Actions.setSettings(it, it.settings.copy(evening = r)) } }
        youExtras(model, state)
        SectionTitle("About")
        val version = LocalContext.current.let { runCatching { it.packageManager.getPackageInfo(it.packageName, 0).versionName }.getOrNull() } ?: ""
        Text("Sloth and Steady $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text("Paces use Jack Daniels' VDOT formulas. Barlow typeface by The Barlow Project Authors, SIL Open Font License 1.1. Your data stays on this phone.",
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.padding(bottom = 24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRow(label: String, r: Reminder, onChange: (Reminder) -> Unit) {
    var pick by remember { mutableStateOf(false) }
    val time = runCatching { LocalTime.parse(r.time) }.getOrDefault(LocalTime.of(6, 0))
    SwitchRow(label, r.on, { onChange(r.copy(on = it)) }, sub = "At ${r.time}. Tap the time to change it.")
    TextButton({ pick = true }, Modifier.testTag("ChangeTimeButton-${tagOf(label)}")) { Text("Change time (${r.time})") }
    if (pick) {
        val st = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(onDismissRequest = { pick = false }, text = { TimePicker(st) },
            confirmButton = { TextButton({ onChange(r.copy(on = true, time = "%02d:%02d".format(st.hour, st.minute))); pick = false }) { Text("OK") } },
            dismissButton = { TextButton({ pick = false }) { Text("Cancel") } })
    }
}
