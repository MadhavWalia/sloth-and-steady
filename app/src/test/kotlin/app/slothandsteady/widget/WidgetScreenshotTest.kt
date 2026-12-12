package app.slothandsteady.widget

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import app.slothandsteady.SlothApp
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Status
import app.slothandsteady.ui.Samples
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the widget the way a launcher does: Glance composes RemoteViews, which are
 * inflated into real views and captured (lld/07-widget.md).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [35])
class WidgetScreenshotTest {
    @get:Rule val tmp = TemporaryFolder()
    private val app: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun sample() {
        SlothApp.model = AppModel(StateStore(tmp.root).also { it.save(Samples.state) }) { Samples.today }
        SlothApp.today = { Samples.today }
    }

    private fun render(name: String, size: DpSize, dark: Boolean = false) {
        val ctx = if (dark) app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES }) else app
        val views = runBlocking { TodayWidget().compose(ctx, size = size) }
        val d = ctx.resources.displayMetrics.density
        val host = FrameLayout(ctx).apply { setBackgroundColor(if (dark) 0xFF2B3035.toInt() else 0xFFC9D3D6.toInt()); setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt()) }
        val v: View = views.apply(ctx, host)
        host.addView(v, FrameLayout.LayoutParams((size.width.value * d).toInt(), (size.height.value * d).toInt()))
        val w = ((size.width.value + 24) * d).toInt(); val h = ((size.height.value + 24) * d).toInt()
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        // Roborazzi's view capture needs an Activity; a detached widget view is drawn straight to a bitmap.
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        host.draw(android.graphics.Canvas(bmp))
        java.io.File("screenshots").mkdirs()
        java.io.FileOutputStream("screenshots/$name.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun small() = render("widget_small", TodayWidget.SMALL)
    @Test fun medium() = render("widget_medium", TodayWidget.MEDIUM)
    @Test fun large() = render("widget_large", TodayWidget.LARGE)
    @Test fun largeTall() = render("widget_large_tall", DpSize(300.dp, 400.dp))
    @Test fun largeDarkDone() {
        SlothApp.model.update { Actions.setStatus(it, Samples.today, Status.DONE, 4.2, 1610) }
        render("widget_large_dark_done", TodayWidget.LARGE, dark = true)
    }
}
