package app.slothandsteady.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Digest
import app.slothandsteady.engine.Fact
import app.slothandsteady.engine.LapKind
import app.slothandsteady.engine.Ledger
import app.slothandsteady.engine.LastRun
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Session
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Standing
import app.slothandsteady.engine.Standings
import app.slothandsteady.engine.kmText
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.GoalPhrase
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.LoopInfield
import app.slothandsteady.ui.components.LoopLane
import app.slothandsteady.ui.components.LoopTrack
import app.slothandsteady.engine.Strength
import app.slothandsteady.ui.theme.bib
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

private val DOW = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

/**
 * The only goal, on Today (D62): its name, the looped track with the countdown in the infield, its phrase, and three
 * facts: the key figure, the next milestone and the next long run. The lane opens the goal's detail.
 */
@Composable
fun OneGoalLane(s: Standing, plan: Plan, today: LocalDate, onClick: () -> Unit) {
    val lap = s.lap
    LaneRow("1", Modifier.clickable(onClickLabel = "Open details", onClick = onClick), tag = "GoalLane-1") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (lap != null) {
                val c = lap.countdown(today)
                val sub = if (lap.kind == LapKind.MONTH || c.figure == "Today" || c.figure == "Done") null else Fmt.date(lap.end, today)
                LoopTrack(listOf(LoopLane(1, lap.at, s.rail)), "Lane 1: ${s.phrase}. ${c.figure} ${c.words}.", Modifier.padding(top = 4.dp),
                    finishLabel = finishLabel(lap.kind)) { LoopInfield(c.figure, c.words, sub) }
            }
            GoalPhrase(s, Modifier.padding(top = 2.dp))
            val facts = todayFacts(s, plan, today)
            if (facts.isNotEmpty()) FactStrip(facts)
        }
    }
}

internal fun finishLabel(kind: LapKind) = when (kind) { LapKind.RACE -> "Race day"; LapKind.END -> "End date"; LapKind.MONTH -> null }

/** Up to three facts: the goal's key figure, its next milestone, the next long run; the goal's own facts fill any gap. */
internal fun todayFacts(s: Standing, plan: Plan, today: LocalDate): List<Fact> {
    val key = s.facts.firstOrNull()?.let { Fact(shortLabel(it.label), it.value) }
    val milestone = Digest.nextMilestone(plan, today)?.takeIf { plan.goal?.id == s.goalId }?.let { Fact(Standings.awayText(it.date, today), it.label) }
    val long = Digest.nextLongRun(plan, today)?.takeIf { plan.goal?.id == s.goalId }?.let {
        Fact("long run ${if (it.date == today) "today" else if (it.date.isBefore(today.plusDays(7))) DOW.format(it.date) else Fmt.date(it.date, today)}",
            "${kmText(it.session.km)} km")
    }
    val rest = s.facts.drop(1).map { Fact(shortLabel(it.label), it.value) }
    return (listOfNotNull(key, milestone, long) + rest).distinctBy { it.value }.take(3)
}

private fun shortLabel(l: String) = when (l) {
    "If you raced today" -> "predicted"
    "Race day" -> "race day"
    "Plan" -> "plan"
    else -> l.lowercase()
}

/** Facts side by side, each a bold value over a small label, split by 1 dp lines; they wrap to rows at large text. */
@Composable
private fun FactStrip(facts: List<Fact>) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.testTag("GoalFacts").padding(top = 12.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 10.dp)) {
            facts.forEachIndexed { i, f ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(line))
                Column(Modifier.weight(1f).padding(start = if (i > 0) 12.dp else 0.dp, end = 6.dp)) {
                    Text(f.value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(f.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/* ---------- the rows under the lanes: Tomorrow, This week, Last run ---------- */

/** A label column and its content, between painted lane lines (D62). The label column widens with the font. */
@Composable
fun InfoRow(label: String, title: String, sub: String?, tag: String, onClick: (() -> Unit)? = null) {
    val w = (96f * max(1f, LocalDensity.current.fontScale).pow(0.7f)).dp
    Row(Modifier.testTag(tag).fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 22.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.width(w).padding(top = 1.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!sub.isNullOrEmpty()) Text(sub, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tomorrow's session and its figures: distance (when the title doesn't say it), pace, time. */
internal fun sessionLine(s: Session, plan: Plan): String {
    if (s.type == SessionType.STRENGTH) return s.detail.substringBefore(". ").removeSuffix(".")
    if (s.type == SessionType.REST || s.type == SessionType.BREAK) return s.detail
    val km = s.km.takeIf { it > 0 && !s.title.contains(kmText(it)) }?.let { "${kmText(it)} km" }
    // the short pace ("6:24–7:02 /km"); an effort without a figure in words ("Hard, even splits")
    val pace = plan.paceShort(s).ifEmpty { plan.paceFor(s) }.takeIf { it.isNotEmpty() }
    val min = plan.minutesFor(s).takeIf { it > 0 && s.minutes == 0 && s.km > 0 }?.let { "≈$it min" }
    return listOfNotNull(km, pace, min).joinToString(" · ")
}

/** "1 of 4 runs · 6.5 of 22 km". */
internal fun ledgerLine(l: Ledger) =
    "${l.runsDone} of ${l.runsPlanned} ${if (l.runsPlanned == 1) "run" else "runs"} · ${kmText(l.kmDone)} of ${kmText(l.kmPlanned)} km"

/** What is left this week, in words: "Two easy runs and the long run to go"; "Week done" when nothing is. */
internal fun toGoLine(l: Ledger): String {
    if (l.toGo.isEmpty()) return if (l.runsDone >= l.runsPlanned) "Week done" else "Nothing more planned this week"
    val easy = l.toGo.count { it.session.type in setOf(SessionType.EASY, SessionType.WALK, SessionType.RUN_WALK) }
    val parts = buildList {
        if (easy > 0) add("${count(easy)} easy ${if (easy == 1) "run" else "runs"}")
        l.toGo.filter { it.session.type == SessionType.QUALITY || it.session.type == SessionType.TIME_TRIAL }.forEach { add("the ${Digest.hardWord(it.session)}") }
        if (l.toGo.any { it.session.type == SessionType.LONG }) add("the long run")
        if (l.toGo.any { it.session.type == SessionType.RACE }) add("the race")
    }
    val text = when (parts.size) { 1 -> parts[0]; else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last() }
    return text.replaceFirstChar { it.uppercase() } + " to go"
}

private fun count(n: Int) = listOf("no", "one", "two", "three", "four", "five", "six", "seven").getOrElse(n) { "$n" }

/** "Sat · Easy 4.5 km · 6:31 /km", with today and yesterday named. */
internal fun lastRunLine(r: LastRun, today: LocalDate): String {
    val day = when (r.date) { today -> "Today"; today.minusDays(1) -> "Yesterday"; else -> DOW.format(r.date) }
    val pace = r.secPerKm?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')} /km" }
    return listOfNotNull(day, "${r.title} ${kmText(r.km)} km", pace).joinToString(" · ")
}

/** The rows under the goal lanes (D62). Last run only once there is one. */
@Composable
fun TodayRows(plan: Plan, state: app.slothandsteady.engine.State, today: LocalDate, onOpen: (Day) -> Unit) {
    plan.day(today.plusDays(1))?.let { t ->
        InfoRow("Tomorrow", t.session.title, sessionLine(t.session, plan).ifEmpty { null }, "TomorrowRow") { onOpen(t) }
        LaneEnd()
    }
    Digest.ledger(state, plan, today)?.takeIf { it.runsPlanned > 0 }?.let { l ->
        InfoRow("This week", ledgerLine(l), toGoLine(l), "ThisWeekRow")
        LaneEnd()
    }
    Digest.lastRun(state, plan, today)?.let { r ->
        InfoRow("Last run", lastRunLine(r, today), if (r.imported) "From your watch" else null, "LastRunRow")
        LaneEnd()
    }
}

/* ---------- strength in the NOW lane ---------- */

/** The routine, one exercise a row with its sets on the right, between infield lines; then the coaching line. */
@Composable
fun StrengthRoutine(s: Session) {
    val rows = s.strength?.let { Strength.rows(it) }.orEmpty()
    if (rows.isEmpty()) return
    val x = app.slothandsteady.ui.theme.Sloth.colors
    val stacked = LocalDensity.current.fontScale >= 1.5f
    Column(Modifier.testTag("StrengthRoutine").padding(top = 12.dp)) {
        rows.forEach { (name, sets) ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(x.infieldLine))
            // at large text the sets go under the name, so names never break mid-word
            if (stacked) Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(sets.replace(' ', ' '), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            } else Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(sets.replace(' ', ' '), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(x.infieldLine))
    }
}

/** "≈40 min   7 exercises" for a strength session, from its detail ("About 40 min. …") and its routine. */
internal fun strengthFigures(s: Session): List<String> {
    val n = s.strength?.let { Strength.rows(it).size } ?: 0
    val min = Regex("""(\d+)(–\d+)?\s*min""").find(s.detail)?.value?.replace(" ", " ")
    val parts = listOfNotNull(min?.let { "≈$it" }, n.takeIf { it > 0 }?.let { "$it exercises" })
    return parts
}

/** The coaching line after the routine: the detail without its time ("Leave two reps in the tank."). */
internal fun strengthCoaching(s: Session): String? =
    s.detail.split(". ").map { it.trim().removeSuffix(".") }.filter { it.isNotEmpty() && !Regex("""\d+\s*min""").containsMatchIn(it) }
        .joinToString(". ").takeIf { it.isNotEmpty() }?.plus(".")
