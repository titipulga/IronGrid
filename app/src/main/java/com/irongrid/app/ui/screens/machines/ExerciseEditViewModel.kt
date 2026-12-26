package com.irongrid.app.ui.screens.machines

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.data.seed.MuscleProfiles
import kotlinx.coroutines.launch
import java.io.File

/** Edits a copy, nothing is stored before [save]. */
class ExerciseEditViewModel(private val container: AppContainer, private val exerciseId: Long) : ViewModel() {
    var draft by mutableStateOf<ExerciseEntity?>(null)
        private set
    var photoError by mutableStateOf(false)
        private set
    private var original: ExerciseEntity? = null
    private var patternChosen = false

    val isNew: Boolean get() = exerciseId == 0L
    val hasChanges: Boolean get() = draft != original
    val canSave: Boolean get() = draft?.let { it.name.isNotBlank() && MuscleProfiles.weights(it).isNotEmpty() } == true

    init {
        viewModelScope.launch {
            original = if (isNew) ExerciseEntity(name = "", equipmentType = EquipmentType.PIN_LOADED)
            else container.exercises.get(exerciseId)
            draft = original
        }
    }

    /** New exercises get a movement pattern that fits their name, until the user picks one. */
    fun update(transform: (ExerciseEntity) -> ExerciseEntity) {
        draft = draft?.let(transform)?.let { if (isNew && !patternChosen) MovementDefaults.suggest(it) else it }
    }

    fun updateStrength(transform: (ExerciseEntity) -> ExerciseEntity) {
        val before = draft ?: return
        val after = transform(before)
        if (after.movementPattern != before.movementPattern || after.strengthFactor != before.strengthFactor) patternChosen = true
        update { after }
    }

    fun photoFile(name: String): File = container.photos.file(name)

    fun createCameraUri(): Uri = container.photos.createCameraUri()

    fun importPhoto(uri: Uri) {
        viewModelScope.launch {
            val name = container.photos.import(uri)
            photoError = name == null
            if (name != null) {
                discardDraftPhoto()
                update { it.copy(photoFileName = name) }
            }
        }
    }

    fun removePhoto() {
        discardDraftPhoto()
        update { it.copy(photoFileName = null) }
    }

    /** Removes a photo that was imported but never saved. */
    private fun discardDraftPhoto() {
        val name = draft?.photoFileName
        if (name != null && name != original?.photoFileName) container.photos.delete(name)
    }

    fun save(onDone: () -> Unit) {
        val exercise = draft?.takeIf { canSave } ?: return
        viewModelScope.launch {
            container.exercises.save(exercise.copy(name = exercise.name.trim(), brand = exercise.brand.trim()))
            original = exercise
            draft = exercise
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val exercise = original ?: return
        viewModelScope.launch {
            discardDraftPhoto()
            container.exercises.remove(exercise)
            draft = original
            onDone()
        }
    }

    override fun onCleared() = discardDraftPhoto()
}
