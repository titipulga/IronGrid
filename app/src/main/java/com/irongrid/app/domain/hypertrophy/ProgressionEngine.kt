package com.irongrid.app.domain.hypertrophy

import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.SetType

enum class ProgressionStatus { INCREASE, HOLD, DECREASE }

data class ProgressionResult(
    val status: ProgressionStatus,
    val completedSets: Int,
    val targetSets: Int,
    val incrementKg: Double,
    /** Weight to use next time, only set for [ProgressionStatus.INCREASE]. */
    val suggestedWeightKg: Double?,
) {
    /** The verdict can still change while planned sets are open. */
    val isProvisional: Boolean get() = completedSets < targetSets
}

/**
 * Double progression: first add reps up to the top of the range, then add weight.
 *
 * - INCREASE: all working sets reached the top of the range, or the top set reached it, beat the
 *   previous top set at the target intensity and no other set dropped out of the range.
 * - DECREASE: more than half of the working sets stayed below the range.
 * - HOLD: everything in between.
 *
 * Warm-up and drop sets are ignored.
 */
object ProgressionEngine {
    fun evaluate(
        target: SessionExerciseEntity,
        sets: List<SetEntity>,
        previousSets: List<SetEntity>,
    ): ProgressionResult? {
        val working = sets.relevant()
        val top = working.topSet() ?: return null
        val previousTop = previousSets.relevant().topSet()

        val allAtTop = working.all { it.repCount >= target.repMax }
        val beatPrevious = previousTop != null &&
            top.repCount >= target.repMax &&
            (top.rir ?: 0) >= target.targetRir &&
            working.all { it.repCount >= target.repMin } &&
            (top.totalKg > previousTop.totalKg ||
                (top.totalKg == previousTop.totalKg && top.repCount > previousTop.repCount))
        val belowRange = working.count { it.repCount < target.repMin }

        val status = when {
            allAtTop || beatPrevious -> ProgressionStatus.INCREASE
            belowRange * 2 > working.size -> ProgressionStatus.DECREASE
            else -> ProgressionStatus.HOLD
        }
        return ProgressionResult(
            status = status,
            completedSets = working.size,
            targetSets = target.targetSets,
            incrementKg = target.incrementKg,
            suggestedWeightKg = (top.totalKg + target.incrementKg).takeIf { status == ProgressionStatus.INCREASE },
        )
    }

    private val SetEntity.repCount: Int get() = reps ?: 0

    private fun List<SetEntity>.relevant() =
        filter { it.completed && it.type == SetType.WORKING && it.repCount > 0 }

    private fun List<SetEntity>.topSet(): SetEntity? =
        maxWithOrNull(compareBy<SetEntity> { it.totalKg }.thenBy { it.repCount })
}
