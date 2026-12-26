package com.irongrid.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.Execution
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.HoldKind
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.SubMuscle
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.repository.CompletionResult
import com.irongrid.app.data.repository.InvalidBackupException
import com.irongrid.app.data.repository.WorkoutRepository
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.data.seed.MuscleProfiles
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

    private val wide = ExecutionConfig.of(ExecutionOption.OVERHAND, ExecutionOption.GRIP_WIDE)

    @Test
    fun `execution is continued from the last workout until the template decides`() = runBlocking {
        val template = template("gym80_row_seated")
        val first = container.workouts.start(template, "x")
        val item = session(first).exercises.single()
        assertEquals("Nothing is set by default", Execution(), item.item.execution)
        wide.options.forEach { container.workouts.toggleOption(item.item.id, null, it) }
        container.workouts.setHold(item.item.id, null, HoldKind.CONTRACTION, 2)
        assertEquals(Execution(wide, null, 2), session(first).exercises.single().item.execution)
        container.workouts.setWeight(item.sortedSets.first().id, 80.0)
        container.workouts.setReps(item.sortedSets.first().id, 8)
        container.workouts.toggleCompleted(item.sortedSets.first().id, EquipmentType.PIN_LOADED, null)
        container.workouts.finish(first)

        suspend fun startAndDrop(remember: WorkoutRepository.Remember = WorkoutRepository.Remember()): Execution {
            val id = container.workouts.start(template, "x", remember)
            return session(id).exercises.single().item.execution.also { container.workouts.delete(id) }
        }
        assertEquals(Execution(wide, null, 2), startAndDrop())
        assertEquals("Switched off parts never apply unseen", Execution(null, null, 2), startAndDrop(WorkoutRepository.Remember(execution = false)))
        assertEquals(Execution(wide), startAndDrop(WorkoutRepository.Remember(holds = false)))

        // Added by hand instead of by a template
        val free = container.workouts.start(null, "Frei")
        container.workouts.addExercises(free, listOf(item.exercise.id), 2.5)
        assertEquals(Execution(wide, null, 2), session(free).exercises.single().item.execution)
        container.workouts.delete(free)

        val planned = container.templates.get(template)!!.sortedExercises.single().item
        container.templates.save(template, "x", listOf(planned.copy(executionConfig = ExecutionConfig.of(ExecutionOption.NEUTRAL_GRIP), stretchHoldSec = 3)))
        assertEquals("The template wins, what it leaves open is continued", Execution(ExecutionConfig.of(ExecutionOption.NEUTRAL_GRIP), 3, 2), startAndDrop())
    }

    @Test
    fun `a single set can differ from its exercise`() = runBlocking {
        val id = container.workouts.start(template("gym80_row_seated"), "x")
        val item = session(id).exercises.single().item.id
        val (one, two) = session(id).exercises.single().sortedSets.map(SetEntity::id)
        suspend fun set(setId: Long) = session(id).exercises.single().sets.first { it.id == setId }

        container.workouts.toggleOption(item, null, ExecutionOption.GRIP_WIDE)
        container.workouts.setHold(item, null, HoldKind.STRETCH, 2)
        assertFalse(set(one).hasOwnExecution)
        container.workouts.toggleOption(item, two, ExecutionOption.GRIP_CLOSE)
        assertEquals(ExecutionConfig.of(ExecutionOption.GRIP_CLOSE), set(two).executionConfig)
        // Off is something else than "like the exercise".
        container.workouts.setHold(item, two, HoldKind.STRETCH, 0)
        assertEquals(0, set(two).stretchHoldSec)
        container.workouts.setHold(item, two, HoldKind.STRETCH, 2)
        assertNull(set(two).stretchHoldSec)
        container.workouts.toggleOption(item, two, ExecutionOption.GRIP_CLOSE)
        assertEquals("Explicitly as usual", ExecutionConfig.DEFAULT, set(two).executionConfig)

        listOf(one, two).forEach {
            container.workouts.setWeight(it, 80.0)
            container.workouts.setReps(it, 8)
            container.workouts.toggleCompleted(it, EquipmentType.PIN_LOADED, null)
        }
        val logged = container.workouts.loggedSets().first().associateBy { it.setId }
        assertEquals(ExecutionConfig.of(ExecutionOption.GRIP_WIDE) to 2, logged.getValue(one).let { it.executionConfig to it.stretchHoldSec })
        assertEquals(ExecutionConfig.DEFAULT to 2, logged.getValue(two).let { it.executionConfig to it.stretchHoldSec })
        container.workouts.clearSetExecution(two)
        assertFalse(set(two).hasOwnExecution)
        // Switching everything off again leaves no trace.
        container.workouts.toggleOption(item, null, ExecutionOption.GRIP_WIDE)
        container.workouts.setHold(item, null, HoldKind.STRETCH, 0)
        assertEquals(Execution(), session(id).exercises.single().item.execution)
    }

    @Test
    fun `backup contains execution, pauses, own weights and switches`() = runBlocking {
        val bench = MuscleProfiles.withSubMuscle(exercise("std_bench_press"), SubMuscle.UPPER_CHEST, 1.0)
        container.exercises.save(bench)
        val template = template("gym80_row_seated", "std_bench_press")
        val planned = container.templates.get(template)!!.sortedExercises.map { it.item }
        container.templates.save(template, "x", planned.map { it.copy(executionConfig = wide, contractionHoldSec = 1) })
        workout(template, 60.0, 8)
        val row = container.workouts.history.first().single().sortedExercises.first()
        container.workouts.setHold(row.item.id, row.sortedSets.last().id, HoldKind.STRETCH, 4)
        container.workouts.toggleOption(row.item.id, row.sortedSets.last().id, ExecutionOption.NEUTRAL_GRIP)
        container.settings.update { it.copy(showHolds = false) }
        val before = listOf(container.workouts.history.first(), container.templates.all.first(), container.exercises.all.first(), container.settings.settings.first())

        val json = ByteArrayOutputStream().also { container.backup.exportJson(it) }.toString()
        assertTrue(json, "\"version\":3" in json)
        listOf(
            "\"executionConfig\":[\"OVERHAND\",\"GRIP_WIDE\"]", "\"stretchHoldSec\":4", "\"contractionHoldSec\":1",
            "\"UPPER_CHEST\":1.0", "\"showExecution\":true", "\"showHolds\":false",
        ).forEach { assertTrue(it, it in json) }

        container.settings.update { AppSettings() }
        container.exercises.save(MuscleProfiles.reset(bench))
        container.workouts.delete(container.workouts.history.first().single().session.id)
        container.backup.importJson(json.byteInputStream())
        val after = listOf(container.workouts.history.first(), container.templates.all.first(), container.exercises.all.first(), container.settings.settings.first())
        assertEquals(before, after)

        // Names from a future version are skipped instead of making the backup unreadable.
        container.backup.importJson(json.replace("\"OVERHAND\"", "\"SOMETHING_NEW\"").byteInputStream())
        assertEquals(
            ExecutionConfig.of(ExecutionOption.GRIP_WIDE),
            container.workouts.history.first().single().sortedExercises.first().item.executionConfig,
        )

        val csv = ByteArrayOutputStream().also { container.backup.exportCsv(it) }.toString().lines()
        assertTrue(csv[0], csv[0].trim().endsWith("Ausführung;Dehnung (s);Kontraktion (s)"))
        assertTrue(csv[1], csv[1].trim().endsWith("Breit;;1"))
        assertTrue(csv[2], csv[2].trim().endsWith("Neutral, Breit;4;1"))
    }
}
