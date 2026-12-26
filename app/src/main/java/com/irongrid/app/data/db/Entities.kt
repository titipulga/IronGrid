package com.irongrid.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.Execution
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import kotlinx.serialization.Serializable

/** An exercise or machine including the user's personal setup for it. */
@Serializable
@Entity(
    tableName = "exercises",
    indices = [Index(value = ["seedKey"], unique = true), Index("name")],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stable key of a pre-seeded catalog entry, null for entries created by the user. */
    val seedKey: String? = null,
    val name: String,
    val brand: String = "",
    val equipmentType: EquipmentType,
    val movementPattern: MovementPattern = MovementPattern.ISOLATION,
    val primaryMuscles: List<MuscleGroup> = emptyList(),
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val baseWeightKg: Double = 0.0,
    val maxStackKg: Double? = null,
    /** 2 = plates on both sides, 1 = a single loading pin. */
    val loadingSides: Int = 2,
    /** Load relative to the reference barbell lift of the same movement pattern. */
    val strengthFactor: Double = 1.0,
    /** Share of the bodyweight that is moved, only relevant with [usesBodyweightLoad]. */
    val bodyweightFactor: Double = 0.0,
    val seatHeight: String = "",
    val padPosition: String = "",
    val pinPosition: String = "",
    val grip: String = "",
    val techniqueNote: String = "",
    val photoFileName: String? = null,
    val isArchived: Boolean = false,
    /** The bodyweight counts as load on top of the logged weight, as for pull-ups, dips and push-ups. */
    @ColumnInfo(defaultValue = "0") val usesBodyweightLoad: Boolean = false,
    /** Own share of a set per sub-region. Empty: the defaults that fit name and muscles, see MuscleProfiles. */
    @ColumnInfo(defaultValue = "") val subMuscleWeights: Map<SubMuscle, Double> = emptyMap(),
) {
    /** 0 if the bodyweight does not count, otherwise the share of it that is moved. */
    val bodyweightShare: Double
        get() = if (usesBodyweightLoad) bodyweightFactor.takeIf { it > 0.0 } ?: 1.0 else 0.0
    val isCustom: Boolean get() = seedKey == null
    val hasSetup: Boolean
        get() = listOf(seatHeight, padPosition, pinPosition, grip).any { it.isNotBlank() }
}

@Serializable
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val orderIndex: Int = 0,
)

@Serializable
@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(TemplateEntity::class, ["id"], ["templateId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("templateId"), Index("exerciseId")],
)
data class TemplateExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    val exerciseId: Long,
    val orderIndex: Int,
    val targetSets: Int = 3,
    val repMin: Int = 6,
    val repMax: Int = 10,
    val targetRir: Int = 0,
    val incrementKg: Double = 2.5,
    /** Grip, stance and angle, null to continue with the last one. */
    val executionConfig: ExecutionConfig? = null,
    /** Pause per rep in the stretched position, null without. */
    val stretchHoldSec: Int? = null,
    /** Pause per rep in the contracted position, null without. */
    val contractionHoldSec: Int? = null,
) {
    val execution: Execution get() = Execution(executionConfig, stretchHoldSec, contractionHoldSec)
}

@Serializable
@Entity(tableName = "sessions", indices = [Index("startedAt")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Informational only: deleting a template must never touch the history. */
    val templateId: Long? = null,
    val name: String,
    val startedAt: Long,
    /** Null while the workout is still running. */
    val finishedAt: Long? = null,
    val note: String = "",
)

@Serializable
@Entity(
    tableName = "session_exercises",
    foreignKeys = [
        ForeignKey(SessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val orderIndex: Int,
    val targetSets: Int = 3,
    val repMin: Int = 6,
    val repMax: Int = 10,
    val targetRir: Int = 0,
    val incrementKg: Double = 2.5,
    /** Grip, stance and angle, null for the usual execution. */
    val executionConfig: ExecutionConfig? = null,
    /** Pause per rep in the stretched position, null without. */
    val stretchHoldSec: Int? = null,
    /** Pause per rep in the contracted position, null without. */
    val contractionHoldSec: Int? = null,
) {
    val execution: Execution get() = Execution(executionConfig, stretchHoldSec, contractionHoldSec)
}

@Serializable
@Entity(
    tableName = "sets",
    foreignKeys = [
        ForeignKey(SessionExerciseEntity::class, ["id"], ["sessionExerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sessionExerciseId")],
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionExerciseId: Long,
    val orderIndex: Int,
    val type: SetType = SetType.WORKING,
    /** Bar / stack / dumbbell weight without the add-on weight. */
    val weightKg: Double? = null,
    /** Add-on weight (gym pin, extra plate) on top of [weightKg]. */
    val extraKg: Double = 0.0,
    val reps: Int? = null,
    val rir: Int? = null,
    val completed: Boolean = false,
    val completedAt: Long? = null,
    /** The three fields below are only set if this set differs from its exercise, 0 s means "no pause". */
    val executionConfig: ExecutionConfig? = null,
    val stretchHoldSec: Int? = null,
    val contractionHoldSec: Int? = null,
) {
    /** Only what differs from the exercise. */
    val ownExecution: Execution get() = Execution(executionConfig, stretchHoldSec, contractionHoldSec)
    val hasOwnExecution: Boolean get() = ownExecution != Execution()
    val totalKg: Double get() = (weightKg ?: 0.0) + extraKg
}

@Serializable
@Entity(tableName = "bodyweights")
data class BodyweightEntity(
    /** Days since 1970-01-01, one entry per day. */
    @PrimaryKey val epochDay: Long,
    val weightKg: Double,
)

data class TemplateExerciseWithExercise(
    @Embedded val item: TemplateExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
)

data class TemplateWithExercises(
    @Embedded val template: TemplateEntity,
    @Relation(entity = TemplateExerciseEntity::class, parentColumn = "id", entityColumn = "templateId")
    val exercises: List<TemplateExerciseWithExercise>,
) {
    val sortedExercises: List<TemplateExerciseWithExercise> get() = exercises.sortedBy { it.item.orderIndex }
}

data class SessionExerciseWithSets(
    @Embedded val item: SessionExerciseEntity,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: ExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId") val sets: List<SetEntity>,
) {
    val sortedSets: List<SetEntity> get() = sets.sortedBy { it.orderIndex }
}

data class SessionWithExercises(
    @Embedded val session: SessionEntity,
    @Relation(entity = SessionExerciseEntity::class, parentColumn = "id", entityColumn = "sessionId")
    val exercises: List<SessionExerciseWithSets>,
) {
    val sortedExercises: List<SessionExerciseWithSets> get() = exercises.sortedBy { it.item.orderIndex }
    val completedSets: List<SetEntity> get() = exercises.flatMap { it.sets }.filter { it.completed }
}

/** Flat row of one completed set, the input for every analysis. */
data class LoggedSet(
    val setId: Long,
    val sessionId: Long,
    val sessionName: String,
    val startedAt: Long,
    val exerciseId: Long,
    val type: SetType,
    val weightKg: Double,
    val extraKg: Double,
    val reps: Int,
    val rir: Int?,
    /** Of the set itself or of its exercise in that workout. */
    val executionConfig: ExecutionConfig? = null,
    val stretchHoldSec: Int? = null,
    val contractionHoldSec: Int? = null,
) {
    val totalKg: Double get() = weightKg + extraKg
}
