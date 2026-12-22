package com.irongrid.app.data.repository

import androidx.room.withTransaction
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.db.TemplateEntity
import com.irongrid.app.data.db.TemplateExerciseEntity
import com.irongrid.app.data.db.TemplateWithExercises
import kotlinx.coroutines.flow.Flow

class TemplateRepository(private val db: IronGridDatabase) {
    private val dao = db.templateDao()

    val all: Flow<List<TemplateWithExercises>> = dao.observeAll()

    suspend fun get(id: Long): TemplateWithExercises? = dao.get(id)

    /** Replaces the whole exercise list; the list order defines the order in the workout. */
    suspend fun save(id: Long, name: String, exercises: List<TemplateExerciseEntity>): Long = db.withTransaction {
        val existing = if (id != 0L) dao.get(id)?.template else null
        val templateId = if (existing != null) {
            dao.upsert(existing.copy(name = name))
            existing.id
        } else {
            dao.upsert(TemplateEntity(name = name, orderIndex = dao.nextOrderIndex()))
        }
        dao.clearExercises(templateId)
        dao.insertExercises(
            exercises.mapIndexed { index, item -> item.copy(id = 0, templateId = templateId, orderIndex = index) },
        )
        templateId
    }

    suspend fun duplicate(id: Long) {
        val source = dao.get(id) ?: return
        save(0, "${source.template.name} (Kopie)", source.sortedExercises.map { it.item })
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
