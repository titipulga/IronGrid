package com.irongrid.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.Execution
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.repository.ExerciseRepository
import com.irongrid.app.data.repository.PhotoStore
import com.irongrid.app.data.repository.SettingsRepository
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.domain.hypertrophy.VolumeCalculator
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Updates from older versions. The files in resources/v1 and resources/v1_1 were written by those apps
 * themselves: workouts with own exercises, changed patterns and muscles, a machine setup, a template and an
 * individual volume target. The v1.1 data also has a workout that is still running.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun resource(name: String, version: String = "v1"): InputStream =
        checkNotNull(javaClass.getResourceAsStream("/$version/$name"))

    private fun copy(name: String, target: File, version: String = "v1"): File {
        target.parentFile!!.mkdirs()
        resource(name, version).use { input -> target.outputStream().use(input::copyTo) }
        return target
    }

    /** What v1.0 knew, straight from its own backup. */
    private val old = Json.parseToJsonElement(resource("backup-v1.json").reader().readText()).jsonObject

    private fun checkExercises(exercises: List<ExerciseEntity>) {
        val byName = exercises.associateBy { it.name }
        fun exercise(name: String) = byName.getValue(name)

        // Own exercises
        assertFalse(exercise("Decline ab crunch").usesBodyweightLoad)
        assertEquals(MovementPattern.ISOLATION, exercise("Decline ab crunch").movementPattern)
        assertTrue(exercise("Klimmzüge eng").usesBodyweightLoad)
        assertEquals(MovementPattern.VERTICAL_PULL, exercise("Klimmzüge eng").movementPattern)
        assertEquals(MovementPattern.HIP_HINGE, exercise("Matrix Beinbeuger").movementPattern)
        assertEquals(MovementPattern.ISOLATION, exercise("Beinpresse Waden").movementPattern)

        // Catalog: new patterns, but settings and choices of the user stay
        assertTrue(exercise("Klimmzüge").usesBodyweightLoad && exercise("Dips").usesBodyweightLoad)
        val extension = exercise("gym80 Beinstrecker")
        assertEquals(MovementPattern.QUAD_DOMINANT, extension.movementPattern)
        assertEquals(listOf("4", "2", "oben 1 s halten"), listOf(extension.seatHeight, extension.pinPosition, extension.techniqueNote))
        val pecDeck = exercise("gym80 Butterfly / Pec Deck")
        assertEquals(MovementPattern.VERTICAL_PRESS, pecDeck.movementPattern)
        assertEquals(0.6, pecDeck.strengthFactor, 0.0)
        assertEquals(setOf("Klimmzüge", "Dips", "Liegestütze", "Push-up Plus", "Klimmzüge eng"), exercises.filter { it.usesBodyweightLoad }.map { it.name }.toSet())

        // Unchanged entries are identical to the current catalog, no difference between update and new installation.
        exercises.filter { it.seedKey != null && it.seedKey !in setOf("gym80_leg_extension", "gym80_pec_deck") }.forEach { stored ->
            assertEquals(ExerciseCatalog.entries.first { it.seedKey == stored.seedKey }, stored.copy(id = 0))
        }
    }

    private fun checkStrength(exercises: List<ExerciseEntity>, sets: List<LoggedSet>, bodyweights: BodyweightHistory) {
        val lastDay = Format.toDate(sets.maxOf { it.startedAt })
        val byId = exercises.associateBy { it.id }
        val strengths = StrengthCalculator.exerciseStrengths(sets, byId, bodyweights, Sex.MALE, lastDay)
        assertNull("No e1RM from bodyweight crunches", strengths.find { it.exercise.name == "Decline ab crunch" })
        assertEquals(6, strengths.size)
        assertTrue(sets.any { byId.getValue(it.exerciseId).name == "Decline ab crunch" && it.reps == 20 })
    }

    @Test
    fun `database of v1_0 is migrated without losing anything`() = runBlocking {
        copy("irongrid.db", context.getDatabasePath("v1.db"))
        val database = IronGridDatabase.create(context, "v1.db")
        try {
            val migrated = database.exerciseDao().getAll()
            assertEquals(old.getValue("exercises").jsonArray.size, migrated.size)
            ExerciseRepository(database.exerciseDao(), PhotoStore(context)).seedCatalog()
            val exercises = database.exerciseDao().getAll()
            assertEquals("Only new catalog entries are added", migrated, exercises.filter { e -> migrated.any { it.id == e.id } })
            assertTrue(exercises.mapNotNull { it.seedKey }.containsAll(ExerciseCatalog.entries.map { it.seedKey!! }))
            checkExercises(exercises)

            fun count(table: String) = database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); it.getInt(0) }
            mapOf(
                "sessions" to "sessions", "session_exercises" to "sessionExercises", "sets" to "sets",
                "templates" to "templates", "template_exercises" to "templateExercises", "bodyweights" to "bodyweights",
            ).forEach { (table, key) -> assertEquals(table, old.getValue(key).jsonArray.size, count(table)) }
            checkStrength(exercises, database.workoutDao().observeLoggedSets(0, Long.MAX_VALUE).first(), BodyweightHistory(database.bodyweightDao().getAll()))
        } finally {
            database.close()
        }
    }

    @Test
    fun `settings of v1_0 keep their values and start with the classic preset`() = runBlocking {
        val file = copy("settings.preferences_pb", File(context.cacheDir, "v1.preferences_pb"))
        val settings = SettingsRepository(PreferenceDataStoreFactory.create { file }).settings.first()
        assertEquals(VolumePreset.STANDARD, settings.volumePreset)
        assertEquals(180, settings.restTimerSeconds)
        assertEquals(mapOf(MuscleGroup.CHEST to VolumeLandmarks(8.0, 14.0, 24.0)), settings.landmarks)
        assertEquals(VolumeLandmarks(6.0, 10.0, 20.0), settings.landmarksFor(MuscleGroup.LATS))
    }

    @Test
    fun `backup of v1_0 is restored with safe defaults`() = runBlocking {
        val container = (context as IronGridApp).container
        assertEquals(1, old.getValue("version").jsonPrimitive.int)
        val settingsJson = old.getValue("settings").jsonObject
        assertFalse("volumePreset" in settingsJson)
        assertTrue(old.getValue("exercises").jsonArray.none { "usesBodyweightLoad" in it.jsonObject })

        container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }
        container.settings.applyVolumePreset(VolumePreset.LOW_VOLUME)
        val summary = container.backup.importJson(resource("backup-v1.json"))
        assertEquals(4, summary.sessions)
        val exercises = container.exercises.all.first()
        checkExercises(exercises)
        checkStrength(exercises, container.workouts.loggedSets().first(), container.bodyweights.history.first())
        val settings = container.settings.settings.first()
        assertEquals(VolumePreset.STANDARD, settings.volumePreset)
        assertEquals(setOf(MuscleGroup.CHEST), settings.landmarks.keys)
        assertEquals("Ganzkörper", container.templates.all.first().single().template.name)
    }

    /** Every row of every table with its columns, exactly as it is stored. */
    private fun content(database: SQLiteDatabase): Map<String, List<Map<String, String?>>> {
        fun rows(sql: String) = database.rawQuery(sql, null).use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.columnNames.mapIndexed { i, name -> name to cursor.getString(i) }.toMap() else null }.toList()
        }
        return rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')")
            .map { checkNotNull(it["name"]) }.sorted().associateWith { rows("SELECT * FROM $it ORDER BY 1") }
    }

    @Test
    fun `database of v1_1 keeps every value and only gains empty columns`() = runBlocking {
        val file = copy("irongrid.db", context.getDatabasePath("v11.db"), "v1_1")
        val before = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { content(it) }
        assertEquals(listOf(52, 4, 26, 99), listOf("exercises", "sessions", "session_exercises", "sets").map { before.getValue(it).size })

        val database = IronGridDatabase.create(context, "v11.db")
        val exercises = database.exerciseDao().getAll()
        val running = checkNotNull(database.workoutDao().getActive())
        val logged = database.workoutDao().observeLoggedSets(0, Long.MAX_VALUE).first()
        database.close()
        val after = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
            assertEquals(3, it.version)
            content(it)
        }

        val added = setOf("subMuscleWeights", "executionConfig", "stretchHoldSec", "contractionHoldSec")
        assertEquals(before.keys, after.keys)
        before.forEach { (table, rows) ->
            after.getValue(table).zip(rows).forEach { (new, old) ->
                assertEquals(table, old - "secondaryMuscles", new - added - "secondaryMuscles")
                if (new["seedKey"] == "std_pullover") assertEquals("TRICEPS,UPPER_BACK", new["secondaryMuscles"])
                else assertEquals(table, old["secondaryMuscles"], new["secondaryMuscles"])
                assertTrue(table, (new.keys intersect added).all { new[it].isNullOrEmpty() })
            }
            assertEquals(table, rows.size, after.getValue(table).size)
        }
        assertEquals(4L, running.id)

        // Choices of the user stay, and the weekly volume is what v1.1 showed.
        val pullUp = exercises.first { it.seedKey == "std_pull_up" }
        assertEquals(listOf(MuscleGroup.LATS, MuscleGroup.BICEPS), pullUp.primaryMuscles)
        val byId = exercises.associateBy { it.id }
        val volume = VolumeCalculator.weekly(logged, byId, AppSettings())
        MuscleGroup.entries.forEach { group ->
            val expected = logged.filter { it.type != SetType.WARMUP && it.reps > 0 }.sumOf {
                val exercise = byId.getValue(it.exerciseId)
                if (group in exercise.primaryMuscles) 1.0 else if (group in exercise.secondaryMuscles) 0.5 else 0.0
            }
            assertEquals("$group", expected, volume.muscles.getValue(group).sets, 1e-9)
        }
        assertTrue(volume.trainedSubMuscles > volume.trainedMuscles)
    }

    @Test
    fun `settings of v1_1 stay and show the new features`() = runBlocking {
        val file = copy("settings.preferences_pb", File(context.cacheDir, "v11.preferences_pb"), "v1_1")
        checkSettingsOfV11(SettingsRepository(PreferenceDataStoreFactory.create { file }).settings.first())
    }

    private fun checkSettingsOfV11(settings: AppSettings) {
        assertEquals(VolumePreset.LOW_VOLUME, settings.volumePreset)
        assertEquals(165, settings.restTimerSeconds)
        assertEquals(IntensityDisplay.RPE, settings.intensityDisplay)
        assertEquals(mapOf(MuscleGroup.CALVES to VolumeLandmarks(4.0, 8.0, 14.0)), settings.landmarks)
        assertTrue(settings.showExecution && settings.showHolds)
    }

    @Test
    fun `backup of v1_1 is restored with safe defaults`() = runBlocking {
        val container = (context as IronGridApp).container
        val text = resource("backup-v2.json", "v1_1").reader().readText()
        assertTrue(listOf("subMuscleWeights", "executionConfig", "HoldSec", "showExecution", "showHolds").none { it in text })
        val stored = Json.parseToJsonElement(text).jsonObject
        assertEquals(2, stored.getValue("version").jsonPrimitive.int)

        container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }
        container.settings.update { it.copy(showExecution = false, showHolds = false) }
        val summary = container.backup.importJson(text.byteInputStream())
        assertEquals(3, summary.sessions)
        checkSettingsOfV11(container.settings.settings.first())
        val exercises = container.exercises.all.first()
        assertTrue(exercises.all { it.subMuscleWeights.isEmpty() })
        assertTrue(exercises.mapNotNull { it.seedKey }.containsAll(ExerciseCatalog.entries.map { it.seedKey!! }))
        assertEquals(listOf(MuscleGroup.TRICEPS, MuscleGroup.UPPER_BACK), exercises.first { it.seedKey == "std_pullover" }.secondaryMuscles)
        assertEquals("neutral, eng", exercises.first { it.seedKey == "gym80_row_seated" }.grip)

        val history = container.workouts.history.first()
        assertEquals(stored.getValue("sessions").jsonArray.size - 1, history.size)
        val items = history.flatMap { it.exercises }
        assertTrue(items.all { it.item.execution == Execution() && it.sets.none { set -> set.hasOwnExecution } })
        assertEquals(stored.getValue("sets").jsonArray.size, items.sumOf { it.sets.size } + container.workouts.session(4).first()!!.exercises.sumOf { it.sets.size })
        assertTrue(container.templates.all.first().single().sortedExercises.all { it.item.execution == Execution() })
    }

    @Test
    fun `backups without the pattern field are readable as well`() = runBlocking {
        val container = (context as IronGridApp).container
        container.exercises.all.first { it.size >= ExerciseCatalog.entries.size }
        container.backup.importJson(
            """{"app":"IronGrid","version":1,"exportedAt":0,"exercises":[
                {"id":900,"name":"Matrix Beinstrecker","equipmentType":"PIN_LOADED","primaryMuscles":["QUADS"]},
                {"id":901,"name":"Planks","equipmentType":"BODYWEIGHT","primaryMuscles":["ABS"],"bodyweightFactor":1.0}]}""".byteInputStream(),
        )
        val byId = container.exercises.all.first().associateBy { it.id }
        assertEquals(MovementPattern.QUAD_DOMINANT, byId.getValue(900).movementPattern)
        assertEquals(MovementPattern.ISOLATION, byId.getValue(901).movementPattern)
        assertFalse(byId.getValue(901).usesBodyweightLoad)
        assertEquals(VolumePreset.STANDARD, container.settings.settings.first().volumePreset)
    }
}
