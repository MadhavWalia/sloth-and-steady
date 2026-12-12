package app.slothandsteady.ui

import app.slothandsteady.engine.Break
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakReason
import app.slothandsteady.engine.ConsistencyGoal
import app.slothandsteady.engine.Fitness
import app.slothandsteady.engine.LogEntry
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.Result
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.TrainingDays
import app.slothandsteady.engine.VolumeGoal
import java.time.LocalDate

/** Synthetic sample data for screenshot tests (not real training data). */
object Samples {
    val start: LocalDate = LocalDate.of(2026, 12, 14)
    val today: LocalDate = LocalDate.of(2027, 1, 23)          // a Saturday, week 6
    val state = State(
        goals = listOf(
            RaceGoal("h", name = "Half under 1:55", start = start, distanceM = 21_097.5, raceDate = LocalDate.of(2027, 3, 21),
                targetSec = 115 * 60, fitness = Fitness(Result(10_000.0, 52 * 60 + 30), 30.0)),
            VolumeGoal("v", name = "1,000 km in 2027", start = LocalDate.of(2027, 1, 1), targetKm = 1000.0, end = LocalDate.of(2027, 12, 31), weeklyKm = 22.0),
            ConsistencyGoal("c", name = "4 runs a week", start = start, runsPerWeek = 4),
        ),
        breaks = listOf(Break("f", "Flu", LocalDate.of(2027, 1, 6), LocalDate.of(2027, 1, 10), kind = BreakKind.AFTER, reason = BreakReason.ILLNESS)),
        log = mapOf(LocalDate.of(2027, 1, 19) to LogEntry(Status.DONE, 6.1, 2290), LocalDate.of(2027, 1, 21) to LogEntry(Status.SKIPPED)),
        training = TrainingDays(4, 7),
    )
}
