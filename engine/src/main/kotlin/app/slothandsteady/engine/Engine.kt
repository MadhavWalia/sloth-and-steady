package app.slothandsteady.engine

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Day(
    val date: LocalDate,
    val session: Session,
    /** The planned session before a break changed it. */
    val original: Session,
    val brk: Break?,
    val week: Int,
    val entry: LogEntry?,
    val result: Result?,
) {
    val status: Status? get() = entry?.status
    val done: Boolean get() = status == Status.DONE
    val skipped: Boolean get() = status == Status.SKIPPED
}

data class Week(
    val index: Int,
    val monday: LocalDate,
    val days: List<Day>,
    val phase: Phase,
    /** Template week used (race and build-up plans); equals [index] when on schedule. */
    val template: Int,
    val label: String?,
    val note: String?,
    val plannedKm: Double,
    /** Share of the week's planned running done (or still to come); 1.0 if nothing was planned. */
    val score: Double,
)

data class Milestone(val label: String, val date: LocalDate, val result: Result?, val done: Boolean)

data class Plan(
    val goal: Goal?,
    val weeks: List<Week>,
    val standings: List<Standing>,
    val milestones: List<Milestone>,
    val vdot: Double,
    /** Goal pace in seconds per km, or 0 when the goal has no target time. */
    val goalSecPerKm: Double,
    /** The race is closer than the minimum weeks for its distance; the plan is squeezed. */
    val compressed: Boolean,
) {
    val byDate: Map<LocalDate, Day> = weeks.flatMap { it.days }.associateBy { it.date }
    fun day(d: LocalDate): Day? = byDate[d]
    fun weekOf(d: LocalDate): Week? = weeks.firstOrNull { !d.isBefore(it.monday) && d.isBefore(it.monday.plusDays(7)) }
    fun standing(goalId: String): Standing? = standings.firstOrNull { it.goalId == goalId }
    fun paceFor(s: Session): String = paceText(s.pace, vdot, goalSecPerKm, (goal as? RaceGoal)?.distanceM ?: 0.0)

    /** Just the pace figure, like "6:24–7:02 /km" or "5:12 /km"; empty when the pace is an effort ("Hard uphill effort"). */
    fun paceShort(s: Session): String = paceFor(s).split(" ").firstOrNull { it.contains(':') }?.let { "$it\u00A0/km" } ?: ""

    /** Planned minutes, or an estimate from distance and pace for the NOW lane's figures row. */
    fun minutesFor(s: Session): Int {
        if (s.minutes > 0) return s.minutes
        if (s.km <= 0) return 0
        val easy = Paces.easy(vdot).let { (it.start + it.endInclusive) / 2 }
        val secPerKm = when (s.type) {
            SessionType.QUALITY, SessionType.TIME_TRIAL -> (easy + Paces.threshold(vdot)) / 2
            SessionType.RACE -> if (goalSecPerKm > 0) goalSecPerKm else Paces.raceMinutes(vdot, s.km * 1000) * 60 / s.km
            else -> easy
        }
        return (s.km * secPerKm / 60).roundToInt()
    }
}

object Engine {
    private val DM = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val DOW = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)

    fun mondayOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun weeksBetween(a: LocalDate, b: LocalDate): Int = (ChronoUnit.DAYS.between(mondayOf(a), mondayOf(b)) / 7).toInt()

    /** Current fitness: the latest logged result, else the setup result, else a default for the level. */
    fun currentVdot(state: State, today: LocalDate): Double {
        val latest = state.results.filterKeys { !it.isAfter(today) }.maxByOrNull { it.key }?.value
        val race = state.main as? RaceGoal
        val r = latest ?: race?.fitness?.recent
        if (r != null && r.sec > 0) return Paces.clamp(Paces.vdot(r.distanceM, r.sec / 60.0))
        val level = race?.fitness?.level ?: (state.goals.firstOrNull { it is ConsistencyGoal } as? ConsistencyGoal)?.level ?: Level.INTERMEDIATE
        return Paces.defaultFor(level)
    }

    fun build(state: State, today: LocalDate): Plan {
        val vdot = currentVdot(state, today)
        val main = state.main
        val built = when (main) {
            is RaceGoal -> buildRace(main, state, today)
            is BuildUpGoal -> buildBuildUp(main, state, today)
            is VolumeGoal -> buildVolume(main, state, today)
            is ConsistencyGoal -> buildConsistency(main, state, today)
            null -> Built(emptyList(), emptyList())
        }
        val goalPace = (main as? RaceGoal)?.let { g -> g.targetSec?.let { it / (g.distanceM / 1000.0) } } ?: 0.0
        val compressed = main is RaceGoal && weeksBetween(main.start, main.raceDate) + 1 < RaceTemplate.minWeeks(main.distanceM)
        val partial = Plan(main, built.weeks, emptyList(), built.milestones, vdot, goalPace, compressed)
        val standings = state.goals.map { Standings.of(it, state, partial, built, today) }
        return partial.copy(standings = standings)
    }

    /** Intermediate result shared with Standings. */
    class Built(
        val weeks: List<Week>,
        val milestones: List<Milestone>,
        /** Fractional template position at the start of each calendar week (race and build-up). */
        val pointer: Map<Int, Double> = emptyMap(),
        val lastBuild: Int = 0,
        val failedChecks: Int = 0,
        val stageReached: Boolean = false,
    )

    // ---------- days ----------

    private fun swapped(sessions: List<Session>, monday: LocalDate, swaps: List<Swap>): List<Session> {
        val s = sessions.toMutableList()
        val sunday = monday.plusDays(6)
        for (sw in swaps) {
            if (sw.a.isBefore(monday) || sw.a.isAfter(sunday) || sw.b.isBefore(monday) || sw.b.isAfter(sunday)) continue
            val i = ChronoUnit.DAYS.between(monday, sw.a).toInt(); val j = ChronoUnit.DAYS.between(monday, sw.b).toInt()
            if (s[i].type == SessionType.RACE || s[j].type == SessionType.RACE) continue
            val t = s[i]; s[i] = s[j]; s[j] = t
        }
        return s
    }

    /** What a break does to a planned session (lld/04-engine.md section 5). */
    fun onBreak(s: Session, b: Break): Session {
        if (s.type == SessionType.RACE) return s
        val title = when (b.reason) { BreakReason.ILLNESS -> "Ill"; BreakReason.INJURY -> "Injured"; else -> "On break" }
        if (b.kind == BreakKind.AFTER || b.mode == BreakMode.NO_RUNNING) return Session(SessionType.BREAK, title, b.name)
        return when {
            s.isRun -> { val km = min(s.km, 6.0); Session(SessionType.EASY, "Easy ${kmText(km)}\u00A0km, optional", "Run if you can. A treadmill is fine.", km, s.minutes.coerceAtMost(40), Pace.EASY, optional = true) }
            s.type == SessionType.STRENGTH -> Session(SessionType.STRENGTH, "Bodyweight strength, optional", "Squats, lunges, calf raises, plank. 20 min.", optional = true)
            else -> Session(SessionType.BREAK, title, b.name)
        }
    }

    fun weekDays(state: State, goalStart: LocalDate, monday: LocalDate, sessions: List<Session>, index: Int): List<Day> =
        swapped(sessions, monday, state.swaps).mapIndexed { i, planned ->
            val date = monday.plusDays(i.toLong())
            val original = if (date.isBefore(goalStart)) Session(SessionType.REST, "Plan starts ${DM.format(goalStart)}") else planned
            val brk = state.breaks.firstOrNull { it.covers(date) }
            Day(date, if (brk != null) onBreak(original, brk) else original, original, brk, index, state.log[date], state.results[date])
        }

    /** Is a run day counted as run? Unmarked past and future days count as done (Sub4's rule; lld/11 Q2). */
    fun counts(day: Day): Boolean {
        val b = day.brk
        if (b != null && (b.kind == BreakKind.AFTER || b.mode == BreakMode.NO_RUNNING)) return false
        if (b != null) return day.done                      // optional easy run on a break counts only if done
        return !day.skipped
    }

    fun score(days: List<Day>): Double {
        val planned = days.filter { it.original.isRun }.sumOf { it.original.km }
        if (planned <= 0) return 1.0
        val done = days.filter { it.original.isRun && counts(it) }.sumOf { if (it.brk != null) it.session.km else it.original.km }
        return done / planned
    }

    // ---------- race ----------

    private fun buildRace(goal: RaceGoal, state: State, today: LocalDate): Built {
        val start = mondayOf(goal.start)
        val n = max(2, weeksBetween(goal.start, goal.raceDate) + 1)
        val templates = RaceTemplate.generate(goal, state.training, n)
        val taper = min(RaceTemplate.taperWeeks(goal.distanceM), max(1, n - 2))
        val lastBuild = n - taper
        val weeks = ArrayList<Week>(n)
        val pointer = HashMap<Int, Double>()
        var p = 1.0
        var prevT = 0
        for (c in 1..n) {
            pointer[c] = p
            val t = when {
                c > lastBuild -> c
                c == 1 -> 1
                else -> {
                    var x = p.roundToInt().coerceIn(1, lastBuild)
                    for (k in (prevT + 1) until x) if (templates[k - 1].protected) { x = k; break }
                    x
                }
            }
            prevT = t
            val tw = templates[t - 1]
            val monday = start.plusWeeks((c - 1).toLong())
            val days = weekDays(state, goal.start, monday, tw.sessions, c)
            val frac = score(days)
            weeks += Week(c, monday, days, tw.phase, t, tw.label, null, roundHalf(days.filter { it.original.isRun }.sumOf { it.original.km }), frac)
            if (c <= lastBuild) {
                p = when {
                    frac >= 0.75 -> { val rem = lastBuild - c; p + if (rem > 0) ((lastBuild - p) / rem).coerceIn(0.75, 1.25) else 1.0 }
                    frac >= 0.40 -> p
                    frac >= 0.15 -> p - 1
                    else -> p - 2
                }.coerceIn(1.0, lastBuild.toDouble())
            }
        }
        val noted = notes(weeks, lastBuild)
        val milestones = templates.filter { it.label != null && (it.label.endsWith("time trial") || it.label == "Race week") }.mapNotNull { tw ->
            val wk = noted.firstOrNull { it.template == tw.index } ?: return@mapNotNull null
            val day = wk.days.firstOrNull { it.session.type == SessionType.TIME_TRIAL || it.session.type == SessionType.RACE } ?: return@mapNotNull null
            Milestone(day.session.title, day.date, day.result, day.result != null)
        }
        return Built(noted, milestones, pointer, lastBuild)
    }

    private fun notes(weeks: List<Week>, lastBuild: Int): List<Week> {
        // first week from i on that is back on schedule (template >= calendar index)
        val backOn = arrayOfNulls<LocalDate>(weeks.size)
        var next: LocalDate? = null
        for (i in weeks.indices.reversed()) { if (weeks[i].template >= weeks[i].index) next = weeks[i].monday; backOn[i] = next }
        return weeks.mapIndexed { i, w ->
            // a week that is itself in a break always says so, even before the break has pushed the plan back;
            // "eased back after" is only for the week after one
            val own = w.days.firstNotNullOfOrNull { it.brk }
            if (own != null) return@mapIndexed w.copy(note = "Break until ${DM.format(own.end)}. The plan picks up after it.")
            if (i == 0 || w.index > lastBuild || w.template >= w.index) return@mapIndexed w
            val prev = weeks[i - 1]
            val trip = prev.days.any { it.brk != null }
            val missed = prev.days.filter { it.original.isRun && !counts(it) && it.brk == null }.map { DOW.format(it.date) }
            val note = when {
                prev.score < 0.75 && trip -> "Eased back after the break."
                prev.score in 0.40..<0.75 && missed.isNotEmpty() ->
                    "${missed.joinToString(" and ")} missed. This week holds at ${kmText(w.plannedKm)} km instead of stepping up."
                prev.score < 0.40 -> "Eased back after missed sessions."
                backOn[i] != null && backOn[i] != w.monday -> "Catching up. On schedule from ${DM.format(backOn[i])}."
                else -> "Catching up."
            }
            w.copy(note = note)
        }
    }

    // ---------- build-up ----------

    private fun buildBuildUp(goal: BuildUpGoal, state: State, today: LocalDate): Built {
        val start = mondayOf(goal.start)
        val final = goal.targetStage.coerceIn(1, BuildUp.STAGES.lastIndex)
        val first = if (goal.fromInjury) 0 else 1
        val n = max(weeksBetween(goal.start, today) + 9, (final - first) + 2)
        val weeks = ArrayList<Week>(n)
        val pointer = HashMap<Int, Double>()
        var stage = first
        var fails = 0
        var reached = false
        val thisMonday = mondayOf(today)
        for (c in 1..n) {
            pointer[c] = stage.toDouble()
            val monday = start.plusWeeks((c - 1).toLong())
            val days = weekDays(state, goal.start, monday, BuildUp.week(stage, state.training), c)
            val frac = score(days)
            val check = days.firstOrNull { it.original.readinessCheck }?.let { state.checks[it.date] }
            val prevStage = stage
            val note: String?
            if (monday.isBefore(thisMonday)) {
                val longBreak = state.breaks.filter { it.kind == BreakKind.AFTER || it.mode == BreakMode.NO_RUNNING }
                    .filter { !it.end.isBefore(monday) && !it.end.isAfter(monday.plusDays(6)) }.maxOfOrNull { it.days } ?: 0L
                when {
                    longBreak >= 21 -> { stage = max(first, stage - 2); note = null }
                    longBreak >= 7 -> { stage = max(first, stage - 1); note = null }
                    frac >= 0.75 && check == true -> { if (stage == final) reached = true; stage = min(stage + 1, final); fails = 0; note = null }
                    check == false -> { fails++; note = null }
                    else -> note = null
                }
            } else {
                note = null
                if (monday.isAfter(thisMonday)) stage = min(stage + 1, final)   // future weeks assume the check passes
                else stage = min(stage + (if (check == false) 0 else 1), final)       // this week: forecast assumes the check will pass
            }
            weeks += Week(c, monday, days, Phase.STAGE, prevStage, BuildUp.STAGES[prevStage].name, note,
                roundHalf(days.filter { it.original.isRun }.sumOf { it.original.km }), frac)
        }
        // explain repeats and step-backs on the week they take effect
        val explained = weeks.mapIndexed { i, w ->
            if (i == 0) return@mapIndexed w
            val prev = weeks[i - 1]
            val note = when {
                w.template < prev.template -> "Stepped back a stage after the break."
                w.template == prev.template && prev.monday.isBefore(thisMonday) && w.template < final ->
                    if (state.checks[prev.days.firstOrNull { it.original.readinessCheck }?.date] == false) "Readiness check didn't pass. Same stage again."
                    else "Same stage again: last week wasn't finished or the readiness check wasn't answered."
                else -> null
            }
            w.copy(note = note)
        }
        return Built(explained, emptyList(), pointer, n, fails, reached)
    }

    // ---------- volume and consistency as main goals ----------

    /**
     * km a day contributed: the logged distance, else the planned km if it counts as done.
     * An unmarked run counts only once its day has passed: today's run may still happen
     * (and expected km are counted to the end of yesterday).
     */
    fun kmOn(day: Day?, entry: LogEntry?, today: LocalDate): Double = when {
        entry?.status == Status.SKIPPED -> 0.0
        entry?.status == Status.DONE -> entry.km ?: (if (day != null && day.session.isRun) day.session.km else 0.0)
        day != null && day.date.isBefore(today) && day.session.isRun && counts(day) && day.brk == null -> day.session.km
        else -> 0.0
    }

    private fun runWeek(km: Double, t: TrainingDays): List<Session> {
        val layout = Layout(t)
        val s = MutableList(7) { Session.REST }
        val long = roundHalf(max(4.0, km * 0.3))
        s[layout.long] = Library.long(long)
        val others = layout.runDays.filter { it != layout.long }
        val each = roundHalf(max(3.0, (km - long) / max(1, others.size)))
        others.forEach { s[it] = Library.easy(each) }
        return s
    }

    private fun buildVolume(goal: VolumeGoal, state: State, today: LocalDate): Built {
        val start = mondayOf(goal.start)
        val n = weeksBetween(goal.start, goal.end) + 1
        val weeks = ArrayList<Week>(n)
        var doneSoFar = 0.0
        var currentPlan = 0.0
        val thisMonday = mondayOf(today)
        for (c in 1..n) {
            val monday = start.plusWeeks((c - 1).toLong())
            val planned = if (monday.isAfter(thisMonday)) currentPlan else {
                val required = Standings.requiredWeekly(goal, state, doneSoFar, monday)
                val cap = Standings.safeWeekly(goal, state, monday)
                min(required, cap)
            }
            if (!monday.isAfter(thisMonday)) currentPlan = planned
            val km = planned * if (c % 4 == 0) 0.8 else 1.0
            val days = weekDays(state, goal.start, monday, runWeek(max(km, 6.0), state.training), c)
                .map { if (it.date.isAfter(goal.end)) it.copy(session = Session.REST, original = Session.REST) else it }
            doneSoFar += days.filter { !it.date.isAfter(today) && !it.date.isBefore(goal.start) }.sumOf { kmOn(it, it.entry, today) }
            weeks += Week(c, monday, days, Phase.VOLUME, c, if (c % 4 == 0) "Cutback week" else null, null,
                roundHalf(days.filter { it.original.isRun }.sumOf { it.original.km }), score(days))
        }
        return Built(weeks, emptyList())
    }

    private fun buildConsistency(goal: ConsistencyGoal, state: State, today: LocalDate): Built {
        val start = mondayOf(goal.start)
        val end = goal.end ?: maxOf(today, goal.start).plusWeeks(12)
        val n = weeksBetween(goal.start, end) + 1
        val cap = when (goal.level) { Level.BEGINNER -> 40; Level.INTERMEDIATE -> 60; Level.EXPERIENCED -> 75 }
        val layout = Layout(state.training.copy(perWeek = goal.runsPerWeek.coerceIn(2, 6)))
        val weeks = (1..n).map { c ->
            val monday = start.plusWeeks((c - 1).toLong())
            val minutes = min(cap, 20 + 5 * ((c - 1) / 2))
            val s = MutableList(7) { Session.REST }
            layout.runDays.forEach { s[it] = Session(SessionType.EASY, "Easy run $minutes\u00A0min", "Any pace you can talk at.", minutes = minutes, pace = Pace.EASY) }
            val days = weekDays(state, goal.start, monday, s, c)
            Week(c, monday, days, Phase.HABIT, c, null, null, 0.0, score(days))
        }
        return Built(weeks, emptyList())
    }
}
