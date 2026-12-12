package app.slothandsteady.ui.forms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakMode
import app.slothandsteady.engine.BreakReason
import app.slothandsteady.engine.Break
import app.slothandsteady.engine.BuildUp
import app.slothandsteady.engine.BuildUpGoal
import app.slothandsteady.engine.ConsistencyGoal
import app.slothandsteady.engine.Fitness
import app.slothandsteady.engine.Goal
import app.slothandsteady.engine.Level
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.Result
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.TrainingDays
import app.slothandsteady.engine.VolumeGoal
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.RaceTemplate
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.hms
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.PillButton
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import androidx.compose.ui.platform.testTag
import app.slothandsteady.ui.components.tagOf
import app.slothandsteady.ui.components.TextAction
import app.slothandsteady.ui.components.ButtonRow
import androidx.compose.foundation.layout.size

enum class GoalKind(val title: String, val blurb: String) {
    RACE("Race time", "5K to marathon, with a target time or just to finish."),
    VOLUME("Distance over time", "Like 1,000 km this year."),
    CONSISTENCY("Run regularly", "Like 4 runs a week."),
    BUILDUP("Start or return", "From walking to running, or back from an injury."),
}

fun kindOf(g: Goal): GoalKind = when (g) { is RaceGoal -> GoalKind.RACE; is VolumeGoal -> GoalKind.VOLUME; is ConsistencyGoal -> GoalKind.CONSISTENCY; is BuildUpGoal -> GoalKind.BUILDUP }

/** Kept for call sites in this package; the one style lives in the kit (D52). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = app.slothandsteady.ui.components.SectionTitle(text, modifier)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // selected = infield green plus a drawn check, so selection is never colour alone (D52)
        options.forEach { o ->
            val on = o == selected
            FilterChip(selected = on, onClick = { onSelect(o) }, label = { Text(label(o)) }, modifier = Modifier.testTag("Chip-${tagOf(label(o))}"),
                leadingIcon = if (on) { { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(app.slothandsteady.R.drawable.ic_check), null,
                    Modifier.size(18.dp)) } } else null)
        }
    }
}

@Composable
fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, error: String? = null, decimal: Boolean = true) {
    OutlinedTextField(value, onChange, modifier.testTag("NumberField-${tagOf(label)}").fillMaxWidth(), colors = app.slothandsteady.ui.components.fieldColors(), shape = app.slothandsteady.ui.components.FieldShape, label = { Text(label) }, singleLine = true, isError = error != null,
        supportingText = { error?.let { Text(it) } }, keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    app.slothandsteady.ui.components.PickerField(label, Fmt.date(date), app.slothandsteady.R.drawable.ic_calendar, { open = true }, modifier, tag = "DateField-${tagOf(label)}")
    if (open) {
        val st = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { open = false },
            confirmButton = { TextAction("OK", { st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }; open = false }) },
            dismissButton = { TextAction("Cancel", { open = false }) }) { DatePicker(st, colors = app.slothandsteady.ui.components.datePickerColors()) }
    }
}

@Composable
fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        // on = infield green, not clay (clay is only for act now, D52)
        Switch(checked, onChange, Modifier.testTag("Switch-${tagOf(text)}"), colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = MaterialTheme.colorScheme.tertiary, checkedThumbColor = MaterialTheme.colorScheme.surface))
    }
}

private val DISTANCES = listOf(5_000.0 to "5K", 10_000.0 to "10K", 21_097.5 to "Half", 42_195.0 to "Marathon")

/**
 * One form for every goal type. Returns the goal on save; validation messages are inline.
 * [role] is MAIN for the plan-driving goal; side goals are volume or consistency only (D9).
 */
@Composable
fun GoalForm(kind: GoalKind, initial: Goal?, role: Role, today: LocalDate, onSave: (Goal) -> Unit, onCancel: (() -> Unit)?) {
    val id = initial?.id ?: remember { Actions.newId() }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    // race
    val race = initial as? RaceGoal
    var distance by remember { mutableStateOf(race?.distanceM ?: 21_097.5) }
    var customKm by remember { mutableStateOf(race?.distanceM?.takeIf { d -> DISTANCES.none { it.first == d } }?.let { kmText(it / 1000) } ?: "") }
    var raceDate by remember { mutableStateOf(race?.raceDate ?: today.plusWeeks(16)) }
    var targetSec by remember { mutableStateOf(race?.targetSec) }
    var recentDist by remember { mutableStateOf(race?.fitness?.recent?.distanceM ?: 5_000.0) }
    var recentSec by remember { mutableStateOf(race?.fitness?.recent?.sec) }
    var weekly by remember { mutableStateOf(kmText(race?.fitness?.weeklyKm ?: (initial as? VolumeGoal)?.weeklyKm ?: 20.0)) }
    var level by remember { mutableStateOf(race?.fitness?.level ?: (initial as? ConsistencyGoal)?.level ?: Level.INTERMEDIATE) }
    var strength by remember { mutableStateOf(race?.strength ?: true) }
    // volume
    val vol = initial as? VolumeGoal
    var targetKm by remember { mutableStateOf(vol?.targetKm?.let { kmText(it) } ?: "1000") }
    var end by remember { mutableStateOf(vol?.end ?: (initial as? ConsistencyGoal)?.end ?: LocalDate.of(today.year, 12, 31)) }
    // consistency
    var runs by remember { mutableStateOf((initial as? ConsistencyGoal)?.runsPerWeek ?: 4) }
    var hasEnd by remember { mutableStateOf((initial as? ConsistencyGoal)?.end != null) }
    // build-up
    val bu = initial as? BuildUpGoal
    var injury by remember { mutableStateOf(bu?.fromInjury ?: false) }
    var stage by remember { mutableStateOf(bu?.targetStage ?: 5) }

    val dist = if (customKm.isNotBlank() && DISTANCES.none { it.first == distance }) (customKm.replace(',', '.').toDoubleOrNull() ?: 0.0) * 1000 else distance
    val weeklyKm = weekly.replace(',', '.').toDoubleOrNull()
    val errors = buildList {
        if (kind == GoalKind.RACE) {
            if (dist < 1_000) add("Pick a distance.")
            if (!raceDate.isAfter(today.plusWeeks(1))) add("Race day must be at least two weeks away.")
        }
        if (kind == GoalKind.VOLUME && (targetKm.replace(',', '.').toDoubleOrNull() ?: 0.0) <= 0) add("Enter a target distance.")
        if ((kind == GoalKind.VOLUME || kind == GoalKind.CONSISTENCY && hasEnd) && !end.isAfter(today)) add("The end date must be in the future.")
        if ((kind == GoalKind.RACE || kind == GoalKind.VOLUME) && (weeklyKm == null || weeklyKm < 0)) add("Enter your usual weekly km (0 is fine).")
    }

    Column(Modifier.fillMaxWidth()) {
        when (kind) {
            GoalKind.RACE -> {
                SectionTitle("Distance")
                Chips(DISTANCES.map { it.first } + -1.0, if (DISTANCES.any { it.first == distance }) distance else -1.0,
                    { d -> DISTANCES.firstOrNull { it.first == d }?.second ?: "Other" }) { distance = it; if (it > 0) customKm = "" }
                if (DISTANCES.none { it.first == distance }) NumberField("Distance (km)", customKm, { customKm = it })
                SectionTitle("Race")
                DateField("Race day", raceDate, { raceDate = it })
                val weeks = Engine.weeksBetween(today, raceDate) + 1
                if (dist > 0 && weeks < RaceTemplate.minWeeks(dist)) Text("$weeks weeks is short for this distance. The plan will be squeezed; a later race or a \"finish\" goal is safer.",
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DurationField("Target time", targetSec, { targetSec = it }, emptyText = "just finish", clearText = "Just finish", distanceM = dist.takeIf { it > 0 })
                SectionTitle("Your fitness now")
                Text("A recent race or hard effort sets your paces. Leave the time empty if you're not sure.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Chips(listOf(5_000.0, 10_000.0, 21_097.5), recentDist, { d -> DISTANCES.first { it.first == d }.second }) { recentDist = it }
                DurationField("Recent ${DISTANCES.first { it.first == recentDist }.second} time", recentSec, { recentSec = it }, clearText = "Clear", distanceM = recentDist)
                NumberField("Usual km a week lately", weekly, { weekly = it }, Modifier.padding(top = 8.dp))
                Chips(Level.entries, level, { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }) { level = it }
                SwitchRow("Strength sessions", strength, { strength = it }, "Two short sessions a week. They help prevent injury.")
            }
            GoalKind.VOLUME -> {
                SectionTitle("Target")
                NumberField("Total km", targetKm, { targetKm = it })
                DateField("By", end, { end = it })
                NumberField("Usual km a week lately", weekly, { weekly = it }, Modifier.padding(top = 8.dp))
            }
            GoalKind.CONSISTENCY -> {
                SectionTitle("Runs a week")
                Chips((2..6).toList(), runs, { "$it" }) { runs = it }
                Chips(Level.entries, level, { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }) { level = it }
                SwitchRow("Until a date", hasEnd, { hasEnd = it })
                if (hasEnd) DateField("Until", end, { end = it })
            }
            GoalKind.BUILDUP -> {
                SectionTitle("Starting point")
                SwitchRow("Coming back from an injury", injury, { injury = it }, "Starts with a walking week.")
                SectionTitle("Goal")
                Chips(listOf(4, 5, 6), stage, { BuildUp.STAGES[it].name }) { stage = it }
            }
        }
        SectionTitle("Name")
        OutlinedTextField(name, { name = it }, Modifier.testTag("GoalNameField").fillMaxWidth(), colors = app.slothandsteady.ui.components.fieldColors(), shape = app.slothandsteady.ui.components.FieldShape, label = { Text("Goal name (optional)") }, singleLine = true)
        errors.forEach { Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        ButtonRow(Modifier.padding(top = 20.dp)) {
            onCancel?.let { PillButton("Cancel", it, filled = false) }
            PillButton("Save", {
                if (errors.isNotEmpty()) return@PillButton
                val start = (initial?.start ?: today).let { if (initial == null) today else it }
                val n = name.trim()
                onSave(when (kind) {
                    GoalKind.RACE -> RaceGoal(id, role, n.ifEmpty { defaultRaceName(dist, targetSec) }, start, dist, raceDate, targetSec,
                        Fitness(recentSec?.let { Result(recentDist, it, today) }, weeklyKm ?: 0.0, level), strength)
                    GoalKind.VOLUME -> { val km = targetKm.replace(',', '.').toDouble(); VolumeGoal(id, role, n.ifEmpty { "${kmText(km)}\u00A0km by ${Fmt.short(end, today)}" }, start, km, end, weeklyKm ?: 0.0) }
                    GoalKind.CONSISTENCY -> ConsistencyGoal(id, role, n.ifEmpty { "$runs runs a week" }, start, runs, if (hasEnd) end else null, level)
                    GoalKind.BUILDUP -> BuildUpGoal(id, role, n.ifEmpty { "Up to ${BuildUp.STAGES[stage].name.lowercase()}" }, start, injury, stage)
                })
            }, Modifier.weight(1f))
        }
    }
}

fun defaultRaceName(distanceM: Double, targetSec: Int?): String {
    val d = DISTANCES.firstOrNull { it.first == distanceM }?.second?.let { if (it == "Half") "Half marathon" else it } ?: "${kmText(distanceM / 1000)}\u00A0km"
    return if (targetSec != null) "$d under ${hms(targetSec.toDouble())}" else "Finish a $d"
}

/** Running days and long-run day, shared by whichever goal is main. */
@Composable
fun TrainingForm(t: TrainingDays, onChange: (TrainingDays) -> Unit) {
    Text("Running days a week", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    Chips((2..6).toList(), t.perWeek, { "$it" }) { onChange(t.copy(perWeek = it)) }
    Text("Long run on", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    Chips((1..7).toList(), t.longRunDay, { java.time.DayOfWeek.of(it).name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }) { onChange(t.copy(longRunDay = it)) }
}

/** A planned break (holiday) or one added after the fact (illness, injury). */
@Composable
fun BreakForm(initial: Break?, today: LocalDate, onSave: (Break) -> Unit, onDelete: (() -> Unit)?, onCancel: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var start by remember { mutableStateOf(initial?.start ?: today.plusDays(7)) }
    var end by remember { mutableStateOf(initial?.end ?: today.plusDays(10)) }
    var after by remember { mutableStateOf(initial?.kind == BreakKind.AFTER) }
    var mode by remember { mutableStateOf(initial?.mode ?: BreakMode.NO_RUNNING) }
    var reason by remember { mutableStateOf(initial?.reason ?: BreakReason.TRAVEL) }
    Column(Modifier.fillMaxWidth()) {
        SwitchRow("This already happened", after, { after = it; reason = if (it) BreakReason.ILLNESS else BreakReason.TRAVEL }, "For illness or injury you're adding afterwards.")
        if (after) Chips(listOf(BreakReason.ILLNESS, BreakReason.INJURY, BreakReason.OTHER), reason, { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }) { reason = it }
        else Chips(BreakMode.entries, mode, { if (it == BreakMode.NO_RUNNING) "No running" else "Easy runs if possible" }) { mode = it }
        OutlinedTextField(name, { name = it }, Modifier.testTag("BreakNameField").fillMaxWidth().padding(top = 8.dp), label = { Text("Name, like Tokyo or Flu") }, singleLine = true, colors = app.slothandsteady.ui.components.fieldColors(), shape = app.slothandsteady.ui.components.FieldShape)
        DateField("From", start, { start = it; if (end.isBefore(it)) end = it }, Modifier.padding(top = 8.dp))
        DateField("To", end, { end = it; if (start.isAfter(it)) start = it }, Modifier.padding(top = 8.dp))
        onDelete?.let { TextAction("Delete break", it, Modifier.padding(top = 12.dp)) }
        ButtonRow(Modifier.padding(top = 12.dp)) {
            PillButton("Cancel", onCancel, filled = false)
            PillButton("Save", {
                onSave(Break(initial?.id ?: Actions.newId(), name.trim().ifEmpty { if (after) reason.name.lowercase().replaceFirstChar { it.uppercase() } else "Break" },
                    start, end, if (after) BreakMode.NO_RUNNING else mode, if (after) BreakKind.AFTER else BreakKind.PLANNED, if (after) reason else BreakReason.TRAVEL))
            }, Modifier.weight(1f))
        }
    }
}
