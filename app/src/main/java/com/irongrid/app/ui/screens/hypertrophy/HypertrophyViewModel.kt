package com.irongrid.app.ui.screens.hypertrophy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.irongrid.app.AppContainer
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.VolumePreset
import com.irongrid.app.domain.Week
import com.irongrid.app.domain.calculator.ExerciseStrength
import com.irongrid.app.domain.calculator.IndexPoint
import com.irongrid.app.domain.calculator.PatternStrength
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.domain.hypertrophy.VolumeCalculator
import com.irongrid.app.domain.hypertrophy.WeeklyVolume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class VolumeUi(
    val offset: Int,
    val week: Week,
    val volume: WeeklyVolume,
    val settings: AppSettings,
    /** Basis for suggestions that fit what was already done. */
    val sets: List<LoggedSet>,
    val exercises: Map<Long, ExerciseEntity>,
)

data class StrengthUi(
    val bodyweightKg: Double?,
    val weeklyAverageKg: Double?,
    /** Change against the average of the week before. */
    val averageChangeKg: Double?,
    val exercises: List<ExerciseStrength>,
    val patterns: List<PatternStrength>,
    val index: Double?,
    val trend: List<IndexPoint>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HypertrophyViewModel(private val container: AppContainer) : ViewModel() {
    private val offset = MutableStateFlow(0)

    val volume: StateFlow<VolumeUi?> = offset.flatMapLatest { weeks ->
        val week = Week.relative(weeks)
        combine(
            container.workouts.loggedSets(week.startMillis(), week.endMillis()),
            container.exercises.byId,
            container.settings.settings,
        ) { sets, exercises, settings ->
            VolumeUi(weeks, week, VolumeCalculator.weekly(sets, exercises, settings), settings, sets, exercises)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val strength: StateFlow<StrengthUi?> = combine(
        container.workouts.loggedSets(from = trendStart()),
        container.exercises.byId,
        container.bodyweights.history,
        container.settings.settings,
    ) { sets, exercises, bodyweights, settings ->
        val today = LocalDate.now()
        val strengths = StrengthCalculator.exerciseStrengths(sets, exercises, bodyweights, settings.sex, today)
        val patterns = StrengthCalculator.patternStrengths(strengths)
        val average = bodyweights.weeklyAverage(today.toEpochDay())
        val previousAverage = bodyweights.weeklyAverage(today.toEpochDay() - 7)
        StrengthUi(
            bodyweightKg = bodyweights.latest?.weightKg,
            weeklyAverageKg = average,
            averageChangeKg = if (average != null && previousAverage != null) average - previousAverage else null,
            exercises = strengths,
            patterns = patterns,
            index = StrengthCalculator.index(patterns),
            trend = StrengthCalculator.indexTrend(sets, exercises, bodyweights, settings.sex, today),
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun previousWeek() = offset.update { it - 1 }
    fun nextWeek() = offset.update { (it + 1).coerceAtMost(0) }

    fun applyPreset(preset: VolumePreset) {
        container.scope.launch { container.settings.applyVolumePreset(preset) }
    }

    fun logBodyweight(date: LocalDate, weightKg: Double) {
        container.scope.launch { container.bodyweights.log(date, weightKg) }
    }

    /** The first trend point looks back a full rating window itself. */
    private fun trendStart(): Long = LocalDate.now()
        .minusWeeks(TREND_WEEKS)
        .minusDays(StrengthCalculator.WINDOW_DAYS)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val TREND_WEEKS = 12L
    }
}
