package app.slothandsteady.engine

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Trend { ON, BEHIND, AHEAD }

/**
 * A goal at risk (lld/13, D52): [message] says what is wrong in plain words, [suggestion] is one sentence with the
 * proposed value, and [action] is the short button label ("Revise target"); null when there is nothing to tap.
 */
data class AtRisk(val message: String, val suggestion: String?, val action: String? = null)

/** One row of a goal's detail: a plain label, one rounded value, and an optional muted second line (lld/13). */
data class Fact(val label: String, val value: String, val note: String? = null)

/**
 * Where a goal stands against schedule (lld/04-engine.md section 3).
 * [rail] is the stagger-rail position: −1 (far behind) … 0 (on schedule) … +1 (far ahead).
 */
data class Standing(
    val goalId: String,
    val name: String,
    /** The key figure, right-aligned in the lane: predicted time, km done, runs this week. */
    val figure: String,
    /** Always shown beside the rail, so position is never the only signal. */
    val phrase: String,
    /** Secondary context on the right: "49 km in 19 days", "Week 6 of 14". */
    val context: String,
    val rail: Double,
    val trend: Trend,
    val atRisk: AtRisk?,
    /** Rail position at the end of each completed week, oldest first (Progress history). */
    val history: List<Double>,
    val reached: Boolean = false,
    /** At most three rows for the goal detail, each with one rounded value (D50). */
    val facts: List<Fact> = emptyList(),
    /** False before the goal's start date: the phrase then says when it starts, in neutral ink. */
    val started: Boolean = true,
    /** The goal's lap of the looped track (D62); set for every goal by [Standings.of]. */
    val lap: Lap? = null,
)

object Standings {
    /** km to one decimal (so logging 4.2 km visibly adds 4.2), or whole thousands with a separator. */
    private fun fmtKm(km: Double) = if (km >= 1000) String.format(Locale.ENGLISH, "%,d", km.roundToInt()) else kmText(Math.round(km * 10) / 10.0)
    /** "On schedule", "3 days behind", or "7 weeks behind" once it's two weeks or more. */
    fun behindText(days: Double): String = when {
        abs(days) < 1.5 -> "On schedule"
        -days < 14 -> "${(-days).roundToInt()}\u00A0days behind"
        else -> "${(-days / 7).roundToInt()}\u00A0weeks behind"
    }

    private fun trendOf(rail: Double, on: Double) = when { rail > on -> Trend.AHEAD; rail < -on -> Trend.BEHIND; else -> Trend.ON }

    private val DAY = java.time.format.DateTimeFormatter.ofPattern("EEE d\u00A0MMM", Locale.ENGLISH)

    /** "Sun 21 Mar", with the year only when it isn't this year (D52). */
    fun dayText(d: LocalDate, today: LocalDate): String = DAY.format(d) + if (d.year != today.year) " ${d.year}" else ""

    /** "8 weeks away", "in 5 days", "tomorrow", "today". */
    fun awayText(d: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, d)
        return when {
            days == 0L -> "today"
            days == 1L -> "tomorrow"
            days < 14 -> "in $days\u00A0days"
            else -> "${days / 7}\u00A0weeks away"
        }
    }

    /** A predicted race time to the minute ("1:56"), or minutes under an hour ("25 min"); results keep seconds. */
    fun predictedText(sec: Double): String {
        val m = Math.round(sec / 60).toInt()
        return if (m >= 60) "${m / 60}:${(m % 60).toString().padStart(2, '0')}" else "$m\u00A0min"
    }

    /** "1 min over target", "on target", "3 min under target". */
    fun targetGapText(predictedSec: Double, targetSec: Int): String {
        val gap = Math.round((predictedSec - targetSec) / 60).toInt()
        return when {
            gap == 0 -> "on target"
            gap > 0 -> "$gap\u00A0min over target"
            else -> "${-gap}\u00A0min under target"
        }
    }

    /** Goal-level km: whole km for goals of 100 km or more (no false precision), one decimal for small goals. */
    private fun goalKm(km: Double, target: Double) = if (target >= 100) fmtKm(Math.round(km).toDouble()) else fmtKm(km)

    /** "Starts Mon 14 Dec": the phrase for any goal that hasn't begun. */
    fun startsText(start: LocalDate): String = "Starts ${DAY.format(start)}"

    fun of(goal: Goal, state: State, plan: Plan, built: Engine.Built, today: LocalDate): Standing = when (goal) {
        is RaceGoal -> race(goal, plan, built, today)
        is BuildUpGoal -> buildUp(goal, plan, built, today)
        is VolumeGoal -> volume(goal, state, plan, today)
        is ConsistencyGoal -> consistency(goal, state, plan, today)
    }.copy(lap = Digest.lap(goal, today)).let { s ->
        // Before its start date a goal can't be ahead, behind or at risk: say when it starts, marker centred.
        if (today.isBefore(goal.start)) s.copy(phrase = startsText(goal.start), rail = 0.0, trend = Trend.ON, atRisk = null, history = emptyList(), started = false) else s
    }

    // ---------- race ----------

    private fun race(goal: RaceGoal, plan: Plan, built: Engine.Built, today: LocalDate): Standing {
        val predicted = Paces.raceMinutes(plan.vdot, goal.distanceM) * 60
        val week = plan.weekOf(today)
        val c = week?.index ?: if (today.isBefore(goal.start)) 1 else plan.weeks.size
        val p = built.pointer[c] ?: c.toDouble()
        val inTaper = c > built.lastBuild
        val days = if (inTaper) 0.0 else ((p - c) * 7).coerceAtMost(0.0)
        val rail = (days / 14).coerceIn(-1.0, 1.0)
        val phrase = behindText(days)
        val history = plan.weeks.filter { it.monday.plusDays(6).isBefore(today) }.map { w ->
            if (w.index > built.lastBuild) 0.0 else (((built.pointer[w.index + 1] ?: w.index + 1.0) - (w.index + 1)) * 7 / 14).coerceIn(-1.0, 0.0)
        }
        val raceDone = !today.isBefore(goal.raceDate)
        val context = when {
            raceDone -> "Race day ${if (today == goal.raceDate) "is today" else "has passed"}"
            today.isBefore(goal.start) -> "Race day ${DAY.format(goal.raceDate)}"
            else -> "Week $c\u00A0of ${plan.weeks.size}"
        }

        var atRisk: AtRisk? = null
        if (!raceDone) {
            val monthsLeft = ChronoUnit.DAYS.between(today, goal.raceDate) / 30.4
            val projected = plan.vdot + min(4.0, 0.5 * monthsLeft)
            val projectedSec = Paces.raceMinutes(projected, goal.distanceM) * 60
            val target = goal.targetSec
            if (target != null && projectedSec > target + 30) {
                atRisk = AtRisk(
                    "Your fitness projects about ${predictedText(projectedSec)} on race day. ${predictedText(target.toDouble())} needs more than the weeks left can safely build.",
                    "A realistic target now is ${predictedText(roundTo(projectedSec, 60))}.",
                    "Revise target",
                )
            }
            if (!inTaper && p + 1.25 * (built.lastBuild - c) < built.lastBuild - 0.5) {
                atRisk = AtRisk("The plan is too far behind to catch up before the taper.",
                    "Move the race later, or make it a \"just finish\" goal.", "Change goal")
            }
        }
        val facts = buildList {
            if (!raceDone) add(Fact("If you raced today", predictedText(predicted),
                goal.targetSec?.let { targetGapText(predicted, it) } ?: "just finish"))
            add(Fact("Race day", dayText(goal.raceDate, today), if (raceDone) null else awayText(goal.raceDate, today)))
            if (!today.isBefore(goal.start) && !raceDone) add(Fact("Plan", "Week $c\u00A0of ${plan.weeks.size}", if (inTaper) "taper" else null))
        }
        return Standing(goal.id, goal.name, hms(predicted), phrase, context, rail, trendOf(rail, 0.1), atRisk, history, raceDone, facts)
    }

    private fun roundTo(sec: Double, step: Int) = (Math.ceil(sec / step) * step)

    // ---------- build-up ----------

    private fun buildUp(goal: BuildUpGoal, plan: Plan, built: Engine.Built, today: LocalDate): Standing {
        val first = if (goal.fromInjury) 0 else 1
        val final = goal.targetStage.coerceIn(1, BuildUp.STAGES.lastIndex)
        val c = plan.weekOf(today)?.index ?: 1
        val stage = (built.pointer[c] ?: first.toDouble()).toInt()
        val nominal = min(first + (c - 1), final)
        val days = ((stage - nominal) * 7.0).coerceAtMost(0.0)
        val rail = (days / 14).coerceIn(-1.0, 1.0)
        val phrase = when {
            built.stageReached -> "Goal reached"
            else -> behindText(days)
        }
        val history = plan.weeks.filter { it.monday.plusDays(6).isBefore(today) }.map { w ->
            val s = (built.pointer[w.index + 1] ?: w.template.toDouble())
            ((s - min(first + w.index, final)) * 7 / 14).coerceIn(-1.0, 0.0)
        }
        val atRisk = if (built.failedChecks >= 3) AtRisk(
            "Three readiness checks in a row didn't pass. Progress is paused; a physio can help find out why.", null) else null
        val facts = listOf(Fact("Stage", "$stage\u00A0of $final", BuildUp.STAGES[stage].name),
            Fact("Goal", BuildUp.STAGES[final].name))
        return Standing(goal.id, goal.name, "Stage $stage\u00A0of $final", phrase, BuildUp.STAGES[stage].name, rail,
            trendOf(rail, 0.1), atRisk, history, built.stageReached, facts)
    }

    // ---------- volume ----------

    /** Days in [from, to] not on a planned break: only these are expected to carry running. */
    fun availableDays(state: State, from: LocalDate, to: LocalDate): Long {
        if (to.isBefore(from)) return 0
        var n = 0L
        var d = from
        while (!d.isAfter(to)) {
            if (state.breaks.none { it.kind == BreakKind.PLANNED && it.mode == BreakMode.NO_RUNNING && it.covers(d) }) n++
            d = d.plusDays(1)
        }
        return n
    }

    fun kmDone(state: State, plan: Plan, from: LocalDate, to: LocalDate, today: LocalDate = to.plusDays(1)): Double {
        var km = 0.0
        var d = from
        while (!d.isAfter(to)) { km += Engine.kmOn(plan.day(d), state.log[d], today); d = d.plusDays(1) }
        return km
    }

    /** Average weekly km over the four weeks before [monday], or the goal's baseline if there's no history. */
    fun recentWeekly(goal: VolumeGoal, state: State, monday: LocalDate): Double {
        val from = monday.minusWeeks(4)
        val logged = state.log.filterKeys { !it.isBefore(from) && it.isBefore(monday) }.values.sumOf { if (it.status == Status.DONE) it.km ?: 0.0 else 0.0 }
        return max(goal.weeklyKm, logged / 4)
    }

    /** The most a week may ask for: recent average + 10% (lld/04-engine.md section 3). */
    fun safeWeekly(goal: VolumeGoal, state: State, monday: LocalDate) = max(10.0, recentWeekly(goal, state, monday) * 1.10)

    fun requiredWeekly(goal: VolumeGoal, state: State, doneSoFar: Double, monday: LocalDate): Double {
        val left = availableDays(state, maxOf(monday, goal.start), goal.end)
        if (left <= 0) return 0.0
        return max(0.0, goal.targetKm - doneSoFar) / (left / 7.0)
    }

    private fun volume(goal: VolumeGoal, state: State, plan: Plan, today: LocalDate): Standing {
        val until = minOf(today, goal.end)
        val done = if (until.isBefore(goal.start)) 0.0 else kmDone(state, plan, goal.start, until, today)
        val total = availableDays(state, goal.start, goal.end).coerceAtLeast(1)
        // expected by the end of yesterday: today's run may still happen
        val elapsed = availableDays(state, goal.start, minOf(today.minusDays(1), goal.end))
        val expected = goal.targetKm * elapsed / total
        val delta = done - expected
        val rail = (delta / (0.10 * goal.targetKm)).coerceIn(-1.0, 1.0)
        val tolerance = max(1.0, goal.targetKm * 0.005)
        val phrase = when {
            done >= goal.targetKm -> "Goal reached"
            abs(delta) < tolerance -> "On schedule"
            delta > 0 -> "${goalKm(delta, goal.targetKm)}\u00A0km ahead"
            else -> "${goalKm(-delta, goal.targetKm)}\u00A0km behind"
        }
        val daysLeft = ChronoUnit.DAYS.between(maxOf(today, goal.start), goal.end) + 1   // counted from the start, not before it
        val left = max(0.0, goal.targetKm - done)
        val monday = Engine.mondayOf(today)
        val required = requiredWeekly(goal, state, done, monday)
        val cap = safeWeekly(goal, state, monday)
        val context = when {
            today.isAfter(goal.end) -> "Finished at ${fmtKm(done)}\u00A0km"
            done >= goal.targetKm -> "Target reached"
            else -> "${fmtKm(left)}\u00A0km in $daysLeft\u00A0days, ${fmtKm(required)}\u00A0km a week"
        }
        val atRisk = if (!today.isAfter(goal.end) && done < goal.targetKm && required > cap * 1.05) {
            val weeksLeft = availableDays(state, today, goal.end) / 7.0
            AtRisk("Finishing needs about ${fmtKm(Math.round(required).toDouble())}\u00A0km a week. More than ${fmtKm(Math.round(cap).toDouble())}\u00A0km a week risks injury.",
                "A safe target now is ${fmtKm(roundHalf(done + cap * weeksLeft))}\u00A0km.", "Revise target")
        } else null
        val history = generateSequence(Engine.mondayOf(goal.start)) { it.plusWeeks(1) }
            .takeWhile { it.plusDays(6).isBefore(minOf(today, goal.end.plusDays(1))) }.map { m ->
                val end = m.plusDays(6)
                val d = kmDone(state, plan, goal.start, end)
                val e = goal.targetKm * availableDays(state, goal.start, end) / total
                ((d - e) / (0.10 * goal.targetKm)).coerceIn(-1.0, 1.0)
            }.toList()
        val facts = buildList {
            add(Fact("Done", "${goalKm(done, goal.targetKm)}\u00A0of ${fmtKm(goal.targetKm)}\u00A0km"))
            if (!today.isAfter(goal.end) && done < goal.targetKm) {
                add(Fact("To finish", "${fmtKm(Math.round(required).toDouble())}\u00A0km a week"))
                add(Fact("Left", "$daysLeft\u00A0days", "until ${dayText(goal.end, today)}"))
            }
        }
        return Standing(goal.id, goal.name, "${goalKm(done, goal.targetKm)}\u00A0km", phrase, context, rail, trendOf(rail, 0.05), atRisk, history, done >= goal.targetKm, facts)
    }

    // ---------- consistency ----------

    private fun ran(state: State, plan: Plan, d: LocalDate, today: LocalDate): Boolean {
        val e = state.log[d]
        if (e != null) return e.status == Status.DONE
        val day = plan.day(d) ?: return false
        // an unmarked past run day of the main plan counts as run (Sub4's rule)
        return d.isBefore(today) && day.session.isRun && day.brk == null
    }

    /** Runs a week asks for, shrunk in proportion to planned break days (a pause, not a miss). */
    private fun target(goal: ConsistencyGoal, state: State, monday: LocalDate): Int =
        (goal.runsPerWeek * availableDays(state, monday, monday.plusDays(6)) / 7.0).roundToInt()

    private fun consistency(goal: ConsistencyGoal, state: State, plan: Plan, today: LocalDate): Standing {
        val monday = Engine.mondayOf(today)
        val r = target(goal, state, monday)
        val done = (0..6).map { monday.plusDays(it.toLong()) }.filter { !it.isAfter(today) && !it.isBefore(goal.start) }.count { ran(state, plan, it, today) }
        val passed = ChronoUnit.DAYS.between(monday, today).toInt()                   // whole days before today
        val expected = (r * passed / 7.0).toInt()
        val delta = done - expected
        val rail = if (goal.runsPerWeek == 0) 0.0 else (delta.toDouble() / goal.runsPerWeek).coerceIn(-1.0, 1.0)
        val phrase = when {
            r == 0 -> "Paused for the break"
            delta == 0 -> "On schedule"
            delta > 0 -> "$delta ${if (delta == 1) "run" else "runs"} ahead"
            else -> "${-delta} ${if (delta == -1) "run" else "runs"} behind"
        }
        val pastWeeks = generateSequence(Engine.mondayOf(goal.start)) { it.plusWeeks(1) }.takeWhile { it.isBefore(monday) }.toList()
        val history = pastWeeks.map { m ->
            val t = target(goal, state, m)
            val d = (0..6).map { m.plusDays(it.toLong()) }.filter { !it.isBefore(goal.start) }.count { ran(state, plan, it, today) }
            if (goal.runsPerWeek == 0) 0.0 else ((d - t).toDouble() / goal.runsPerWeek).coerceIn(-1.0, 1.0)
        }
        val met = pastWeeks.count { m ->
            val t = target(goal, state, m)
            (0..6).map { m.plusDays(it.toLong()) }.filter { !it.isBefore(goal.start) }.count { ran(state, plan, it, today) } >= t
        }
        val left = max(0, r - done)
        val context = if (today.isBefore(goal.start)) "${goal.runsPerWeek}\u00A0runs a week"
            else if (pastWeeks.isEmpty()) (if (left == 0) "Week done" else "$left ${if (left == 1) "run" else "runs"} left this week")
            else "$met\u00A0of ${pastWeeks.size}\u00A0weeks met"
        val daysLeftInWeek = 6 - ChronoUnit.DAYS.between(monday, today).toInt()
        val facts = buildList {
            add(Fact("This week", "$done\u00A0of $r\u00A0runs", when (daysLeftInWeek) { 0 -> "last day"; 1 -> "1\u00A0day left"; else -> "$daysLeftInWeek\u00A0days left" }))
            if (pastWeeks.isNotEmpty()) add(Fact("Weeks met", "$met\u00A0of ${pastWeeks.size}"))
        }
        return Standing(goal.id, goal.name, "$done / $r", phrase, context, rail, trendOf(rail, 0.01), null, history, facts = facts)
    }
}
