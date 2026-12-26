package com.irongrid.app.domain

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** German number and date formats, independent of the device locale. */
object Format {
    private val locale: Locale = Locale.GERMANY
    private val symbols = DecimalFormatSymbols(locale)

    private fun number(value: Double, pattern: String): String =
        DecimalFormat(pattern, symbols).apply { roundingMode = RoundingMode.HALF_UP }.format(value)

    /** 102.5 -> "102,5", 100.0 -> "100" */
    fun kg(value: Double): String = number(value, "0.##")

    fun signedKg(value: Double): String = (if (value >= 0) "+" else "−") + kg(abs(value))

    /** Whole percent with sign: "+5 %", "−3 %", "±0 %". */
    fun signedPercent(value: Double): String {
        val rounded = value.roundToInt()
        return "${if (rounded > 0) "+" else if (rounded < 0) "−" else "±"}${abs(rounded)} %"
    }

    /** One decimal at most, for calculated values such as the e1RM. */
    fun oneDecimal(value: Double): String = number(value, "0.#")

    fun sets(value: Double): String = number(value, "0.#")

    fun ratio(value: Double): String = number(value, "0.00") + "×"

    fun volume(value: Double): String = number(value, "#,##0")

    /** Accepts German and English decimal separators. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    fun clock(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        return if (s >= 3600) "%d:%02d:%02d".format(locale, s / 3600, s / 60 % 60, s % 60)
        else "%d:%02d".format(locale, s / 60, s % 60)
    }

    fun duration(millis: Long): String {
        val minutes = millis / 60_000
        return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
    }

    /** "1:12 h" or "48 min", for tiles that are too narrow for [duration]. */
    fun shortDuration(millis: Long): String {
        val minutes = millis / 60_000
        return if (minutes >= 60) "%d:%02d h".format(locale, minutes / 60, minutes % 60) else "$minutes min"
    }

    fun intensity(rir: Int, asRpe: Boolean): String = when {
        asRpe -> if (rir >= 3) "RPE ≤7" else "RPE ${10 - rir}"
        rir <= 0 -> "Versagen"
        rir >= 3 -> "3+ RIR"
        else -> "$rir RIR"
    }

    private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, locale)
    private val dayMonth = formatter("d. MMM")
    private val shortDate = formatter("dd.MM.")
    private val fullDate = formatter("EEE, d. MMM yyyy")
    private val numericDate = formatter("dd.MM.yyyy")
    private val month = formatter("MMMM yyyy")

    fun dayMonth(date: LocalDate): String = dayMonth.format(date)
    fun shortDate(date: LocalDate): String = shortDate.format(date)
    fun fullDate(date: LocalDate): String = fullDate.format(date)
    fun numericDate(date: LocalDate): String = numericDate.format(date)
    fun month(date: LocalDate): String = month.format(date)

    fun toDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
}
