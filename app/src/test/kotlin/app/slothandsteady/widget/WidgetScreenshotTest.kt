package app.slothandsteady.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import app.slothandsteady.SlothApp
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Actions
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The widget rendered the way a launcher does: Glance composes RemoteViews, which are inflated into real views,
 * drawn to a bitmap and handed to Roborazzi (so record / verify / compare cover it like any other image).
 * Names: widget_<size>_<fixture-or-state>_<theme>.png (lld/12-ui-testing.md, phase 7; D49 on why not
 * glance-appwidget-testing: this path keeps real RemoteViews, rounded corners included).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi", sdk = [35])
class WidgetScreenshotTest {
    @get:Rule val tmp = TemporaryFolder()
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    private fun render(size: String, dp: DpSize, fixture: String, dark: Boolean = false, state: String = fixture, mutate: (State) -> State = { it }) {
        val f = Fixtures.named(fixture)
        SlothApp.model = AppModel(StateStore(tmp.newFolder()).also { it.save(mutate(f.state)) }) { f.today }
        SlothApp.today = { f.today }
        val ctx = if (dark) app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES }) else app
        val views = runBlocking { TodayWidget().compose(ctx, size = dp) }
        val d = ctx.resources.displayMetrics.density
        // a wallpaper-ish backdrop with 12 dp around the widget, so its corners and edges show
        val host = FrameLayout(ctx).apply { setBackgroundColor(if (dark) 0xFF2B3035.toInt() else 0xFFC9D3D6.toInt()); setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt()) }
        val v: View = views.apply(ctx, host)
        host.addView(v, FrameLayout.LayoutParams((dp.width.value * d).toInt(), (dp.height.value * d).toInt()))
        val w = ((dp.width.value + 24) * d).toInt(); val h = ((dp.height.value + 24) * d).toInt()
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bmp))
        bmp.captureRoboImage(Shots.path("widget_${size}_${state}_${themeTag(dark)}"), roborazziOptions = Shots.options)
    }

    private val tall = DpSize(300.dp, 400.dp)
    private fun done(s: State) = Actions.setStatus(s, Fixtures.named("mid_plan").today, Status.DONE, 4.2, 1610)

    @Test fun smallMid() = render("small", TodayWidget.SMALL, "mid_plan")
    @Test fun smallMidDark() = render("small", TodayWidget.SMALL, "mid_plan", dark = true)
    @Test fun smallEdge() = render("small", TodayWidget.SMALL, "edge_long_text")
    @Test fun mediumMid() = render("medium", TodayWidget.MEDIUM, "mid_plan")
    @Test fun mediumAtRiskDark() = render("medium", TodayWidget.MEDIUM, "at_risk", dark = true)
    @Test fun mediumEdge() = render("medium", TodayWidget.MEDIUM, "edge_long_text")
    @Test fun largeMid() = render("large", TodayWidget.LARGE, "mid_plan")
    @Test fun threeRowsMid() = render("4x3", TodayWidget.TALL, "mid_plan")
    @Test fun largeMidDoneDark() = render("large", TodayWidget.LARGE, "mid_plan", dark = true, state = "mid_plan-done", mutate = ::done)
    @Test fun largeOnBreak() = render("large", TodayWidget.LARGE, "on_break")
    @Test fun tallMid() = render("tall", tall, "mid_plan")
    @Test fun tallYearDark() = render("tall", tall, "year_of_logs", dark = true)
}
