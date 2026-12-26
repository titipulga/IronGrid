package com.irongrid.app.data.seed

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.SubMuscle.ABDUCTORS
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
import com.irongrid.app.data.model.SubMuscle.OBLIQUES
import com.irongrid.app.data.model.SubMuscle.REAR_DELT
import com.irongrid.app.data.model.SubMuscle.RECTUS_ABDOMINIS
import com.irongrid.app.data.model.SubMuscle.RECTUS_FEMORIS
import com.irongrid.app.data.model.SubMuscle.RHOMBOIDS
import com.irongrid.app.data.model.SubMuscle.SERRATUS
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

typealias SubMuscleWeights = Map<SubMuscle, Double>

/** Decides which execution options make sense. */
enum class MovementKind {
    CHEST_PRESS, CHEST_FLY, DIP, PUSH_UP, SHOULDER_PRESS, REVERSE_FLY, ROW, PULLDOWN, CURL, TRICEPS_PUSHDOWN, SHRUG,
    SQUAT, LEG_EXTENSION, LEG_CURL, DEADLIFT, HIP_THRUST, CALF_RAISE, OTHER,
}

/**
 * Share of a set that each sub-region receives: 1.0 for the target, 0.5 for a clear assistance.
 * [usual] is the execution the weights describe.
 */
class MuscleProfile(val kind: MovementKind, val weights: SubMuscleWeights, val usual: ExecutionConfig)

/**
 * Sub-muscle weights of the catalog and of usual exercise names.
 *
 * The numbers are practical estimates from anatomy, EMG and hypertrophy research, not measurements.
 * The strongest region of a group always has exactly the weight the group has: 1.0 if it is primary
 * and [SECONDARY] if it is secondary. That keeps the weekly sets of the 18 groups as they were.
 */
object MuscleProfiles {
    const val PRIMARY = 1.0
    const val SECONDARY = 0.5

    /** From here on a group counts as primary. */
    private const val PRIMARY_FROM = 0.75

    private fun profile(kind: MovementKind, vararg weights: Pair<SubMuscle, Double>, usual: List<ExecutionOption> = emptyList()) =
        MuscleProfile(kind, weights.toMap(), ExecutionConfig.of(usual))

    private fun row(vararg extra: Pair<SubMuscle, Double>, grip: ExecutionOption = ExecutionOption.NEUTRAL_GRIP) = profile(
        MovementKind.ROW,
        LATS to 1.0, TERES_MAJOR to 0.7, RHOMBOIDS to 1.0, MID_TRAP to 0.8, LOWER_TRAP to 0.5, REAR_DELT to 0.5,
        BICEPS_LONG to 0.5, BICEPS_SHORT to 0.4, BRACHIALIS to 0.5, *extra,
        usual = listOf(ExecutionOption.GRIP_NORMAL, grip),
    )

    private fun press(vararg weights: Pair<SubMuscle, Double>, angle: ExecutionOption) = profile(
        MovementKind.CHEST_PRESS,
        FRONT_DELT to 0.5, TRICEPS_LATERAL to 0.5, TRICEPS_MEDIAL to 0.5, TRICEPS_LONG to 0.25, *weights,
        usual = listOf(ExecutionOption.GRIP_NORMAL, angle),
    )

    private val flatPress = press(MID_CHEST to 1.0, LOWER_CHEST to 0.5, UPPER_CHEST to 0.4, angle = ExecutionOption.FLAT)
    private val inclinePress = press(UPPER_CHEST to 1.0, MID_CHEST to 0.5, angle = ExecutionOption.INCLINE)
    private val declinePress = press(LOWER_CHEST to 1.0, MID_CHEST to 0.8, UPPER_CHEST to 0.2, angle = ExecutionOption.DECLINE)

    private fun fly(vararg weights: Pair<SubMuscle, Double>, angle: ExecutionOption) =
        profile(MovementKind.CHEST_FLY, FRONT_DELT to 0.5, *weights, usual = listOf(angle))

    private val flatFly = fly(MID_CHEST to 1.0, LOWER_CHEST to 0.5, UPPER_CHEST to 0.5, angle = ExecutionOption.FLAT)

    private val pulldown = profile(
        MovementKind.PULLDOWN,
        LATS to 1.0, TERES_MAJOR to 0.8, LOWER_TRAP to 0.5, MID_TRAP to 0.4, RHOMBOIDS to 0.4,
        BICEPS_SHORT to 0.5, BICEPS_LONG to 0.4, BRACHIALIS to 0.5,
        usual = listOf(ExecutionOption.GRIP_NORMAL, ExecutionOption.OVERHAND),
    )
    private val pullover = profile(
        MovementKind.OTHER,
        LATS to 1.0, TERES_MAJOR to 0.7, SERRATUS to 0.5, TRICEPS_LONG to 0.5, LOWER_TRAP to 0.5, RHOMBOIDS to 0.25,
    )
    private val shoulderPress = profile(
        MovementKind.SHOULDER_PRESS,
        FRONT_DELT to 1.0, SIDE_DELT to 0.5, TRICEPS_LATERAL to 0.5, TRICEPS_MEDIAL to 0.5, TRICEPS_LONG to 0.25, SERRATUS to 0.3,
        usual = listOf(ExecutionOption.GRIP_NORMAL),
    )
    private val lateralRaise = profile(MovementKind.OTHER, SIDE_DELT to 1.0)

    private fun curl(vararg weights: Pair<SubMuscle, Double>, grip: ExecutionOption = ExecutionOption.UNDERHAND, angle: ExecutionOption = ExecutionOption.FLAT) =
        profile(MovementKind.CURL, *weights, usual = listOf(grip, ExecutionOption.GRIP_NORMAL, angle))

    private val scottCurl = curl(
        BICEPS_SHORT to 1.0, BICEPS_LONG to 0.7, BRACHIALIS to 0.7, FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2,
        angle = ExecutionOption.DECLINE,
    )

    private fun squat(rectus: Double = 0.4, glutes: Double = 0.5, medius: Double = 0.2, vararg extra: Pair<SubMuscle, Double>) = profile(
        MovementKind.SQUAT,
        VASTUS_LATERALIS to 1.0, VASTUS_MEDIALIS to 1.0, RECTUS_FEMORIS to rectus, GLUTE_MAX to glutes, GLUTE_MED to medius,
        ADDUCTORS to 0.5, *extra,
        usual = listOf(ExecutionOption.STANCE_NORMAL, ExecutionOption.TOES_NEUTRAL),
    )

    private val abduction = profile(MovementKind.OTHER, ABDUCTORS to 1.0, GLUTE_MED to 0.5, GLUTE_MAX to 0.25)
    private val crunch = profile(MovementKind.OTHER, RECTUS_ABDOMINIS to 1.0, OBLIQUES to 0.3)
    private val shrug = profile(
        MovementKind.SHRUG, UPPER_TRAP to 1.0, FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2,
        usual = listOf(ExecutionOption.GRIP_NORMAL),
    )
    private val seatedCalf = profile(
        MovementKind.CALF_RAISE,
        SOLEUS to 1.0, CALF_INNER to 0.25, CALF_OUTER to 0.25,
        usual = listOf(ExecutionOption.TOES_NEUTRAL, ExecutionOption.KNEE_BENT),
    )
    private val standingCalf = profile(
        MovementKind.CALF_RAISE,
        CALF_INNER to 1.0, CALF_OUTER to 1.0, SOLEUS to 0.3,
        usual = listOf(ExecutionOption.TOES_NEUTRAL, ExecutionOption.KNEE_STRAIGHT),
    )

    private val byKey: Map<String, MuscleProfile> = mapOf(
        "gym80_leg_extension" to profile(
            MovementKind.LEG_EXTENSION, RECTUS_FEMORIS to 1.0, VASTUS_LATERALIS to 0.8, VASTUS_MEDIALIS to 0.8,
            usual = listOf(ExecutionOption.TOES_NEUTRAL),
        ),
        "gym80_leg_curl_seated" to profile(
            MovementKind.LEG_CURL, HAMSTRINGS_INNER to 1.0, HAMSTRINGS_OUTER to 0.9, usual = listOf(ExecutionOption.TOES_NEUTRAL),
        ),
        "gym80_leg_curl_lying" to profile(
            MovementKind.LEG_CURL, HAMSTRINGS_OUTER to 1.0, HAMSTRINGS_INNER to 0.9, usual = listOf(ExecutionOption.TOES_NEUTRAL),
        ),
        "gym80_leg_press_45" to squat(),
        "gym80_hack_squat" to squat(rectus = 0.5),
        "gym80_adductor" to profile(MovementKind.OTHER, ADDUCTORS to 1.0),
        "gym80_abductor" to abduction,
        "gym80_glute_kickback" to profile(
            MovementKind.OTHER, GLUTE_MAX to 1.0, GLUTE_MED to 0.5, HAMSTRINGS_OUTER to 0.5, HAMSTRINGS_INNER to 0.4,
        ),
        "gym80_calf_seated" to seatedCalf,
        "gym80_calf_standing" to standingCalf,
        "gym80_chest_press" to flatPress,
        "gym80_incline_press" to inclinePress,
        "gym80_decline_press" to declinePress,
        "gym80_pec_deck" to flatFly,
        "gym80_reverse_fly" to profile(
            MovementKind.REVERSE_FLY, REAR_DELT to 1.0, MID_TRAP to 0.5, RHOMBOIDS to 0.5, LOWER_TRAP to 0.25,
            usual = listOf(ExecutionOption.OVERHAND),
        ),
        "gym80_lat_pulldown" to pulldown,
        "gym80_row_seated" to row(),
        "gym80_tbar_row" to row(LOWER_BACK to 0.5),
        "gym80_shoulder_press" to shoulderPress,
        "gym80_lateral_raise" to lateralRaise,
        "gym80_biceps_curl" to scottCurl,
        "gym80_triceps_press" to profile(
            MovementKind.TRICEPS_PUSHDOWN, TRICEPS_LATERAL to 1.0, TRICEPS_MEDIAL to 0.9, TRICEPS_LONG to 0.5,
            usual = listOf(ExecutionOption.NEUTRAL_GRIP),
        ),
        "gym80_ab_crunch" to crunch,
        "gym80_shrugs" to shrug,
        "gym80_torso_rotation" to profile(MovementKind.OTHER, OBLIQUES to 1.0, RECTUS_ABDOMINIS to 0.3),
        "gym80_back_extension" to profile(MovementKind.OTHER, LOWER_BACK to 1.0, GLUTE_MAX to 0.5),

        "std_bench_press" to flatPress,
        "std_incline_bench_press" to inclinePress,
        "std_squat" to squat(glutes = 1.0, medius = 0.4, extra = arrayOf(LOWER_BACK to 0.5)),
        "std_deadlift" to profile(
            MovementKind.DEADLIFT,
            GLUTE_MAX to 1.0, GLUTE_MED to 0.3, HAMSTRINGS_INNER to 1.0, HAMSTRINGS_OUTER to 0.9, LOWER_BACK to 1.0,
            VASTUS_LATERALIS to 0.5, VASTUS_MEDIALIS to 0.5, RECTUS_FEMORIS to 0.2, UPPER_TRAP to 0.5,
            MID_TRAP to 0.5, RHOMBOIDS to 0.5, LOWER_TRAP to 0.25, FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2,
            usual = listOf(ExecutionOption.STANCE_NORMAL),
        ),
        "std_romanian_deadlift" to profile(
            MovementKind.OTHER,
            HAMSTRINGS_INNER to 1.0, HAMSTRINGS_OUTER to 0.9, GLUTE_MAX to 1.0, GLUTE_MED to 0.3, LOWER_BACK to 0.5,
            FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2,
        ),
        "std_hip_thrust" to profile(
            MovementKind.HIP_THRUST, GLUTE_MAX to 1.0, GLUTE_MED to 0.4, HAMSTRINGS_OUTER to 0.5, HAMSTRINGS_INNER to 0.4,
            usual = listOf(ExecutionOption.STANCE_NORMAL, ExecutionOption.TOES_NEUTRAL),
        ),
        "std_overhead_press" to shoulderPress,
        "std_barbell_row" to row(LOWER_BACK to 0.5, grip = ExecutionOption.OVERHAND),
        "std_ez_curl" to curl(BICEPS_SHORT to 1.0, BICEPS_LONG to 0.9, BRACHIALIS to 0.5, FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2),
        "std_shrugs" to shrug,
        "std_db_bench_press" to flatPress,
        "std_db_shoulder_press" to shoulderPress,
        "std_db_row" to row(),
        "std_db_lateral_raise" to lateralRaise,
        "std_hammer_curl" to curl(
            BRACHIALIS to 1.0, BICEPS_LONG to 0.8, BICEPS_SHORT to 0.5, FOREARM_EXTENSORS to 1.0, FOREARM_FLEXORS to 0.4,
            grip = ExecutionOption.NEUTRAL_GRIP,
        ),
        "std_bulgarian_split_squat" to profile(
            MovementKind.OTHER,
            VASTUS_LATERALIS to 1.0, VASTUS_MEDIALIS to 0.9, RECTUS_FEMORIS to 0.5, GLUTE_MAX to 1.0, GLUTE_MED to 0.75, ADDUCTORS to 0.5,
        ),
        "std_cable_row" to row(),
        "std_cable_lateral_raise" to lateralRaise,
        "std_face_pull" to profile(
            MovementKind.REVERSE_FLY, REAR_DELT to 1.0, MID_TRAP to 0.5, LOWER_TRAP to 0.5, RHOMBOIDS to 0.4, UPPER_TRAP to 0.5,
            usual = listOf(ExecutionOption.OVERHAND),
        ),
        "std_cable_pushdown" to profile(
            MovementKind.TRICEPS_PUSHDOWN, TRICEPS_LATERAL to 1.0, TRICEPS_MEDIAL to 0.8, TRICEPS_LONG to 0.5,
            usual = listOf(ExecutionOption.OVERHAND),
        ),
        "std_pendulum_squat" to squat(rectus = 0.5),
        "std_pullover" to pullover,
        "std_pull_up" to pulldown,
        "std_dips" to profile(
            MovementKind.DIP,
            LOWER_CHEST to 1.0, MID_CHEST to 0.7, UPPER_CHEST to 0.2, TRICEPS_LATERAL to 1.0, TRICEPS_MEDIAL to 0.9, TRICEPS_LONG to 0.5,
            FRONT_DELT to 0.5,
            usual = listOf(ExecutionOption.GRIP_NORMAL),
        ),
        "std_push_up" to profile(
            MovementKind.PUSH_UP,
            MID_CHEST to 1.0, LOWER_CHEST to 0.5, UPPER_CHEST to 0.4, FRONT_DELT to 0.5, TRICEPS_LATERAL to 0.5, TRICEPS_MEDIAL to 0.5,
            TRICEPS_LONG to 0.25, SERRATUS to 0.5,
            usual = listOf(ExecutionOption.GRIP_NORMAL),
        ),
        "std_hanging_leg_raise" to profile(MovementKind.OTHER, RECTUS_ABDOMINIS to 1.0, OBLIQUES to 0.5),

        // Since v1.2: specialists for regions that the usual exercises miss.
        "std_cable_fly_low" to fly(UPPER_CHEST to 1.0, MID_CHEST to 0.5, angle = ExecutionOption.INCLINE),
        "std_cable_fly_high" to fly(LOWER_CHEST to 1.0, MID_CHEST to 0.6, angle = ExecutionOption.DECLINE),
        "std_cable_pullover" to pullover,
        "std_serratus_press" to profile(MovementKind.OTHER, SERRATUS to 1.0),
        "std_push_up_plus" to profile(
            MovementKind.PUSH_UP,
            SERRATUS to 1.0, MID_CHEST to 0.5, LOWER_CHEST to 0.25, UPPER_CHEST to 0.2, FRONT_DELT to 0.5,
            TRICEPS_LATERAL to 0.5, TRICEPS_MEDIAL to 0.5, TRICEPS_LONG to 0.25,
            usual = listOf(ExecutionOption.GRIP_NORMAL),
        ),
        "std_y_raise" to profile(MovementKind.OTHER, LOWER_TRAP to 1.0, MID_TRAP to 0.7, RHOMBOIDS to 0.3, SIDE_DELT to 0.5, REAR_DELT to 0.5),
        "std_overhead_triceps" to profile(MovementKind.OTHER, TRICEPS_LONG to 1.0, TRICEPS_LATERAL to 0.6, TRICEPS_MEDIAL to 0.6),
        "std_incline_curl" to curl(
            BICEPS_LONG to 1.0, BICEPS_SHORT to 0.7, BRACHIALIS to 0.4, FOREARM_FLEXORS to 0.5, FOREARM_EXTENSORS to 0.2,
            angle = ExecutionOption.INCLINE,
        ),
        "std_scott_curl" to scottCurl,
        "std_reverse_curl" to curl(
            FOREARM_EXTENSORS to 1.0, FOREARM_FLEXORS to 0.3, BRACHIALIS to 0.5, BICEPS_LONG to 0.3, BICEPS_SHORT to 0.2,
            grip = ExecutionOption.OVERHAND,
        ),
        "std_wrist_curl" to profile(MovementKind.OTHER, FOREARM_FLEXORS to 1.0),
        "std_woodchop" to profile(MovementKind.OTHER, OBLIQUES to 1.0, RECTUS_ABDOMINIS to 0.4),
        "std_leg_press_calf" to standingCalf,
        "std_calf_raise_single" to standingCalf,
        "std_calf_raise_seated" to seatedCalf,
        "std_cable_abduction" to abduction,
        "std_band_walk" to abduction,
        "std_cable_crunch" to crunch,
    )

    /** Even split for groups about which the name says nothing. */
    private val generic: Map<MuscleGroup, SubMuscleWeights> = mapOf(
        MuscleGroup.CHEST to mapOf(MID_CHEST to 1.0, LOWER_CHEST to 0.5, UPPER_CHEST to 0.5),
        MuscleGroup.LATS to mapOf(LATS to 1.0, TERES_MAJOR to 0.7),
        MuscleGroup.UPPER_BACK to mapOf(RHOMBOIDS to 1.0, MID_TRAP to 0.9, LOWER_TRAP to 0.5),
        MuscleGroup.BICEPS to mapOf(BICEPS_SHORT to 1.0, BICEPS_LONG to 0.9, BRACHIALIS to 0.6),
        MuscleGroup.TRICEPS to mapOf(TRICEPS_LATERAL to 1.0, TRICEPS_MEDIAL to 0.9, TRICEPS_LONG to 0.6),
        MuscleGroup.FOREARMS to mapOf(FOREARM_FLEXORS to 1.0, FOREARM_EXTENSORS to 0.6),
        MuscleGroup.ABS to mapOf(RECTUS_ABDOMINIS to 1.0, OBLIQUES to 0.4),
        MuscleGroup.GLUTES to mapOf(GLUTE_MAX to 1.0, GLUTE_MED to 0.4),
        MuscleGroup.QUADS to mapOf(VASTUS_LATERALIS to 1.0, VASTUS_MEDIALIS to 1.0, RECTUS_FEMORIS to 0.5),
        MuscleGroup.HAMSTRINGS to mapOf(HAMSTRINGS_INNER to 1.0, HAMSTRINGS_OUTER to 1.0),
        MuscleGroup.CALVES to mapOf(CALF_INNER to 1.0, CALF_OUTER to 1.0, SOLEUS to 0.4),
    )

    private class Rule(val key: String, vararg val keywords: String)

    /** Usual names of own exercises. The first rule that fits name and muscles wins, special names come first. */
    private val rules = listOf(
        Rule("std_serratus_press", "serratus"),
        Rule("std_push_up_plus", "push-up plus", "push up plus"),
        Rule("std_incline_curl", "schrägbank-curl", "schrägbankcurl", "schrägbank curl", "incline curl", "incline dumbbell curl"),
        Rule("std_scott_curl", "scott", "preacher", "larry"),
        Rule("std_hammer_curl", "hammercurl", "hammer curl", "hammer-curl"),
        Rule("std_reverse_curl", "reverse curl", "reverse-curl", "obergriff-curl"),
        Rule("std_wrist_curl", "handgelenk", "wrist"),
        Rule("std_overhead_triceps", "über kopf", "überkopf", "overhead", "french press", "stirndrücken", "skull"),
        Rule("std_cable_pushdown", "pushdown", "push-down", "trizepsdrücken", "trizeps-drücken", "triceps press"),
        Rule("std_cable_fly_low", "von unten", "low to high"),
        Rule("std_cable_fly_high", "von oben", "high to low", "crossover", "cross-over"),
        Rule("gym80_reverse_fly", "reverse butterfly", "butterfly reverse", "reverse fly", "reverse pec", "rear delt"),
        Rule("gym80_pec_deck", "butterfly", "pec deck", "pecdeck", "chest fly", "cable fly", "fliegende"),
        Rule("std_y_raise", "y-raise", "y raise"),
        Rule("std_face_pull", "face pull", "facepull"),
        Rule("gym80_incline_press", "schräg", "incline"),
        Rule("gym80_decline_press", "negativ", "decline"),
        Rule("std_dips", "dip"),
        Rule("std_push_up", "liegestütz", "push-up", "push up", "pushup"),
        Rule("std_bench_press", "bankdrücken", "bench press", "brustpresse", "chest press"),
        Rule("std_pullover", "überzug", "überzüge", "pullover", "pull-over"),
        Rule("gym80_lat_pulldown", "latzug", "latziehen", "pulldown", "pull-down", "klimmz", "pull-up", "pull up", "pullup", "chin-up", "chin up", "chinup"),
        Rule("std_barbell_row", "langhantelrudern", "barbell row", "vorgebeugt"),
        Rule("gym80_row_seated", "ruder", " row", "-row"),
        Rule("gym80_lateral_raise", "seitheben", "lateral raise"),
        Rule("gym80_shoulder_press", "schulterpresse", "schulterdrücken", "shoulder press", "military press"),
        Rule("std_shrugs", "shrug", "schulterheben"),
        Rule("std_ez_curl", "curl"),
        Rule("gym80_leg_extension", "beinstrecker", "beinstrecken", "leg extension"),
        Rule("gym80_leg_curl_lying", "beinbeuger liegend", "lying leg curl"),
        Rule("gym80_leg_curl_seated", "beinbeuger", "beinbeugen", "beincurl", "leg curl"),
        Rule("gym80_calf_seated", "waden sitzend", "wadenmaschine sitzend", "wadenheben sitzend", "sitzendes wadenheben", "seated calf"),
        Rule("gym80_calf_standing", "wade", "calf", "calves"),
        Rule("std_bulgarian_split_squat", "split squat", "ausfallschritt", "lunge"),
        Rule("gym80_leg_press_45", "beinpresse", "leg press"),
        Rule("gym80_hack_squat", "hackenschmidt", "hack squat", "pendulum"),
        Rule("std_squat", "kniebeuge", "squat"),
        Rule("std_romanian_deadlift", "rumänisch", "romanian", "rdl"),
        Rule("std_deadlift", "kreuzheben", "deadlift"),
        Rule("std_hip_thrust", "hip thrust", "glute bridge", "beckenheben"),
        Rule("gym80_abductor", "abduktor", "abduktion", "abduction", "abductor"),
        Rule("gym80_glute_kickback", "kickback", "glutaeus", "gluteus"),
        Rule("gym80_back_extension", "rückenstrecker", "rückenstrecken", "back extension", "hyperextension"),
        Rule("gym80_torso_rotation", "rotation", "holzhacker", "woodchop", "russian twist", "seitbeuge", "oblique", "side plank"),
        Rule("std_hanging_leg_raise", "beinheben", "leg raise", "knee raise"),
        Rule("gym80_ab_crunch", "crunch", "sit-up", "situp"),
    )

    /** A name without a known keyword is sorted by its movement pattern. */
    private val byPattern = mapOf(
        MovementPattern.HORIZONTAL_PRESS to "gym80_chest_press",
        MovementPattern.VERTICAL_PRESS to "gym80_shoulder_press",
        MovementPattern.HORIZONTAL_PULL to "gym80_row_seated",
        MovementPattern.VERTICAL_PULL to "gym80_lat_pulldown",
        MovementPattern.QUAD_DOMINANT to "gym80_leg_press_45",
    )

    private fun MuscleProfile.groups(): Set<MuscleGroup> = weights.keys.mapNotNull { it.parent }.toSet()

    /** The profile has to train a primary muscle of the exercise as well, "Decline ab crunch" is no chest press. */
    private fun MuscleProfile.fits(exercise: ExerciseEntity): Boolean {
        val primary = weights.filterValues { it >= PRIMARY_FROM }.keys.mapNotNull { it.parent }
        return if (exercise.primaryMuscles.isEmpty()) primary.isEmpty() else exercise.primaryMuscles.any { it in primary }
    }

    private fun profileOf(exercise: ExerciseEntity): MuscleProfile? {
        exercise.seedKey?.let { byKey[it] }?.let { return it }
        val name = exercise.name.lowercase()
        val candidates = rules.asSequence().filter { rule -> rule.keywords.any { it in name } }.map { byKey.getValue(it.key) } +
            listOfNotNull(byPattern[exercise.movementPattern]).map(byKey::getValue)
        return candidates.firstOrNull { it.fits(exercise) }
    }

    fun kind(exercise: ExerciseEntity): MovementKind = profileOf(exercise)?.kind ?: MovementKind.OTHER

    /** The execution that the weights of the exercise describe. */
    fun usualExecution(exercise: ExerciseEntity): ExecutionConfig = profileOf(exercise)?.usual ?: ExecutionConfig.DEFAULT

    /** Weights of an exercise: the ones the user set, or defaults that fit its name and muscle groups. */
    fun weights(exercise: ExerciseEntity): SubMuscleWeights =
        exercise.subMuscleWeights.ifEmpty { defaults(exercise, exercise.primaryMuscles, exercise.secondaryMuscles) }

    private fun defaults(exercise: ExerciseEntity, primary: List<MuscleGroup>, secondary: List<MuscleGroup>): SubMuscleWeights {
        val profile = profileOf(exercise)
        val result = sortedMapOf<SubMuscle, Double>()
        // The serratus belongs to no group, so only the profile knows about it.
        profile?.weights?.filterKeys { it.parent == null }?.let(result::putAll)
        primary.forEach { result += share(it, PRIMARY, profile) }
        (secondary - primary.toSet()).forEach { result += share(it, SECONDARY, profile) }
        return result
    }

    /** Regions of [group], scaled so that the strongest one gets [level]. */
    private fun share(group: MuscleGroup, level: Double, profile: MuscleProfile?): SubMuscleWeights {
        val shape = profile?.weights?.filterKeys { it.parent == group }?.ifEmpty { null }
            ?: generic[group]
            ?: SubMuscle.entries.filter { it.parent == group }.associateWith { PRIMARY }
        return scaled(shape, level)
    }

    private fun scaled(shape: SubMuscleWeights, level: Double): SubMuscleWeights {
        val top = shape.values.max()
        return shape.mapValues { (_, weight) -> round(weight / top * level) }
    }

    internal fun round(value: Double): Double = Math.round(value * 1000) / 1000.0

    /** Highest weight per group, which is what a set counts for the group. */
    fun groupLevels(weights: SubMuscleWeights): Map<MuscleGroup, Double> =
        weights.entries.filter { it.key.parent != null && it.value > 0 }
            .groupBy({ it.key.parent!! }, { it.value })
            .mapValues { it.value.max() }

    fun isPrimary(level: Double): Boolean = level >= PRIMARY_FROM

    /** "Brust, Trizeps". Exercises for a region without a group, the serratus, name the region. */
    fun primaryLabel(exercise: ExerciseEntity): String =
        exercise.primaryMuscles.map { it.label }
            .ifEmpty { weights(exercise).filterValues(::isPrimary).keys.map { it.listLabel } }
            .joinToString(", ")

    /** Changes the groups of an exercise. Own weights of groups that stay are kept in proportion. */
    fun withGroups(exercise: ExerciseEntity, primary: List<MuscleGroup>, secondary: List<MuscleGroup>): ExerciseEntity {
        val changed = exercise.copy(primaryMuscles = primary, secondaryMuscles = secondary)
        if (exercise.subMuscleWeights.isEmpty()) return changed
        val result = sortedMapOf<SubMuscle, Double>()
        result.putAll(exercise.subMuscleWeights.filterKeys { it.parent == null })
        val profile = profileOf(changed)
        fun add(group: MuscleGroup, level: Double) {
            val own = exercise.subMuscleWeights.filterKeys { it.parent == group }
            result += if (own.isEmpty()) share(group, level, profile) else scaled(own, level)
        }
        primary.forEach { add(it, PRIMARY) }
        (secondary - primary.toSet()).forEach { add(it, SECONDARY) }
        return changed.copy(subMuscleWeights = result)
    }

    /** Sets the weight of one region, 0 removes it. The groups follow, so both views always agree. */
    fun withSubMuscle(exercise: ExerciseEntity, muscle: SubMuscle, weight: Double): ExerciseEntity {
        val weights = (weights(exercise) - muscle + (muscle to weight)).filterValues { it > 0 }.toSortedMap()
        val levels = groupLevels(weights)
        fun ordered(previous: List<MuscleGroup>, groups: Set<MuscleGroup>) = previous.filter { it in groups } + (groups - previous.toSet()).sorted()
        return exercise.copy(
            subMuscleWeights = weights,
            primaryMuscles = ordered(exercise.primaryMuscles, levels.filterValues(::isPrimary).keys),
            secondaryMuscles = ordered(exercise.secondaryMuscles, levels.filterValues { !isPrimary(it) }.keys),
        )
    }

    /** Back to the defaults, for catalog entries including the muscle groups. */
    fun reset(exercise: ExerciseEntity): ExerciseEntity {
        val catalog = catalogEntry(exercise) ?: return exercise.copy(subMuscleWeights = emptyMap())
        return exercise.copy(
            subMuscleWeights = emptyMap(),
            primaryMuscles = catalog.primaryMuscles,
            secondaryMuscles = catalog.secondaryMuscles,
        )
    }

    private fun catalogEntry(exercise: ExerciseEntity): ExerciseEntity? =
        exercise.seedKey?.let { key -> ExerciseCatalog.entries.firstOrNull { it.seedKey == key } }

    /**
     * Brings an exercise from v1.1 up to date. The pullover now counts for the long head of the
     * triceps, everything else keeps its groups. Muscles that were changed by the user stay.
     */
    fun upgradeFromV2(exercise: ExerciseEntity): ExerciseEntity =
        if (exercise.seedKey == PULLOVER && exercise.primaryMuscles == listOf(MuscleGroup.LATS) && exercise.secondaryMuscles == listOf(MuscleGroup.UPPER_BACK)) {
            exercise.copy(secondaryMuscles = checkNotNull(catalogEntry(exercise)).secondaryMuscles)
        } else exercise

    private const val PULLOVER = "std_pullover"

    /** Only used to check that every catalog entry has its own profile. */
    internal fun hasProfile(seedKey: String): Boolean = seedKey in byKey
    internal fun profileGroups(seedKey: String): Set<MuscleGroup> = byKey.getValue(seedKey).groups()

    /** Dumbbells and single handles have no grip width. */
    internal fun hasSharedHandle(exercise: ExerciseEntity): Boolean = exercise.equipmentType != EquipmentType.DUMBBELL
}
