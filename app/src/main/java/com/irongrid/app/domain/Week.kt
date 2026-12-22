package com.irongrid.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Calendar week from Monday to Sunday. */
data class Week(val monday: LocalDate) {
    val sunday: LocalDate get() = monday.plusDays(6)

    fun startMillis(zone: ZoneId = ZoneId.systemDefault()): Long = monday.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Exclusive end; calculated from the date so that DST changes are handled correctly. */
    fun endMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        monday.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()

    companion object {
        /** [offset] 0 is the current week, -1 the one before. */
        fun relative(offset: Int, today: LocalDate = LocalDate.now()): Week =
            Week(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset.toLong()))
    }
}
