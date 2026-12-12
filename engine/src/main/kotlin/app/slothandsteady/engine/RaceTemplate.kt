package app.slothandsteady.engine

import java.time.DayOfWeek
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Phase(val label: String) {
    BASE("Base"), BUILD("Build"), SPECIFIC("Race-specific"), TAPER("Taper"),
    STAGE("Build-up"), VOLUME("Volume"), HABIT("Consistency"), BEFORE("Before the plan"),
}

/** One ideal week: seven sessions, Monday first. */
data class TemplateWeek(
    val index: Int,                  // 1-based
    val phase: Phase,
    val sessions: List<Session>,     // size 7, Monday..Sunday
    val plannedKm: Double,
    val protected: Boolean = false,  // cutback or time-trial week: never skipped while catching up
    val cutback: Boolean = false,
    val label: String? = null,       // "5K time trial", "Race week" …
)

/** Which weekday does what, from the runner's training days. */
class Layout(private val t: TrainingDays) {
    private fun dayAt(offset: Int) = ((t.longRunDay - 1 - offset) % 7 + 7) % 7   // 0 = Monday
    private val offsets = when (t.perWeek) {
        2 -> listOf(0, 4); 3 -> listOf(0, 5, 3); 4 -> listOf(0, 5, 3, 1)
        5 -> listOf(0, 5, 4, 3, 1); else -> listOf(0, 6, 5, 4, 3, 1)
    }
    val long = dayAt(0)
    val quality1 = dayAt(if (t.perWeek == 2) 4 else 5)
    /** The second quality day exists only from 5 days a week. */
    val quality2: Int? = if (t.perWeek >= 5) dayAt(3) else null
    val runDays: List<Int> = offsets.map(::dayAt)
    val easyDays: List<Int> = runDays.filter { it != long && it != quality1 && it != quality2 }
    val restDays: List<Int> = (0..6).filter { it !in runDays }
    /** Strength goes on rest days when there are any, otherwise on easy days. */
    val strengthDays: List<Int> = (restDays.filter { it != (long + 1) % 7 }.ifEmpty { restDays } + easyDays).take(2).sorted()
}

object RaceTemplate {
    fun minWeeks(distanceM: Double) = when { distanceM <= 5_000 -> 6; distanceM <= 10_000 -> 8; distanceM <= 21_100 -> 10; else -> 14 }
    fun taperWeeks(distanceM: Double) = when { distanceM <= 10_000 -> 1; distanceM <= 21_100 -> 2; else -> 3 }
    fun longestRun(distanceM: Double) = when { distanceM <= 5_000 -> 12.0; distanceM <= 10_000 -> 16.0; distanceM <= 21_100 -> 21.0; else -> 32.0 }

    fun peakKm(distanceM: Double, level: Level, perWeek: Int): Double {
        val base = when { distanceM <= 5_000 -> 38.0; distanceM <= 10_000 -> 45.0; distanceM <= 21_100 -> 52.0; else -> 65.0 }
        val lv = when (level) { Level.BEGINNER -> 0.75; Level.INTERMEDIATE -> 1.0; Level.EXPERIENCED -> 1.25 }
        val days = when (perWeek) { 2 -> 0.65; 3 -> 0.8; 4 -> 0.9; 5 -> 1.0; else -> 1.08 }
        return base * lv * days
    }

    private val TAPER = mapOf(1 to listOf(0.6), 2 to listOf(0.75, 0.55), 3 to listOf(0.8, 0.65, 0.45))

    /**
     * The ideal plan for [goal]: [n] weeks, week 1 starting on the plan's first Monday,
     * week n containing race day.
     */
    fun generate(goal: RaceGoal, t: TrainingDays, n: Int): List<TemplateWeek> {
        val layout = Layout(t)
        val d = goal.distanceM
        val taper = min(taperWeeks(d), max(1, n - 2))
        val buildWeeks = n - taper
        val baseN = max(1, (buildWeeks * 0.35).roundToInt())
        val buildN = max(1, (buildWeeks * 0.35).roundToInt())
        val specificN = max(0, buildWeeks - baseN - buildN)
        fun phaseOf(i: Int) = when {
            i > buildWeeks -> Phase.TAPER
            i <= baseN -> Phase.BASE
            i <= baseN + buildN -> Phase.BUILD
            specificN > 0 -> Phase.SPECIFIC
            else -> Phase.BUILD
        }

        // Time trials: end of base, middle of build; a half-marathon tune-up before a marathon.
        val tt = mutableMapOf<Int, Double>()
        if (baseN >= 3) tt[baseN] = 5_000.0
        if (buildN >= 3) tt[baseN + (buildN + 1) / 2] = if (d <= 5_000) 5_000.0 else 10_000.0
        if (d > 21_100 && n >= 16) tt[buildWeeks - 4] = 21_097.5

        val start = max(8.0, goal.fitness.weeklyKm)
        val peak = max(peakKm(d, goal.fitness.level, t.perWeek), start)
        val weeks = ArrayList<TemplateWeek>(n)
        var volume = start
        var lastFull = start
        for (i in 1..n) {
            val phase = phaseOf(i)
            val isTT = i in tt
            val cutback = phase != Phase.TAPER && !isTT && i % 4 == 0 && i < buildWeeks
            val km = when {
                phase == Phase.TAPER -> lastFull * (TAPER[taper]!!.getOrElse(i - buildWeeks - 1) { 0.5 })
                cutback || isTT -> lastFull * 0.75
                else -> { if (i > 1) volume = min(volume * 1.10, peak); lastFull = volume; volume }
            }
            val sessions = when {
                i == n -> raceWeek(goal, layout, km)
                phase == Phase.TAPER -> taperWeek(goal, layout, km, i)
                isTT -> ttWeek(goal, layout, km, tt.getValue(i))
                else -> normalWeek(goal, layout, phase, km, i, cutback)
            }
            weeks += TemplateWeek(
                i, phase, sessions, roundHalf(sessions.sumOf { it.km }), protected = isTT || cutback, cutback = cutback,
                label = when { i == n -> "Race week"; isTT -> "${distanceText(tt.getValue(i).toInt())} time trial"; cutback -> "Cutback week"; else -> null },
            )
        }
        return weeks
    }

    private fun blank() = MutableList(7) { Session.REST }

    private fun strength(goal: RaceGoal, layout: Layout, s: MutableList<Session>) {
        if (!goal.strength) return
        listOf(Library.strengthA, Library.strengthB).zip(layout.strengthDays).forEach { (code, day) ->
            s[day] = if (s[day].type == SessionType.REST) Session(SessionType.STRENGTH, "Strength $code", "About 40 min. Leave two reps in the tank.", strength = code)
            else s[day].copy(title = s[day].title + " + strength $code", strength = code)
        }
    }

    /** Spread [km] over easy days, at least 3 km each; when that doesn't fit, use fewer days. */
    private fun fillEasy(s: MutableList<Session>, days: List<Int>, km: Double, strides: Boolean = false) {
        if (days.isEmpty() || km < 3.0) return
        val use = days.take(maxOf(1, minOf(days.size, (km / 3.0).toInt())))
        val each = roundHalf(maxOf(3.0, km / use.size))
        use.forEachIndexed { k, day -> s[day] = Library.easy(each, strides && k == 0) }
    }

    private fun normalWeek(goal: RaceGoal, layout: Layout, phase: Phase, km: Double, i: Int, cutback: Boolean): MutableList<Session> {
        val s = blank()
        val d = goal.distanceM
        val longKm = roundHalf(min(longestRun(d), max(6.0, km * if (cutback) 0.25 else 0.3)))
        val cap = max(5.0, km * 0.3)
        val (spec1, spec2) = Library.specific(d)
        val q1 = when (phase) {
            Phase.BASE -> Library.base[i % Library.base.size]
            Phase.BUILD -> Library.build[i % Library.build.size]
            else -> spec1[i % spec1.size]
        }.fit(cap)
        s[layout.quality1] = q1.session()
        var used = longKm + q1.km
        layout.quality2?.takeIf { !cutback && phase != Phase.BASE }?.let { day ->
            val q2 = (if (phase == Phase.BUILD) Library.buildSecond else spec2)[i % (if (phase == Phase.BUILD) 1 else spec2.size)].fit(cap)
            s[day] = q2.session(); used += q2.km
        }
        // Race-specific long runs finish at race pace every other week (half and marathon).
        val finish = if (phase == Phase.SPECIFIC && d > 10_000 && i % 2 == 0) roundHalf(min(8.0, longKm * 0.3)) else 0.0
        s[layout.long] = Library.long(longKm, finish, if (d > 21_100) "goal pace" else "half pace")
        val easyDays = layout.easyDays + listOfNotNull(layout.quality2?.takeIf { s[it].type == SessionType.REST })
        fillEasy(s, easyDays, km - used, strides = phase != Phase.TAPER)
        strength(goal, layout, s)
        return s
    }

    private fun ttWeek(goal: RaceGoal, layout: Layout, km: Double, ttDistance: Double): MutableList<Session> {
        val s = blank()
        val trial = Library.timeTrial(ttDistance)
        s[layout.long] = trial
        val before = (layout.long + 6) % 7
        val easyDays = (layout.easyDays + layout.quality1 + listOfNotNull(layout.quality2)).distinct().filter { it != before }
        fillEasy(s, easyDays, km - trial.km - 4)
        if (before in layout.runDays || s[before].type == SessionType.REST) s[before] = Session(SessionType.EASY, "Easy 4\u00A0km + 4\u00A0strides", "Keep it light before the time trial.", 4.0, pace = Pace.EASY)
        return s
    }

    private fun taperWeek(goal: RaceGoal, layout: Layout, km: Double, i: Int): MutableList<Session> {
        val s = blank()
        val q = Library.taper(goal.distanceM).fit(max(5.0, km * 0.3))
        s[layout.quality1] = q.session()
        val longKm = roundHalf(min(longestRun(goal.distanceM) * 0.6, max(6.0, km * 0.3)))
        s[layout.long] = Library.long(longKm)
        fillEasy(s, layout.easyDays + listOfNotNull(layout.quality2), km - q.km - longKm)
        return s
    }

    private fun raceWeek(goal: RaceGoal, layout: Layout, km: Double): MutableList<Session> {
        val s = blank()
        val raceDay = goal.raceDate.dayOfWeek.value - 1
        val race = Library.race(goal.distanceM, goal.name)
        s[raceDay] = race
        val before = (raceDay + 6) % 7
        // Two short easy runs early in the week, a shakeout the day before, nothing after race day.
        val earlier = layout.runDays.filter { it < before && it != raceDay }.sorted().take(2)
        earlier.forEach { s[it] = Library.easy(roundHalf(max(3.0, min(6.0, (km - race.km) / 3))), strides = true) }
        if (before >= 0 && before < raceDay) s[before] = Session(SessionType.EASY, "Shakeout 3\u00A0km", "+ 3 strides. Lay out kit and fuel.", 3.0, pace = Pace.EASY)
        return s
    }

    fun weekday(i: Int): DayOfWeek = DayOfWeek.of(i + 1)
}
