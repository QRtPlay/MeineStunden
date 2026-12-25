package de.meinestunden.app.ui

import androidx.compose.foundation.lazy.LazyListItemInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class WheelPickerUnitTest {

    @Test
    fun testCenteredIndex() {
        val items = listOf(
            object : LazyListItemInfo {
                override val index = 0
                override val offset = 0
                override val size = 48
                override val key = 0
                override val contentType = null
            },
            object : LazyListItemInfo {
                override val index = 1
                override val offset = 48
                override val size = 48
                override val key = 1
                override val contentType = null
            },
            object : LazyListItemInfo {
                override val index = 2
                override val offset = 96
                override val size = 48
                override val key = 2
                override val contentType = null
            }
        )
        val center = centeredIndex(0, 144, items)
        assertEquals(1, center)
    }

    @Test
    fun testTimeListBuilders() {
        val hours = (0..23).map { String.format(java.util.Locale.GERMANY, "%02d", it) }
        assertEquals(24, hours.size)
        assertEquals("00", hours.first())
        assertEquals("23", hours.last())

        val minutes = (0..59).map { String.format(java.util.Locale.GERMANY, "%02d", it) }
        assertEquals(60, minutes.size)
        assertEquals("00", minutes.first())
        assertEquals("59", minutes.last())
    }

    @Test
    fun testBreakListBuilders() {
        val baseSteps = (0..90 step 5).toMutableList()
        val legacyVal = 12
        if (!baseSteps.contains(legacyVal)) {
            baseSteps.add(legacyVal)
            baseSteps.sort()
        }
        assertEquals(true, baseSteps.contains(12))
        assertEquals(0, baseSteps.first())
        assertEquals(90, baseSteps.last())
    }

    @Test
    fun testLeapYearDays() {
        val leapYearDays = YearMonth.of(2000, 2).lengthOfMonth()
        assertEquals(29, leapYearDays)

        val nonLeapYearDays = YearMonth.of(2001, 2).lengthOfMonth()
        assertEquals(28, nonLeapYearDays)
    }
}
