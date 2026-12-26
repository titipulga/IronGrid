package com.irongrid.app.data.db

import androidx.room.TypeConverter
import com.irongrid.app.data.model.ExecutionConfig
import com.irongrid.app.data.model.MuscleGroup
import com.irongrid.app.data.model.SubMuscle

/** Enums are stored by name through Room's built-in support, only collections need a converter. */
class Converters {
    @TypeConverter
    fun musclesToString(muscles: List<MuscleGroup>): String = muscles.joinToString(",") { it.name }

    @TypeConverter
    fun stringToMuscles(value: String): List<MuscleGroup> =
        value.split(',').mapNotNull(MuscleGroup::fromNameOrNull)

    /** "UPPER_CHEST:1.0,MID_CHEST:0.5" */
    @TypeConverter
    fun weightsToString(weights: Map<SubMuscle, Double>): String = weights.entries.joinToString(",") { "${it.key.name}:${it.value}" }

    @TypeConverter
    fun stringToWeights(value: String): Map<SubMuscle, Double> = value.split(',').mapNotNull { entry ->
        val muscle = SubMuscle.fromNameOrNull(entry.substringBefore(':')) ?: return@mapNotNull null
        val weight = entry.substringAfter(':', "").toDoubleOrNull() ?: return@mapNotNull null
        muscle to weight
    }.toMap()

    @TypeConverter
    fun executionToString(execution: ExecutionConfig?): String? = execution?.toString()

    @TypeConverter
    fun stringToExecution(value: String?): ExecutionConfig? = value?.let(ExecutionConfig::parse)
}
