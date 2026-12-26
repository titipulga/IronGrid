package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.ExecutionCategory
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.ExecutionOption.DECLINE
import com.irongrid.app.data.model.ExecutionOption.FLAT
import com.irongrid.app.data.model.ExecutionOption.GRIP_CLOSE
import com.irongrid.app.data.model.ExecutionOption.GRIP_NORMAL
import com.irongrid.app.data.model.ExecutionOption.GRIP_WIDE
import com.irongrid.app.data.model.ExecutionOption.INCLINE
import com.irongrid.app.data.model.ExecutionOption.KNEE_BENT
import com.irongrid.app.data.model.ExecutionOption.KNEE_STRAIGHT
import com.irongrid.app.data.model.ExecutionOption.NEUTRAL_GRIP
import com.irongrid.app.data.model.ExecutionOption.OVERHAND
import com.irongrid.app.data.model.ExecutionOption.STANCE_CLOSE
import com.irongrid.app.data.model.ExecutionOption.STANCE_NORMAL
import com.irongrid.app.data.model.ExecutionOption.STANCE_WIDE
import com.irongrid.app.data.model.ExecutionOption.TOES_IN
import com.irongrid.app.data.model.ExecutionOption.TOES_NEUTRAL
import com.irongrid.app.data.model.ExecutionOption.TOES_OUT
import com.irongrid.app.data.model.ExecutionOption.UNDERHAND
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.SubMuscle.ADDUCTORS
import com.irongrid.app.data.model.SubMuscle.BICEPS_LONG
import com.irongrid.app.data.model.SubMuscle.BICEPS_SHORT
import com.irongrid.app.data.model.SubMuscle.BRACHIALIS
import com.irongrid.app.data.model.SubMuscle.CALF_INNER
import com.irongrid.app.data.model.SubMuscle.CALF_OUTER
import com.irongrid.app.data.model.SubMuscle.FOREARM_EXTENSORS
import com.irongrid.app.data.model.SubMuscle.FOREARM_FLEXORS
import com.irongrid.app.data.model.SubMuscle.FRONT_DELT
import com.irongrid.app.data.model.SubMuscle.GLUTE_MAX
import com.irongrid.app.data.model.SubMuscle.GLUTE_MED
import com.irongrid.app.data.model.SubMuscle.HAMSTRINGS_INNER
import com.irongrid.app.data.model.SubMuscle.HAMSTRINGS_OUTER
import com.irongrid.app.data.model.SubMuscle.LATS
import com.irongrid.app.data.model.SubMuscle.LOWER_BACK
import com.irongrid.app.data.model.SubMuscle.LOWER_CHEST
import com.irongrid.app.data.model.SubMuscle.LOWER_TRAP
import com.irongrid.app.data.model.SubMuscle.MID_CHEST
import com.irongrid.app.data.model.SubMuscle.MID_TRAP
import com.irongrid.app.data.model.SubMuscle.REAR_DELT
import com.irongrid.app.data.model.SubMuscle.RECTUS_FEMORIS
import com.irongrid.app.data.model.SubMuscle.RHOMBOIDS
import com.irongrid.app.data.model.SubMuscle.SIDE_DELT
import com.irongrid.app.data.model.SubMuscle.SOLEUS
import com.irongrid.app.data.model.SubMuscle.TERES_MAJOR
import com.irongrid.app.data.model.SubMuscle.TRICEPS_LATERAL
import com.irongrid.app.data.model.SubMuscle.TRICEPS_LONG
import com.irongrid.app.data.model.SubMuscle.TRICEPS_MEDIAL
import com.irongrid.app.data.model.SubMuscle.UPPER_CHEST
import com.irongrid.app.data.model.SubMuscle.UPPER_TRAP
import com.irongrid.app.data.model.SubMuscle.VASTUS_LATERALIS
import com.irongrid.app.data.model.SubMuscle.VASTUS_MEDIALIS
import com.irongrid.app.data.seed.MovementKind
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.data.seed.SubMuscleWeights

/** A category that makes sense for an exercise, with the option that applies while nothing is chosen. */
data class ExecutionChoice(
    val category: ExecutionCategory,
    val options: List<ExecutionOption>,
    val usual: ExecutionOption,
    private val curlAngles: Boolean = false,
) {
    /** For curls the bench decides where the upper arm is, so "Flach" and "Negativ" would be misleading. */
    fun label(option: ExecutionOption): String = when {
        !curlAngles -> option.label
        option == FLAT -> "Aufrecht"
        option == DECLINE -> "Scott"
        else -> option.label
    }

    /** Understandable without the name of the category. */
    fun shortLabel(option: ExecutionOption): String = if (curlAngles) label(option) else option.shortLabel
}

/**
 * Shifts the sub-muscle weights with grip, stance and angle.
 *
 * Every option has an additive effect relative to the neutral execution. What counts is the
 * difference to the usual execution of the exercise, so choosing "Schräg" for an incline press
 * changes nothing. The shifts are bounded: a region keeps at least [MIN_SHARE] of its weight and
 * nothing ever counts more than a full set.
 */
object ExecutionEngine {
    private const val MIN_SHARE = 0.6

    /** Bent knees slacken the gastrocnemius, the one case with a really large effect. */
    private const val MIN_SHARE_KNEE = 0.25

    /** Smallest change of the relative share that is worth mentioning. */
    private const val NOTICEABLE = 0.015

    private val pressAngles = mapOf(
        INCLINE to mapOf(UPPER_CHEST to 0.6, MID_CHEST to -0.4, LOWER_CHEST to -0.3, FRONT_DELT to 0.15),
        DECLINE to mapOf(LOWER_CHEST to 0.5, MID_CHEST to -0.2, UPPER_CHEST to -0.2, FRONT_DELT to -0.15),
    )
    private val pressWidths = mapOf(
        GRIP_CLOSE to mapOf(
            TRICEPS_LATERAL to 0.15, TRICEPS_MEDIAL to 0.15, TRICEPS_LONG to 0.1, UPPER_CHEST to 0.05, MID_CHEST to -0.2, LOWER_CHEST to -0.15,
        ),
        GRIP_WIDE to mapOf(MID_CHEST to 0.1, LOWER_CHEST to 0.1, TRICEPS_LATERAL to -0.2, TRICEPS_MEDIAL to -0.2, TRICEPS_LONG to -0.1),
    )
    private val squatStances = mapOf(
        STANCE_CLOSE to mapOf(VASTUS_LATERALIS to 0.1, RECTUS_FEMORIS to 0.1, VASTUS_MEDIALIS to -0.1, ADDUCTORS to -0.2, GLUTE_MAX to -0.1),
        STANCE_WIDE to mapOf(ADDUCTORS to 0.25, GLUTE_MAX to 0.1, GLUTE_MED to 0.1, VASTUS_LATERALIS to -0.15, RECTUS_FEMORIS to -0.1),
    )

    private val effects: Map<MovementKind, Map<ExecutionOption, SubMuscleWeights>> = mapOf(
        MovementKind.CHEST_PRESS to pressAngles + pressWidths,
        MovementKind.CHEST_FLY to pressAngles,
        MovementKind.DIP to pressWidths,
        MovementKind.PUSH_UP to pressWidths,
        MovementKind.SHOULDER_PRESS to mapOf(
            GRIP_CLOSE to mapOf(TRICEPS_LATERAL to 0.15, TRICEPS_MEDIAL to 0.15, TRICEPS_LONG to 0.1, SIDE_DELT to -0.15),
            GRIP_WIDE to mapOf(SIDE_DELT to 0.2, TRICEPS_LATERAL to -0.15, TRICEPS_MEDIAL to -0.15, TRICEPS_LONG to -0.1),
        ),
        MovementKind.REVERSE_FLY to mapOf(NEUTRAL_GRIP to mapOf(REAR_DELT to 0.1, MID_TRAP to -0.1, RHOMBOIDS to -0.1)),
        MovementKind.ROW to mapOf(
            GRIP_CLOSE to mapOf(LATS to 0.1, TERES_MAJOR to 0.2, MID_TRAP to -0.2, RHOMBOIDS to -0.15, REAR_DELT to -0.15),
            GRIP_WIDE to mapOf(REAR_DELT to 0.2, MID_TRAP to 0.15, RHOMBOIDS to 0.1, LOWER_TRAP to 0.05, LATS to -0.25, TERES_MAJOR to -0.15),
            OVERHAND to mapOf(MID_TRAP to 0.1, REAR_DELT to 0.1, RHOMBOIDS to 0.1, LATS to -0.1, BICEPS_LONG to -0.1, BICEPS_SHORT to -0.1),
            UNDERHAND to mapOf(LATS to 0.1, BICEPS_LONG to 0.15, BICEPS_SHORT to 0.2, MID_TRAP to -0.15, REAR_DELT to -0.15, BRACHIALIS to -0.1),
        ),
        MovementKind.PULLDOWN to mapOf(
            GRIP_CLOSE to mapOf(BICEPS_LONG to 0.1, BICEPS_SHORT to 0.1, BRACHIALIS to 0.1, TERES_MAJOR to -0.15, MID_TRAP to -0.1),
            GRIP_WIDE to mapOf(TERES_MAJOR to 0.15, MID_TRAP to 0.1, BICEPS_LONG to -0.1, BICEPS_SHORT to -0.15, BRACHIALIS to -0.15),
            NEUTRAL_GRIP to mapOf(BRACHIALIS to 0.2, BICEPS_LONG to 0.05, MID_TRAP to -0.1, RHOMBOIDS to -0.05),
            UNDERHAND to mapOf(BICEPS_SHORT to 0.2, BICEPS_LONG to 0.2, BRACHIALIS to -0.15, MID_TRAP to -0.1, TERES_MAJOR to -0.1),
        ),
        MovementKind.CURL to mapOf(
            NEUTRAL_GRIP to mapOf(BRACHIALIS to 0.4, FOREARM_EXTENSORS to 0.4, BICEPS_SHORT to -0.3, BICEPS_LONG to -0.1, FOREARM_FLEXORS to -0.1),
            OVERHAND to mapOf(BRACHIALIS to 0.4, FOREARM_EXTENSORS to 0.5, BICEPS_SHORT to -0.4, BICEPS_LONG to -0.35, FOREARM_FLEXORS to -0.1),
            GRIP_CLOSE to mapOf(BICEPS_LONG to 0.1, BICEPS_SHORT to -0.15),
            GRIP_WIDE to mapOf(BICEPS_SHORT to 0.1, BICEPS_LONG to -0.2),
            INCLINE to mapOf(BICEPS_LONG to 0.2, BICEPS_SHORT to -0.25),
            DECLINE to mapOf(BICEPS_SHORT to 0.05, BRACHIALIS to 0.15, BICEPS_LONG to -0.25),
        ),
        MovementKind.TRICEPS_PUSHDOWN to mapOf(
            NEUTRAL_GRIP to mapOf(TRICEPS_LONG to 0.1, TRICEPS_MEDIAL to -0.1),
            UNDERHAND to mapOf(TRICEPS_MEDIAL to 0.2, TRICEPS_LATERAL to -0.25),
        ),
        MovementKind.SHRUG to mapOf(GRIP_WIDE to mapOf(MID_TRAP to 0.3, UPPER_TRAP to -0.15)),
        MovementKind.SQUAT to squatStances + mapOf(
            TOES_OUT to mapOf(VASTUS_MEDIALIS to 0.1, ADDUCTORS to 0.1, VASTUS_LATERALIS to -0.15),
            TOES_IN to mapOf(VASTUS_LATERALIS to 0.1, VASTUS_MEDIALIS to -0.15, ADDUCTORS to -0.1),
        ),
        MovementKind.LEG_EXTENSION to mapOf(
            TOES_OUT to mapOf(VASTUS_MEDIALIS to 0.1, VASTUS_LATERALIS to -0.15),
            TOES_IN to mapOf(VASTUS_LATERALIS to 0.1, VASTUS_MEDIALIS to -0.15),
        ),
        MovementKind.LEG_CURL to mapOf(
            TOES_OUT to mapOf(HAMSTRINGS_OUTER to 0.1, HAMSTRINGS_INNER to -0.25),
            TOES_IN to mapOf(HAMSTRINGS_INNER to 0.1, HAMSTRINGS_OUTER to -0.25),
        ),
        MovementKind.DEADLIFT to mapOf(
            STANCE_WIDE to mapOf(
                ADDUCTORS to 0.4, VASTUS_LATERALIS to 0.1, VASTUS_MEDIALIS to 0.15, LOWER_BACK to -0.25, HAMSTRINGS_INNER to -0.1, HAMSTRINGS_OUTER to -0.1,
            ),
        ),
        MovementKind.HIP_THRUST to mapOf(
            STANCE_WIDE to mapOf(GLUTE_MED to 0.2, ADDUCTORS to 0.2, HAMSTRINGS_OUTER to -0.1, HAMSTRINGS_INNER to -0.1),
            TOES_OUT to mapOf(GLUTE_MED to 0.15, HAMSTRINGS_INNER to -0.1),
        ),
        MovementKind.CALF_RAISE to mapOf(
            // About 60/40 between the two heads, more is not supported by studies.
            TOES_OUT to mapOf(CALF_OUTER to -0.33),
            TOES_IN to mapOf(CALF_INNER to -0.33),
            KNEE_BENT to mapOf(SOLEUS to 0.7, CALF_INNER to -0.75, CALF_OUTER to -0.75),
        ),
    )

    private val widths = listOf(GRIP_CLOSE, GRIP_NORMAL, GRIP_WIDE)
    private val grips = listOf(OVERHAND, NEUTRAL_GRIP, UNDERHAND)
    private val angles = listOf(FLAT, INCLINE, DECLINE)
    private val stances = listOf(STANCE_CLOSE, STANCE_NORMAL, STANCE_WIDE)
    private val toes = listOf(TOES_NEUTRAL, TOES_OUT, TOES_IN)
    private val knees = listOf(KNEE_STRAIGHT, KNEE_BENT)

    /** Words that already pin down an option: nobody sets an incline machine to flat. */
    private val fixedAngle = listOf("schräg", "incline", "negativ", "decline", "von unten", "von oben", "scott", "preacher", "larry")
    private val fixedKnee = listOf("sitzend", "stehend", "seated", "standing")

    private val curlAngleTypes = setOf(MovementKind.CURL)

    /** The categories that make sense for an exercise, empty for exercises without any. */
    fun choices(exercise: ExerciseEntity): List<ExecutionChoice> {
        val kind = MuscleProfiles.kind(exercise)
        val name = exercise.name.lowercase()
        val sharedHandle = MuscleProfiles.hasSharedHandle(exercise)
        val angleFree = fixedAngle.none { it in name }
        val options: List<List<ExecutionOption>> = when (kind) {
            MovementKind.CHEST_PRESS -> listOf(widths.takeIf { sharedHandle }, angles.takeIf { angleFree }).mapNotNull { it }
            MovementKind.CHEST_FLY -> listOf(angles).filter { angleFree }
            MovementKind.DIP, MovementKind.PUSH_UP -> listOf(widths)
            MovementKind.SHOULDER_PRESS -> listOf(widths).filter { sharedHandle }
            MovementKind.REVERSE_FLY -> listOf(listOf(OVERHAND, NEUTRAL_GRIP))
            MovementKind.ROW -> listOf(grips, widths.takeIf { sharedHandle }).mapNotNull { it }
            MovementKind.PULLDOWN -> listOf(grips, widths)
            MovementKind.CURL -> listOf(grips, widths.takeIf { sharedHandle }, angles.takeIf { angleFree && !sharedHandle }).mapNotNull { it }
            MovementKind.TRICEPS_PUSHDOWN -> listOf(grips)
            MovementKind.SHRUG -> listOf(listOf(GRIP_NORMAL, GRIP_WIDE)).filter { sharedHandle }
            MovementKind.SQUAT -> listOf(stances, toes)
            MovementKind.LEG_EXTENSION, MovementKind.LEG_CURL -> listOf(toes)
            MovementKind.DEADLIFT -> listOf(listOf(STANCE_NORMAL, STANCE_WIDE))
            MovementKind.HIP_THRUST -> listOf(listOf(STANCE_NORMAL, STANCE_WIDE), listOf(TOES_NEUTRAL, TOES_OUT))
            MovementKind.CALF_RAISE -> listOf(toes, knees.takeIf { fixedKnee.none { it in name } }).mapNotNull { it }
            MovementKind.OTHER -> emptyList()
        }
        val usual = MuscleProfiles.usualExecution(exercise)
        return options.map { list ->
            val category = list.first().category
            ExecutionChoice(category, list, usual[category] ?: list.first(), curlAngles = kind in curlAngleTypes)
        }
    }

    /** "Neutral", "Eng". Options that the exercise no longer offers keep their general name. */
    fun tags(exercise: ExerciseEntity, execution: ExecutionConfig?): List<String> {
        if (execution == null || execution.isEmpty) return emptyList()
        val choices = choices(exercise).associateBy { it.category }
        return execution.options.map { choices[it.category]?.shortLabel(it) ?: it.shortLabel }
    }

    /** Weights of the exercise when it is performed with [execution]. */
    fun weights(exercise: ExerciseEntity, execution: ExecutionConfig?): SubMuscleWeights {
        val base = MuscleProfiles.weights(exercise)
        if (execution == null || execution.isEmpty) return base
        val effects = effects[MuscleProfiles.kind(exercise)] ?: return base
        val usual = MuscleProfiles.usualExecution(exercise)
        val changes = execution.options.mapNotNull { chosen ->
            val before = usual[chosen.category] ?: return@mapNotNull null
            if (chosen == before) null else before to chosen
        }
        if (changes.isEmpty()) return base
        val minShare = if (changes.any { it.second.category == ExecutionCategory.KNEE }) MIN_SHARE_KNEE else MIN_SHARE
        val delta = mutableMapOf<SubMuscle, Double>()
        changes.forEach { (before, chosen) ->
            effects[chosen]?.forEach { (muscle, value) -> delta.merge(muscle, value, Double::plus) }
            effects[before]?.forEach { (muscle, value) -> delta.merge(muscle, -value, Double::plus) }
        }
        return (base.keys + delta.keys).associateWith { muscle ->
            val weight = base[muscle] ?: 0.0
            MuscleProfiles.round((weight + (delta[muscle] ?: 0.0)).coerceIn(weight * minShare, 1.0))
        }.filterValues { it > 0.0 }.toSortedMap()
    }

    /** Regions that gain the most relative weight compared with the usual execution, strongest first. */
    fun focusShift(exercise: ExerciseEntity, execution: ExecutionConfig?, limit: Int = 3): List<SubMuscle> {
        val before = shares(MuscleProfiles.weights(exercise))
        val after = shares(weights(exercise, execution))
        return after.mapValues { (muscle, share) -> share - (before[muscle] ?: 0.0) }
            .filterValues { it >= NOTICEABLE }
            .entries.sortedByDescending { it.value }
            .take(limit).map { it.key }
    }

    private fun shares(weights: SubMuscleWeights): SubMuscleWeights {
        val total = weights.values.sum()
        return if (total <= 0) emptyMap() else weights.mapValues { it.value / total }
    }
}
