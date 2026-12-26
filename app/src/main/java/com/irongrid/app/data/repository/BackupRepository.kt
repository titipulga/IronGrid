package com.irongrid.app.data.repository

import androidx.room.withTransaction
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.BackupFile
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.data.seed.MuscleProfiles
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.OneRepMaxCalculator
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64

/** The selected file cannot be restored. The message is shown to the user. */
class InvalidBackupException(message: String) : Exception(message)

data class RestoreSummary(val sessions: Int, val templates: Int, val exercises: Int)

class BackupRepository(
    private val db: IronGridDatabase,
    private val settings: SettingsRepository,
    private val exercises: ExerciseRepository,
    private val photos: PhotoStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(output: OutputStream) = withContext(Dispatchers.IO) {
        val preferences = settings.settings.first()
        val backup = db.withTransaction {
            val allExercises = db.exerciseDao().getAll()
            BackupFile(
                app = BackupFile.APP_ID,
                version = BackupFile.VERSION,
                exportedAt = System.currentTimeMillis(),
                settings = preferences,
                exercises = allExercises,
                templates = db.templateDao().getTemplates(),
                templateExercises = db.templateDao().getTemplateExercises(),
                sessions = db.workoutDao().getSessions(),
                sessionExercises = db.workoutDao().getSessionExercises(),
                sets = db.workoutDao().getAllSets(),
                bodyweights = db.bodyweightDao().getAll(),
                photos = photos.readAll(allExercises.mapNotNull { it.photoFileName })
                    .mapValues { Base64.getEncoder().encodeToString(it.value) },
            )
        }
        output.write(json.encodeToString(backup).toByteArray())
    }

    /** Replaces all data. The file is validated completely before anything is changed. */
    suspend fun importJson(input: InputStream): RestoreSummary = withContext(Dispatchers.IO) {
        val backup = parse(input)
        val decodedPhotos = try {
            backup.photos.mapValues { Base64.getDecoder().decode(it.value) }
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException("Die Fotos im Backup sind beschädigt.")
        }
        db.withTransaction {
            db.workoutDao().deleteAllSessions()
            db.templateDao().deleteAll()
            db.exerciseDao().deleteAll()
            db.bodyweightDao().deleteAll()
            db.exerciseDao().insertAll(backup.exercises)
            db.templateDao().insertTemplates(backup.templates)
            db.templateDao().insertExercises(backup.templateExercises)
            db.workoutDao().insertSessions(backup.sessions)
            db.workoutDao().insertSessionExercises(backup.sessionExercises)
            db.workoutDao().insertSets(backup.sets)
            db.bodyweightDao().insertAll(backup.bodyweights)
            // Entries that joined the catalog after the backup was written.
            exercises.seedCatalog()
        }
        settings.update { backup.settings }
        decodedPhotos.forEach { (name, bytes) -> photos.write(name, bytes) }
        photos.retainOnly(backup.exercises.mapNotNull { it.photoFileName }.toSet())
        RestoreSummary(
            sessions = backup.sessions.count { it.finishedAt != null },
            templates = backup.templates.size,
            exercises = backup.exercises.size,
        )
    }

    private fun parse(input: InputStream): BackupFile {
        val backup = try {
            json.decodeFromString<BackupFile>(input.readBytes().decodeToString())
        } catch (e: SerializationException) {
            throw InvalidBackupException("Die Datei ist kein gültiges IronGrid-Backup.")
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException("Die Datei ist kein gültiges IronGrid-Backup.")
        }
        if (backup.app != BackupFile.APP_ID) {
            throw InvalidBackupException("Die Datei ist kein gültiges IronGrid-Backup.")
        }
        if (backup.version > BackupFile.VERSION) {
            throw InvalidBackupException("Das Backup stammt aus einer neueren App-Version. Bitte zuerst IronGrid aktualisieren.")
        }
        val exerciseIds = backup.exercises.map { it.id }.toSet()
        val templateIds = backup.templates.map { it.id }.toSet()
        val sessionIds = backup.sessions.map { it.id }.toSet()
        val sessionExerciseIds = backup.sessionExercises.map { it.id }.toSet()
        val consistent = exerciseIds.size == backup.exercises.size &&
            backup.exercises.none { it.id == 0L } &&
            backup.templateExercises.all { it.templateId in templateIds && it.exerciseId in exerciseIds } &&
            backup.sessionExercises.all { it.sessionId in sessionIds && it.exerciseId in exerciseIds } &&
            backup.sets.all { it.sessionExerciseId in sessionExerciseIds }
        if (!consistent) throw InvalidBackupException("Das Backup ist unvollständig oder beschädigt.")
        var exercises = backup.exercises
        if (backup.version < 2) exercises = exercises.map(MovementDefaults::upgradeFromV1)
        if (backup.version < 3) exercises = exercises.map(MuscleProfiles::upgradeFromV2)
        return backup.copy(exercises = exercises)
    }

    /** Semicolons, decimal commas and a BOM: opens directly in a German Excel. */
    suspend fun exportCsv(output: OutputStream) = withContext(Dispatchers.IO) {
        val sessions = db.workoutDao().getFinishedSessions()
        val bodyweights = BodyweightHistory(db.bodyweightDao().getAll())
        val zone = ZoneId.systemDefault()
        val date = DateTimeFormatter.ISO_LOCAL_DATE
        val time = DateTimeFormatter.ofPattern("HH:mm")
        output.bufferedWriter().apply {
            write("\uFEFF")
            appendRow(
                "Datum", "Startzeit", "Training", "Übung", "Marke", "Geräteart", "Satz", "Satztyp", "Gewicht (kg)",
                "Extra (kg)", "Gesamt (kg)", "Wiederholungen", "RIR", "e1RM (kg)", "Primäre Muskeln", "Sekundäre Muskeln",
                "Ausführung", "Dehnung (s)", "Kontraktion (s)",
            )
            sessions.forEach { workout ->
                val start = Instant.ofEpochMilli(workout.session.startedAt).atZone(zone)
                val bodyweight = bodyweights.at(start.toLocalDate().toEpochDay())
                workout.sortedExercises.forEach { entry ->
                    val exercise = entry.exercise
                    entry.sortedSets.filter { it.completed }.forEachIndexed { index, set ->
                        appendRow(
                            start.format(date),
                            start.format(time),
                            workout.session.name,
                            exercise.name,
                            exercise.brand,
                            exercise.equipmentType.label,
                            (index + 1).toString(),
                            set.type.label,
                            Format.kg(set.weightKg ?: 0.0),
                            Format.kg(set.extraKg),
                            Format.kg(set.totalKg),
                            set.reps?.toString().orEmpty(),
                            set.rir?.toString().orEmpty(),
                            e1rm(set, StrengthCalculator.effectiveLoad(exercise, set.totalKg, bodyweight)),
                            exercise.primaryMuscles.joinToString(", ") { it.label },
                            exercise.secondaryMuscles.joinToString(", ") { it.label },
                            ExecutionEngine.tags(entry.exercise, set.executionConfig ?: entry.item.executionConfig).joinToString(", "),
                            holdSeconds(set.stretchHoldSec ?: entry.item.stretchHoldSec),
                            holdSeconds(set.contractionHoldSec ?: entry.item.contractionHoldSec),
                        )
                    }
                }
            }
            flush()
        }
        Unit
    }

    private fun e1rm(set: SetEntity, load: Double?): String =
        load?.let { OneRepMaxCalculator.e1rm(it, set.reps ?: 0, set.rir) }?.takeIf { it > 0 }?.let(Format::oneDecimal).orEmpty()

    private fun holdSeconds(value: Int?): String = value?.takeIf { it > 0 }?.toString().orEmpty()

    private fun Appendable.appendRow(vararg cells: String) {
        cells.joinTo(this, ";", postfix = "\r\n") { cell ->
            // A leading formula character would be executed by spreadsheet apps.
            val safe = if (cell.firstOrNull() in FORMULA_START) "'$cell" else cell
            if (safe.any { it in "\";\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
        }
    }

    private companion object {
        val FORMULA_START = setOf('=', '+', '-', '@')
    }
}
