package app.slothandsteady

import android.app.Application
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.health.HealthConnectSection
import app.slothandsteady.reminders.Reminders
import app.slothandsteady.ui.you.youExtras
import app.slothandsteady.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SlothApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        model = AppModel(StateStore(filesDir))
        Reminders.ensureChannel(this)
        Reminders.schedule(this, model.state.value.settings)
        // Every saved change refreshes the widget and reschedules reminders (lld/03-architecture.md).
        model.onChange { state ->
            Reminders.schedule(this, state.settings)
            scope.launch { TodayWidget.refresh(this@SlothApp) }
        }
        youExtras = { m, s -> HealthConnectSection(m, s) }
    }

    companion object {
        lateinit var model: AppModel
            internal set
        /** Today's date; tests pin it. */
        var today: () -> java.time.LocalDate = java.time.LocalDate::now
            internal set
    }
}
