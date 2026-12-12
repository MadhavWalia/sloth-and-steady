package app.slothandsteady.ui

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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.Engine
import app.slothandsteady.ui.components.GoalLane
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.PillButton
import app.slothandsteady.ui.components.SlothMark
import app.slothandsteady.ui.components.StaggerChart
import app.slothandsteady.ui.theme.SlothTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h1200dp-xxhdpi", sdk = [35])
class ComponentGalleryTest {
    @get:Rule val compose = createComposeRule()

    @Composable
    private fun Gallery() {
        val plan = Engine.build(Samples.state, Samples.today)
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // launchers show the middle 72 dp of the 108 dp adaptive canvas
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFFAFAF8))) {
                        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.align(Alignment.Center).requiredSize(108.dp))
                    }
                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFC2492F)), contentAlignment = Alignment.Center) {
                        SlothMark(60.dp)
                    }
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFDDE5E9)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.align(Alignment.Center).requiredSize(108.dp), colorFilter = ColorFilter.tint(Color(0xFF24424F)))
                    }
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1B1C1E)), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.ic_notification), null, Modifier.size(24.dp))
                    }
                }
                plan.standings.forEachIndexed { i, s ->
                    GoalLane(i + 1, s, week = if (i == 0) plan.weekOf(Samples.today)!!.days else null, today = Samples.today,
                        note = if (i == 0) plan.weekOf(Samples.today)!!.note else null, onReview = {})
                }
                LaneEnd()
                StaggerChart(plan.standings, Modifier.padding(16.dp))
                Row(Modifier.padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Done", {}, Modifier.weight(1f))
                    PillButton("✓ Done", {}, Modifier.weight(1f), done = true)
                    PillButton("Skip", {}, filled = false)
                }
                Text("Sloth and Steady", Modifier.padding(22.dp), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }

    @Test fun light() { compose.setContent { SlothTheme(false) { Gallery() } }; compose.onRoot().captureRoboImage("screenshots/gallery_light.png") }
    @Test fun dark() { compose.setContent { SlothTheme(true) { Gallery() } }; compose.onRoot().captureRoboImage("screenshots/gallery_dark.png") }
    @Config(qualifiers = "w390dp-h1400dp-xxhdpi", fontScale = 1.3f)
    @Test fun largeFont() { compose.setContent { SlothTheme(true) { Gallery() } }; compose.onRoot().captureRoboImage("screenshots/gallery_dark_font130.png") }
}
