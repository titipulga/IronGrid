package com.irongrid.app

import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.PersonalRecords
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.domain.hypertrophy.GapFinder
import com.irongrid.app.domain.hypertrophy.VolumeZone
import com.irongrid.app.domain.hypertrophy.WeekChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekCheckTest {
    private val catalog = ExerciseCatalog.entries.mapIndexed { index, exercise -> exercise.copy(id = index + 1L) }
    private val byId = catalog.associateBy { it.id }
    private fun entry(key: String) = catalog.first { it.seedKey == key }

    private fun sets(
        key: String,
        count: Int,
        rir: Int? = 0,
        session: Long = 1,
        kg: Double = 50.0,
        reps: Int = 8,
        execution: ExecutionConfig? = null,
        stretch: Int? = null,
        type: SetType = SetType.WORKING,
        exercise: ExerciseEntity = entry(key),
    ) = List(count) { LoggedSet(it.toLong(), session, "Training", session * 86_400_000, exercise.id, type, kg, 0.0, reps, rir, execution, stretch) }

    private fun check(vararg sets: List<LoggedSet>, settings: AppSettings = AppSettings()) = WeekChecker.check(sets.toList().flatten(), byId, settings)

    @Test
    fun `every region has at least three valid suggestions that really train it`() {
        SubMuscle.entries.forEach { muscle ->
            val tips = GapFinder.tips.getValue(muscle)
            assertTrue("$muscle", tips.size in 3..4)
            tips.forEach { tip ->
                val exercise = entry(tip.key)
                val config = ExecutionConfig.of(*tip.options)
                val weight = ExecutionEngine.weights(exercise, config)[muscle] ?: 0.0
                assertTrue("$muscle: ${exercise.name} $config = $weight", weight >= GapFinder.MIN_WEIGHT)
                val offered = ExecutionEngine.choices(exercise).flatMap { it.options }
                assertTrue("$muscle: ${exercise.name} $config", offered.containsAll(tip.options.toList()))
            }
            assertTrue("$muscle starts with a machine or cable", entry(tips.first().key).equipmentType.isMachine)
            assertTrue("$muscle", GapFinder.suggestions(muscle, catalog).size in 3..4)
        }
    }

    @Test
    fun `an exercise that is already done is suggested with another grip`() {
        val suggestions = GapFinder.suggestions(SubMuscle.UPPER_CHEST, catalog, sets("std_db_bench_press", 3))
        assertTrue(suggestions.first().isTweak)
        assertEquals("Kurzhantel-Bankdrücken · Schräg", suggestions.first().title)
        assertEquals(4, suggestions.size)
        // Already done that way: nothing left to change.
        val done = sets("std_db_bench_press", 3, execution = ExecutionConfig.of(ExecutionOption.INCLINE))
        assertFalse(GapFinder.suggestions(SubMuscle.UPPER_CHEST, catalog, done).any { it.isTweak })
        val hidden = catalog.map { if (it.seedKey == "gym80_incline_press") it.copy(isArchived = true) else it }
        assertTrue(GapFinder.suggestions(SubMuscle.UPPER_CHEST, hidden).none { it.exerciseName == "gym80 Schrägbankpresse" })
    }

    @Test
    fun `gaps list neglected regions first and whole families last`() {
        val check = check(sets("std_bench_press", 12), sets("gym80_calf_standing", 10), sets("std_cable_pushdown", 10))
        val labels = check.gaps.map { it.label }
        listOf("Obere Brust", "Soleus (tief)").forEach { assertTrue("$it in $labels", it in labels) }
        assertTrue("Middle chest is fine", "Mittlere Brust" !in labels)
        val quads = check.gaps.single { it.label == "Quads" }
        assertTrue(quads.isWholeFamily && quads.zone == VolumeZone.UNTRAINED)
        assertEquals("Families come last", check.gaps.indexOfFirst { it.isWholeFamily }, check.gaps.count { !it.isWholeFamily && it.zone != VolumeZone.UNTRAINED || it.label in listOf("Seitliche Schulter", "Hintere Schulter") })
        assertTrue(labels.contains("Serratus anterior"))
        check.gaps.forEach { assertTrue(it.label, it.suggestions.isNotEmpty()) }
    }

    @Test
    fun `an empty week has no gaps to complain about`() {
        val check = check()
        assertFalse(check.hasSets)
        assertTrue(check.gaps.isEmpty() && check.hints.isEmpty() && check.balanced.isEmpty())
        assertNull(check.intensity.comment)
    }

    @Test
    fun `imbalances inside a muscle are pointed out`() {
        // Only flat pressing: the upper chest assists with 4.8 sets, but no exercise targets it.
        val check = check(sets("std_bench_press", 12), sets("gym80_row_seated", 12), sets("gym80_leg_press_45", 12), sets("gym80_calf_standing", 10))
        assertTrue("${check.hints}", check.hints.any { "obere Brust" in it })
        assertTrue("${check.hints}", check.hints.any { "Beinbeuger" in it })
        assertTrue("${check.hints}", check.hints.any { "Soleus" in it })
        assertTrue(check.hints.size <= 4)
        val triceps = check(sets("std_cable_pushdown", 14))
        assertTrue("${triceps.hints}", triceps.hints.any { "lange Kopf" in it })
        assertTrue(check(sets("std_cable_pushdown", 8), sets("std_overhead_triceps", 6)).hints.none { "Trizeps" in it })
        val fine = check(sets("std_bench_press", 6), sets("gym80_incline_press", 6), sets("gym80_row_seated", 10), sets("gym80_shoulder_press", 2))
        assertTrue("${fine.hints}", fine.hints.none { "Brust" in it || "Drücken" in it })
    }

    @Test
    fun `status counts groups against the active preset`() {
        val sets = arrayOf(sets("std_bench_press", 6), sets("gym80_incline_press", 2), sets("std_dips", 2))
        val low = check(*sets, settings = AppSettings(volumePreset = VolumePreset.LOW_VOLUME))
        val standard = check(*sets)
        assertEquals(1, standard.onTarget)
        assertTrue("${low.onTarget}", low.onTarget > standard.onTarget)
        assertEquals(18, low.zones.values.sum())
        assertEquals(listOf(MuscleFamily.CHEST), low.balanced.take(1))
        val tooMuch = check(sets("gym80_calf_standing", 25))
        assertEquals(1, tooMuch.zones[VolumeZone.HIGH])
        assertEquals(0, tooMuch.onTarget)
    }

    @Test
    fun `pushing and pulling only count real presses and pulls`() {
        fun hint(vararg sets: List<LoggedSet>) = check(*sets).hints.firstOrNull { "Drücken überwiegt" in it }
        assertNull(hint(sets("std_bench_press", 8), sets("std_cable_lateral_raise", 10), sets("gym80_row_seated", 8)))
        assertNull(hint(sets("std_bench_press", 8), sets("gym80_pec_deck", 8), sets("gym80_row_seated", 8)))
        val hint = hint(sets("std_bench_press", 12), sets("gym80_shoulder_press", 4), sets("std_cable_lateral_raise", 5), sets("gym80_row_seated", 6))
        assertTrue("$hint", hint!!.startsWith("Drücken überwiegt: 16 Sätze Drücken gegen 6 Sätze Ziehen."))
    }

    @Test
    fun `intensity and pauses are summarised`() {
        val check = check(
            sets("std_bench_press", 3, rir = 0, stretch = 2), sets("std_bench_press", 1, rir = 1, stretch = 0), sets("std_bench_press", 1, rir = 5),
            sets("std_bench_press", 1, rir = null), sets("std_bench_press", 5, rir = 0, type = SetType.WARMUP),
        )
        assertEquals(mapOf(0 to 3, 1 to 1, 2 to 0, 3 to 1), check.intensity.byRir)
        assertEquals(1, check.intensity.withoutRir)
        assertEquals(3, checkNotNull(check.intensity.stretch).sets)
        assertEquals(2.0, check.intensity.stretch!!.averageSeconds, 0.0)
        assertNull("Nothing logged, nothing shown", check.intensity.contraction)
        assertEquals(0, check.intensity.withExecution)
        assertEquals("67 % der Sätze mit höchstens 1 RIR. Das passt zu deinem Preset.", check(sets("std_bench_press", 2, rir = 1), sets("std_bench_press", 1, rir = 2)).intensity.comment)
        val rpe = AppSettings(intensityDisplay = IntensityDisplay.RPE)
        assertEquals("Über die Hälfte der Sätze mit RPE ≤7. Für Muskelaufbau darf es näher ans Versagen gehen.", check(sets("std_bench_press", 2, rir = 3), settings = rpe).intensity.comment)
        assertNotNull(check.intensity.comment)
    }

    @Test
    fun `records are only counted against earlier workouts`() {
        val history = BodyweightHistory(listOf(BodyweightEntity(0, 80.0)))
        val crunch = ExerciseEntity(id = 500, name = "Crunch", equipmentType = com.irongrid.app.data.model.EquipmentType.BODYWEIGHT)
        val sets = sets("std_bench_press", 2, session = 1, kg = 100.0) + sets("std_bench_press", 2, session = 2, kg = 102.5) +
            sets("gym80_row_seated", 2, session = 1, kg = 80.0) + sets("gym80_row_seated", 2, session = 2, kg = 80.0) +
            sets("gym80_leg_extension", 2, session = 2, kg = 80.0) +
            sets("", 1, session = 1, kg = 0.0, reps = 20, exercise = crunch) + sets("", 1, session = 2, kg = 0.0, reps = 23, exercise = crunch)
        val records = PersonalRecords.of(2, sets, byId + (500L to crunch), history)
        assertEquals(listOf("Bankdrücken", "Crunch"), records.map { it.exerciseName })
        assertEquals("+3 Wdh", records.last().change)
        assertEquals("129,8 kg e1RM", records.first().value)
        assertTrue(PersonalRecords.of(1, sets, byId, history).isEmpty())
        assertTrue(PersonalRecords.of(99, sets, byId, history).isEmpty())
    }
}
