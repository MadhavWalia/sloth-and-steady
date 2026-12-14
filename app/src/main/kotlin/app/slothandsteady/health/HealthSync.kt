package app.slothandsteady.health

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.State
import app.slothandsteady.ui.forms.SectionTitle
import app.slothandsteady.ui.forms.SwitchRow
import app.slothandsteady.ui.theme.SlothTheme
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Health Connect import (lld/04-engine.md section 7): running sessions with their distance fill
 * the log. Read-only; manual entries always win; deleted imports stay hidden.
 */
object HealthSync {
    val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
    )
    private val RUNS = setOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)

    fun available(ctx: Context) = HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    suspend fun granted(ctx: Context): Boolean =
        available(ctx) && HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(PERMISSIONS)

    /** Imports runs since the main goal started (or the last 30 days). Returns how many were new. */
    suspend fun sync(ctx: Context, model: AppModel): Int {
        if (!granted(ctx)) return 0
        val client = HealthConnectClient.getOrCreate(ctx)
        val zone = ZoneId.systemDefault()
        val from = (model.state.value.main?.start?.minusDays(1) ?: LocalDate.now().minusDays(30)).atStartOfDay(zone).toInstant()
        val sessions = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(from, Instant.now()))).records
            .filter { it.exerciseType in RUNS }
        val runs = sessions.map { s ->
            val metres = client.aggregate(AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), TimeRangeFilter.between(s.startTime, s.endTime)))[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
            Triple(s.startTime.atZone(s.startZoneOffset ?: zone.rules.getOffset(s.startTime)).toLocalDate(), metres / 1000.0 to Duration.between(s.startTime, s.endTime).seconds.toInt(), s.metadata.id)
        }.filter { it.second.first > 0.2 }
        val before = model.state.value.log.size
        model.update { st -> runs.fold(st) { acc, (date, kmSec, id) -> Actions.importRun(acc, date, Math.round(kmSec.first * 10) / 10.0, kmSec.second, id) } }
        return (model.state.value.log.size - before).coerceAtLeast(0)
    }
}

/** The Health Connect rows in You (plugged in through youExtras). */
@Composable
fun HealthConnectSection(model: AppModel, state: State) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.containsAll(HealthSync.PERMISSIONS)) {
            model.update { Actions.setSettings(it, it.settings.copy(healthConnect = true)) }
            scope.launch { message = "Imported ${HealthSync.sync(ctx, model)} runs." }
        } else message = "Permission not given. Nothing is imported."
    }
    SectionTitle("Health Connect")
    if (!HealthSync.available(ctx)) {
        Text("Health Connect isn't available on this phone. It needs Android 9 or newer with the Health Connect app.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    SwitchRow("Import runs", state.settings.healthConnect, { on ->
        if (on) launcher.launch(HealthSync.PERMISSIONS) else model.update { Actions.setSettings(it, it.settings.copy(healthConnect = false)) }
    }, sub = "From Garmin, Whoop, Strava and other apps that write to Health Connect. Read only.")
    if (state.settings.healthConnect) app.slothandsteady.ui.components.TextAction("Sync now", { scope.launch { message = "Imported ${HealthSync.sync(ctx, model)} new runs." } })
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** Shown when the runner taps the privacy link on Health Connect's permission screen. */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SlothTheme(app.slothandsteady.ui.theme.isDark(app.slothandsteady.SlothApp.model.state.value.settings.theme)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.safeDrawingPadding().padding(22.dp)) {
                        Text("How Sloth and Steady uses Health Connect", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("It reads your running sessions and their distance to fill in your training log, so runs from your watch count without typing them in. " +
                            "It never writes to Health Connect. The data stays on this phone and is not sent anywhere.",
                            Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        app.slothandsteady.ui.components.PillButton("Close", { finish() }, Modifier.padding(top = 16.dp), filled = false)
                    }
                }
            }
        }
    }
}
