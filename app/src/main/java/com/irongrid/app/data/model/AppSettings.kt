package com.irongrid.app.data.model

import kotlinx.serialization.Serializable

/**
 * Weekly set landmarks for one muscle group.
 *
 * Below [mev] the volume only maintains, from [optimalMin] to [optimalMax] it is optimal,
 * above [optimalMax] recovery becomes the limiting factor.
 */
@Serializable
data class VolumeLandmarks(
    val mev: Double = 6.0,
    val optimalMin: Double = 10.0,
    val optimalMax: Double = 20.0,
) {
    /** Keeps the three thresholds ordered, whatever was entered or imported. */
    fun normalized(): VolumeLandmarks {
        val max = optimalMax.coerceIn(1.0, 60.0)
        val min = optimalMin.coerceIn(0.5, max)
        return VolumeLandmarks(mev.coerceIn(0.5, min), min, max)
    }
}

@Serializable
data class AppSettings(
    val restTimerSeconds: Int = 150,
    val autoStartTimer: Boolean = true,
    val intensityDisplay: IntensityDisplay = IntensityDisplay.RIR,
    val defaultIncrementKg: Double = 2.5,
    val availablePlatesKg: List<Double> = ALL_PLATES_KG,
    val secondarySetWeight: Double = 0.5,
    val sex: Sex = Sex.UNSPECIFIED,
    /** Only muscles that differ from [VolumeLandmarks] defaults are stored. */
    val landmarks: Map<MuscleGroup, VolumeLandmarks> = emptyMap(),
    val multipressWeightKg: Double = 15.0,
) {
    fun landmarksFor(muscle: MuscleGroup): VolumeLandmarks = landmarks[muscle] ?: DEFAULT_LANDMARKS

    companion object {
        val ALL_PLATES_KG = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 0.5)
        val DEFAULT_LANDMARKS = VolumeLandmarks()
    }
}
