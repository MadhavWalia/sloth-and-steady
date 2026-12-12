package app.slothandsteady.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.AtRisk
import app.slothandsteady.engine.Standing
import app.slothandsteady.engine.Trend
import app.slothandsteady.ui.theme.Sloth
import app.slothandsteady.ui.theme.bib
import kotlin.math.max
import kotlin.math.pow

/**
 * The gutter column's width: 54 dp, growing with the system font scale so "NOW" and numerals never wrap, and
 * computed (not measured per row) so every lane on a screen keeps one aligned gutter (lld/13, 2× fixes).
 */
@Composable
fun gutterWidth(): Dp = (54f * max(1f, LocalDensity.current.fontScale).pow(0.7f)).dp

/**
 * A full-width lane: 2 dp lane lines, a gutter with the numeral (or NOW / a weekday), then the content.
 * Numeral gutters carry the clay wash and race-bib numerals (D51); label gutters stay clear.
 */
@Composable
fun LaneRow(
    gutter: String, modifier: Modifier = Modifier, small: Boolean = gutter.length > 2,
    gutterColor: Color = MaterialTheme.colorScheme.primary, tag: String = "LaneRow",
    gutterBg: Color = if (small || gutter.isEmpty()) Color.Transparent else Sloth.colors.gutterWash,
    background: Color = Color.Transparent, line: Color = MaterialTheme.colorScheme.outlineVariant,
    gutterContent: (@Composable () -> Unit)? = null,
    vertical: Dp = 14.dp,
    /** Centre the gutter label vertically (the NOW lane, as in the widget) instead of aligning it with the first line. */
    gutterCentered: Boolean = false,
    content: @Composable () -> Unit,
) {
    // a tag passed in the caller's modifier wins over the default (the first testTag in a chain is the one kept)
    Row(modifier.testTag(tag).fillMaxWidth().height(IntrinsicSize.Min).background(background).drawBehind {
        drawRect(line, topLeft = Offset(0f, 0f), size = size.copy(height = 2.dp.toPx()))
    }) {
        Box(Modifier.width(gutterWidth()).fillMaxHeight().background(gutterBg).drawBehind {
            drawRect(line, topLeft = Offset(size.width - 2.dp.toPx(), 0f), size = size.copy(width = 2.dp.toPx()))
        }.padding(top = if (gutterCentered) 0.dp else if (small) vertical + 4.dp else 12.dp),
            contentAlignment = if (gutterCentered) Alignment.Center else Alignment.TopCenter) {
            when {
                gutterContent != null -> gutterContent()
                gutter.isNotEmpty() -> Text(gutter, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.headlineMedium.bib(),
                    color = gutterColor, maxLines = 1, softWrap = false)
            }
        }
        Box(Modifier.weight(1f).padding(start = 16.dp, end = 20.dp, top = vertical, bottom = vertical)) { content() }
    }
}

/** The closing lane line under the last lane. */
@Composable
fun LaneEnd() {
    Box(Modifier.testTag("LaneEnd").fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/**
 * A goal's marker against the on-schedule tick, on a short piece of running track (D51): a terracotta band with
 * white lane lines. The band is the lane, not a fill; the marker's position is the progress. The marker grows
 * with the font scale so its numeral is never clipped.
 */
@Composable
fun StaggerRail(rail: Double, number: Int, phrase: String, modifier: Modifier = Modifier, big: Boolean = false) {
    val x = Sloth.colors
    val ink = MaterialTheme.colorScheme.onSurface
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val marker = (if (big) 28.dp else 22.dp) * scale
    val band = if (big) 16.dp else 12.dp
    val height = marker + 6.dp
    // the marker glides to a new position (300 ms, standard easing); Remove animations makes it instant
    val shown by androidx.compose.animation.core.animateFloatAsState(rail.toFloat().coerceIn(-1f, 1f),
        androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "stagger")
    BoxWithConstraints(modifier.testTag("StaggerRail-$number").fillMaxWidth().height(height).semantics { contentDescription = "Lane $number: $phrase" }) {
        val half = (maxWidth - marker) / 2
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val y = size.height / 2
            val b = band.toPx()
            drawRoundRect(x.track, topLeft = Offset(0f, y - b / 2), size = Size(size.width, b), cornerRadius = CornerRadius(b / 2))
            val inset = 6.dp.toPx(); val lw = 1.5.dp.toPx(); val edge = if (big) 3.dp.toPx() else 2.dp.toPx()
            drawRect(x.trackLine, topLeft = Offset(inset, y - b / 2 + edge), size = Size(size.width - 2 * inset, lw))
            drawRect(x.trackLine, topLeft = Offset(inset, y + b / 2 - edge - lw), size = Size(size.width - 2 * inset, lw))
            val tick = (b + 10.dp.toPx()).coerceAtMost(size.height - 2.dp.toPx())
            drawRect(ink, topLeft = Offset(size.width / 2 - 1.5.dp.toPx(), y - tick / 2), size = Size(3.dp.toPx(), tick))
        }
        Box(Modifier.offset(x = half + half * shown, y = 3.dp).size(marker).clip(CircleShape).background(ink), contentAlignment = Alignment.Center) {
            Text("$number", style = (if (big) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall).bib(),
                color = MaterialTheme.colorScheme.surface, maxLines = 1)
        }
    }
}

/**
 * A goal's one status signal (D50): the phrase, coloured by meaning (D51): green when going well (ahead or on
 * schedule), ink when behind or not started (never failure), amber with a symbol when at risk.
 */
@Composable
fun GoalPhrase(s: Standing, modifier: Modifier = Modifier) {
    val x = Sloth.colors
    val color = when {
        s.atRisk != null -> x.atRisk
        !s.started -> MaterialTheme.colorScheme.onSurface
        s.reached || s.trend != Trend.BEHIND -> x.good
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(modifier.testTag("GoalPhrase"), verticalAlignment = Alignment.CenterVertically) {
        if (s.atRisk != null) {
            Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(16.dp), tint = color)
            Spacer(Modifier.width(6.dp))
        }
        Text(s.phrase + if (s.atRisk != null) " · at risk" else "", style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** One plain sentence about what changed. Not a banner, not a card. */
@Composable
fun AdjustmentLine(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.testTag("AdjustmentLine").padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

/**
 * The one amber block (only in goal detail, D50): what is wrong, one sentence with the proposed value, and one
 * short action. Symbol plus words, never colour alone.
 */
@Composable
fun AtRiskFlag(risk: AtRisk, onAction: (() -> Unit)?, modifier: Modifier = Modifier) {
    val amber = Sloth.colors.atRisk
    Column(modifier.testTag("AtRiskFlag").fillMaxWidth().border(BorderStroke(1.5.dp, amber), RoundedCornerShape(8.dp))
        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp)) {
        Row {
            Icon(painterResource(R.drawable.ic_warning), null, Modifier.padding(top = 2.dp, end = 8.dp).size(18.dp), tint = amber)
            Column(Modifier.weight(1f)) {
                Text(risk.message, style = MaterialTheme.typography.bodyMedium, color = amber)
                risk.suggestion?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = amber) }
            }
        }
        val action = risk.action
        if (action != null && onAction != null) TextAction(action, onAction, Modifier.padding(start = 18.dp), color = amber, chevron = true, tag = "ReviewTargetButton")
        else Spacer(Modifier.height(6.dp))
    }
}

/**
 * A goal's lane on Today (D50): numeral, name with a chevron, the track band, one coloured phrase. The whole lane
 * opens the goal's detail.
 */
@Composable
fun GoalLane(number: Int, standing: Standing, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val clickable = if (onClick != null) Modifier.clickable(onClickLabel = "Open details", onClick = onClick) else Modifier
    LaneRow("$number", modifier.then(clickable), tag = "GoalLane-$number") {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(standing.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (onClick != null) Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StaggerRail(standing.rail, number, standing.phrase, Modifier.padding(top = 6.dp))
            GoalPhrase(standing, Modifier.padding(top = 2.dp))
        }
    }
}

/**
 * The two strong button kinds (D52), both 48 dp pills: filled clay for the one act-now action on a screen,
 * outlined for its pair. A done Done is green with a drawn check. Labels: a verb and at most one more word.
 */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, done: Boolean = false, height: Dp = 48.dp,
               icon: Int? = if (done) R.drawable.ic_check else null, tag: String = "${tagOf(text)}Button") {
    val c = MaterialTheme.colorScheme
    val tagged = Modifier.exposed().testTag(tag).then(modifier)
    if (filled) Button(onClick, tagged.heightIn(min = height), shape = CircleShape,
        colors = if (done) ButtonDefaults.buttonColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer)
        else ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
        border = if (done) BorderStroke(1.5.dp, c.tertiary) else null) {
        icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp).padding(end = 4.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    } else OutlinedButton(onClick, tagged.heightIn(min = height), shape = CircleShape, border = BorderStroke(1.5.dp, c.onSurface),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.onSurface)) {
        icon?.let { Icon(painterResource(it), null, Modifier.size(20.dp).padding(end = 4.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** The quiet button kind (D52): a text button in ink (or a given colour), 48 dp tall, optionally with a chevron. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface,
               chevron: Boolean = false, tag: String = "${tagOf(text)}Button", enabled: Boolean = true) {
    TextButton(onClick, Modifier.exposed().testTag(tag).then(modifier).heightIn(min = 48.dp), enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = color), contentPadding = PaddingValues(horizontal = 8.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        if (chevron) Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 2.dp).size(18.dp))
    }
}

/** Buttons side by side with the standard 10 dp gap. */
@Composable
fun ButtonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = content)
