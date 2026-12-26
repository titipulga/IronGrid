package com.irongrid.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.repository.CompletionResult
import com.irongrid.app.data.repository.InvalidBackupException
import com.irongrid.app.data.seed.ExerciseCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryTest {
    private val container get() = ApplicationProvider.getApplicationContext<Context>().let { (it as IronGridApp).container }

    @Before
    fun seed() = runBlocking {
        // The app seeds in the background as well, wait until one of both is through.
        container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }
        Unit
    }

    private suspend fun exercise(key: String) = container.exercises.all.first().first { it.seedKey == key }

    private suspend fun template(vararg keys: String): Long = container.templates.save(
        0,
        "Oberkörper A",
        keys.map { TemplateExerciseEntity(templateId = 0, exerciseId = exercise(it).id, orderIndex = 0, targetSets = 2) },
    )

    private suspend fun session(id: Long): SessionWithExercises = container.workouts.session(id).first()!!

    /** Logs a finished workout with the same weight and reps in all sets. */
    private suspend fun workout(templateId: Long, kg: Double, reps: Int): Long {
        val id = container.workouts.start(templateId, "x")
        session(id).exercises.forEach { entry ->
            entry.sets.forEach {
                container.workouts.setWeight(it.id, kg)
                container.workouts.setReps(it.id, reps)
                container.workouts.toggleCompleted(it.id, entry.exercise.equipmentType, null)
            }
        }
        assertTrue(container.workouts.finish(id))
        return id
    }

    @Test
    fun `clean start contains only the catalog`() = runBlocking {
        assertEquals(ExerciseCatalog.entries.size, container.exercises.all.first().size)
        assertTrue(container.templates.all.first().isEmpty())
        assertTrue(container.workouts.history.first().isEmpty())
        assertTrue(container.bodyweights.entries.first().isEmpty())
        container.exercises.seedCatalog()
        assertEquals(ExerciseCatalog.entries.size, container.exercises.all.first().size)
    }

    @Test
    fun `workout from template uses the last session as ghost values`() = runBlocking {
        val template = template("std_bench_press")
        workout(template, 100.0, 8)
        val id = container.workouts.start(template, "x")
        val entry = session(id).exercises.single()
        val previous = container.workouts.previousSets(entry.exercise.id, id, Long.MAX_VALUE)
        assertEquals(listOf(8, 8), previous.map { it.reps })

        val set = entry.sortedSets.first()
        assertEquals(CompletionResult.MISSING_WEIGHT, container.workouts.toggleCompleted(set.id, EquipmentType.BARBELL, null))
        assertEquals(CompletionResult.COMPLETED, container.workouts.toggleCompleted(set.id, EquipmentType.BARBELL, previous[0]))
        val done = session(id).exercises.single().sortedSets.first()
        assertEquals(100.0, done.weightKg!!, 0.0)
        assertEquals(8, done.reps)
        assertEquals(0, done.rir)

        // Starting again returns the running workout, finishing drops the open set.
        assertEquals(id, container.workouts.start(null, "y"))
        assertTrue(container.workouts.finish(id))
        assertEquals(1, session(id).exercises.single().sets.size)
        assertNull(container.workouts.activeSession.first())
    }

    @Test
    fun `steps, set types and warm-ups`() = runBlocking {
        val id = container.workouts.start(template("gym80_lat_pulldown"), "x")
        val item = session(id).exercises.single()
        val first = item.sortedSets.first()
        repeat(3) { container.workouts.stepReps(first.id, 1, 8) }
        assertEquals(10, session(id).exercises.single().sortedSets.first().reps)
        container.workouts.stepReps(first.id, -99, 8)
        assertEquals(0, session(id).exercises.single().sortedSets.first().reps)

        container.workouts.cycleType(first.id)
        session(id).exercises.single().sortedSets.first().let {
            assertEquals(SetType.WARMUP, it.type)
            assertNull(it.rir)
        }
        container.workouts.insertWarmups(item.item.id, listOf(40.0 to 8, 60.0 to 5))
        val sets = session(id).exercises.single().sortedSets
        assertEquals(listOf(SetType.WARMUP, SetType.WARMUP, SetType.WORKING), sets.map { it.type })
        assertEquals(sets.indices.toList(), sets.map { it.orderIndex })
    }

    @Test
    fun `empty workouts are discarded`() = runBlocking {
        val id = container.workouts.start(template("std_squat"), "x")
        assertFalse(container.workouts.finish(id))
        assertNull(container.workouts.session(id).first())
    }

    @Test
    fun `used exercises are hidden, unused custom ones are deleted`() = runBlocking {
        workout(template("std_squat"), 140.0, 6)
        container.exercises.remove(exercise("std_squat"))
        assertTrue(exercise("std_squat").isArchived)
        assertEquals("Kniebeuge", container.workouts.history.first().single().exercises.single().exercise.name)

        val custom = container.exercises.save(
            ExerciseEntity(name = "Eigen", equipmentType = EquipmentType.CABLE, primaryMuscles = listOf(MuscleGroup.ABS)),
        )
        container.exercises.remove(container.exercises.get(custom)!!)
        assertNull(container.exercises.get(custom))
    }

    @Test
    fun `backup restores everything`() = runBlocking {
        val template = template("std_bench_press", "std_pull_up")
        workout(template, 80.0, 9)
        container.exercises.save(exercise("gym80_leg_press_45").copy(seatHeight = "4", baseWeightKg = 47.5, photoFileName = "a.jpg"))
        container.photos.write("a.jpg", byteArrayOf(1, 2, 3))
        container.bodyweights.log(LocalDate.of(2026, 12, 1), 82.4)
        container.settings.update { it.copy(restTimerSeconds = 180, availablePlatesKg = listOf(20.0, 1.25)) }
        container.settings.applyVolumePreset(VolumePreset.LOW_VOLUME)
        container.settings.setLandmarks(MuscleGroup.CHEST, VolumeLandmarks(8.0, 14.0, 24.0))
        // Both decisions differ from the defaults and must survive the seeding after the import.
        container.exercises.save(exercise("std_dips").copy(usesBodyweightLoad = false))
        container.exercises.save(exercise("gym80_pec_deck").copy(movementPattern = MovementPattern.ISOLATION))
        val before = snapshot()
        val file = ByteArrayOutputStream().also { container.backup.exportJson(it) }.toByteArray()

        workout(template, 90.0, 5)
        container.templates.delete(template)
        container.photos.delete("a.jpg")
        container.bodyweights.log(LocalDate.of(2026, 12, 2), 99.0)
        container.settings.update { it.copy(restTimerSeconds = 60, landmarks = emptyMap(), volumePreset = VolumePreset.HIGH_VOLUME) }

        val summary = container.backup.importJson(file.inputStream())
        assertEquals(1, summary.sessions)
        assertEquals(before, snapshot())
        assertTrue(container.photos.file("a.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
    }

    private suspend fun snapshot() = listOf(
        container.exercises.all.first(),
        container.templates.all.first(),
        container.workouts.history.first(),
        container.bodyweights.entries.first(),
        container.settings.settings.first(),
    )

    @Test
    fun `a preset sets all muscles at once, overrides come on top`() = runBlocking {
        suspend fun settings() = container.settings.settings.first()
        val own = VolumeLandmarks(4.0, 7.0, 12.0)
        // The settings outlive a single test.
        container.settings.update { AppSettings() }
        container.settings.setLandmarks(MuscleGroup.CHEST, own)
        assertEquals(VolumePreset.STANDARD, settings().volumePreset)
        container.settings.applyVolumePreset(VolumePreset.LOW_VOLUME)
        assertTrue(MuscleGroup.entries.all { settings().landmarksFor(it) == VolumeLandmarks(3.0, 5.0, 10.0) })

        container.settings.setLandmarks(MuscleGroup.LATS, own)
        assertEquals(own, settings().landmarksFor(MuscleGroup.LATS))
        assertEquals(setOf(MuscleGroup.LATS), settings().landmarks.keys)
        // The values of the preset are no override, the ones of another preset are.
        container.settings.setLandmarks(MuscleGroup.LATS, VolumePreset.LOW_VOLUME.landmarks)
        assertTrue(settings().landmarks.isEmpty())
        container.settings.setLandmarks(MuscleGroup.LATS, VolumePreset.STANDARD.landmarks)
        assertEquals(VolumePreset.STANDARD.landmarks, settings().landmarksFor(MuscleGroup.LATS))
    }

    @Test
    fun `broken backups change nothing`() = runBlocking {
        workout(template("std_bench_press"), 80.0, 9)
        val before = snapshot()
        listOf(
            "kein json",
            "{}",
            """{"app":"Other","version":1,"exportedAt":0}""",
            """{"app":"IronGrid","version":99,"exportedAt":0}""",
            """{"app":"IronGrid","version":1,"exportedAt":0,"sets":[{"sessionExerciseId":5,"orderIndex":0}]}""",
        ).forEach { content ->
            assertThrows(content, InvalidBackupException::class.java) {
                runBlocking { container.backup.importJson(content.byteInputStream()) }
            }
        }
        assertEquals(before, snapshot())
    }

    @Test
    fun `csv contains total and breakdown`() = runBlocking {
        val id = container.workouts.start(template("gym80_lat_pulldown"), "x")
        val set = session(id).exercises.single().sortedSets.first()
        container.workouts.setWeight(set.id, 100.0)
        container.workouts.setExtra(set.id, 2.5)
        container.workouts.setReps(set.id, 8)
        container.workouts.toggleCompleted(set.id, EquipmentType.PIN_LOADED, null)
        container.workouts.finish(id)
        val lines = ByteArrayOutputStream().also { container.backup.exportCsv(it) }.toString("UTF-8").trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("\uFEFFDatum;"))
        assertTrue(lines[1], lines[1].contains(";gym80 Latzug;gym80;Steckgewicht;1;Arbeitssatz;100;2,5;102,5;8;0;129,8;"))
        assertNotNull(lines[1])
    }
}
