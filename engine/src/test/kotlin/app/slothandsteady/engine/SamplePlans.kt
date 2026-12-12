package app.slothandsteady.engine

import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Writes readable sample plans to engine/build/samples/ (copied into lld/samples/).
 * Synthetic examples, for checking that plans read sensibly; not real training data.
 */
class SamplePlans {
    private val dm = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val start = LocalDate.of(2026, 12, 14)

    private fun render(title: String, state: State, today: LocalDate): String = buildString {
        val plan = Engine.build(state, today)
        appendLine("# $title")
        appendLine()
        appendLine("Synthetic example. 'Today' is ${dm.format(today)}. Fitness: VDOT ${"%.1f".format(Locale.ROOT, plan.vdot)}.")
        if (plan.compressed) appendLine("The race is closer than the minimum weeks for its distance; the plan is squeezed.")
        appendLine()
        appendLine("## Standing on ${dm.format(today)}")
        plan.standings.forEach { s ->
            appendLine("- ${s.name}: ${s.figure} · ${s.phrase} · ${s.context} · rail ${"%+.2f".format(Locale.ROOT, s.rail)}")
            s.atRisk?.let { appendLine("  - AT RISK: ${it.message}${it.suggestion?.let { x -> " → $x" } ?: ""}") }
        }
        if (plan.milestones.isNotEmpty()) {
            appendLine()
            appendLine("## Milestones")
            plan.milestones.forEach { appendLine("- ${dm.format(it.date)}: ${it.label}") }
        }
        appendLine()
        appendLine("## Weeks")
        for (w in plan.weeks) {
            appendLine()
            val shift = if (w.template != w.index && plan.goal !is BuildUpGoal) " · plan week ${w.template}" else ""
            appendLine("### Week ${w.index} · ${dm.format(w.monday)} · ${w.phase.label}${w.label?.let { " · $it" } ?: ""} · ${kmText(w.plannedKm)} km$shift")
            w.note?.let { appendLine("> $it") }
            for (d in w.days) {
                val mark = when { d.done -> "✓"; d.skipped -> "✕"; else -> " " }
                val pace = plan.paceFor(d.session).let { if (it.isEmpty()) "" else " · $it" }
                val extra = listOfNotNull(d.session.detail.takeIf { it.isNotEmpty() }).joinToString()
                appendLine("- $mark ${dm.format(d.date)}  ${d.session.title}$pace${if (extra.isNotEmpty()) " — $extra" else ""}")
            }
        }
    }

    @Test fun writeSamples() {
        val out = File("build/samples").apply { mkdirs() }

        // 1. Sub-4 marathon, 51 weeks, the old Sub4 scenario: a planned trip and a missed week.
        val marathon = RaceGoal("m", name = "Marathon under 4:00", start = start, distanceM = 42_195.0,
            raceDate = LocalDate.of(2027, 12, 5), targetSec = 4 * 3600, fitness = Fitness(Result(5_000.0, 27 * 60), 20.0, Level.INTERMEDIATE))
        val trip = Break("t", "Trip", LocalDate.of(2027, 1, 30), LocalDate.of(2027, 2, 9))
        val missed = (0..6L).map { LocalDate.of(2027, 3, 8).plusDays(it) }.associateWith { LogEntry(Status.SKIPPED) }
        File(out, "1-marathon-sub4.md").writeText(render("Marathon under 4:00 (5 runs a week)",
            State(goals = listOf(marathon, VolumeGoal("v", name = "1,000 km in 2027", start = LocalDate.of(2027, 1, 1), targetKm = 1000.0, end = LocalDate.of(2027, 12, 31), weeklyKm = 20.0)),
                breaks = listOf(trip), log = missed, training = TrainingDays(5, 7)), LocalDate.of(2027, 3, 24)))

        // 2. Half marathon in 14 weeks with a flu week.
        val half = RaceGoal("h", name = "Half under 1:55", start = start, distanceM = 21_097.5, raceDate = LocalDate.of(2027, 3, 21),
            targetSec = 115 * 60, fitness = Fitness(Result(10_000.0, 52 * 60 + 30), 30.0))
        val flu = Break("f", "Flu", LocalDate.of(2027, 1, 6), LocalDate.of(2027, 1, 10), kind = BreakKind.AFTER, reason = BreakReason.ILLNESS)
        File(out, "2-half-marathon.md").writeText(render("Half marathon under 1:55 (4 runs a week)",
            State(goals = listOf(half, ConsistencyGoal("c", name = "4 runs a week", start = start, runsPerWeek = 4)), breaks = listOf(flu), training = TrainingDays(4, 7)),
            LocalDate.of(2027, 1, 20)))

        // 3. Volume goal as the main goal, with a holiday.
        val volume = VolumeGoal("v", Role.MAIN, "1,000 km in 2027", LocalDate.of(2027, 1, 4), 1000.0, LocalDate.of(2027, 12, 31), weeklyKm = 18.0)
        val holiday = Break("h", "Goa", LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 21))
        File(out, "3-volume-1000km.md").writeText(render("1,000 km in 2027 (4 runs a week)",
            State(goals = listOf(volume), breaks = listOf(holiday)), LocalDate.of(2027, 3, 3)))

        // 4. Return from injury: one failed readiness check, then passes.
        val back = BuildUpGoal("b", name = "Back to 30 min continuous", start = start, fromInjury = true, targetStage = 5)
        var state = State(goals = listOf(back), training = TrainingDays(3, 7))
        val today = start.plusWeeks(5).plusDays(2)
        val checkDays = Engine.build(state, today).weeks.flatMap { it.days }.filter { it.original.readinessCheck }.map { it.date }
        // week 2's check fails, the rest pass (re-derived as the plan shifts)
        repeat(6) {
            val days = Engine.build(state, today).weeks.flatMap { it.days }.filter { it.original.readinessCheck && it.date.isBefore(Engine.mondayOf(today)) }.map { it.date }
            state = state.copy(checks = days.associateWith { d -> d != checkDays[1] })
        }
        File(out, "4-return-from-injury.md").writeText(render("Return from injury to 30 min continuous (3 days a week)", state, today))
    }
}
