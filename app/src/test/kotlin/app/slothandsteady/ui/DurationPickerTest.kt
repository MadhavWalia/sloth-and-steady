package app.slothandsteady.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.slothandsteady.ui.forms.DurationInput
import app.slothandsteady.ui.forms.DurationState
import app.slothandsteady.ui.theme.SlothTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The race-time picker as it sits in its dialog (drawn inline: a dialog window isn't part of onRoot). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h420dp-xxhdpi", sdk = [35])
class DurationPickerTest {
    @get:Rule val compose = createComposeRule()

    @Composable
    private fun Dialog(state: DurationState, distanceM: Double) = Surface(color = MaterialTheme.colorScheme.background) {
        Surface(Modifier.padding(24.dp).width(363.dp), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp)) {
                Text("Target time", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Column(Modifier.padding(top = 16.dp, bottom = 24.dp)) { DurationInput(state, distanceM) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton({}) { Text("Just finish") }; TextButton({}) { Text("Cancel") }; TextButton({}) { Text("OK") }
                }
            }
        }
    }

    @Test fun light() {
        compose.setContent { SlothTheme(dark = false) { Dialog(DurationState(1 * 3600 + 55 * 60), 21_097.5) } }
        compose.onRoot().captureRoboImage("screenshots/time_picker_light.png")
    }

    @Test fun darkFiveK() {
        compose.setContent { SlothTheme(dark = true) { Dialog(DurationState(24 * 60 + 30), 5_000.0) } }
        compose.onRoot().captureRoboImage("screenshots/time_picker_dark_5k.png")
    }
}
