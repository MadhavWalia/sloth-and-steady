package app.slothandsteady.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.slothandsteady.ui.forms.DurationInput
import app.slothandsteady.ui.forms.DurationState
import app.slothandsteady.ui.theme.SlothTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Typing a race time key by key, as a person does (D56: digits used to append to "00" and jump on every key). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DurationInputTest {
    @get:Rule val compose = createComposeRule()

    /** Types [keys] one at a time; after two digits a box hands focus on, so each key goes to the box that has it. */
    private fun typeInto(state: DurationState, vararg keys: String) {
        compose.setContent { SlothTheme(false) { DurationInput(state, 21_097.5, autoFocus = false) } }
        compose.onNodeWithTag("TimeBox-Hours").performClick()
        val boxes = listOf("TimeBox-Hours", "TimeBox-Minutes", "TimeBox-Seconds")
        val fields = listOf({ state.h }, { state.m }, { state.s })
        keys.forEachIndexed { i, k ->
            val box = (i / 2).coerceAtMost(2)
            // deliver the key the way the emulator's keyboard did when select-all hadn't landed yet: appended to the
            // box's current text ("00" + "5"), not replacing it. This is the case that produced 00:15:00.
            compose.onNodeWithTag(boxes[box]).performTextReplacement(fields[box]().text + k)
            compose.waitForIdle()
        }
    }

    @Test fun typingOneFiftyFiveGivesOneFiftyFive() {
        val state = DurationState(0)
        typeInto(state, "0", "1", "5", "5", "0", "0")
        assertEquals(1 * 3600 + 55 * 60, state.seconds)
    }

    @Test fun theFirstKeyReplacesAnExistingValue() {
        val state = DurationState(2 * 3600 + 10 * 60)   // 02:10:00, retyped as 01:55:30
        typeInto(state, "0", "1", "5", "5", "3", "0")
        assertEquals(1 * 3600 + 55 * 60 + 30, state.seconds)
    }
}
