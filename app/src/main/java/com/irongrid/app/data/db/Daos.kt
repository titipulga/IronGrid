package com.irongrid.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.SetType
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: Long): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun get(id: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>

    @Insert
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("UPDATE exercises SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("SELECT COUNT(*) FROM session_exercises WHERE exerciseId = :id")
    suspend fun usageCount(id: Long): Int

    @Query("DELETE FROM template_exercises WHERE exerciseId = :id")
    suspend fun removeFromTemplates(id: Long)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM exercises")
    suspend fun deleteAll()
}

@Dao
interface TemplateDao {
    @Transaction
    @Query("SELECT * FROM templates ORDER BY orderIndex, id")
    fun observeAll(): Flow<List<TemplateWithExercises>>

    @Transaction
    @Query("SELECT * FROM templates WHERE id = :id")
    suspend fun get(id: Long): TemplateWithExercises?

    @Query("SELECT * FROM templates")
    suspend fun getTemplates(): List<TemplateEntity>

    @Query("SELECT * FROM template_exercises")
    suspend fun getTemplateExercises(): List<TemplateExerciseEntity>

    @Query("SELECT COALESCE(MAX(orderIndex), -1) + 1 FROM templates")
    suspend fun nextOrderIndex(): Int

    @Upsert
    suspend fun upsert(template: TemplateEntity): Long

    @Insert
    suspend fun insertTemplates(templates: List<TemplateEntity>)

    @Insert
    suspend fun insertExercises(exercises: List<TemplateExerciseEntity>)

    @Query("DELETE FROM template_exercises WHERE templateId = :templateId")
    suspend fun clearExercises(templateId: Long)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM templates")
    suspend fun deleteAll()
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): SessionEntity?

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<SessionWithExercises?>

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSession(id: Long): SessionWithExercises?

    @Transaction
    @Query("SELECT * FROM sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeHistory(): Flow<List<SessionWithExercises>>

    @Query(
        """
        SELECT s.id AS setId, w.id AS sessionId, w.name AS sessionName, w.startedAt AS startedAt,
               se.exerciseId AS exerciseId, s.type AS type, COALESCE(s.weightKg, 0) AS weightKg,
               s.extraKg AS extraKg, s.reps AS reps, s.rir AS rir,
               COALESCE(s.executionConfig, se.executionConfig) AS executionConfig,
               COALESCE(s.stretchHoldSec, se.stretchHoldSec) AS stretchHoldSec,
               COALESCE(s.contractionHoldSec, se.contractionHoldSec) AS contractionHoldSec
        FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        JOIN sessions w ON w.id = se.sessionId
        WHERE s.completed = 1 AND s.reps > 0 AND w.startedAt >= :from AND w.startedAt < :until
        ORDER BY w.startedAt, se.orderIndex, s.orderIndex
        """,
    )
    fun observeLoggedSets(from: Long, until: Long): Flow<List<LoggedSet>>

    /** Completed sets of the last finished session before [before] that contained the exercise. */
    @Query(
        """
        SELECT s.* FROM sets s
        JOIN session_exercises se ON se.id = s.sessionExerciseId
        WHERE se.exerciseId = :exerciseId AND s.completed = 1 AND se.sessionId = (
            SELECT w.id FROM sessions w
            JOIN session_exercises se2 ON se2.sessionId = w.id
            JOIN sets s2 ON s2.sessionExerciseId = se2.id
            WHERE se2.exerciseId = :exerciseId AND s2.completed = 1
              AND w.finishedAt IS NOT NULL AND w.startedAt < :before AND w.id != :sessionId
            ORDER BY w.startedAt DESC LIMIT 1
        )
        ORDER BY se.orderIndex, s.orderIndex
        """,
    )
    suspend fun previousSets(exerciseId: Long, sessionId: Long, before: Long): List<SetEntity>

    /** How the exercise was set up in the last finished workout that contained it. */
    @Query(
        """
        SELECT se.* FROM session_exercises se
        JOIN sessions w ON w.id = se.sessionId
        WHERE se.exerciseId = :exerciseId AND w.finishedAt IS NOT NULL AND w.id != :sessionId
        ORDER BY w.startedAt DESC, se.orderIndex DESC LIMIT 1
        """,
    )
    suspend fun lastPerformed(exerciseId: Long, sessionId: Long): SessionExerciseEntity?

    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Insert
    suspend fun insertSessionExercise(item: SessionExerciseEntity): Long

    @Insert
    suspend fun insertSet(set: SetEntity): Long

    @Insert
    suspend fun insertSets(sets: List<SetEntity>)

    @Insert
    suspend fun insertSessions(sessions: List<SessionEntity>)

    @Insert
    suspend fun insertSessionExercises(items: List<SessionExerciseEntity>)

    @Update
    suspend fun updateSessionExercise(item: SessionExerciseEntity)

    @Query("SELECT * FROM session_exercises WHERE id = :id")
    suspend fun getSessionExercise(id: Long): SessionExerciseEntity?

    @Query("UPDATE session_exercises SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun setExerciseOrder(id: Long, orderIndex: Int)

    @Query("DELETE FROM session_exercises WHERE id = :id")
    suspend fun deleteSessionExercise(id: Long)

    @Query("SELECT * FROM sets WHERE id = :id")
    suspend fun getSet(id: Long): SetEntity?

    @Query("SELECT * FROM sets WHERE sessionExerciseId = :sessionExerciseId ORDER BY orderIndex")
    suspend fun getSets(sessionExerciseId: Long): List<SetEntity>

    // Columns are written individually so that quick edits of different fields never overwrite each other.
    @Query("UPDATE sets SET weightKg = :weightKg WHERE id = :id")
    suspend fun setWeight(id: Long, weightKg: Double?)

    @Query("UPDATE sets SET extraKg = :extraKg WHERE id = :id")
    suspend fun setExtra(id: Long, extraKg: Double)

    @Query("UPDATE sets SET extraKg = 0 WHERE sessionExerciseId = :sessionExerciseId AND completed = 0")
    suspend fun clearOpenExtras(sessionExerciseId: Long)

    @Query("UPDATE sets SET weightKg = :weightKg WHERE sessionExerciseId = :sessionExerciseId AND completed = 0 AND type != 'WARMUP'")
    suspend fun setOpenWeights(sessionExerciseId: Long, weightKg: Double)

    @Query("UPDATE sets SET reps = :reps WHERE id = :id")
    suspend fun setReps(id: Long, reps: Int?)

    /** Atomic step, so rapid taps are never lost. [fallback] is used while the field is empty. */
    @Query("UPDATE sets SET reps = MAX(0, COALESCE(reps + :delta, :fallback)) WHERE id = :id")
    suspend fun stepReps(id: Long, delta: Int, fallback: Int)

    @Query("UPDATE sets SET rir = :rir WHERE id = :id")
    suspend fun setRir(id: Long, rir: Int?)

    @Query("UPDATE sets SET type = :type, rir = :rir WHERE id = :id")
    suspend fun setType(id: Long, type: SetType, rir: Int?)

    @Query("UPDATE session_exercises SET executionConfig = :execution, stretchHoldSec = :stretch, contractionHoldSec = :contraction WHERE id = :id")
    suspend fun setExerciseExecution(id: Long, execution: ExecutionConfig?, stretch: Int?, contraction: Int?)

    @Query("UPDATE sets SET executionConfig = :execution, stretchHoldSec = :stretch, contractionHoldSec = :contraction WHERE id = :id")
    suspend fun setSetExecution(id: Long, execution: ExecutionConfig?, stretch: Int?, contraction: Int?)

    @Query("UPDATE sets SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun setSetOrder(id: Long, orderIndex: Int)

    @Update
    suspend fun updateSet(set: SetEntity)

    @Query("DELETE FROM sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query(
        """DELETE FROM sets WHERE completed = 0 AND sessionExerciseId IN
           (SELECT id FROM session_exercises WHERE sessionId = :sessionId)""",
    )
    suspend fun deleteOpenSets(sessionId: Long)

    @Query(
        """DELETE FROM session_exercises WHERE sessionId = :sessionId
           AND id NOT IN (SELECT sessionExerciseId FROM sets)""",
    )
    suspend fun deleteEmptyExercises(sessionId: Long)

    @Query("UPDATE sessions SET finishedAt = :finishedAt WHERE id = :id")
    suspend fun setFinished(id: Long, finishedAt: Long?)

    @Query("UPDATE sessions SET name = :name, note = :note WHERE id = :id")
    suspend fun setSessionMeta(id: Long, name: String, note: String)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM sessions")
    suspend fun getSessions(): List<SessionEntity>

    @Query("SELECT * FROM session_exercises")
    suspend fun getSessionExercises(): List<SessionExerciseEntity>

    @Query("SELECT * FROM sets")
    suspend fun getAllSets(): List<SetEntity>

    @Transaction
    @Query("SELECT * FROM sessions WHERE finishedAt IS NOT NULL ORDER BY startedAt")
    suspend fun getFinishedSessions(): List<SessionWithExercises>

    @Query("DELETE FROM sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface BodyweightDao {
    @Query("SELECT * FROM bodyweights ORDER BY epochDay")
    fun observeAll(): Flow<List<BodyweightEntity>>

    @Query("SELECT * FROM bodyweights ORDER BY epochDay")
    suspend fun getAll(): List<BodyweightEntity>

    @Upsert
    suspend fun upsert(entry: BodyweightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<BodyweightEntity>)

    @Query("DELETE FROM bodyweights WHERE epochDay = :epochDay")
    suspend fun delete(epochDay: Long)

    @Query("DELETE FROM bodyweights")
    suspend fun deleteAll()
}
