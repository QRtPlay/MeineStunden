package de.meinestunden.app.logic

import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.UserSettings
import de.meinestunden.app.data.WageEntity

data class MonthFigures(
    val hoursMinutes: Int,
    val carriedInMinutes: Int,
    val totalMinutes: Int,
    val paidMinutes: Int,
    val unpaidMinutes: Int,
    val grossCents: Int,
    val deductionsCents: Int,
    val netCents: Int,
    val fromPayslip: Boolean,
    val estimate: PayEstimate
)

object MonthFiguresCalculator {
    fun computeMonthFigures(
        entries: List<DayEntryEntity>,
        wages: List<WageEntity>,
        payslip: MonthPayslipEntity?,
        carriedInMinutes: Int = 0,
        year: Int = 2026,
        userSettings: UserSettings = UserSettings(),
        job: JobEntity? = null
    ): MonthFigures {
        val hoursMinutes = HoursCalculator.totalMinutes(entries)
        val totalMinutes = hoursMinutes + carriedInMinutes

        val hasUserPaid = payslip?.paidMinutes != null
        val paidMinutes = payslip?.paidMinutes ?: 0

        val unpaidMinutes = if (hasUserPaid) totalMinutes - paidMinutes else 0

        val sampleEpoch = entries.firstOrNull()?.date ?: 0L
        val wageCents = HoursCalculator.wageForDate(wages, sampleEpoch) ?: 0

        val baseMinutesForGross = if (hasUserPaid) paidMinutes else totalMinutes
        val defaultGross = (baseMinutesForGross.toLong() * wageCents / 60L).toInt()

        val fromPayslip = payslip != null && (
            payslip.paidMinutes != null ||
            payslip.grossCents != null ||
            payslip.wageTaxCents != null ||
            payslip.soliCents != null ||
            payslip.churchTaxCents != null ||
            payslip.healthCents != null ||
            payslip.careCents != null ||
            payslip.pensionCents != null ||
            payslip.unemploymentCents != null
        )

        val grossCents = if (fromPayslip) {
            payslip?.grossCents ?: defaultGross
        } else {
            defaultGross
        }

        val estimate = PayCalculator.calculate(grossCents, year = year, userSettings = userSettings, job = job)

        val deductionsCents = if (fromPayslip) {
            val tax = payslip?.wageTaxCents ?: 0
            val soli = payslip?.soliCents ?: 0
            val church = payslip?.churchTaxCents ?: 0
            val health = payslip?.healthCents ?: 0
            val care = payslip?.careCents ?: 0
            val pension = payslip?.pensionCents ?: 0
            val unemployment = payslip?.unemploymentCents ?: 0
            tax + soli + church + health + care + pension + unemployment
        } else {
            estimate.wageTaxCents + estimate.soliCents + estimate.churchTaxCents + estimate.healthCents + estimate.careCents + estimate.pensionCents + estimate.unemploymentCents
        }

        val netCents = (grossCents - deductionsCents).coerceAtLeast(0)

        return MonthFigures(
            hoursMinutes = hoursMinutes,
            carriedInMinutes = carriedInMinutes,
            totalMinutes = totalMinutes,
            paidMinutes = paidMinutes,
            unpaidMinutes = unpaidMinutes,
            grossCents = grossCents,
            deductionsCents = deductionsCents,
            netCents = netCents,
            fromPayslip = fromPayslip,
            estimate = estimate
        )
    }
}
