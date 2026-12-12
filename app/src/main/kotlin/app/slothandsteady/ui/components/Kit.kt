package app.slothandsteady.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.ui.theme.Sloth
import androidx.compose.ui.semantics.testTagsAsResourceId

/*
 * The shared kit (D52, design/ui-refresh/kit.html). Every screen builds from these so buttons, fields, titles and
 * rows look and behave the same everywhere.
 */

/**
 * Exposes this node's test tag (and its children's) as resource ids for Maestro and uiautomator. The app root does
 * this for the main window; kit controls do it themselves so they're addressable inside dialogs and sheets too,
 * which are separate windows (lld/12-ui-testing.md).
 */
fun Modifier.exposed(): Modifier = semantics { testTagsAsResourceId = true }

/** Every field's shape: 8 dp, the same as chips and flags (D52). */
val FieldShape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

/** Focus and selection are infield green everywhere (D52); clay stays for act now. For every text field. */
@Composable
fun fieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.tertiary, focusedLabelColor = MaterialTheme.colorScheme.tertiary,
    cursorColor = MaterialTheme.colorScheme.tertiary,
    selectionColors = androidx.compose.foundation.text.selection.TextSelectionColors(MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)))

/** The date picker with green selection (D52). */
@Composable
fun datePickerColors() = androidx.compose.material3.DatePickerDefaults.colors(
    selectedDayContainerColor = MaterialTheme.colorScheme.tertiary, selectedDayContentColor = MaterialTheme.colorScheme.surface,
    todayDateBorderColor = MaterialTheme.colorScheme.tertiary, todayContentColor = MaterialTheme.colorScheme.tertiary,
    selectedYearContainerColor = MaterialTheme.colorScheme.tertiary, selectedYearContentColor = MaterialTheme.colorScheme.surface)

/** The clock time picker (reminders) with green selection (D52). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun timePickerColors() = androidx.compose.material3.TimePickerDefaults.colors(
    selectorColor = MaterialTheme.colorScheme.tertiary,
    timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    clockDialSelectedContentColor = MaterialTheme.colorScheme.surface)

/** A tab's title (Plan, Goals, You) and setup step headers: one style everywhere. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier, sub: String? = null) {
    Column(modifier.testTag("ScreenTitle").padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 12.dp)) {
        Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
        sub?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The bar on pushed screens (goal detail, editors): back, then a short title. */
@Composable
fun BackBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.testTag("BackBar").fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 22.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack, Modifier.testTag("BackButton")) { Icon(painterResource(R.drawable.ic_chevron_left), "Back", tint = MaterialTheme.colorScheme.onSurface) }
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** A section title: sentence case, 16 sp semibold, a heading for screen readers (D52: no capitals, no kicker). */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.testTag("SectionTitle").padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
}

/** "+ Add goal": adding is the last row of its list, not a stack of buttons (D52). */
@Composable
fun AddRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val green = Sloth.colors.good
    LaneRow("", modifier.clickable(onClick = onClick).semantics { role = Role.Button }, tag = "${tagOf(text)}Row", gutterContent = {
        Icon(painterResource(R.drawable.ic_add), null, Modifier.padding(top = 1.dp).size(22.dp), tint = green)
    }) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = green)
    }
}

/** A settings row: label (and an optional line under it), its value, a chevron or a trailing control. */
@Composable
fun SettingRow(label: String, value: String? = null, modifier: Modifier = Modifier, sub: String? = null, onClick: (() -> Unit)? = null,
               trailing: (@Composable () -> Unit)? = null) {
    LaneRow("", modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier), tag = "${tagOf(label)}Row") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            value?.let { Text(it, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            trailing?.invoke()
            if (onClick != null && trailing == null) Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 6.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The one field pattern (D52): Material's outlined field with the label on the outline and the value inside. A
 * picker field is read-only, shows what opens with a trailing icon (calendar, clock), and opens on tap.
 */
@Composable
fun PickerField(label: String, value: String, icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier, placeholder: Boolean = false, tag: String) {
    Box(modifier.exposed().testTag(tag).fillMaxWidth()) {
        OutlinedTextField(value, {}, Modifier.fillMaxWidth(), readOnly = true, singleLine = true, label = { Text(label) }, shape = FieldShape, colors = fieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = if (placeholder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface),
            trailingIcon = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
        // the whole field opens the picker (a read-only text field doesn't take taps itself)
        Box(Modifier.matchParentSize().padding(top = 8.dp).clickable(onClickLabel = "Change $label", onClick = onClick).semantics { role = Role.Button })
    }
}
