package app.slothandsteady.ui.learn

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.slothandsteady.R
import app.slothandsteady.engine.Guide
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Session
import app.slothandsteady.ui.Fmt
import app.slothandsteady.ui.components.BackBar
import app.slothandsteady.ui.components.LaneEnd
import app.slothandsteady.ui.components.LaneRow
import app.slothandsteady.ui.components.ScreenTitle
import app.slothandsteady.ui.components.SectionTitle
import app.slothandsteady.ui.components.SessionShape
import app.slothandsteady.ui.components.TextAction
import app.slothandsteady.ui.components.exposed
import java.time.LocalDate

/*
 * How to run it (D64): one set of explanations, shown by the sheet from Today and the day sheet (A) and by the Session
 * guide in You (B). Seven parts: name and gloss, what it is, its shape, the session worked out from your paces, how it
 * should feel, why it is in your plan, and what to do if you can't.
 */

/** The "How to run it" text action, on Today's NOW lane and in the day sheet. Shown only for sessions with an explanation. */
@Composable
fun HowToRunAction(s: Session, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (Guide.kindOf(s) == null) return
    TextAction("How to run it", onClick, modifier, chevron = true)
}

/** The explanation itself. [mine] heads the worked-out session ("Today's session", "Your next one: Tue 12 Jan"). */
@Composable
fun Explanation(e: Guide.Explained, mine: String?, plan: Plan, today: LocalDate, onGuide: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val entry = e.entry
    Column(modifier.testTag("Explanation-${entry.kind.name}")) {
        Text(entry.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        Text(entry.gloss, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
        Text(entry.what, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        e.shape?.let { SessionShape(it, Modifier.padding(top = 18.dp)) }
        // the phases have weeks instead of a session
        if (entry.kind.group == Guide.Group.PLAN) Guide.weeksOf(entry.kind, plan)?.let { w ->
            SectionTitle("In your plan")
            Text(if (w.first == w.last) "Week ${w.first}" else "Weeks ${w.first}–${w.last}", style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        }
        if (e.steps.isNotEmpty()) {
            mine?.let { SectionTitle(it) }
            if (entry.kind.group == Guide.Group.STRENGTH) Routine(e.steps) else Steps(e.steps)
        }
        entry.feel?.let { (head, words) ->
            SectionTitle("How it should feel")
            Text(head, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Text(words, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        }
        SectionTitle(if (entry.kind.group == Guide.Group.PLAN) "Why" else "Why it's in your plan")
        Text(entry.why, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        entry.cant?.let {
            SectionTitle("If you can't")
            Text(it, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
        }
        if (onGuide != null) TextAction("Session guide", onGuide, Modifier.padding(top = 12.dp).offset(x = (-8).dp), chevron = true)
    }
}

/** Warm up · 2 km easy · 6:19–6:57 /km, one step a row between hairlines; the figure in the bold face. */
@Composable
private fun Steps(steps: List<Guide.Step>) {
    val c = MaterialTheme.colorScheme
    val stacked = LocalDensity.current.fontScale >= 1.5f
    Column(Modifier.testTag("Steps")) {
        steps.forEach { s ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
            val value = @Composable {
                Column {
                    Text(buildAnnotatedString {
                        if (s.figure.isNotEmpty()) withStyle(SpanStyle(fontWeight = MaterialTheme.typography.titleMedium.fontWeight)) { append(s.figure) }
                        if (s.figure.isNotEmpty() && s.words.isNotEmpty()) append(" ")
                        append(s.words)
                    }, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                    if (s.note.isNotEmpty()) Text(s.note, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }
            if (stacked) Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(s.label, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                value()
            } else Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(s.label, Modifier.width(100.dp).padding(top = 2.dp, end = 12.dp), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Box(Modifier.weight(1f)) { value() }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
    }
}

/** A strength routine: exercise on the left, sets on the right, as on Today. */
@Composable
private fun Routine(steps: List<Guide.Step>) {
    val c = MaterialTheme.colorScheme
    val stacked = LocalDensity.current.fontScale >= 1.5f
    Column(Modifier.testTag("Steps")) {
        steps.forEach { s ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
            if (stacked) Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(s.label, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                Text(s.figure, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            } else Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                Text(s.figure, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
    }
}

/** A: the sheet for one day's session, opened from Today or the day sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowToRunSheet(s: Session, date: LocalDate, plan: Plan, today: LocalDate, onDismiss: () -> Unit, onGuide: (() -> Unit)?) {
    val e = Guide.explain(s, plan) ?: return
    val mine = if (date == today) "Today's session" else "Your session: ${Fmt.date(date, today)}"
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.semantics { testTagsAsResourceId = true }.testTag("HowToRunSheet").fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Explanation(e, mine, plan, today, onGuide?.let { g -> { onDismiss(); g() } })
        }
    }
}

/**
 * B: the Session guide from You. With [open] null it lists every kind of session in four groups, each with its gloss,
 * when it next comes up and (for runs) a thumbnail of its shape; a row opens the explanation full screen.
 */
@Composable
fun SessionGuideScreen(plan: Plan, today: LocalDate, open: Guide.Kind?, onOpen: (Guide.Kind?) -> Unit, onBack: () -> Unit) {
    BackHandler { if (open != null) onOpen(null) else onBack() }
    if (open != null) {
        Column(Modifier.testTag("GuideEntryScreen").fillMaxSize().verticalScroll(rememberScrollState())) {
            BackBar("Session guide", { onOpen(null) })
            val e = Guide.explain(open, plan, today)
            val next = Guide.next(open, plan, today)
            val mine = when {
                next != null && open != Guide.Kind.STRIDES -> if (next.date == today) "Today's session" else "Your next one: ${Fmt.date(next.date, today)}"
                next != null -> "With your easy runs, next ${Fmt.date(next.date, today)}"
                else -> "A typical one"
            }
            Explanation(e, mine, plan, today, null, Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 32.dp))
        }
        return
    }
    Column(Modifier.testTag("SessionGuideScreen").fillMaxSize().verticalScroll(rememberScrollState())) {
        // opened from Today, Plan or You: the arrow goes back, the title below says where you are
        BackBar("", onBack)
        ScreenTitle("Session guide", sub = "What each session in your plan means, how to run it and how it should feel. Tap one for your version of it.")
        Guide.Group.entries.forEach { g ->
            SectionTitle(g.title, Modifier.padding(start = 22.dp, top = 8.dp))
            Guide.kinds.filter { it.group == g && (g == Guide.Group.PLAN || Guide.inPlan(it, plan) || it in ALWAYS) }.forEach { k ->
                GuideRow(k, plan, today) { onOpen(k) }
            }
            LaneEnd()
        }
        Spacer(Modifier.height(32.dp))
    }
}

/** Kinds worth reading about even when this plan has none yet. */
private val ALWAYS = setOf(Guide.Kind.EASY, Guide.Kind.LONG, Guide.Kind.STRIDES, Guide.Kind.HILLS, Guide.Kind.FARTLEK, Guide.Kind.TEMPO, Guide.Kind.INTERVALS)

@Composable
private fun GuideRow(k: Guide.Kind, plan: Plan, today: LocalDate, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val entry = Guide.entry(k)
    val e = if (k.group == Guide.Group.EASY || k.group == Guide.Group.HARD) Guide.explain(k, plan, today) else null
    val when_ = whenText(k, plan, today)
    LaneRow("", Modifier.clickable(onClick = onClick).semantics { role = Role.Button }, tag = "GuideRow-${k.name}") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Text(listOfNotNull(entry.gloss, when_).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            // the thumbnail gives way at large text, so the words never break mid-word
            if (LocalDensity.current.fontScale < 1.5f) e?.shape?.let { SessionShape(it, Modifier.padding(start = 12.dp), thumb = true) }
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 8.dp).size(20.dp), tint = c.onSurfaceVariant)
        }
    }
}

/** "today", "next Tue 22 Dec", "weeks 1–4", "now", "not in your plan". */
private fun whenText(k: Guide.Kind, plan: Plan, today: LocalDate): String? {
    if (k.group == Guide.Group.PLAN) {
        if (k == Guide.Kind.PACE_BANDS) return null
        val w = Guide.weeksOf(k, plan) ?: return null
        val now = plan.weekOf(today)?.index
        return if (now != null && now in w) "now" else if (w.first == w.last) "week ${w.first}" else "weeks ${w.first}–${w.last}"
    }
    val d = Guide.next(k, plan, today) ?: return if (Guide.inPlan(k, plan)) "earlier in your plan" else "not in your plan"
    return if (d.date == today) "today" else "next ${Fmt.date(d.date, today)}".replace(' ', ' ').replaceFirst(' ', ' ')
}

/** The row in You that opens the guide. */
@Composable
fun SessionGuideRow(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    LaneRow("", Modifier.clickable(onClick = onClick).semantics { role = Role.Button }.exposed(), tag = "SessionGuideRow") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("What each session means", style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                Text("Hills, fartlek, tempo, strides and the rest: how to run them and how they should feel", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.padding(start = 8.dp).size(20.dp), tint = c.onSurfaceVariant)
        }
    }
}

