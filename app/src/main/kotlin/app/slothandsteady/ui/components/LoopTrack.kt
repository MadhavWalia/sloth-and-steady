package app.slothandsteady.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.slothandsteady.ui.theme.Sloth
import app.slothandsteady.ui.theme.bib
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One goal on the looped track (D62). [lap] is where the calendar is today on the goal's whole plan, 0 (start) to
 * 1 (race day or end date); the marker sits ahead of or behind that line by [rail], as on the stagger rail.
 */
data class LoopLane(val number: Int, val lap: Double, val rail: Double)

/**
 * The looped track (D62): the track seen from above, one lane per goal (inner lane first), each lane one goal's whole
 * plan run anticlockwise from the finish at the end of the home straight. Each lane carries its own "today" line, an
 * ink bar with a pennant planted outside it pointing the way the race runs, so several lanes' lines are staggered like
 * start lines; the numbered marker is the stagger bent into a loop, never a filled arc. Race day is a chequer between
 * two posts. [infield] is laid out inside the oval. [weeks] > 0 adds week marks outside (the large lap on Goals) with
 * [startLabel] and "Halfway"; [finishLabel] sits under the gantry. Everything is read out from [description].
 */
@Composable
fun LoopTrack(
    lanes: List<LoopLane>,
    description: String,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    numbered: Boolean = true,
    weeks: Int = 0,
    finishLabel: String? = null,
    startLabel: String? = null,
    infield: @Composable () -> Unit = {},
) {
    val x = Sloth.colors
    val ink = MaterialTheme.colorScheme.onSurface
    val ground = MaterialTheme.colorScheme.surface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val lane = if (big) 20.dp else 17.dp
    val marker = (if (big) 30.dp else 26.dp) * scale
    val measurer = rememberTextMeasurer()
    val numeral = (if (big) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium).bib()
    val small = MaterialTheme.typography.labelSmall
    // each marker glides along the loop (300 ms, standard easing); Remove animations makes it instant
    val shown = lanes.map { l ->
        val t by animateFloatAsState((l.lap + l.rail.coerceIn(-1.0, 1.0) * SPAN).toFloat(), tween(300, easing = FastOutSlowInEasing), label = "loop-${l.number}")
        t
    }
    // No BoxWithConstraints: lanes measure their height intrinsically, so the track's height can't depend on its
    // width. The radius is fixed; the straights take whatever width is left.
    val n = max(1, lanes.size)
    val band = lane * n
    val r0 = if (big) 92.dp else if (n > 1) 64.dp else 74.dp                                  // centre radius of the inner lane
    val top = 28.dp                                                                             // room for the pennants
    val bottom = if (finishLabel != null || startLabel != null) 44.dp else 22.dp
    val g = Geo(r0, lane, band, top)
    val height = top + g.outer * 2 + bottom
    Box(modifier.testTag("LoopTrack").fillMaxWidth().height(height).semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val gp = g.px(this)
            // the band: one terracotta loop under every lane, then its lane lines (edges inset, one between lanes)
            drawPath(gp.path(gp.r0 + (gp.band - gp.lane) / 2), x.track, style = Stroke(gp.band))
            val lw = 1.5.dp.toPx()
            for (i in 0..n) {
                val edgeInset = when (i) { 0 -> 3.5.dp.toPx(); n -> -3.5.dp.toPx(); else -> 0f }
                drawPath(gp.path(gp.inner + i * gp.lane + edgeInset), x.trackLine, style = Stroke(lw))
            }
            // week marks outside the lap (the large lap on Goals), with the start and halfway named
            if (weeks > 0) {
                val out = gp.loop(gp.outer + 6.dp.toPx())
                for (w in 1 until weeks) {
                    val p = out(w.toFloat() / weeks)
                    drawLine(muted, p.o, Offset(p.x + p.nx * 5.dp.toPx(), p.y + p.ny * 5.dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
                }
                val far = gp.loop(gp.outer + 20.dp.toPx())
                label(measurer, "Halfway", far(0.5f).o, small, muted)
            }
            // race day: the chequer between two posts at the end of the home straight
            val fx = gp.cx + gp.L / 2
            val y0 = gp.cy + gp.inner; val y1 = gp.cy + gp.outer
            val rows = max(3, ((y1 - y0) / 5.6.dp.toPx()).roundToInt()); val q = (y1 - y0) / rows
            drawRect(ink, Offset(fx - 1.5f * q - 1, y0 - 1), Size(3 * q + 2, y1 - y0 + 2))
            for (i in 0 until rows) for (j in 0 until 3) if ((i + j) % 2 == 1) drawRect(ground, Offset(fx - 1.5f * q + j * q, y0 + i * q), Size(q, q))
            drawCircle(ink, 4.dp.toPx(), Offset(fx, y0 - 8.dp.toPx()))
            drawCircle(ink, 4.dp.toPx(), Offset(fx, y1 + 8.dp.toPx()))
            // the label under the gantry, unless a today line is right by it (the first and last days of a plan): the
            // pennant would sit on the words, and the infield's countdown already says it
            val nearGantry = lanes.any { l -> minOf(l.lap, 1 - l.lap) < 0.05 }
            val under = listOfNotNull(startLabel?.takeIf { weeks > 0 }, finishLabel).firstOrNull()?.takeIf { !nearGantry }
            if (under != null) label(measurer, under, Offset(fx, y1 + 28.dp.toPx()), small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), ink)
            // each goal: its today line with a pennant, then its marker
            lanes.forEachIndexed { i, l ->
                val loop = gp.loop(gp.r0 + i * gp.lane)
                todayLine(loop, l.lap.toFloat(), gp.lane / 2, ink)
            }
            lanes.forEachIndexed { i, l ->
                val loop = gp.loop(gp.r0 + i * gp.lane)
                val m = loop(shown[i])
                drawCircle(ink, marker.toPx() / 2, m.o)
                if (numbered) label(measurer, "${l.number}", m.o, numeral, ground)
            }
        }
        // the infield: whatever the caller puts there, centred inside the inner edge
        Box(Modifier.fillMaxWidth().padding(start = g.infieldSide, end = g.infieldSide, top = g.infieldY).height(g.infieldH),
            contentAlignment = Alignment.Center) {
            // the infield is a fixed space: its text grows with the font only to 1.3× (the description reads it all)
            val d = LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(1.3f))) { infield() }
        }
    }
}

/** How far a full "ahead" (+1) puts the marker past the today line, in laps. */
private const val SPAN = 0.075

private class Geo(val r0: Dp, val lane: Dp, val band: Dp, val top: Dp) {
    val inner = r0 - lane / 2
    val outer = r0 + band - lane / 2
    val cy = top + outer
    /** From each side to the infield: the margin, the band, and a little air inside the inner edge. */
    val infieldSide = 12.dp + (outer - inner) + lane * 0.6f
    val infieldY = cy - inner + lane / 2
    val infieldH = (inner - lane / 2) * 2
    fun px(d: DrawScope) = with(d) {
        val w = size.width
        // the straights take the rest of the width, up to a real track's proportions (wide screens centre the oval)
        val L = (w - (outer + 12.dp).toPx() * 2).coerceIn(0f, r0.toPx() * 2.6f)
        GeoPx(w / 2, cy.toPx(), L, r0.toPx(), lane.toPx(), band.toPx(), inner.toPx(), outer.toPx())
    }
}

private class Pt(val x: Float, val y: Float, val nx: Float, val ny: Float) { val o get() = Offset(x, y) }

private class GeoPx(val cx: Float, val cy: Float, val L: Float, val r0: Float, val lane: Float, val band: Float, val inner: Float, val outer: Float) {
    /** The stadium at radius [r] as a closed path. */
    fun path(r: Float) = Path().apply {
        val h = L / 2
        moveTo(cx + h, cy + r)
        arcTo(Rect(cx + h - r, cy - r, cx + h + r, cy + r), 90f, -180f, false)
        lineTo(cx - h, cy - r)
        arcTo(Rect(cx - h - r, cy - r, cx - h + r, cy + r), 270f, -180f, false)
        close()
    }

    /** A point at [t] laps (anticlockwise from the finish, bottom right) on the loop of radius [r], with its outward normal. */
    fun loop(r: Float): (Float) -> Pt = { t ->
        val per = 2 * L + 2 * PI.toFloat() * r
        var s = (((t % 1f) + 1f) % 1f) * per
        val h = L / 2
        val bend = PI.toFloat() * r
        when {
            s < bend -> { val a = PI.toFloat() / 2 - s / r; Pt(cx + h + r * cos(a), cy + r * sin(a), cos(a), sin(a)) }
            s - bend < L -> { s -= bend; Pt(cx + h - s, cy - r, 0f, -1f) }
            s - bend - L < bend -> { s -= bend + L; val a = -PI.toFloat() / 2 - s / r; Pt(cx - h + r * cos(a), cy + r * sin(a), cos(a), sin(a)) }
            else -> { s -= 2 * bend + L; Pt(cx - h + s, cy + r, 0f, 1f) }
        }
    }
}

/** The "today" line: an ink bar across the lane, out past its edge to a pennant pointing the way the race runs. */
private fun DrawScope.todayLine(loop: (Float) -> Pt, t: Float, half: Float, ink: Color) {
    val p = loop(t); val q = loop(t + 0.002f)
    val dl = hypot(q.x - p.x, q.y - p.y).coerceAtLeast(0.001f)
    val ux = (q.x - p.x) / dl; val uy = (q.y - p.y) / dl
    val pole = half + 19.dp.toPx()
    fun at(d: Float) = Offset(p.x + p.nx * d, p.y + p.ny * d)
    drawLine(ink, at(-(half + 1.dp.toPx())), at(pole), 3.dp.toPx(), StrokeCap.Round)
    val flag = Path().apply {
        val tip = at(pole); moveTo(tip.x, tip.y)
        val mid = at(pole - 5.dp.toPx()); lineTo(mid.x + ux * 14.dp.toPx(), mid.y + uy * 14.dp.toPx())
        val base = at(pole - 10.dp.toPx()); lineTo(base.x, base.y)
        close()
    }
    drawPath(flag, ink)
}

private fun DrawScope.label(m: androidx.compose.ui.text.TextMeasurer, text: String, centre: Offset, style: TextStyle, color: Color) {
    val r = m.measure(text, style.copy(color = color))
    drawText(r, topLeft = Offset(centre.x - r.size.width / 2f, centre.y - r.size.height / 2f))
}

/** The infield's words (D62): a countdown figure in bib numerals over what it counts to, and an optional date. */
@Composable
fun LoopInfield(figure: String, words: String, sub: String? = null, big: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Text(figure, style = (if (big) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall).bib(),
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        androidx.compose.material3.Text(words, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (sub != null) androidx.compose.material3.Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
