package com.irongrid.app.data.seed

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.EquipmentType.BARBELL
import com.irongrid.app.data.model.EquipmentType.BODYWEIGHT
import com.irongrid.app.data.model.EquipmentType.CABLE
import com.irongrid.app.data.model.EquipmentType.DUMBBELL
import com.irongrid.app.data.model.EquipmentType.PIN_LOADED
import com.irongrid.app.data.model.EquipmentType.PLATE_LOADED
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MovementPattern.HIP_HINGE
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PRESS
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PULL
import com.irongrid.app.data.model.MovementPattern.ISOLATION
import com.irongrid.app.data.model.MovementPattern.QUAD_DOMINANT
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PRESS
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PULL
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.MuscleGroup.ABDUCTORS
import com.irongrid.app.data.model.MuscleGroup.ABS
import com.irongrid.app.data.model.MuscleGroup.ADDUCTORS
import com.irongrid.app.data.model.MuscleGroup.BICEPS
import com.irongrid.app.data.model.MuscleGroup.CALVES
import com.irongrid.app.data.model.MuscleGroup.CHEST
import com.irongrid.app.data.model.MuscleGroup.FOREARMS
import com.irongrid.app.data.model.MuscleGroup.FRONT_DELT
import com.irongrid.app.data.model.MuscleGroup.GLUTES
import com.irongrid.app.data.model.MuscleGroup.HAMSTRINGS
import com.irongrid.app.data.model.MuscleGroup.LATS
import com.irongrid.app.data.model.MuscleGroup.LOWER_BACK
import com.irongrid.app.data.model.MuscleGroup.QUADS
import com.irongrid.app.data.model.MuscleGroup.REAR_DELT
import com.irongrid.app.data.model.MuscleGroup.SIDE_DELT
import com.irongrid.app.data.model.MuscleGroup.TRAPS
import com.irongrid.app.data.model.MuscleGroup.TRICEPS
import com.irongrid.app.data.model.MuscleGroup.UPPER_BACK

/**
 * Offline catalog that is inserted on first start.
 *
 * The empty weight of plate-loaded machines differs between model years, so it is deliberately
 * left at 0 for the user to fill in instead of shipping a number that silently falsifies totals.
 * Dumbbell exercises are logged per dumbbell, which [ExerciseEntity.strengthFactor] accounts for.
 */
object ExerciseCatalog {
    const val GYM80 = "gym80"

    val entries: List<ExerciseEntity> = listOf(
        // gym80, legs
        gym80("leg_extension", "Beinstrecker", PIN_LOADED, listOf(QUADS), pattern = QUAD_DOMINANT, factor = 0.75),
        gym80("leg_curl_seated", "Beinbeuger sitzend", PIN_LOADED, listOf(HAMSTRINGS), pattern = HIP_HINGE, factor = 0.55),
        gym80("leg_curl_lying", "Beinbeuger liegend", PIN_LOADED, listOf(HAMSTRINGS), pattern = HIP_HINGE, factor = 0.45),
        gym80("leg_press_45", "Beinpresse 45°", PLATE_LOADED, listOf(QUADS), listOf(GLUTES, ADDUCTORS), QUAD_DOMINANT, factor = 2.0),
        gym80("hack_squat", "Hackenschmidt", PLATE_LOADED, listOf(QUADS), listOf(GLUTES, ADDUCTORS), QUAD_DOMINANT, factor = 1.1),
        gym80("adductor", "Adduktoren", PIN_LOADED, listOf(ADDUCTORS)),
        gym80("abductor", "Abduktoren", PIN_LOADED, listOf(ABDUCTORS), listOf(GLUTES)),
        gym80("glute_kickback", "Glutaeus-Maschine", PIN_LOADED, listOf(GLUTES), listOf(HAMSTRINGS)),
        gym80("calf_seated", "Wadenmaschine sitzend", PLATE_LOADED, listOf(CALVES), sides = 1),
        gym80("calf_standing", "Wadenmaschine stehend", PIN_LOADED, listOf(CALVES)),
        // gym80, upper body
        gym80("chest_press", "Brustpresse sitzend", PIN_LOADED, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 1.1),
        gym80("incline_press", "Schrägbankpresse", PIN_LOADED, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 0.95),
        gym80("pec_deck", "Butterfly / Pec Deck", PIN_LOADED, listOf(CHEST), listOf(FRONT_DELT), HORIZONTAL_PRESS, factor = 0.9),
        gym80("reverse_fly", "Reverse Butterfly", PIN_LOADED, listOf(REAR_DELT), listOf(UPPER_BACK), HORIZONTAL_PULL, factor = 0.7),
        gym80("lat_pulldown", "Latzug", PIN_LOADED, listOf(LATS), listOf(UPPER_BACK, BICEPS), VERTICAL_PULL),
        gym80("row_seated", "Rudermaschine sitzend", PIN_LOADED, listOf(UPPER_BACK, LATS), listOf(REAR_DELT, BICEPS), HORIZONTAL_PULL, factor = 1.05),
        gym80("tbar_row", "T-Bar Rudern", PLATE_LOADED, listOf(UPPER_BACK, LATS), listOf(REAR_DELT, BICEPS, LOWER_BACK), HORIZONTAL_PULL, sides = 1),
        gym80("shoulder_press", "Schulterpresse", PIN_LOADED, listOf(FRONT_DELT), listOf(SIDE_DELT, TRICEPS), VERTICAL_PRESS, factor = 1.15),
        gym80("lateral_raise", "Seitheben Maschine", PIN_LOADED, listOf(SIDE_DELT), pattern = VERTICAL_PRESS, factor = 0.7),
        gym80("biceps_curl", "Bizeps-Curl Maschine", PIN_LOADED, listOf(BICEPS), listOf(FOREARMS)),
        gym80("triceps_press", "Trizeps-Drücken Maschine", PIN_LOADED, listOf(TRICEPS)),
        gym80("ab_crunch", "Bauchmaschine", PIN_LOADED, listOf(ABS)),
        gym80("decline_press", "Brustpresse negativ", PLATE_LOADED, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 1.15),
        gym80("shrugs", "Shrugs", PLATE_LOADED, listOf(TRAPS), listOf(FOREARMS)),
        gym80("torso_rotation", "Rumpfrotation", PIN_LOADED, listOf(ABS)),
        gym80("back_extension", "Rückenstrecker", PIN_LOADED, listOf(LOWER_BACK), listOf(GLUTES), HIP_HINGE, factor = 0.75),
        // Barbell
        free("bench_press", "Bankdrücken", BARBELL, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, base = 20.0),
        free("incline_bench_press", "Schrägbankdrücken", BARBELL, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 0.82, base = 20.0),
        free("squat", "Kniebeuge", BARBELL, listOf(QUADS, GLUTES), listOf(ADDUCTORS, LOWER_BACK), QUAD_DOMINANT, base = 20.0),
        free("deadlift", "Kreuzheben", BARBELL, listOf(GLUTES, HAMSTRINGS, LOWER_BACK), listOf(QUADS, TRAPS, UPPER_BACK, FOREARMS), HIP_HINGE, base = 20.0),
        free("romanian_deadlift", "Rumänisches Kreuzheben", BARBELL, listOf(HAMSTRINGS, GLUTES), listOf(LOWER_BACK, FOREARMS), HIP_HINGE, factor = 0.8, base = 20.0),
        free("hip_thrust", "Hip Thrust", BARBELL, listOf(GLUTES), listOf(HAMSTRINGS), HIP_HINGE, factor = 1.1, base = 20.0),
        free("overhead_press", "Schulterdrücken", BARBELL, listOf(FRONT_DELT), listOf(SIDE_DELT, TRICEPS), VERTICAL_PRESS, base = 20.0),
        free("barbell_row", "Langhantelrudern", BARBELL, listOf(UPPER_BACK, LATS), listOf(REAR_DELT, BICEPS, LOWER_BACK), HORIZONTAL_PULL, base = 20.0),
        free("ez_curl", "SZ-Curls", BARBELL, listOf(BICEPS), listOf(FOREARMS), base = 10.0),
        free("scott_curl", "Scott-Curls", BARBELL, listOf(BICEPS), listOf(FOREARMS), base = 10.0),
        free("reverse_curl", "Reverse Curls", BARBELL, listOf(FOREARMS), listOf(BICEPS), base = 10.0),
        free("shrugs", "Shrugs", BARBELL, listOf(TRAPS), listOf(FOREARMS), base = 20.0),
        // Dumbbell
        free("db_bench_press", "Kurzhantel-Bankdrücken", DUMBBELL, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 0.42),
        free("db_shoulder_press", "Kurzhantel-Schulterdrücken", DUMBBELL, listOf(FRONT_DELT), listOf(SIDE_DELT, TRICEPS), VERTICAL_PRESS, factor = 0.44),
        free("db_row", "Kurzhantelrudern einarmig", DUMBBELL, listOf(LATS, UPPER_BACK), listOf(REAR_DELT, BICEPS), HORIZONTAL_PULL, factor = 0.5),
        free("db_lateral_raise", "Kurzhantel-Seitheben", DUMBBELL, listOf(SIDE_DELT), pattern = VERTICAL_PRESS, factor = 0.25),
        free("hammer_curl", "Hammercurls", DUMBBELL, listOf(BICEPS, FOREARMS)),
        free("incline_curl", "Schrägbank-Curls", DUMBBELL, listOf(BICEPS), listOf(FOREARMS)),
        free("wrist_curl", "Handgelenk-Curls", DUMBBELL, listOf(FOREARMS)),
        free("calf_raise_single", "Wadenheben einbeinig stehend", DUMBBELL, listOf(CALVES)),
        free("calf_raise_seated", "Wadenheben sitzend", DUMBBELL, listOf(CALVES)),
        free("bulgarian_split_squat", "Bulgarian Split Squat", DUMBBELL, listOf(QUADS, GLUTES), listOf(ADDUCTORS), QUAD_DOMINANT, factor = 0.35),
        // Cable
        free("cable_row", "Kabelrudern", CABLE, listOf(UPPER_BACK, LATS), listOf(REAR_DELT, BICEPS), HORIZONTAL_PULL, factor = 1.05),
        free("cable_lateral_raise", "Kabel-Seitheben", CABLE, listOf(SIDE_DELT), pattern = VERTICAL_PRESS, factor = 0.35),
        free("face_pull", "Face Pulls", CABLE, listOf(REAR_DELT), listOf(UPPER_BACK, TRAPS)),
        free("cable_pushdown", "Trizepsdrücken am Kabel", CABLE, listOf(TRICEPS)),
        free("overhead_triceps", "Trizepsstrecken über Kopf am Kabel", CABLE, listOf(TRICEPS)),
        free("cable_fly_low", "Cable Fly von unten", CABLE, listOf(CHEST), listOf(FRONT_DELT), HORIZONTAL_PRESS, factor = 0.3),
        free("cable_fly_high", "Cable Fly von oben", CABLE, listOf(CHEST), listOf(FRONT_DELT), HORIZONTAL_PRESS, factor = 0.3),
        free("cable_pullover", "Überzug am Kabel", CABLE, listOf(LATS), listOf(TRICEPS, UPPER_BACK), VERTICAL_PULL, factor = 0.4),
        free("y_raise", "Y-Raises am Kabel", CABLE, listOf(UPPER_BACK), listOf(SIDE_DELT, REAR_DELT)),
        // The serratus has no muscle group of its own, see MuscleProfiles.
        free("serratus_press", "Serratus-Press am Kabel", CABLE, emptyList()),
        free("cable_abduction", "Hüftabduktion am Kabel", CABLE, listOf(ABDUCTORS), listOf(GLUTES)),
        free("cable_crunch", "Crunch am Kabel", CABLE, listOf(ABS)),
        free("woodchop", "Holzhacker am Kabel", CABLE, listOf(ABS)),
        // Machines of any brand
        free("leg_press_calf", "Waden an der Beinpresse", PLATE_LOADED, listOf(CALVES)),
        free("pendulum_squat", "Pendulum Squat", PLATE_LOADED, listOf(QUADS), listOf(GLUTES, ADDUCTORS), QUAD_DOMINANT, factor = 0.9),
        free("pullover", "Überzug / Pullover", PIN_LOADED, listOf(LATS), listOf(TRICEPS, UPPER_BACK), VERTICAL_PULL, factor = 0.75),
        // Bodyweight, the logged weight is the additional load
        free("pull_up", "Klimmzüge", BODYWEIGHT, listOf(LATS), listOf(UPPER_BACK, BICEPS), VERTICAL_PULL, bodyweight = 1.0),
        free("dips", "Dips", BODYWEIGHT, listOf(CHEST, TRICEPS), listOf(FRONT_DELT), HORIZONTAL_PRESS, factor = 1.25, bodyweight = 1.0),
        free("push_up", "Liegestütze", BODYWEIGHT, listOf(CHEST), listOf(FRONT_DELT, TRICEPS), HORIZONTAL_PRESS, factor = 1.1, bodyweight = 0.65),
        free("band_walk", "Seitliche Band-Walks", BODYWEIGHT, listOf(ABDUCTORS), listOf(GLUTES)),
        free("push_up_plus", "Push-up Plus", BODYWEIGHT, emptyList(), listOf(CHEST, FRONT_DELT, TRICEPS), bodyweight = 0.65),
        free("hanging_leg_raise", "Hängendes Beinheben", BODYWEIGHT, listOf(ABS)),
    )

    private fun gym80(
        key: String,
        name: String,
        equipment: EquipmentType,
        primary: List<MuscleGroup>,
        secondary: List<MuscleGroup> = emptyList(),
        pattern: MovementPattern = ISOLATION,
        factor: Double = 1.0,
        sides: Int = 2,
    ) = ExerciseEntity(
        seedKey = "gym80_$key",
        name = "gym80 $name",
        brand = GYM80,
        equipmentType = equipment,
        movementPattern = pattern,
        primaryMuscles = primary,
        secondaryMuscles = secondary,
        strengthFactor = factor,
        loadingSides = sides,
    )

    private fun free(
        key: String,
        name: String,
        equipment: EquipmentType,
        primary: List<MuscleGroup>,
        secondary: List<MuscleGroup> = emptyList(),
        pattern: MovementPattern = ISOLATION,
        factor: Double = 1.0,
        base: Double = 0.0,
        bodyweight: Double = 0.0,
    ) = ExerciseEntity(
        seedKey = "std_$key",
        name = name,
        equipmentType = equipment,
        movementPattern = pattern,
        primaryMuscles = primary,
        secondaryMuscles = secondary,
        strengthFactor = factor,
        baseWeightKg = base,
        bodyweightFactor = bodyweight,
        usesBodyweightLoad = bodyweight > 0.0,
    )
}
