package de.meinestunden.app.logic

import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.WageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthFiguresTest {

    private val sampleWages = listOf(
        WageEntity(jobId = 1L, validFrom = 0L, hourlyWageCents = 1500) // 15.00 € / hr
    )

    private val sampleEntries = listOf(
        DayEntryEntity(jobId = 1L, date = 100L, startMinute = 540, endMinute = 1020, breakMinutes = 0) // 480 mins = 8 hours
    )

    @Test
    fun testNoPayslipEstimateOnly() {
        val figures = MonthFiguresCalculator.computeMonthFigures(
            entries = sampleEntries,
            wages = sampleWages,
            payslip = null,
            carriedInMinutes = 60 // 1 hour carry in -> total 480 + 60 = 540 mins (9h)
        )

        assertFalse(figures.fromPayslip)
        assertEquals(480, figures.hoursMinutes)
        assertEquals(60, figures.carriedInMinutes)
        assertEquals(540, figures.totalMinutes)
        assertEquals(0, figures.paidMinutes) // paid = 0 when not entered (never automatic)
        assertEquals(0, figures.unpaidMinutes) // unpaid = 0 when paid not entered
        assertEquals(13500, figures.grossCents) // totalMinutes (540) / 60 * 1500 = 9 * 1500 = 13500 cents (135.00 €)
        assertTrue(figures.deductionsCents > 0)
        assertTrue(figures.netCents > 0)
    }

    @Test
    fun testOnlyPaidHoursEntered() {
        val payslip = MonthPayslipEntity(jobId = 1L, year = 2026, month = 1, paidMinutes = 400)
        val figures = MonthFiguresCalculator.computeMonthFigures(
            entries = sampleEntries,
            wages = sampleWages,
            payslip = payslip,
            carriedInMinutes = 0
        )

        assertTrue(figures.fromPayslip)
        assertEquals(480, figures.hoursMinutes)
        assertEquals(480, figures.totalMinutes)
        assertEquals(400, figures.paidMinutes)
        assertEquals(80, figures.unpaidMinutes) // total - paid = 480 - 400 = 80 when paid entered
        assertEquals(10000, figures.grossCents) // 400 mins / 60 * 1500 = 10000 cents
    }

    @Test
    fun testGrossEnteredNoDeductions() {
        val payslip = MonthPayslipEntity(jobId = 1L, year = 2026, month = 1, grossCents = 20000)
        val figures = MonthFiguresCalculator.computeMonthFigures(
            entries = sampleEntries,
            wages = sampleWages,
            payslip = payslip,
            carriedInMinutes = 0
        )

        assertTrue(figures.fromPayslip)
        assertEquals(20000, figures.grossCents)
        assertTrue(figures.deductionsCents > 0) // estimated
        assertEquals(20000 - figures.deductionsCents, figures.netCents)
    }

    @Test
    fun testEverythingEntered() {
        val payslip = MonthPayslipEntity(
            jobId = 1L,
            year = 2026,
            month = 1,
            paidMinutes = 480,
            grossCents = 25000,
            wageTaxCents = 3000,
            healthCents = 2000,
            careCents = 500,
            pensionCents = 2500,
            unemploymentCents = 300,
            netCents = 16700
        )
        val figures = MonthFiguresCalculator.computeMonthFigures(
            entries = sampleEntries,
            wages = sampleWages,
            payslip = payslip,
            carriedInMinutes = 0
        )

        assertTrue(figures.fromPayslip)
        assertEquals(480, figures.paidMinutes)
        assertEquals(25000, figures.grossCents)
        assertEquals(3000 + 0 + 0 + 2000 + 500 + 2500 + 300, figures.deductionsCents)
        assertEquals(16700, figures.netCents)
    }

    @Test
    fun testPayslipRemoved() {
        // When payslip is deleted (null), figures revert to estimate (paid = 0)
        val figures = MonthFiguresCalculator.computeMonthFigures(
            entries = sampleEntries,
            wages = sampleWages,
            payslip = null,
            carriedInMinutes = 0
        )

        assertFalse(figures.fromPayslip)
        assertEquals(480, figures.totalMinutes)
        assertEquals(0, figures.paidMinutes)
        assertEquals(12000, figures.grossCents) // 480 / 60 * 1500 = 12000 cents
    }
}
