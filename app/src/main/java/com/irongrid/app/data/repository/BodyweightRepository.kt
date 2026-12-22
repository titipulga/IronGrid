package com.irongrid.app.data.repository

import com.irongrid.app.data.db.BodyweightDao
import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.domain.calculator.BodyweightHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class BodyweightRepository(private val dao: BodyweightDao) {
    val entries: Flow<List<BodyweightEntity>> = dao.observeAll()
    val history: Flow<BodyweightHistory> = entries.map(::BodyweightHistory)

    /** One entry per day, a second one on the same day replaces the first. */
    suspend fun log(date: LocalDate, weightKg: Double) = dao.upsert(BodyweightEntity(date.toEpochDay(), weightKg))

    suspend fun delete(epochDay: Long) = dao.delete(epochDay)
}
