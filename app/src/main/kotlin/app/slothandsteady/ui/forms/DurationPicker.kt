package app.slothandsteady.ui.forms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.slothandsteady.engine.hms
import androidx.compose.ui.platform.testTag

/**
 * A race time picker in the Material 3 time-input style (m3.material.io/components/time-pickers):
 * big boxed fields, the focused one filled, a label under each, Cancel / OK.
 * Durations, not clock times, so hours · minutes · seconds and no dial (a dial can't hold seconds).
 */
@Composable
fun DurationField(label: String, seconds: Int?, onChange: (Int?) -> Unit, modifier: Modifier = Modifier,
                  emptyText: String = "not set", clearText: String? = null, distanceM: Double? = null) {
    var open by remember { mutableStateOf(false) }
    // the one field pattern (D52): label on the outline, the time inside, a clock saying what opens
    app.slothandsteady.ui.components.PickerField(label, seconds?.let { hms(it.toDouble()) } ?: emptyText.replaceFirstChar { it.uppercase() },
        app.slothandsteady.R.drawable.ic_clock, { open = true }, modifier.padding(top = 8.dp), placeholder = seconds == null,
        tag = "DurationField-${app.slothandsteady.ui.components.tagOf(label)}")
    if (open) DurationDialog(label, seconds, distanceM, clearText,
        onDismiss = { open = false }, onConfirm = { onChange(it); open = false })
}

@Composable
fun DurationDialog(title: String, seconds: Int?, distanceM: Double?, clearText: String?,
                   onDismiss: () -> Unit, onConfirm: (Int?) -> Unit) {
    val state = remember { DurationState(seconds ?: 0) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { DurationInput(state, distanceM) },
        confirmButton = { app.slothandsteady.ui.components.TextAction("OK", { onConfirm(state.seconds) }, enabled = state.valid) },
        dismissButton = {
            Row {
                clearText?.let { app.slothandsteady.ui.components.TextAction(it, { onConfirm(null) }) }
                app.slothandsteady.ui.components.TextAction("Cancel", onDismiss)
            }
        })
}

class DurationState(initial: Int) {
    var h by mutableStateOf(field(initial / 3600))
    var m by mutableStateOf(field(initial % 3600 / 60))
    var s by mutableStateOf(field(initial % 60))
    private fun field(v: Int) = TextFieldValue(v.toString().padStart(2, '0'))
    private fun n(v: TextFieldValue) = v.text.toIntOrNull() ?: 0
    val valid get() = (seconds ?: 0) > 0
    val seconds: Int? get() = (n(h) * 3600 + n(m) * 60 + n(s)).takeIf { it > 0 }
}

/** The fields alone, so a screenshot can show them without a dialog window. */
@Composable
fun DurationInput(state: DurationState, distanceM: Double?, autoFocus: Boolean = true) {
    val focus = remember { List(3) { FocusRequester() } }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { focus[if (state.h.text.toIntOrNull() == 0) 1 else 0].requestFocus() } }
    // a dialog is its own window: expose its tags as resource ids here too
    Column(Modifier.semantics { testTagsAsResourceId = true }.testTag("DurationInput")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.Center) {
            TimeBox(state.h, { state.h = it }, "Hours", 99, focus[0], focus[1], Modifier.weight(1f))
            Colon()
            TimeBox(state.m, { state.m = it }, "Minutes", 59, focus[1], focus[2], Modifier.weight(1f))
            Colon()
            TimeBox(state.s, { state.s = it }, "Seconds", 59, focus[2], null, Modifier.weight(1f))
        }
        // the pace this time means, so a typo (55 minutes for a half) shows at once
        val sec = state.seconds
        val note = if (sec != null && distanceM != null && distanceM > 0) "${pace(sec / (distanceM / 1000))} /km on average" else "Enter a time."
        Text(note, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun pace(secPerKm: Double): String { val t = Math.round(secPerKm).toInt(); return "${t / 60}:${(t % 60).toString().padStart(2, '0')}" }

@Composable
private fun Colon() = Text(":", Modifier.width(20.dp).padding(top = 6.dp), textAlign = TextAlign.Center,
    style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp), color = MaterialTheme.colorScheme.onSurface)

@Composable
private fun TimeBox(value: TextFieldValue, onValue: (TextFieldValue) -> Unit, label: String, max: Int,
                me: FocusRequester, next: FocusRequester?, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    // true from gaining focus until the first keystroke: that keystroke replaces the box's value. Select-all on focus
    // alone isn't reliable (it lands asynchronously), and when it missed, digits were appended to "00" and the box
    // jumped on every key: typing 0 1 5 5 0 0 gave 00:15:00 (found by the setup flow, D56).
    var fresh by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(Modifier.fillMaxWidth().height(72.dp), shape = RoundedCornerShape(8.dp),
            // the focused box is a selection: infield green, not clay (D52)
            color = if (focused) c.secondaryContainer else c.surfaceContainerHighest,
            border = if (focused) BorderStroke(2.dp, c.tertiary) else null) {
          androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
          // select-all on entry stays (typing replaces), but without a highlight block over the digits
          androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides
              androidx.compose.foundation.text.selection.TextSelectionColors(c.tertiary, androidx.compose.ui.graphics.Color.Transparent)) {
            BasicTextField(value,
                { v ->
                    val incoming = v.text
                    // the first key after focus replaces: drop the old value whether the selection landed or not
                    val typed = if (fresh && incoming.length > value.text.length && incoming.startsWith(value.text)) incoming.substring(value.text.length) else incoming
                    if (incoming != value.text) fresh = false
                    val digits = typed.filter(Char::isDigit).takeLast(2)
                    // like the M3 time input, a value out of range is refused rather than flagged
                    if ((digits.toIntOrNull() ?: 0) > max) return@BasicTextField
                    onValue(TextFieldValue(digits, TextRange(digits.length)))
                    if (digits.length == 2 && v.text != value.text) next?.requestFocus()
                },
                Modifier.testTag("TimeBox-$label").focusRequester(me).semantics { contentDescription = label }
                    .onFocusChanged {
                        focused = it.isFocused
                        fresh = it.isFocused
                        // select all on entry, so typing replaces the value like the M3 time input
                        if (it.isFocused) onValue(value.copy(selection = TextRange(0, value.text.length)))
                    }
                    .fillMaxWidth(),
                singleLine = true,
                textStyle = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp, textAlign = TextAlign.Center,
                    fontFeatureSettings = "tnum", color = if (focused) c.onSecondaryContainer else c.onSurface),
                cursorBrush = SolidColor(c.tertiary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = if (next != null) ImeAction.Next else ImeAction.Done))
          }
          }
        }
        Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}
