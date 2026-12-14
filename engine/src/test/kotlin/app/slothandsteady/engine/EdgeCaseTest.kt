package app.slothandsteady.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Phase 6 edge cases (lld/09-build-plan.md). */
class EdgeCaseTest {
    private val start = LocalDate.of(2026, 12, 14)
    private fun half(race: LocalDate) = RaceGoal("h", name = "Half", start = start, distanceM = 21_097.5, raceDate = race, fitness = Fitness(weeklyKm = 25.0))

    @Test fun movingTheRaceDateRebuildsToTheNewDate() {
        val log = mapOf(start.plusDays(1) to LogEntry(Status.DONE, 6.0))
        val moved = Engine.build(State(goals = listOf(half(LocalDate.of(2027, 5, 16))), log = log), start.plusWeeks(4))
        assertTrue(moved.weeks.last().days.any { it.date == LocalDate.of(2027, 5, 16) && it.session.type == SessionType.RACE })
        assertEquals("log is kept", Status.DONE, moved.day(start.plusDays(1))!!.status)
    }

    @Test fun changingTheMainGoalMidPlanKeepsTheLogAndSideGoals() {
        val side = VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1))
        var s = State(goals = listOf(half(LocalDate.of(2027, 3, 21)), side), log = mapOf(start to LogEntry(Status.DONE, 5.0)))
        s = Actions.upsertGoal(s, ConsistencyGoal("c", Role.MAIN, "4 a week", start.plusWeeks(6), 4))
        assertEquals(listOf("c", "v"), s.goals.map { it.id })
        assertEquals(1, s.log.size)
        Engine.build(s, start.plusWeeks(7))   // builds without error
    }

    @Test fun aYearLongGapDoesNotBreakAnything() {
        val goal = VolumeGoal("v", Role.MAIN, "Volume", start, 500.0, start.plusYears(2), weeklyKm = 10.0)
        val plan = Engine.build(State(goals = listOf(goal), log = mapOf(start to LogEntry(Status.DONE, 5.0))), start.plusYears(1))
        assertTrue(plan.weeks.size > 100)
        assertTrue(plan.standings.single().phrase.isNotEmpty())
    }

    @Test fun tenSideGoalsAllGetStandings() {
        val sides = (1..10).map { ConsistencyGoal("c$it", name = "Habit $it", start = start, runsPerWeek = 3) }
        val plan = Engine.build(State(goals = listOf(half(LocalDate.of(2027, 3, 21))) + sides), start.plusWeeks(3))
        assertEquals(11, plan.standings.size)
    }

    @Test fun nothingBreaksBeforeTheGoalStarts() {
        val plan = Engine.build(State(goals = listOf(half(LocalDate.of(2027, 3, 21)))), start.minusDays(5))
        assertTrue(plan.standings.single().phrase.startsWith("Starts "))
    }

    @Test fun loggingTodaysRunMovesTheVolumeTotalByExactlyItsDistance() {
        // regression: an unmarked run today used to count as already done (finish review, 12 Dec 2026)
        val today = start.plusWeeks(3).plusDays(5)
        val goals = listOf(half(LocalDate.of(2027, 3, 21)), VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1)))
        val before = Engine.build(State(goals = goals), today)
        val planned = before.day(today)!!.session
        if (!planned.isRun) return
        val after = Engine.build(State(goals = goals, log = mapOf(today to LogEntry(Status.DONE, 4.2))), today)
        val done = { p: Plan -> Standings.kmDone(State(goals = goals, log = if (p === after) mapOf(today to LogEntry(Status.DONE, 4.2)) else emptyMap()), p, start, today, today) }
        assertEquals(4.2, done(after) - done(before), 1e-9)
    }

    @Test fun titlesNeverSplitANumberFromItsUnit() {
        val plan = Engine.build(State(goals = listOf(half(LocalDate.of(2027, 3, 21)))), start)
        plan.weeks.flatMap { it.days }.map { it.session.title }.forEach { t ->
            assertTrue("\"$t\" has a breakable number–unit gap", !Regex("\\d (km|min|strides|m|s)\\b").containsMatchIn(t))
        }
    }

    /** Seen on the emulator (12 Dec, two days before the plan): nothing may read as behind, and dates read as words. */
    @Test fun goalsThatHaveNotStartedSayWhenTheyStart() {
        val start = LocalDate.of(2026, 12, 14)
        val today = LocalDate.of(2026, 12, 12)
        val state = State(goals = listOf(
            RaceGoal("h", name = "Half", start = start, distanceM = 21_097.5, raceDate = LocalDate.of(2027, 3, 21), targetSec = 115 * 60,
                fitness = Fitness(Result(10_000.0, 52 * 60 + 30), 30.0)),
            VolumeGoal("v", name = "1,000 km in 2027", start = LocalDate.of(2027, 1, 1), targetKm = 1000.0, end = LocalDate.of(2027, 12, 31), weeklyKm = 22.0),
            ConsistencyGoal("c", name = "4 runs a week", start = start, runsPerWeek = 4)))
        val plan = Engine.build(state, today)
        val (race, vol, cons) = listOf("h", "v", "c").map { plan.standing(it)!! }
        assertEquals("Starts Mon 14\u00A0Dec", race.phrase)
        assertEquals("Starts Fri 1\u00A0Jan", vol.phrase)
        assertEquals("Starts Mon 14\u00A0Dec", cons.phrase)
        listOf(race, vol, cons).forEach {
            assertEquals(0.0, it.rail, 0.0)
            assertTrue(it.atRisk == null && it.history.isEmpty())
            assertTrue("no ISO dates: ${it.context}", !Regex("""\d{4}-\d{2}-\d{2}""").containsMatchIn(it.context))
        }
        assertEquals("Race day Sun 21\u00A0Mar", race.context)
        assertTrue(vol.context, vol.context.startsWith("1,000\u00A0km in 365\u00A0days"))
        assertEquals("4\u00A0runs a week", cons.context)
    }

    /** Seen on the emulator (edge_long_text, 31 Dec inside a 24 Dec - 2 Jan break). */
    @Test fun aWeekInsideABreakSaysSoInsteadOfEasedBack() {
        val goal = half(LocalDate.of(2027, 3, 21))
        val brk = Break("x", "Christmas", start.plusWeeks(2).plusDays(3), start.plusWeeks(4).plusDays(1), mode = BreakMode.EASY_IF_POSSIBLE)
        val plan = Engine.build(State(goals = listOf(goal), breaks = listOf(brk)), start.plusWeeks(3).plusDays(4))
        val noted = plan.weeks.filter { w -> w.days.any { it.brk != null } && w.note != null }
        assertTrue("a long break leaves the runner behind, so some break week carries a note", noted.isNotEmpty())
        noted.forEach { w -> assertTrue("week ${w.index}: \"${w.note}\"", w.note!!.startsWith("Break until")) }
    }

    /** Seen in CI: a break planned from next Monday left that week without its note (the plan hadn't moved yet). */
    @Test fun aWeekWithAPlannedBreakSaysSoBeforeItStarts() {
        val goal = half(LocalDate.of(2027, 3, 21))
        val brk = Break("x", "Tokyo", start.plusWeeks(1), start.plusWeeks(1).plusDays(3), mode = BreakMode.EASY_IF_POSSIBLE)
        val plan = Engine.build(State(goals = listOf(goal), breaks = listOf(brk)), start)
        val week = plan.weeks.first { w -> w.days.any { it.brk != null } }
        assertTrue("week ${week.index}: \"${week.note}\"", week.note?.startsWith("Break until") == true)
    }

    /** D50 number rules: one number per phrase, no decimals on long goals, predictions to the minute. */
    @Test fun phrasesAndFactsFollowTheNumberRules() {
        val today = start.plusWeeks(5).plusDays(5)
        val goals = listOf(
            RaceGoal("h", name = "Half", start = start, distanceM = 21_097.5, raceDate = LocalDate.of(2027, 3, 21), targetSec = 115 * 60,
                fitness = Fitness(Result(10_000.0, 52 * 60 + 30), 30.0)),
            VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1)),
            ConsistencyGoal("c", name = "4 runs", start = start, runsPerWeek = 4))
        val plan = Engine.build(State(goals = goals, log = mapOf(start.plusDays(1) to LogEntry(Status.DONE, 7.3))), today)
        plan.standings.forEach { s ->
            assertTrue("one number at most: \"${s.phrase}\"", Regex("""\d+(\.\d+)?""").findAll(s.phrase).count() <= 1)
            assertTrue("at most three facts for ${s.name}", s.facts.size in 1..3)
        }
        val vol = plan.standing("v")!!
        assertTrue("no decimals on a 1,000 km goal: \"${vol.phrase}\"", !vol.phrase.contains('.'))
        assertTrue(vol.facts.all { !it.value.contains(Regex("""\d\.\d""")) })
        val race = plan.standing("h")!!.facts
        assertEquals("If you raced today", race[0].label)
        assertTrue("to the minute: ${race[0].value}", Regex("""^\d:\d\d$""").matches(race[0].value))
        assertTrue(race[0].note!!.endsWith("target"))
        assertEquals("Race day", race[1].label)
        assertEquals("This week", plan.standing("c")!!.facts[0].label)
    }
}
