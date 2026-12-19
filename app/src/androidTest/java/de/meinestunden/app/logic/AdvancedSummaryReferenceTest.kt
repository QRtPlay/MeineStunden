package de.meinestunden.app.logic

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.WageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class AdvancedSummaryReferenceTest {

    @Test
    fun testAdvancedSummaryReferenceEnglish() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val job = JobEntity(id = 1, name = "Acme Corp", type = "PART_TIME", federalState = "NW", isMainJob = true)
        val ym = YearMonth.of(2026, 12)
        val entries = listOf(
            DayEntryEntity(jobId = 1, date = ym.atDay(1).toEpochDay(), startMinute = 540, endMinute = 1020, breakMinutes = 30)
        )
        val wages = listOf(WageEntity(jobId = 1, validFrom = LocalDate.of(2026, 1, 1).toEpochDay(), hourlyWageCents = 1450))
        val figures = MonthFigures(
            hoursMinutes = 450,
            carriedInMinutes = 0,
            totalMinutes = 450,
            paidMinutes = 450,
            unpaidMinutes = 0,
            grossCents = 108750,
            deductionsCents = 25000,
            netCents = 83750,
            fromPayslip = false,
            estimate = PayEstimate(108750, 10000, 0, 0, 10000, 5000, 0, 0, 0, 83750, false, false)
        )

        val file = PdfExporter.generateExtensivePdf(context, job, ym, entries, wages, figures, "John Doe", 4)
        assertNotNull(file)
        assertEquals(true, file.exists())
        assertTrue(file.length() > 0)
    }

    private fun assertTrue(b: Boolean) {
        org.junit.Assert.assertTrue(b)
    }
}
