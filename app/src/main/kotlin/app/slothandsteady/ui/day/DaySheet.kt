package app.slothandsteady.ui.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.BuildUp
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.hms
import app.slothandsteady.engine.kmText
import app.slothandsteady.engine.parseTime
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.components.typeLabel
import java.time.LocalDate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import app.slothandsteady.ui.components.exposed

/** Strength routines carried over from Sub4 (lld/11-open-questions.md Q7). */
object Strength {
    fun rows(code: String): List<Pair<String, String>> = when (code) {
        "A" -> listOf("Goblet squat, later back squat" to "3 × 8", "Romanian deadlift" to "3 × 8", "Bulgarian split squat" to "3 × 8 each",
            "Single-leg calf raise" to "3 × 12–15 each", "Bent-knee calf raise" to "3 × 15", "Side plank" to "3 × 30–45 s each", "Dead bug" to "3 × 10 each")
        "B" -> listOf("Step-up, knee-high box" to "3 × 10 each", "Single-leg Romanian deadlift" to "3 × 8 each", "Hip thrust" to "3 × 10",
            "Hamstring slider curl" to "3 × 6–8", "Calf drop off a step, 3 s down" to "3 × 12 each", "Pogo hops" to "3 × 20", "Pallof press" to "3 × 10 each")
        "R" -> listOf("Glute bridge" to "2 × 12", "Clamshell" to "2 × 15 each", "Calf raise" to "2 × 15", "Bird dog" to "2 × 8 each",
            "Dead bug" to "2 × 8 each", "Calf, hamstring, hip flexor stretch" to "30 s each")
        else -> emptyList()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(day: Day, plan: Plan, model: AppModel, today: LocalDate, onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val s = day.session
    var logOpen by remember { mutableStateOf(false) }
    var moveOpen by remember { mutableStateOf(false) }
    var checkOpen by remember { mutableStateOf(false) }
    val canLog = !day.date.isAfter(today) && s.actionable
    val timed = s.type == SessionType.TIME_TRIAL || s.type == SessionType.RACE

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.semantics { testTagsAsResourceId = true }.testTag("DaySheet").fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 22.dp).navigationBarsPadding()) {
            Text(s.title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(Fmt.date(day.date, today) + " · Week ${day.week} · " + typeLabel(s.type).lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            plan.paceFor(s).takeIf { it.isNotEmpty() }?.let { Text(it, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
            if (s.detail.isNotEmpty()) Text(s.detail, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (day.brk != null && s != day.original) Text("Planned: ${day.original.title}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            day.entry?.let { e ->
                val parts = listOfNotNull(e.km?.let { "${kmText(it)}\u00A0km" }, e.sec?.let { hms(it.toDouble()) })
                if (e.status == Status.DONE && parts.isNotEmpty()) Text("Logged ${parts.joinToString(" in ")}", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            }
            day.result?.let { Text("Result ${hms(it.sec.toDouble())}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
            s.strength?.let { code ->
                Text("Strength $code", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Strength.rows(code).forEach { (name, sets) ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(sets, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (s.readinessCheck) Text("Readiness check: ${BuildUp.READINESS}", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)

            if (canLog) {
                app.slothandsteady.ui.components.ButtonRow(Modifier.padding(top = 20.dp)) {
                    PillButton("Done", {
                        if (day.done) model.update { Actions.setStatus(it, day.date, null) }
                        else { model.update { Actions.setStatus(it, day.date, Status.DONE) }; if (s.readinessCheck) checkOpen = true else onDismiss() }
                    }, Modifier.weight(1f), done = day.done, tag = "SheetDoneButton")
                    PillButton(if (day.skipped) "Skipped" else "Skip", {
                        model.update { Actions.setStatus(it, day.date, if (day.skipped) null else Status.SKIPPED) }; onDismiss()
                    }, Modifier.weight(1f), filled = false, tag = "SheetSkipButton")
                }
            }
            // quieter actions as short text buttons in one row (D52)
            val canMove = !day.date.isBefore(today) && s.type != SessionType.RACE && s.actionable
            if (canLog || canMove) Row(Modifier.padding(top = 8.dp)) {
                if (canLog) app.slothandsteady.ui.components.TextAction(if (timed) "Log time" else "Log run", { logOpen = true })
                if (canLog && s.readinessCheck && day.done) app.slothandsteady.ui.components.TextAction("Readiness check", { checkOpen = true })
                if (canMove) app.slothandsteady.ui.components.TextAction("Move", { moveOpen = true })
            }
        }
    }

    if (logOpen) LogDialog(day, timed, (plan.goal as? app.slothandsteady.engine.RaceGoal)?.distanceM, onDismiss = { logOpen = false }) { km, sec ->
        if (timed && sec != null) {
            val dist = if (s.type == SessionType.RACE) (plan.goal as? app.slothandsteady.engine.RaceGoal)?.distanceM ?: (s.km * 1000)
                else (s.km - 4.0) * 1000                          // time trial: the effort without warm-up and cool-down
            model.update { Actions.logResult(it, day.date, dist, sec) }
            onMessage("Paces updated from your ${hms(sec.toDouble())}.")
        } else model.update { Actions.setStatus(it, day.date, Status.DONE, km, sec) }
        logOpen = false; onDismiss()
    }
    if (moveOpen) {
        val week = plan.weekOf(day.date)
        val options = week?.days.orEmpty().filter { it.date != day.date && !it.date.isBefore(today) && it.session.type != SessionType.RACE }
        AlertDialog(onDismissRequest = { moveOpen = false }, confirmButton = { app.slothandsteady.ui.components.TextAction("Cancel", { moveOpen = false }) },
            title = { Text("Swap ${s.title} with") },
            text = {
                Column {
                    if (options.isEmpty()) Text("No other days left this week.")
                    options.forEach { o ->
                        TextButton({ model.update { Actions.swap(it, day.date, o.date) }; moveOpen = false; onDismiss() }, Modifier.fillMaxWidth(), colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                            Text("${Fmt.date(o.date, today)} · ${o.session.title}", Modifier.fillMaxWidth())
                        }
                    }
                }
            })
    }
    if (checkOpen) AlertDialog(onDismissRequest = { checkOpen = false },
        title = { Text("Readiness check") }, text = { Text(BuildUp.READINESS) },
        confirmButton = { app.slothandsteady.ui.components.TextAction("All true", { model.update { Actions.setCheck(it, day.date, true) }; checkOpen = false; onDismiss(); onMessage("Check passed. Next stage starts next week.") }) },
        dismissButton = { app.slothandsteady.ui.components.TextAction("Not yet", { model.update { Actions.setCheck(it, day.date, false) }; checkOpen = false; onDismiss(); onMessage("Not yet. The same stage repeats next week.") }) })
}

@Composable
private fun LogDialog(day: Day, timed: Boolean, raceDistanceM: Double?, onDismiss: () -> Unit, onSave: (Double?, Int?) -> Unit) {
    var km by remember { mutableStateOf(day.entry?.km?.let { kmText(it) } ?: if (timed) "" else kmText(day.session.km)) }
    var sec by remember { mutableStateOf(day.result?.sec ?: day.entry?.sec) }
    val kmVal = km.replace(',', '.').toDoubleOrNull()
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (timed) "Log your time" else "Log this run") },
        text = {
            Column(Modifier.exposed().testTag("LogDialog"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!timed) OutlinedTextField(km, { km = it }, Modifier.testTag("NumberField-Distance"), colors = app.slothandsteady.ui.components.fieldColors(), shape = app.slothandsteady.ui.components.FieldShape, label = { Text("Distance (km)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                app.slothandsteady.ui.forms.DurationField("Time", sec, { sec = it }, emptyText = if (timed) "not set" else "optional", clearText = "Clear",
                    distanceM = if (timed) raceDistanceM else kmVal?.times(1000))
            }
        },
        confirmButton = { app.slothandsteady.ui.components.TextAction("Save", { onSave(kmVal, sec) }, enabled = !timed || sec != null) },
        dismissButton = { app.slothandsteady.ui.components.TextAction("Cancel", onDismiss) })
}
