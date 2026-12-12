package app.slothandsteady.data

import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.Fitness
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.VolumeGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class StateStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val start = LocalDate.of(2026, 12, 14)
    private val sample = State(goals = listOf(
        RaceGoal("r", name = "Marathon", start = start, distanceM = 42_195.0, raceDate = LocalDate.of(2027, 12, 5), targetSec = 14_400, fitness = Fitness(weeklyKm = 25.0)),
        VolumeGoal("v", name = "1,000 km", start = start, targetKm = 1000.0, end = start.plusYears(1)),
    ))

    @Test fun firstRunIsEmpty() {
        val loaded = StateStore(tmp.root).load()
        assertTrue(loaded.firstRun); assertEquals(State(), loaded.state)
    }

    @Test fun roundTrips() {
        val store = StateStore(tmp.root)
        val s = Actions.setStatus(sample, start.plusDays(1), Status.DONE, 6.2, 2210)
        store.save(s)
        assertEquals(s, StateStore(tmp.root).load().state)
    }

    @Test fun corruptFileFallsBackToTheBackup() {
        val store = StateStore(tmp.root)
        store.save(sample)
        val newer = Actions.setStatus(sample, start, Status.SKIPPED)
        store.save(newer)                                   // sample is now the backup
        File(tmp.root, "state.json").writeText("{ not json")
        val loaded = StateStore(tmp.root).load()
        assertTrue(loaded.recoveredFromBackup)
        assertEquals(sample, loaded.state)
    }

    @Test fun unknownFieldsAreIgnored() {
        File(tmp.root, "state.json").writeText("""{"schema":1,"future":"field","goals":[]}""")
        val loaded = StateStore(tmp.root).load()
        assertFalse(loaded.recoveredFromBackup); assertEquals(State(), loaded.state)
    }

    @Test fun modelSavesAndRebuildsQuickly() {
        val model = AppModel(StateStore(tmp.root)) { start.plusWeeks(20) }
        var notified = 0
        model.onChange { notified++ }
        model.update { sample }
        repeat(3) { model.plan() }                          // warm up
        val t0 = System.nanoTime()
        Engine.build(model.state.value, start.plusWeeks(20))
        val ms = (System.nanoTime() - t0) / 1e6
        assertTrue("one-year plan rebuilt in $ms ms", ms < 50)
        assertEquals(1, notified)
        assertEquals(sample, StateStore(tmp.root).load().state)
    }
}
