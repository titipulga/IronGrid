package com.irongrid.app.domain.calculator

import kotlin.math.roundToInt

/** How the weight of an exercise can be adjusted. */
sealed interface Loading {
    data class Plates(val sides: Int, val availableKg: List<Double>) : Loading

    /** Stack, dumbbells or anything else with a fixed step. */
    data class Steps(val stepKg: Double) : Loading
}

data class WarmupSet(
    val percent: Int,
    val reps: Int,
    val weightKg: Double,
    /** Only for plate-loaded exercises. */
    val plates: PlateLoad?,
)

object WarmupCalculator {
    /** Percent of the working weight to reps: gets heavier while the reps drop, so nothing fatigues. */
    private val PROTOCOL = listOf(45 to 8, 67 to 5, 83 to 3, 93 to 1)

    /** Nobody hunts for 0.5 kg plates while warming up, so small ones only count if nothing bigger exists. */
    private const val SMALLEST_WARMUP_PLATE_KG = 2.5

    fun generate(workingKg: Double, baseKg: Double, loading: Loading): List<WarmupSet> {
        if (workingKg <= 0.0) return emptyList()
        val warmupPlates = (loading as? Loading.Plates)?.availableKg.orEmpty().let { all ->
            all.filter { it >= SMALLEST_WARMUP_PLATE_KG }.ifEmpty { all }
        }
        return PROTOCOL
            .map { (percent, reps) ->
                val raw = workingKg * percent / 100.0
                when (loading) {
                    is Loading.Plates -> {
                        val load = PlateCalculator.load(raw, baseKg, loading.sides, warmupPlates)
                        WarmupSet(percent, reps, load.achievedKg, load)
                    }
                    is Loading.Steps -> {
                        val step = loading.stepKg.coerceAtLeast(0.25)
                        val rounded = (raw / step).roundToInt().coerceAtLeast(1) * step
                        WarmupSet(percent, reps, rounded, null)
                    }
                }
            }
            // With light working weights several steps collapse onto the same load.
            .filter { it.weightKg < workingKg - 0.005 && it.weightKg > 0.0 }
            .distinctBy { (it.weightKg * 100).roundToInt() }
    }
}
