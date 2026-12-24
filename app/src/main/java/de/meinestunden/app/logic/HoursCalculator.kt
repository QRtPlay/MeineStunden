package de.meinestunden.app.logic

import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.WageEntity
import java.util.Locale

data class MonthInput(val monthMinutes: Int, val paidOverrideMinutes: Int? = null)

data class MonthSummary(
    val monthMinutes: Int,
    val carriedInMinutes: Int,
    val totalMinutes: Int,
    val paidMinutes: Int,
    val unpaidMinutes: Int
)

object HoursCalculator {

    /** Worked minutes between start and end (minutes since midnight). End before start = overnight. */
    fun workedMinutes(startMinute: Int, endMinute: Int, breakMinutes: Int): Int {
        if (endMinute == startMinute) return 0
        val duration = if (endMinute > startMinute) endMinute - startMinute
        else endMinute + 1440 - startMinute
        return (duration - breakMinutes).coerceAtLeast(0)
    }

    /** Planned shifts that are not confirmed yet never count. */
    fun countsAsWorked(e: DayEntryEntity): Boolean = !(e.planned && !e.confirmed)

    fun entryMinutes(e: DayEntryEntity): Int {
        if (!countsAsWorked(e)) return 0
        if (e.dayType == "WORK") {
            val s = e.startMinute
            val en = e.endMinute
            return if (s == null || en == null) 0 else workedMinutes(s, en, e.breakMinutes)
        }
        return e.creditedMinutes ?: 0
    }

    fun rawEntryMinutes(e: DayEntryEntity): Int {
        if (e.dayType == "WORK") {
            val s = e.startMinute
            val en = e.endMinute
            return if (s == null || en == null) 0 else workedMinutes(s, en, e.breakMinutes)
        }
        return e.creditedMinutes ?: 0
    }

    fun totalMinutes(entries: List<DayEntryEntity>): Int = entries.sumOf { entryMinutes(it) }

    /** Epoch day of the Monday of the week that contains this day. 1970-01-01 was a Thursday. */
    fun weekStart(epochDay: Long): Long = epochDay - Math.floorMod(epochDay + 3, 7L)

    /** Minutes per week, key = epoch day of that week's Monday. */
    fun weeklyMinutes(entries: List<DayEntryEntity>): Map<Long, Int> =
        entries.groupBy { weekStart(it.date) }
            .mapValues { totalMinutes(it.value) }
            .toSortedMap()

    /**
     * Month after month:
     * If paid hours ARE entered: carry-out = total - paid (positive = underpaid, negative = overpaid).
     * If paid hours are NOT entered: carry-out = carry-in (earlier balance passes through unchanged, own hours not carried forward).
     */
    fun carryChain(openingBalanceMinutes: Int, months: List<MonthInput>): List<MonthSummary> {
        var carry = openingBalanceMinutes
        return months.map { m ->
            val total = m.monthMinutes + carry
            val hasPaid = m.paidOverrideMinutes != null
            val paid = m.paidOverrideMinutes ?: 0
            val unpaid = if (hasPaid) total - paid else 0
            val carryOut = if (hasPaid) unpaid else carry
            val summary = MonthSummary(m.monthMinutes, carry, total, paid, unpaid)
            carry = carryOut
            summary
        }
    }

    /** Mini job default: paid minutes = min(total, monthly limit / wage), rounded down to 15 minutes. */
    fun miniJobDefaultPaid(totalMinutes: Int, monthlyLimitCents: Int, hourlyWageCents: Int): Int {
        if (hourlyWageCents <= 0) return totalMinutes
        val cap = (monthlyLimitCents.toLong() * 60L / hourlyWageCents.toLong()).toInt()
        val capRounded = (cap / 15) * 15
        return minOf(totalMinutes, capRounded)
    }

    /** Wage valid on a date: the newest entry whose valid_from is on or before that date. */
    fun wageForDate(wages: List<WageEntity>, epochDay: Long): Int? =
        wages.filter { it.validFrom <= epochDay }
            .maxByOrNull { it.validFrom }
            ?.hourlyWageCents

    /** 345 -> "5:45", -345 -> "-5:45" */
    fun formatHm(minutes: Int): String {
        val sign = if (minutes < 0) "-" else ""
        val absM = kotlin.math.abs(minutes)
        return String.format(Locale.GERMANY, "%s%d:%02d", sign, absM / 60, absM % 60)
    }

    /** 1005 -> "16,75", -1005 -> "-16,75" */
    fun formatDecimal(minutes: Int): String {
        val sign = if (minutes < 0) "-" else ""
        val absM = kotlin.math.abs(minutes)
        return String.format(Locale.GERMANY, "%s%.2f", sign, absM / 60.0)
    }

    fun formatSignedHm(minutes: Int): String {
        return if (minutes > 0) {
            String.format(Locale.GERMANY, "+%d:%02d", minutes / 60, kotlin.math.abs(minutes) % 60)
        } else if (minutes < 0) {
            val absM = kotlin.math.abs(minutes)
            String.format(Locale.GERMANY, "-%d:%02d", absM / 60, absM % 60)
        } else {
            "0:00"
        }
    }

    fun formatSignedDecimal(minutes: Int): String {
        return if (minutes > 0) {
            String.format(Locale.GERMANY, "+%.2f", minutes / 60.0)
        } else if (minutes < 0) {
            val absM = kotlin.math.abs(minutes)
            String.format(Locale.GERMANY, "-%.2f", absM / 60.0)
        } else {
            "0,00"
        }
    }
}
