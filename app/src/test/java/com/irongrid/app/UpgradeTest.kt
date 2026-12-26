package com.irongrid.app

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.MuscleGroup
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
 * Updates from v1.0. The files in resources/v1 were written by the v1.0 app itself: four workouts with
 * own exercises, a changed pattern, a machine setup, a template and an individual volume target.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun resource(name: String): InputStream = checkNotNull(javaClass.getResourceAsStream("/v1/$name"))

    private fun copy(name: String, target: File): File {
        target.parentFile!!.mkdirs()
        resource(name).use { input -> target.outputStream().use(input::copyTo) }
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
        assertEquals(setOf("Klimmzüge", "Dips", "Liegestütze", "Klimmzüge eng"), exercises.filter { it.usesBodyweightLoad }.map { it.name }.toSet())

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
