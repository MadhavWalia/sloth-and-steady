package app.slothandsteady.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Composable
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
    val rail = ColorProvider(Color(0xFF948379), Color(0xFF6A6B70))
    val clay = ColorProvider(Color(0xFFC2492F), Color(0xFFE0684A))
    val onClay = ColorProvider(Color(0xFFFFFFFF), Color(0xFF1B1C1E))
    val okBg = ColorProvider(Color(0xFFEEF3EE), Color(0xFF24342A))
    val ok = ColorProvider(Color(0xFF2F6B3F), Color(0xFF8FD19E))
    val futureBg = ColorProvider(Color(0xFFF1EFEA), Color(0xFF26272A))
    val futureText = ColorProvider(Color(0xFF6E6D68), Color(0xFFA19C94))
}

private val condensed = FontFamily("sans-serif-condensed")
private val DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

class TodayWidget : GlanceAppWidget() {
    companion object {
        val SMALL = DpSize(140.dp, 140.dp)
        val MEDIUM = DpSize(260.dp, 140.dp)
        val LARGE = DpSize(260.dp, 280.dp)
        val dateKey = ActionParameters.Key<String>("date")

        suspend fun refresh(context: Context) = TodayWidget().updateAll(context)
    }

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = SlothApp.today()
        val plan = SlothApp.model.plan(today)
        provideContent { WidgetContent(plan, today) }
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
    Column(GlanceModifier.fillMaxSize().background(ImageProvider(app.slothandsteady.R.drawable.widget_bg)).cornerRadius(8.dp).clickable(actionStartActivity<MainActivity>())) {
        when {
            plan.weeks.isEmpty() -> Message("Set up your first goal")
            day == null && today.isAfter(plan.weeks.last().monday) -> Message("Goal day passed. Set the next one.")
            size.width >= TodayWidget.MEDIUM.width && size.height >= TodayWidget.LARGE.height -> Large(plan, day, today)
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
 * A lane: gutter with NOW or the numeral, then the content. Widgets can't size a line to a
 * sibling's height, so the vertical gutter line of the app is left out here (lld/07-widget.md).
 */
@Composable
private fun Lane(gutter: String, big: Boolean = false, content: @Composable () -> Unit) {
    Row(GlanceModifier.fillMaxWidth().background(ImageProvider(app.slothandsteady.R.drawable.widget_lane_gutter))) {
        Box(GlanceModifier.width(34.dp).padding(top = if (big) 8.dp else 12.dp), contentAlignment = Alignment.TopCenter) {
            Text(gutter, style = TextStyle(color = W.clay, fontSize = if (big) 20.sp else 11.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
        }
        Box(GlanceModifier.defaultWeight().padding(start = 12.dp, end = 14.dp, top = if (big) 4.dp else 10.dp, bottom = if (big) 4.dp else 10.dp)) { content() }
    }
}

@Composable
private fun HLine() = Box(GlanceModifier.fillMaxWidth().height(2.dp).background(W.line)) {}

@Composable
private fun Now(plan: Plan, day: Day?, today: LocalDate, small: Boolean, showSkip: Boolean = false, compact: Boolean = small) {
    Lane("NOW") {
        Column {
            val s = day?.session
            Text(s?.title ?: "Nothing planned", maxLines = 2, style = TextStyle(color = W.ink, fontSize = if (compact) 17.sp else 20.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
            if (s != null && s.isRun) {
                val pace = plan.paceFor(s).split(" ").firstOrNull { it.contains(':') }      // "5:12" or "6:24–7:02"
                // compact sizes show the distance; the pace range needs the larger widget's width
                Text(listOfNotNull(pace?.takeIf { !compact }?.let { "$it\u00A0/km" }, if (s.km > 0) "${kmText(s.km)}\u00A0km" else null, if (s.minutes > 0) "${s.minutes}\u00A0min" else null).joinToString("   "),   // spaced like the app, no dots
                    maxLines = 1, style = TextStyle(color = W.muted, fontSize = 13.sp))
            }
            if (day != null && day.session.actionable) {
                Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    val params = actionParametersOf(TodayWidget.dateKey to day.date.toString())
                    WButton(if (day.done) "Done" + (day.entry?.km?.let { " · ${kmText(it)}\u00A0km" } ?: "") else if (day.skipped) "Skipped" else "Done", done = day.done, filled = !day.skipped,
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
    val bg = when { done -> W.okBg; filled -> W.clay; else -> W.futureBg }
    val fg = when { done -> W.ok; filled -> W.onClay; else -> W.ink }
    // 48 dp: the Material touch-target minimum
    Box(modifier.height(48.dp).background(bg).cornerRadius(6.dp).clickable(action()), contentAlignment = Alignment.Center) {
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
                // the phrase matters most at a glance; the figure lives on Today and the large widget
                Text(st.phrase, maxLines = 1, style = TextStyle(color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                plan.weekOf(today)?.let { Chips(it.days, today) }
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
                    Row(GlanceModifier.fillMaxWidth()) {
                        Text(st.name, GlanceModifier.defaultWeight(), maxLines = 1, style = TextStyle(color = W.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                        Text(st.figure, style = TextStyle(color = W.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = condensed))
                    }
                    Rail(st, i + 1, LocalSize.current.width - 64.dp)
                    Text(st.phrase, style = TextStyle(color = W.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold))   // context lives on Today
                }
            }
        }
        plan.day(today.plusDays(1))?.takeIf { roomForTomorrow }?.let { t ->
            HLine()
            Text("Tomorrow · ${t.session.title}", GlanceModifier.padding(start = 46.dp, top = 8.dp), maxLines = 1, style = TextStyle(color = W.muted, fontSize = 12.sp))
        }
    }
}

@Composable
private fun Chips(days: List<Day>, today: LocalDate) {
    Row(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
        days.forEachIndexed { i, d ->
            val (bg, fg) = when {
                d.date == today -> W.clay to W.onClay
                d.done || (d.date.isBefore(today) && d.session.isRun && !d.skipped && d.brk == null) -> W.okBg to W.ok
                else -> W.futureBg to W.futureText
            }
            Box(GlanceModifier.defaultWeight().height(20.dp).padding(horizontal = 1.dp)) {
                val chip = if (d.skipped) GlanceModifier.fillMaxSize().background(ImageProvider(app.slothandsteady.R.drawable.widget_chip_missed))
                    else GlanceModifier.fillMaxSize().background(bg).cornerRadius(2.dp)
                Box(chip, contentAlignment = Alignment.Center) {
                    Text("MTWTFSS"[i].toString(), style = TextStyle(color = if (d.skipped) W.futureText else fg, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

/**
 * The stagger rail, as two tinted bitmaps (Glance has no canvas): the rail line in the
 * outline colour, then the tick and numbered marker in ink with the numeral knocked out.
 */
@Composable
private fun Rail(st: Standing, number: Int, width: androidx.compose.ui.unit.Dp) {
    val ctx = LocalContext.current
    val d = ctx.resources.displayMetrics.density
    val wPx = (width.value.coerceAtLeast(80f) * d).toInt()
    val hPx = (20 * d).toInt()
    Box(GlanceModifier.fillMaxWidth().height(20.dp).padding(vertical = 0.dp)) {
        Image(ImageProvider(railLine(wPx, hPx, d)), "Lane $number: ${st.phrase}", GlanceModifier.fillMaxWidth().height(20.dp), colorFilter = ColorFilter.tint(W.rail))
        // rail numerals in the app's Barlow, so the widget's lanes read like the app's
        val barlow = runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, app.slothandsteady.R.font.barlow_semi_condensed_extrabold) }.getOrNull()
        Image(ImageProvider(railMarker(wPx, hPx, d, st.rail.toFloat())), null, GlanceModifier.fillMaxWidth().height(20.dp), colorFilter = ColorFilter.tint(W.ink))
        // the numeral is its own layer in the ground colour, so the rail line can't show through it
        Image(ImageProvider(railNumeral(wPx, hPx, d, st.rail.toFloat(), number, barlow)), null, GlanceModifier.fillMaxWidth().height(20.dp), colorFilter = ColorFilter.tint(W.bg))
    }
}

private fun railLine(w: Int, h: Int, d: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    Canvas(b).drawRect(0f, h / 2f - d, w.toFloat(), h / 2f + d, Paint().apply { color = android.graphics.Color.WHITE })
}

private fun markerX(w: Int, d: Float, rail: Float): Float {
    val r = 9 * d
    return (w / 2f + rail.coerceIn(-1f, 1f) * (w / 2f - r)).coerceIn(r, w - r)
}

private fun railMarker(w: Int, h: Int, d: Float, rail: Float): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val cx = w / 2f
    c.drawRect(cx - 1.5f * d, h / 2f - 8 * d, cx + 1.5f * d, h / 2f + 8 * d, p)
    c.drawCircle(markerX(w, d, rail), h / 2f, 9 * d, p)
}

private fun railNumeral(w: Int, h: Int, d: Float, rail: Float, number: Int, barlow: Typeface?): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE; textSize = 12 * d; textAlign = Paint.Align.CENTER
        typeface = barlow ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    Canvas(b).drawText("$number", markerX(w, d, rail), h / 2f + 4 * d, t)
}
