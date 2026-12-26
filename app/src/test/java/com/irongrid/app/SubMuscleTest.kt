package com.irongrid.app

import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.ExecutionCategory
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.ExecutionOption.*
import com.irongrid.app.data.model.MuscleFamily
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.domain.hypertrophy.VolumeCalculator
import com.irongrid.app.domain.hypertrophy.VolumeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val catalog = ExerciseCatalog.entries.mapIndexed { index, exercise -> exercise.copy(id = index + 1L) }
private fun entry(key: String) = catalog.first { it.seedKey == key }

private fun custom(name: String, primary: List<MuscleGroup>, secondary: List<MuscleGroup> = emptyList(), type: EquipmentType = EquipmentType.PIN_LOADED) =
    ExerciseEntity(id = 900, name = name, equipmentType = type, primaryMuscles = primary, secondaryMuscles = secondary)

private fun sets(exercise: ExerciseEntity, count: Int, execution: ExecutionConfig? = null, type: SetType = SetType.WORKING) =
    List(count) { LoggedSet(it.toLong(), 1, "Training", 0, exercise.id, type, 50.0, 0.0, 8, 0, execution) }

private fun weekly(vararg sets: List<LoggedSet>, exercises: List<ExerciseEntity> = catalog, settings: AppSettings = AppSettings()) =
    VolumeCalculator.weekly(sets.toList().flatten(), exercises.associateBy { it.id }, settings)

class SubMuscleTest {
    @Test
    fun `there are 36 regions and every one belongs to exactly one family`() {
        assertEquals(36, SubMuscle.entries.size)
        assertEquals(SubMuscle.entries.toSet(), MuscleFamily.entries.flatMap { it.muscles }.toSet())
        assertEquals(36, MuscleFamily.entries.sumOf { it.muscles.size })
        assertEquals("Every group is divided", MuscleGroup.entries.toSet(), SubMuscle.entries.mapNotNull { it.parent }.toSet())
    }

    @Test
    fun `every catalog entry has a profile that covers exactly its muscle groups`() {
        catalog.forEach { exercise ->
            assertTrue(exercise.name, MuscleProfiles.hasProfile(exercise.seedKey!!))
            assertEquals(
                exercise.name,
                (exercise.primaryMuscles + exercise.secondaryMuscles).toSet(),
                MuscleProfiles.profileGroups(exercise.seedKey!!),
            )
            val levels = MuscleProfiles.groupLevels(MuscleProfiles.weights(exercise))
            exercise.primaryMuscles.forEach { assertEquals("${exercise.name} $it", 1.0, levels.getValue(it), 0.0) }
            exercise.secondaryMuscles.forEach { assertEquals("${exercise.name} $it", 0.5, levels.getValue(it), 0.0) }
            assertTrue(exercise.name, MuscleProfiles.weights(exercise).values.all { it > 0 && it <= 1 })
        }
    }

    @Test
    fun `weights of the requested examples`() {
        val incline = MuscleProfiles.weights(entry("std_incline_bench_press"))
        assertEquals(listOf(1.0, 0.5, 0.5), listOf(SubMuscle.UPPER_CHEST, SubMuscle.MID_CHEST, SubMuscle.FRONT_DELT).map(incline::getValue))
        val pullover = MuscleProfiles.weights(entry("std_pullover"))
        assertEquals(listOf(1.0, 0.5, 0.5), listOf(SubMuscle.LATS, SubMuscle.SERRATUS, SubMuscle.TRICEPS_LONG).map(pullover::getValue))
        assertEquals(
            mapOf(SubMuscle.CALF_INNER to 1.0, SubMuscle.CALF_OUTER to 1.0, SubMuscle.SOLEUS to 0.3),
            MuscleProfiles.weights(entry("gym80_calf_standing")),
        )
        assertEquals(
            mapOf(SubMuscle.CALF_INNER to 0.25, SubMuscle.CALF_OUTER to 0.25, SubMuscle.SOLEUS to 1.0),
            MuscleProfiles.weights(entry("gym80_calf_seated")),
        )
    }

    /** The rule of v1.1: 1 per primary muscle, the factor from the settings per secondary muscle. */
    private fun oldVolume(exercises: List<ExerciseEntity>, count: Int, factor: Double): Map<MuscleGroup, Double> =
        MuscleGroup.entries.associateWith { group ->
            exercises.sumOf { count * if (group in it.primaryMuscles) 1.0 else if (group in it.secondaryMuscles) factor else 0.0 }
        }

    @Test
    fun `the 18 groups count exactly as before, for every weight of secondary muscles`() {
        val own = listOf(
            custom("Hammer Strength Schrägbankpresse", listOf(MuscleGroup.CHEST), listOf(MuscleGroup.FRONT_DELT)).copy(id = 901),
            custom("Irgendwas", listOf(MuscleGroup.BICEPS, MuscleGroup.CALVES), listOf(MuscleGroup.ABS)).copy(id = 902),
            entry("std_pull_up").copy(id = 903, primaryMuscles = listOf(MuscleGroup.LATS, MuscleGroup.BICEPS), secondaryMuscles = listOf(MuscleGroup.TRAPS)),
        )
        val all = catalog + own
        listOf(0.0, 0.5, 1.0).forEach { factor ->
            val volume = weekly(*all.map { sets(it, 3) }.toTypedArray(), exercises = all, settings = AppSettings(secondarySetWeight = factor))
            val expected = oldVolume(all, 3, factor)
            MuscleGroup.entries.forEach { assertEquals("$it with $factor", expected.getValue(it), volume.muscles.getValue(it).sets, 1e-9) }
            volume.subMuscles.values.forEach { sub ->
                val parent = sub.muscle.parent ?: return@forEach
                assertTrue("${sub.muscle} must not exceed $parent", sub.sets <= volume.muscles.getValue(parent).sets + 1e-9)
            }
        }
    }

    @Test
    fun `a set is never counted more than once for a family`() {
        val volume = weekly(sets(entry("std_bench_press"), 6), sets(entry("std_incline_bench_press"), 2))
        val chest = volume.families.getValue(MuscleFamily.CHEST)
        assertEquals(8.0, chest.sets, 0.0)
        assertEquals(8.0, volume.muscles.getValue(MuscleGroup.CHEST).sets, 0.0)
        // Upper 6 × 0.4 + 2, middle 6 + 1, lower 6 × 0.5
        assertEquals(listOf(4.4, 7.0, 3.0), chest.muscles.map { it.sets })
        assertEquals(listOf(30, 49, 21), chest.shares.map { it.second })
        assertEquals(100, chest.shares.sumOf { it.second })
        assertTrue(volume.families.getValue(MuscleFamily.CALVES).shares.isEmpty())
    }

    @Test
    fun `regions use the targets of their group and warm-ups do not count`() {
        val settings = AppSettings(volumePreset = VolumePreset.LOW_VOLUME, landmarks = mapOf(MuscleGroup.CALVES to VolumeLandmarks(4.0, 8.0, 14.0)))
        val volume = weekly(sets(entry("gym80_calf_seated"), 5), sets(entry("gym80_calf_seated"), 9, type = SetType.WARMUP), settings = settings)
        assertEquals(VolumeZone.MODERATE, volume.subMuscles.getValue(SubMuscle.SOLEUS).zone)
        assertEquals(VolumeZone.LOW, volume.subMuscles.getValue(SubMuscle.CALF_INNER).zone)
        assertEquals(VolumePreset.LOW_VOLUME.landmarks, volume.subMuscles.getValue(SubMuscle.SERRATUS).landmarks)
        assertEquals(1, volume.subMuscles.getValue(SubMuscle.SOLEUS).contributions.size)
    }

    @Test
    fun `own exercises get weights from their name and muscles`() {
        fun weights(name: String, vararg primary: MuscleGroup) = MuscleProfiles.weights(custom(name, primary.toList()))
        assertEquals(1.0, weights("Hammer Strength Schrägbankpresse", MuscleGroup.CHEST).getValue(SubMuscle.UPPER_CHEST), 0.0)
        assertEquals(1.0, weights("Panatta Wadenmaschine sitzend", MuscleGroup.CALVES).getValue(SubMuscle.SOLEUS), 0.0)
        assertEquals(1.0, weights("Beinpresse Waden", MuscleGroup.CALVES).getValue(SubMuscle.CALF_INNER), 0.0)
        assertEquals(1.0, weights("French Press SZ", MuscleGroup.TRICEPS).getValue(SubMuscle.TRICEPS_LONG), 0.0)
        assertEquals("A decline crunch is no chest press", setOf(SubMuscle.RECTUS_ABDOMINIS, SubMuscle.OBLIQUES), weights("Decline ab crunch", MuscleGroup.ABS).keys)
        assertEquals("Unknown names are spread evenly", 1.0, weights("Zauberkasten", MuscleGroup.CHEST).getValue(SubMuscle.MID_CHEST), 0.0)
        assertTrue(weights("Zauberkasten").isEmpty())
    }

    @Test
    fun `editing regions and groups keeps both levels in agreement`() {
        val bench = entry("std_bench_press")
        val edited = MuscleProfiles.withSubMuscle(MuscleProfiles.withSubMuscle(bench, SubMuscle.UPPER_CHEST, 1.0), SubMuscle.SERRATUS, 0.25)
        assertEquals(bench.primaryMuscles, edited.primaryMuscles)
        assertEquals(1.0, edited.subMuscleWeights.getValue(SubMuscle.UPPER_CHEST), 0.0)
        assertEquals(1.0, edited.subMuscleWeights.getValue(SubMuscle.MID_CHEST), 0.0)

        val withLats = MuscleProfiles.withSubMuscle(edited, SubMuscle.LATS, 0.5)
        assertEquals(bench.secondaryMuscles + MuscleGroup.LATS, withLats.secondaryMuscles)
        val withoutDelts = MuscleProfiles.withSubMuscle(withLats, SubMuscle.FRONT_DELT, 0.0)
        assertTrue(MuscleGroup.FRONT_DELT !in withoutDelts.secondaryMuscles)

        val swapped = MuscleProfiles.withGroups(edited, listOf(MuscleGroup.TRICEPS), listOf(MuscleGroup.CHEST))
        assertEquals(0.5, swapped.subMuscleWeights.getValue(SubMuscle.UPPER_CHEST), 0.0)
        assertEquals("Proportions stay", 0.25, swapped.subMuscleWeights.getValue(SubMuscle.LOWER_CHEST), 0.0)
        assertEquals(1.0, swapped.subMuscleWeights.getValue(SubMuscle.TRICEPS_LATERAL), 0.0)
        assertEquals(0.25, swapped.subMuscleWeights.getValue(SubMuscle.SERRATUS), 0.0)
        assertTrue(SubMuscle.FRONT_DELT !in swapped.subMuscleWeights)

        assertEquals(bench, MuscleProfiles.reset(withoutDelts))
        assertTrue("Without own weights only the groups change", MuscleProfiles.withGroups(bench, listOf(MuscleGroup.CHEST), emptyList()).subMuscleWeights.isEmpty())
    }
}

class ExecutionTest {
    private fun weights(key: String, vararg options: ExecutionOption) = ExecutionEngine.weights(entry(key), ExecutionConfig.of(*options))
    private fun share(weights: Map<SubMuscle, Double>, muscle: SubMuscle) = (weights[muscle] ?: 0.0) / weights.values.sum()

    private fun assertShift(key: String, vararg options: ExecutionOption, more: List<SubMuscle>, less: List<SubMuscle>) {
        val before = weights(key)
        val after = weights(key, *options)
        more.forEach { assertTrue("$key ${options.toList()} +$it", share(after, it) > share(before, it) + 0.001) }
        less.forEach { assertTrue("$key ${options.toList()} -$it", share(after, it) < share(before, it)) }
    }

    @Test
    fun `grip and stance shift the work in the expected direction`() {
        assertShift("std_barbell_row", GRIP_CLOSE, NEUTRAL_GRIP, more = listOf(SubMuscle.LATS, SubMuscle.TERES_MAJOR), less = listOf(SubMuscle.MID_TRAP, SubMuscle.REAR_DELT))
        assertShift("gym80_row_seated", GRIP_WIDE, OVERHAND, more = listOf(SubMuscle.MID_TRAP, SubMuscle.RHOMBOIDS, SubMuscle.REAR_DELT), less = listOf(SubMuscle.LATS))
        assertShift("std_bench_press", INCLINE, more = listOf(SubMuscle.UPPER_CHEST, SubMuscle.FRONT_DELT), less = listOf(SubMuscle.MID_CHEST, SubMuscle.LOWER_CHEST))
        assertShift("std_bench_press", DECLINE, more = listOf(SubMuscle.LOWER_CHEST), less = listOf(SubMuscle.UPPER_CHEST, SubMuscle.FRONT_DELT))
        assertShift("std_bench_press", GRIP_CLOSE, more = listOf(SubMuscle.TRICEPS_LATERAL, SubMuscle.TRICEPS_LONG), less = listOf(SubMuscle.MID_CHEST))
        assertShift("std_ez_curl", NEUTRAL_GRIP, more = listOf(SubMuscle.BRACHIALIS, SubMuscle.FOREARM_EXTENSORS), less = listOf(SubMuscle.BICEPS_SHORT))
        assertShift("std_ez_curl", GRIP_CLOSE, more = listOf(SubMuscle.BICEPS_LONG), less = listOf(SubMuscle.BICEPS_SHORT))
        assertShift("std_ez_curl", GRIP_WIDE, more = listOf(SubMuscle.BICEPS_SHORT), less = listOf(SubMuscle.BICEPS_LONG))
        assertShift("gym80_leg_press_45", STANCE_WIDE, more = listOf(SubMuscle.ADDUCTORS, SubMuscle.GLUTE_MAX), less = listOf(SubMuscle.VASTUS_LATERALIS))
    }

    @Test
    fun `calves shift about 60 to 40 with the toes and to the soleus with bent knees`() {
        fun heads(vararg options: ExecutionOption) = weights("std_leg_press_calf", *options).let {
            it.getValue(SubMuscle.CALF_INNER) / (it.getValue(SubMuscle.CALF_INNER) + it.getValue(SubMuscle.CALF_OUTER))
        }
        assertEquals(0.5, heads(TOES_NEUTRAL), 0.0)
        assertEquals(0.6, heads(TOES_OUT), 0.01)
        assertEquals(0.4, heads(TOES_IN), 0.01)
        assertEquals(MuscleProfiles.weights(entry("gym80_calf_seated")), weights("std_leg_press_calf", KNEE_BENT))
    }

    @Test
    fun `the usual execution changes nothing`() {
        catalog.forEach { exercise ->
            val usual = ExecutionConfig.of(ExecutionEngine.choices(exercise).map { it.usual })
            assertEquals(exercise.name, MuscleProfiles.weights(exercise), ExecutionEngine.weights(exercise, usual))
            assertEquals(exercise.name, MuscleProfiles.weights(exercise), ExecutionEngine.weights(exercise, null))
            assertTrue(ExecutionEngine.focusShift(exercise, usual).isEmpty())
        }
        // "Schräg" is what an incline press already is.
        assertEquals(MuscleProfiles.weights(entry("std_incline_bench_press")), weights("std_incline_bench_press", INCLINE))
    }

    @Test
    fun `no combination inflates the volume or empties a region`() {
        var checked = 0
        catalog.forEach { exercise ->
            val base = MuscleProfiles.weights(exercise)
            val combinations = ExecutionEngine.choices(exercise).fold(listOf(ExecutionConfig.DEFAULT)) { list, choice ->
                list.flatMap { config -> choice.options.map { config + it } }
            }
            combinations.forEach { config ->
                val weights = ExecutionEngine.weights(exercise, config)
                val bent = config[ExecutionCategory.KNEE] == KNEE_BENT
                val message = "${exercise.name} $config"
                assertTrue(message, weights.values.all { it in 0.05..1.0 })
                base.forEach { (muscle, weight) -> assertTrue("$message $muscle", weights.getValue(muscle) >= weight * (if (bent) 0.25 else 0.6) - 1e-9) }
                assertTrue("$message ${weights.values.sum()} / ${base.values.sum()}", weights.values.sum() <= base.values.sum() * 1.16)
                assertTrue("$message ${weights.values.sum()} / ${base.values.sum()}", weights.values.sum() >= base.values.sum() * (if (bent) 0.6 else 0.7))
                checked++
            }
        }
        assertTrue("Only $checked combinations", checked > 200)
    }

    @Test
    fun `only categories that make sense are offered`() {
        fun categories(key: String) = ExecutionEngine.choices(entry(key)).map { it.category }
        assertEquals(listOf(ExecutionCategory.GRIP_TYPE, ExecutionCategory.GRIP_WIDTH), categories("gym80_row_seated"))
        assertEquals("One dumbbell has no grip width", listOf(ExecutionCategory.GRIP_TYPE), categories("std_db_row"))
        assertEquals(listOf(ExecutionCategory.GRIP_WIDTH, ExecutionCategory.ANGLE), categories("std_bench_press"))
        assertEquals("The angle is part of the name", listOf(ExecutionCategory.GRIP_WIDTH), categories("std_incline_bench_press"))
        assertEquals(listOf(ExecutionCategory.STANCE, ExecutionCategory.TOES), categories("gym80_leg_press_45"))
        assertEquals(listOf(ExecutionCategory.TOES), categories("gym80_calf_standing"))
        assertEquals(listOf(ExecutionCategory.TOES, ExecutionCategory.KNEE), categories("std_leg_press_calf"))
        assertTrue(categories("gym80_adductor").isEmpty())
        assertEquals("Own machines are recognised as well", listOf(ExecutionCategory.TOES), ExecutionEngine.choices(custom("Matrix Beinbeuger", listOf(MuscleGroup.HAMSTRINGS))).map { it.category })
        catalog.forEach { exercise -> ExecutionEngine.choices(exercise).forEach { assertTrue(exercise.name, it.usual in it.options) } }
    }

    @Test
    fun `preview names the regions that gain`() {
        val row = ExecutionEngine.focusShift(entry("gym80_row_seated"), ExecutionConfig.of(OVERHAND, GRIP_WIDE))
        assertTrue("$row", SubMuscle.MID_TRAP in row && SubMuscle.REAR_DELT in row && row.size <= 3)
        assertEquals(SubMuscle.UPPER_CHEST, ExecutionEngine.focusShift(entry("std_bench_press"), ExecutionConfig.of(INCLINE)).first())
    }

    @Test
    fun `the execution of every single set counts`() {
        val row = entry("gym80_row_seated")
        val volume = weekly(sets(row, 2), sets(row, 2, ExecutionConfig.of(GRIP_WIDE, OVERHAND)))
        val lats = volume.subMuscles.getValue(SubMuscle.LATS)
        assertEquals(2 + 2 * 0.65, lats.sets, 1e-9)
        assertEquals("One line per exercise", 1, lats.contributions.size)
        assertEquals(4, lats.contributions.single().sets)
        assertEquals("Both views agree", lats.sets, volume.muscles.getValue(MuscleGroup.LATS).sets, 0.0)
        assertTrue(volume.muscles.getValue(MuscleGroup.REAR_DELT).sets > 2.0)
        val withoutSecondary = weekly(sets(row, 2, ExecutionConfig.of(GRIP_WIDE)), settings = AppSettings(secondarySetWeight = 0.0))
        assertEquals(0.0, withoutSecondary.muscles.getValue(MuscleGroup.REAR_DELT).sets, 0.0)
    }

    @Test
    fun `configuration keeps one option per category and survives unknown names`() {
        val config = ExecutionConfig.of(GRIP_WIDE, OVERHAND) + GRIP_CLOSE
        assertEquals(listOf(OVERHAND, GRIP_CLOSE), config.options)
        assertEquals(config, ExecutionConfig.parse(config.toString()))
        assertEquals(ExecutionConfig.of(OVERHAND), ExecutionConfig.parse("OVERHAND,GRIP_OF_THE_FUTURE"))
        assertTrue(ExecutionConfig.parse("").isEmpty)
        assertNull(config[ExecutionCategory.TOES])
        assertEquals(ExecutionConfig.of(OVERHAND), config - ExecutionCategory.GRIP_WIDTH)
    }
}
