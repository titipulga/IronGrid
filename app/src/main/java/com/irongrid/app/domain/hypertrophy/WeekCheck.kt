package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.domain.Format
import kotlin.math.roundToInt

/** A region without enough work, or a whole family that was not trained at all. */
data class Gap(
    val label: String,
    val muscles: List<SubMuscle>,
    val sets: Double,
    val zone: VolumeZone,
    val suggestions: List<Suggestion>,
) {
    val isWholeFamily: Boolean get() = muscles.size > 1
}

data class HoldUsage(val sets: Int, val averageSeconds: Double)

/** How hard and how the sets were done. */
data class IntensityCheck(
    /** Sets per RIR 0, 1, 2 and 3+. */
    val byRir: Map<Int, Int>,
    val withoutRir: Int,
    val comment: String?,
    /** Only filled if pauses were logged. */
    val stretch: HoldUsage?,
    val contraction: HoldUsage?,
    /** Sets with a grip, stance or angle of their own. */
    val withExecution: Int,
)

data class WeekCheck(
    val volume: WeeklyVolume,
    val preset: VolumePreset,
    /** Muscle groups per zone. */
    val zones: Map<VolumeZone, Int>,
    /** Families in which every region gets enough work, best first. */
    val balanced: List<MuscleFamily>,
    /** Single regions first, then families that were not trained at all. */
    val gaps: List<Gap>,
    val hints: List<String>,
    val intensity: IntensityCheck,
) {
    val hasSets: Boolean get() = volume.workingSets > 0

    /** Groups inside the optimal range. Above it is not on target either. */
    val onTarget: Int get() = zones[VolumeZone.OPTIMAL] ?: 0
}

/** Looks through a week on demand. It only describes what was logged, nothing here ever notifies. */
object WeekChecker {
    /** A family counts as balanced from here on. */
    private const val BALANCED = 0.7

    /** A region that gets less than this part of its strongest neighbour is neglected. */
    private const val NEGLECTED = 0.3

    /** An exercise targets a region from this weight on, below it only assists. */
    private const val TARGETED = 0.75
    private const val MAX_HINTS = 4

    /** Small or mostly stabilising regions, their gaps are less urgent. */
    private val minor = setOf(
        SubMuscle.TERES_MAJOR, SubMuscle.LOWER_TRAP, SubMuscle.UPPER_TRAP, SubMuscle.FOREARM_FLEXORS, SubMuscle.FOREARM_EXTENSORS,
        SubMuscle.GLUTE_MED, SubMuscle.ABDUCTORS, SubMuscle.ADDUCTORS, SubMuscle.TRICEPS_MEDIAL, SubMuscle.OBLIQUES,
    )

    /** Families whose parts do the same job, so a comparison means something. */
    private val comparable = listOf(
        MuscleFamily.CHEST, MuscleFamily.SHOULDERS, MuscleFamily.TRICEPS, MuscleFamily.BICEPS, MuscleFamily.QUADS,
        MuscleFamily.HAMSTRINGS, MuscleFamily.CALVES, MuscleFamily.ABS,
    )

    fun check(sets: List<LoggedSet>, exercises: Map<Long, ExerciseEntity>, settings: AppSettings): WeekCheck {
        val volume = VolumeCalculator.weekly(sets, exercises, settings)
        val working = sets.filter { it.type != SetType.WARMUP && it.reps > 0 }
        return WeekCheck(
            volume = volume,
            preset = settings.volumePreset,
            zones = volume.muscles.values.groupingBy { it.zone }.eachCount(),
            balanced = balanced(volume),
            gaps = if (working.isEmpty()) emptyList() else gaps(volume, exercises, working),
            hints = hints(volume, exercises, working, settings).take(MAX_HINTS),
            intensity = intensity(working, settings),
        )
    }

    private fun balanced(volume: WeeklyVolume): List<MuscleFamily> = volume.families.values
        .map { family -> family.family to family.muscles.minOf { it.balance } * 0.5 + family.muscles.map { it.balance }.average() * 0.5 }
        .filter { it.second >= BALANCED }
        .sortedByDescending { it.second }
        .take(3).map { it.first }

    private fun gaps(volume: WeeklyVolume, exercises: Map<Long, ExerciseEntity>, working: List<LoggedSet>): List<Gap> {
        fun suggestions(muscle: SubMuscle) = GapFinder.suggestions(muscle, exercises.values, working)
        val (untrained, trained) = volume.families.values.partition { it.sets <= 0 }
        val regions = trained.flatMap { it.muscles }
            .filter { it.zone == VolumeZone.UNTRAINED || it.zone == VolumeZone.LOW }
            .sortedByDescending { (1 - it.sets / it.landmarks.mev) * (if (it.muscle in minor) 0.6 else 1.0) }
            .map { Gap(it.muscle.label, listOf(it.muscle), it.sets, it.zone, suggestions(it.muscle)) }
        val families = untrained.map { family ->
            val muscles = family.muscles.map { it.muscle }
            // One suggestion per region covers the family better than several for the first one.
            Gap(
                if (muscles.size == 1) muscles.single().label else family.family.label,
                muscles,
                0.0,
                VolumeZone.UNTRAINED,
                if (muscles.size == 1) suggestions(muscles.single())
                else muscles.mapNotNull { suggestions(it).firstOrNull() }.distinctBy { it.exerciseId },
            )
        }
        return regions + families
    }

    /** Regions that usual exercises only assist, so they easily end up without any exercise of their own. */
    private val needsOwnExercise = setOf(SubMuscle.UPPER_CHEST, SubMuscle.TRICEPS_LONG, SubMuscle.REAR_DELT, SubMuscle.RECTUS_FEMORIS, SubMuscle.SOLEUS)

    private fun isNeglected(weak: SubMuscleVolume, top: SubMuscleVolume, family: FamilyVolume): Boolean = when {
        weak.zone == VolumeZone.OPTIMAL || weak.zone == VolumeZone.HIGH -> false
        weak.sets < top.sets * NEGLECTED -> true
        else -> weak.muscle in needsOwnExercise && family.sets >= weak.landmarks.optimalMin && weak.contributions.none { it.factor >= TARGETED }
    }

    private fun hints(volume: WeeklyVolume, exercises: Map<Long, ExerciseEntity>, working: List<LoggedSet>, settings: AppSettings): List<String> {
        fun sets(value: Double) = Format.sets(value)
        val result = mutableListOf<Pair<Double, String>>()
        comparable.forEach { family ->
            val data = volume.families.getValue(family)
            val top = data.muscles.maxBy { it.sets }
            if (top.sets < top.landmarks.mev) return@forEach
            data.muscles
                .filter { it != top && isNeglected(it, top, data) }
                // A missing exercise is more useful to know than a small share.
                .minByOrNull { it.sets - if (it.muscle in needsOwnExercise) top.sets else 0.0 }
                ?.let { weak -> result += (top.sets - weak.sets) to imbalance(data, top, weak, ::sets) }
        }
        // Lateral raises, flyes and pullovers share a pattern with the lifts, but are neither pressing nor pulling.
        val patterns = working.mapNotNull { exercises[it.exerciseId] }
            .filterNot { MovementDefaults.isIsolation(it) }
            .groupingBy { it.movementPattern }.eachCount()
        val push = (patterns[MovementPattern.HORIZONTAL_PRESS] ?: 0) + (patterns[MovementPattern.VERTICAL_PRESS] ?: 0)
        val pull = (patterns[MovementPattern.HORIZONTAL_PULL] ?: 0) + (patterns[MovementPattern.VERTICAL_PULL] ?: 0)
        if (push >= settings.volumePreset.landmarks.optimalMin && push > pull * 1.5) {
            result += (push - pull) * 0.9 to "Drücken überwiegt: $push Sätze Drücken gegen $pull Sätze Ziehen. Etwas mehr Rudern oder Latzug hält die Schultern im Gleichgewicht."
        }
        val quads = volume.muscles.getValue(MuscleGroup.QUADS)
        val hamstrings = volume.muscles.getValue(MuscleGroup.HAMSTRINGS)
        if (quads.sets >= quads.landmarks.optimalMin && hamstrings.sets < quads.sets * 0.5) {
            result += (quads.sets - hamstrings.sets) * 0.9 to "Beine vorderseitig betont: Quads ${sets(quads.sets)} Sätze, Beinbeuger nur ${sets(hamstrings.sets)}."
        }
        return result.sortedByDescending { it.first }.map { it.second }
    }

    private fun imbalance(family: FamilyVolume, top: SubMuscleVolume, weak: SubMuscleVolume, sets: (Double) -> String): String {
        val total = sets(family.sets)
        val got = if (weak.sets <= 0) "nichts" else "nur ${sets(weak.sets)}"
        return when (weak.muscle) {
            SubMuscle.UPPER_CHEST -> "Viel Drücken ohne Schrägwinkel: Brust $total Sätze, davon bekommt die obere Brust $got."
            SubMuscle.TRICEPS_LONG -> "Trizeps $total Sätze, aber der lange Kopf bekommt $got. Er braucht Arbeit mit dem Arm über Kopf."
            SubMuscle.REAR_DELT -> "Schultern: ${top.muscle.listLabel} ${sets(top.sets)} Sätze, die hintere Schulter bekommt $got."
            SubMuscle.SOLEUS -> "Waden nur mit gestrecktem Knie: Der Soleus bekommt $got. Dafür brauchst du gebeugte Knie."
            SubMuscle.RECTUS_FEMORIS -> "Quads $total Sätze, aber der Rectus Femoris bekommt $got. Pressen und Beugen treffen ihn kaum, der Beinstrecker schon."
            else -> "${family.family.label}: ${top.muscle.listLabel} ${sets(top.sets)} Sätze, ${weak.muscle.listLabel} bekommt $got."
        }
    }

    private fun intensity(working: List<LoggedSet>, settings: AppSettings): IntensityCheck {
        val rated = working.mapNotNull { it.rir }
        val byRir = (0..3).associateWith { step -> rated.count { it.coerceIn(0, 3) == step } }
        fun share(count: Int) = if (rated.isEmpty()) 0.0 else count.toDouble() / rated.size
        val hard = share(byRir.getValue(0) + byRir.getValue(1))
        val failure = share(byRir.getValue(0))
        fun percent(value: Double) = "${(value * 100).roundToInt()} %"
        val asRpe = settings.intensityDisplay == IntensityDisplay.RPE
        val nearFailure = if (asRpe) "ab RPE 9" else "mit höchstens 1 RIR"
        return IntensityCheck(
            byRir = byRir,
            withoutRir = working.size - rated.size,
            comment = when {
                rated.isEmpty() -> null
                settings.volumePreset == VolumePreset.LOW_VOLUME && hard < 0.7 ->
                    "${percent(hard)} der Sätze $nearFailure. Bei wenig Volumen sollten es mehr sein."
                settings.volumePreset == VolumePreset.HIGH_VOLUME && failure > 0.5 ->
                    "${percent(failure)} bis zum Versagen. Bei viel Volumen kostet das unnötig Regeneration."
                share(byRir.getValue(3)) > 0.5 -> "Über die Hälfte der Sätze mit ${Format.intensity(3, asRpe)}. Für Muskelaufbau darf es näher ans Versagen gehen."
                else -> "${percent(hard)} der Sätze $nearFailure. Das passt zu deinem Preset."
            },
            stretch = usage(working.mapNotNull { it.stretchHoldSec }),
            contraction = usage(working.mapNotNull { it.contractionHoldSec }),
            withExecution = working.count { it.executionConfig?.isEmpty == false },
        )
    }

    private fun usage(seconds: List<Int>): HoldUsage? =
        seconds.filter { it > 0 }.takeIf { it.isNotEmpty() }?.let { HoldUsage(it.size, it.average()) }
}
