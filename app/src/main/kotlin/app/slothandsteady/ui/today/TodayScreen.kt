package app.slothandsteady.ui.today

import app.slothandsteady.ui.theme.bib

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.GoalLane
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.components.SlothMark
import app.slothandsteady.ui.day.DaySheet
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.ui.platform.testTag

@Composable
fun TodayScreen(model: AppModel, plan: Plan, state: State, today: LocalDate, snackbar: SnackbarHostState, onOpenGoal: (String) -> Unit = {}, onOpenGuide: () -> Unit = {}) {
    var sheet by remember { mutableStateOf<Day?>(null) }
    // the How to run it sheet (D64)
    var howTo by remember { mutableStateOf<Day?>(null) }
    val scope = rememberCoroutineScope()
    val day = plan.day(today)
    val week = plan.weekOf(today)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(Modifier.testTag("TodayScreen").fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        TopBar(today)
        NowLane(day, plan, onOpen = { sheet = it },
            onDone = { d -> if (!d.done) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); model.update { Actions.toggleDone(it, d.date) }; if (d.session.readinessCheck && !d.done) sheet = d },
            onSkip = { d -> model.update { Actions.setStatus(it, d.date, if (d.skipped) null else Status.SKIPPED) } }, today = today,
            onHowTo = { howTo = it })
        // one goal: its lane carries the looped track and three facts (D62); more goals: name, rail, phrase (D50)
        if (plan.standings.size == 1) plan.standings[0].let { s -> OneGoalLane(s, plan, today) { onOpenGoal(s.goalId) } }
        else plan.standings.forEachIndexed { i, s -> GoalLane(i + 1, s, onClick = { onOpenGoal(s.goalId) }) }
        LaneEnd()
        // then Tomorrow with its figures, This week in words, and the last run (D62)
        TodayRows(plan, state, today) { sheet = it }
    }
    sheet?.let { d -> DaySheet(d, plan, model, today, onDismiss = { sheet = null }, onGuide = onOpenGuide) { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
    howTo?.let { d -> app.slothandsteady.ui.learn.HowToRunSheet(d.session, d.date, plan, today, onDismiss = { howTo = null }, onGuide = onOpenGuide) }
}

@Composable
fun TopBar(today: LocalDate) {
    Row(Modifier.testTag("TopBar").fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        SlothMark(34.dp)
        Spacer(Modifier.width(10.dp))
        Text("Sloth and Steady", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(Fmt.date(today, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NowLane(day: Day?, plan: Plan, onOpen: (Day) -> Unit, onDone: (Day) -> Unit, onSkip: (Day) -> Unit, today: LocalDate = LocalDate.now(),
            onHowTo: ((Day) -> Unit)? = null) {
    // today sits on the infield (D51); the NOW label is green, Done stays clay (act now)
    val x = app.slothandsteady.ui.theme.Sloth.colors
    LaneRow("NOW", if (day != null) Modifier.clickable { onOpen(day) } else Modifier, tag = "NowLane", gutterColor = x.good, background = x.infield,
        // centred like the widget (D55), except in a strength day's tall lane, where NOW stays beside the title
        gutterCentered = day?.session?.let { it.type == SessionType.STRENGTH && it.strength != null } != true) {
        Column {
            if (day == null) {
                Text(when {
                    plan.weeks.isEmpty() -> "No plan yet"
                    plan.goal != null && today.isBefore(plan.goal!!.start) -> "Plan starts ${app.slothandsteady.ui.Fmt.date(plan.goal!!.start, today)}"
                    else -> "Nothing planned today"
                }, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                return@Column
            }
            val s = day.session
            // No label above the title (craft floor); the session's figures sit in one bold row beneath it.
            Text(s.title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
            val minutes = plan.minutesFor(s)
            val figures = if (s.type == SessionType.STRENGTH) strengthFigures(s) else listOfNotNull(
                plan.paceShort(s).takeIf { it.isNotEmpty() },
                s.km.takeIf { it > 0 }?.let { "${kmText(it)}\u00A0km" },
                minutes.takeIf { it > 0 }?.let { if (s.minutes > 0) "$it\u00A0min" else "≈$it\u00A0min" },
            )
            // Figures are separated by space, not dots, and each figure's own spaces are non-breaking, so at large
            // font sizes lines break only between whole figures. One Text (not a FlowRow): the lane measures its
            // height intrinsically, and a FlowRow under-reports a wrapped height, which crushed the buttons at 1.3×.
            if (figures.isNotEmpty()) Text(figures.joinToString("   ") { it.replace(' ', '\u00A0') }, Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.titleLarge.bib(), color = MaterialTheme.colorScheme.onSurface)
            // efforts without a pace figure ("Hard uphill effort") say so in words
            plan.paceFor(s).takeIf { it.isNotEmpty() && plan.paceShort(s).isEmpty() }?.let {
                Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = x.infieldMuted)
            }
            // an optional session on a break day says whose break it is (lld/06: "On break · Tokyo", optional easy run)
            day.brk?.takeIf { s.type != SessionType.BREAK }?.let {
                Text("On break · ${it.name}", Modifier.testTag("BreakLine").padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium,
                    color = x.infieldMuted)
            }
            if (s.detail.isNotEmpty() && s.type in setOf(SessionType.REST, SessionType.BREAK)) {
                Text(s.detail, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = x.infieldMuted)
            }
            // a rest day says why, in one line from the sessions around it (D62)
            if (day.date == today) app.slothandsteady.engine.Digest.restReason(plan, today)?.let {
                Text(it, Modifier.testTag("RestReason").padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge, color = x.infieldMuted)
            }
            // a strength day carries its routine, so it can be followed from Today (D62)
            if (s.type == SessionType.STRENGTH && s.strength != null) {
                StrengthRoutine(s)
                strengthCoaching(s)?.let { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = x.infieldMuted) }
            }
            // what this session is and how to run it (D64): a text action, left-aligned with the title
            if (onHowTo != null && s.actionable) app.slothandsteady.ui.learn.HowToRunAction(s, { onHowTo(day) },
                Modifier.padding(top = 4.dp).offset(x = (-8).dp))
            if (s.actionable) {
                app.slothandsteady.ui.components.ButtonRow(Modifier.padding(top = if (onHowTo != null && app.slothandsteady.engine.Guide.kindOf(s) != null) 4.dp else 16.dp)) {
                    when {
                        day.done -> { PillButton("Done", { onDone(day) }, Modifier.weight(1f), done = true); PillButton("Undo", { onDone(day) }, filled = false) }
                        day.skipped -> { PillButton("Skipped", { onSkip(day) }, Modifier.weight(1f), filled = false, tag = "SkipButton"); PillButton("Undo", { onSkip(day) }, filled = false) }
                        else -> { PillButton("Done", { onDone(day) }, Modifier.weight(1f)); PillButton("Skip", { onSkip(day) }, filled = false) }
                    }
                }
            }
        }
    }
}
