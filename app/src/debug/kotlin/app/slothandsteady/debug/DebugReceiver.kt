package app.slothandsteady.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.slothandsteady.SlothApp
import app.slothandsteady.reminders.Reminders
import app.slothandsteady.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Test hooks for the emulator, debug builds only (lld/12-ui-testing.md, phase 5; commands in CLAUDE.md):
 *
 *   adb shell am broadcast -a app.slothandsteady.debug.FIRE_MORNING   -p app.slothandsteady.debug
 *   adb shell am broadcast -a app.slothandsteady.debug.FIRE_EVENING   -p app.slothandsteady.debug
 *   adb shell am broadcast -a app.slothandsteady.debug.REFRESH_WIDGET -p app.slothandsteady.debug
 *   adb shell am broadcast -a app.slothandsteady.debug.PIN_WIDGET     -p app.slothandsteady.debug   # launcher's "Add to home screen" prompt
 *
 * The result line (`data="..."`) says what happened, including why nothing was posted.
 */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            val result = try {
                when (intent.action) {
                    FIRE_MORNING -> { Reminders.showMorning(ctx); "morning reminder: ${why(true)}" }
                    FIRE_EVENING -> { Reminders.showEvening(ctx); "evening reminder: ${why(false)}" }
                    REFRESH_WIDGET -> { TodayWidget.refresh(ctx); "widget refreshed" }
                    PIN_WIDGET -> {
                        val m = ctx.getSystemService(android.appwidget.AppWidgetManager::class.java)
                        if (m.isRequestPinAppWidgetSupported) {
                            m.requestPinAppWidget(android.content.ComponentName(ctx, app.slothandsteady.widget.TodayWidgetReceiver::class.java), null, null)
                            "pin requested: confirm on the launcher"
                        } else "this launcher can't pin widgets"
                    }
                    else -> "unknown action ${intent.action}"
                }
            } catch (e: Exception) { "failed: $e" }
            pending.resultData = result
            pending.finish()
        }
    }

    /** Mirrors the rules in Reminders, so a silent no-op is explained instead of looking like a bug. */
    private fun why(morning: Boolean): String {
        val today = LocalDate.now()
        val day = SlothApp.model.plan(today).day(today) ?: return "nothing posted (no plan for today)"
        return when {
            !day.session.actionable -> "nothing posted (${day.session.title}: a rest or break day)"
            !morning && day.entry != null -> "nothing posted (today is already logged)"
            else -> "posted (${day.session.title}); if it's not showing, notifications may not be allowed"
        }
    }

    companion object {
        const val FIRE_MORNING = "app.slothandsteady.debug.FIRE_MORNING"
        const val FIRE_EVENING = "app.slothandsteady.debug.FIRE_EVENING"
        const val REFRESH_WIDGET = "app.slothandsteady.debug.REFRESH_WIDGET"
        const val PIN_WIDGET = "app.slothandsteady.debug.PIN_WIDGET"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
