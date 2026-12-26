package com.irongrid.app.data.model

import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.db.SessionEntity
import com.irongrid.app.data.db.SessionExerciseEntity
import com.irongrid.app.data.db.SetEntity
import com.irongrid.app.data.db.TemplateEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import kotlinx.serialization.Serializable

/** Complete content of the app. New fields need a default value so that old backups stay readable. */
@Serializable
data class BackupFile(
    val app: String,
    val version: Int,
    val exportedAt: Long,
    val settings: AppSettings = AppSettings(),
    val exercises: List<ExerciseEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val templateExercises: List<TemplateExerciseEntity> = emptyList(),
    val sessions: List<SessionEntity> = emptyList(),
    val sessionExercises: List<SessionExerciseEntity> = emptyList(),
    val sets: List<SetEntity> = emptyList(),
    val bodyweights: List<BodyweightEntity> = emptyList(),
    /** File name to Base64 encoded JPEG. */
    val photos: Map<String, String> = emptyMap(),
) {
    companion object {
        const val APP_ID = "IronGrid"

        /**
         * 2 (v1.1): exercises know whether the bodyweight counts, more of them have a movement pattern.
         * 3 (v1.2): sub-muscle weights, execution and pauses. All of them are optional.
         */
        const val VERSION = 3
    }
}
