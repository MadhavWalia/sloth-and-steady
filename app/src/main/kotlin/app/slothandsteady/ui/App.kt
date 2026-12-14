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
import app.slothandsteady.ui.goal.GoalDetailScreen
import app.slothandsteady.ui.goal.GoalsScreen
import app.slothandsteady.ui.setup.SetupFlow
import app.slothandsteady.ui.today.TodayScreen
import app.slothandsteady.ui.you.YouScreen
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.graphicsLayer

enum class Tab(val label: String, val icon: Int) {
    TODAY("Today", R.drawable.ic_nav_today), PLAN("Plan", R.drawable.ic_nav_plan),
    GOALS("Goals", R.drawable.ic_nav_progress), YOU("You", R.drawable.ic_nav_you),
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
    // the four destinations sit side by side: a horizontal swipe anywhere moves between them (D63)
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = tab.ordinal) { Tab.entries.size }
    // the goal whose detail is open (D50); Back closes it before anything else
    var openGoal by rememberSaveable { mutableStateOf<String?>(null) }
    // the Session guide (D64): open over the tab, and the kind open in it
    var guide by rememberSaveable { mutableStateOf(false) }
    var guideKind by rememberSaveable { mutableStateOf<String?>(null) }
    val openGuide: () -> Unit = { guide = true; guideKind = null }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        if (model.recoveredFromBackup) snackbar.showSnackbar("Your data file was damaged. Restored the last good copy.")
    }

    if (state.main == null) {
        SetupFlow(model, today)
        return
    }
    val plan = model.plan(today)
    // a swipe that settles on another page makes it the tab; leaving a tab closes the goal opened in it
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect { p ->
            if (Tab.entries[p] != tab) { tab = Tab.entries[p]; openGoal = null }
        }
    }
    // a tap on the bar (or Back, or opening a goal) fades through to the tab instead of sliding past the ones
    // between (Material fade-through); instant with Remove animations
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(tab) {
        if (pager.currentPage != tab.ordinal) {
            fade.animateTo(0f, androidx.compose.animation.core.tween(90))
            pager.scrollToPage(tab.ordinal)
            fade.animateTo(1f, androidx.compose.animation.core.tween(210))
        }
    }
    // the bar follows a swipe to the page it is heading for, and a tap at once
    val shown = if (pager.isScrollInProgress) Tab.entries[pager.targetPage] else tab

    // Wide screens (tablets, unfolded foldables) get a navigation rail; phones a bottom bar.
    val width = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val wide = width >= 600
    // expanded width: the Goals tab shows the list and the open goal side by side (Material list-detail)
    val twoPane = width >= 840
    // A goal opened from Today or You: on a phone its detail covers the tab; at expanded width it opens in the
    // Goals list-detail, so the detail never sits alone in a 720 dp column (D58)
    val open: (String) -> Unit = { id -> if (twoPane) tab = Tab.GOALS; openGoal = id }
    // System Back closes an open goal, then returns to Today before leaving the app. In the two-pane Goals view a
    // goal is always shown, so Back there goes straight to Today.
    BackHandler(enabled = openGoal != null || tab != Tab.TODAY) {
        if (openGoal != null && !(twoPane && tab == Tab.GOALS)) openGoal = null else { openGoal = null; tab = Tab.TODAY }
    }
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onSurface, selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
    val label: @Composable (Tab) -> Unit = { t -> Text(t.label, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize)) }

    // Screens apply their own status-bar padding, so the scaffold must not add the same inset again.
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!wide) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = shown == t, onClick = { tab = t; openGoal = null; guide = false }, modifier = Modifier.testTag("Nav-${t.label}"), icon = { Icon(painterResource(t.icon), null) }, label = { label(t) }, colors = itemColors)
                }
            }
        },
    ) { inner ->
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(inner)) {
            if (wide) androidx.compose.material3.NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    androidx.compose.material3.NavigationRailItem(selected = shown == t, onClick = { tab = t; openGoal = null; guide = false }, modifier = Modifier.testTag("Nav-${t.label}"), icon = { Icon(painterResource(t.icon), null) }, label = { label(t) },
                        colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSurface, selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
            // on wide screens the lanes stop at a readable 720 dp, centred
            Box(Modifier.weight(1f).fillMaxSize().then(if (wide) Modifier.navigationBarsPadding() else Modifier), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
              // one goal: Goals is that goal, so no list and no list-detail (D62)
              val oneGoal = plan.standings.size == 1
              val goal = openGoal
              // a goal opened from a tab covers it (not in the two-pane Goals view); swiping waits until it is closed
              val detail = goal != null && !(twoPane && tab == Tab.GOALS && !oneGoal)
              // what covers the tabs: nothing (0), a goal's detail (1) or the Session guide (2)
              val cover = if (guide) 2 else if (detail) 1 else 0
              androidx.compose.animation.Crossfade(cover, label = "detail") { covered ->
                if (covered == 2) Box(Modifier.widthIn(max = 720.dp)) {
                    app.slothandsteady.ui.learn.SessionGuideScreen(plan, today, guideKind?.let { k -> app.slothandsteady.engine.Guide.Kind.valueOf(k) },
                        onOpen = { guideKind = it?.name }, onBack = { guide = false })
                }
                else if (covered == 1 && goal != null) Box(Modifier.widthIn(max = 720.dp)) { GoalDetailScreen(model, plan, state, today, goal, onBack = { openGoal = null }) }
                else androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }, key = { Tab.entries[it].name }) { page ->
                  val current = Tab.entries[page]
                  // on wide screens the lanes stop at a readable 720 dp, centred
                  Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = if (twoPane && current == Tab.GOALS && !oneGoal) 1200.dp else 720.dp)) {
                      when (current) {
                        Tab.TODAY -> TodayScreen(model, plan, state, today, snackbar, { open(it) }, openGuide)
                        Tab.PLAN -> PlanScreen(model, plan, state, today, snackbar, openGuide)
                        Tab.GOALS -> if (oneGoal) GoalDetailScreen(model, plan, state, today, plan.standings[0].goalId, onBack = { tab = Tab.TODAY }, showBack = false, asGoalsTab = true)
                        else if (twoPane) androidx.compose.foundation.layout.Row {
                            Box(Modifier.weight(0.42f)) { GoalsScreen(plan, state, today, { openGoal = it }, selected = goal ?: plan.standings.firstOrNull()?.goalId) }
                            Box(Modifier.weight(0.58f)) {
                                (goal ?: plan.standings.firstOrNull()?.goalId)?.let { GoalDetailScreen(model, plan, state, today, it, onBack = { openGoal = null }, showBack = false) }
                            }
                        } else GoalsScreen(plan, state, today, { openGoal = it })
                        Tab.YOU -> YouScreen(model, plan, state, today, { open(it) }, openGuide)
                      }
                    }
                  }
                }
              }
            }
        }
    }
}
