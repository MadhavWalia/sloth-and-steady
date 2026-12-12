package app.slothandsteady.engine

import java.time.LocalDate
import java.util.UUID

/** Every change the runner can make, as a pure State → State function. */
object Actions {
    fun newId(): String = UUID.randomUUID().toString().take(8)

    /** Mark a day done (optionally with distance and time), skipped, or clear it (null). */
    fun setStatus(s: State, date: LocalDate, status: Status?, km: Double? = null, sec: Int? = null): State =
        if (status == null) s.copy(log = s.log - date)
        else s.copy(log = s.log + (date to LogEntry(status, km, sec)))

    /** Done ↔ cleared, for one-tap Done on the widget and Today. */
    fun toggleDone(s: State, date: LocalDate): State =
        if (s.log[date]?.status == Status.DONE) setStatus(s, date, null) else setStatus(s, date, Status.DONE, s.log[date]?.km, s.log[date]?.sec)

    /** Log a timed result (time trial or race); it also marks the day done and updates fitness. */
    fun logResult(s: State, date: LocalDate, distanceM: Double, sec: Int): State =
        s.copy(results = s.results + (date to Result(distanceM, sec, date)),
            log = s.log + (date to LogEntry(Status.DONE, distanceM / 1000, sec)))

    fun clearResult(s: State, date: LocalDate): State = s.copy(results = s.results - date)

    fun upsertBreak(s: State, b: Break): State = s.copy(breaks = s.breaks.filter { it.id != b.id } + b)
    fun removeBreak(s: State, id: String): State = s.copy(breaks = s.breaks.filter { it.id != id })

    /** Swap two days of one week. Swapping back removes the swap. */
    fun swap(s: State, a: LocalDate, b: LocalDate): State {
        val existing = s.swaps.firstOrNull { (it.a == a && it.b == b) || (it.a == b && it.b == a) }
        return if (existing != null) s.copy(swaps = s.swaps - existing) else s.copy(swaps = s.swaps + Swap(a, b))
    }

    fun setCheck(s: State, date: LocalDate, passed: Boolean): State = s.copy(checks = s.checks + (date to passed))

    /** Add or replace a goal. A new main goal demotes nothing: the old main is removed (one main goal, D9). */
    fun upsertGoal(s: State, g: Goal): State {
        val others = s.goals.filter { it.id != g.id && !(g.role == Role.MAIN && it.role == Role.MAIN) }
        return s.copy(goals = listOf(g).filter { it.role == Role.MAIN } + others + listOf(g).filter { it.role == Role.SIDE })
    }

    fun removeGoal(s: State, id: String): State = s.copy(goals = s.goals.filter { it.id != id })

    fun setTraining(s: State, t: TrainingDays): State = s.copy(training = t)
    fun setSettings(s: State, settings: Settings): State = s.copy(settings = settings)

    /** Imported runs never overwrite a manual entry, and hidden ones never come back (lld/04-engine.md section 7). */
    fun importRun(s: State, date: LocalDate, km: Double, sec: Int, hcId: String): State {
        if (hcId in s.hcHidden) return s
        val existing = s.log[date]
        if (existing != null && existing.source == Source.MANUAL) return s
        if (existing != null && existing.source == Source.HEALTH_CONNECT && (existing.km ?: 0.0) >= km) return s   // keep the longest
        return s.copy(log = s.log + (date to LogEntry(Status.DONE, km, sec, Source.HEALTH_CONNECT, hcId)))
    }

    /** Deleting an imported run hides it so the next sync doesn't bring it back. */
    fun deleteImported(s: State, date: LocalDate): State {
        val e = s.log[date] ?: return s
        return if (e.source == Source.HEALTH_CONNECT && e.hcId != null) s.copy(log = s.log - date, hcHidden = s.hcHidden + e.hcId) else s.copy(log = s.log - date)
    }
}
