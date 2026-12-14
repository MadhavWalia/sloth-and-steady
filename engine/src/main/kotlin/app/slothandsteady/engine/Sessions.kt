package app.slothandsteady.engine

import kotlin.math.floor
import kotlin.math.roundToInt

enum class SessionType { REST, WALK, RUN_WALK, EASY, LONG, QUALITY, TIME_TRIAL, RACE, STRENGTH, BREAK }

/** Pace codes resolved to text against the runner's current fitness (Paces). */
enum class Pace { NONE, EASY, RUN_WALK, FARTLEK, HILL, THRESHOLD, INTERVAL, REPETITION, HALF, GOAL, LONG_GOAL, TIME_TRIAL, RACE }

data class Session(
    val type: SessionType,
    val title: String,
    val detail: String = "",
    val km: Double = 0.0,
    val minutes: Int = 0,
    val pace: Pace = Pace.NONE,
    /** Strength routine code (A, B, C, R) done on this day, if any. */
    val strength: String? = null,
    val optional: Boolean = false,
    /** The last session of a build-up stage carries the readiness check. */
    val readinessCheck: Boolean = false,
    /** The repetitions of a quality session, for its explanation (D64). */
    val work: Quality? = null,
) {
    val isRun: Boolean get() = type in RUN_TYPES
    /** Sessions that can be marked done or skipped. */
    val actionable: Boolean get() = type != SessionType.REST && type != SessionType.BREAK

    companion object {
        val RUN_TYPES = setOf(SessionType.RUN_WALK, SessionType.EASY, SessionType.LONG, SessionType.QUALITY, SessionType.TIME_TRIAL, SessionType.RACE)
        val REST = Session(SessionType.REST, "Rest")
    }
}

/** A repetition workout. km is warm-up + work + recoveries + cool-down. */
data class Quality(val label: String, val reps: Int, val repM: Int = 0, val repMin: Int = 0, val repSec: Int = 0, val pace: Pace) {
    val workKm: Double get() = when {
        repM > 0 -> reps * repM / 1000.0
        repMin > 0 -> reps * repMin / 5.5          // about 5:30 /km
        else -> reps * repSec / 330.0               // short hill or stride efforts
    }
    val km: Double get() = roundHalf(4.0 + workKm + if (reps > 1) reps * 0.3 else 0.0)

    val title: String get() = when {
        reps == 1 && repMin > 0 -> "$label $repMin\u00A0min"
        repM > 0 -> "$label $reps\u00A0×\u00A0${distanceText(repM)}"
        repMin > 0 -> "$label $reps\u00A0×\u00A0$repMin\u00A0min"
        else -> "$label $reps\u00A0×\u00A0$repSec\u00A0s"
    }

    /** Drop repetitions (never below 2) until the session fits within [capKm]. */
    fun fit(capKm: Double): Quality {
        var q = this
        while (q.km > capKm && q.reps > 2) q = q.copy(reps = q.reps - 1)
        // a single continuous effort shortens instead: 1 km or 5 min at a time, down to 3 km / 15 min
        while (q.km > capKm && q.reps == 1 && q.repM > 3000) q = q.copy(repM = q.repM - 1000)
        while (q.km > capKm && q.reps == 1 && q.repMin > 15) q = q.copy(repMin = q.repMin - 5)
        return q
    }

    /** What happens between repetitions (D64): "a 2 min jog", "a jog back down"; empty for one continuous effort. */
    val recovery: String get() = when {
        reps <= 1 -> ""
        pace == Pace.HILL -> "a jog back down"
        pace == Pace.FARTLEK -> "a ${repMin}\u00A0min jog"
        pace == Pace.THRESHOLD -> "a 1\u00A0min jog"
        pace == Pace.INTERVAL -> "a 2–3\u00A0min jog"
        pace == Pace.REPETITION -> "a ${distanceText(repM)} jog"
        else -> "a 2\u00A0min jog"
    }

    /** Recovery minutes, for the session's shape. */
    val recoveryMin: Double get() = when {
        reps <= 1 -> 0.0
        pace == Pace.HILL -> repSec * 2 / 60.0
        pace == Pace.FARTLEK -> repMin.toDouble()
        pace == Pace.THRESHOLD -> 1.0
        pace == Pace.INTERVAL -> 2.5
        pace == Pace.REPETITION -> repM / 1000.0 * 7
        else -> 2.0
    }

    fun session(detail: String = defaultDetail) =
        Session(SessionType.QUALITY, title, detail, km, pace = pace, work = this)

    private val defaultDetail: String get() = when {
        reps <= 1 -> "2\u00A0km easy, the effort, 2\u00A0km easy."
        pace == Pace.INTERVAL || pace == Pace.REPETITION -> "2\u00A0km easy and 4 strides, the reps with ${recovery} between, 2\u00A0km easy."
        else -> "2\u00A0km easy, the reps with ${recovery} between, 2\u00A0km easy."
    }
}

object Library {
    // Rotations per phase; the week index picks one, so consecutive weeks vary.
    val base = listOf(
        Quality("Hills", 8, repSec = 45, pace = Pace.HILL),
        Quality("Fartlek", 6, repMin = 2, pace = Pace.FARTLEK),
        Quality("Hills", 10, repSec = 45, pace = Pace.HILL),
    )
    val build = listOf(
        Quality("Tempo", 1, repMin = 20, pace = Pace.THRESHOLD),
        Quality("Cruise", 4, repM = 1600, pace = Pace.THRESHOLD),
        Quality("Intervals", 5, repM = 1000, pace = Pace.INTERVAL),
    )
    val buildSecond = listOf(Quality("Intervals", 6, repM = 800, pace = Pace.INTERVAL))

    fun specific(distanceM: Double): Pair<List<Quality>, List<Quality>> = when {
        distanceM <= 5_000 -> listOf(Quality("Intervals", 6, repM = 800, pace = Pace.INTERVAL), Quality("Intervals", 5, repM = 1000, pace = Pace.INTERVAL)) to
            listOf(Quality("Reps", 10, repM = 400, pace = Pace.REPETITION), Quality("Reps", 8, repM = 200, pace = Pace.REPETITION))
        distanceM <= 10_000 -> listOf(Quality("Intervals", 5, repM = 1200, pace = Pace.INTERVAL), Quality("Intervals", 4, repM = 1600, pace = Pace.INTERVAL)) to
            listOf(Quality("Tempo", 1, repMin = 25, pace = Pace.THRESHOLD))
        distanceM <= 21_100 -> listOf(Quality("Half pace", 3, repM = 3000, pace = Pace.HALF), Quality("Half pace", 2, repM = 5000, pace = Pace.HALF)) to
            listOf(Quality("Cruise", 5, repM = 1600, pace = Pace.THRESHOLD))
        else -> listOf(Quality("Goal pace", 1, repM = 10_000, pace = Pace.GOAL), Quality("Goal pace", 1, repM = 14_000, pace = Pace.GOAL)) to
            listOf(Quality("Cruise", 4, repM = 2000, pace = Pace.THRESHOLD))
    }

    fun taper(distanceM: Double): Quality = when {
        distanceM <= 10_000 -> Quality("Intervals", 4, repM = 800, pace = Pace.INTERVAL)
        distanceM <= 21_100 -> Quality("Half pace", 2, repM = 2000, pace = Pace.HALF)
        else -> Quality("Goal pace", 1, repM = 8000, pace = Pace.GOAL)
    }

    fun easy(km: Double, strides: Boolean = false) = Session(SessionType.EASY, "Easy ${kmText(km)}\u00A0km",
        if (strides) "+ 6 × 20 s strides." else "", km, pace = Pace.EASY)

    fun long(km: Double, goalPaceKm: Double = 0.0, paceLabel: String = "goal pace"): Session =
        if (goalPaceKm > 0) Session(SessionType.LONG, "Long run ${kmText(km)}\u00A0km", "Last ${kmText(goalPaceKm)} km at $paceLabel. Fuel every 30–40 min.", km, pace = Pace.LONG_GOAL)
        else Session(SessionType.LONG, "Long run ${kmText(km)}\u00A0km", if (km >= 18) "All easy. Fuel every 30–40 min." else "All easy.", km, pace = Pace.EASY)

    fun timeTrial(distanceM: Double) = Session(SessionType.TIME_TRIAL, "${distanceText(distanceM.toInt())} time trial",
        "2 km warm-up, hard and even, 2 km cool-down. Log your time.", roundHalf(4 + distanceM / 1000), pace = Pace.TIME_TRIAL)

    fun race(distanceM: Double, name: String) = Session(SessionType.RACE, name, "Start controlled; even effort. Log your time.",
        distanceM / 1000.0, pace = Pace.RACE)

    val strengthA = "A"
    val strengthB = "B"
}

/** Paces as text for a session, from fitness [vdot] and the goal pace in s/km (0 = none). */
fun paceText(p: Pace, vdot: Double, goalSecPerKm: Double, raceDistanceM: Double = 0.0): String {
    val e = Paces.easy(vdot)
    val easy = "${Paces.mmss(e.start)}–${Paces.mmss(e.endInclusive)}"
    val goal = if (goalSecPerKm > 0) Paces.mmss(goalSecPerKm) else ""
    return when (p) {
        Pace.EASY -> "Easy $easy /km"
        Pace.RUN_WALK -> "Conversational"
        Pace.FARTLEK -> "Brisk ≈ ${Paces.mmss(Paces.threshold(vdot))} /km"
        Pace.HILL -> "Hard uphill effort"
        Pace.THRESHOLD -> "Threshold ${Paces.mmss(Paces.threshold(vdot))} /km"
        Pace.INTERVAL -> "Interval ${Paces.mmss(Paces.interval(vdot))} /km"
        Pace.REPETITION -> "Repetition ${Paces.mmss(Paces.repetition(vdot))} /km"
        Pace.HALF -> "Half pace ${Paces.mmss(Paces.raceMinutes(vdot, 21_097.5) * 60 / 21.0975)} /km"
        Pace.GOAL -> if (goal.isNotEmpty()) "Goal pace $goal /km" else "Marathon pace ${Paces.mmss(Paces.raceMinutes(vdot, 42_195.0) * 60 / 42.195)} /km"
        Pace.LONG_GOAL -> "Easy $easy · goal ${goal.ifEmpty { Paces.mmss(Paces.raceMinutes(vdot, 42_195.0) * 60 / 42.195) }} /km"
        Pace.TIME_TRIAL -> "Hard, even splits"
        Pace.RACE -> if (goal.isNotEmpty()) "Goal pace $goal /km" else if (raceDistanceM > 0) "Even effort · projected ${hms(Paces.raceMinutes(vdot, raceDistanceM) * 60)}" else "Even effort"
        Pace.NONE -> ""
    }
}

fun roundHalf(km: Double): Double = (km * 2).roundToInt() / 2.0

fun kmText(km: Double): String = if (km == floor(km)) km.toInt().toString() else String.format(java.util.Locale.ROOT, "%.1f", km)

fun distanceText(m: Int): String = when {
    m == 5000 -> "5K"
    m == 10_000 -> "10K"
    m in 21_000..21_200 -> "Half marathon"
    m in 42_000..42_300 -> "Marathon"
    m % 1000 == 0 -> "${m / 1000}\u00A0km"
    m > 1000 -> "${kmText(m / 1000.0)}\u00A0km"
    else -> "$m\u00A0m"
}

/** h:mm:ss or m:ss. */
fun hms(seconds: Double): String {
    val s = seconds.roundToInt()
    val h = s / 3600; val m = (s % 3600) / 60; val x = s % 60
    fun p(v: Int) = v.toString().padStart(2, '0')
    return if (h > 0) "$h:${p(m)}:${p(x)}" else "$m:${p(x)}"
}

/** Parses h:mm:ss or mm:ss into seconds, or null. */
fun parseTime(text: String): Int? {
    val parts = text.trim().split(":")
    if (parts.size !in 2..3) return null
    val nums = parts.map { it.trim().toIntOrNull() ?: return null }
    if (nums.drop(1).any { it !in 0..59 }) return null
    return nums.fold(0) { acc, v -> acc * 60 + v }.takeIf { it > 0 }
}
