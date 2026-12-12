package app.slothandsteady.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.slothandsteady.R
import app.slothandsteady.data.AppModel
import app.slothandsteady.ui.plan.PlanScreen
import app.slothandsteady.ui.progress.ProgressScreen
import app.slothandsteady.ui.setup.SetupFlow
import app.slothandsteady.ui.today.TodayScreen
import app.slothandsteady.ui.you.YouScreen
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag

enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_nav_today), PLAN("Plan", R.drawable.ic_nav_plan),
    PROGRESS("Progress", R.drawable.ic_nav_progress), YOU("You", R.drawable.ic_nav_you),
}

/**
 * The app shell: setup until there's a main goal, then four destinations.
 * [fixedToday] pins the date for screenshot tests; otherwise today refreshes on every resume.
 */
@Composable
fun AppRoot(model: AppModel, fixedToday: LocalDate? = null, startTab: Tab = Tab.TODAY) {
    val state by model.state.collectAsState()
    var today by remember { mutableStateOf(fixedToday ?: LocalDate.now()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val resumeScope = androidx.compose.runtime.rememberCoroutineScope()
    if (fixedToday == null) LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        // pull in watch runs whenever the app comes back to the front
        if (model.state.value.settings.healthConnect) resumeScope.launch { runCatching { app.slothandsteady.health.HealthSync.sync(context, model) } }
        onPauseOrDispose { }
    }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        if (model.recoveredFromBackup) snackbar.showSnackbar("Your data file was damaged. Restored the last good copy.")
    }

    if (state.main == null) {
        SetupFlow(model, today)
        return
    }
    val plan = model.plan(today)
    // System Back from another tab returns to Today before leaving the app.
    BackHandler(enabled = tab != Tab.TODAY) { tab = Tab.TODAY }

    // Wide screens (tablets, unfolded foldables) get a navigation rail; phones a bottom bar.
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onSurface, selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
    val label: @Composable (Tab) -> Unit = { t -> Text(t.label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)) }

    // Screens apply their own status-bar padding, so the scaffold must not add the same inset again.
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, modifier = Modifier.testTag("Nav-${t.label}"), icon = { Icon(painterResource(t.icon), null) }, label = { label(t) }, colors = itemColors)
                }
            }
        },
    ) { inner ->
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(inner)) {
            if (wide) androidx.compose.material3.NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    androidx.compose.material3.NavigationRailItem(selected = tab == t, onClick = { tab = t }, modifier = Modifier.testTag("Nav-${t.label}"), icon = { Icon(painterResource(t.icon), null) }, label = { label(t) },
                        colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSurface, selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
            // on wide screens the lanes stop at a readable 720 dp, centred
            Box(Modifier.weight(1f).fillMaxSize().then(if (wide) Modifier.navigationBarsPadding() else Modifier), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
              Box(Modifier.widthIn(max = 720.dp)) {
                // fade-through between destinations (Material motion); instant with Remove animations
                androidx.compose.animation.Crossfade(tab, label = "tab") { current -> when (current) {
                    Tab.TODAY -> TodayScreen(model, plan, state, today, snackbar) { tab = Tab.YOU }
                    Tab.PLAN -> PlanScreen(model, plan, state, today, snackbar)
                    Tab.PROGRESS -> ProgressScreen(plan, state, today) { tab = Tab.YOU }
                    Tab.YOU -> YouScreen(model, plan, state, today)
                } }
              }
            }
        }
    }
}
