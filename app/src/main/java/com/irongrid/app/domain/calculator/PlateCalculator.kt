package com.irongrid.app.domain.calculator

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

data class PlateLoad(
    val targetKg: Double,
    val baseKg: Double,
    val sides: Int,
    /** Plates of one side, heaviest first. */
    val perSide: List<Double>,
) {
    val perSideKg: Double get() = perSide.sum()
    val achievedKg: Double get() = baseKg + perSideKg * sides
    val differenceKg: Double get() = achievedKg - targetKg
    val isExact: Boolean get() = abs(differenceKg) < 0.005
}

object PlateCalculator {
    /** Every common plate is a multiple of 0.25 kg. */
    private const val UNIT_KG = 0.25
    private const val MAX_PER_SIDE_KG = 750.0

    /**
     * Finds the plates that come closest to [targetKg], using as few plates as possible.
     *
     * A greedy choice fails for incomplete plate sets (30 kg from 25s and 15s is 2 × 15, not 25),
     * therefore this solves the underlying coin-change problem.
     */
    fun load(targetKg: Double, baseKg: Double, sides: Int, availableKg: Collection<Double>): PlateLoad {
        require(sides == 1 || sides == 2) { "sides must be 1 or 2" }
        val perSideTarget = ((targetKg - baseKg) / sides).coerceAtMost(MAX_PER_SIDE_KG)
        val plates = availableKg.map { (it / UNIT_KG).roundToInt() }.filter { it > 0 }.distinct().sortedDescending()
        if (perSideTarget <= 0.0 || plates.isEmpty()) return PlateLoad(targetKg, baseKg, sides, emptyList())

        val limit = ceil(perSideTarget / UNIT_KG).toInt() + plates.first()
        val count = IntArray(limit + 1) { Int.MAX_VALUE }
        count[0] = 0
        for (sum in 1..limit) {
            for (plate in plates) {
                if (plate <= sum && count[sum - plate] != Int.MAX_VALUE) {
                    count[sum] = minOf(count[sum], count[sum - plate] + 1)
                }
            }
        }

        // Ascending search with a strict comparison: on a tie the lighter load wins.
        var best = 0
        var bestDiff = perSideTarget
        for (sum in 1..limit) {
            if (count[sum] == Int.MAX_VALUE) continue
            val diff = abs(sum * UNIT_KG - perSideTarget)
            if (diff < bestDiff - 1e-9) {
                best = sum
                bestDiff = diff
            }
        }

        val result = mutableListOf<Double>()
        var rest = best
        while (rest > 0) {
            val plate = plates.first { it <= rest && count[rest - it] == count[rest] - 1 }
            result += plate * UNIT_KG
            rest -= plate
        }
        return PlateLoad(targetKg, baseKg, sides, result.sortedDescending())
    }

    fun total(baseKg: Double, perSide: Collection<Double>, sides: Int): Double = baseKg + perSide.sum() * sides
}
