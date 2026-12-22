package com.irongrid.app.data.db

import androidx.room.TypeConverter
import com.irongrid.app.data.model.MuscleGroup

/** Enums are stored by name through Room's built-in support, only lists need a converter. */
class Converters {
    @TypeConverter
    fun musclesToString(muscles: List<MuscleGroup>): String = muscles.joinToString(",") { it.name }

    @TypeConverter
    fun stringToMuscles(value: String): List<MuscleGroup> =
        value.split(',').mapNotNull(MuscleGroup::fromNameOrNull)
}
