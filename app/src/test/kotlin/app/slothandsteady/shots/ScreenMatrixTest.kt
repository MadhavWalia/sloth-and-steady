package app.slothandsteady.shots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import java.time.LocalDate
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.SessionType
import app.slothandsteady.fixtures.Fixtures
import app.slothandsteady.ui.AppRoot
import app.slothandsteady.ui.Tab
import app.slothandsteady.ui.theme.SlothTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every screen across fixtures, themes, font sizes and widths (lld/12-ui-testing.md, phase 7).
 * Not the full cross product: each row earns its place, so the set stays reviewable.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w860dp-h1100dp-xhdpi", sdk = [35])
class ScreenMatrixTest(private val case: Case) {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    class Case(
        val subject: String, val fixture: String, val dark: Boolean = false, val font: Font = Font.F100, val width: Width = Width.PHONE,
        val state: String = fixture, val mutate: (State) -> State = { it }, val steps: List<String> = emptyList(),
        /** Another "today" than the fixture's, picked from the plan (a rest day, a strength day). */
        val at: ((State, LocalDate) -> LocalDate)? = null,
    ) {
        val name = "${subject}_${state}_${themeTag(dark)}_${font.tag}_${width.tag}"
        override fun toString() = name
    }

    @Test fun shot() {
        val f = Fixtures.named(case.fixture)
        val state = case.mutate(f.state)
        val today = case.at?.invoke(state, f.today) ?: f.today
        val model = AppModel(StateStore(tmp.root).also { it.save(state) }) { today }
        val tab = when (case.subject) { "plan" -> Tab.PLAN; "goals" -> Tab.GOALS; "you" -> Tab.YOU; else -> Tab.TODAY }
        compose.setContent { SlothTheme(case.dark) { Frame(case.width, case.font) { AppRoot(model, today, tab) } } }
        // a step is a tag to tap, or "scroll:<tag>" to bring a tagged element on screen
        case.steps.forEach { st ->
            if (st.startsWith("scroll:")) compose.onNodeWithTag(st.removePrefix("scroll:")).performScrollTo() else compose.onNodeWithTag(st).performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithTag(Shots.FRAME).captureRoboImage(Shots.path(case.name), roborazziOptions = Shots.options)
    }

    companion object {
        /** mid_plan with its main goal only: the one-goal screens (D62). */
        private val oneGoal: (State) -> State = { s -> s.copy(goals = listOfNotNull(s.main)) }
        /** The first day from the fixture's today whose session is [type], not on a break. */
        private fun first(type: SessionType): (State, LocalDate) -> LocalDate = { s, t ->
            Engine.build(s, t).weeks.flatMap { it.days }.first { !it.date.isBefore(t) && it.session.type == type && it.brk == null }.date
        }
        private val all = listOf("fresh_plan", "mid_plan", "on_break", "at_risk", "year_of_logs", "edge_long_text")
        private val P = Width.PHONE; private val S = Width.SMALL; private val T = Width.TABLET

        /** Each screen: every fixture once in light/f100/phone, then the settings that stress it. */
        private fun screen(subject: String, extra: List<Case>) = all.map { Case(subject, it) } + extra

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases(): List<Case> = screen("today", listOf(
            Case("today", "mid_plan", dark = true),
            Case("today", "mid_plan", dark = true, font = Font.F130),
            Case("today", "mid_plan", font = Font.F200),
            Case("today", "mid_plan", width = S),
            Case("today", "edge_long_text", font = Font.F130, width = S),
            Case("today", "on_break", dark = true, font = Font.F200, width = S),
            Case("today", "at_risk", dark = true),
            Case("today", "mid_plan", width = T),
            Case("today", "mid_plan", dark = true, width = T),
            Case("today", "mid_plan", state = "mid_plan-done", mutate = { s -> Actions.setStatus(s, Fixtures.named("mid_plan").today, Status.DONE, 4.2, 1610) }),
            Case("today", "mid_plan", state = "mid_plan-skipped", dark = true, mutate = { s -> Actions.setStatus(s, Fixtures.named("mid_plan").today, Status.SKIPPED) }),
            // one goal (D62): the looped track, three facts, Tomorrow, This week, Last run; on a run, rest and strength day
            Case("today", "mid_plan", state = "one-goal", mutate = oneGoal),
            Case("today", "mid_plan", state = "one-goal", dark = true, mutate = oneGoal),
            Case("today", "mid_plan", state = "one-goal-rest", mutate = oneGoal, at = first(SessionType.REST)),
            Case("today", "mid_plan", state = "one-goal-rest", dark = true, mutate = oneGoal, at = first(SessionType.REST)),
            Case("today", "mid_plan", state = "one-goal-strength", mutate = oneGoal, at = first(SessionType.STRENGTH)),
            Case("today", "mid_plan", state = "one-goal-strength", font = Font.F200, width = S, mutate = oneGoal, at = first(SessionType.STRENGTH)),
            Case("today", "mid_plan", state = "one-goal", width = T, mutate = oneGoal),
        )) + screen("plan", listOf(
            Case("plan", "mid_plan", dark = true),
            Case("plan", "mid_plan", font = Font.F130),
            Case("plan", "mid_plan", font = Font.F200, width = S),
            Case("plan", "on_break", dark = true),
            Case("plan", "mid_plan", width = T),
            // another week's page: the way back is a named action (D58)
            Case("plan", "on_break", state = "on_break-next-week", steps = listOf("NextWeekButton")),
            // one goal: the plan's shape under the week, and the list running on into the next weeks (D62)
            Case("plan", "mid_plan", state = "one-goal", mutate = oneGoal),
            Case("plan", "mid_plan", state = "one-goal", dark = true, mutate = oneGoal),
        )) + screen("goals", listOf(
            Case("goals", "mid_plan", dark = true),
            Case("goals", "year_of_logs", dark = true),
            Case("goals", "mid_plan", font = Font.F130),
            Case("goals", "mid_plan", font = Font.F200, width = S),
            Case("goals", "mid_plan", width = T),
            // one goal: Goals opens straight onto it, the large lap with week marks (D62)
            Case("goals", "mid_plan", state = "one-goal", mutate = oneGoal),
            Case("goals", "mid_plan", state = "one-goal", dark = true, mutate = oneGoal),
            Case("goals", "mid_plan", state = "one-goal", font = Font.F200, width = S, mutate = oneGoal),
            Case("goals", "mid_plan", state = "one-goal", width = T, mutate = oneGoal),
        )) + listOf(
            // goal detail, opened the way a person does: tap the lane on Today
            Case("goal", "mid_plan", state = "mid_plan-race", steps = listOf("GoalLane-1")),
            Case("goal", "mid_plan", state = "mid_plan-race", dark = true, steps = listOf("GoalLane-1")),
            Case("goal", "mid_plan", state = "mid_plan-distance", steps = listOf("GoalLane-2")),
            Case("goal", "mid_plan", state = "mid_plan-habit", steps = listOf("GoalLane-3")),
            Case("goal", "at_risk", state = "at_risk-race", steps = listOf("GoalLane-1")),
            Case("goal", "at_risk", state = "at_risk-distance", font = Font.F130, steps = listOf("GoalLane-2")),
            Case("goal", "edge_long_text", state = "edge_long_text-race", font = Font.F200, width = S, steps = listOf("GoalLane-1")),
            // at expanded width a goal from Today opens in the Goals list-detail (D58)
            Case("goal", "mid_plan", state = "mid_plan-race", width = T, steps = listOf("GoalLane-1")),
        ) + listOf(
            Case("you", "mid_plan"),
            Case("you", "mid_plan", dark = true),
            Case("you", "mid_plan", font = Font.F130),
            Case("you", "mid_plan", font = Font.F200, width = S),
            Case("you", "on_break"),
            Case("you", "edge_long_text"),
            Case("you", "mid_plan", width = T),
            // Appearance (D62): Dark picked; the app follows it
            Case("you", "mid_plan", state = "appearance-dark", dark = true, mutate = { it.copy(settings = it.settings.copy(theme = "dark")) }, steps = listOf("scroll:AppearanceHint")),
            // the Session guide (D64): the list from You, then an entry
            Case("you", "mid_plan", state = "guide", steps = listOf("scroll:SessionGuideRow", "SessionGuideRow")),
            Case("you", "mid_plan", state = "guide", dark = true, steps = listOf("scroll:SessionGuideRow", "SessionGuideRow")),
            Case("you", "mid_plan", state = "guide", font = Font.F200, width = S, steps = listOf("scroll:SessionGuideRow", "SessionGuideRow")),
            Case("you", "mid_plan", state = "guide", width = T, steps = listOf("scroll:SessionGuideRow", "SessionGuideRow")),
            Case("you", "mid_plan", state = "guide-intervals", steps = listOf("scroll:SessionGuideRow", "SessionGuideRow", "scroll:GuideRow-INTERVALS", "GuideRow-INTERVALS")),
            Case("you", "mid_plan", state = "guide-intervals", dark = true, steps = listOf("scroll:SessionGuideRow", "SessionGuideRow", "scroll:GuideRow-INTERVALS", "GuideRow-INTERVALS")),
        ) + listOf(
            Case("setup", "first_run", state = "welcome"),
            Case("setup", "first_run", state = "welcome", dark = true),
            Case("setup", "first_run", state = "welcome", font = Font.F200, width = S),
            Case("setup", "first_run", state = "kind", steps = listOf("GetStartedButton")),
            Case("setup", "first_run", state = "kind", dark = true, steps = listOf("GetStartedButton")),
            Case("setup", "first_run", state = "race-form", steps = listOf("GetStartedButton", "GoalKind-RACE")),
            Case("setup", "first_run", state = "race-form", font = Font.F130, steps = listOf("GetStartedButton", "GoalKind-RACE")),
        )
    }
}

