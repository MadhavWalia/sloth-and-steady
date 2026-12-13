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
private object W {
    val paper = ColorProvider(Color(0xFFFAFAF8), Color(0xFF1B1C1E))
    val ink = ColorProvider(Color(0xFF1E1F22), Color(0xFFF2EFEA))
    val sub = ColorProvider(Color(0xFF55695A), Color(0xFFA3BBA8))           // secondary text, tinted from the infield
    val clay = ColorProvider(Color(0xFFC2492F), Color(0xFFE0684A))
    val onClay = ColorProvider(Color(0xFFFFFFFF), Color(0xFF1B1C1E))
    val good = ColorProvider(Color(0xFF2F6B3F), Color(0xFF8FD19E))
    val track = ColorProvider(Color(0xFFDD9077), Color(0xFF7E3E30))
    val trackLine = ColorProvider(Color(0xFFFFFFFF), Color(0xFFC98B78))
    val amber = ColorProvider(Color(0xFF8A5A12), Color(0xFFE3A740))
}

private val DM = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** The launcher sizes the layout follows (D60). Sizes in between take the nearest smaller layout. */
enum class WidgetShape { S21, S31, S41, S22, S32, S42, S43, S44 }

fun shapeOf(size: DpSize): WidgetShape {
    val w = size.width.value; val h = size.height.value
    return when {
        h < 110 -> when { w < 200 -> WidgetShape.S21; w < 290 -> WidgetShape.S31; else -> WidgetShape.S41 }
        // a 4×2 cell is 178 dp on the owner's launcher but ~218 dp on the Pixel launcher: from 200 dp the taller layout
        // takes over, with as many goals as fit, so the 4×2 never has an empty band in the middle (D55, D60)
        h < 200 || w < 220 -> when { w < 200 -> WidgetShape.S22; w < 290 -> WidgetShape.S32; else -> WidgetShape.S42 }
        h < 320 -> WidgetShape.S43
        else -> WidgetShape.S44
    }
}

class TodayWidget : GlanceAppWidget() {
    companion object {
        // the owner's launcher cells, measured from the system weather widget (D60)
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
        .background(ImageProvider(if (pill) R.drawable.widget_surface_pill else R.drawable.widget_surface))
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
        Text(text, style = TextStyle(color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
    }
}

/* ---------- the parts ---------- */

/** The session icon in our green on a tinted disc: the shape tells the type, the colour keeps its meaning (D60). */
@Composable
private fun Disc(icon: Int, d: Dp) {
    Box(GlanceModifier.size(d).background(ImageProvider(R.drawable.widget_disc)), contentAlignment = Alignment.Center) {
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

@Composable
private fun Name(v: TodayView, size: Int = 15, top: Dp = 5.dp) =
    Text(v.name, GlanceModifier.padding(top = top), maxLines = 1,
        style = TextStyle(color = if (v.done) W.good else W.ink, fontSize = size.sp, fontWeight = FontWeight.Medium))

@Composable
private fun Detail(v: TodayView) {
    if (v.detail.isNotEmpty()) Text(v.detail, GlanceModifier.padding(top = 1.dp), maxLines = 1, style = TextStyle(color = W.sub, fontSize = 14.sp))
}

/**
 * The action: a round clay Done while there's something to do; after Done a green ring with Undo; after a skip
 * (made in the app) an outlined Undo. Nothing on rest and break days. 48 dp or more, as everywhere (D52).
 */
@Composable
private fun Action(v: TodayView, d: Dp, label: Boolean) {
    val date = v.date ?: return
    val params = actionParametersOf(TodayWidget.dateKey to date.toString())
    when {
        v.canDo -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(GlanceModifier.size(d).background(ImageProvider(R.drawable.widget_done)).clickable(actionRunCallback<ToggleDoneAction>(params)),
                contentAlignment = Alignment.Center) {
                Image(ImageProvider(R.drawable.ic_check), "Done", GlanceModifier.size(d * 0.5f), colorFilter = ColorFilter.tint(W.onClay))
            }
            if (label) Text("Done", GlanceModifier.padding(top = 3.dp), style = TextStyle(color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        }
        v.done -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(GlanceModifier.size(d).background(ImageProvider(R.drawable.widget_done_ring)).clickable(actionRunCallback<ToggleDoneAction>(params)),
                contentAlignment = Alignment.Center) {
                Image(ImageProvider(R.drawable.ic_check), "Undo", GlanceModifier.size(d * 0.5f), colorFilter = ColorFilter.tint(W.good))
            }
            if (label) Text("Undo", GlanceModifier.padding(top = 3.dp), style = TextStyle(color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        }
        v.skipped -> Box(GlanceModifier.width(72.dp).height(48.dp).background(ImageProvider(R.drawable.widget_pill_outline))
            .clickable(actionRunCallback<SkipAction>(params)), contentAlignment = Alignment.Center) {
            Text("Undo", style = TextStyle(color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
    }
}

private fun actionWidth(v: TodayView, d: Dp): Dp = when { v.canDo || v.done -> d; v.skipped -> 72.dp; else -> 0.dp }

/** A goal: name and its one coloured phrase, then its track band. */
@Composable
private fun GoalLine(st: Standing, number: Int?, width: Dp) {
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(st.name, GlanceModifier.defaultWeight(), maxLines = 1, style = TextStyle(color = W.ink, fontSize = 14.sp))
            Phrase(st)
        }
        Spacer(GlanceModifier.height(4.dp))
        Rail(st, number, width)
    }
}

/** The goal's one signal, coloured like the app (D51): green going well, ink behind, amber with a symbol at risk. */
@Composable
private fun Phrase(st: Standing, size: Int = 14) {
    val color = phraseColor(st)
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (st.atRisk != null) { Image(ImageProvider(R.drawable.ic_warning), null, GlanceModifier.size(13.dp), colorFilter = ColorFilter.tint(color)); Spacer(GlanceModifier.width(4.dp)) }
        Text(st.phrase + if (st.atRisk != null) " · at risk" else "", maxLines = 1,
            style = TextStyle(color = color, fontSize = size.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End))
    }
}

private fun phraseColor(st: Standing) = when {
    st.atRisk != null -> W.amber
    !st.started -> W.ink
    st.reached || st.trend != Trend.BEHIND -> W.good
    else -> W.ink
}

/* ---------- the layouts ---------- */

/** 2×1, 3×1, 4×1: a pill. Icon and run; Done from 3×1; the main goal's phrase at 4×1. */
@Composable
private fun OneRow(surface: GlanceModifier, plan: Plan, v: TodayView, shape: WidgetShape, size: DpSize) {
    val withAction = shape != WidgetShape.S21
    val goal = plan.standings.firstOrNull()?.takeIf { shape == WidgetShape.S41 }
    val goalWidth = 104.dp
    Row(surface.padding(start = 12.dp, end = if (withAction) 10.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Disc(v.icon, 40.dp)
        Spacer(GlanceModifier.width(10.dp))
        val heroMax = size.width - 12.dp - 40.dp - 10.dp - (if (withAction) actionWidth(v, 48.dp) + 10.dp else 16.dp) - (if (goal != null) goalWidth + 8.dp else 0.dp)
        Column(GlanceModifier.defaultWeight()) {
            Hero(v, 28f, heroMax)
            Name(v, 13, top = 3.dp)
        }
        goal?.let { st ->
            Column(GlanceModifier.width(goalWidth), horizontalAlignment = Alignment.End) {
                Text(st.name, maxLines = 1, style = TextStyle(color = W.sub, fontSize = 13.sp, textAlign = TextAlign.End))
                Text(st.phrase, maxLines = 1, style = TextStyle(color = phraseColor(st), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End))
            }
            Spacer(GlanceModifier.width(8.dp))
        }
        if (withAction) Action(v, 48.dp, label = false)
    }
}

/** 2×2 and 3×2: icon and Done at the top, the figure and name at the bottom, like the weather widget's square. */
@Composable
private fun Square(surface: GlanceModifier, v: TodayView, shape: WidgetShape, size: DpSize) {
    val wide = shape == WidgetShape.S32
    Column(surface.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, 44.dp)
            Spacer(GlanceModifier.defaultWeight())
            Action(v, if (wide) 52.dp else 48.dp, label = wide)
        }
        Spacer(GlanceModifier.defaultWeight())
        Hero(v, if (wide) 40f else 36f, size.width - 32.dp)
        Name(v)
        if (wide) Detail(v)
    }
}

/** 4×2: the run and Done on top (name and pace on one line), the main goal on its band at the bottom. */
@Composable
private fun Wide(surface: GlanceModifier, plan: Plan, v: TodayView, size: DpSize) {
    Column(surface.padding(16.dp)) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, 44.dp)
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight()) {
                Hero(v, 40f, size.width - 32.dp - 56.dp - actionWidth(v, 52.dp) - 12.dp)
                Row(GlanceModifier.padding(top = 6.dp)) {
                    Text(v.name, maxLines = 1, style = TextStyle(color = if (v.done) W.good else W.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                    if (v.detail.isNotEmpty()) Text(" · ${v.detail}", maxLines = 1, style = TextStyle(color = W.sub, fontSize = 14.sp))
                }
            }
            Action(v, 52.dp, label = false)
        }
        Spacer(GlanceModifier.defaultWeight())
        plan.standings.firstOrNull()?.let { GoalLine(it, null, size.width - 32.dp) }
    }
}

/** 4×3 and 4×4: the run and a labelled Done, then two or three goals on their bands, then tomorrow. */
@Composable
private fun Tall(surface: GlanceModifier, plan: Plan, v: TodayView, today: LocalDate, shape: WidgetShape, size: DpSize) {
    val big = shape == WidgetShape.S44
    // whole goals only: the run takes ~140 dp, a goal ~62 dp; at least one, at most three
    val goals = plan.standings.take(((size.height.value - 140) / 62).toInt().coerceIn(1, 3))
    Column(surface.padding(16.dp)) {
        Row(GlanceModifier.fillMaxWidth()) {
            Disc(v.icon, 44.dp)
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight()) {
                Hero(v, if (big) 52f else 48f, size.width - 32.dp - 56.dp - actionWidth(v, 56.dp) - 12.dp)
                Name(v)
                Detail(v)
            }
            Action(v, 56.dp, label = true)
        }
        // the goals share the room that's left, evenly, so no strip is empty at the bottom (D55)
        Column(GlanceModifier.fillMaxWidth().defaultWeight()) {
            goals.forEachIndexed { i, st ->
                Spacer(GlanceModifier.defaultWeight())
                GoalLine(st, if (plan.standings.size > 1) i + 1 else null, size.width - 32.dp)
            }
            Spacer(GlanceModifier.defaultWeight())
        }
        plan.day(today.plusDays(1))?.takeIf { v.date != null }?.let {
            Text("Tomorrow · ${it.session.title}", maxLines = 1, style = TextStyle(color = W.sub, fontSize = 14.sp))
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

/**
 * The stagger rail on its track band (D51), as tinted bitmap layers (tinting keeps day and night colours with the
 * launcher): the band, its white lane lines, the ink tick and marker, and the numeral when there are several goals.
 */
@Composable
private fun Rail(st: Standing, number: Int?, width: Dp) {
    val ctx = LocalContext.current
    val d = ctx.resources.displayMetrics.density
    val wPx = (width.value.coerceAtLeast(80f) * d).toInt()
    val hPx = (22 * d).toInt()
    val full = GlanceModifier.fillMaxWidth().height(22.dp)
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
