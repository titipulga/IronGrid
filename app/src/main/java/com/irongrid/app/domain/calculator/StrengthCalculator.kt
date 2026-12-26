package com.irongrid.app.domain.calculator

import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.seed.MovementDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class StrengthLevel(val label: String) {
    BEGINNER("Anfänger"),
    INTERMEDIATE("Fortgeschritten"),
    EXPERIENCED("Erfahren"),
    STRONG("Stark"),
    ELITE("Elite");

    companion object {
        /** Every level covers 20 points of the 0–100 index. */
        fun fromScore(score: Double): StrengthLevel = entries[(score / 20).toInt().coerceIn(0, entries.lastIndex)]
    }
}

/** Where the load of an exercise comes from, which decides how far it can be compared with others. */
enum class StrengthKind(val label: String?, private val margin: Double) {
    FREE_WEIGHT(null, 1.0),
    MACHINE("Maschine", MACHINE_MARGIN),
    ISOLATION("Isolation", ISOLATION_MARGIN);

    /** Ratio that is compared with the barbell thresholds. */
    fun normalise(ratio: Double, strengthFactor: Double): Double = ratio / (strengthFactor * margin)

    companion object {
        fun of(exercise: ExerciseEntity): StrengthKind = when {
            MovementDefaults.isIsolation(exercise) -> ISOLATION
            exercise.equipmentType.isMachine -> MACHINE
            else -> FREE_WEIGHT
        }
    }
}

/**
 * Levers and pulleys differ between machines and usually make the displayed weight feel lighter.
 * Without this margin an average machine lift would be rated Stark or Elite too early.
 */
private const val MACHINE_MARGIN = 1.15

/** Small muscles with long levers: here the loads are the least comparable between exercises. */
private const val ISOLATION_MARGIN = 1.3

/**
 * Bodyweight-relative reference values (e1RM / bodyweight) at which the levels
 * Fortgeschritten, Erfahren, Stark and Elite start. They describe the classic barbell lift of each
 * pattern, other exercises are normalised with [StrengthKind.normalise] first.
 */
object StrengthStandards {
    private val male = mapOf(
        MovementPattern.HORIZONTAL_PRESS to listOf(0.75, 1.10, 1.50, 1.90),
        MovementPattern.VERTICAL_PRESS to listOf(0.50, 0.72, 0.95, 1.20),
        MovementPattern.HORIZONTAL_PULL to listOf(0.65, 0.95, 1.25, 1.60),
        MovementPattern.VERTICAL_PULL to listOf(0.90, 1.15, 1.45, 1.75),
        MovementPattern.QUAD_DOMINANT to listOf(1.00, 1.50, 2.00, 2.55),
        MovementPattern.HIP_HINGE to listOf(1.20, 1.75, 2.35, 2.95),
    )
    private val female = mapOf(
        MovementPattern.HORIZONTAL_PRESS to listOf(0.45, 0.70, 0.95, 1.25),
        MovementPattern.VERTICAL_PRESS to listOf(0.30, 0.46, 0.62, 0.82),
        MovementPattern.HORIZONTAL_PULL to listOf(0.40, 0.60, 0.85, 1.10),
        MovementPattern.VERTICAL_PULL to listOf(0.65, 0.90, 1.12, 1.35),
        MovementPattern.QUAD_DOMINANT to listOf(0.75, 1.15, 1.55, 2.00),
        MovementPattern.HIP_HINGE to listOf(0.90, 1.35, 1.80, 2.35),
    )

    fun thresholds(pattern: MovementPattern, sex: Sex): List<Double>? {
        val m = male[pattern] ?: return null
        val f = female.getValue(pattern)
        return when (sex) {
            Sex.MALE -> m
            Sex.FEMALE -> f
            Sex.UNSPECIFIED -> m.zip(f) { a, b -> (a + b) / 2 }
        }
    }

    /** Maps a normalised ratio to 0–100, linear inside every level. */
    fun score(ratio: Double, pattern: MovementPattern, sex: Sex): Double? {
        val limits = thresholds(pattern, sex) ?: return null
        val points = listOf(0.0) + limits + (limits.last() * 1.25)
        val index = points.indexOfLast { ratio >= it }.coerceAtLeast(0)
        if (index >= points.lastIndex) return 100.0
        val share = (ratio - points[index]) / (points[index + 1] - points[index])
        return (index + share.coerceIn(0.0, 1.0)) * 20
    }
}

data class ExerciseStrength(
    val exercise: ExerciseEntity,
    val e1rmKg: Double,
    /** e1RM / bodyweight, null without a logged bodyweight. */
    val ratio: Double?,
    /** 0–100, only for major movement patterns. */
    val score: Double?,
    /** e1RM of the last workout against the first one in the window, null with a single workout. */
    val progressPercent: Double? = null,
) {
    val kind: StrengthKind get() = StrengthKind.of(exercise)
    val level: StrengthLevel? get() = score?.let(StrengthLevel::fromScore)
}

data class PatternStrength(val pattern: MovementPattern, val best: ExerciseStrength?)

data class IndexPoint(val date: LocalDate, val score: Double)

/** Looks up the bodyweight that was valid on a given day. */
class BodyweightHistory(entries: List<BodyweightEntity>) {
    private val sorted = entries.sortedBy { it.epochDay }

    val latest: BodyweightEntity? get() = sorted.lastOrNull()

    /** Last entry up to that day. Workouts before the first entry use the first one. */
    fun at(epochDay: Long): Double? =
        (sorted.lastOrNull { it.epochDay <= epochDay } ?: sorted.firstOrNull())?.weightKg

    /** Mean of the 7 days ending at [epochDay]. */
    fun weeklyAverage(epochDay: Long): Double? = sorted
        .filter { it.epochDay in (epochDay - 6)..epochDay }
        .takeIf { it.isNotEmpty() }
        ?.map { it.weightKg }
        ?.average()
}

object StrengthCalculator {
    /** Older bests no longer say anything about the current strength. */
    const val WINDOW_DAYS = 84L

    /**
     * Load that is really moved, including the bodyweight if the exercise uses it as load.
     * Null if that share is needed but no bodyweight is known.
     */
    fun effectiveLoad(exercise: ExerciseEntity, totalKg: Double, bodyweightKg: Double?): Double? = when {
        !exercise.usesBodyweightLoad -> totalKg
        bodyweightKg == null -> null
        else -> totalKg + exercise.bodyweightShare * bodyweightKg
    }

    /** Null for sets without any load, for example crunches with 0 kg. */
    fun e1rm(exercise: ExerciseEntity, set: LoggedSet, bodyweightKg: Double?): Double? =
        effectiveLoad(exercise, set.totalKg, bodyweightKg)
            ?.let { OneRepMaxCalculator.e1rm(it, set.reps, set.rir) }
            ?.takeIf { it > 0.0 }

    /** Best e1RM per exercise within the [WINDOW_DAYS] before [asOf], strongest ratio first. */
    fun exerciseStrengths(
        sets: List<LoggedSet>,
        exercises: Map<Long, ExerciseEntity>,
        bodyweights: BodyweightHistory,
        sex: Sex,
        asOf: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ExerciseStrength> {
        val from = asOf.minusDays(WINDOW_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
        val until = asOf.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val currentBodyweight = bodyweights.at(asOf.toEpochDay())
        return sets
            .filter { it.type != SetType.WARMUP && it.startedAt in from until until }
            .groupBy { it.exerciseId }
            .mapNotNull { (id, logged) ->
                val exercise = exercises[id] ?: return@mapNotNull null
                val perSession = logged.sortedBy { it.startedAt }.groupBy { it.sessionId }.values.mapNotNull { session ->
                    session.mapNotNull { set ->
                        val day = Instant.ofEpochMilli(set.startedAt).atZone(zone).toLocalDate().toEpochDay()
                        e1rm(exercise, set, bodyweights.at(day))
                    }.maxOrNull()
                }
                val best = perSession.maxOrNull() ?: return@mapNotNull null
                val ratio = currentBodyweight?.let { best / it }
                val score = ratio?.let {
                    val comparable = StrengthKind.of(exercise).normalise(it, exercise.strengthFactor)
                    StrengthStandards.score(comparable, exercise.movementPattern, sex)
                }
                val progress = if (perSession.size > 1) (perSession.last() / perSession.first() - 1) * 100 else null
                ExerciseStrength(exercise, best, ratio, score, progress)
            }
            .sortedWith(compareByDescending<ExerciseStrength> { it.score ?: -1.0 }.thenByDescending { it.e1rmKg })
    }

    fun patternStrengths(strengths: List<ExerciseStrength>): List<PatternStrength> =
        MovementPattern.entries.filter { it.isMajor }.map { pattern ->
            PatternStrength(
                pattern,
                strengths.filter { it.exercise.movementPattern == pattern && it.score != null }.maxByOrNull { it.score!! },
            )
        }

    /** Mean score of all trained major patterns. */
    fun index(patterns: List<PatternStrength>): Double? =
        patterns.mapNotNull { it.best?.score }.takeIf { it.isNotEmpty() }?.average()

    /** Index at the end of each of the last [weeks] weeks; weeks without any data are skipped. */
    fun indexTrend(
        sets: List<LoggedSet>,
        exercises: Map<Long, ExerciseEntity>,
        bodyweights: BodyweightHistory,
        sex: Sex,
        today: LocalDate,
        weeks: Int = 12,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<IndexPoint> = (weeks - 1 downTo 0).mapNotNull { back ->
        val date = today.minusWeeks(back.toLong())
        index(patternStrengths(exerciseStrengths(sets, exercises, bodyweights, sex, date, zone)))
            ?.let { IndexPoint(date, it) }
    }
}
