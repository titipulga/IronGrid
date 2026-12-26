package com.irongrid.app.data.repository

import com.irongrid.app.data.db.ExerciseDao
import com.irongrid.app.data.db.ExerciseEntity
import com.irongrid.app.data.seed.ExerciseCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExerciseRepository(private val dao: ExerciseDao, private val photos: PhotoStore) {
    /** Includes archived entries, needed to resolve exercises of past workouts. */
    val all: Flow<List<ExerciseEntity>> = dao.observeAll()
    val active: Flow<List<ExerciseEntity>> = all.map { list -> list.filterNot { it.isArchived } }
    val byId: Flow<Map<Long, ExerciseEntity>> = all.map { list -> list.associateBy { it.id } }

    fun observe(id: Long): Flow<ExerciseEntity?> = dao.observe(id)
    suspend fun get(id: Long): ExerciseEntity? = dao.get(id)

    /**
     * Adds catalog entries that are not in the database yet, existing ones are never touched.
     * Entries that the user already created under the same name are left out.
     */
    suspend fun seedCatalog() {
        val existing = dao.getAll()
        val keys = existing.map { it.seedKey }.toSet()
        val names = existing.map { it.name.lowercase() }.toSet()
        val missing = ExerciseCatalog.entries.filter { it.seedKey !in keys && it.name.lowercase() !in names }
        if (missing.isNotEmpty()) dao.insertAll(missing)
    }

    /** Inserts or updates and cleans up a replaced photo. Returns the id. */
    suspend fun save(exercise: ExerciseEntity): Long {
        if (exercise.id == 0L) return dao.insert(exercise)
        val previousPhoto = dao.get(exercise.id)?.photoFileName
        dao.update(exercise)
        if (previousPhoto != null && previousPhoto != exercise.photoFileName) photos.delete(previousPhoto)
        return exercise.id
    }

    /**
     * Deletes unused custom entries for good. Catalog entries and exercises with history are only
     * hidden, so past workouts stay complete.
     */
    suspend fun remove(exercise: ExerciseEntity) {
        if (exercise.isCustom && dao.usageCount(exercise.id) == 0) {
            dao.delete(exercise.id)
            exercise.photoFileName?.let { photos.delete(it) }
        } else {
            dao.removeFromTemplates(exercise.id)
            dao.setArchived(exercise.id, true)
        }
    }

    suspend fun restore(id: Long) = dao.setArchived(id, false)
}
