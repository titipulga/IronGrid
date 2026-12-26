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

/** Weekly volume targets for a whole training style, applied to every muscle group at once. */
enum class VolumePreset(val label: String, val description: String, val landmarks: VolumeLandmarks) {
    LOW_VOLUME("Low-Volume / Intensität", "Wenige harte Sätze mit 0–1 RIR oder bis zum Versagen", VolumeLandmarks(3.0, 5.0, 10.0)),
    STANDARD("Standard Hypertrophie", "Klassischer Bereich für die meisten Pläne", VolumeLandmarks(6.0, 10.0, 20.0)),
    HIGH_VOLUME("High-Volume", "Viele Sätze mit Abstand zum Versagen", VolumeLandmarks(8.0, 14.0, 24.0)),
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
    /** Overrides for single muscles, all others follow the [volumePreset]. */
    val landmarks: Map<MuscleGroup, VolumeLandmarks> = emptyMap(),
    val multipressWeightKg: Double = 15.0,
    val volumePreset: VolumePreset = VolumePreset.STANDARD,
    /** Grip, stance and angle in the workout. */
    val showExecution: Boolean = true,
    /** Pauses in the stretched and contracted position in the workout. */
    val showHolds: Boolean = true,
) {
    fun landmarksFor(muscle: MuscleGroup): VolumeLandmarks = landmarks[muscle] ?: volumePreset.landmarks

    /** Sub-regions share the targets of their group. */
    fun landmarksFor(muscle: SubMuscle): VolumeLandmarks = muscle.parent?.let(::landmarksFor) ?: volumePreset.landmarks

    companion object {
        val ALL_PLATES_KG = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 0.5)
    }
}
