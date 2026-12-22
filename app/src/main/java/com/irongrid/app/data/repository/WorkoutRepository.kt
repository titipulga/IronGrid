package com.irongrid.app.data.repository

import androidx.room.withTransaction
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.SetType
import kotlinx.coroutines.flow.Flow

enum class CompletionResult { COMPLETED, REOPENED, MISSING_WEIGHT, MISSING_REPS }

class WorkoutRepository(
    private val db: IronGridDatabase,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.workoutDao()

    val activeSession: Flow<SessionEntity?> = dao.observeActive()
    val history: Flow<List<SessionWithExercises>> = dao.observeHistory()

    fun session(id: Long): Flow<SessionWithExercises?> = dao.observeSession(id)

    /** Completed sets including those of a running workout, warm-ups included. */
    fun loggedSets(from: Long = 0, until: Long = Long.MAX_VALUE): Flow<List<LoggedSet>> =
        dao.observeLoggedSets(from, until)

    suspend fun previousSets(exerciseId: Long, sessionId: Long, before: Long): List<SetEntity> =
        dao.previousSets(exerciseId, sessionId, before)

    /** Starts an empty workout or one from a template. A workout that is already running wins. */
    suspend fun start(templateId: Long?, defaultName: String): Long = db.withTransaction {
        dao.getActive()?.let { return@withTransaction it.id }
        val template = templateId?.let { db.templateDao().get(it) }
        val sessionId = dao.insertSession(
            SessionEntity(
                templateId = template?.template?.id,
                name = template?.template?.name ?: defaultName,
                startedAt = now(),
            ),
        )
        template?.sortedExercises?.forEachIndexed { index, (item, _) ->
            addExercise(
                SessionExerciseEntity(
                    sessionId = sessionId,
                    exerciseId = item.exerciseId,
                    orderIndex = index,
                    targetSets = item.targetSets,
                    repMin = item.repMin,
                    repMax = item.repMax,
                    targetRir = item.targetRir,
                    incrementKg = item.incrementKg,
                ),
            )
        }
        sessionId
    }

    /** Adds an exercise with its planned, still empty working sets. */
    private suspend fun addExercise(item: SessionExerciseEntity) {
        val id = dao.insertSessionExercise(item)
        dao.insertSets(
            List(item.targetSets) { SetEntity(sessionExerciseId = id, orderIndex = it, rir = item.targetRir) },
        )
    }

    suspend fun addExercises(sessionId: Long, exerciseIds: List<Long>, incrementKg: Double) = db.withTransaction {
        val session = dao.getSession(sessionId) ?: return@withTransaction
        val start = (session.exercises.maxOfOrNull { it.item.orderIndex } ?: -1) + 1
        exerciseIds.forEachIndexed { index, exerciseId ->
            addExercise(
                SessionExerciseEntity(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    orderIndex = start + index,
                    incrementKg = incrementKg,
                ),
            )
        }
    }

    suspend fun removeExercise(sessionExerciseId: Long) = dao.deleteSessionExercise(sessionExerciseId)

    suspend fun updateTargets(item: SessionExerciseEntity) = dao.updateSessionExercise(item)

    suspend fun moveExercise(sessionId: Long, sessionExerciseId: Long, delta: Int) = db.withTransaction {
        val ids = dao.getSession(sessionId)?.sortedExercises?.map { it.item.id }?.toMutableList()
            ?: return@withTransaction
        val from = ids.indexOf(sessionExerciseId)
        val to = from + delta
        if (from < 0 || to !in ids.indices) return@withTransaction
        ids.add(to, ids.removeAt(from))
        ids.forEachIndexed { index, id -> dao.setExerciseOrder(id, index) }
    }

    /** New set at the end, the weight is carried over from the last set of the same kind. */
    suspend fun addSet(sessionExerciseId: Long) = db.withTransaction {
        val item = dao.getSessionExercise(sessionExerciseId) ?: return@withTransaction
        val sets = dao.getSets(sessionExerciseId)
        val last = sets.lastOrNull { it.type == SetType.WORKING }
        dao.insertSet(
            SetEntity(
                sessionExerciseId = sessionExerciseId,
                orderIndex = (sets.maxOfOrNull { it.orderIndex } ?: -1) + 1,
                weightKg = last?.weightKg,
                extraKg = last?.extraKg ?: 0.0,
                rir = item.targetRir,
            ),
        )
    }

    /** Puts warm-up sets in front and replaces warm-ups that have not been done yet. */
    suspend fun insertWarmups(sessionExerciseId: Long, warmups: List<Pair<Double, Int>>) = db.withTransaction {
        val existing = dao.getSets(sessionExerciseId)
        val open = existing.filter { it.type == SetType.WARMUP && !it.completed }
        open.forEach { dao.deleteSet(it.id) }
        val (done, others) = (existing - open.toSet()).partition { it.type == SetType.WARMUP }
        var index = 0
        done.forEach { dao.setSetOrder(it.id, index++) }
        dao.insertSets(
            warmups.map { (weight, reps) ->
                SetEntity(
                    sessionExerciseId = sessionExerciseId,
                    orderIndex = index++,
                    type = SetType.WARMUP,
                    weightKg = weight,
                    reps = reps,
                )
            },
        )
        others.forEach { dao.setSetOrder(it.id, index++) }
    }

    suspend fun deleteSet(id: Long) = dao.deleteSet(id)
    suspend fun setWeight(id: Long, weightKg: Double?) = dao.setWeight(id, weightKg)
    suspend fun setExtra(id: Long, extraKg: Double) = dao.setExtra(id, extraKg.coerceAtLeast(0.0))
    suspend fun clearOpenExtras(sessionExerciseId: Long) = dao.clearOpenExtras(sessionExerciseId)
    suspend fun setReps(id: Long, reps: Int?) = dao.setReps(id, reps)
    suspend fun stepReps(id: Long, delta: Int, fallback: Int) = dao.stepReps(id, delta, fallback)
    suspend fun setRir(id: Long, rir: Int?) = dao.setRir(id, rir)

    suspend fun cycleType(id: Long) = db.withTransaction {
        val set = dao.getSet(id) ?: return@withTransaction
        val item = dao.getSessionExercise(set.sessionExerciseId) ?: return@withTransaction
        val next = set.type.next()
        // Intensity is meaningless for warm-ups; restore the target when switching back.
        dao.setType(id, next, if (next == SetType.WARMUP) null else set.rir ?: item.targetRir)
    }

    /** Applies the recommended total weight to all open working and drop sets. */
    suspend fun applyWeight(sessionExerciseId: Long, totalKg: Double) = db.withTransaction {
        dao.clearOpenExtras(sessionExerciseId)
        dao.setOpenWeights(sessionExerciseId, totalKg)
    }

    /** Checks a set off or reopens it. Empty fields are filled with the values of the last workout. */
    suspend fun toggleCompleted(
        id: Long,
        equipment: EquipmentType,
        ghost: SetEntity?,
    ): CompletionResult = db.withTransaction {
        val set = dao.getSet(id) ?: return@withTransaction CompletionResult.REOPENED
        if (set.completed) {
            dao.updateSet(set.copy(completed = false, completedAt = null))
            return@withTransaction CompletionResult.REOPENED
        }
        val useGhostWeight = set.weightKg == null && ghost != null
        val weight = set.weightKg ?: ghost?.weightKg ?: 0.0.takeIf { equipment == EquipmentType.BODYWEIGHT }
        val reps = set.reps ?: ghost?.reps
        when {
            weight == null -> CompletionResult.MISSING_WEIGHT
            reps == null || reps <= 0 -> CompletionResult.MISSING_REPS
            else -> {
                dao.updateSet(
                    set.copy(
                        weightKg = weight,
                        extraKg = if (useGhostWeight && set.extraKg == 0.0) ghost!!.extraKg else set.extraKg,
                        reps = reps,
                        completed = true,
                        completedAt = now(),
                    ),
                )
                CompletionResult.COMPLETED
            }
        }
    }

    /**
     * Drops everything that was not done and closes the workout.
     * Returns false if nothing was logged, in that case the workout is discarded.
     */
    suspend fun finish(sessionId: Long): Boolean = db.withTransaction {
        dao.deleteOpenSets(sessionId)
        dao.deleteEmptyExercises(sessionId)
        val session = dao.getSession(sessionId) ?: return@withTransaction false
        if (session.exercises.isEmpty()) {
            dao.deleteSession(sessionId)
            false
        } else {
            // Editing a past workout must not change its duration.
            if (session.session.finishedAt == null) dao.setFinished(sessionId, now())
            true
        }
    }

    suspend fun rename(sessionId: Long, name: String, note: String) = dao.setSessionMeta(sessionId, name, note)
    suspend fun delete(sessionId: Long) = dao.deleteSession(sessionId)
}
