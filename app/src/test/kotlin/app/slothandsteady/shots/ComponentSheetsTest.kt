package app.slothandsteady.shots

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.AtRisk
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.fixtures.Fixture
import app.slothandsteady.fixtures.Fixtures
import app.slothandsteady.ui.components.AdjustmentLine
import app.slothandsteady.ui.components.AtRiskFlag
import app.slothandsteady.ui.components.GoalLane
import app.slothandsteady.ui.components.AddRow
import app.slothandsteady.ui.components.SettingRow
import app.slothandsteady.ui.components.ScreenTitle
import app.slothandsteady.ui.components.TextAction
import app.slothandsteady.ui.components.ButtonRow
import app.slothandsteady.ui.components.HistoryLine
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.components.SlothMark
import app.slothandsteady.ui.components.StaggerChart
import app.slothandsteady.ui.components.StaggerRail
import app.slothandsteady.ui.components.LoopTrack
import app.slothandsteady.ui.components.LoopLane
import app.slothandsteady.ui.components.LoopInfield
import app.slothandsteady.ui.forms.DurationInput
import app.slothandsteady.ui.forms.DurationState
import app.slothandsteady.ui.theme.SlothTheme
import app.slothandsteady.ui.today.NowLane
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * One image per component with all its states side by side, light and dark (lld/12-ui-testing.md, phase 7).
 * Each state is captioned, so feedback can name it ("GoalLane sheet, 'at risk': …").
 * States come from real fixture plans, so every one is something the app can actually show.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w860dp-h2600dp-xhdpi", sdk = [35])
class ComponentSheetsTest {
    @get:Rule val compose = createComposeRule()

    private fun plan(f: Fixture, state: State = f.state, today: LocalDate = f.today) = Engine.build(state, today)
    private val mid = Fixtures.named("mid_plan")
    private val edge = Fixtures.named("edge_long_text")
    private val risk = Fixtures.named("at_risk")
    private val fresh = Fixtures.named("fresh_plan")
    private val brk = Fixtures.named("on_break")

    private fun sheet(name: String, dark: Boolean, font: Font = Font.F100, content: @Composable () -> Unit) {
        compose.setContent {
            SlothTheme(dark) {
                Frame(Width.PHONE, font, fullHeight = false) {
                    Surface(color = MaterialTheme.colorScheme.background) { Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) { content() } }
                }
            }
        }
        compose.onNodeWithTag(Shots.FRAME).captureRoboImage(Shots.path("${name}_${themeTag(dark)}_${font.tag}_phone"), roborazziOptions = Shots.options)
    }

    @Composable private fun Caption(text: String) =
        Text(text, Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    // ---------- GoalLane: every kind of standing ----------

    @Composable private fun GoalLanes() {
        val m = plan(mid); val r = plan(risk); val e = plan(edge)
        val before = plan(fresh, today = fresh.state.main!!.start.minusDays(2))
        Caption("on schedule (fresh plan): green phrase"); GoalLane(1, plan(fresh).standings[0], onClick = {})
        Caption("not started yet: ink"); GoalLane(1, before.standings[0], onClick = {})
        Caption("behind: ink, never red"); GoalLane(1, m.standings[0], onClick = {})
        Caption("ahead (distance): green"); GoalLane(2, m.standings[1], onClick = {})
        Caption("behind (habit)"); GoalLane(3, m.standings[2], onClick = {})
        Caption("at risk: amber with a symbol"); GoalLane(1, r.standings[0], onClick = {}); GoalLane(2, r.standings[1], onClick = {})
        Caption("goal reached"); GoalLane(2, m.standings[1].copy(phrase = "Goal reached", rail = 0.0, reached = true), onClick = {})
        Caption("longest names: one line, full name in the detail"); GoalLane(1, e.standings[0], onClick = {}); GoalLane(2, e.standings[1], onClick = {})
        LaneEnd()
    }

    @Test fun goalLaneLight() = sheet("GoalLane_states", false) { GoalLanes() }
    @Test fun goalLaneDark() = sheet("GoalLane_states", true) { GoalLanes() }
    @Test fun goalLaneLarge() = sheet("GoalLane_states", false, Font.F130) { GoalLanes() }

    // ---------- NowLane: every state of today ----------

    // every lane gets the fixture's today: the real clock must never reach a screenshot (a rest day on the
    // plan's first day showed its reason only when CI ran on that date)
    @Composable private fun NowLanes() {
        val m = plan(mid)
        val today = m.day(mid.today)!!
        fun with(s: Status?) = plan(mid, Actions.setStatus(mid.state, mid.today, s)).day(mid.today)!!
        val rest = m.weeks.flatMap { it.days }.first { it.session.type == SessionType.REST && !it.date.isBefore(mid.state.main!!.start) }
        val ill = m.weeks.flatMap { it.days }.first { it.brk != null && it.session.type == SessionType.BREAK }
        val e = plan(edge)
        Caption("to do, with How to run it (D64)"); NowLane(today, m, {}, {}, {}, today = mid.today, onHowTo = {})
        Caption("done"); NowLane(with(Status.DONE), m, {}, {}, {}, today = mid.today)
        Caption("skipped"); NowLane(with(Status.SKIPPED), m, {}, {}, {}, today = mid.today)
        Caption("rest day"); NowLane(rest, m, {}, {}, {}, today = mid.today)
        Caption("on a break, optional session"); NowLane(e.day(edge.today), e, {}, {}, {}, today = edge.today)
        Caption("ill (break added after)"); NowLane(ill, m, {}, {}, {}, today = mid.today)
        Caption("nothing planned"); NowLane(null, m, {}, {}, {}, today = mid.today)
        Caption("before the plan starts"); NowLane(null, plan(fresh, today = fresh.state.main!!.start.minusDays(2)), {}, {}, {}, today = fresh.state.main!!.start.minusDays(2))
        Caption("no plan yet"); NowLane(null, Engine.build(State(), mid.today), {}, {}, {}, today = mid.today)
        LaneEnd()
    }

    @Test fun nowLaneLight() = sheet("NowLane_states", false) { NowLanes() }
    @Test fun nowLaneDark() = sheet("NowLane_states", true) { NowLanes() }
    @Test fun nowLaneLarge() = sheet("NowLane_states", true, Font.F130) { NowLanes() }

    // ---------- StaggerRail ----------

    @Composable private fun Rails() {
        listOf(-1.0 to "far behind (clamped)", -0.5 to "behind", 0.0 to "on schedule", 0.5 to "ahead", 1.0 to "far ahead (clamped)").forEachIndexed { i, (v, label) ->
            Caption(label); StaggerRail(v, i + 1, label, Modifier.padding(horizontal = 16.dp))
        }
    }

    @Test fun railLight() = sheet("StaggerRail_range", false) { Rails() }
    @Test fun railDark() = sheet("StaggerRail_range", true) { Rails() }

    // ---------- LoopTrack (D62) ----------

    @Composable private fun Loops() {
        val pad = Modifier.padding(horizontal = 16.dp)
        Caption("one goal on Today: a little ahead of the today line")
        LoopTrack(listOf(LoopLane(1, 5 / 14.0, 0.15)), "Lane 1: on schedule", pad, finishLabel = "Race day") { LoopInfield("9", "weeks to race day", "Sun 14 Feb") }
        Caption("one goal on Goals: large, week marks, start and halfway")
        LoopTrack(listOf(LoopLane(1, 5 / 14.0, 0.15)), "Lane 1: on schedule", pad, big = true, weeks = 14, startLabel = "Start · race day") { LoopInfield("9", "weeks to race day", "Sun 14 Feb", big = true) }
        Caption("behind, late in the plan, on the far bend")
        LoopTrack(listOf(LoopLane(1, 0.72, -0.6)), "Lane 1: 9 days behind", pad, finishLabel = "Race day") { LoopInfield("4", "weeks to race day") }
        Caption("three goals: staggered today lines, inner lane the main goal")
        LoopTrack(listOf(LoopLane(1, 5 / 14.0, 0.15), LoopLane(2, 0.22, 0.45), LoopLane(3, 14 / 31.0, -0.5)), "Three goals", pad) { LoopInfield("2 of 3", "going well") }
        Caption("a month lap (no end date), and a goal in race week")
        LoopTrack(listOf(LoopLane(1, 0.45, 0.0)), "Lane 1: on schedule", pad) { LoopInfield("17", "days to month end") }
        LoopTrack(listOf(LoopLane(1, 0.97, 0.0)), "Lane 1: on schedule", pad, finishLabel = "Race day") { LoopInfield("3", "days to race day") }
    }

    @Test fun loopLight() = sheet("LoopTrack_states", false) { Loops() }
    @Test fun loopDark() = sheet("LoopTrack_states", true) { Loops() }
    @Test fun loopLarge() = sheet("LoopTrack_states", false, Font.F200) { Loops() }

    // ---------- SessionShape: effort over time (D64) ----------

    @Composable private fun Shapes() {
        val m = plan(mid)
        val pad = Modifier.padding(horizontal = 16.dp)
        fun shape(s: app.slothandsteady.engine.Session) = app.slothandsteady.engine.Guide.explain(s, m)!!.shape!!
        val L = app.slothandsteady.engine.Library
        Caption("fartlek: brisk efforts, easy jogs"); app.slothandsteady.ui.components.SessionShape(shape(L.base[1].session()), pad)
        Caption("hills: short spikes, walk or jog down"); app.slothandsteady.ui.components.SessionShape(shape(L.base[0].session()), pad)
        Caption("tempo: one block"); app.slothandsteady.ui.components.SessionShape(shape(L.build[0].session()), pad)
        Caption("intervals: harder, longer jogs"); app.slothandsteady.ui.components.SessionShape(shape(L.build[2].session()), pad)
        Caption("easy run with strides"); app.slothandsteady.ui.components.SessionShape(shape(L.easy(6.0, strides = true)), pad)
        Caption("long run, last part at goal pace"); app.slothandsteady.ui.components.SessionShape(shape(L.long(16.0, 4.0)), pad)
        Caption("time trial"); app.slothandsteady.ui.components.SessionShape(shape(L.timeTrial(5000.0)), pad)
        Caption("thumbnails, for the guide's rows")
        Row(pad, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(L.base[1], L.base[0], L.build[0], L.build[1], L.build[2]).forEach { app.slothandsteady.ui.components.SessionShape(shape(it.session()), thumb = true) }
        }
    }

    @Test fun shapeLight() = sheet("SessionShape_states", false) { Shapes() }
    @Test fun shapeDark() = sheet("SessionShape_states", true) { Shapes() }
    @Test fun shapeLarge() = sheet("SessionShape_states", false, Font.F200) { Shapes() }

    // ---------- How to run it: the sheet's content (D64); the sheet itself is a separate window ----------

    @Composable private fun HowTo(kind: String) {
        val m = plan(mid)
        val G = app.slothandsteady.engine.Guide
        val pad = Modifier.padding(horizontal = 24.dp)
        when (kind) {
            "run" -> {
                app.slothandsteady.ui.learn.Explanation(G.explain(app.slothandsteady.engine.Library.base[1].session(), m)!!, "Today's session", m, mid.today, {}, pad)
            }
            "strength" -> {
                app.slothandsteady.ui.learn.Explanation(G.explain(app.slothandsteady.engine.Session(app.slothandsteady.engine.SessionType.STRENGTH, "Strength A", strength = "A"), m)!!, "Today's session", m, mid.today, {}, pad)
                Caption("a phase, from the guide")
                app.slothandsteady.ui.learn.Explanation(G.explain(app.slothandsteady.engine.Guide.Kind.BUILD, m, mid.today), null, m, mid.today, null, pad)
            }
        }
    }

    @Test fun howToLight() = sheet("HowToRun_fartlek", false) { HowTo("run") }
    @Test fun howToDark() = sheet("HowToRun_fartlek", true) { HowTo("run") }
    @Test fun howToLarge() = sheet("HowToRun_fartlek", false, Font.F200) { HowTo("run") }
    @Test fun howToStrength() = sheet("HowToRun_strength", false) { HowTo("strength") }

    // ---------- Buttons ----------

    @Composable private fun Buttons() {
        Caption("filled (act now) + outlined (its pair): to do")
        ButtonRow(Modifier.padding(horizontal = 16.dp)) { PillButton("Done", {}, Modifier.weight(1f)); PillButton("Skip", {}, filled = false) }
        Caption("done: green with a drawn check, and Undo")
        ButtonRow(Modifier.padding(horizontal = 16.dp)) { PillButton("Done", {}, Modifier.weight(1f), done = true); PillButton("Undo", {}, filled = false) }
        Caption("skipped")
        ButtonRow(Modifier.padding(horizontal = 16.dp)) { PillButton("Skipped", {}, Modifier.weight(1f), filled = false); PillButton("Undo", {}, filled = false) }
        Caption("form: Cancel + Save")
        ButtonRow(Modifier.padding(horizontal = 16.dp)) { PillButton("Cancel", {}, filled = false); PillButton("Save", {}, Modifier.weight(1f)) }
        Caption("text actions: quieter, a verb and at most one word")
        Row(Modifier.padding(horizontal = 8.dp)) { TextAction("Log run", {}); TextAction("Move", {}); TextAction("Readiness check", {}) }
        Row(Modifier.padding(horizontal = 8.dp)) { TextAction("Revise target", {}, color = app.slothandsteady.ui.theme.Sloth.colors.atRisk, chevron = true); TextAction("Go to this week", {}) }
    }

    @Test fun buttonsLight() = sheet("PillButton_states", false) { Buttons() }
    @Test fun buttonsDark() = sheet("PillButton_states", true) { Buttons() }

    // ---------- AtRiskFlag and AdjustmentLine ----------

    @Composable private fun Flags() {
        val r = plan(risk)
        Caption("race at risk: message, suggestion, one action"); Box(Modifier.padding(horizontal = 16.dp)) { AtRiskFlag(r.standings[0].atRisk!!, onAction = {}) }
        Caption("distance at risk"); Box(Modifier.padding(horizontal = 16.dp)) { AtRiskFlag(r.standings[1].atRisk!!, onAction = {}) }
        Caption("message only"); Box(Modifier.padding(horizontal = 16.dp)) { AtRiskFlag(AtRisk("Three readiness checks in a row didn't pass. Progress is paused.", null), onAction = null) }
        Caption("adjustment lines")
        Column(Modifier.padding(horizontal = 16.dp)) {
            listOf(plan(mid).weekOf(mid.today)?.note, plan(edge).weekOf(edge.today)?.note,
                "Thursday missed. This week holds at 44 km instead of stepping up.", "Eased back after missed sessions.")
                .filterNotNull().forEach { AdjustmentLine(it) }
        }
    }

    @Test fun flagsLight() = sheet("AtRiskFlag_states", false) { Flags() }
    @Test fun flagsDark() = sheet("AtRiskFlag_states", true) { Flags() }

    // ---------- Progress chart and history ----------

    @Composable private fun Charts() {
        val m = plan(mid); val y = plan(Fixtures.named("year_of_logs")); val r = plan(risk)
        Caption("stagger chart, mid plan"); StaggerChart(m.standings, Modifier.padding(16.dp))
        Caption("stagger chart, at risk"); StaggerChart(r.standings, Modifier.padding(16.dp))
        Caption("history line, mid plan (main goal)"); HistoryLine(m.standings[0].history, Modifier.padding(horizontal = 16.dp))
        Caption("history line, a year (last 12 weeks)"); HistoryLine(y.standings[0].history, Modifier.padding(horizontal = 16.dp))
    }

    @Test fun chartsLight() = sheet("StaggerChart_states", false) { Charts() }
    @Test fun chartsDark() = sheet("StaggerChart_states", true) { Charts() }

    // ---------- Kit: titles, fields, rows, chips (D52) ----------

    @Composable private fun Kit() {
        ScreenTitle("Goals")
        Caption("section title")
        Box(Modifier.padding(horizontal = 16.dp)) { app.slothandsteady.ui.components.SectionTitle("Your fitness now") }
        Caption("fields: one pattern (label on the outline, icon for what opens)")
        Column(Modifier.padding(horizontal = 16.dp)) {
            app.slothandsteady.ui.forms.DateField("Race day", LocalDate.of(2027, 4, 5), {})
            app.slothandsteady.ui.forms.DurationField("Target time", null, {}, emptyText = "just finish")
            app.slothandsteady.ui.forms.NumberField("Usual km a week", "20", {}, Modifier.padding(top = 8.dp))
        }
        Caption("chips: selected is green with a check")
        Box(Modifier.padding(horizontal = 16.dp)) { app.slothandsteady.ui.forms.Chips(listOf("5K", "10K", "Half"), "5K", { it }) {} }
        Caption("switch row")
        Box(Modifier.padding(horizontal = 16.dp)) { app.slothandsteady.ui.forms.SwitchRow("Strength sessions", true, {}, "Two short sessions a week") }
        Caption("rows: setting with value, add row")
        SettingRow("Morning reminder", "06:00", sub = "Today's session", onClick = {})
        AddRow("Add goal", {})
        LaneEnd()
    }

    @Test fun kitLight() = sheet("Kit_states", false) { Kit() }
    @Test fun kitDark() = sheet("Kit_states", true) { Kit() }

    // ---------- Race-time picker ----------

    @Composable private fun Picker() {
        Caption("half, 1:55:00"); Box(Modifier.padding(horizontal = 16.dp)) { DurationInput(DurationState(115 * 60), 21_097.5, autoFocus = false) }
        Caption("5K, 24:30"); Box(Modifier.padding(horizontal = 16.dp)) { DurationInput(DurationState(24 * 60 + 30), 5_000.0, autoFocus = false) }
        Caption("empty"); Box(Modifier.padding(horizontal = 16.dp)) { DurationInput(DurationState(0), 42_195.0, autoFocus = false) }
    }

    @Test fun pickerLight() = sheet("DurationInput_states", false) { Picker() }
    @Test fun pickerDark() = sheet("DurationInput_states", true) { Picker() }

    // ---------- Brand: launcher, themed and notification icons, the mark ----------

    @Composable private fun Brand() {
        Caption("launcher (adaptive, round mask), clay variant, themed icon, notification")
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // launchers show the middle 72 dp of the 108 dp adaptive canvas
            Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFFAFAF8))) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.align(Alignment.Center).requiredSize(108.dp))
            }
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFC2492F)), contentAlignment = Alignment.Center) { SlothMark(60.dp) }
            Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFDDE5E9))) {
                Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.align(Alignment.Center).requiredSize(108.dp), colorFilter = ColorFilter.tint(Color(0xFF24424F)))
            }
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1B1C1E)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_notification), null, Modifier.size(24.dp))
            }
        }
        Caption("the mark at 34 dp (top bar) and the full sloth (welcome)")
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SlothMark(34.dp); SlothMark(160.dp, full = true)
        }
    }

    @Test fun brandLight() = sheet("Brand_icons", false) { Brand() }
    @Test fun brandDark() = sheet("Brand_icons", true) { Brand() }
}
