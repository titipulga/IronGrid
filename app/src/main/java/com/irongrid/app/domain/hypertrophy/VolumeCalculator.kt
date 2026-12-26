package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.domain.Format
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class VolumeZone(val label: String) {
    UNTRAINED("Untrainiert"),
    LOW("Untervolumen / Erhalt"),
    MODERATE("Ausbaufähig"),
    OPTIMAL("Optimal"),
    HIGH("Sehr hoch");

    /** Weekly sets that fall into this zone, for example "3–4,5". Sets count in halves. */
    fun range(landmarks: VolumeLandmarks): String {
        fun span(from: Double, to: Double) = if (to <= from) Format.sets(from) else "${Format.sets(from)}–${Format.sets(to)}"
        return when (this) {
            UNTRAINED -> "0"
            LOW -> span(HALF_SET, landmarks.mev - HALF_SET)
            MODERATE -> span(landmarks.mev, landmarks.optimalMin - HALF_SET)
            OPTIMAL -> span(landmarks.optimalMin, landmarks.optimalMax)
            HIGH -> "> ${Format.sets(landmarks.optimalMax)}"
        }
    }

    companion object {
        private const val HALF_SET = 0.5

        fun of(sets: Double, landmarks: VolumeLandmarks): VolumeZone = when {
            sets <= 0.0 -> UNTRAINED
            sets < landmarks.mev -> LOW
            sets < landmarks.optimalMin -> MODERATE
            sets <= landmarks.optimalMax -> OPTIMAL
            else -> HIGH
        }
    }
}

data class Contribution(
    val exerciseId: Long,
    val exerciseName: String,
    val sets: Int,
    val factor: Double,
) {
    val effectiveSets: Double get() = sets * factor
}

data class MuscleVolume(
    val muscle: MuscleGroup,
    val sets: Double,
    val landmarks: VolumeLandmarks,
    val contributions: List<Contribution>,
) {
    val zone: VolumeZone get() = VolumeZone.of(sets, landmarks)

    val recommendation: String
        get() = when (zone) {
            VolumeZone.UNTRAINED -> "Noch nicht trainiert – ~${missingSets()} Sätze bis zum optimalen Bereich"
            VolumeZone.LOW, VolumeZone.MODERATE ->
                if (missingSets() == 1) "Noch ~1 Satz bis zum optimalen Bereich"
                else "Noch ~${missingSets()} Sätze bis zum optimalen Bereich"
            VolumeZone.OPTIMAL -> "Im optimalen Hypertrophie-Bereich"
            VolumeZone.HIGH -> "Hohes Volumen – Regeneration im Blick behalten"
        }

    private fun missingSets(): Int = ceil(landmarks.optimalMin - sets).toInt()

    /** 1.0 inside the optimal range, proportional below, slowly decreasing above. */
    internal val balance: Double
        get() = when {
            sets < landmarks.optimalMin -> sets / landmarks.optimalMin
            sets <= landmarks.optimalMax -> 1.0
            else -> (1.0 - (sets - landmarks.optimalMax) / landmarks.optimalMax).coerceAtLeast(0.5)
        }
}

data class WeeklyVolume(
    val muscles: Map<MuscleGroup, MuscleVolume>,
    /** Number of performed working and drop sets, each counted once. */
    val workingSets: Int,
) {
    val trainedMuscles: Int get() = muscles.values.count { it.sets > 0 }

    /** 0–100: how close all muscle groups are to their optimal range on average. */
    val balanceScore: Int get() = (muscles.values.map { it.balance }.average() * 100).roundToInt()
}

object VolumeCalculator {
    private const val PRIMARY_FACTOR = 1.0

    fun weekly(
        sets: List<LoggedSet>,
        exercises: Map<Long, ExerciseEntity>,
        settings: AppSettings,
    ): WeeklyVolume {
        val effective = sets.filter { it.type != SetType.WARMUP && it.reps > 0 }
        val contributions = mutableMapOf<MuscleGroup, MutableList<Contribution>>()
        effective.groupingBy { it.exerciseId }.eachCount().forEach { (exerciseId, count) ->
            val exercise = exercises[exerciseId] ?: return@forEach
            fun add(muscle: MuscleGroup, factor: Double) {
                contributions.getOrPut(muscle) { mutableListOf() } +=
                    Contribution(exerciseId, exercise.name, count, factor)
            }
            exercise.primaryMuscles.distinct().forEach { add(it, PRIMARY_FACTOR) }
            if (settings.secondarySetWeight > 0.0) {
                (exercise.secondaryMuscles.toSet() - exercise.primaryMuscles.toSet())
                    .forEach { add(it, settings.secondarySetWeight) }
            }
        }
        val muscles = MuscleGroup.entries.associateWith { muscle ->
            val parts = contributions[muscle].orEmpty().sortedByDescending { it.effectiveSets }
            MuscleVolume(muscle, parts.sumOf { it.effectiveSets }, settings.landmarksFor(muscle), parts)
        }
        return WeeklyVolume(muscles, effective.size)
    }
}
