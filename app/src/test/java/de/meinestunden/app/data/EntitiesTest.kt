package de.meinestunden.app.data

import org.junit.Test
import org.junit.Assert.*

class EntitiesTest {

    @Test
    fun `JobEntity defaults`() {
        val job = JobEntity(
            name = "TestJob",
            type = "Full-time",
            federalState = "BE",
            isMainJob = true
        )
        assertEquals(5, job.workingDaysPerWeek)
        assertFalse(job.archived)
    }

    @Test
    fun `DayEntryEntity defaults`() {
        val dayEntry = DayEntryEntity(
            jobId = 1L,
            date = System.currentTimeMillis()
        )
        assertEquals(0, dayEntry.breakMinutes)
        assertEquals("WORK", dayEntry.dayType)
        assertFalse(dayEntry.planned)
    }
}
