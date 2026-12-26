package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.data.seed.SubMuscleWeights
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
    val effectiveSets: Double,
) {
    /** Average over all sets, they differ if the execution was changed in between. */
    val factor: Double get() = effectiveSets / sets
}

/** Weekly sets of one region, whatever its level of detail. */
sealed interface RegionVolume {
    val label: String
    val sets: Double
    val landmarks: VolumeLandmarks
    val contributions: List<Contribution>

    val zone: VolumeZone get() = VolumeZone.of(sets, landmarks)

    /** 1.0 inside the optimal range, proportional below, slowly decreasing above. */
    val balance: Double
        get() = when {
            sets < landmarks.optimalMin -> sets / landmarks.optimalMin
            sets <= landmarks.optimalMax -> 1.0
            else -> (1.0 - (sets - landmarks.optimalMax) / landmarks.optimalMax).coerceAtLeast(0.5)
        }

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
}

data class MuscleVolume(
    val muscle: MuscleGroup,
    override val sets: Double,
    override val landmarks: VolumeLandmarks,
    override val contributions: List<Contribution>,
) : RegionVolume {
    override val label: String get() = muscle.label
}

/** A sub-region is measured against the targets of its group. */
data class SubMuscleVolume(
    val muscle: SubMuscle,
    override val sets: Double,
    override val landmarks: VolumeLandmarks,
    override val contributions: List<Contribution>,
) : RegionVolume {
    override val label: String get() = muscle.label
}

/** How the work of a family is spread over its sub-regions. */
data class FamilyVolume(
    val family: MuscleFamily,
    /** Every set counts once with its strongest region, so the sum is not inflated. */
    val sets: Double,
    val muscles: List<SubMuscleVolume>,
) {
    /** Whole percentages that add up to 100, empty without any sets. */
    val shares: List<Pair<SubMuscle, Int>>
        get() {
            val total = muscles.sumOf { it.sets }
            if (total <= 0) return emptyList()
            val exact = muscles.map { it.sets / total * 100 }
            val result = exact.map { it.toInt() }.toIntArray()
            exact.indices.sortedByDescending { exact[it] - result[it] }.take(100 - result.sum()).forEach { result[it]++ }
            return muscles.mapIndexed { index, volume -> volume.muscle to result[index] }
        }
}

data class WeeklyVolume(
    val muscles: Map<MuscleGroup, MuscleVolume>,
    /** Number of performed working and drop sets, each counted once. */
    val workingSets: Int,
    val subMuscles: Map<SubMuscle, SubMuscleVolume>,
    val families: Map<MuscleFamily, FamilyVolume>,
) {
    val trainedMuscles: Int get() = muscles.values.count { it.sets > 0 }
    val trainedSubMuscles: Int get() = subMuscles.values.count { it.sets > 0 }

    /** 0–100: how close all muscle groups are to their optimal range on average. */
    val balanceScore: Int get() = (muscles.values.map { it.balance }.average() * 100).roundToInt()
}

/**
 * Adds up the weekly sets.
 *
 * Every exercise spreads a set over sub-regions with a weight between 0 and 1. A group, and a family
 * of regions, counts a set with the weight of its strongest region. An incline press is therefore one
 * set for the chest, however many parts of it are involved.
 */
object VolumeCalculator {
    fun weekly(
        sets: List<LoggedSet>,
        exercises: Map<Long, ExerciseEntity>,
        settings: AppSettings,
    ): WeeklyVolume {
        val effective = sets.filter { it.type != SetType.WARMUP && it.reps > 0 }
        val groups = Tally<MuscleGroup>()
        val regions = Tally<SubMuscle>()
        val families = mutableMapOf<MuscleFamily, Double>()
        effective.groupBy { it.exerciseId }.forEach { (exerciseId, logged) ->
            val exercise = exercises[exerciseId] ?: return@forEach
            logged.groupingBy { it.executionConfig }.eachCount().forEach { (execution, count) ->
                val weights = countedWeights(exercise, execution, settings.secondarySetWeight)
                weights.forEach { (muscle, weight) -> regions.add(muscle, exercise, count, weight) }
                MuscleProfiles.groupLevels(weights).forEach { (group, weight) -> groups.add(group, exercise, count, weight) }
                weights.entries.groupBy({ MuscleFamily.of(it.key) }, { it.value })
                    .forEach { (family, values) -> families.merge(family, count * values.max(), Double::plus) }
            }
        }
        val muscles = MuscleGroup.entries.associateWith { group ->
            val parts = groups.of(group)
            MuscleVolume(group, total(parts), settings.landmarksFor(group), parts)
        }
        val subMuscles = SubMuscle.entries.associateWith { muscle ->
            val parts = regions.of(muscle)
            SubMuscleVolume(muscle, total(parts), settings.landmarksFor(muscle), parts)
        }
        return WeeklyVolume(
            muscles,
            effective.size,
            subMuscles,
            MuscleFamily.entries.associateWith { family ->
                FamilyVolume(family, MuscleProfiles.round(families[family] ?: 0.0), family.muscles.map(subMuscles::getValue))
            },
        )
    }

    /** Weights including the user's factor for secondary muscles. */
    private fun countedWeights(exercise: ExerciseEntity, execution: ExecutionConfig?, secondaryFactor: Double): SubMuscleWeights {
        val levels = MuscleProfiles.groupLevels(MuscleProfiles.weights(exercise))
        val scale = secondaryFactor / MuscleProfiles.SECONDARY
        return ExecutionEngine.weights(exercise, execution).mapValues { (muscle, weight) ->
            val level = muscle.parent?.let { levels[it] ?: 0.0 } ?: weight
            if (MuscleProfiles.isPrimary(level)) weight else MuscleProfiles.round((weight * scale).coerceAtMost(1.0))
        }.filterValues { it > 0 }
    }

    private fun total(parts: List<Contribution>): Double = MuscleProfiles.round(parts.sumOf { it.effectiveSets })

    private class Tally<T> {
        private val entries = mutableMapOf<T, MutableMap<Long, Contribution>>()

        fun add(key: T, exercise: ExerciseEntity, sets: Int, weight: Double) {
            entries.getOrPut(key) { mutableMapOf() }.merge(
                exercise.id,
                Contribution(exercise.id, exercise.name, sets, sets * weight),
            ) { a, b -> a.copy(sets = a.sets + b.sets, effectiveSets = a.effectiveSets + b.effectiveSets) }
        }

        fun of(key: T): List<Contribution> = entries[key]?.values.orEmpty().sortedByDescending { it.effectiveSets }
    }
}
