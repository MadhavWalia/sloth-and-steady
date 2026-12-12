package app.slothandsteady.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColor
import app.slothandsteady.MainActivity
import app.slothandsteady.SlothApp
import app.slothandsteady.engine.Actions
import app.slothandsteady.engine.Day
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.SessionType
import app.slothandsteady.engine.Standing
import app.slothandsteady.engine.Status
import app.slothandsteady.engine.kmText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Colour roles from lld/06-design-system.md, as day/night pairs so the widget follows the system theme.
// Glance can't read the Compose theme, so these mirror ui/theme/Theme.kt: change both together.
private object W {
    val bg = ColorProvider(Color(0xFFFAFAF8), Color(0xFF1B1C1E))
    val ink = ColorProvider(Color(0xFF1E1F22), Color(0xFFF2EFEA))
    val muted = ColorProvider(Color(0xFF6B6B66), Color(0xFFA9A49C))
    val line = ColorProvider(Color(0xFFE7D6CF), Color(0xFF333436))
    val clay = ColorProvider(Color(0xFFC2492F), Color(0xFFE0684A))
    val onClay = ColorProvider(Color(0xFFFFFFFF), Color(0xFF1B1C1E))
    val okBg = ColorProvider(Color(0xFFEEF3EE), Color(0xFF24342A))
    val ok = ColorProvider(Color(0xFF2F6B3F), Color(0xFF8FD19E))
    // D51: the track band, its lane lines, "going well" green and at-risk amber
    val track = ColorProvider(Color(0xFFDD9077), Color(0xFF7E3E30))
    val trackLine = ColorProvider(Color(0xFFFFFFFF), Color(0xFFC98B78))
    val good = ColorProvider(Color(0xFF2F6B3F), Color(0xFF8FD19E))
    val amber = ColorProvider(Color(0xFF8A5A12), Color(0xFFE3A740))
    val infieldMuted = ColorProvider(Color(0xFF55695A), Color(0xFFA3BBA8))
}

private val condensed = FontFamily("sans-serif-condensed")
private val DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

class TodayWidget : GlanceAppWidget() {
    companion object {
        val SMALL = DpSize(140.dp, 140.dp)
        val MEDIUM = DpSize(260.dp, 140.dp)
        val LARGE = DpSize(260.dp, 280.dp)
        /** 4×3 on most launchers: today plus whole goal lanes, instead of a stretched medium with empty space (WT-1, WL-4). */
        val TALL = DpSize(260.dp, 210.dp)
        val dateKey = ActionParameters.Key<String>("date")

        suspend fun refresh(context: Context) = TodayWidget().updateAll(context)
    }

    // Exact, not Responsive: the rails are bitmaps drawn to the widget's real width; Responsive reports the declared
    // bucket (260 dp) on a wider cell, which left the track band short and centred. Layouts still switch at these sizes.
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

class SkipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val date = LocalDate.parse(parameters[TodayWidget.dateKey] ?: return)
        SlothApp.model.update { s -> Actions.setStatus(s, date, if (s.log[date]?.status == Status.SKIPPED) null else Status.SKIPPED) }
    }
}

@Composable
private fun WidgetContent(plan: Plan, today: LocalDate) {
    val size = LocalSize.current
    val day = plan.day(today)
    // the outer corner follows the launcher's widget radius (Android guidance, D52); widget_bg matches it before Android 12
    Column(GlanceModifier.fillMaxSize().background(ImageProvider(app.slothandsteady.R.drawable.widget_bg)).cornerRadius(android.R.dimen.system_app_widget_background_radius)
        .clickable(actionStartActivity<MainActivity>())) {
        when {
            plan.weeks.isEmpty() -> Message("Set up your first goal")
            day == null && today.isAfter(plan.weeks.last().monday) -> Message("Goal day passed. Set the next one.")
            size.width >= TodayWidget.MEDIUM.width && size.height >= TodayWidget.TALL.height -> Large(plan, day, today)
            size.width >= TodayWidget.MEDIUM.width -> Medium(plan, day, today)
            else -> Now(plan, day, today, small = true)
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(GlanceModifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
        Text(text, style = TextStyle(color = W.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
    }
}

/**
 * A lane: gutter with NOW or the numeral, then the content. The gutter wash and its 2 dp line come from the
 * background drawable, which stretches to the lane's height (a Glance view can't size a line to a sibling).
 */
@Composable
private fun Lane(gutter: String, big: Boolean = false, now: Boolean = false, fill: Boolean = false, nowBg: Int = app.slothandsteady.R.drawable.widget_now_lane,
                 content: @Composable () -> Unit) {
    // NOW sits on the infield with a green label; goal lanes carry the clay wash behind their numeral (D51)
    // fill: the today panel takes the whole height of a small or medium widget, so the infield isn't cut short
    Row((if (fill) GlanceModifier.fillMaxSize() else GlanceModifier.fillMaxWidth()).background(ImageProvider(if (now) nowBg else app.slothandsteady.R.drawable.widget_lane_gutter))) {
        Box(GlanceModifier.width(34.dp).padding(top = if (big) 8.dp else 12.dp), contentAlignment = Alignment.TopCenter) {
            if (big) Image(ImageProvider(numeralBitmap(LocalContext.current, gutter)), gutter, GlanceModifier.width(22.dp).height(26.dp), colorFilter = ColorFilter.tint(W.clay))
            else Text(gutter, style = TextStyle(color = if (now) W.good else W.clay, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
        }
        Box(GlanceModifier.defaultWeight().padding(start = 12.dp, end = 14.dp, top = if (big) 4.dp else 10.dp, bottom = if (big) 4.dp else 10.dp)) { content() }
    }
}

@Composable
private fun HLine() = Box(GlanceModifier.fillMaxWidth().height(2.dp).background(W.line)) {}

@Composable
private fun Now(plan: Plan, day: Day?, today: LocalDate, small: Boolean, showSkip: Boolean = false, compact: Boolean = small) {
    Lane("NOW", now = true, fill = compact, nowBg = when {
        small -> app.slothandsteady.R.drawable.widget_now_small
        compact -> app.slothandsteady.R.drawable.widget_now_medium
        else -> app.slothandsteady.R.drawable.widget_now_lane
    }) {
        Column {
            val s = day?.session
            Text(s?.title ?: "Nothing planned", maxLines = 2, style = TextStyle(color = W.ink, fontSize = if (compact) 17.sp else 20.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
            if (s != null && s.isRun) {
                val pace = plan.paceFor(s).split(" ").firstOrNull { it.contains(':') }      // "5:12" or "6:24–7:02"
                // compact sizes show the distance; the pace range needs the larger widget's width
                // a logged distance replaces the planned one, so Done itself stays one word (D52)
                val km = day?.entry?.km?.takeIf { day.done }?.let { "${kmText(it)}\u00A0km logged" } ?: if (s.km > 0) "${kmText(s.km)}\u00A0km" else null
                Text(listOfNotNull(pace?.takeIf { !compact }?.let { "$it\u00A0/km" }, km, if (s.minutes > 0 && !day.done) "${s.minutes}\u00A0min" else null).joinToString("   "),   // spaced like the app, no dots
                    maxLines = 1, style = TextStyle(color = W.infieldMuted, fontSize = 13.sp))
            }
            if (day != null && day.session.actionable) {
                Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    val params = actionParametersOf(TodayWidget.dateKey to day.date.toString())
                    WButton(if (day.skipped) "Skipped" else "Done", done = day.done, filled = !day.skipped,
                        modifier = GlanceModifier.defaultWeight(), action = { actionRunCallback<ToggleDoneAction>(params) })
                    if (showSkip) {
                        Spacer(GlanceModifier.width(8.dp))
                        WButton(if (day.done || day.skipped) "Undo" else "Skip", filled = false, modifier = GlanceModifier.width(72.dp),
                            action = { if (day.done) actionRunCallback<ToggleDoneAction>(params) else actionRunCallback<SkipAction>(params) })
                    }
                }
            }
        }
    }
}

@Composable
private fun WButton(text: String, filled: Boolean, modifier: GlanceModifier, done: Boolean = false, action: () -> androidx.glance.action.Action) {
    val fg = when { done -> W.ok; filled -> W.onClay; else -> W.ink }
    // 48 dp pills like the app (D52): filled clay, green when done, or outlined ink
    val pill = when { done -> app.slothandsteady.R.drawable.widget_pill_done; filled -> app.slothandsteady.R.drawable.widget_pill_clay
        else -> app.slothandsteady.R.drawable.widget_pill_outline }
    val shape = modifier.height(48.dp).background(ImageProvider(pill))
    Box(shape.clickable(action()), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (done) { Image(ImageProvider(app.slothandsteady.R.drawable.ic_check), null, GlanceModifier.width(16.dp).height(16.dp), colorFilter = ColorFilter.tint(fg)); Spacer(GlanceModifier.width(4.dp)) }
            Text(text, maxLines = 1, style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun Medium(plan: Plan, day: Day?, today: LocalDate) {
    Row(GlanceModifier.fillMaxSize()) {
        Box(GlanceModifier.defaultWeight()) { Now(plan, day, today, small = false, compact = true) }
        plan.standings.firstOrNull()?.let { st ->
            Column(GlanceModifier.width(LocalSize.current.width * 0.46f).padding(start = 4.dp, end = 14.dp, top = 12.dp)) {
                // the full goal name on its own lines (target included)
                Text(st.name, maxLines = 2, style = TextStyle(color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                Rail(st, 1, LocalSize.current.width * 0.46f - 18.dp)
                // the phrase matters most at a glance: two lines here, so "at risk" is never the part that's cut off
                Phrase(st, lines = 2)
            }
        }
    }
}

@Composable
private fun Large(plan: Plan, day: Day?, today: LocalDate) {
    Column(GlanceModifier.fillMaxSize()) {
        Now(plan, day, today, small = false, showSkip = true)
        // whole lanes only, measured from the renders: NOW about 140 dp, a lane about 68 dp (lld/07-widget.md).
        // Goal lanes come first; Tomorrow shows only if room is left after them.
        val height = LocalSize.current.height.value
        val lanes = ((height - 140) / 68).toInt().coerceIn(1, 3)
        val roomForTomorrow = height - 140 - lanes * 68 >= 30
        plan.standings.take(lanes).forEachIndexed { i, st ->
            HLine()
            Lane("${i + 1}", big = true) {
                Column {
                    Text(st.name, maxLines = 1, style = TextStyle(color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    Rail(st, i + 1, LocalSize.current.width - 64.dp)
                    Phrase(st)
                }
            }
        }
        plan.day(today.plusDays(1))?.takeIf { roomForTomorrow }?.let { t ->
            HLine()
            Text("Tomorrow · ${t.session.title}", GlanceModifier.padding(start = 46.dp, top = 8.dp), maxLines = 1, style = TextStyle(color = W.muted, fontSize = 12.sp))
        }
    }
}

/** The goal's one signal, coloured like the app (D51): green going well, ink behind, amber with a symbol at risk. */
@Composable
private fun Phrase(st: Standing, lines: Int = 1) {
    val color = when {
        st.atRisk != null -> W.amber
        !st.started -> W.ink
        st.reached || st.trend != app.slothandsteady.engine.Trend.BEHIND -> W.good
        else -> W.ink
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (st.atRisk != null) { Image(ImageProvider(app.slothandsteady.R.drawable.ic_warning), null, GlanceModifier.width(12.dp).height(12.dp), colorFilter = ColorFilter.tint(color)); Spacer(GlanceModifier.width(4.dp)) }
        Text(st.phrase + if (st.atRisk != null) " · at\u00A0risk" else "", maxLines = lines, style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold))
    }
}

/**
 * The stagger rail on its track band (D51), as tinted bitmap layers (Glance has no canvas, and tinting keeps day and
 * night colours with the launcher): the band, its white lane lines, the ink tick and marker, the numeral.
 */
@Composable
private fun Rail(st: Standing, number: Int, width: androidx.compose.ui.unit.Dp) {
    val ctx = LocalContext.current
    val d = ctx.resources.displayMetrics.density
    val wPx = (width.value.coerceAtLeast(80f) * d).toInt()
    val hPx = (22 * d).toInt()
    val full = GlanceModifier.fillMaxWidth().height(22.dp)
    Box(full) {
        Image(ImageProvider(band(wPx, hPx, d)), "Lane $number: ${st.phrase}", full, colorFilter = ColorFilter.tint(W.track))
        Image(ImageProvider(bandLines(wPx, hPx, d)), null, full, colorFilter = ColorFilter.tint(W.trackLine))
        Image(ImageProvider(railMarker(wPx, hPx, d, st.rail.toFloat())), null, full, colorFilter = ColorFilter.tint(W.ink))
        // the numeral is its own layer in the ground colour, in the app's italic bib numerals
        Image(ImageProvider(railNumeral(ctx, wPx, hPx, d, st.rail.toFloat(), number)), null, full, colorFilter = ColorFilter.tint(W.bg))
    }
}

private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

private fun band(w: Int, h: Int, d: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    Canvas(b).drawRoundRect(0f, h / 2f - 5 * d, w.toFloat(), h / 2f + 5 * d, 5 * d, 5 * d, paint())
}

private fun bandLines(w: Int, h: Int, d: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b); val p = paint()
    c.drawRect(5 * d, h / 2f - 3.5f * d, w - 5 * d, h / 2f - 2.25f * d, p)
    c.drawRect(5 * d, h / 2f + 2.25f * d, w - 5 * d, h / 2f + 3.5f * d, p)
}

private fun markerX(w: Int, d: Float, rail: Float): Float {
    val r = 9 * d
    return (w / 2f + rail.coerceIn(-1f, 1f) * (w / 2f - r)).coerceIn(r, w - r)
}

private fun railMarker(w: Int, h: Int, d: Float, rail: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b); val p = paint()
    val cx = w / 2f
    c.drawRect(cx - 1.5f * d, h / 2f - 9 * d, cx + 1.5f * d, h / 2f + 9 * d, p)
    c.drawCircle(markerX(w, d, rail), h / 2f, 9 * d, p)
}

private fun bib(ctx: Context): Typeface = runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, app.slothandsteady.R.font.barlow_semi_condensed_extrabold_italic) }
    .getOrNull() ?: Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)

private fun railNumeral(ctx: Context, w: Int, h: Int, d: Float, rail: Float, number: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val t = paint().apply { textSize = 12 * d; textAlign = Paint.Align.CENTER; typeface = bib(ctx) }
    Canvas(b).drawText("$number", markerX(w, d, rail), h / 2f + 4 * d, t)
}

/** A lane numeral in the bib italics, as a bitmap tinted clay (Glance can't load the bundled font). */
private fun numeralBitmap(ctx: Context, text: String): Bitmap {
    val d = ctx.resources.displayMetrics.density
    val w = (22 * d).toInt(); val h = (26 * d).toInt()
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
        val t = paint().apply { textSize = 22 * d; textAlign = Paint.Align.CENTER; typeface = bib(ctx) }
        Canvas(b).drawText(text, w / 2f, h - 5 * d, t)
    }
}
