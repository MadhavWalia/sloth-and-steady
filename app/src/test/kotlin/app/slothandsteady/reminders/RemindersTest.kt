package app.slothandsteady.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.slothandsteady.SlothApp
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Fitness
import app.slothandsteady.engine.RaceGoal
import app.slothandsteady.engine.Settings
import app.slothandsteady.engine.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemindersTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        // a plan with a run today, whatever today is
        val today = LocalDate.now()
        val goal = RaceGoal("r", name = "10K", start = today.minusDays(today.dayOfWeek.value - 1L), distanceM = 10_000.0,
            raceDate = today.plusWeeks(12), fitness = Fitness(weeklyKm = 30.0))
        SlothApp.model = AppModel(StateStore(tmp.root).also { it.save(State(goals = listOf(goal))) })
    }

    @Test fun schedulesMorningEveningAndMidnight() {
        Reminders.schedule(ctx, Settings())
        assertEquals(3, shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
        Reminders.schedule(ctx, Settings(morning = Settings().morning.copy(on = false), evening = Settings().evening.copy(on = false)))
        assertEquals("midnight refresh only", 1, shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }

    @Test fun eveningCheckInHasDoneAndSkipped() {
        val today = LocalDate.now()
        val day = SlothApp.model.plan(today).day(today)!!
        Reminders.showEvening(ctx)
        val posted = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications
        if (!day.session.actionable) { assertTrue(posted.isEmpty()); return }
        val n = posted.single()
        assertNotNull(n.actions)
        assertEquals(listOf("Done", "Skipped"), n.actions.map { it.title.toString() })
    }
}
