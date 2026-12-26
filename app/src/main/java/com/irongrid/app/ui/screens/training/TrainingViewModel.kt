package com.irongrid.app.ui.screens.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.TemplateWithExercises
import com.irongrid.app.data.repository.WorkoutRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrainingViewModel(private val container: AppContainer) : ViewModel() {
    val templates: StateFlow<List<TemplateWithExercises>?> =
        container.templates.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val history: StateFlow<List<SessionWithExercises>?> =
        container.workouts.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val active: StateFlow<SessionEntity?> =
        container.workouts.activeSession.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val showHolds: StateFlow<Boolean> =
        container.settings.settings.map { it.showHolds }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun start(templateId: Long?, onStarted: (Long) -> Unit) {
        viewModelScope.launch {
            val remember = WorkoutRepository.Remember(container.settings.settings.first())
            onStarted(container.workouts.start(templateId, defaultName = "Freies Training", remember))
        }
    }

    fun duplicate(id: Long) = viewModelScope.launch { container.templates.duplicate(id) }
    fun delete(id: Long) = viewModelScope.launch { container.templates.delete(id) }
}
