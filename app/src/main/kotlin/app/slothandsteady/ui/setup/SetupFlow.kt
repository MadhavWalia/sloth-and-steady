package app.slothandsteady.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.slothandsteady.data.AppModel
import app.slothandsteady.engine.Goal
import app.slothandsteady.engine.Role
import app.slothandsteady.engine.State
import app.slothandsteady.engine.TrainingDays
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.components.SlothMark
import app.slothandsteady.ui.forms.GoalForm
import app.slothandsteady.ui.forms.GoalKind
import app.slothandsteady.ui.forms.TrainingForm
import java.time.LocalDate
import androidx.compose.ui.platform.testTag
import app.slothandsteady.ui.components.tagOf

private enum class Step { WELCOME, KIND, GOAL, DAYS, SIDE, SIDE_GOAL, FINISH }

@Composable
fun SetupFlow(model: AppModel, today: LocalDate) {
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var kind by rememberSaveable { mutableStateOf(GoalKind.RACE) }
    var sideKind by rememberSaveable { mutableStateOf(GoalKind.VOLUME) }
    var main by remember { mutableStateOf<Goal?>(null) }
    var side by remember { mutableStateOf<Goal?>(null) }
    var training by remember { mutableStateOf(TrainingDays()) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    BackHandler(enabled = step != Step.WELCOME) {
        step = when (step) { Step.KIND -> Step.WELCOME; Step.GOAL -> Step.KIND; Step.DAYS -> Step.GOAL; Step.SIDE -> Step.DAYS; Step.SIDE_GOAL -> Step.SIDE; else -> Step.SIDE }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.testTag("SetupFlow-${tagOf(step.name)}").fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            when (step) {
                Step.WELCOME -> Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(32.dp))
                    SlothMark(200.dp, full = true, description = "A sloth hanging from a lane line")
                    Text("Sloth and Steady", Modifier.padding(top = 24.dp).semantics { heading() }, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("A plan for your running goal that adjusts when life gets in the way.", Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    PillButton("Set up my goal", { step = Step.KIND }, Modifier.fillMaxWidth().padding(top = 32.dp))
                }
                Step.KIND -> {
                    Header("What's your main goal?", "It drives your plan. You can add side goals next.")
                    GoalKind.entries.forEachIndexed { i, k ->
                        LaneRow("${i + 1}", Modifier.clickable { kind = k; step = Step.GOAL }, tag = "GoalKind-${k.name}") {
                            Column {
                                Text(k.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(k.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    LaneEnd()
                }
                Step.GOAL -> {
                    Header(kind.title, null)
                    Column(Modifier.padding(horizontal = 22.dp)) {
                        GoalForm(kind, main?.takeIf { it::class == formClass(kind) }, Role.MAIN, today, onSave = { main = it; step = Step.DAYS }, onCancel = { step = Step.KIND })
                    }
                }
                Step.DAYS -> {
                    Header("Your running days", "The plan puts sessions on these days. You can move any session later.")
                    Column(Modifier.padding(horizontal = 22.dp)) {
                        TrainingForm(training) { training = it }
                        PillButton("Next", { step = Step.SIDE }, Modifier.fillMaxWidth().padding(top = 24.dp))
                    }
                }
                Step.SIDE -> {
                    Header("Track a side goal?", "Side goals run in their own lane alongside your plan.")
                    listOf(GoalKind.VOLUME, GoalKind.CONSISTENCY).forEachIndexed { i, k ->
                        LaneRow("${i + 2}", Modifier.clickable { sideKind = k; step = Step.SIDE_GOAL }, tag = "SideKind-${k.name}") {
                            Column {
                                Text(k.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text(k.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    LaneEnd()
                    PillButton(if (side == null) "Not now" else "Continue", { step = Step.FINISH }, Modifier.fillMaxWidth().padding(22.dp), filled = false)
                }
                Step.SIDE_GOAL -> {
                    Header(sideKind.title, "Side goal")
                    Column(Modifier.padding(horizontal = 22.dp)) {
                        GoalForm(sideKind, null, Role.SIDE, today, onSave = { side = it; step = Step.FINISH }, onCancel = { step = Step.SIDE })
                    }
                }
                Step.FINISH -> {
                    Header("How to read it", null)
                    Text("Each goal runs in its own lane. The tick on a lane is where you should be today; your numbered marker shows how far behind or ahead you are.",
                        Modifier.padding(horizontal = 22.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Miss a day or go on holiday and the plan adjusts. Each change comes with one line saying why.",
                        Modifier.padding(horizontal = 22.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (Build.VERSION.SDK_INT >= 33) PillButton("Allow reminders", { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        Modifier.fillMaxWidth().padding(horizontal = 22.dp), filled = false)
                    PillButton("Go to today", {
                        val m = main ?: return@PillButton
                        model.update { State(goals = listOfNotNull(m, side), training = training) }
                    }, Modifier.fillMaxWidth().padding(22.dp))
                }
            }
        }
    }
}

private fun formClass(k: GoalKind) = when (k) {
    GoalKind.RACE -> app.slothandsteady.engine.RaceGoal::class; GoalKind.VOLUME -> app.slothandsteady.engine.VolumeGoal::class
    GoalKind.CONSISTENCY -> app.slothandsteady.engine.ConsistencyGoal::class; GoalKind.BUILDUP -> app.slothandsteady.engine.BuildUpGoal::class
}

@Composable
private fun Header(title: String, sub: String?) {
    Column(Modifier.padding(horizontal = 22.dp, vertical = 16.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        sub?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
