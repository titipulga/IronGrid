package com.irongrid.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.irongrid.app.data.model.EquipmentType
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.seed.MovementDefaults
import com.irongrid.app.data.seed.MuscleProfiles

/**
 * v1.1: adds `usesBodyweightLoad` and gives machines and isolation exercises a movement pattern.
 * Only the exercise catalog is touched, workouts, templates and bodyweights stay as they are.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN usesBodyweightLoad INTEGER NOT NULL DEFAULT 0")
        val converters = Converters()
        val exercises = db.query(
            "SELECT id, seedKey, name, equipmentType, movementPattern, primaryMuscles, strengthFactor, bodyweightFactor FROM exercises",
        ).use { row ->
            buildList {
                while (row.moveToNext()) {
                    add(
                        ExerciseEntity(
                            id = row.getLong(0),
                            seedKey = if (row.isNull(1)) null else row.getString(1),
                            name = row.getString(2),
                            equipmentType = EquipmentType.valueOf(row.getString(3)),
                            movementPattern = MovementPattern.valueOf(row.getString(4)),
                            primaryMuscles = converters.stringToMuscles(row.getString(5)),
                            strengthFactor = row.getDouble(6),
                            bodyweightFactor = row.getDouble(7),
                        ),
                    )
                }
            }
        }
        exercises.forEach { old ->
            val new = MovementDefaults.upgradeFromV1(old)
            if (new != old) {
                db.execSQL(
                    "UPDATE exercises SET movementPattern = ?, strengthFactor = ?, usesBodyweightLoad = ? WHERE id = ?",
                    arrayOf<Any>(new.movementPattern.name, new.strengthFactor, if (new.usesBodyweightLoad) 1 else 0, new.id),
                )
            }
        }
    }
}

/**
 * v1.2: sub-muscle weights, execution and pauses. All new columns are empty at first, which means
 * "as before". The pullover starts to count for the triceps, see [MuscleProfiles.upgradeFromV2].
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exercises ADD COLUMN subMuscleWeights TEXT NOT NULL DEFAULT ''")
        listOf("template_exercises", "session_exercises", "sets").forEach { table ->
            db.execSQL("ALTER TABLE $table ADD COLUMN executionConfig TEXT")
            db.execSQL("ALTER TABLE $table ADD COLUMN stretchHoldSec INTEGER")
            db.execSQL("ALTER TABLE $table ADD COLUMN contractionHoldSec INTEGER")
        }
        val converters = Converters()
        val exercises = db.query(
            "SELECT id, seedKey, name, equipmentType, primaryMuscles, secondaryMuscles FROM exercises WHERE seedKey IS NOT NULL",
        ).use { row ->
            buildList {
                while (row.moveToNext()) {
                    add(
                        ExerciseEntity(
                            id = row.getLong(0),
                            seedKey = row.getString(1),
                            name = row.getString(2),
                            equipmentType = EquipmentType.valueOf(row.getString(3)),
                            primaryMuscles = converters.stringToMuscles(row.getString(4)),
                            secondaryMuscles = converters.stringToMuscles(row.getString(5)),
                        ),
                    )
                }
            }
        }
        exercises.forEach { old ->
            val new = MuscleProfiles.upgradeFromV2(old)
            if (new != old) {
                db.execSQL(
                    "UPDATE exercises SET primaryMuscles = ?, secondaryMuscles = ? WHERE id = ?",
                    arrayOf<Any>(converters.musclesToString(new.primaryMuscles), converters.musclesToString(new.secondaryMuscles), new.id),
                )
            }
        }
    }
}
