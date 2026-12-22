package com.irongrid.app.domain.calculator

/** Epley formula, extended by the reps in reserve: a set of 8 @ 2 RIR is treated like 10 reps to failure. */
object OneRepMaxCalculator {
    fun e1rm(weightKg: Double, reps: Int, rir: Int?): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        val effectiveReps = reps + (rir ?: 0)
        return weightKg * (1 + effectiveReps / 30.0)
    }

    /** Exact inverse of [e1rm]: the weight that allows [reps] with [rir] reps left in the tank. */
    fun weightFor(e1rmKg: Double, reps: Int, rir: Int): Double =
        if (e1rmKg <= 0.0) 0.0 else e1rmKg / (1 + (reps + rir) / 30.0)
}
