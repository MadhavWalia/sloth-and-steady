package app.slothandsteady.ui.you

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Break
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakMode
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Reminder
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.State
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.AddRow
import app.slothandsteady.ui.components.BackBar
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.ScreenTitle
import app.slothandsteady.ui.components.SectionTitle
import app.slothandsteady.ui.components.SettingRow
import app.slothandsteady.ui.components.TextAction
import app.slothandsteady.ui.components.tagOf
import app.slothandsteady.ui.forms.BreakForm
import app.slothandsteady.ui.forms.GoalForm
import app.slothandsteady.ui.forms.GoalKind
import app.slothandsteady.ui.forms.TrainingForm
import java.time.LocalDate
import java.time.LocalTime

private sealed interface Editing {
    data object PickSideKind : Editing
    data class NewSide(val kind: GoalKind) : Editing
    data class BreakEdit(val brk: Break?) : Editing
}

/** Extra settings rows a later phase plugs in (Health Connect). */
var youExtras: @Composable (AppModel, State) -> Unit = { _, _ -> }

/**
 * Goals, breaks and settings (D52): every list is rows, adding is the last row, settings rows show their value.
 * A goal's own actions (edit, remove, change main goal) live in its detail, opened from here or from Today.
 */
@Composable
fun YouScreen(model: AppModel, plan: Plan, state: State, today: LocalDate, onOpenGoal: (String) -> Unit = {}, onOpenGuide: () -> Unit = {}) {
    var editing by remember { mutableStateOf<Editing?>(null) }
    BackHandler(enabled = editing != null) { editing = null }

    Column(Modifier.testTag("YouScreen").fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        when (val e = editing) {
            Editing.PickSideKind -> {
                BackBar("Add goal", { editing = null })
                Text("Side goals run in their own lane alongside your plan.", Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(GoalKind.VOLUME, GoalKind.CONSISTENCY).forEach { k -> SettingRow(k.title, sub = k.blurb, onClick = { editing = Editing.NewSide(k) }) }
                LaneEnd()
            }
            is Editing.NewSide -> {
                BackBar(e.kind.title, { editing = Editing.PickSideKind })
                Column(Modifier.padding(horizontal = 22.dp)) {
                    GoalForm(e.kind, null, Role.SIDE, today, onSave = { g -> model.update { Actions.upsertGoal(it, g) }; editing = null }, onCancel = { editing = null })
                }
            }
            is Editing.BreakEdit -> {
                BackBar(if (e.brk == null) "New break" else "Edit break", { editing = null })
                Column(Modifier.padding(horizontal = 22.dp)) {
                    BreakForm(e.brk, today, onSave = { b -> model.update { Actions.upsertBreak(it, b) }; editing = null },
                        onDelete = e.brk?.let { b -> { model.update { Actions.removeBreak(it, b.id) }; editing = null } }, onCancel = { editing = null })
                }
            }
            null -> Overview(model, state, today, onOpenGoal, onOpenGuide, onEdit = { editing = it })
        }
    }
}

@Composable
private fun Overview(model: AppModel, state: State, today: LocalDate, onOpenGoal: (String) -> Unit, onOpenGuide: () -> Unit, onEdit: (Editing) -> Unit) {
    Column(Modifier.statusBarsPadding()) { ScreenTitle("You") }
    SectionTitle("Goals", Modifier.padding(horizontal = 22.dp))
    state.goals.forEachIndexed { i, g ->
        LaneRow("${i + 1}", Modifier.clickable(onClickLabel = "Open details") { onOpenGoal(g.id) }, tag = "GoalRow-${i + 1}") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (g.role == Role.MAIN) "Main goal · drives the plan" else "Side goal", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    AddRow("Add goal", { onEdit(Editing.PickSideKind) })
    LaneEnd()

    SectionTitle("Breaks", Modifier.padding(horizontal = 22.dp))
    state.breaks.sortedBy { it.start }.forEach { b ->
        SettingRow(b.name, sub = "${Fmt.range(b.start, b.end, today)} · ${b.days} days · " + when {
            b.kind == BreakKind.AFTER -> b.reason.name.lowercase().replaceFirstChar { it.uppercase() }
            b.mode == BreakMode.NO_RUNNING -> "No running"
            else -> "Easy runs if possible"
        }, onClick = { onEdit(Editing.BreakEdit(b)) }, modifier = Modifier.testTag("BreakRow-${b.start}"))
    }
    AddRow("Add break", { onEdit(Editing.BreakEdit(null)) })
    LaneEnd()

    // what each session means and how to run it (D64)
    SectionTitle("Session guide", Modifier.padding(horizontal = 22.dp))
    app.slothandsteady.ui.learn.SessionGuideRow(onOpenGuide)
    LaneEnd()

    Column(Modifier.padding(horizontal = 22.dp)) {
        SectionTitle("Running days")
        TrainingForm(state.training) { t -> model.update { Actions.setTraining(it, t) } }
        SectionTitle("Reminders")
    }
    ReminderRow("Morning reminder", "Today's session", state.settings.morning) { r -> model.update { Actions.setSettings(it, it.settings.copy(morning = r)) } }
    ReminderRow("Evening check-in", "Done or skipped?", state.settings.evening) { r -> model.update { Actions.setSettings(it, it.settings.copy(evening = r)) } }
    LaneEnd()
    Column(Modifier.padding(horizontal = 22.dp)) {
        // System, Light or Dark; System on a new install. The app and the widget follow it (D62).
        SectionTitle("Appearance")
        val theme = state.settings.theme.takeIf { it in setOf("light", "dark") } ?: "system"
        app.slothandsteady.ui.forms.Chips(listOf("system", "light", "dark"), theme, { it.replaceFirstChar { c -> c.uppercase() } }) { t ->
            model.update { Actions.setSettings(it, it.settings.copy(theme = t)) }
        }
        Text(when (theme) {
            "light" -> "Always light, whatever the phone is set to. The widget follows it too."
            "dark" -> "Always dark, whatever the phone is set to. The widget follows it too."
            else -> "Follows your phone's dark theme setting. The widget follows it too."
        }, Modifier.testTag("AppearanceHint").padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        youExtras(model, state)
        SectionTitle("About")
        val version = LocalContext.current.let { runCatching { it.packageManager.getPackageInfo(it.packageName, 0).versionName }.getOrNull() } ?: ""
        Text("Sloth and Steady $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text("Paces use Jack Daniels' VDOT formulas. Barlow typeface by The Barlow Project Authors, SIL Open Font License 1.1. Widget icons from Material Symbols by Google, Apache License 2.0. Your data stays on this phone.",
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
    }
}

/** A reminder: the row shows its time and opens the time picker; the switch turns it on or off (D52). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRow(label: String, sub: String, r: Reminder, onChange: (Reminder) -> Unit) {
    var pick by remember { mutableStateOf(false) }
    val time = runCatching { LocalTime.parse(r.time) }.getOrDefault(LocalTime.of(6, 0))
    SettingRow(label, if (r.on) r.time else "Off", sub = sub, onClick = { pick = true }, modifier = Modifier.testTag("ReminderRow-${tagOf(label)}"), trailing = {
        Switch(r.on, { onChange(r.copy(on = it)) }, Modifier.padding(start = 12.dp).testTag("Switch-${tagOf(label)}"),
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.tertiary, checkedThumbColor = MaterialTheme.colorScheme.surface))
    })
    if (pick) {
        val st = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        AlertDialog(onDismissRequest = { pick = false }, text = { TimePicker(st, colors = app.slothandsteady.ui.components.timePickerColors()) },
            confirmButton = { TextAction("OK", { onChange(r.copy(on = true, time = "%02d:%02d".format(st.hour, st.minute))); pick = false }) },
            dismissButton = { TextAction("Cancel", { pick = false }) })
    }
}
