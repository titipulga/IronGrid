package com.irongrid.app

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.hypertrophy.ProgressionEngine
import com.irongrid.app.domain.hypertrophy.ProgressionStatus
import com.irongrid.app.domain.hypertrophy.VolumeCalculator
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.ui.components.axisTicks
import com.irongrid.app.ui.components.body.BodyGeometry
import com.irongrid.app.ui.components.body.BodySide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HypertrophyTest {
    private val bench = ExerciseEntity(
        id = 1,
        name = "Bank",
        equipmentType = EquipmentType.BARBELL,
        primaryMuscles = listOf(MuscleGroup.CHEST),
        secondaryMuscles = listOf(MuscleGroup.TRICEPS),
    )

    private fun logged(count: Int, type: SetType = SetType.WORKING) =
        List(count) { LoggedSet(it.toLong(), 1, "A", 0, 1, type, 100.0, 0.0, 8, 0) }

    private fun volume(sets: List<LoggedSet>, settings: AppSettings = AppSettings()) =
        VolumeCalculator.weekly(sets, mapOf(1L to bench), settings)

    @Test
    fun `primary muscles get full and secondary half sets, warm-ups none`() {
        val result = volume(logged(5) + logged(3, SetType.WARMUP))
        assertEquals(5.0, result.muscles.getValue(MuscleGroup.CHEST).sets, 0.0)
        assertEquals(2.5, result.muscles.getValue(MuscleGroup.TRICEPS).sets, 0.0)
        assertEquals(5, result.workingSets)
        assertEquals(2, result.trainedMuscles)
    }

    @Test
    fun `secondary weighting can be switched off`() {
        val result = volume(logged(5), AppSettings(secondarySetWeight = 0.0))
        assertEquals(0.0, result.muscles.getValue(MuscleGroup.TRICEPS).sets, 0.0)
        assertTrue(result.muscles.getValue(MuscleGroup.TRICEPS).contributions.isEmpty())
    }

    @Test
    fun `zones match the landmark borders`() {
        val zones = listOf(0.0, 0.5, 5.5, 6.0, 9.5, 10.0, 20.0, 20.5).map { VolumeZone.of(it, VolumeLandmarks()) }
        assertEquals(
            listOf(
                VolumeZone.UNTRAINED, VolumeZone.LOW, VolumeZone.LOW, VolumeZone.MODERATE,
                VolumeZone.MODERATE, VolumeZone.OPTIMAL, VolumeZone.OPTIMAL, VolumeZone.HIGH,
            ),
            zones,
        )
    }

    private fun zones(preset: VolumePreset, vararg sets: Double) = sets.map { VolumeZone.of(it, preset.landmarks) }

    @Test
    fun `presets move all zone borders`() {
        val all = VolumeZone.entries
        fun pairs(vararg zones: VolumeZone) = zones.flatMap { listOf(it, it) }
        val expected = listOf(VolumeZone.UNTRAINED) + pairs(VolumeZone.LOW, VolumeZone.MODERATE, VolumeZone.OPTIMAL) + VolumeZone.HIGH
        assertEquals(expected, zones(VolumePreset.LOW_VOLUME, 0.0, 0.5, 2.5, 3.0, 4.5, 5.0, 10.0, 10.5))
        assertEquals(expected, zones(VolumePreset.STANDARD, 0.0, 0.5, 5.5, 6.0, 9.5, 10.0, 20.0, 20.5))
        assertEquals(expected, zones(VolumePreset.HIGH_VOLUME, 0.0, 0.5, 7.5, 8.0, 13.5, 14.0, 24.0, 24.5))
        assertEquals(listOf("0", "0,5–2,5", "3–4,5", "5–10", "> 10"), all.map { it.range(VolumePreset.LOW_VOLUME.landmarks) })
        assertEquals(listOf("0", "0,5–5,5", "6–9,5", "10–20", "> 20"), all.map { it.range(VolumePreset.STANDARD.landmarks) })
        assertEquals(listOf("0", "0,5–7,5", "8–13,5", "14–24", "> 24"), all.map { it.range(VolumePreset.HIGH_VOLUME.landmarks) })
    }

    @Test
    fun `balance and recommendation follow the active preset, single muscles can differ`() {
        val low = AppSettings(volumePreset = VolumePreset.LOW_VOLUME)
        fun chest(settings: AppSettings) = volume(logged(6), settings).muscles.getValue(MuscleGroup.CHEST)
        assertEquals(VolumeZone.OPTIMAL, chest(low).zone)
        assertEquals("Im optimalen Hypertrophie-Bereich", chest(low).recommendation)
        assertEquals(VolumeZone.MODERATE, chest(AppSettings()).zone)
        assertEquals(VolumeZone.LOW, chest(AppSettings(volumePreset = VolumePreset.HIGH_VOLUME)).zone)

        // Every muscle with 5 sets a week: perfect for low volume, half of the way for the classic range.
        val everything = mapOf(1L to bench.copy(primaryMuscles = MuscleGroup.entries, secondaryMuscles = emptyList()))
        fun balance(settings: AppSettings) = VolumeCalculator.weekly(logged(5), everything, settings).balanceScore
        assertEquals(100, balance(low))
        assertEquals(50, balance(AppSettings()))

        val custom = low.copy(landmarks = mapOf(MuscleGroup.CHEST to VolumeLandmarks(4.0, 8.0, 12.0)))
        assertEquals(VolumeZone.MODERATE, chest(custom).zone)
        assertEquals(low.landmarksFor(MuscleGroup.LATS), custom.landmarksFor(MuscleGroup.LATS))
    }

    @Test
    fun `recommendation names the missing sets`() {
        assertEquals("Noch ~4 Sätze bis zum optimalen Bereich", volume(logged(6)).muscles.getValue(MuscleGroup.CHEST).recommendation)
        assertEquals("Im optimalen Hypertrophie-Bereich", volume(logged(12)).muscles.getValue(MuscleGroup.CHEST).recommendation)
    }

    private val target = SessionExerciseEntity(1, 1, 1, 0, targetSets = 3, repMin = 6, repMax = 10, targetRir = 0, incrementKg = 2.5)

    private fun sets(vararg reps: Int, kg: Double = 100.0, rir: Int = 0, type: SetType = SetType.WORKING) =
        reps.mapIndexed { i, r -> SetEntity(i.toLong(), 1, i, type, kg, 0.0, r, rir, completed = true) }

    private fun status(sets: List<SetEntity>, previous: List<SetEntity> = emptyList()) =
        ProgressionEngine.evaluate(target, sets, previous)?.status

    @Test
    fun `double progression`() {
        assertEquals(ProgressionStatus.INCREASE, status(sets(10, 10, 11)))
        assertEquals(ProgressionStatus.HOLD, status(sets(10, 9, 8)))
        assertEquals(ProgressionStatus.HOLD, status(sets(8, 7, 5)))
        assertEquals(ProgressionStatus.DECREASE, status(sets(6, 5, 4)))
        assertNull(status(emptyList()))
    }

    @Test
    fun `beating the previous top set at the top of the range is enough`() {
        assertEquals(ProgressionStatus.INCREASE, status(sets(10, 9, 8), previous = sets(9, 8, 8)))
        assertEquals(ProgressionStatus.HOLD, status(sets(10, 9, 8), previous = sets(10, 8, 8)))
        assertEquals(ProgressionStatus.HOLD, status(sets(9, 9, 8), previous = sets(8, 8, 8)))
        assertEquals(ProgressionStatus.HOLD, status(sets(10, 9, 5), previous = sets(9, 8, 8)))
    }

    @Test
    fun `warm-ups and drop sets do not influence the progression`() {
        val mixed = sets(3, kg = 60.0, type = SetType.WARMUP) + sets(10, 10, 10) + sets(5, kg = 70.0, type = SetType.DROP)
        val result = ProgressionEngine.evaluate(target, mixed, emptyList())!!
        assertEquals(ProgressionStatus.INCREASE, result.status)
        assertEquals(102.5, result.suggestedWeightKg!!, 0.0)
        assertEquals(3, result.completedSets)
        assertTrue(ProgressionEngine.evaluate(target, sets(10), emptyList())!!.isProvisional)
    }

    @Test
    fun `every muscle is on the map and can be hit inside its own shape`() {
        assertEquals(
            MuscleGroup.entries.toSet(),
            BodySide.entries.flatMap { BodyGeometry.muscles(it).keys }.toSet(),
        )
        BodySide.entries.forEach { side ->
            BodyGeometry.muscles(side).forEach { (muscle, shapes) ->
                shapes.forEach { shape ->
                    val center = shape.polygon.reduce { a, b -> a + b } / shape.polygon.size.toFloat()
                    assertEquals("$side right", muscle, BodyGeometry.hitTest(side, center.x, center.y, 14f))
                    assertEquals("$side left", muscle, BodyGeometry.hitTest(side, -center.x, center.y, 14f))
                }
            }
            assertNull(BodyGeometry.hitTest(side, 0f, 30f, 14f))
        }
    }

    @Test
    fun `catalog is complete and consistent`() {
        val entries = ExerciseCatalog.entries
        assertTrue(entries.size in 60..80)
        assertEquals(entries.size, entries.map { it.seedKey }.distinct().size)
        assertEquals(entries.size, entries.map { it.name }.distinct().size)
        assertTrue(entries.all { it.primaryMuscles.none { m -> m in it.secondaryMuscles } })
        // The serratus belongs to none of the 18 groups.
        assertEquals(listOf("std_serratus_press", "std_push_up_plus"), entries.filter { it.primaryMuscles.isEmpty() }.map { it.seedKey })
        assertEquals(MuscleGroup.entries.toSet(), entries.flatMap { it.primaryMuscles }.toSet())
        assertTrue(entries.none { it.seatHeight.isNotEmpty() || it.techniqueNote.isNotEmpty() })
    }

    @Test
    fun `axis ticks are round and enclose the data`() {
        listOf(80.0 to 102.5, 100.0 to 100.0, 0.0 to 0.0, 1.2 to 1.31, 4200.0 to 9800.0).forEach { (min, max) ->
            val ticks = axisTicks(min, max)
            assertTrue("$min..$max -> $ticks", ticks.first() <= min && ticks.last() >= max && ticks.size in 2..6)
        }
    }
}
