package app.slothandsteady.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import app.slothandsteady.SlothApp
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import app.slothandsteady.fixtures.Fixtures
import app.slothandsteady.shots.Shots
import app.slothandsteady.shots.themeTag
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * The widget rendered the way a launcher does: Glance composes RemoteViews, which are inflated into real views,
 * drawn to a bitmap and handed to Roborazzi (so record / verify / compare cover it like any other image).
 * Names: widget_<size>_<fixture-or-state>_<theme>.png, sizes as launcher cells (2x1 … 4x4, D60).
 * D49 on why not glance-appwidget-testing: this path keeps real RemoteViews, rounded corners included.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi", sdk = [35])
class WidgetScreenshotTest(private val case: Case) {
    @get:Rule val tmp = TemporaryFolder()
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    /** [on]: the kind of day to show; today moves to the first such day in the fixture's plan (rest, intervals …). */
    class Case(val size: String, val dp: DpSize, val fixture: String, val dark: Boolean = false, val state: String = fixture,
               val on: SessionType? = null, val mutate: (State) -> State = { it }) {
        val name = "widget_${size}_${state}_${themeTag(dark)}"
        override fun toString() = name
    }

    @Test fun shot() {
        val f = Fixtures.named(case.fixture)
        val state = case.mutate(f.state)
        SlothApp.model = AppModel(StateStore(tmp.newFolder()).also { it.save(state) }) { f.today }
        val today = case.on?.let { type -> firstDay(type, f.today) } ?: f.today
        SlothApp.today = { today }
        val ctx = if (case.dark) app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES }) else app
        val views = runBlocking { TodayWidget().compose(ctx, size = case.dp) }
        val d = ctx.resources.displayMetrics.density
        // a wallpaper-like lilac backdrop (the owner's home screen) with 12 dp around the widget, so its corners show
        val host = FrameLayout(ctx).apply { setBackgroundColor(if (case.dark) 0xFF6A58C9.toInt() else 0xFFD3C1EF.toInt()); setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt()) }
        val v: View = views.apply(ctx, host)
        host.addView(v, FrameLayout.LayoutParams((case.dp.width.value * d).toInt(), (case.dp.height.value * d).toInt()))
        val w = ((case.dp.width.value + 24) * d).toInt(); val h = ((case.dp.height.value + 24) * d).toInt()
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bmp))
        bmp.captureRoboImage(Shots.path(case.name), roborazziOptions = Shots.options)
    }

    private fun firstDay(type: SessionType, from: LocalDate): LocalDate =
        SlothApp.model.plan(from).weeks.flatMap { it.days }.first { !it.date.isBefore(from) && it.session.type == type && it.brk == null }.date

    companion object {
        private val mid = Fixtures.named("mid_plan").today
        private fun done(s: State) = Actions.setStatus(s, mid, Status.DONE, 4.2, 1610)
        private fun skipped(s: State) = Actions.setStatus(s, mid, Status.SKIPPED)
        private val sizes = listOf("2x1" to TodayWidget.S21, "3x1" to TodayWidget.S31, "4x1" to TodayWidget.S41, "2x2" to TodayWidget.S22,
            "3x2" to TodayWidget.S32, "4x2" to TodayWidget.S42, "4x3" to TodayWidget.S43, "4x4" to TodayWidget.S44)

        private fun dp(w: Int, h: Int) = DpSize(androidx.compose.ui.unit.Dp(w.toFloat()), androidx.compose.ui.unit.Dp(h.toFloat()))
        // measured from the owner's screenshots (1 dp = 1.53 px there)
        private val s26 = listOf("2x1" to dp(196, 105), "3x1" to dp(307, 105), "4x1" to dp(420, 105), "2x2" to dp(196, 237),
            "3x2" to dp(307, 237), "4x2" to dp(420, 237), "4x3" to dp(420, 369), "4x4" to dp(420, 501))

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases(): List<Case> =
            // every size, both themes, on an ordinary run day
            sizes.flatMap { (n, dp) -> listOf(Case(n, dp, "mid_plan"), Case(n, dp, "mid_plan", dark = true)) } +
            // each kind of day at 4×2 (rest has no button; done shows the green ring; a skip from the app shows Undo)
            listOf(
                Case("4x2", TodayWidget.S42, "mid_plan", state = "rest", on = SessionType.REST),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "intervals", on = SessionType.QUALITY),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "strength", on = SessionType.STRENGTH),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "time-trial", on = SessionType.TIME_TRIAL),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "race-day", on = SessionType.RACE),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "mid_plan-done", mutate = ::done),
                Case("4x2", TodayWidget.S42, "mid_plan", dark = true, state = "mid_plan-done", mutate = ::done),
                Case("4x2", TodayWidget.S42, "mid_plan", state = "mid_plan-skipped", mutate = ::skipped),
                Case("4x2", TodayWidget.S42, "on_break"),
                Case("4x2", TodayWidget.S42, "on_break", dark = true),
                Case("4x2", TodayWidget.S42, "at_risk"),
                Case("4x2", TodayWidget.S42, "at_risk", dark = true),
                Case("4x2", TodayWidget.S42, "edge_long_text"),
                // the pills on other days, and long text where it's tightest
                Case("3x1", TodayWidget.S31, "mid_plan", state = "mid_plan-done", mutate = ::done),
                Case("3x1", TodayWidget.S31, "mid_plan", dark = true, state = "rest", on = SessionType.REST),
                Case("3x1", TodayWidget.S31, "mid_plan", state = "strength", on = SessionType.STRENGTH),
                Case("2x1", TodayWidget.S21, "edge_long_text"),
                Case("4x1", TodayWidget.S41, "edge_long_text"),
                Case("4x4", TodayWidget.S44, "edge_long_text"),
                Case("4x4", TodayWidget.S44, "year_of_logs", dark = true),
                // a 4×2 on the Pixel launcher is ~218 dp tall: still the 4×2 layout (D61)
                Case("4x2-pixel", dp(315, 218), "mid_plan"),
                // the Appearance setting fixes the widget's theme whatever the phone's is (D62): dark on a light phone
                Case("4x2", TodayWidget.S42, "mid_plan", state = "appearance-dark", mutate = { it.copy(settings = it.settings.copy(theme = "dark")) }),
            ) +
            // the owner's Galaxy S26 Ultra (One UI) gives each cell far more room: every size there, and its rest day
            // in dark, as on the owner's screenshots; the layout scales up to keep the approved proportions (D61)
            s26.flatMap { (n, dp) -> listOf(Case("s26-$n", dp, "mid_plan", dark = true), Case("s26-$n", dp, "mid_plan", dark = true, state = "rest", on = SessionType.REST)) } +
            listOf(Case("s26-4x2", s26.toMap().getValue("4x2"), "mid_plan"), Case("s26-2x1", s26.toMap().getValue("2x1"), "edge_long_text"))
    }
}
