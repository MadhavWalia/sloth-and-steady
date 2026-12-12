package app.slothandsteady.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.slothandsteady.engine.AtRisk
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Standing
import app.slothandsteady.ui.theme.Sloth
import java.time.LocalDate
import androidx.compose.ui.platform.testTag

/** A full-width lane: 2 dp lane lines, a 54 dp gutter with the numeral (or NOW), then the content. */
@Composable
fun LaneRow(gutter: String, modifier: Modifier = Modifier, small: Boolean = gutter.length > 2, gutterColor: Color = MaterialTheme.colorScheme.primary,
            tag: String = "LaneRow", content: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.testTag(tag).then(modifier).fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
        val w = 2.dp.toPx()
        drawRect(line, topLeft = Offset(0f, 0f), size = size.copy(height = w))
    }) {
        Box(Modifier.width(54.dp).fillMaxHeight().drawBehind {
            drawRect(line, topLeft = Offset(size.width - 2.dp.toPx(), 0f), size = size.copy(width = 2.dp.toPx()))
        }.padding(top = if (small) 18.dp else 12.dp), contentAlignment = Alignment.TopCenter) {
            Text(gutter, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.headlineMedium,
                color = gutterColor, textAlign = TextAlign.Center)
        }
        Box(Modifier.weight(1f).padding(start = 16.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)) { content() }
    }
}

/** The closing lane line under the last lane. */
@Composable
fun LaneEnd() {
    Box(Modifier.testTag("LaneEnd").fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** A goal marker against the on-schedule tick (lld/06-design-system.md, stagger rail). */
@Composable
fun StaggerRail(rail: Double, number: Int, phrase: String, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.onSurface
    // the marker glides to a new position (300 ms, standard easing); Remove animations makes it instant
    val shown by androidx.compose.animation.core.animateFloatAsState(rail.toFloat().coerceIn(-1f, 1f),
        androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "stagger")
    BoxWithConstraints(modifier.testTag("StaggerRail-$number").fillMaxWidth().height(26.dp).semantics { contentDescription = "Lane $number: $phrase" }) {
        val marker = 22.dp
        val half = (maxWidth - marker) / 2
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val y = size.height / 2
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
            val cx = size.width / 2
            drawRect(ink, topLeft = Offset(cx - 1.5.dp.toPx(), y - 10.dp.toPx()), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), 20.dp.toPx()))
        }
        Box(Modifier.offset(x = half + half * shown, y = 2.dp).size(marker).clip(CircleShape).background(ink),
            contentAlignment = Alignment.Center) {
            Text("$number", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.surface)
        }
    }
}

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

/** This week's days: done, today, upcoming, missed (dashed), break (hatched). */
@Composable
fun DayChips(days: List<Day>, today: LocalDate, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val x = Sloth.colors
    Row(modifier.testTag("DayChips").fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        days.forEachIndexed { i, d ->
            val isToday = d.date == today
            // a break is a pause, not a miss (lld/04-engine.md): break days are hatched, never dashed. Only a skip is missed.
            val missed = d.skipped && d.brk == null
            val shape = RoundedCornerShape(6.dp)
            val (bg, fg) = when {
                isToday -> c.primary to c.onPrimary
                d.done -> c.tertiaryContainer to c.onTertiaryContainer
                missed -> Color.Transparent to x.futureText
                d.date.isBefore(today) && d.session.isRun -> c.tertiaryContainer to c.onTertiaryContainer   // unmarked = done
                else -> x.futureBg to x.futureText
            }
            val state = when { isToday -> "today"; d.done -> "done"; d.brk != null -> "break"; missed -> "missed"; d.session.type == SessionType.REST -> "rest"; else -> "planned" }
            Box(Modifier.testTag("DayChip-${d.date}").weight(1f).heightIn(min = 28.dp).clip(shape).background(bg)
                .then(if (missed) Modifier.drawBehind {
                    drawRoundRect(x.futureText, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                } else Modifier)
                .then(if (d.brk != null) Modifier.drawBehind {
                    val step = 6.dp.toPx(); var o = -size.height
                    while (o < size.width) { drawLine(x.futureText.copy(alpha = 0.35f), Offset(o, size.height), Offset(o + size.height, 0f), 1.dp.toPx()); o += step }
                } else Modifier)
                .semantics { contentDescription = "${d.date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}: $state" },
                contentAlignment = Alignment.Center) {
                Text(DAY_LETTERS[i], style = MaterialTheme.typography.labelSmall, color = fg)
            }
        }
    }
}

/** One plain sentence under the affected lane. Not a banner, not a card. */
@Composable
fun AdjustmentLine(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.testTag("AdjustmentLine").padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Amber outlined label: a concrete condition and an action. */
@Composable
fun AtRiskFlag(risk: AtRisk, onReview: (() -> Unit)?, modifier: Modifier = Modifier) {
    val amber = Sloth.colors.atRisk
    Column(modifier.testTag("AtRiskFlag").padding(top = 8.dp).border(BorderStroke(1.5.dp, amber), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(risk.message, style = MaterialTheme.typography.bodySmall, color = amber)
        if (risk.suggestion != null && onReview != null) {
            // a real button (48 dp target), not just styled text
            androidx.compose.material3.TextButton(onReview, Modifier.testTag("ReviewTargetButton").heightIn(min = 48.dp).semantics { contentDescription = "Review target: ${risk.suggestion}" },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text(risk.suggestion + " ›", style = MaterialTheme.typography.labelLarge, color = amber)
            }
        } else risk.suggestion?.let {
            Text(it, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = amber)
        }
    }
}

/** A goal's lane: numeral, name and key figure, stagger rail, phrase and context, optional day chips. */
@Composable
fun GoalLane(number: Int, standing: Standing, modifier: Modifier = Modifier, week: List<Day>? = null, today: LocalDate = LocalDate.now(),
             note: String? = null, onReview: (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    LaneRow("$number", modifier.then(if (onClick != null) Modifier.clickableNoRipple(onClick) else Modifier), tag = "GoalLane-$number") {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(standing.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(8.dp))
                Text(standing.figure, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
            StaggerRail(standing.rail, number, standing.phrase, Modifier.padding(top = 6.dp))
            // The phrase is short and matters most: it keeps its width and the context wraps instead.
            Row(Modifier.padding(top = 2.dp)) {
                Text(standing.phrase, style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Spacer(Modifier.width(12.dp))
                Text(standing.context, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End)
            }
            if (week != null) DayChips(week, today, Modifier.padding(top = 10.dp))
            if (note != null) AdjustmentLine(note)
            standing.atRisk?.let { AtRiskFlag(it, onReview) }
        }
    }
}

/** Primary pill (Done) and outlined pill (Skip / Undo), 50 dp tall. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, done: Boolean = false, height: Dp = 50.dp,
               icon: Int? = if (done) app.slothandsteady.R.drawable.ic_check else null, tag: String = "${tagOf(text)}Button") {
    val c = MaterialTheme.colorScheme
    val tagged = Modifier.testTag(tag).then(modifier)
    if (filled) Button(onClick, tagged.heightIn(min = height), shape = CircleShape,
        colors = if (done) ButtonDefaults.buttonColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer)
        else ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
        border = if (done) BorderStroke(1.5.dp, c.tertiary) else null) {
        icon?.let { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(it), null, Modifier.size(20.dp).padding(end = 4.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge)
    } else OutlinedButton(onClick, tagged.heightIn(min = height), shape = CircleShape, border = BorderStroke(1.5.dp, c.onSurface),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.onSurface)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
