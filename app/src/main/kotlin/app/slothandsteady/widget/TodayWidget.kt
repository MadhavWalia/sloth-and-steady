package app.slothandsteady.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.slothandsteady.MainActivity
import app.slothandsteady.R
import app.slothandsteady.SlothApp
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.BreakKind
import app.slothandsteady.engine.BreakReason
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.Session
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Standing
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.Trend
import app.slothandsteady.engine.kmText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The home-screen widget, design A "one field, one hero" (D60, design/ui-refresh/widgets-a.html):
 * one infield surface, no gutter or rules; today's session as the hero (an icon for its type, the distance in the
 * bib italic) with a round clay Done; the goals as name, coloured phrase and track band. Eight sizes, matched to the
 * launcher's cells (one-row sizes are pills, like the system weather widget).
 */

// Colour roles from lld/06-design-system.md as day/night pairs, so the widget follows the system theme.
// Glance can't read the Compose theme, so these mirror ui/theme/Theme.kt: change both together.
/**
 * The widget's colours, day and night. [theme] is the app's Appearance setting (D62): "system" lets the launcher pick
 * by the phone's dark theme; "light" or "dark" fixes one set. Drawn surfaces are tinted with these too, so a fixed
 * theme holds even where a drawable would follow the system.
 */
private object W {
    @Volatile var theme: String = "system"
    private fun cp(day: Long, night: Long) = when (theme) {
        "light" -> androidx.glance.unit.ColorProvider(Color(day))
        "dark" -> androidx.glance.unit.ColorProvider(Color(night))
        else -> ColorProvider(Color(day), Color(night))
    }
    val paper get() = cp(0xFFFAFAF8, 0xFF1B1C1E)
    val ink get() = cp(0xFF1E1F22, 0xFFF2EFEA)
    val sub get() = cp(0xFF55695A, 0xFFA3BBA8)            // secondary text, tinted from the infield
    val clay get() = cp(0xFFC2492F, 0xFFE0684A)
    val onClay get() = cp(0xFFFFFFFF, 0xFF1B1C1E)
    val good get() = cp(0xFF2F6B3F, 0xFF8FD19E)
    val track get() = cp(0xFFDD9077, 0xFF7E3E30)
    val trackLine get() = cp(0xFFFFFFFF, 0xFFC98B78)
    val amber get() = cp(0xFF8A5A12, 0xFFE3A740)
    val infield get() = cp(0xFFE6F0E3, 0xFF22382A)
    val infieldLine get() = cp(0xFFC9DCC6, 0xFF2F4D38)
}

private fun bg(res: Int, tint: androidx.glance.unit.ColorProvider) =
    GlanceModifier.background(ImageProvider(res), androidx.glance.layout.ContentScale.FillBounds, ColorFilter.tint(tint))

private val DM = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** The launcher sizes the layout follows (D60). Sizes in between take the nearest smaller layout. */
enum class WidgetShape { S21, S31, S41, S22, S32, S42, S43, S44 }

fun shapeOf(size: DpSize): WidgetShape {
    val w = size.width.value; val h = size.height.value
    // Launchers differ in how big a cell is (a 4×2 is 313 × 178 dp on one, 420 × 237 on the owner's Galaxy S26 Ultra),
    // so the width is read against the row's height: the same cells get the same layout on any phone (D61).
    return when {
        h < 130 -> {
            val n = w / (h / 67f).coerceIn(1f, 1.35f)
            when { n < 190 -> WidgetShape.S21; n < 275 -> WidgetShape.S31; else -> WidgetShape.S41 }
        }
        w < 220 -> WidgetShape.S22
        h < 280 -> {
            val n = w / (h / 178f).coerceIn(1f, 1.35f)
            when { n < 185 -> WidgetShape.S22; n < 255 -> WidgetShape.S32; else -> WidgetShape.S42 }
        }
        h < 430 -> WidgetShape.S43
        else -> WidgetShape.S44
    }
}

class TodayWidget : GlanceAppWidget() {
    companion object {
        // the reference cells each layout is drawn for (D60); a bigger cell scales the layout up, to 1.3× (D61)
        val S21 = DpSize(146.dp, 67.dp)
        val S31 = DpSize(230.dp, 67.dp)
        val S41 = DpSize(313.dp, 67.dp)
        val S22 = DpSize(146.dp, 178.dp)
        val S32 = DpSize(230.dp, 178.dp)
        val S42 = DpSize(313.dp, 178.dp)
        val S43 = DpSize(313.dp, 268.dp)
        val S44 = DpSize(313.dp, 360.dp)
        val dateKey = ActionParameters.Key<String>("date")

        suspend fun refresh(context: Context) = TodayWidget().updateAll(context)
    }

    // Exact: the hero and the rails are bitmaps drawn to the widget's real size, and the layout follows it.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Read the state inside the composition: Glance keeps a widget's session alive between updates, so a plan
            // computed before provideContent would be stale after a change in the app (Android widget quality WT-3).
            val state by SlothApp.model.state.collectAsState()
            val today = SlothApp.today()
            val plan = androidx.compose.runtime.remember(state, today) { SlothApp.model.plan(today) }
            W.theme = state.settings.theme
            WidgetContent(plan, today)
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class ToggleDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val date = LocalDate.parse(parameters[TodayWidget.dateKey] ?: return)
        SlothApp.model.update { Actions.toggleDone(it, date) }
    }
}

/** Undoes a skip made in the app or from the evening reminder (the widget itself has no Skip, D60). */
class SkipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val date = LocalDate.parse(parameters[TodayWidget.dateKey] ?: return)
        SlothApp.model.update { s -> Actions.setStatus(s, date, if (s.log[date]?.status == Status.SKIPPED) null else Status.SKIPPED) }
    }
}

/** What the widget says about today, worked out once for every size. */
internal data class TodayView(
    val icon: Int, val hero: String, val heroIsWord: Boolean, val name: String, val detail: String,
    val date: LocalDate?, val canDo: Boolean, val done: Boolean, val skipped: Boolean,
)

internal fun todayView(plan: Plan, day: Day?, today: LocalDate): TodayView {
    if (day == null) return TodayView(R.drawable.ic_session_rest, "Rest", true, "Nothing planned today", "", null, false, false, false)
    val s = day.session
    val brk = day.brk
    val icon = when (s.type) {
        SessionType.EASY, SessionType.LONG -> R.drawable.ic_session_run
        SessionType.WALK, SessionType.RUN_WALK -> R.drawable.ic_session_walk
        SessionType.QUALITY -> R.drawable.ic_session_quality
        SessionType.TIME_TRIAL -> R.drawable.ic_session_trial
        SessionType.RACE -> R.drawable.ic_session_race
        SessionType.STRENGTH -> R.drawable.ic_session_strength
        SessionType.REST -> R.drawable.ic_session_rest
        SessionType.BREAK -> if (brk != null && (brk.kind == BreakKind.AFTER || brk.reason == BreakReason.ILLNESS || brk.reason == BreakReason.INJURY))
            R.drawable.ic_session_hurt else R.drawable.ic_session_break
    }
    val done = day.done
    val skipped = day.skipped
    // the hero is the figure (distance, or minutes for a timed run); sessions without one use their name
    val (hero, word) = when {
        s.isRun && s.km > 0 -> "${kmText(day.entry?.km?.takeIf { done && it > 0 } ?: s.km)} km" to false
        s.isRun && s.minutes > 0 -> "${s.minutes} min" to false
        s.type == SessionType.REST -> "Rest" to true
        // "Strength A" stays whole; a longer title ("Bodyweight strength, optional") gives the hero one word and moves below
        s.type == SessionType.STRENGTH -> (if (s.title.length <= 12) s.title else "Strength") to true
        else -> s.title to true
    }
    val name = when {
        skipped -> "Skipped"                      // the status first, so a narrow line never cuts it off
        s.type == SessionType.REST -> plan.day(today.plusDays(1))?.let { "Tomorrow: ${it.session.title}" } ?: s.title
        s.type == SessionType.BREAK -> brk?.name ?: s.detail
        s.type == SessionType.STRENGTH -> if (hero != s.title) s.title else s.detail.substringBefore(". ").removeSuffix(".")
        !word -> runName(s)
        else -> s.title
    }
    val detail = when {
        done -> if (s.isRun) "Logged" else "Done"  // the hero already shows the logged distance
        skipped -> if (word) s.title else runName(s)
        s.type == SessionType.BREAK -> brk?.let { "The plan picks up ${DM.format(it.end.plusDays(1))}" } ?: ""
        s.type == SessionType.STRENGTH -> s.detail.substringAfter(". ", "").trim()
        brk != null && s.optional -> "On break · ${brk.name}"
        s.isRun -> plan.paceShort(s)
        else -> ""
    }
    return TodayView(icon, hero, word, name, detail, day.date, s.actionable && !done && !skipped, done, skipped)
}

/** A run's name without its distance or time, which the hero already shows: "Easy 4 km + 4 strides" → "Easy run + 4 strides". */
internal fun runName(s: Session): String {
    if (s.type !in setOf(SessionType.EASY, SessionType.LONG, SessionType.WALK, SessionType.RUN_WALK)) return s.title
    val t = s.title.replace(Regex("\\s[\\d.]+\\u00A0?(km|min)\\b"), "").trim()
    return if (t.startsWith("Easy") && !t.startsWith("Easy run")) "Easy run" + t.removePrefix("Easy") else t
}

@Composable
private fun WidgetContent(plan: Plan, today: LocalDate) {
    val size = LocalSize.current
    val shape = shapeOf(size)
    val pill = shape in setOf(WidgetShape.S21, WidgetShape.S31, WidgetShape.S41)
    // One surface. Two-row and taller sizes take the launcher's widget radius, like the system widgets; one-row sizes
    // are pills. The drawables give the same shapes before Android 12, which ignores cornerRadius.
    val surface = GlanceModifier.fillMaxSize()
        .then(bg(if (pill) R.drawable.widget_surface_pill else R.drawable.widget_surface, W.infield))
        .let { if (pill) it.cornerRadius(size.height / 2) else it.cornerRadius(android.R.dimen.system_app_widget_background_radius) }
        .clickable(actionStartActivity<MainActivity>())
    val day = plan.day(today)
    when {
        plan.weeks.isEmpty() -> Message(surface, "Set up your first goal")
        day == null && today.isAfter(plan.weeks.last().monday) -> Message(surface, "Goal day passed. Set the next one.")
        else -> {
            val v = todayView(plan, day, today)
            when (shape) {
                WidgetShape.S21, WidgetShape.S31, WidgetShape.S41 -> OneRow(surface, plan, v, shape, size)
                WidgetShape.S22, WidgetShape.S32 -> Square(surface, v, shape, size)
                WidgetShape.S42 -> Wide(surface, plan, v, size)
                WidgetShape.S43, WidgetShape.S44 -> Tall(surface, plan, v, today, shape, size)
            }
        }
    }
}

@Composable
private fun Message(surface: GlanceModifier, text: String) {
    Box(surface.padding(16.dp), contentAlignment = Alignment.Center) {
        Text(text, style = TextStyle(color = W.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
    }
}

/* ---------- the parts ---------- */

private fun refOf(shape: WidgetShape) = when (shape) {
    WidgetShape.S21 -> TodayWidget.S21; WidgetShape.S31 -> TodayWidget.S31; WidgetShape.S41 -> TodayWidget.S41
    WidgetShape.S22 -> TodayWidget.S22; WidgetShape.S32 -> TodayWidget.S32; WidgetShape.S42 -> TodayWidget.S42
    WidgetShape.S43 -> TodayWidget.S43; WidgetShape.S44 -> TodayWidget.S44
}

/**
 * How much bigger than its reference cell the widget really is. Launchers on less dense screens give a widget far
 * more room (the owner's Galaxy S26 Ultra: a 2×1 is 196 × 105 dp, not 146 × 67), and the system widgets grow into it;
 * so does ours, the whole layout by the same factor, to 1.3×, so it keeps the approved proportions (D61).
 */
private class Z(val k: Float) {
    fun d(v: Int): Dp = (v * k).dp
    fun d(v: Float): Dp = (v * k).dp
    fun t(v: Int): Float = v * k
}

private fun zOf(size: DpSize, shape: WidgetShape): Z {
    val ref = refOf(shape)
    return Z(minOf(size.width / ref.width, size.height / ref.height).coerceIn(1f, 1.3f))
}

/** The session icon in our green on a tinted disc: the shape tells the type, the colour keeps its meaning (D60). */
@Composable
private fun Disc(icon: Int, d: Dp) {
    Box(GlanceModifier.size(d).then(bg(R.drawable.widget_disc, W.infieldLine)), contentAlignment = Alignment.Center) {
        Image(ImageProvider(icon), null, GlanceModifier.size(d * 0.6f), colorFilter = ColorFilter.tint(W.good))
    }
}

/** The big figure ("12 km") in the bib italic, or a word ("Rest") in the condensed face: a bitmap, since Glance can't load fonts. */
@Composable
private fun Hero(v: TodayView, px: Float, maxWidth: Dp) {
    val ctx = LocalContext.current
    val (bmp, w, h) = heroBitmap(ctx, v.hero, v.heroIsWord, px, maxWidth.value)
    Image(ImageProvider(bmp), v.hero, GlanceModifier.width(w.dp).height(h.dp), colorFilter = ColorFilter.tint(W.ink))
}

/** A line of text in Barlow, drawn once (see [textBitmap]); [width] is what it takes, so the next piece can follow it. */
private class Line(val text: String, val bmp: Bitmap, val width: Dp, val height: Dp)

private fun line(ctx: Context, text: String, sp: Float, bold: Boolean, maxWidth: Dp): Line {
    val (bmp, w, h) = textBitmap(ctx, text, sp, bold, maxWidth.value)
    return Line(text, bmp, w.dp, h.dp)
}

/** Shows a [Line] at its own size. [top] goes on a wrapper: padding on the image itself would shrink the text to fit. */
@Composable
private fun Show(l: Line, color: androidx.glance.unit.ColorProvider, top: Dp = 0.dp) {
    val img = @Composable { Image(ImageProvider(l.bmp), l.text, GlanceModifier.width(l.width).height(l.height), colorFilter = ColorFilter.tint(color)) }
    if (top > 0.dp) Box(GlanceModifier.padding(top = top)) { img() } else img()
}

/** The session's name (semibold) and, when there's room on the same line or below, its detail (regular, muted). */
@Composable
private fun Name(v: TodayView, sp: Float, maxWidth: Dp, top: Dp) {
    val ctx = LocalContext.current
    Show(line(ctx, v.name, sp, true, maxWidth), if (v.done) W.good else W.ink, top)
}

@Composable
private fun Detail(v: TodayView, sp: Float, maxWidth: Dp) {
    if (v.detail.isEmpty()) return
    Show(line(LocalContext.current, v.detail, sp, false, maxWidth), W.sub, 1.dp)
}

/** "Easy run · 6:24–7:02 /km" on one line: the name keeps what it needs, the detail takes the rest. */
@Composable
private fun NameAndDetail(v: TodayView, sp: Float, maxWidth: Dp, top: Dp) {
    val ctx = LocalContext.current
    val name = line(ctx, v.name, sp, true, maxWidth)
    Row(GlanceModifier.padding(top = top), verticalAlignment = Alignment.CenterVertically) {
        Show(name, if (v.done) W.good else W.ink)
        val left = maxWidth - name.width
        if (v.detail.isNotEmpty() && left > 48.dp) Show(line(ctx, " · ${v.detail}", sp, false, left), W.sub)
    }
}

/**
 * The action: a round clay Done while there's something to do; after Done a green ring with Undo; after a skip
 * (made in the app) an outlined Undo. Nothing on rest and break days. 48 dp or more, as everywhere (D52).
 */
@Composable
private fun Action(v: TodayView, d: Dp, label: Boolean, z: Z) {
    val date = v.date ?: return
    val ctx = LocalContext.current
    val params = actionParametersOf(TodayWidget.dateKey to date.toString())
    when {
        v.canDo || v.done -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // the filled Done takes a tinted background; the ring is a tinted bitmap under the check, since tinting a
            // stroked shape drawable fills it
            Box(GlanceModifier.size(d).then(if (v.done) GlanceModifier else bg(R.drawable.widget_done, W.clay))
                .clickable(actionRunCallback<ToggleDoneAction>(params)), contentAlignment = Alignment.Center) {
                if (v.done) Image(ImageProvider(outline(ctx, d.value, d.value, 2f)), null, GlanceModifier.size(d), colorFilter = ColorFilter.tint(W.good))
                Image(ImageProvider(R.drawable.ic_check), if (v.done) "Undo" else "Done", GlanceModifier.size(d * 0.5f),
                    colorFilter = ColorFilter.tint(if (v.done) W.good else W.onClay))
            }
            if (label) Show(line(ctx, if (v.done) "Undo" else "Done", z.t(12), true, d * 2), W.ink, 3.dp)
        }
        v.skipped -> Box(GlanceModifier.width(z.d(72)).height(d).clickable(actionRunCallback<SkipAction>(params)), contentAlignment = Alignment.Center) {
            Image(ImageProvider(outline(ctx, z.d(72).value, d.value, 1.5f)), null, GlanceModifier.fillMaxSize(), colorFilter = ColorFilter.tint(W.ink))
            Show(line(ctx, "Undo", z.t(14), true, z.d(64)), W.ink)
        }
    }
}

private fun actionWidth(v: TodayView, d: Dp, z: Z): Dp = when { v.canDo || v.done -> d; v.skipped -> z.d(72); else -> 0.dp }

/** A goal: name and its one coloured phrase, then its track band. */
@Composable
private fun GoalLine(st: Standing, number: Int?, width: Dp, z: Z) {
    val ctx = LocalContext.current
    val phrase = line(ctx, st.phrase + if (st.atRisk != null) " · at risk" else "", z.t(14), true, width * 0.6f)
    val icon = if (st.atRisk != null) z.d(18) else 0.dp
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Show(line(ctx, st.name, z.t(14), false, width - phrase.width - icon - z.d(8)), W.ink)
            Spacer(GlanceModifier.defaultWeight())
            if (st.atRisk != null) {
                Image(ImageProvider(R.drawable.ic_warning), null, GlanceModifier.size(z.d(14)), colorFilter = ColorFilter.tint(phraseColor(st)))
                Spacer(GlanceModifier.width(4.dp))
            }
            Show(phrase, phraseColor(st))
        }
        Spacer(GlanceModifier.height(z.d(6)))
        Rail(st, number, width, z.k)
    }
}

private fun phraseColor(st: Standing) = when {
    st.atRisk != null -> W.amber
    !st.started -> W.ink
    st.reached || st.trend != Trend.BEHIND -> W.good
    else -> W.ink
}

/* ---------- the layouts (as approved in design/ui-refresh/widgets-a.html, scaled by Z) ---------- */

/** 2×1, 3×1, 4×1: a pill. Icon and run; Done from 3×1; the main goal's phrase at 4×1. */
@Composable
private fun OneRow(surface: GlanceModifier, plan: Plan, v: TodayView, shape: WidgetShape, size: DpSize) {
    val z = zOf(size, shape)
    val ctx = LocalContext.current
    val withAction = shape != WidgetShape.S21
    val goal = plan.standings.firstOrNull()?.takeIf { shape == WidgetShape.S41 }
    val disc = z.d(40); val act = z.d(48); val gap = z.d(10)
    val start = z.d(12); val end = if (withAction) z.d(10) else z.d(16)
    val goalWidth = z.d(104)
    val textMax = size.width - start - disc - gap - end - (if (withAction) actionWidth(v, act, z) + gap else 0.dp) -
        (if (goal != null) goalWidth + gap else 0.dp)
    Row(surface.padding(start = start, end = end), verticalAlignment = Alignment.CenterVertically) {
        Disc(v.icon, disc)
        Spacer(GlanceModifier.width(gap))
        Column(GlanceModifier.defaultWeight()) {
            Hero(v, (if (shape == WidgetShape.S21) 26f else 28f) * z.k, textMax)
            Name(v, z.t(13), textMax, top = z.d(3))
        }
        goal?.let { st ->
            Spacer(GlanceModifier.width(gap))
            Column(GlanceModifier.width(goalWidth), horizontalAlignment = Alignment.End) {
                Show(line(ctx, st.name, z.t(13), false, goalWidth), W.sub)
                Show(line(ctx, st.phrase, z.t(13), true, goalWidth), phraseColor(st))
            }
        }
        if (withAction) { Spacer(GlanceModifier.width(gap)); Action(v, act, label = false, z = z) }
    }
}

/** 2×2 and 3×2: icon and Done at the top, the figure and name at the bottom, like the weather widget's square. */
@Composable
private fun Square(surface: GlanceModifier, v: TodayView, shape: WidgetShape, size: DpSize) {
    val z = zOf(size, shape)
    val wide = shape == WidgetShape.S32
    val textMax = size.width - z.d(32)
    Column(surface.padding(start = z.d(16), end = z.d(16), top = z.d(14), bottom = z.d(16))) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, z.d(44))
            Spacer(GlanceModifier.defaultWeight())
            Action(v, z.d(if (wide) 52 else 48), label = wide, z = z)
        }
        Spacer(GlanceModifier.defaultWeight())
        Hero(v, (if (wide) 40f else 36f) * z.k, textMax)
        Name(v, z.t(15), textMax, top = z.d(5))
        if (wide) Detail(v, z.t(14), textMax)
    }
}

/** 4×2: the run and Done on top (name and pace on one line), the main goal on its band at the bottom. */
@Composable
private fun Wide(surface: GlanceModifier, plan: Plan, v: TodayView, size: DpSize) {
    val z = zOf(size, WidgetShape.S42)
    val disc = z.d(44); val act = z.d(52)
    val textMax = size.width - z.d(32) - disc - z.d(12) - actionWidth(v, act, z) - z.d(8)
    Column(surface.padding(z.d(16))) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, disc)
            Spacer(GlanceModifier.width(z.d(12)))
            Column(GlanceModifier.defaultWeight()) {
                Hero(v, 40f * z.k, textMax)
                NameAndDetail(v, z.t(14), textMax, top = z.d(6))
            }
            Action(v, act, label = false, z = z)
        }
        Spacer(GlanceModifier.defaultWeight())
        plan.standings.firstOrNull()?.let { GoalLine(it, null, size.width - z.d(32), z) }
    }
}

/** 4×3 and 4×4: the run and a labelled Done, then two or three goals on their bands, then tomorrow. */
@Composable
private fun Tall(surface: GlanceModifier, plan: Plan, v: TodayView, today: LocalDate, shape: WidgetShape, size: DpSize) {
    val z = zOf(size, shape)
    val ctx = LocalContext.current
    val big = shape == WidgetShape.S44
    // whole goals only: the run takes ~140 dp, a goal ~62 dp (before scaling); at least one, at most three
    val goals = plan.standings.take(((size.height.value / z.k - 140) / 62).toInt().coerceIn(1, 3))
    val disc = z.d(44); val act = z.d(56)
    val textMax = size.width - z.d(32) - disc - z.d(12) - actionWidth(v, act, z) - z.d(8)
    Column(surface.padding(z.d(16))) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, disc)
            Spacer(GlanceModifier.width(z.d(12)))
            Column(GlanceModifier.defaultWeight()) {
                Hero(v, (if (big) 52f else 48f) * z.k, textMax)
                Name(v, z.t(15), textMax, top = z.d(5))
                Detail(v, z.t(14), textMax)
            }
            Action(v, act, label = true, z = z)
        }
        // the goals share the room that's left, evenly, so no strip is empty at the bottom (D55)
        Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
            goals.forEachIndexed { i, st ->
                Spacer(GlanceModifier.defaultWeight())
                GoalLine(st, if (plan.standings.size > 1) i + 1 else null, size.width - z.d(32), z)
            }
            Spacer(GlanceModifier.defaultWeight())
        }
        // tomorrow, unless the name above already says it (a rest day)
        plan.day(today.plusDays(1))?.takeIf { v.date != null && !v.name.startsWith("Tomorrow") }?.let {
            Show(line(ctx, "Tomorrow · ${it.session.title}", z.t(14), false, size.width - z.d(32)), W.sub)
        }
    }
}

/* ---------- bitmaps (Glance has no canvas and can't load the bundled fonts) ---------- */

private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

private fun font(ctx: Context, res: Int, fallback: Int): Typeface =
    runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, res) }.getOrNull() ?: Typeface.create("sans-serif-condensed", fallback)

/** The hero text as a white bitmap (tinted in place), shrunk to fit [maxWidthDp]. Returns the bitmap and its size in dp. */
private fun heroBitmap(ctx: Context, text: String, word: Boolean, px: Float, maxWidthDp: Float): Triple<Bitmap, Float, Float> {
    val d = ctx.resources.displayMetrics.density
    val p = paint().apply {
        typeface = if (word) font(ctx, R.font.barlow_semi_condensed_extrabold, Typeface.BOLD) else font(ctx, R.font.barlow_semi_condensed_extrabold_italic, Typeface.BOLD_ITALIC)
        textSize = (if (word) px * 0.82f else px) * d
    }
    val pad = 2 * d
    val fit = (maxWidthDp.coerceAtLeast(40f) * d - 2 * pad)
    // shrink to fit, but not below 72%: past that the text is cut with an ellipsis instead of becoming unreadable
    val full = p.textSize
    if (p.measureText(text) > fit) p.textSize = maxOf(full * 0.72f, p.textSize * fit / p.measureText(text))
    var shown = text
    while (p.measureText(shown) > fit && shown.length > 2) shown = shown.removeSuffix("…").dropLast(1).trimEnd() + "…"
    // a fixed box from the font's cap height and descent, so "12 km" and "Strength" sit on the same baseline
    val bounds = Rect().also { p.getTextBounds("Hk", 0, 2, it) }
    val ascent = -bounds.top.toFloat()
    val descent = p.fontMetrics.descent * 0.6f
    val w = (p.measureText(shown) + 2 * pad + (if (word) 0f else 0.12f * p.textSize)).toInt().coerceAtLeast(1)
    val h = (ascent + descent + pad).toInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawText(shown, pad, ascent + pad / 2, p)
    return Triple(bmp, w / d, h / d)
}

/** Body text in Barlow (semibold or regular) as a white bitmap, tinted in place; cut with an ellipsis past [maxWidthDp]. */
private fun textBitmap(ctx: Context, text: String, sp: Float, bold: Boolean, maxWidthDp: Float): Triple<Bitmap, Float, Float> {
    val d = ctx.resources.displayMetrics.density
    // follow the phone's font size, as Text would, but only so far: the widget's box doesn't grow with it
    val scale = ctx.resources.configuration.fontScale.coerceIn(1f, 1.3f)
    val p = paint().apply {
        typeface = if (bold) font(ctx, R.font.barlow_semibold, Typeface.BOLD) else font(ctx, R.font.barlow_regular, Typeface.NORMAL)
        textSize = sp * scale * d
    }
    val fit = maxWidthDp.coerceAtLeast(24f) * d
    var shown = text
    while (p.measureText(shown) > fit && shown.length > 2) shown = shown.removeSuffix("…").dropLast(1).trimEnd() + "…"
    val fm = p.fontMetrics
    val w = kotlin.math.ceil(p.measureText(shown)).toInt().coerceAtLeast(1)
    val h = kotlin.math.ceil(fm.descent - fm.ascent).toInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(bmp).drawText(shown, 0f, -fm.ascent, p)
    return Triple(bmp, w / d, h / d)
}

/** A white stroked pill (a circle when square) of [wDp] × [hDp], to tint in place: the Done ring and the Undo outline. */
private fun outline(ctx: Context, wDp: Float, hDp: Float, strokeDp: Float): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val w = (wDp * d).toInt().coerceAtLeast(1); val h = (hDp * d).toInt().coerceAtLeast(1)
    val sw = strokeDp * d
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
        val p = paint().apply { style = Paint.Style.STROKE; strokeWidth = sw }
        val c = Canvas(b)
        if (w == h) c.drawCircle(w / 2f, h / 2f, (w - sw) / 2f, p) else c.drawRoundRect(sw / 2, sw / 2, w - sw / 2, h - sw / 2, h / 2f, h / 2f, p)
    }
}

/**
 * The stagger rail on its track band (D51), as tinted bitmap layers (tinting keeps day and night colours with the
 * launcher): the band, its white lane lines, the ink tick and marker, and the numeral when there are several goals.
 */
@Composable
private fun Rail(st: Standing, number: Int?, width: Dp, k: Float = 1f) {
    val ctx = LocalContext.current
    val d = ctx.resources.displayMetrics.density * k   // the rail's own unit: one dp, scaled with the layout
    val wPx = (width.value.coerceAtLeast(80f) * ctx.resources.displayMetrics.density).toInt()
    val hPx = (22 * d).toInt()
    val full = GlanceModifier.fillMaxWidth().height((22 * k).dp)
    Box(full) {
        Image(ImageProvider(band(wPx, hPx, d)), "${st.name}: ${st.phrase}", full, colorFilter = ColorFilter.tint(W.track))
        Image(ImageProvider(bandLines(wPx, hPx, d)), null, full, colorFilter = ColorFilter.tint(W.trackLine))
        Image(ImageProvider(railMarker(wPx, hPx, d, st.rail.toFloat())), null, full, colorFilter = ColorFilter.tint(W.ink))
        if (number != null) Image(ImageProvider(railNumeral(ctx, wPx, hPx, d, st.rail.toFloat(), number)), null, full, colorFilter = ColorFilter.tint(W.paper))
    }
}

private fun band(w: Int, h: Int, d: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    Canvas(b).drawRoundRect(0f, h / 2f - 6 * d, w.toFloat(), h / 2f + 6 * d, 6 * d, 6 * d, paint())
}

private fun bandLines(w: Int, h: Int, d: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b); val p = paint()
    c.drawRect(6 * d, h / 2f - 3.75f * d, w - 6 * d, h / 2f - 2.25f * d, p)
    c.drawRect(6 * d, h / 2f + 2.25f * d, w - 6 * d, h / 2f + 3.75f * d, p)
}

private fun markerX(w: Int, d: Float, rail: Float): Float {
    val r = 9 * d
    return (w / 2f + rail.coerceIn(-1f, 1f) * (w / 2f - r)).coerceIn(r, w - r)
}

private fun railMarker(w: Int, h: Int, d: Float, rail: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b); val p = paint()
    val cx = w / 2f
    c.drawRect(cx - 1f * d, h / 2f - 10 * d, cx + 1f * d, h / 2f + 10 * d, p)
    c.drawCircle(markerX(w, d, rail), h / 2f, 9 * d, p)
}

private fun railNumeral(ctx: Context, w: Int, h: Int, d: Float, rail: Float, number: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val t = paint().apply { textSize = 12 * d; textAlign = Paint.Align.CENTER; typeface = font(ctx, R.font.barlow_semi_condensed_extrabold_italic, Typeface.BOLD_ITALIC) }
    Canvas(b).drawText("$number", markerX(w, d, rail), h / 2f + 4 * d, t)
}
