package app.slothandsteady.engine

/** Return-from-injury and beginner ladder (lld/04-engine.md section 1). */
object BuildUp {
    data class Stage(val name: String, val run: (Int) -> Session)

    private fun runWalk(run: Int, km: Double) = Session(SessionType.RUN_WALK, "Run-walk ${kmText(km)}\u00A0km",
        "$run min run / 1 min walk. Stop if anything hurts.", km, pace = Pace.RUN_WALK)
    private fun continuous(min: Int) = Session(SessionType.EASY, "Easy run $min\u00A0min", "Continuous, conversational.",
        roundHalf(min / 7.0), minutes = min, pace = Pace.EASY)

    val STAGES: List<Stage> = listOf(
        Stage("Walking") { k -> Session(SessionType.WALK, "Brisk walk ${30 + 5 * k}\u00A0min", "No running yet.", minutes = 30 + 5 * k) },
        Stage("Run-walk 4/1") { runWalk(4, 3.0) },
        Stage("Run-walk 5/1") { runWalk(5, 4.0) },
        Stage("Run-walk 6/1") { runWalk(6, 5.0) },
        Stage("Continuous 20 min") { continuous(20) },
        Stage("Continuous 30 min") { continuous(30) },
        Stage("Continuous 40 min") { continuous(40) },
    )

    const val READINESS = "Stairs feel normal, calves and quads aren't tight, and 10 single-leg hops each side don't hurt."

    /** One week at [stage], laid out on the runner's days (at most 4 sessions). */
    fun week(stage: Int, t: TrainingDays): List<Session> {
        val layout = Layout(t.copy(perWeek = t.perWeek.coerceAtMost(4)))
        val s = MutableList(7) { Session.REST }
        val days = layout.runDays.sorted()
        days.forEachIndexed { k, day -> s[day] = STAGES[stage].run(k) }
        // the readiness check rides on the week's last session
        val last = days.last()
        s[last] = s[last].copy(readinessCheck = true, detail = (s[last].detail + " Then the readiness check.").trim())
        // recovery strength on the first two non-run days
        layout.restDays.take(2).forEach { s[it] = Session(SessionType.STRENGTH, "Strength R", "Recovery routine, 20–25 min.", strength = "R") }
        return s
    }
}
