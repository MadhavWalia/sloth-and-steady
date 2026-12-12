package app.slothandsteady.engine

import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Jack Daniels' VDOT model, ported from Sub4's Engine.java (lld/04-engine.md section 6).
 * Speeds are in metres per minute, times in minutes unless a name says seconds.
 */
object Paces {
    /** Oxygen cost of running at [v] metres per minute. */
    fun vo2(v: Double): Double = -4.60 + 0.182258 * v + 0.000104 * v * v

    /** Fraction of VO2max sustainable for a race lasting [minutes]. */
    fun pct(minutes: Double): Double =
        0.8 + 0.1894393 * exp(-0.012778 * minutes) + 0.2989558 * exp(-0.1932605 * minutes)

    /** VDOT from a race of [metres] run in [minutes]. */
    fun vdot(metres: Double, minutes: Double): Double = vo2(metres / minutes) / pct(minutes)

    /** Speed (m/min) at which running costs [vo] ml/kg/min. */
    fun velocityAt(vo: Double): Double {
        val a = 0.000104; val b = 0.182258; val c = -4.60 - vo
        return (-b + sqrt(b * b - 4 * a * c)) / (2 * a)
    }

    /** Predicted race time in minutes for [metres] at fitness [vdot], by bisection. */
    fun raceMinutes(vdot: Double, metres: Double): Double {
        var lo = 5.0; var hi = 600.0
        repeat(80) {
            val mid = (lo + hi) / 2
            if (vdot(metres, mid) > vdot) lo = mid else hi = mid
        }
        return (lo + hi) / 2
    }

    /** Seconds per km at [fraction] of vVDOT. */
    fun secPerKm(vdot: Double, fraction: Double): Double = 60_000.0 / velocityAt(fraction * vdot)

    fun easy(vdot: Double): ClosedFloatingPointRange<Double> = secPerKm(vdot, 0.70)..secPerKm(vdot, 0.62)
    fun threshold(vdot: Double): Double = secPerKm(vdot, 0.88)
    fun interval(vdot: Double): Double = secPerKm(vdot, 0.975)
    fun repetition(vdot: Double): Double = interval(vdot) - 15

    /** Starting VDOT when the runner gives no recent result (lld/04-engine.md section 6). */
    fun defaultFor(level: Level): Double = when (level) {
        Level.BEGINNER -> 30.0
        Level.INTERMEDIATE -> 38.0
        Level.EXPERIENCED -> 45.0
    }

    fun clamp(vdot: Double): Double = vdot.coerceIn(28.0, 55.0)

    /** "m:ss" for a duration in seconds. */
    fun mmss(seconds: Double): String {
        val s = seconds.roundToInt()
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}

