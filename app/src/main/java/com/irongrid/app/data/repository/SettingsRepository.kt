package com.irongrid.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.IntensityDisplay
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.model.VolumeLandmarks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

class SettingsRepository(private val store: DataStore<Preferences>) {
    val settings: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)
        .distinctUntilChanged()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { write(it, transform(read(it))) }
    }

    suspend fun setLandmarks(muscle: MuscleGroup, landmarks: VolumeLandmarks?) = update {
        val value = landmarks?.normalized()?.takeIf { l -> l != AppSettings.DEFAULT_LANDMARKS }
        it.copy(landmarks = if (value == null) it.landmarks - muscle else it.landmarks + (muscle to value))
    }

    private fun read(prefs: Preferences): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            restTimerSeconds = prefs[REST_SECONDS] ?: defaults.restTimerSeconds,
            autoStartTimer = prefs[AUTO_START] ?: defaults.autoStartTimer,
            intensityDisplay = enumOrDefault(prefs[INTENSITY], defaults.intensityDisplay),
            defaultIncrementKg = prefs[INCREMENT] ?: defaults.defaultIncrementKg,
            availablePlatesKg = prefs[PLATES]
                ?.split(';')?.mapNotNull { it.toDoubleOrNull() }?.sortedDescending()
                ?: defaults.availablePlatesKg,
            secondarySetWeight = prefs[SECONDARY_WEIGHT] ?: defaults.secondarySetWeight,
            sex = enumOrDefault(prefs[SEX], defaults.sex),
            landmarks = prefs[LANDMARKS]?.let(::decodeLandmarks) ?: defaults.landmarks,
            multipressWeightKg = prefs[MULTIPRESS] ?: defaults.multipressWeightKg,
        )
    }

    private fun write(prefs: androidx.datastore.preferences.core.MutablePreferences, s: AppSettings) {
        prefs[REST_SECONDS] = s.restTimerSeconds.coerceIn(15, 900)
        prefs[AUTO_START] = s.autoStartTimer
        prefs[INTENSITY] = s.intensityDisplay.name
        prefs[INCREMENT] = s.defaultIncrementKg.coerceIn(0.25, 50.0)
        prefs[PLATES] = s.availablePlatesKg.joinToString(";")
        prefs[SECONDARY_WEIGHT] = s.secondarySetWeight.coerceIn(0.0, 1.0)
        prefs[SEX] = s.sex.name
        prefs[LANDMARKS] = Json.encodeToString(s.landmarks.mapValues { it.value.normalized() })
        prefs[MULTIPRESS] = s.multipressWeightKg.coerceIn(0.0, 100.0)
    }

    private fun decodeLandmarks(json: String): Map<MuscleGroup, VolumeLandmarks> =
        runCatching { Json.decodeFromString<Map<MuscleGroup, VolumeLandmarks>>(json) }.getOrDefault(emptyMap())

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        val REST_SECONDS = intPreferencesKey("rest_timer_seconds")
        val AUTO_START = booleanPreferencesKey("auto_start_timer")
        val INTENSITY = stringPreferencesKey("intensity_display")
        val INCREMENT = doublePreferencesKey("default_increment")
        val PLATES = stringPreferencesKey("available_plates")
        val SECONDARY_WEIGHT = doublePreferencesKey("secondary_set_weight")
        val SEX = stringPreferencesKey("sex")
        val LANDMARKS = stringPreferencesKey("landmarks")
        val MULTIPRESS = doublePreferencesKey("multipress_weight")
    }
}
