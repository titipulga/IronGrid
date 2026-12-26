package com.irongrid.app.ui.screens.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SessionExerciseWithSets
import com.irongrid.app.data.db.SessionWithExercises
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.ExecutionOption
import com.irongrid.app.data.model.HoldKind
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.repository.CompletionResult
import com.irongrid.app.data.repository.WorkoutRepository
import com.irongrid.app.domain.calculator.WarmupSet
import com.irongrid.app.domain.hypertrophy.ExecutionChoice
import com.irongrid.app.domain.hypertrophy.ExecutionEngine
import com.irongrid.app.domain.hypertrophy.ProgressionEngine
import com.irongrid.app.domain.hypertrophy.ProgressionResult
import com.irongrid.app.domain.hypertrophy.ProgressionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SetUi(
    val set: SetEntity,
    /** Position among the sets of the same type, or W / D. */
    val badge: String,
    /** The matching set of the last workout. */
    val ghost: SetEntity?,
)

data class ExerciseUi(
    val item: SessionExerciseEntity,
    val exercise: ExerciseEntity,
    val sets: List<SetUi>,
    val showExtra: Boolean,
    val progression: ProgressionResult?,
    /** Verdict of the last workout, shown until the first working set is done. */
    val lastProgression: ProgressionResult?,
    /** Grip, stance and angle that make sense for this exercise. */
    val choices: List<ExecutionChoice>,
) {
    /** Best guess for the working weight: entered, recommended or used last time. */
    val workingWeightKg: Double?
        get() = sets.filter { it.set.type == SetType.WORKING && it.set.weightKg != null }.maxOfOrNull { it.set.totalKg }
            ?: lastProgression?.suggestedWeightKg
            ?: sets.filter { it.set.type == SetType.WORKING }.mapNotNull { it.ghost?.totalKg }.maxOrNull()

    val targets: ExerciseTargets
        get() = ExerciseTargets(item.targetSets, item.repMin, item.repMax, item.targetRir, item.incrementKg)
}

data class WorkoutUi(val session: SessionEntity, val exercises: List<ExerciseUi>, val settings: AppSettings) {
    val isRunning: Boolean get() = session.finishedAt == null
    val asRpe: Boolean get() = settings.intensityDisplay == IntensityDisplay.RPE
    val completedSets: Int get() = exercises.sumOf { e -> e.sets.count { it.set.completed && it.set.type != SetType.WARMUP } }
    val openSets: Int get() = exercises.sumOf { e -> e.sets.count { !it.set.completed } }
}

/** Drives the running workout and the later editing of a finished one. */
class WorkoutViewModel(private val container: AppContainer, private val sessionId: Long) : ViewModel() {
    private val workouts = container.workouts

    /** Explicitly opened or closed add-on weight fields per session exercise. */
    private val extraVisible = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    private val previousCache = mutableMapOf<Long, List<SetEntity>>()
    private val writeLock = Mutex()
    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    val ui: StateFlow<WorkoutUi?> = combine(
        workouts.session(sessionId),
        container.settings.settings,
        extraVisible,
    ) { session, settings, extra -> session?.let { build(it, settings, extra) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val catalog: StateFlow<List<ExerciseEntity>> =
        container.exercises.active.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val restTimer = container.restTimer

    private suspend fun build(session: SessionWithExercises, settings: AppSettings, extra: Map<Long, Boolean>) = WorkoutUi(
        session.session,
        session.sortedExercises.map { entry ->
            // Finished workouts of the past do not change while this one is open.
            val previous = previousCache.getOrPut(entry.exercise.id) {
                workouts.previousSets(entry.exercise.id, sessionId, session.session.startedAt)
            }
            buildExercise(entry, previous, extra[entry.item.id])
        },
        settings,
    )

    private fun buildExercise(entry: SessionExerciseWithSets, previous: List<SetEntity>, extraOverride: Boolean?): ExerciseUi {
        val counters = mutableMapOf<SetType, Int>()
        val sets = entry.sortedSets
        val progression = ProgressionEngine.evaluate(entry.item, sets, previous)
        return ExerciseUi(
            item = entry.item,
            exercise = entry.exercise,
            sets = sets.map { set ->
                val index = counters.merge(set.type, 1, Int::plus)!! - 1
                SetUi(
                    set = set,
                    badge = if (set.type == SetType.WORKING) "${index + 1}" else set.type.badge,
                    ghost = previous.filter { it.type == set.type }.getOrNull(index),
                )
            },
            showExtra = entry.exercise.equipmentType.hasStack &&
                (extraOverride ?: (sets + previous).any { it.extraKg > 0 }),
            progression = progression,
            lastProgression = if (progression == null) ProgressionEngine.evaluate(entry.item, previous, emptyList()) else null,
            choices = ExecutionEngine.choices(entry.exercise),
        )
    }

    /**
     * Writes run one after the other in the order of the user's actions. They belong to the app
     * scope, so leaving the screen never drops the last input.
     */
    private fun write(block: suspend () -> Unit) {
        container.scope.launch(Dispatchers.Main.immediate) { writeLock.withLock { block() } }
    }

    fun setWeight(id: Long, kg: Double?) = write { workouts.setWeight(id, kg) }
    fun setExtra(id: Long, kg: Double) = write { workouts.setExtra(id, kg) }
    fun setReps(id: Long, reps: Int?) = write { workouts.setReps(id, reps) }
    fun setRir(id: Long, rir: Int) = write { workouts.setRir(id, rir) }
    fun cycleType(id: Long) = write { workouts.cycleType(id) }
    fun deleteSet(id: Long) = write { workouts.deleteSet(id) }

    /** With a [setId] the change is an override for this set only. */
    fun toggleOption(exercise: ExerciseUi, setId: Long?, option: ExecutionOption) =
        write { workouts.toggleOption(exercise.item.id, setId, option) }

    fun setHold(exercise: ExerciseUi, setId: Long?, kind: HoldKind, seconds: Int) =
        write { workouts.setHold(exercise.item.id, setId, kind, seconds) }

    fun clearSetExecution(setId: Long) = write { workouts.clearSetExecution(setId) }

    fun addSet(exercise: ExerciseUi) = write { workouts.addSet(exercise.item.id) }

    fun stepReps(set: SetUi, delta: Int, item: SessionExerciseEntity) = write {
        // An empty field starts from the last workout, or from the bottom of the target range.
        val start = set.ghost?.reps?.plus(delta) ?: item.repMin
        workouts.stepReps(set.set.id, delta, start)
    }

    fun toggleExtra(exercise: ExerciseUi) {
        val show = !exercise.showExtra
        extraVisible.update { it + (exercise.item.id to show) }
        if (!show) write { workouts.clearOpenExtras(exercise.item.id) }
    }

    fun toggleCompleted(set: SetUi, exercise: ExerciseUi) = write {
        // A closed add-on row means "without extra plates", even if there were some last time.
        val ghost = if (exercise.showExtra) set.ghost else set.ghost?.copy(extraKg = 0.0)
        when (workouts.toggleCompleted(set.set.id, exercise.exercise.equipmentType, ghost)) {
            CompletionResult.COMPLETED -> {
                val settings = container.settings.settings.first()
                val running = ui.value?.isRunning == true
                if (running && settings.autoStartTimer && set.set.type != SetType.WARMUP) {
                    restTimer.start(settings.restTimerSeconds)
                }
            }
            CompletionResult.MISSING_WEIGHT -> messageChannel.send("Trage zuerst das Gewicht ein.")
            CompletionResult.MISSING_REPS -> messageChannel.send("Trage zuerst die Wiederholungen ein.")
            CompletionResult.REOPENED -> Unit
        }
    }

    fun applySuggestion(exercise: ExerciseUi) {
        val weight = (exercise.progression ?: exercise.lastProgression)
            ?.takeIf { it.status == ProgressionStatus.INCREASE }?.suggestedWeightKg ?: return
        write { workouts.applyWeight(exercise.item.id, weight) }
    }

    fun insertWarmups(exercise: ExerciseUi, warmups: List<WarmupSet>) = write {
        workouts.insertWarmups(exercise.item.id, warmups.map { it.weightKg to it.reps })
    }

    fun updateTargets(exercise: ExerciseUi, targets: ExerciseTargets) = write {
        workouts.updateTargets(
            exercise.item.copy(
                targetSets = targets.sets,
                repMin = targets.repMin,
                repMax = targets.repMax,
                targetRir = targets.rir,
                incrementKg = targets.incrementKg,
            ),
        )
    }

    fun moveExercise(exercise: ExerciseUi, delta: Int) = write { workouts.moveExercise(sessionId, exercise.item.id, delta) }
    fun removeExercise(exercise: ExerciseUi) = write { workouts.removeExercise(exercise.item.id) }

    fun addExercises(ids: List<Long>) = write {
        val settings = container.settings.settings.first()
        workouts.addExercises(sessionId, ids, settings.defaultIncrementKg, WorkoutRepository.Remember(settings))
    }

    suspend fun createExercise(exercise: ExerciseEntity): Long = container.exercises.save(exercise)
    fun saveSetup(exercise: ExerciseEntity) = write { container.exercises.save(exercise) }
    fun photoFile(name: String) = container.photos.file(name)

    fun updateSettings(transform: (AppSettings) -> AppSettings) = write { container.settings.update(transform) }

    fun startTimer() = write { restTimer.start(container.settings.settings.first().restTimerSeconds) }

    /** Calls [onDone] with true if the workout was kept. */
    fun finish(onDone: (Boolean) -> Unit) = write {
        restTimer.skip()
        onDone(workouts.finish(sessionId))
    }

    fun discard(onDone: () -> Unit) = write {
        restTimer.skip()
        workouts.delete(sessionId)
        onDone()
    }
}
