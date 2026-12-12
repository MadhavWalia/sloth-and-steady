package app.slothandsteady.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import app.slothandsteady.MainActivity
import app.slothandsteady.R
import app.slothandsteady.SlothApp
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Settings
import app.slothandsteady.engine.Status
import app.slothandsteady.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Morning session reminder, evening check-in with Done / Skip, and a just-after-midnight widget refresh. */
object Reminders {
    private const val CHANNEL = "training"
    private const val MORNING = "app.slothandsteady.MORNING"
    private const val EVENING = "app.slothandsteady.EVENING"
    private const val MIDNIGHT = "app.slothandsteady.MIDNIGHT"
    const val DONE = "app.slothandsteady.DONE"
    const val SKIP = "app.slothandsteady.SKIP"
    private const val DATE = "date"
    private const val NOTIF_MORNING = 1
    const val NOTIF_EVENING = 2

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Training reminders", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Today's session and the evening check-in" })
    }

    private fun broadcast(ctx: Context, action: String, code: Int, date: LocalDate? = null): PendingIntent =
        PendingIntent.getBroadcast(ctx, code, Intent(ctx, ReminderReceiver::class.java).setAction(action).apply { date?.let { putExtra(DATE, it.toString()) } },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(ctx, 100,
        Intent(ctx, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun nextAt(time: LocalTime): Long {
        val now = LocalDateTime.now()
        var t = LocalDate.now().atTime(time)
        if (!t.isAfter(now.plusSeconds(30))) t = t.plusDays(1)
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun parse(s: String) = runCatching { LocalTime.parse(s) }.getOrDefault(LocalTime.of(6, 0))

    fun schedule(ctx: Context, settings: Settings) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val morning = broadcast(ctx, MORNING, 10); val evening = broadcast(ctx, EVENING, 11); val midnight = broadcast(ctx, MIDNIGHT, 12)
        am.cancel(morning); am.cancel(evening); am.cancel(midnight)
        if (settings.morning.on) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt(parse(settings.morning.time)), morning)
        if (settings.evening.on) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextAt(parse(settings.evening.time)), evening)
        am.setAndAllowWhileIdle(AlarmManager.RTC, nextAt(LocalTime.of(0, 1)), midnight)
    }

    fun showMorning(ctx: Context) {
        val today = LocalDate.now()
        val plan = SlothApp.model.plan(today)
        val s = plan.day(today)?.session ?: return
        if (s.type == SessionType.REST || s.type == SessionType.BREAK) return
        val body = listOf(plan.paceFor(s), s.detail).filter { it.isNotEmpty() }.joinToString("\n")
        notify(ctx, NOTIF_MORNING, "Today: ${s.title}", body, null)
    }

    fun showEvening(ctx: Context) {
        val today = LocalDate.now()
        val day = SlothApp.model.plan(today).day(today) ?: return
        if (!day.session.actionable || day.entry != null) return
        notify(ctx, NOTIF_EVENING, "Log today: ${day.session.title}", "Done or skipped?", today)
    }

    private fun notify(ctx: Context, id: Int, title: String, body: String, logDate: LocalDate?) {
        ensureChannel(ctx)
        val b = Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xFFC2492F.toInt())
            .setContentTitle(title).setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp(ctx)).setAutoCancel(true)
        if (logDate != null) {
            b.addAction(Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_notification), "Done", broadcast(ctx, DONE, 20, logDate)).build())
            b.addAction(Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_notification), "Skipped", broadcast(ctx, SKIP, 21, logDate)).build())
        }
        try { ctx.getSystemService(NotificationManager::class.java).notify(id, b.build()) } catch (_: SecurityException) { /* notifications not allowed */ }
    }

    fun cancel(ctx: Context, id: Int) = ctx.getSystemService(NotificationManager::class.java).cancel(id)

    internal fun handle(ctx: Context, intent: Intent) {
        val date = intent.getStringExtra(DATE)?.let(LocalDate::parse) ?: LocalDate.now()
        when (intent.action) {
            MORNING -> showMorning(ctx)
            EVENING -> showEvening(ctx)
            DONE -> { SlothApp.model.update { Actions.setStatus(it, date, Status.DONE) }; cancel(ctx, NOTIF_EVENING) }
            SKIP -> { SlothApp.model.update { Actions.setStatus(it, date, Status.SKIPPED) }; cancel(ctx, NOTIF_EVENING) }
        }
        schedule(ctx, SlothApp.model.state.value.settings)
    }
}

/** Alarms and notification buttons. Not exported. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try { Reminders.handle(ctx, intent); TodayWidget.refresh(ctx) } finally { pending.finish() }
        }
    }
    companion object { val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default) }
}

/** Reschedule after reboot, app update and clock or time-zone changes. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.schedule(ctx, SlothApp.model.state.value.settings)
        val pending = goAsync()
        ReminderReceiver.scope.launch { try { TodayWidget.refresh(ctx) } finally { pending.finish() } }
    }
}
