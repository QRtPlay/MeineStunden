package de.meinestunden.app.data

import android.content.Context
import de.meinestunden.app.logic.HoursCalculator
import de.meinestunden.app.logic.MonthFigures
import de.meinestunden.app.logic.MonthFiguresCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth

object MonthFiguresRepository {
    fun observe(context: Context, jobId: Long, year: Int, month: Int): Flow<MonthFigures?> {
        val db = AppDatabase.getInstance(context)
        val targetYm = YearMonth.of(year, month)

        return combine(
            db.jobDao().getByIdFlow(jobId),
            db.dayEntryDao().getForJobAndRange(jobId, 0L, Long.MAX_VALUE),
            db.wageDao().getForJobFlow(jobId),
            db.monthPayslipDao().getAllForJobFlow(jobId),
            db.userProfileDao().getFlow()
        ) { job, allEnts, wages, allSlips, profile ->
            if (job == null) return@combine null

            val minEpochDay = allEnts.minOfOrNull { it.date } ?: targetYm.atDay(1).toEpochDay()
            val minDate = LocalDate.ofEpochDay(minEpochDay)
            var currentYm = YearMonth.of(minDate.year, minDate.month)
            if (currentYm.isAfter(targetYm)) currentYm = targetYm

            val monthsList = mutableListOf<YearMonth>()
            var tempYm = currentYm
            while (!tempYm.isAfter(targetYm)) {
                monthsList.add(tempYm)
                tempYm = tempYm.plusMonths(1)
            }

            val entriesByYm = allEnts.groupBy { e ->
                val d = LocalDate.ofEpochDay(e.date)
                YearMonth.of(d.year, d.month)
            }

            val slipsMap = allSlips.associateBy { Pair(it.year, it.month) }

            var carry = job.openingBalanceMinutes
            var currentCarryIn = 0
            for (m in monthsList) {
                val monthEnts = entriesByYm[m] ?: emptyList()
                val mMinutes = HoursCalculator.totalMinutes(monthEnts)
                val total = mMinutes + carry
                if (m == targetYm) {
                    currentCarryIn = carry
                }
                val slipRow = slipsMap[Pair(m.year, m.monthValue)]
                val paid = slipRow?.paidMinutes ?: total
                val unpaid = if (slipRow?.paidMinutes != null) total - paid else 0
                carry = unpaid
            }

            val userSettings = if (profile != null) {
                UserSettings(
                    taxClass = profile.taxClass,
                    federalState = job.federalState,
                    profileCompleted = true
                )
            } else {
                UserSettings(federalState = job.federalState)
            }

            val monthEntsTarget = entriesByYm[targetYm] ?: emptyList()
            val slipTarget = slipsMap[Pair(targetYm.year, targetYm.monthValue)]

            MonthFiguresCalculator.computeMonthFigures(
                entries = monthEntsTarget,
                wages = wages,
                payslip = slipTarget,
                carriedInMinutes = currentCarryIn,
                year = targetYm.year,
                userSettings = userSettings,
                job = job
            )
        }
    }
}
