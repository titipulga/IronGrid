package com.irongrid.app.data.seed

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MovementPattern.HIP_HINGE
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PRESS
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PULL
import com.irongrid.app.data.model.MovementPattern.ISOLATION
import com.irongrid.app.data.model.MovementPattern.QUAD_DOMINANT
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PRESS
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PULL
import com.irongrid.app.data.model.MuscleGroup

/**
 * What usual exercise names say about the movement, so that custom machines show up in the relative
 * strength without any setup. Everything found here is only a default that the user can change.
 */
object MovementDefaults {
    /**
     * The factors are rough estimates of the load relative to the barbell lift of the pattern, see
     * [ExerciseEntity.strengthFactor]. Dumbbells are logged per hand.
     */
    private class Rule(
        val pattern: MovementPattern,
        val keywords: List<String>,
        val machine: Double,
        val barbell: Double = machine,
        val dumbbell: Double = barbell * 0.42,
        val cable: Double = machine,
        val isolation: Boolean = false,
    ) {
        fun factor(equipment: EquipmentType): Double = when (equipment) {
            EquipmentType.PIN_LOADED, EquipmentType.PLATE_LOADED -> machine
            EquipmentType.CABLE -> cable
            EquipmentType.DUMBBELL -> dumbbell
            EquipmentType.BARBELL, EquipmentType.BODYWEIGHT -> barbell
        }
    }

    /** The first match wins, so special names come before general ones. */
    private val rules = listOf(
        Rule(VERTICAL_PRESS, listOf("seitheben", "lateral raise"), 0.7, dumbbell = 0.25, cable = 0.35, isolation = true),
        Rule(
            VERTICAL_PRESS,
            listOf("schulterpresse", "schulterdrücken", "überkopfdrücken", "shoulder press", "overhead press", "military press"),
            1.15,
            barbell = 1.0,
            dumbbell = 0.44,
        ),
        Rule(HORIZONTAL_PULL, listOf("reverse butterfly", "butterfly reverse", "reverse fly", "reverse pec", "rear delt"), 0.7, dumbbell = 0.2, cable = 0.25, isolation = true),
        Rule(HORIZONTAL_PULL, listOf("rudern", "rudermaschine", "ruderzug", "cable row", "seated row", "barbell row", "t-bar row"), 1.05, barbell = 1.0, dumbbell = 0.5),
        Rule(VERTICAL_PULL, listOf("überzug", "überzüge", "pullover", "pull-over"), 0.75, dumbbell = 0.35, cable = 0.4, isolation = true),
        Rule(VERTICAL_PULL, listOf("latzug", "latziehen", "pulldown", "pull-down", "klimmz", "pull-up", "pull up", "pullup", "chin-up", "chin up", "chinup"), 1.0),
        Rule(HIP_HINGE, listOf("beinbeuger", "beinbeugen", "beincurl", "leg curl"), 0.5, isolation = true),
        Rule(HIP_HINGE, listOf("rückenstrecker", "rückenstrecken", "back extension", "hyperextension"), 0.75, isolation = true),
        Rule(HIP_HINGE, listOf("hip thrust"), 1.1),
        Rule(HIP_HINGE, listOf("rumänisch", "romanian", "rdl"), 0.8),
        Rule(HIP_HINGE, listOf("kreuzheben", "deadlift"), 1.0),
        Rule(QUAD_DOMINANT, listOf("beinstrecker", "beinstrecken", "leg extension"), 0.75, isolation = true),
        Rule(QUAD_DOMINANT, listOf("beinpresse", "leg press"), 2.0),
        Rule(QUAD_DOMINANT, listOf("hackenschmidt", "hack squat"), 1.1),
        Rule(QUAD_DOMINANT, listOf("pendulum"), 0.9),
        Rule(QUAD_DOMINANT, listOf("split squat"), 0.6, dumbbell = 0.35),
        Rule(QUAD_DOMINANT, listOf("kniebeuge", "squat"), 1.0),
        Rule(HORIZONTAL_PRESS, listOf("butterfly", "pec deck", "pecdeck", "chest fly", "cable fly", "fliegende"), 0.9, dumbbell = 0.25, cable = 0.3, isolation = true),
        Rule(HORIZONTAL_PRESS, listOf("schrägbank", "incline press", "incline bench"), 0.95, barbell = 0.82, dumbbell = 0.36),
        Rule(HORIZONTAL_PRESS, listOf("brustpresse", "chest press", "bankdrücken", "bench press"), 1.1, barbell = 1.0),
        Rule(HORIZONTAL_PRESS, listOf("liegestütz", "push-up", "push up", "pushup"), 1.1),
        Rule(HORIZONTAL_PRESS, listOf("dip"), 1.25),
    )

    /** At least one of them has to be trained primarily: calf raises in a leg press are no knee movement. */
    private val typicalMuscles = mapOf(
        HORIZONTAL_PRESS to setOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS),
        VERTICAL_PRESS to setOf(MuscleGroup.FRONT_DELT, MuscleGroup.SIDE_DELT),
        HORIZONTAL_PULL to setOf(MuscleGroup.UPPER_BACK, MuscleGroup.LATS, MuscleGroup.REAR_DELT),
        VERTICAL_PULL to setOf(MuscleGroup.LATS, MuscleGroup.UPPER_BACK),
        QUAD_DOMINANT to setOf(MuscleGroup.QUADS, MuscleGroup.GLUTES),
        HIP_HINGE to setOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.LOWER_BACK),
    )

    /** Full bodyweight lifts. Crunches, leg raises or planks only move a part of the body. */
    private val bodyweightLifts =
        listOf("klimmz", "pull-up", "pull up", "pullup", "chin-up", "chin up", "chinup", "dip", "liegestütz", "push-up", "push up", "pushup")

    /** Catalog entries that had no pattern in v1.0. For all others "Keines" is a decision of the user. */
    private val mappedSinceV2 = setOf(
        "gym80_leg_extension", "gym80_leg_curl_seated", "gym80_leg_curl_lying", "gym80_pec_deck", "gym80_reverse_fly",
        "gym80_lateral_raise", "gym80_back_extension", "std_db_lateral_raise", "std_cable_lateral_raise", "std_bulgarian_split_squat",
    )

    private fun rule(exercise: ExerciseEntity): Rule? {
        val name = exercise.name.lowercase()
        return rules.firstOrNull { rule ->
            rule.keywords.any { it in name } &&
                (exercise.primaryMuscles.isEmpty() || exercise.primaryMuscles.any { it in typicalMuscles.getValue(rule.pattern) })
        }
    }

    fun isIsolation(exercise: ExerciseEntity): Boolean = rule(exercise)?.isolation == true

    /** Sets pattern and load factor that fit name, equipment and muscles, or "Keines" if nothing is known. */
    fun suggest(exercise: ExerciseEntity): ExerciseEntity = withPattern(exercise, rule(exercise)?.pattern ?: ISOLATION)

    /** Assigns [pattern] with the load factor that is usual for this exercise, 1 if it is unknown. */
    fun withPattern(exercise: ExerciseEntity, pattern: MovementPattern): ExerciseEntity = exercise.copy(
        movementPattern = pattern,
        strengthFactor = rule(exercise)?.takeIf { it.pattern == pattern }?.factor(exercise.equipmentType) ?: 1.0,
    )

    /**
     * Brings an exercise from v1.0 up to date, for the database as well as for old backups.
     *
     * v1.0 counted the bodyweight for every custom bodyweight exercise, including crunches, and most
     * machines had no pattern. A pattern that was chosen by the user is kept.
     */
    fun upgradeFromV1(exercise: ExerciseEntity): ExerciseEntity {
        val name = exercise.name.lowercase()
        val catalog = exercise.seedKey?.let { key -> ExerciseCatalog.entries.firstOrNull { it.seedKey == key } }
        val isBodyweightLift = catalog?.usesBodyweightLoad == true || bodyweightLifts.any { it in name }
        val upgraded = exercise.copy(usesBodyweightLoad = exercise.bodyweightFactor > 0.0 && isBodyweightLift)
        return when {
            exercise.movementPattern != ISOLATION -> upgraded
            catalog == null -> suggest(upgraded)
            catalog.seedKey in mappedSinceV2 ->
                upgraded.copy(movementPattern = catalog.movementPattern, strengthFactor = catalog.strengthFactor)
            else -> upgraded
        }
    }
}
