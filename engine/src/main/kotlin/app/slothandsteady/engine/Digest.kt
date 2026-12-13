package app.slothandsteady.engine

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * One lap of the looped track (D62): a goal's whole plan, from its start to its end. [at] is where the calendar is
 * today, 0 (start) to 1 (end); the marker sits ahead of or behind that line by the goal's rail value. A goal with no
 * end date laps the current month. [weeks] is how many week marks the lap carries (0 for a month lap).
 */
data class Lap(val at: Double, val start: LocalDate, val end: LocalDate, val weeks: Int, val kind: LapKind) {
    /** The infield's words: a figure and what it counts down to ("9", "weeks to race day"). */
    fun countdown(today: LocalDate): Countdown {
        val days = ChronoUnit.DAYS.between(today, end)
        val to = when (kind) { LapKind.RACE -> "race day"; LapKind.END -> "the end date"; LapKind.MONTH -> "month end" }
        return when {
            days < 0 -> Countdown("Done", if (kind == LapKind.RACE) "race day has passed" else "the goal has ended")
            days == 0L -> Countdown("Today", if (kind == LapKind.RACE) "is race day" else "is the last day")
            days == 1L -> Countdown("1", "day to $to")
            days < 14 -> Countdown("$days", "days to $to")
            else -> Countdown("${(days / 7.0).roundToInt()}", "weeks to $to")
        }
    }
}

enum class LapKind { RACE, END, MONTH }

data class Countdown(val figure: String, val words: String)

/** This week in words (D62): "1 of 4 runs · 6.5 of 22 km", and the runs still to come. */
data class Ledger(val runsDone: Int, val runsPlanned: Int, val kmDone: Double, val kmPlanned: Double, val toGo: List<Day>)

/** The latest run logged or imported, for Today's "Last run" row; [secPerKm] when a time was logged. */
data class LastRun(val date: LocalDate, val title: String, val km: Double, val secPerKm: Int?, val imported: Boolean)

/** The small summaries the one-goal screens carry (D62). Pure functions of the plan, the log and the date. */
object Digest {

    fun lap(goal: Goal, today: LocalDate): Lap {
        val (start, end, kind) = when (goal) {
            is RaceGoal -> Triple(Engine.mondayOf(goal.start), goal.raceDate, LapKind.RACE)
            is VolumeGoal -> Triple(goal.start, goal.end, LapKind.END)
            is ConsistencyGoal -> goal.end?.let { Triple(goal.start, it, LapKind.END) } ?: month(today)
            is BuildUpGoal -> month(today)
        }
        val total = ChronoUnit.DAYS.between(start, end).coerceAtLeast(1)
        val at = (ChronoUnit.DAYS.between(start, today).toDouble() / total).coerceIn(0.0, 1.0)
        val weeks = if (kind == LapKind.MONTH) 0 else Engine.weeksBetween(start, end) + 1
        return Lap(at, start, end, weeks, kind)
    }

    private fun month(today: LocalDate) = Triple(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()), LapKind.MONTH)

    /** The next time trial or race still to come, from today on. */
    fun nextMilestone(plan: Plan, today: LocalDate): Milestone? =
        plan.milestones.filter { !it.date.isBefore(today) && !it.done }.minByOrNull { it.date }

    /** The next long run from today on, not on a break. */
    fun nextLongRun(plan: Plan, today: LocalDate): Day? =
        plan.weeks.flatMap { it.days }.firstOrNull { !it.date.isBefore(today) && it.session.type == SessionType.LONG && it.brk == null }

    /**
     * This week so far. Runs and km planned are the week's plan, as Plan's header shows them; done counts logged runs
     * and, by Sub4's rule, unmarked past run days. [Ledger.toGo] are the runs after today not yet marked.
     */
    fun ledger(state: State, plan: Plan, today: LocalDate): Ledger? {
        val week = plan.weekOf(today) ?: return null
        val runs = week.days.filter { it.original.isRun }
        val done = runs.count { d ->
            d.done || (d.date.isBefore(today) && d.entry == null && d.session.isRun && d.brk == null && Engine.counts(d))
        }
        val km = week.days.sumOf { Engine.kmOn(it, state.log[it.date], today) }
        val toGo = week.days.filter { it.date.isAfter(today) && it.session.isRun && !it.session.optional && it.entry == null }
        return Ledger(done, runs.size, roundTenth(km), week.plannedKm, toGo)
    }

    /** The latest run marked done, today included: logged by hand or imported from Health Connect. */
    fun lastRun(state: State, plan: Plan, today: LocalDate): LastRun? {
        val (date, e) = state.log.entries
            .filter { (d, e) -> !d.isAfter(today) && e.status == Status.DONE && ((e.km ?: 0.0) > 0 || plan.day(d)?.session?.isRun == true) }
            .maxByOrNull { it.key }?.toPair() ?: return null
        val day = plan.day(date)
        val km = e.km ?: day?.session?.km ?: 0.0
        if (km <= 0) return null
        val title = day?.session?.takeIf { it.isRun }?.let { runKind(it) } ?: "Run"
        return LastRun(date, title, km, e.sec?.takeIf { it > 0 }?.let { (it / km).roundToInt() }, e.source == Source.HEALTH_CONNECT)
    }

    /**
     * One line for a rest day's NOW lane (D62): why today is rest, from the sessions around it. Null on any other day,
     * on a break (the break says why), and before the plan starts.
     */
    fun restReason(plan: Plan, today: LocalDate): String? {
        val day = plan.day(today) ?: return null
        if (day.session.type != SessionType.REST || day.brk != null || day.original.title.startsWith("Plan starts")) return null
        val tomorrow = plan.day(today.plusDays(1))?.takeIf { it.brk == null }?.session
        val yesterday = plan.day(today.minusDays(1))?.takeIf { it.brk == null }?.session
        return when {
            tomorrow?.type == SessionType.RACE -> "Race tomorrow. Resting is the last part of the plan."
            tomorrow != null && tomorrow.type in HARD -> "Fresh legs for tomorrow's ${hardWord(tomorrow)}."
            yesterday != null && yesterday.type in HARD + SessionType.RACE -> "Recovery after yesterday's ${hardWord(yesterday)}."
            else -> "Rest days are when the training sinks in."
        }
    }

    private val HARD = setOf(SessionType.QUALITY, SessionType.LONG, SessionType.TIME_TRIAL)

    /** "hills", "tempo run", "long run", "time trial", "race": what a hard session is called in a sentence. */
    fun hardWord(s: Session): String = when (s.type) {
        SessionType.LONG -> "long run"
        SessionType.TIME_TRIAL -> "time trial"
        SessionType.RACE -> "race"
        else -> when (s.title.substringBefore(' ').substringBefore(' ').lowercase()) {
            "hills" -> "hills"
            "intervals" -> "intervals"
            "reps" -> "reps"
            "fartlek" -> "fartlek"
            "cruise" -> "cruise intervals"
            "tempo" -> "tempo run"
            "goal" -> "goal-pace run"
            "half" -> "half-pace run"
            else -> "workout"
        }
    }

    /** A run's kind without its distance, for "Last run": "Easy", "Long run", "Hills". */
    private fun runKind(s: Session): String = when (s.type) {
        SessionType.EASY -> "Easy"
        SessionType.LONG -> "Long run"
        SessionType.WALK -> "Walk"
        SessionType.RUN_WALK -> "Run-walk"
        SessionType.TIME_TRIAL -> "Time trial"
        SessionType.RACE -> "Race"
        else -> s.title.substringBefore(' ').substringBefore(" ").ifEmpty { "Run" }
    }

    private fun roundTenth(x: Double) = Math.round(x * 10) / 10.0
}
