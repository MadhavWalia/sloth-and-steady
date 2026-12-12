package app.slothandsteady.engine

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** The guarantees in lld/04-engine.md section 8. */
class EngineTest {
    private val start = LocalDate.of(2026, 12, 14)   // a Monday
    private val distances = listOf(5_000.0, 10_000.0, 21_097.5, 42_195.0)

    private fun race(d: Double, weeks: Long, level: Level = Level.INTERMEDIATE, km: Double = 25.0, target: Int? = null) = RaceGoal(
        id = "r", name = "Race", start = start, distanceM = d, raceDate = start.plusWeeks(weeks - 1).plusDays(6),
        targetSec = target, fitness = Fitness(Result(5_000.0, 27 * 60), km, level))

    /** A random log: some sessions skipped, some done, some left unmarked. */
    private fun randomLog(plan: Plan, rnd: Random, skipRate: Double): Map<LocalDate, LogEntry> =
        plan.weeks.flatMap { it.days }.filter { it.session.isRun && it.session.type != SessionType.RACE }.mapNotNull { d ->
            when {
                rnd.nextDouble() < skipRate -> d.date to LogEntry(Status.SKIPPED)
                rnd.nextDouble() < 0.5 -> d.date to LogEntry(Status.DONE)
                else -> null
            }
        }.toMap()

    @Test fun racePlanEndsOnRaceDayWithTaperIntact() {
        val rnd = Random(1)
        for (d in distances) for (weeks in listOf(8L, 12L, 18L, 30L)) repeat(5) {
            val goal = race(d, weeks)
            val clean = State(goals = listOf(goal))
            val plan0 = Engine.build(clean, start)
            val state = clean.copy(log = randomLog(plan0, rnd, rnd.nextDouble(0.0, 0.7)))
            val plan = Engine.build(state, goal.raceDate)
            val last = plan.weeks.last()
            assertTrue("race day is in the last week", last.days.any { it.date == goal.raceDate && it.session.type == SessionType.RACE })
            val taper = minOf(RaceTemplate.taperWeeks(d), maxOf(1, weeks.toInt() - 2))
            plan.weeks.takeLast(taper).forEach { assertEquals("taper week pinned", it.index, it.template) }
        }
    }

    @Test fun weeklyVolumeNeverJumpsMoreThanTenPercent() {
        for (d in distances) for (level in Level.entries) for (perWeek in 3..6) {
            val goal = race(d, 24, level, km = 20.0)
            val weeks = RaceTemplate.generate(goal, TrainingDays(perWeek), 24)
            var lastFull: Double? = null
            for (w in weeks) {
                if (w.phase == Phase.TAPER || w.index == weeks.size) continue
                if (w.cutback || w.label?.endsWith("time trial") == true) continue
                lastFull?.let { prev -> assertTrue("week ${w.index} $d $level $perWeek: ${w.plannedKm} after $prev", w.plannedKm <= prev * 1.10 + 3.0) }
                lastFull = w.plannedKm
            }
        }
    }

    @Test fun protectedWeeksAreNeverSkipped() {
        val rnd = Random(7)
        for (d in distances) repeat(20) {
            val goal = race(d, 20)
            val templates = RaceTemplate.generate(goal, TrainingDays(), 20)
            val clean = State(goals = listOf(goal))
            val state = clean.copy(log = randomLog(Engine.build(clean, start), rnd, rnd.nextDouble(0.0, 0.8)))
            val weeks = Engine.build(state, goal.raceDate).weeks
            weeks.zipWithNext().forEach { (a, b) ->
                if (b.template > a.template + 1 && b.template <= 20 - RaceTemplate.taperWeeks(d))
                    for (k in a.template + 1 until b.template) assertFalse("skipped protected week $k", templates[k - 1].protected)
            }
        }
    }

    @Test fun buildIsDeterministic() {
        val state = State(goals = listOf(race(21_097.5, 14), VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1))),
            log = mapOf(start.plusDays(2) to LogEntry(Status.SKIPPED)))
        val today = start.plusWeeks(5)
        assertEquals(Engine.build(state, today), Engine.build(state, today))
    }

    @Test fun nothingMissedMeansOnSchedule() {
        val today = start.plusWeeks(6).plusDays(2)
        val goals = listOf(
            race(42_195.0, 20, target = 4 * 3600),
            VolumeGoal("v", name = "Volume", start = start, targetKm = 600.0, end = start.plusWeeks(26), weeklyKm = 25.0),
            ConsistencyGoal("c", name = "Habit", start = start, runsPerWeek = 4),
        )
        // race goal as main: an empty log means everything counted as done
        val plan = Engine.build(State(goals = goals), today)
        assertEquals("On schedule", plan.standing("r")!!.phrase)
        // build-up as main, every readiness check passed
        val bu = BuildUpGoal("b", name = "Back to running", start = start, fromInjury = true)
        var s = State(goals = listOf(bu))
        val midLadder = start.plusWeeks(3).plusDays(2)       // stage 3 of 5: not yet reached
        repeat(8) { s = s.copy(checks = Engine.build(s, midLadder).weeks.flatMap { it.days }.filter { it.original.readinessCheck }.associate { it.date to true }) }
        assertEquals("On schedule", Engine.build(s, midLadder).standing("b")!!.phrase)
        // consistency as main
        val cPlan = Engine.build(State(goals = listOf(goals[2].let { (it as ConsistencyGoal).copy(role = Role.MAIN) })), today)
        assertTrue(cPlan.standings.single().trend != Trend.BEHIND)
    }

    @Test fun aPlannedBreakNeverPutsVolumeOrConsistencyBehind() {
        val brk = Break("b", "Tokyo", start.plusWeeks(2), start.plusWeeks(3).plusDays(3), BreakMode.NO_RUNNING, BreakKind.PLANNED)
        val today = start.plusWeeks(5)
        val volume = VolumeGoal("v", Role.MAIN, "Volume", start, targetKm = 500.0, end = start.plusWeeks(20), weeklyKm = 30.0)
        val vPlan = Engine.build(State(goals = listOf(volume), breaks = listOf(brk)), today)
        assertTrue("volume rail ${vPlan.standings.single().rail}", vPlan.standings.single().rail > -0.05)
        val habit = ConsistencyGoal("c", Role.MAIN, "Habit", start, runsPerWeek = 3)
        val inBreak = start.plusWeeks(3).plusDays(2)
        val cPlan = Engine.build(State(goals = listOf(habit), breaks = listOf(brk)), inBreak)
        assertTrue(cPlan.standings.single().trend != Trend.BEHIND)
    }

    @Test fun buildUpNeverAdvancesWithoutAPassedCheck() {
        val bu = BuildUpGoal("b", name = "Back", start = start, fromInjury = true)
        val today = start.plusWeeks(6)
        val plan = Engine.build(State(goals = listOf(bu)), today)
        plan.weeks.filter { it.monday.isBefore(Engine.mondayOf(today)) }.forEach { assertEquals(0, it.template) }
        assertTrue(plan.standing("b")!!.phrase.endsWith("behind"))
        // failing three checks in a row raises the flag
        val checks = plan.weeks.take(3).map { w -> w.days.first { it.original.readinessCheck }.date to false }.toMap()
        assertNotNull(Engine.build(State(goals = listOf(bu), checks = checks), today).standing("b")!!.atRisk)
    }

    @Test fun illnessEasesBackThenCatchesUp() {
        // half marathon; sick Wednesday 6 to Sunday 10 January
        val goal = race(21_097.5, 16, target = 115 * 60)
        val sick = Break("s", "Flu", LocalDate.of(2027, 1, 6), LocalDate.of(2027, 1, 10), kind = BreakKind.AFTER, reason = BreakReason.ILLNESS)
        val plan = Engine.build(State(goals = listOf(goal), breaks = listOf(sick)), LocalDate.of(2027, 2, 20))
        val after = plan.weekOf(LocalDate.of(2027, 1, 11))!!
        assertTrue("held or eased back", after.template < after.index)
        assertEquals("Eased back after the break.", after.note)
        assertTrue(plan.weeks.any { it.note?.startsWith("Catching up") == true })
        assertEquals("Ill", plan.day(LocalDate.of(2027, 1, 7))!!.session.title)
    }

    @Test fun swapsMoveSessionsButNeverRaceDay() {
        val goal = race(10_000.0, 10)
        val base = Engine.build(State(goals = listOf(goal)), start)
        val tue = start.plusWeeks(2).plusDays(1); val thu = start.plusWeeks(2).plusDays(3)
        val swapped = Engine.build(State(goals = listOf(goal), swaps = listOf(Swap(tue, thu))), start)
        assertEquals(base.day(tue)!!.session, swapped.day(thu)!!.session)
        val raceSwap = Engine.build(State(goals = listOf(goal), swaps = listOf(Swap(goal.raceDate, goal.raceDate.minusDays(2)))), start)
        assertEquals(SessionType.RACE, raceSwap.day(goal.raceDate)!!.session.type)
    }

    @Test fun unrealisticTargetIsFlaggedWithASuggestion() {
        val plan = Engine.build(State(goals = listOf(race(42_195.0, 16, target = 3 * 3600))), start)
        val risk = plan.standing("r")!!.atRisk
        assertNotNull(risk)
        assertTrue(risk!!.suggestion!!.startsWith("A safe target now is") || risk.suggestion!!.startsWith("A realistic target now is")); assertEquals("Revise target", risk.action)
    }

    @Test fun stateRoundTripsThroughJson() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val state = State(
            goals = listOf(race(21_097.5, 12, target = 6900), VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1)),
                ConsistencyGoal("c", name = "Habit", start = start, runsPerWeek = 4), BuildUpGoal("b", Role.SIDE, "x", start)),
            log = mapOf(start to LogEntry(Status.DONE, 6.2, 2210)), results = mapOf(start to Result(10_000.0, 2950)),
            breaks = listOf(Break("t", "Tokyo", start, start.plusDays(4))), swaps = listOf(Swap(start, start.plusDays(1))),
            checks = mapOf(start to true), hcHidden = setOf("abc"),
        )
        assertEquals(state, json.decodeFromString(State.serializer(), json.encodeToString(State.serializer(), state)))
    }
}
