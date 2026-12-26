package com.irongrid.app.ui.screens.machines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.data.seed.MuscleProfiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CatalogFilter(val label: String) {
    ALL("Alle"),
    GYM80("gym80"),
    PIN_LOADED("Steckgewicht"),
    PLATE_LOADED("Plate-Loaded"),
    FREE_WEIGHT("Freihantel"),
    CUSTOM("Eigene");

    fun matches(exercise: ExerciseEntity): Boolean = when (this) {
        ALL -> true
        GYM80 -> exercise.brand.equals(ExerciseCatalog.GYM80, ignoreCase = true)
        PIN_LOADED -> exercise.equipmentType == EquipmentType.PIN_LOADED
        PLATE_LOADED -> exercise.equipmentType == EquipmentType.PLATE_LOADED
        FREE_WEIGHT -> exercise.equipmentType == EquipmentType.BARBELL || exercise.equipmentType == EquipmentType.DUMBBELL
        CUSTOM -> exercise.isCustom
    }
}

data class CatalogQuery(
    val text: String = "",
    val filter: CatalogFilter = CatalogFilter.ALL,
    val muscle: MuscleGroup? = null,
) {
    /** Every word has to match somewhere, so "latzug gym" and "gym80 lat" both work. */
    fun matches(exercise: ExerciseEntity): Boolean {
        if (!filter.matches(exercise)) return false
        if (muscle != null && muscle !in exercise.primaryMuscles && muscle !in exercise.secondaryMuscles) return false
        val haystack = buildString {
            append(exercise.name).append(' ').append(exercise.brand).append(' ').append(exercise.equipmentType.label)
            exercise.primaryMuscles.forEach { append(' ').append(it.label) }
            // "obere brust" or "serratus" finds what trains exactly this region.
            MuscleProfiles.weights(exercise).filterValues(MuscleProfiles::isPrimary).keys.forEach { append(' ').append(it.label) }
        }.lowercase()
        return text.lowercase().split(' ').filter { it.isNotBlank() }.all { it in haystack }
    }
}

class MachinesViewModel(private val container: AppContainer) : ViewModel() {
    val query = MutableStateFlow(CatalogQuery())

    val exercises: StateFlow<List<ExerciseEntity>?> = combine(container.exercises.active, query) { list, query ->
        // Primary matches first when filtering by muscle.
        list.filter(query::matches).sortedByDescending { query.muscle != null && query.muscle in it.primaryMuscles }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val machines: StateFlow<List<ExerciseEntity>> =
        container.exercises.active.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val bodyweight: StateFlow<Double?> = container.bodyweights.history.map { it.latest?.weightKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        container.scope.launch { container.settings.update(transform) }
    }
}
