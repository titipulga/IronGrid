package com.irongrid.app

import com.irongrid.app.data.db.BodyweightEntity
import com.irongrid.app.data.db.LoggedSet
import com.irongrid.app.data.model.AppSettings
import com.irongrid.app.data.model.MovementPattern
import com.irongrid.app.data.model.SetType
import com.irongrid.app.data.model.Sex
import com.irongrid.app.data.seed.ExerciseCatalog
import com.irongrid.app.domain.Format
import com.irongrid.app.domain.Week
import com.irongrid.app.domain.calculator.BodyweightHistory
import com.irongrid.app.domain.calculator.Loading
import com.irongrid.app.domain.calculator.OneRepMaxCalculator
import com.irongrid.app.domain.calculator.PlateCalculator
import com.irongrid.app.domain.calculator.StrengthCalculator
import com.irongrid.app.domain.calculator.StrengthLevel
import com.irongrid.app.domain.calculator.StrengthStandards
import com.irongrid.app.domain.calculator.WarmupCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CalculatorTest {
    private val all = AppSettings.ALL_PLATES_KG

    @Test
    fun `epley counts reps in reserve and can be inverted`() {
        assertEquals(133.333, OneRepMaxCalculator.e1rm(100.0, 10, 0), 0.001)
        assertEquals(OneRepMaxCalculator.e1rm(100.0, 10, 0), OneRepMaxCalculator.e1rm(100.0, 8, 2), 1e-9)
        assertEquals(100.0, OneRepMaxCalculator.weightFor(OneRepMaxCalculator.e1rm(100.0, 7, 1), 7, 1), 1e-9)
        assertEquals(0.0, OneRepMaxCalculator.e1rm(100.0, 0, 0), 0.0)
    }

    @Test
    fun `barbell is loaded symmetrically with the fewest plates`() {
        val load = PlateCalculator.load(102.5, 20.0, 2, all)
        assertEquals(listOf(25.0, 15.0, 1.25), load.perSide)
        assertTrue(load.isExact)
        assertEquals(102.5, load.achievedKg, 1e-9)
    }

    @Test
    fun `incomplete plate sets are solved exactly where greedy fails`() {
        assertEquals(listOf(15.0, 15.0), PlateCalculator.load(80.0, 20.0, 2, listOf(25.0, 15.0)).perSide)
    }

    @Test
    fun `impossible weights report the difference and prefer the lighter load on a tie`() {
        val load = PlateCalculator.load(101.0, 20.0, 2, listOf(20.0, 10.0, 5.0, 2.5, 1.25))
        assertEquals(100.0, load.achievedKg, 1e-9)
        assertEquals(-1.0, load.differenceKg, 1e-9)
        assertFalse(load.isExact)
        assertEquals(30.0, PlateCalculator.load(35.0, 20.0, 1, listOf(10.0)).achievedKg, 1e-9)
    }

    @Test
    fun `single pin and targets below the empty weight`() {
        assertEquals(listOf(25.0, 5.0), PlateCalculator.load(30.0, 0.0, 1, all).perSide)
        assertTrue(PlateCalculator.load(15.0, 20.0, 2, all).perSide.isEmpty())
        assertTrue(PlateCalculator.load(60.0, 20.0, 2, emptyList()).perSide.isEmpty())
    }

    @Test
    fun `warm-up ramp rises, stays below the working weight and is loadable`() {
        val ramp = WarmupCalculator.generate(100.0, 20.0, Loading.Plates(2, all))
        assertEquals(listOf(8, 5, 3, 1), ramp.map { it.reps })
        assertEquals(listOf(45.0, 65.0, 85.0, 95.0), ramp.map { it.weightKg })
        assertTrue(ramp.all { set -> set.plates!!.perSide.all { it >= 2.5 } })
        assertTrue(ramp.zipWithNext().all { (a, b) -> a.weightKg < b.weightKg })
        assertEquals(listOf(45.0, 65.0, 85.0, 95.0), WarmupCalculator.generate(100.0, 0.0, Loading.Steps(5.0)).map { it.weightKg })
    }

    @Test
    fun `light working weights drop duplicate steps`() {
        val ramp = WarmupCalculator.generate(25.0, 20.0, Loading.Plates(2, listOf(2.5, 1.25)))
        assertEquals(ramp.map { it.weightKg }.distinct(), ramp.map { it.weightKg })
        assertTrue(ramp.all { it.weightKg < 25.0 })
        assertTrue(WarmupCalculator.generate(0.0, 20.0, Loading.Steps(5.0)).isEmpty())
    }

    @Test
    fun `strength score grows with the ratio and hits level borders`() {
        val limits = StrengthStandards.thresholds(MovementPattern.HORIZONTAL_PRESS, Sex.MALE)!!
        limits.forEachIndexed { index, limit ->
            val score = StrengthStandards.score(limit, MovementPattern.HORIZONTAL_PRESS, Sex.MALE)!!
            assertEquals((index + 1) * 20.0, score, 1e-6)
            assertEquals(StrengthLevel.entries[index + 1], StrengthLevel.fromScore(score + 1e-6))
        }
        assertEquals(100.0, StrengthStandards.score(9.0, MovementPattern.HORIZONTAL_PRESS, Sex.MALE)!!, 0.0)
        assertNull(StrengthStandards.score(1.0, MovementPattern.ISOLATION, Sex.MALE))
    }

    @Test
    fun `pull-ups include the bodyweight of that day`() {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val pullUp = ExerciseCatalog.entries.first { it.seedKey == "std_pull_up" }.copy(id = 7)
        val time = today.minusDays(3).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val set = LoggedSet(1, 1, "A", time, 7, SetType.WORKING, 10.0, 0.0, 6, 0)
        val weights = BodyweightHistory(
            listOf(BodyweightEntity(today.minusDays(10).toEpochDay(), 80.0), BodyweightEntity(today.toEpochDay(), 90.0)),
        )
        val result = StrengthCalculator.exerciseStrengths(listOf(set), mapOf(7L to pullUp), weights, Sex.MALE, today).single()
        assertEquals(90.0 * 1.2, result.e1rmKg, 1e-9)
        assertEquals(1.2, result.ratio!!, 1e-9)
        val unknown = StrengthCalculator.exerciseStrengths(listOf(set), mapOf(7L to pullUp), BodyweightHistory(emptyList()), Sex.MALE, today)
        assertTrue(unknown.isEmpty())
    }

    @Test
    fun `numbers are formatted and parsed the German way`() {
        assertEquals("102,5", Format.kg(102.5))
        assertEquals("1,65×", Format.ratio(1.65))
        assertEquals("12.350", Format.volume(12350.0))
        assertEquals(102.5, Format.parse("102,5")!!, 0.0)
        assertEquals(102.5, Format.parse("102.5")!!, 0.0)
        assertNull(Format.parse(""))
        assertEquals("2:30", Format.clock(150))
    }

    @Test
    fun `weeks run from Monday to Sunday`() {
        val week = Week.relative(0, LocalDate.of(2026, 12, 27))
        assertEquals(LocalDate.of(2026, 12, 21), week.monday)
        assertEquals(LocalDate.of(2026, 12, 14), Week.relative(-1, LocalDate.of(2026, 12, 21)).monday)
    }
}
