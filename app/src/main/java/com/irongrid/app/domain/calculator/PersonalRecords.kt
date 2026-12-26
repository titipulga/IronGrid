package com.irongrid.app.domain.calculator

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.SetType
import com.irongrid.app.domain.Format

/** A best that was beaten in one workout. */
data class PersonalRecord(val exerciseId: Long, val exerciseName: String, val value: String, val change: String)

object PersonalRecords {
    private const val EPSILON = 0.05

    /**
     * Records of a workout compared with everything logged before it. An exercise that is done for
     * the first time has nothing to beat. Exercises without any load are compared by reps.
     */
    fun of(
        sessionId: Long,
        sets: List<LoggedSet>,
        exercises: Map<Long, ExerciseEntity>,
        bodyweights: BodyweightHistory,
    ): List<PersonalRecord> {
        val working = sets.filter { it.type != SetType.WARMUP && it.reps > 0 }
        val startedAt = working.firstOrNull { it.sessionId == sessionId }?.startedAt ?: return emptyList()
        return working.filter { it.sessionId == sessionId }.groupBy { it.exerciseId }.mapNotNull { (id, now) ->
            val exercise = exercises[id] ?: return@mapNotNull null
            val before = working.filter { it.exerciseId == id && it.startedAt < startedAt }
            if (before.isEmpty()) return@mapNotNull null
            fun best(list: List<LoggedSet>) = list.mapNotNull { set ->
                StrengthCalculator.e1rm(exercise, set, bodyweights.at(Format.toDate(set.startedAt).toEpochDay()))
            }.maxOrNull()

            val strength = best(now)
            val previous = best(before)
            when {
                strength != null && previous != null ->
                    if (strength <= previous + EPSILON) null
                    else PersonalRecord(id, exercise.name, "${Format.oneDecimal(strength)} kg e1RM", "+${Format.oneDecimal(strength - previous)} kg")
                strength == null && previous == null -> {
                    val gain = now.maxOf { it.reps } - before.maxOf { it.reps }
                    if (gain <= 0) null else PersonalRecord(id, exercise.name, "${now.maxOf { it.reps }} Wdh", "+$gain Wdh")
                }
                else -> null
            }
        }
    }
}
