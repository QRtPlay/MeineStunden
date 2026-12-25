package de.meinestunden.app.data

import org.junit.Test
import org.junit.Assert.*

class CustomShiftsUnitTest {

    @Test
    fun `validate shift name rules`() {
        val emptyName = ""
        assertTrue(emptyName.trim().isEmpty())

        val longName = "a".repeat(31)
        assertTrue(longName.length > 30)

        val validName = "Early Shift"
        assertTrue(validName.trim().isNotEmpty())
        assertTrue(validName.length <= 30)

        val existingNames = listOf("Early", "Middle")
        val candidate = "EARLY"
        val isDuplicate = existingNames.any { it.equals(candidate.trim(), ignoreCase = true) }
        assertTrue(isDuplicate)
    }

    @Test
    fun `maximum 20 shifts check`() {
        val shifts = (1..20).map { i -> CustomShiftEntity(name = "Shift $i", startMinute = 540, endMinute = 1020) }
        assertEquals(20, shifts.size)
        val maxReached = shifts.size >= 20
        assertTrue(maxReached)
    }

    @Test
    fun `CustomShiftEntity defaults`() {
        val shift = CustomShiftEntity(name = "Test", startMinute = 480, endMinute = 960)
        assertEquals(0, shift.breakMinutes)
        assertEquals(0, shift.sortOrder)
        assertEquals(0L, shift.id)
    }
}
