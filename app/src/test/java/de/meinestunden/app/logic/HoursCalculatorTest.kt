package de.meinestunden.app.logic

import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.WageEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HoursCalculatorTest {

    private fun day(
        date: LocalDate, s: Int?, e: Int?, brk: Int = 0, type: String = "WORK",
        credited: Int? = null, planned: Boolean = false, confirmed: Boolean = true
    ) = DayEntryEntity(
        jobId = 1, date = date.toEpochDay(), startMinute = s, endMinute = e,
        breakMinutes = brk, dayType = type, creditedMinutes = credited,
        planned = planned, confirmed = confirmed
    )

    @Test fun simpleShift() = assertEquals(240, HoursCalculator.workedMinutes(360, 600, 0))
    @Test fun shiftWithBreak() = assertEquals(450, HoursCalculator.workedMinutes(540, 1050, 60))
    @Test fun overnightShift() = assertEquals(450, HoursCalculator.workedMinutes(1320, 360, 30))
    @Test fun breakLargerThanShift() = assertEquals(0, HoursCalculator.workedMinutes(360, 400, 120))

    @Test fun weekStartIsMonday() {
        val monday = LocalDate.of(2026, 6, 29).toEpochDay()
        assertEquals(monday, HoursCalculator.weekStart(LocalDate.of(2026, 7, 1).toEpochDay()))
        assertEquals(monday, HoursCalculator.weekStart(LocalDate.of(2026, 7, 5).toEpochDay()))
        assertEquals(monday, HoursCalculator.weekStart(monday))
        val next = LocalDate.of(2026, 7, 6).toEpochDay()
        assertEquals(next, HoursCalculator.weekStart(next))
    }

    @Test fun weeklyTotals() {
        val entries = listOf(
            day(LocalDate.of(2026, 7, 1), 360, 600),
            day(LocalDate.of(2026, 7, 2), 360, 600),
            day(LocalDate.of(2026, 7, 3), 360, 660),
            day(LocalDate.of(2026, 7, 6), 360, 660)
        )
        val weeks = HoursCalculator.weeklyMinutes(entries)
        assertEquals(780, weeks[LocalDate.of(2026, 6, 29).toEpochDay()])
        assertEquals(300, weeks[LocalDate.of(2026, 7, 6).toEpochDay()])
        assertEquals(1080, HoursCalculator.totalMinutes(entries))
    }

    @Test fun unconfirmedPlannedShiftIsIgnored() {
        val d = LocalDate.of(2027, 1, 5)
        assertEquals(0, HoursCalculator.entryMinutes(day(d, 360, 600, planned = true, confirmed = false)))
        assertEquals(240, HoursCalculator.entryMinutes(day(d, 360, 600, planned = true, confirmed = true)))
    }

    @Test fun sickAndVacationUseCreditedMinutes() {
        val d = LocalDate.of(2026, 7, 17)
        assertEquals(480, HoursCalculator.entryMinutes(day(d, null, null, type = "SICK", credited = 480)))
        assertEquals(0, HoursCalculator.entryMinutes(day(d, null, null, type = "SICK", credited = null)))
    }

    @Test fun carryOverChainUnderpaidAndOverpaid() {
        val r = HoursCalculator.carryChain(0, listOf(
            MonthInput(9600, 9000),
            MonthInput(9000, 9900),
            MonthInput(9000)
        ))
        assertEquals(600, r[0].unpaidMinutes) // carry out +600
        assertEquals(9600, r[1].totalMinutes)
        assertEquals(9900, r[1].paidMinutes)
        assertEquals(-300, r[1].unpaidMinutes) // carry out -300
        assertEquals(8700, r[2].totalMinutes)
        assertEquals(0, r[2].paidMinutes)
    }

    @Test fun monthWithoutPaidHoursPassesThrough() {
        val r = HoursCalculator.carryChain(0, listOf(
            MonthInput(9600, 9000),
            MonthInput(9000, null),
            MonthInput(9000)
        ))
        assertEquals(600, r[0].unpaidMinutes)
        assertEquals(600, r[1].carriedInMinutes)
        assertEquals(0, r[1].unpaidMinutes)
        assertEquals(9600, r[2].totalMinutes)
    }

    @Test fun wageChangeInJanuary() {
        val wages = listOf(
            WageEntity(jobId = 1, validFrom = LocalDate.of(2026, 1, 1).toEpochDay(), hourlyWageCents = 1390),
            WageEntity(jobId = 1, validFrom = LocalDate.of(2027, 1, 1).toEpochDay(), hourlyWageCents = 1460)
        )
        assertEquals(1390, HoursCalculator.wageForDate(wages, LocalDate.of(2026, 12, 31).toEpochDay()))
        assertEquals(1460, HoursCalculator.wageForDate(wages, LocalDate.of(2027, 1, 1).toEpochDay()))
        assertEquals(null, HoursCalculator.wageForDate(wages, LocalDate.of(2025, 12, 31).toEpochDay()))
    }

    @Test fun formatting() {
        assertEquals("5:45", HoursCalculator.formatHm(345))
        assertEquals("-5:45", HoursCalculator.formatHm(-345))
        assertEquals("16,75", HoursCalculator.formatDecimal(1005))
        assertEquals("-16,75", HoursCalculator.formatDecimal(-1005))
    }
}
