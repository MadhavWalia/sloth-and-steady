package app.slothandsteady.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The one-goal screens' summaries (D62): the lap, the countdown, the week's ledger, the last run, the rest reason. */
class DigestTest {
    private val start = LocalDate.of(2026, 12, 14)   // a Monday
    private val race = RaceGoal("r", Role.MAIN, "Half under 1:55", start, 21_097.5, start.plusWeeks(13).plusDays(6), 115 * 60,
        Fitness(Result(5_000.0, 25 * 60), 25.0, Level.INTERMEDIATE))
    private val state = State(goals = listOf(race))

    private fun plan(s: State = state, today: LocalDate) = Engine.build(s, today)
    private fun firstDay(p: Plan, from: LocalDate, pred: (Day) -> Boolean) = p.weeks.flatMap { it.days }.first { !it.date.isBefore(from) && pred(it) }

    // ---------- lap ----------

    @Test fun raceLapRunsFromThePlansMondayToRaceDay() {
        val lap = Digest.lap(race, start)
        assertEquals(0.0, lap.at, 1e-9)
        assertEquals(14, lap.weeks)
        assertEquals(LapKind.RACE, lap.kind)
        assertEquals(1.0, Digest.lap(race, race.raceDate).at, 1e-9)
        assertEquals(1.0, Digest.lap(race, race.raceDate.plusDays(30)).at, 1e-9)
        assertEquals(0.0, Digest.lap(race, start.minusDays(10)).at, 1e-9)
        val mid = Digest.lap(race, start.plusDays(48))
        assertEquals(48.0 / 97, mid.at, 1e-9)
    }

    @Test fun goalsWithoutAnEndDateLapThisMonth() {
        val habit = ConsistencyGoal("c", Role.SIDE, "4 runs a week", start, 4)
        val lap = Digest.lap(habit, LocalDate.of(2027, 2, 15))
        assertEquals(LapKind.MONTH, lap.kind)
        assertEquals(LocalDate.of(2027, 2, 1), lap.start)
        assertEquals(LocalDate.of(2027, 2, 28), lap.end)
        assertEquals(0, lap.weeks)
        assertEquals(14.0 / 27, lap.at, 1e-9)
        assertEquals(LapKind.MONTH, Digest.lap(BuildUpGoal("b", Role.MAIN, "Back to 5K", start), start).kind)
        assertEquals(LapKind.END, Digest.lap(habit.copy(end = LocalDate.of(2027, 6, 30)), start).kind)
    }

    @Test fun everyStandingCarriesItsLap() {
        val volume = VolumeGoal("v", Role.SIDE, "800 km by June", start, 800.0, LocalDate.of(2027, 6, 30))
        val p = plan(state.copy(goals = listOf(race, volume)), start.plusDays(40))
        assertTrue(p.standings.all { it.lap != null })
        assertEquals(LapKind.END, p.standing("v")!!.lap!!.kind)
    }

    @Test fun countdownSaysWeeksThenDaysThenToday() {
        val lap = Digest.lap(race, start)
        assertEquals(Countdown("14", "weeks to race day"), lap.countdown(start))
        assertEquals(Countdown("13", "days to race day"), lap.countdown(race.raceDate.minusDays(13)))
        assertEquals(Countdown("1", "day to race day"), lap.countdown(race.raceDate.minusDays(1)))
        assertEquals(Countdown("Today", "is race day"), lap.countdown(race.raceDate))
        assertEquals("Done", lap.countdown(race.raceDate.plusDays(1)).figure)
    }

    // ---------- milestones and the long run ----------

    @Test fun nextMilestoneIsTheFirstOneStillToCome() {
        val p = plan(today = start)
        val m = Digest.nextMilestone(p, start)!!
        assertEquals(p.milestones.minOf { it.date }, m.date)
        val last = p.milestones.maxOf { it.date }
        assertEquals(last, Digest.nextMilestone(p, last)!!.date)
        assertNull(Digest.nextMilestone(p, last.plusDays(1)))
    }

    @Test fun nextLongRunIsFromTodayOn() {
        val p = plan(today = start)
        val long = Digest.nextLongRun(p, start)!!
        assertEquals(SessionType.LONG, long.session.type)
        assertEquals(long.date, Digest.nextLongRun(p, long.date)!!.date)
        assertTrue(Digest.nextLongRun(p, long.date.plusDays(1))!!.date.isAfter(long.date))
    }

    // ---------- the week ----------

    @Test fun ledgerCountsLoggedRunsAndUnmarkedPastOnes() {
        val p0 = plan(today = start)
        val week = p0.weeks[2]
        val runs = week.days.filter { it.original.isRun }
        val logged = state.copy(log = mapOf(runs[0].date to LogEntry(Status.DONE, km = 5.2), runs[1].date to LogEntry(Status.SKIPPED)))
        val today = runs[2].date
        val p = plan(logged, today)
        val l = Digest.ledger(logged, p, today)!!
        assertEquals(runs.size, l.runsPlanned)
        assertEquals(1, l.runsDone)                       // run 0 logged; run 1 skipped; run 2 is today and unmarked
        assertEquals(5.2, l.kmDone, 1e-9)
        assertEquals(week.plannedKm, l.kmPlanned, 1e-9)
        assertEquals(runs.drop(3).map { it.date }, l.toGo.map { it.date })
        // the next day, today's run counts by Sub4's rule (unmarked past run day)
        val l2 = Digest.ledger(logged, plan(logged, today.plusDays(1)), today.plusDays(1))!!
        assertEquals(2, l2.runsDone)
    }

    @Test fun ledgerIsNullOutsideThePlan() {
        assertNull(Digest.ledger(state, plan(today = start), race.raceDate.plusWeeks(2)))
    }

    // ---------- last run ----------

    @Test fun lastRunIsTheLatestDoneRunWithItsPace() {
        val p0 = plan(today = start)
        val runs = p0.weeks[1].days.filter { it.session.isRun }
        val log = mapOf(
            runs[0].date to LogEntry(Status.DONE, km = 6.0, sec = 39 * 60, source = Source.HEALTH_CONNECT),
            runs[1].date to LogEntry(Status.SKIPPED),
        )
        val s = state.copy(log = log)
        val today = runs[1].date.plusDays(1)
        val last = Digest.lastRun(s, plan(s, today), today)!!
        assertEquals(runs[0].date, last.date)
        assertEquals(6.0, last.km, 1e-9)
        assertEquals(390, last.secPerKm)
        assertTrue(last.imported)
        assertNull(Digest.lastRun(state, plan(today = today), today))   // nothing logged: the row is hidden
    }

    @Test fun lastRunWithoutKmUsesThePlannedDistance() {
        val p0 = plan(today = start)
        val run = p0.weeks[0].days.first { it.session.isRun && it.session.km > 0 }
        val s = state.copy(log = mapOf(run.date to LogEntry(Status.DONE)))
        val last = Digest.lastRun(s, plan(s, run.date), run.date)!!
        assertEquals(run.session.km, last.km, 1e-9)
        assertNull(last.secPerKm)
    }

    // ---------- rest reason ----------

    @Test fun restReasonComesFromTheSessionsAround() {
        val p = plan(today = start)
        val rests = p.weeks.flatMap { it.days }.filter { it.session.type == SessionType.REST && it.brk == null }
        assertTrue(rests.isNotEmpty())
        for (r in rests) {
            val reason = Digest.restReason(p, r.date)
            assertTrue("a reason on ${r.date}", !reason.isNullOrBlank())
            val next = p.day(r.date.plusDays(1))?.session
            if (next?.type == SessionType.LONG) assertEquals("Fresh legs for tomorrow's long run.", reason)
            if (next?.type == SessionType.RACE) assertTrue(reason!!.startsWith("Race tomorrow"))
        }
        val run = firstDay(p, start) { it.session.isRun }
        assertNull(Digest.restReason(p, run.date))
    }

    @Test fun noRestReasonOnABreakOrBeforeThePlanStarts() {
        val late = race.copy(start = start.plusDays(3))
        val s = State(goals = listOf(late))
        assertNull(Digest.restReason(plan(s, start), start))            // "Plan starts Thu 17 Dec"
        val brk = Break("b", "Tokyo", start, start.plusDays(6))
        val s2 = state.copy(breaks = listOf(brk))
        val p2 = plan(s2, start)
        for (d in 0..6L) assertNull(Digest.restReason(p2, start.plusDays(d)))
    }

    @Test fun hardWordsReadAsPhrases() {
        assertEquals("hills", Digest.hardWord(Session(SessionType.QUALITY, "Hills 6 × 45 s")))
        assertEquals("tempo run", Digest.hardWord(Session(SessionType.QUALITY, "Tempo 20 min")))
        assertEquals("goal-pace run", Digest.hardWord(Session(SessionType.QUALITY, "Goal pace 3 × 2 km")))
        assertEquals("long run", Digest.hardWord(Session(SessionType.LONG, "Long run 14 km")))
        assertEquals("time trial", Digest.hardWord(Session(SessionType.TIME_TRIAL, "5K time trial")))
    }
}
