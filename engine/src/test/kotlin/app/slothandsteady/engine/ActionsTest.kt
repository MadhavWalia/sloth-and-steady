package app.slothandsteady.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ActionsTest {
    private val d = LocalDate.of(2027, 1, 5)

    @Test fun toggleDoneClearsAndRestores() {
        val s1 = Actions.toggleDone(State(), d)
        assertEquals(Status.DONE, s1.log[d]!!.status)
        assertNull(Actions.toggleDone(s1, d).log[d])
    }

    @Test fun manualEntriesBeatImportsAndHiddenImportsStayHidden() {
        val manual = Actions.setStatus(State(), d, Status.DONE, 5.0)
        assertEquals(manual, Actions.importRun(manual, d, 9.0, 3000, "hc1"))
        val imported = Actions.importRun(State(), d, 9.0, 3000, "hc1")
        assertEquals(Source.HEALTH_CONNECT, imported.log[d]!!.source)
        val deleted = Actions.deleteImported(imported, d)
        assertEquals(deleted, Actions.importRun(deleted, d, 9.0, 3000, "hc1"))
    }

    @Test fun oneMainGoalOnly() {
        val start = LocalDate.of(2026, 12, 14)
        val a = RaceGoal("a", name = "A", start = start, distanceM = 5000.0, raceDate = start.plusWeeks(10))
        val b = BuildUpGoal("b", name = "B", start = start)
        val s = Actions.upsertGoal(Actions.upsertGoal(State(), a), b)
        assertEquals(listOf("b"), s.goals.filter { it.role == Role.MAIN }.map { it.id })
    }

    @Test fun swappingTwiceUndoes() {
        val s = Actions.swap(Actions.swap(State(), d, d.plusDays(1)), d.plusDays(1), d)
        assertEquals(emptyList<Swap>(), s.swaps)
    }
}
