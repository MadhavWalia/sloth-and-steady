package app.slothandsteady.engine

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

// The stored state (lld/05-data.md). Everything the runner told us or did; the plan is
// always rebuilt from this and never stored.

object IsoDate : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("IsoDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

typealias Date = @Serializable(IsoDate::class) LocalDate

@Serializable enum class Role { @SerialName("main") MAIN, @SerialName("side") SIDE }

@Serializable enum class Level {
    @SerialName("beginner") BEGINNER,
    @SerialName("intermediate") INTERMEDIATE,
    @SerialName("experienced") EXPERIENCED,
}

/** A timed effort: a race, a time trial, or a recent result given at setup. */
@Serializable data class Result(val distanceM: Double, val sec: Int, val date: Date? = null)

@Serializable data class Fitness(
    val recent: Result? = null,
    val weeklyKm: Double = 15.0,
    val level: Level = Level.INTERMEDIATE,
)

@Serializable sealed interface Goal {
    val id: String
    val role: Role
    val name: String
    val start: LocalDate
}

@Serializable @SerialName("race")
data class RaceGoal(
    override val id: String,
    override val role: Role = Role.MAIN,
    override val name: String,
    override val start: Date,
    val distanceM: Double,
    val raceDate: Date,
    /** Target finish time in seconds; null means "just finish". */
    val targetSec: Int? = null,
    val fitness: Fitness = Fitness(),
    val strength: Boolean = true,
) : Goal

@Serializable @SerialName("volume")
data class VolumeGoal(
    override val id: String,
    override val role: Role = Role.SIDE,
    override val name: String,
    override val start: Date,
    val targetKm: Double,
    val end: Date,
    /** Typical weekly km before the goal started: the baseline for safe catch-up. */
    val weeklyKm: Double = 15.0,
) : Goal

@Serializable @SerialName("consistency")
data class ConsistencyGoal(
    override val id: String,
    override val role: Role = Role.SIDE,
    override val name: String,
    override val start: Date,
    val runsPerWeek: Int,
    val end: Date? = null,
    val level: Level = Level.INTERMEDIATE,
) : Goal

@Serializable @SerialName("buildup")
data class BuildUpGoal(
    override val id: String,
    override val role: Role = Role.MAIN,
    override val name: String,
    override val start: Date,
    /** Coming back from injury starts at stage 0 (walking); a beginner starts at stage 1. */
    val fromInjury: Boolean = false,
    /** The stage that completes the goal (see BuildUp.STAGES). */
    val targetStage: Int = 5,
) : Goal

/** Which days the runner trains: shared by every main goal. ISO days, Monday = 1 … Sunday = 7. */
@Serializable data class TrainingDays(val perWeek: Int = 4, val longRunDay: Int = 7) {
    init { require(perWeek in 2..6) { "2 to 6 running days a week" }; require(longRunDay in 1..7) }
}

@Serializable enum class Status { @SerialName("done") DONE, @SerialName("skipped") SKIPPED }
@Serializable enum class Source { @SerialName("manual") MANUAL, @SerialName("health_connect") HEALTH_CONNECT }

@Serializable data class LogEntry(
    val status: Status,
    val km: Double? = null,
    val sec: Int? = null,
    val source: Source = Source.MANUAL,
    val hcId: String? = null,
)

@Serializable enum class BreakMode { @SerialName("no_running") NO_RUNNING, @SerialName("easy_if_possible") EASY_IF_POSSIBLE }
/** PLANNED is set in advance (holidays); AFTER is added after the fact (illness, injury). */
@Serializable enum class BreakKind { @SerialName("planned") PLANNED, @SerialName("after") AFTER }
@Serializable enum class BreakReason { @SerialName("travel") TRAVEL, @SerialName("illness") ILLNESS, @SerialName("injury") INJURY, @SerialName("other") OTHER }

@Serializable data class Break(
    val id: String,
    val name: String,
    val start: Date,
    val end: Date,
    val mode: BreakMode = BreakMode.NO_RUNNING,
    val kind: BreakKind = BreakKind.PLANNED,
    val reason: BreakReason = BreakReason.TRAVEL,
) {
    fun covers(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
    val days: Long get() = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1
}

/** Two days in the same week whose sessions are exchanged. */
@Serializable data class Swap(val a: Date, val b: Date)

@Serializable data class Reminder(val on: Boolean, val time: String)

@Serializable data class Settings(
    val morning: Reminder = Reminder(true, "06:00"),
    val evening: Reminder = Reminder(true, "20:30"),
    val theme: String = "system",
    val units: String = "km",
    val healthConnect: Boolean = false,
)

@Serializable data class State(
    val schema: Int = 1,
    val goals: List<Goal> = emptyList(),
    val log: Map<Date, LogEntry> = emptyMap(),
    val results: Map<Date, Result> = emptyMap(),
    val breaks: List<Break> = emptyList(),
    val swaps: List<Swap> = emptyList(),
    /** Readiness-check answers for build-up goals, by the date of the checked session. */
    val checks: Map<Date, Boolean> = emptyMap(),
    val hcHidden: Set<String> = emptySet(),
    val training: TrainingDays = TrainingDays(),
    val settings: Settings = Settings(),
) {
    val main: Goal? get() = goals.firstOrNull { it.role == Role.MAIN }
}
