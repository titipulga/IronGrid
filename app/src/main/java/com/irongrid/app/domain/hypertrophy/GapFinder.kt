package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.ExecutionOption.GRIP_CLOSE
import com.irongrid.app.data.model.ExecutionOption.GRIP_WIDE
import com.irongrid.app.data.model.ExecutionOption.KNEE_BENT
import com.irongrid.app.data.model.ExecutionOption.NEUTRAL_GRIP
import com.irongrid.app.data.model.ExecutionOption.OVERHAND
import com.irongrid.app.data.model.ExecutionOption.STANCE_CLOSE
import com.irongrid.app.data.model.ExecutionOption.STANCE_WIDE
import com.irongrid.app.data.model.ExecutionOption.TOES_IN
import com.irongrid.app.data.model.ExecutionOption.TOES_OUT
import com.irongrid.app.data.model.ExecutionOption.UNDERHAND
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle

/** One way to train a neglected region. */
data class Suggestion(
    val exerciseId: Long,
    val exerciseName: String,
    val note: String,
    /** Changes to the usual execution that make the exercise fit, for example "Breit". */
    val changes: List<String> = emptyList(),
    /** The exercise is already part of the training, only the execution changes. */
    val isTweak: Boolean = false,
) {
    val title: String
        get() = (listOf(exerciseName) + changes).joinToString(" · ")
}

/** Finds exercises, or a different grip or stance, for regions that get too little work. */
object GapFinder {
    /** An exercise is only worth suggesting if the region gets at least half a set out of it. */
    const val MIN_WEIGHT = 0.5

    /** A new grip has to add at least this much to be more than a detail. */
    private const val MIN_GAIN = 0.15

    internal class Tip(val key: String, val note: String, vararg val options: ExecutionOption)

    /** Machines and cables first, they are easier on the joints and simple to load. */
    internal val tips: Map<SubMuscle, List<Tip>> = mapOf(
        SubMuscle.UPPER_CHEST to listOf(
            Tip("gym80_incline_press", "geführt, Griffe auf Höhe der oberen Brust"),
            Tip("std_cable_fly_low", "Hände von der Hüfte bis auf Augenhöhe führen"),
            Tip("std_incline_bench_press", "15–30° genügen, steiler übernimmt die Schulter"),
        ),
        SubMuscle.MID_CHEST to listOf(
            Tip("gym80_chest_press", "Griffe auf Brustmitte"),
            Tip("gym80_pec_deck", "viel Dehnung, kaum Trizeps"),
            Tip("std_db_bench_press", "tiefer als mit der Langhantel"),
        ),
        SubMuscle.LOWER_CHEST to listOf(
            Tip("gym80_decline_press", "drückt nach vorn unten"),
            Tip("std_cable_fly_high", "Hände vor der Hüfte zusammenführen"),
            Tip("std_dips", "Oberkörper leicht nach vorn lehnen"),
        ),
        SubMuscle.SERRATUS to listOf(
            Tip("std_serratus_press", "Arme gestreckt, nur die Schulterblätter nach vorn schieben"),
            Tip("std_cable_pullover", "oben weit dehnen"),
            Tip("std_pullover", "geführt, volle Streckung über Kopf"),
            Tip("std_push_up_plus", "oben den Rücken rund nach oben drücken"),
        ),
        SubMuscle.FRONT_DELT to listOf(
            Tip("gym80_shoulder_press", "geführt, Rücken bleibt angelehnt"),
            Tip("gym80_incline_press", "trainiert die obere Brust gleich mit"),
            Tip("std_db_shoulder_press", "Ellbogen leicht vor dem Körper"),
        ),
        SubMuscle.SIDE_DELT to listOf(
            Tip("gym80_lateral_raise", "Druck über die Ellbogen, nicht über die Hände"),
            Tip("std_cable_lateral_raise", "Spannung schon in der Dehnung"),
            Tip("std_db_lateral_raise", "leicht vorgelehnt, Arme etwas vor dem Körper"),
        ),
        SubMuscle.REAR_DELT to listOf(
            Tip("gym80_reverse_fly", "Schulterblätter ruhig halten"),
            Tip("std_face_pull", "zur Stirn ziehen, Ellbogen hoch"),
            Tip("gym80_row_seated", "Ellbogen nach außen führen", OVERHAND, GRIP_WIDE),
        ),
        SubMuscle.UPPER_TRAP to listOf(
            Tip("gym80_shrugs", "oben 1 s halten"),
            Tip("std_face_pull", "höherer Zug trifft den Nacken mit"),
            Tip("std_shrugs", "gerade nach oben, nicht kreisen"),
        ),
        SubMuscle.MID_TRAP to listOf(
            Tip("gym80_row_seated", "Schulterblätter bewusst zusammenziehen", OVERHAND, GRIP_WIDE),
            Tip("std_y_raise", "leicht, mit langen Armen"),
            Tip("std_barbell_row", "zum unteren Brustbein ziehen", GRIP_WIDE),
        ),
        SubMuscle.LOWER_TRAP to listOf(
            Tip("std_y_raise", "Arme in Y-Form nach oben außen"),
            Tip("gym80_lat_pulldown", "zuerst die Schulterblätter nach unten ziehen"),
            Tip("std_face_pull", "am Ende die Hände nach oben drehen"),
        ),
        SubMuscle.LATS to listOf(
            Tip("gym80_lat_pulldown", "Ellbogen zur Hüfte ziehen"),
            Tip("std_cable_pullover", "Lat ohne Bizeps als Bremse"),
            Tip("std_cable_row", "Ellbogen eng am Körper", NEUTRAL_GRIP, GRIP_CLOSE),
            Tip("std_pull_up", "unten ganz aushängen"),
        ),
        SubMuscle.TERES_MAJOR to listOf(
            Tip("gym80_lat_pulldown", "bis zur oberen Brust ziehen", GRIP_WIDE),
            Tip("std_cable_row", "vorn weit dehnen", NEUTRAL_GRIP, GRIP_CLOSE),
            Tip("std_pull_up", "kontrolliert ablassen", GRIP_WIDE),
        ),
        SubMuscle.RHOMBOIDS to listOf(
            Tip("gym80_row_seated", "am Ende 1 s zusammenziehen"),
            Tip("std_cable_row", "vorn die Schulterblätter auseinanderziehen lassen"),
            Tip("gym80_tbar_row", "mit Brustauflage bleibt der untere Rücken frisch"),
        ),
        SubMuscle.LOWER_BACK to listOf(
            Tip("gym80_back_extension", "langsam und ohne Schwung"),
            Tip("gym80_tbar_row", "hält den Rücken statisch auf Spannung"),
            Tip("std_romanian_deadlift", "Rücken gerade, Hüfte weit nach hinten"),
        ),
        SubMuscle.BICEPS_LONG to listOf(
            Tip("gym80_biceps_curl", "enger Griff betont den langen Kopf", GRIP_CLOSE),
            Tip("std_incline_curl", "Arme hängen hinter dem Körper, volle Dehnung"),
            Tip("std_ez_curl", "Ellbogen bleiben am Körper", GRIP_CLOSE),
        ),
        SubMuscle.BICEPS_SHORT to listOf(
            Tip("gym80_biceps_curl", "Oberarm liegt vor dem Körper auf"),
            Tip("std_scott_curl", "unten nicht ganz durchfedern"),
            Tip("std_ez_curl", "breiter Griff betont den kurzen Kopf", GRIP_WIDE),
        ),
        SubMuscle.BRACHIALIS to listOf(
            Tip("gym80_biceps_curl", "Daumen zeigen nach oben", NEUTRAL_GRIP),
            Tip("std_hammer_curl", "ohne Schwung"),
            Tip("std_reverse_curl", "leichter als normale Curls"),
        ),
        SubMuscle.TRICEPS_LONG to listOf(
            Tip("std_overhead_triceps", "Arm über Kopf, nur so wird der lange Kopf ganz gedehnt"),
            Tip("std_cable_pullover", "Trizeps hält und streckt mit"),
            Tip("std_cable_pushdown", "mit dem Seil unten nach hinten ziehen", NEUTRAL_GRIP),
        ),
        SubMuscle.TRICEPS_LATERAL to listOf(
            Tip("std_cable_pushdown", "unten 1 s durchstrecken"),
            Tip("gym80_triceps_press", "geführt und schwer ladbar"),
            Tip("std_dips", "Oberkörper aufrecht"),
        ),
        SubMuscle.TRICEPS_MEDIAL to listOf(
            Tip("std_cable_pushdown", "Untergriff, ganz durchstrecken", UNDERHAND),
            Tip("gym80_triceps_press", "letztes Drittel bewusst strecken"),
            Tip("std_dips", "oben ganz durchdrücken"),
        ),
        SubMuscle.FOREARM_FLEXORS to listOf(
            Tip("gym80_biceps_curl", "Griff fest umschließen, Handgelenke gerade"),
            Tip("std_wrist_curl", "Unterarm auflegen, Hanteln bis in die Finger rollen lassen"),
            Tip("std_shrugs", "ohne Zughilfen greifen"),
        ),
        SubMuscle.FOREARM_EXTENSORS to listOf(
            Tip("gym80_biceps_curl", "Obergriff, leichter als sonst", OVERHAND),
            Tip("std_reverse_curl", "Handgelenke gerade halten"),
            Tip("std_hammer_curl", "trifft den Brachialis gleich mit"),
        ),
        SubMuscle.RECTUS_ABDOMINIS to listOf(
            Tip("gym80_ab_crunch", "Rippen zum Becken einrollen"),
            Tip("std_cable_crunch", "Hüfte bleibt ruhig"),
            Tip("std_hanging_leg_raise", "Becken am Ende aufrollen"),
        ),
        SubMuscle.OBLIQUES to listOf(
            Tip("gym80_torso_rotation", "langsam, ohne Schwung drehen"),
            Tip("std_woodchop", "aus dem Rumpf drehen, Arme bleiben lang"),
            Tip("std_hanging_leg_raise", "Knie abwechselnd zur Seite ziehen"),
        ),
        SubMuscle.GLUTE_MAX to listOf(
            Tip("gym80_glute_kickback", "oben 1 s anspannen"),
            Tip("gym80_leg_press_45", "Füße hoch, tief ablassen", STANCE_WIDE),
            Tip("std_hip_thrust", "Kinn zur Brust, oben voll strecken"),
            Tip("std_romanian_deadlift", "volle Dehnung in der Hüfte"),
        ),
        SubMuscle.GLUTE_MED to listOf(
            Tip("gym80_abductor", "Oberkörper leicht nach vorn lehnen"),
            Tip("std_cable_abduction", "Becken gerade halten"),
            Tip("std_hip_thrust", "Knie nach außen drücken", STANCE_WIDE, TOES_OUT),
            Tip("std_bulgarian_split_squat", "Becken nicht zur Seite kippen lassen"),
        ),
        SubMuscle.RECTUS_FEMORIS to listOf(
            Tip("gym80_leg_extension", "Lehne weit zurück, Hüfte gestreckt"),
            Tip("gym80_hack_squat", "Füße tief auf der Platte"),
            Tip("std_bulgarian_split_squat", "aufrecht, hinteres Bein gestreckt nach hinten"),
        ),
        SubMuscle.VASTUS_LATERALIS to listOf(
            Tip("gym80_leg_press_45", "enger Stand, tief ablassen", STANCE_CLOSE),
            Tip("gym80_hack_squat", "Knie weit nach vorn"),
            Tip("gym80_leg_extension", "Zehen leicht nach innen", TOES_IN),
        ),
        SubMuscle.VASTUS_MEDIALIS to listOf(
            Tip("gym80_hack_squat", "so tief wie möglich"),
            Tip("gym80_leg_extension", "oben voll strecken und halten", TOES_OUT),
            Tip("std_pendulum_squat", "tiefe Kniebeugung ohne Last auf dem Rücken"),
        ),
        SubMuscle.HAMSTRINGS_OUTER to listOf(
            Tip("gym80_leg_curl_lying", "Zehen leicht nach außen", TOES_OUT),
            Tip("gym80_leg_curl_seated", "Zehen leicht nach außen", TOES_OUT),
            Tip("std_romanian_deadlift", "dehnt die Beinbeuger unter Last"),
        ),
        SubMuscle.HAMSTRINGS_INNER to listOf(
            Tip("gym80_leg_curl_seated", "vorgelehnt sitzen, mehr Dehnung"),
            Tip("gym80_leg_curl_lying", "Zehen leicht nach innen", TOES_IN),
            Tip("std_romanian_deadlift", "langsam ablassen"),
        ),
        SubMuscle.ADDUCTORS to listOf(
            Tip("gym80_adductor", "außen 2 s dehnen"),
            Tip("gym80_leg_press_45", "breiter Stand, Zehen nach außen", STANCE_WIDE, TOES_OUT),
            Tip("std_squat", "breiter Stand, tief gehen", STANCE_WIDE),
        ),
        SubMuscle.ABDUCTORS to listOf(
            Tip("gym80_abductor", "außen 1 s halten"),
            Tip("std_cable_abduction", "einbeinig am tiefen Block"),
            Tip("std_band_walk", "gut zum Aufwärmen vor dem Beintraining"),
        ),
        SubMuscle.CALF_INNER to listOf(
            Tip("gym80_calf_standing", "unten 2 s dehnen", TOES_OUT),
            Tip("std_leg_press_calf", "Knie gestreckt, voller Weg", TOES_OUT),
            Tip("std_calf_raise_single", "auf einer Stufe, freie Hand hält das Gleichgewicht"),
        ),
        SubMuscle.CALF_OUTER to listOf(
            Tip("gym80_calf_standing", "unten 2 s dehnen", TOES_IN),
            Tip("std_leg_press_calf", "Knie gestreckt, voller Weg", TOES_IN),
            Tip("std_calf_raise_single", "auf einer Stufe, freie Hand hält das Gleichgewicht"),
        ),
        SubMuscle.SOLEUS to listOf(
            Tip("gym80_calf_seated", "gebeugte Knie nehmen den Gastrocnemius heraus"),
            Tip("std_leg_press_calf", "Knie deutlich gebeugt lassen", KNEE_BENT),
            Tip("std_calf_raise_seated", "Hantel auf dem Knie, Fußballen auf einer Scheibe"),
        ),
    )

    /**
     * Up to [limit] suggestions for a region. If an exercise from [performed] can reach the region
     * with another grip or stance, that comes first: it costs nothing extra.
     */
    fun suggestions(
        muscle: SubMuscle,
        exercises: Collection<ExerciseEntity>,
        performed: List<LoggedSet> = emptyList(),
        limit: Int = 4,
    ): List<Suggestion> {
        val tweak = tweak(muscle, exercises, performed)
        val available = exercises.filter { !it.isArchived && it.seedKey != null }.associateBy { it.seedKey }
        val catalog = tips.getValue(muscle).mapNotNull { tip ->
            available[tip.key]?.takeIf { it.id != tweak?.exerciseId }?.let { exercise ->
                Suggestion(exercise.id, exercise.name, tip.note, ExecutionEngine.tags(exercise, ExecutionConfig.of(*tip.options)))
            }
        }
        return (listOfNotNull(tweak) + catalog).take(limit)
    }

    private fun tweak(muscle: SubMuscle, exercises: Collection<ExerciseEntity>, performed: List<LoggedSet>): Suggestion? {
        val byId = exercises.associateBy { it.id }
        val current = performed.filter { it.type != SetType.WARMUP }.groupBy { it.exerciseId }.mapValues { it.value.last().executionConfig }
        return current.mapNotNull { (id, execution) ->
            val exercise = byId[id] ?: return@mapNotNull null
            val before = ExecutionEngine.weights(exercise, execution)[muscle] ?: 0.0
            changes(exercise, execution ?: ExecutionConfig.DEFAULT)
                .map { change -> change to (ExecutionEngine.weights(exercise, change)[muscle] ?: 0.0) }
                .filter { (_, weight) -> weight >= MIN_WEIGHT && weight - before >= MIN_GAIN }
                // Few changes first: the second one has to be worth it.
                .maxByOrNull { (change, weight) -> weight - before - 0.05 * (change.options - execution?.options.orEmpty().toSet()).size }
                ?.let { (change, weight) -> Triple(exercise, change, weight - before) }
        }.maxByOrNull { it.third }?.let { (exercise, change, _) ->
            val previous = current[exercise.id]?.options.orEmpty().toSet()
            val changes = ExecutionEngine.tags(exercise, ExecutionConfig.of(change.options - previous))
            Suggestion(exercise.id, exercise.name, "machst du schon, nur anders ausführen", changes, isTweak = true)
        }
    }

    /** Every execution that differs from [current] in one or two categories. */
    private fun changes(exercise: ExerciseEntity, current: ExecutionConfig): List<ExecutionConfig> {
        val choices = ExecutionEngine.choices(exercise)
        val single = choices.flatMap { choice -> choice.options.map { current + it } }
        val double = choices.flatMapIndexed { index, first ->
            choices.drop(index + 1).flatMap { second -> first.options.flatMap { a -> second.options.map { b -> current + a + b } } }
        }
        return (single + double).distinct() - current
    }
}
