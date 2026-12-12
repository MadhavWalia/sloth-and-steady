package app.slothandsteady.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.slothandsteady.data.AppModel
import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.State
import app.slothandsteady.ui.theme.SlothTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every screen at phone size, rendered on the JVM (lld/09-build-plan.md, phase 4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi", sdk = [35])
class ScreensTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private fun model(state: State = Samples.state) = AppModel(StateStore(tmp.root).also { it.save(state) }) { Samples.today }

    private fun shot(name: String, dark: Boolean = false, tab: Tab = Tab.TODAY, state: State = Samples.state) {
        val m = model(state)
        compose.setContent { SlothTheme(dark) { AppRoot(m, Samples.today, tab) } }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test fun todayLight() = shot("today_light")
    @Test fun todayDark() = shot("today_dark", dark = true)
    @Config(fontScale = 1.3f) @Test fun todayDarkLargeFont() = shot("today_dark_font130", dark = true)
    @Test fun planLight() = shot("plan_light", tab = Tab.PLAN)
    @Test fun progressLight() = shot("progress_light", tab = Tab.PROGRESS)
    @Test fun youLight() = shot("you_light", tab = Tab.YOU)
    @Test fun setupWelcome() = shot("setup_welcome", state = State())
    @Config(qualifiers = "w840dp-h900dp-xhdpi") @Test fun todayTablet() = shot("today_tablet")
    @Config(qualifiers = "w390dp-h1500dp-xxhdpi") @Test fun progressFull() = shot("progress_full", tab = Tab.PROGRESS)
    @Test fun todayDone() = shot("today_done", state = app.slothandsteady.engine.Actions.setStatus(Samples.state, Samples.today, app.slothandsteady.engine.Status.DONE, 4.2, 1610))
}
