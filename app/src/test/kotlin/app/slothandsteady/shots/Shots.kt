package app.slothandsteady.shots

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions

/**
 * Shared screenshot setup (lld/12-ui-testing.md, phase 7).
 *
 * Baselines live in app/src/test/screenshots/ and are committed. Names follow
 *   <subject>_<fixture-or-state>_<theme>_<font>_<width>.png   (today_mid_plan_dark_f130_phone.png)
 * so a file name is enough to point at a screen, state and setting.
 *
 * Width and font scale are set per image by [Frame] (a fixed-size box with its own Configuration and Density)
 * rather than per test class, so one parameterised test can cover the whole matrix.
 */
object Shots {
    const val DIR = "src/test/screenshots"

    fun path(name: String) = "$DIR/$name.png"

    /**
     * Up to 0.2% of pixels may differ, so anti-aliasing noise between machines passes but a moved line, a new
     * word or a colour change fails. Don't raise it to hide a real difference (ground rules, CLAUDE.md).
     */
    @OptIn(ExperimentalRoborazziApi::class)
    val options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.002f))

    const val FRAME = "Frame"
}

enum class Width(val tag: String, val w: Int, val h: Int) {
    PHONE("phone", 411, 891),
    SMALL("small", 360, 780),
    TABLET("tablet", 840, 1000),
}

enum class Font(val tag: String, val scale: Float) { F100("f100", 1f), F130("f130", 1.3f), F200("f200", 2f) }

fun themeTag(dark: Boolean) = if (dark) "dark" else "light"

/** A device-sized frame: [width]'s size, [font]'s scale, and a Configuration that says so (the nav rail reads it). */
@Composable
fun Frame(width: Width, font: Font, fullHeight: Boolean = true, content: @Composable () -> Unit) {
    val cfg = Configuration(LocalConfiguration.current).apply { screenWidthDp = width.w; screenHeightDp = width.h; fontScale = font.scale }
    CompositionLocalProvider(LocalConfiguration provides cfg, LocalDensity provides Density(LocalDensity.current.density, font.scale)) {
        val size = if (fullHeight) Modifier.requiredSize(width.w.dp, width.h.dp) else Modifier.width(width.w.dp).wrapContentHeight()
        Box(Modifier.testTag(Shots.FRAME).then(size)) { content() }
    }
}
