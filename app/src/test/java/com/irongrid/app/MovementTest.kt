package com.irongrid.app

import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MovementPattern.HIP_HINGE
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PRESS
import com.irongrid.app.data.model.MovementPattern.HORIZONTAL_PULL
import com.irongrid.app.data.model.MovementPattern.ISOLATION
import com.irongrid.app.data.model.MovementPattern.QUAD_DOMINANT
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PRESS
import com.irongrid.app.data.model.MovementPattern.VERTICAL_PULL
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.ExerciseStrength
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.domain.calculator.StrengthKind
import com.irongrid.app.domain.calculator.StrengthLevel
import com.irongrid.app.domain.hypertrophy.VolumeCalculator
import com.irongrid.app.ui.screens.training.exerciseProgress
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Movement patterns, machine ratings and what counts as load. */
class MovementTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val bodyweight = BodyweightHistory(listOf(BodyweightEntity(today.minusDays(90).toEpochDay(), 85.0)))

    private fun entry(key: String) = ExerciseCatalog.entries.first { it.seedKey == key }

    private fun set(kg: Double, reps: Int, daysAgo: Long = 1, exercise: Long = 1) = LoggedSet(
        daysAgo, daysAgo, "A",
        today.minusDays(daysAgo).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        exercise, SetType.WORKING, kg, 0.0, reps, 0,
    )

    private fun strengths(exercise: ExerciseEntity, vararg sets: LoggedSet): List<ExerciseStrength> =
        StrengthCalculator.exerciseStrengths(sets.toList(), mapOf(1L to exercise.copy(id = 1)), bodyweight, Sex.MALE, today)

    private fun custom(name: String, type: EquipmentType, vararg muscles: MuscleGroup) =
        MovementDefaults.suggest(ExerciseEntity(name = name, equipmentType = type, primaryMuscles = muscles.toList()))

    @Test
    fun `core exercises with 0 kg have no e1RM but count as sets`() {
        val crunch = custom("Decline ab crunch", EquipmentType.BODYWEIGHT, MuscleGroup.ABS).copy(id = 1)
        assertFalse(crunch.usesBodyweightLoad)
        val sets = listOf(set(0.0, 20), set(0.0, 18))
        assertTrue(strengths(crunch, *sets.toTypedArray()).isEmpty())

        val progress = exerciseProgress(crunch, sets, bodyweight).single()
        assertNull(progress.e1rmKg)
        assertNull(progress.ratio)
        assertEquals(20, progress.topSetReps)
        val volume = VolumeCalculator.weekly(sets, mapOf(1L to crunch), AppSettings())
        assertEquals(2.0, volume.muscles.getValue(MuscleGroup.ABS).sets, 0.0)

        // With a plate on the chest only the plate counts.
        assertEquals(10 * (1 + 20 / 30.0), strengths(crunch, set(10.0, 20)).single().e1rmKg, 1e-9)
        // Even a share that v1.0 stored for the exercise is ignored without the switch.
        assertTrue(strengths(crunch.copy(bodyweightFactor = 1.0), set(0.0, 20)).isEmpty())
    }

    @Test
    fun `bodyweight only counts for real bodyweight lifts`() {
        assertEquals(
            setOf("std_pull_up", "std_dips", "std_push_up", "std_push_up_plus"),
            ExerciseCatalog.entries.filter { it.usesBodyweightLoad }.map { it.seedKey }.toSet(),
        )
        assertEquals(85 * (1 + 8 / 30.0), strengths(entry("std_dips"), set(0.0, 8)).single().e1rmKg, 1e-9)
        assertEquals(85 * 0.65 * 1.5, strengths(entry("std_push_up"), set(0.0, 15)).single().e1rmKg, 1e-9)
        val switchedOn = custom("Klimmzüge eng", EquipmentType.BODYWEIGHT, MuscleGroup.LATS).copy(usesBodyweightLoad = true)
        assertEquals(95 * 1.2, strengths(switchedOn, set(10.0, 6)).single().e1rmKg, 1e-9)
    }

    @Test
    fun `machines and isolation exercises of the catalog cover all patterns`() {
        mapOf(
            HORIZONTAL_PRESS to listOf("gym80_chest_press", "gym80_incline_press", "gym80_pec_deck", "std_bench_press", "std_dips"),
            VERTICAL_PRESS to listOf("gym80_shoulder_press", "gym80_lateral_raise", "std_cable_lateral_raise", "std_db_lateral_raise", "std_overhead_press"),
            HORIZONTAL_PULL to listOf("gym80_row_seated", "std_cable_row", "gym80_tbar_row", "gym80_reverse_fly"),
            VERTICAL_PULL to listOf("gym80_lat_pulldown", "std_pull_up", "std_pullover"),
            QUAD_DOMINANT to listOf("gym80_leg_extension", "gym80_leg_press_45", "gym80_hack_squat", "std_squat", "std_pendulum_squat"),
            HIP_HINGE to listOf("gym80_leg_curl_lying", "gym80_leg_curl_seated", "std_romanian_deadlift", "std_deadlift", "gym80_back_extension", "std_hip_thrust"),
        ).forEach { (pattern, keys) -> keys.forEach { assertEquals(it, pattern, entry(it).movementPattern) } }
    }

    @Test
    fun `names of own machines lead to a pattern`() {
        fun pattern(name: String, muscle: MuscleGroup, type: EquipmentType = EquipmentType.PIN_LOADED) = custom(name, type, muscle).movementPattern
        assertEquals(HIP_HINGE, pattern("Matrix Beinbeuger", MuscleGroup.HAMSTRINGS))
        assertEquals(QUAD_DOMINANT, pattern("Life Fitness Leg Extension", MuscleGroup.QUADS))
        assertEquals(VERTICAL_PRESS, pattern("Technogym Shoulder Press", MuscleGroup.FRONT_DELT))
        assertEquals(HORIZONTAL_PRESS, pattern("Hammer Strength Incline Press", MuscleGroup.CHEST))
        assertEquals(HORIZONTAL_PULL, pattern("Reverse Pec Deck", MuscleGroup.REAR_DELT))
        assertEquals(VERTICAL_PULL, pattern("Nautilus Pullover", MuscleGroup.LATS))
        // The muscles prevent wrong matches.
        assertEquals(ISOLATION, pattern("Wadenheben in der Beinpresse", MuscleGroup.CALVES))
        assertEquals(ISOLATION, pattern("Aufrechtes Rudern", MuscleGroup.SIDE_DELT))
        assertEquals(ISOLATION, pattern("Bizepsmaschine", MuscleGroup.BICEPS))
        assertEquals("Keines", ISOLATION.label)
        assertEquals(7, MovementPattern.choices.size)
        assertEquals(ISOLATION, MovementPattern.choices.first())
    }

    @Test
    fun `the catalog and the name rules do not contradict each other`() {
        ExerciseCatalog.entries.filter { it.movementPattern != ISOLATION }.forEach {
            assertEquals(it.name, it.movementPattern, MovementDefaults.suggest(it).movementPattern)
            assertEquals(it.name, it.strengthFactor, MovementDefaults.suggest(it).strengthFactor, 0.051)
        }
    }

    @Test
    fun `machines are rated more carefully than free weights and labelled`() {
        val barbell = strengths(entry("std_bench_press"), set(120.0, 5)).single()
        val machine = strengths(entry("gym80_chest_press"), set(120.0, 5)).single()
        assertEquals(StrengthKind.FREE_WEIGHT, barbell.kind)
        assertNull(barbell.kind.label)
        assertEquals("Maschine", machine.kind.label)
        assertEquals(barbell.ratio!!, machine.ratio!!, 1e-9)
        assertTrue("${machine.score} < ${barbell.score}", machine.score!! < barbell.score!! - 10)
        assertEquals("Isolation", strengths(entry("gym80_leg_extension"), set(80.0, 10)).single().kind.label)
        assertEquals("Isolation", strengths(entry("std_db_lateral_raise"), set(12.0, 10)).single().kind.label)
        assertEquals("Maschine", strengths(entry("std_cable_row"), set(80.0, 10)).single().kind.label)

        // Solid gym numbers of an 85 kg man must not end up as Elite.
        listOf(
            "gym80_chest_press" to 100.0, "gym80_pec_deck" to 80.0, "gym80_shoulder_press" to 65.0, "gym80_lateral_raise" to 40.0, "std_cable_lateral_raise" to 22.5, "std_db_lateral_raise" to 14.0,
            "gym80_row_seated" to 85.0, "gym80_reverse_fly" to 55.0, "gym80_lat_pulldown" to 80.0, "std_pullover" to 65.0,
            "gym80_leg_extension" to 90.0, "gym80_leg_press_45" to 240.0, "gym80_leg_curl_seated" to 65.0, "gym80_back_extension" to 100.0,
        ).forEach { (key, kg) ->
            val level = strengths(entry(key), set(kg, 8)).single().level
            assertTrue("$key: $level", level == StrengthLevel.entries[1] || level == StrengthLevel.entries[2])
        }
    }

    @Test
    fun `progress compares the last with the first workout of the 12 weeks`() {
        val extension = entry("gym80_leg_extension")
        assertNull(strengths(extension, set(80.0, 10)).single().progressPercent)
        val result = strengths(extension, set(50.0, 10, daysAgo = 100), set(80.0, 10, 60), set(88.0, 10, 30), set(84.0, 10, 2)).single()
        assertEquals(5.0, result.progressPercent!!, 1e-9)
        assertEquals("the best stays the best", 88 * (1 + 10 / 30.0), result.e1rmKg, 1e-9)
        assertEquals(listOf("+5 %", "−3 %", "±0 %"), listOf(5.0, -3.2, 0.3).map(Format::signedPercent))
    }
}
