package app.slothandsteady.fixtures

import app.slothandsteady.engine.Break
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakMode
import app.slothandsteady.engine.BreakReason
import app.slothandsteady.engine.ConsistencyGoal
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.Fitness
import app.slothandsteady.engine.LogEntry
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.Result
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.TrainingDays
import app.slothandsteady.engine.VolumeGoal
import java.time.LocalDate
import java.util.Random

/**
 * Shared test states (lld/12-ui-testing.md, phase 6), built from the real engine types so they can't drift
 * from the schema. Each has a fixed "today": screenshot tests render at it, and `tools/seed` sets the
 * emulator clock to it, so a state looks the same in both layers.
 *
 * The JSON copies in app/src/test/resources/fixtures/ are generated from here and checked by FixturesTest.
 * After changing a fixture: ./gradlew :app:testDebugUnitTest --tests '*FixturesTest*' -Pfixtures.write=true
 */
data class Fixture(val name: String, val today: LocalDate, val about: String, val state: State)

object Fixtures {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /**
     * Logs every planned run before [today]: done at the planned distance, except dates in [skip] and a
     * deterministic [skipRate] share, so history looks lived-in but is identical on every run.
     */
    private fun lived(state: State, today: LocalDate, skip: Set<LocalDate> = emptySet(), skipRate: Double = 0.0, seed: Long = 7): State {
        val plan = Engine.build(state, today)
        val rnd = Random(seed)
        val log = state.log.toMutableMap()
        plan.weeks.flatMap { it.days }.filter { it.date.isBefore(today) && it.session.isRun && it.brk == null && it.date !in log }.forEach { day ->
            log[day.date] = if (day.date in skip || rnd.nextDouble() < skipRate) LogEntry(Status.SKIPPED)
            else LogEntry(Status.DONE, km = day.session.km.takeIf { it > 0 }?.let { Math.round(it * (0.95 + rnd.nextDouble() * 0.1) * 10) / 10.0 })
        }
        return state.copy(log = log)
    }

    private val half = RaceGoal("h", Role.MAIN, "Half under 1:55", d(2026, 12, 14), 21_097.5, d(2027, 3, 21), 115 * 60,
        Fitness(Result(10_000.0, 52 * 60 + 30), 30.0))
    private val thousand = VolumeGoal("v", Role.SIDE, "1,000 km in 2027", d(2027, 1, 1), 1000.0, d(2027, 12, 31), 22.0)
    private val fourRuns = ConsistencyGoal("c", Role.SIDE, "4 runs a week", d(2026, 12, 14), 4)

    val all: List<Fixture> = listOf(
        Fixture("first_run", d(2026, 12, 14), "No goals; setup not done", State()),

        Fixture("fresh_plan", d(2026, 12, 15), "Half-marathon goal just set; Tuesday of week 1, nothing logged",
            State(goals = listOf(half))),

        Fixture("mid_plan", d(2027, 1, 23), "Saturday of week 6: three lanes, mostly done with a few skips, a flu break behind",
            lived(State(goals = listOf(half, thousand, fourRuns),
                breaks = listOf(Break("f", "Flu", d(2027, 1, 6), d(2027, 1, 10), kind = BreakKind.AFTER, reason = BreakReason.ILLNESS))),
                d(2027, 1, 23), skip = setOf(d(2026, 12, 23), d(2027, 1, 21)))),

        Fixture("on_break", d(2027, 2, 3), "Wednesday in the middle of a planned week away (easy runs if possible)",
            lived(State(goals = listOf(half, fourRuns),
                breaks = listOf(Break("t", "Tokyo", d(2027, 2, 1), d(2027, 2, 7), mode = BreakMode.EASY_IF_POSSIBLE))),
                d(2027, 2, 3), skipRate = 0.1)),

        Fixture("at_risk", d(2027, 4, 14), "A half target far beyond current fitness and a distance goal that needs unsafe weeks",
            lived(State(goals = listOf(
                RaceGoal("h", Role.MAIN, "Half under 1:30", d(2027, 3, 1), 21_097.5, d(2027, 6, 20), 90 * 60, Fitness(Result(10_000.0, 55 * 60), 20.0)),
                VolumeGoal("v", Role.SIDE, "2,000 km in 2027", d(2027, 1, 1), 2000.0, d(2027, 12, 31), 15.0))),
                d(2027, 4, 14), skipRate = 0.25)),

        Fixture("year_of_logs", d(2026, 12, 12), "A year of history: marathon plan since January, a distance and a habit lane (density and speed)",
            lived(State(goals = listOf(
                RaceGoal("m", Role.MAIN, "Marathon under 4:00", d(2026, 1, 5), 42_195.0, d(2026, 12, 20), 4 * 3600, Fitness(Result(21_097.5, 2 * 3600 + 5 * 60), 35.0)),
                VolumeGoal("v", Role.SIDE, "2,000 km in 2026", d(2026, 1, 1), 2000.0, d(2026, 12, 31), 30.0),
                ConsistencyGoal("c", Role.SIDE, "5 runs a week", d(2026, 1, 5), 5)),
                breaks = listOf(
                    Break("s", "Summer in Goa", d(2026, 6, 8), d(2026, 6, 14), mode = BreakMode.EASY_IF_POSSIBLE),
                    Break("i", "Calf strain", d(2026, 8, 17), d(2026, 8, 30), kind = BreakKind.AFTER, reason = BreakReason.INJURY)),
                training = TrainingDays(5, 7)),
                d(2026, 12, 12), skipRate = 0.12, seed = 2026)),

        Fixture("edge_long_text", d(2027, 12, 31), "Longest realistic names, a leap-day race, a break across New Year",
            lived(State(goals = listOf(
                RaceGoal("h", Role.MAIN, "Leap-day half marathon along the Sabarmati riverfront, finally under two hours", d(2027, 12, 6), 21_097.5,
                    d(2028, 2, 29), 7140, Fitness(Result(5_000.0, 27 * 60 + 40), 25.0)),
                VolumeGoal("v", Role.SIDE, "Run the full length of the Ganga, about 2,525 km, over the next twelve months", d(2027, 12, 1), 2525.0, d(2028, 11, 30), 25.0),
                ConsistencyGoal("c", Role.SIDE, "Six mornings a week before the office, rain or shine", d(2027, 12, 6), 6)),
                breaks = listOf(Break("y", "Christmas and New Year with the whole extended family in the hills", d(2027, 12, 24), d(2028, 1, 2),
                    mode = BreakMode.EASY_IF_POSSIBLE))),
                d(2027, 12, 31), skipRate = 0.15)),
    )

    fun named(name: String): Fixture = all.first { it.name == name }
}
