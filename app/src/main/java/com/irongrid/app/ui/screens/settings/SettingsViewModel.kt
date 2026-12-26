package com.irongrid.app.ui.screens.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.VolumeLandmarks
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.data.repository.InvalidBackupException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

class SettingsViewModel(private val container: AppContainer, private val app: Application) : ViewModel() {
    val settings: StateFlow<AppSettings?> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val bodyweights: StateFlow<List<BodyweightEntity>> =
        container.bodyweights.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hidden: StateFlow<List<ExerciseEntity>> =
        container.exercises.all.map { list -> list.filter { it.isArchived } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        container.scope.launch { container.settings.update(transform) }
    }

    fun applyPreset(preset: VolumePreset) {
        container.scope.launch { container.settings.applyVolumePreset(preset) }
    }

    fun setLandmarks(muscle: MuscleGroup, landmarks: VolumeLandmarks?) {
        container.scope.launch { container.settings.setLandmarks(muscle, landmarks) }
    }

    fun logBodyweight(date: LocalDate, kg: Double) {
        container.scope.launch { container.bodyweights.log(date, kg) }
    }

    fun deleteBodyweight(epochDay: Long) {
        container.scope.launch { container.bodyweights.delete(epochDay) }
    }

    fun restoreExercise(id: Long) {
        container.scope.launch { container.exercises.restore(id) }
    }

    fun exportJson(uri: Uri) = transfer("Das Backup konnte nicht gespeichert werden.") {
        openOutput(uri).use { container.backup.exportJson(it) }
        "Backup gespeichert"
    }

    fun exportCsv(uri: Uri) = transfer("Die CSV-Datei konnte nicht gespeichert werden.") {
        openOutput(uri).use { container.backup.exportCsv(it) }
        "CSV gespeichert"
    }

    fun importJson(uri: Uri) = transfer("Das Backup konnte nicht gelesen werden.") {
        // A countdown of the replaced data would be meaningless.
        container.restTimer.skip()
        val summary = openInput(uri).use { container.backup.importJson(it) }
        "Wiederhergestellt: ${summary.sessions} Trainings, ${summary.templates} Vorlagen, ${summary.exercises} Übungen"
    }

    /** Runs in the app scope: an export or restore must not be cut off by leaving the screen. */
    private fun transfer(failure: String, block: suspend () -> String) {
        container.scope.launch {
            val message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidBackupException) {
                e.message ?: failure
            } catch (e: Exception) {
                failure
            }
            messageChannel.send(message)
        }
    }

    // "wt" truncates, otherwise overwriting a longer file would leave garbage at its end.
    private fun openOutput(uri: Uri): OutputStream =
        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")) { "No stream for $uri" }

    private fun openInput(uri: Uri): InputStream =
        requireNotNull(app.contentResolver.openInputStream(uri)) { "No stream for $uri" }
}
