package app.slothandsteady.ui.goal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.slothandsteady.ui.components.LoopTrack
import app.slothandsteady.ui.components.LoopLane
import app.slothandsteady.ui.components.LoopInfield
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.State
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.GoalPhrase
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.ScreenTitle
import app.slothandsteady.ui.components.SectionTitle
import app.slothandsteady.ui.components.StaggerChart
import app.slothandsteady.ui.theme.Sloth
import java.time.LocalDate

/**
 * The Goals tab (was Progress, D50): one overview picture of every goal, a row per goal into its detail, and last
 * week in a few plain lines (the weekly-review moment). [selected] highlights the open goal in two-pane layouts.
 */
@Composable
fun GoalsScreen(plan: Plan, state: State, today: LocalDate, onOpen: (String) -> Unit, selected: String? = null) {
    Column(Modifier.testTag("GoalsScreen").fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        ScreenTitle("Goals")
        // every goal on one oval, a lane each, inner lane the main goal; each lane's flag is where that goal should be today (D62)
        val onLoop = plan.standings.take(3)
        if (onLoop.isNotEmpty()) {
            val good = plan.standings.count { it.atRisk == null && (it.reached || it.trend != app.slothandsteady.engine.Trend.BEHIND) }
            LoopTrack(onLoop.mapIndexed { i, s -> LoopLane(i + 1, s.lap?.at ?: 0.0, s.rail) },
                onLoop.mapIndexed { i, s -> "Lane ${i + 1}, ${s.name}: ${s.phrase}" }.joinToString(". "), Modifier.padding(horizontal = 10.dp)) {
                LoopInfield("$good of ${plan.standings.size}", "going well")
            }
            Text("Each lane is one goal's whole plan; its flag is where that goal should be today.",
                Modifier.padding(start = 22.dp, end = 22.dp, bottom = 14.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        plan.standings.forEachIndexed { i, s ->
            LaneRow("${i + 1}", Modifier.clickable(onClickLabel = "Open details") { onOpen(s.goalId) }, tag = "GoalRow-${i + 1}",
                background = if (s.goalId == selected) Sloth.colors.infield else Color.Transparent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
                        GoalPhrase(s, Modifier.padding(top = 2.dp))
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LaneEnd()
        LastWeek(plan, state, today)
        Spacer(Modifier.height(24.dp))
    }
}

/** "3 of 4 runs · 21 km", the break if there was one, and what's next. Nothing when there's no finished week yet. */
@Composable
internal fun LastWeek(plan: Plan, state: State, today: LocalDate) {
    val week = plan.weekOf(today.minusDays(7)) ?: return
    val runs = week.days.filter { it.original.isRun && it.brk == null }
    val ran = runs.count { Engine.counts(it) }
    val km = week.days.sumOf { Engine.kmOn(it, state.log[it.date], today) }
    val brk = week.days.mapNotNull { it.brk }.distinct()
    val next = plan.milestones.firstOrNull { !it.done && !it.date.isBefore(today) }
    Column(Modifier.testTag("LastWeek").padding(horizontal = 22.dp)) {
        SectionTitle("Last week")
        val ink = MaterialTheme.colorScheme.onSurface
        Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$ran of ${runs.size}") }
            append(" runs · ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("${kmText(Math.round(km).toDouble())} km") }
        }, style = MaterialTheme.typography.bodyLarge, color = ink)
        brk.forEach { b ->
            val days = week.days.count { it.brk == b }
            Text("${b.name}, $days ${if (days == 1) "day" else "days"}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = ink)
        }
        next?.let { Text("Next: ${it.label}, ${Fmt.date(it.date, today)}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = ink) }
    }
}
