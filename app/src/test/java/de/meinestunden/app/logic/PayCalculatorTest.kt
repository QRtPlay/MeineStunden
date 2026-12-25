package de.meinestunden.app.logic

import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PayCalculatorTest {

    @Test
    fun testDeductionDebugTestDecember2026() {
        val job = JobEntity(id = 1, name = "Max Mustermann", type = "PART_TIME", federalState = "NW", isMainJob = true)
        val userSettings = UserSettings(
            taxClass = 4,
            federalState = "NW",
            churchMember = false,
            birthYear = 1990,
            birthMonth = 5,
            childrenUnder25 = 0,
            healthInsuranceType = "STATUTORY",
            additionalHealthRate = 2.9
        )
        val grossCents = 162400 // 1.624,00 €
        val estimate = PayCalculator.calculate(grossCents, year = 2026, userSettings = userSettings, job = job)

        val totalDed = estimate.pensionCents + estimate.unemploymentCents + estimate.healthCents + estimate.careCents + estimate.wageTaxCents + estimate.churchTaxCents + estimate.soliCents
        println("Dec 2026 Total Deductions: $totalDed")

        assertTrue("Deductions $totalDed should be between 38000 and 39000", totalDed in 38000..39000)
        assertEquals(grossCents - totalDed, estimate.netCents)
    }

    @Test
    fun testDeductionDebugTestJanuary2027() {
        val job = JobEntity(id = 1, name = "Max Mustermann", type = "PART_TIME", federalState = "NW", isMainJob = true)
        val userSettings = UserSettings(
            taxClass = 4,
            federalState = "NW",
            churchMember = false,
            birthYear = 1990,
            birthMonth = 5,
            childrenUnder25 = 0,
            healthInsuranceType = "STATUTORY",
            additionalHealthRate = 2.9
        )
        val grossCents = 116000 // 1.160,00 €
        val estimate = PayCalculator.calculate(grossCents, year = 2027, userSettings = userSettings, job = job)
        val totalDed = estimate.pensionCents + estimate.unemploymentCents + estimate.healthCents + estimate.careCents + estimate.wageTaxCents + estimate.churchTaxCents + estimate.soliCents
        println("Jan 2027 Total Deductions: $totalDed")

        assertTrue("Deductions $totalDed should be between 16500 and 17000", totalDed in 16500..17000)
        assertEquals(grossCents - totalDed, estimate.netCents)
    }

    @Test
    fun testInvariantsAcrossGrossAndTaxClasses() {
        val job = JobEntity(id = 1, name = "Test", type = "FULL_TIME", federalState = "NW", isMainJob = true)
        val amounts = listOf(10000, 50000, 100000, 162400, 250000, 400000, 800000)
        for (gross in amounts) {
            for (tc in 1..6) {
                val settings = UserSettings(taxClass = tc)
                val est = PayCalculator.calculate(gross, year = 2026, userSettings = settings, job = job)
                val totalDed = est.wageTaxCents + est.soliCents + est.churchTaxCents + est.healthCents + est.careCents + est.pensionCents + est.unemploymentCents + est.privateInsuranceCents
                assertTrue("Deduction $totalDed >= 0", totalDed >= 0)
                assertTrue("Deduction $totalDed <= gross $gross", totalDed <= gross)
                assertEquals("Net = gross - deductions", gross - totalDed, est.netCents)
            }
        }
    }

    @Test
    fun testMiniJob2026Gross603() {
        val job = JobEntity(id = 1, name = "Mini", type = "MINI_JOB", federalState = "NRW", isMainJob = false, miniJobPensionOptOut = false, miniJobEmployerFlatTax = true)
        val estimate = PayCalculator.calculate(60300, year = 2026, userSettings = UserSettings(), job = job)
        assertEquals(2171, estimate.pensionCents)
        assertEquals(58129, estimate.netCents)
    }

    @Test
    fun testMiniJob2027Gross633() {
        val job = JobEntity(id = 1, name = "Mini", type = "MINI_JOB", federalState = "NRW", isMainJob = false, miniJobPensionOptOut = false, miniJobEmployerFlatTax = true)
        val estimate = PayCalculator.calculate(63300, year = 2027, userSettings = UserSettings(), job = job)
        assertEquals(2279, estimate.pensionCents)
        assertEquals(61021, estimate.netCents)
    }

    @Test
    fun testStudentJobGross1000() {
        val job = JobEntity(id = 1, name = "Student", type = "STUDENT", federalState = "NW", isMainJob = false, studentWithin20Hours = true)
        val estimate = PayCalculator.calculate(100000, year = 2026, userSettings = UserSettings(), job = job)
        assertEquals(0, estimate.healthCents)
        assertEquals(0, estimate.careCents)
        assertEquals(0, estimate.unemploymentCents)
    }

    @Test
    fun testFormatEuro() {
        assertEquals("0,00 €", PayCalculator.formatEuro(0))
        assertEquals("0,05 €", PayCalculator.formatEuro(5))
        assertEquals("999,99 €", PayCalculator.formatEuro(99999))
        assertEquals("1.120,00 €", PayCalculator.formatEuro(112000))
        assertEquals("12.345,67 €", PayCalculator.formatEuro(1234567))
        assertEquals("-170,14 €", PayCalculator.formatEuro(-17014))
    }
}
