package de.meinestunden.app.logic

import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.UserSettings
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

data class PayEstimate(
    val grossCents: Int,
    val wageTaxCents: Int,
    val soliCents: Int,
    val churchTaxCents: Int,
    val healthCents: Int,
    val careCents: Int,
    val pensionCents: Int,
    val unemploymentCents: Int,
    val privateInsuranceCents: Int,
    val netCents: Int,
    val isMiniJob: Boolean,
    val isWorkingStudent: Boolean,
    val warning: String? = null
)

object PayCalculator {

    val provisionalNotes = listOf(
        "Minijob-Zentrale / DRV: 18,6 % total, employer 15 %, employee 3,6 %",
        "2027 Health ceiling (6.375 € vs 6.075 € current law) [provisional]",
        "2027 Care ceiling (6.375 € vs 6.075 € current law) [provisional]",
        "2027 Care childless surcharge (0.6 points, 0.9 planned) [provisional]",
        "2027 Midijob factor F (0,6619) [provisional]"
    )

    fun calculate(
        grossCents: Int,
        year: Int = 2026,
        userSettings: UserSettings = UserSettings(),
        job: JobEntity? = null
    ): PayEstimate {
        val jobType = job?.type ?: "FULL_TIME"
        val isMiniJob = jobType == "MINI_JOB"
        val isStudent = jobType == "STUDENT"
        val studentWithin20h = job?.studentWithin20Hours ?: true
        val miniJobOptOut = job?.miniJobPensionOptOut ?: false

        // 1. MINI_JOB rules
        if (isMiniJob) {
            val limitCents = if (year >= 2027) 63300 else 60300
            val warning = if (grossCents > limitCents) "Above the Mini job limit" else null

            val pensionCents = if (miniJobOptOut) {
                0
            } else {
                round(grossCents * 0.036).toInt()
            }

            val netCents = (grossCents - pensionCents).coerceAtLeast(0)

            return PayEstimate(
                grossCents = grossCents,
                wageTaxCents = 0,
                soliCents = 0,
                churchTaxCents = 0,
                healthCents = 0,
                careCents = 0,
                pensionCents = pensionCents,
                unemploymentCents = 0,
                privateInsuranceCents = 0,
                netCents = netCents,
                isMiniJob = true,
                isWorkingStudent = false,
                warning = warning
            )
        }

        // 2. STUDENT job rules (within 20 hours ON)
        if (isStudent && studentWithin20h) {
            val wageTaxCents = calculateWageTax(grossCents, userSettings, year)
            val pensionCents = calculateMidijobPension(grossCents, year)
            val netCents = (grossCents - pensionCents - wageTaxCents).coerceAtLeast(0)

            return PayEstimate(
                grossCents = grossCents,
                wageTaxCents = wageTaxCents,
                soliCents = 0,
                churchTaxCents = 0,
                healthCents = 0,
                careCents = 0,
                pensionCents = pensionCents,
                unemploymentCents = 0,
                privateInsuranceCents = 0,
                netCents = netCents,
                isMiniJob = false,
                isWorkingStudent = true
            )
        }

        // 3. FULL_TIME, PART_TIME, or STUDENT with toggle OFF
        return calculateFullStandard(grossCents, year, userSettings, isStudent = isStudent)
    }

    private fun calculateFullStandard(
        grossCents: Int,
        year: Int,
        userSettings: UserSettings,
        isStudent: Boolean
    ): PayEstimate {
        val (bbgHealthCare, bbgPensionUnemployment) = if (year >= 2027) {
            Pair(637500, 885000)
        } else {
            Pair(581250, 845000)
        }

        val limitCents = if (year >= 2027) 63300 else 60300
        val effectiveBase = if (grossCents in (limitCents + 1)..200000) {
            round(200000.0 / (200000.0 - limitCents) * (grossCents - limitCents)).toInt()
        } else {
            grossCents
        }

        val baseHealthCare = min(effectiveBase.toDouble(), bbgHealthCare.toDouble())
        val basePensionUnemployment = min(effectiveBase.toDouble(), bbgPensionUnemployment.toDouble())

        val pensionCents = round(basePensionUnemployment * 0.093).toInt()
        val unemploymentCents = round(basePensionUnemployment * 0.013).toInt()

        val isPrivate = userSettings.healthInsuranceType == "PRIVATE"
        val healthCents: Int
        val careCents: Int
        val privatePremiumCents: Int

        if (isPrivate) {
            healthCents = 0
            careCents = 0
            privatePremiumCents = userSettings.privateMonthlyPremiumCents
        } else {
            privatePremiumCents = 0
            val healthRate = (14.6 + userSettings.additionalHealthRate) / 200.0
            healthCents = round(baseHealthCare * healthRate).toInt()

            val baseCareEmployee = if (userSettings.federalState.uppercase() == "SAXONY" || userSettings.federalState.uppercase() == "SN") 0.023 else 0.018
            val isChildless23OrOlder = userSettings.childrenUnder25 == 0 && (year - userSettings.birthYear > 23 || (year - userSettings.birthYear == 23 && userSettings.birthMonth <= 1))
            val childlessSurcharge = if (isChildless23OrOlder) 0.006 else 0.0

            val childReduction = min(1.0, max(0.0, (userSettings.childrenUnder25 - 1) * 0.25)) / 100.0
            val careRate = (baseCareEmployee + childlessSurcharge - childReduction).coerceAtLeast(0.01)
            careCents = round(baseHealthCare * careRate).toInt()
        }

        val wageTaxCents = calculateWageTax(grossCents, userSettings, year)
        val state = userSettings.federalState.uppercase()
        val churchTaxRate = if (state in listOf("BY", "BW", "BAVARIA", "BADEN-WÜRTTEMBERG")) 0.08 else 0.09
        val churchTaxCents = if (userSettings.churchMember) round(wageTaxCents * churchTaxRate).toInt() else 0
        val soliCents = 0

        val totalDeductions = wageTaxCents + churchTaxCents + soliCents + healthCents + careCents + pensionCents + unemploymentCents + privatePremiumCents
        val netCents = (grossCents - totalDeductions).coerceAtLeast(0)

        return PayEstimate(
            grossCents = grossCents,
            wageTaxCents = wageTaxCents,
            soliCents = soliCents,
            churchTaxCents = churchTaxCents,
            healthCents = healthCents,
            careCents = careCents,
            pensionCents = pensionCents,
            unemploymentCents = unemploymentCents,
            privateInsuranceCents = privatePremiumCents,
            netCents = netCents,
            isMiniJob = false,
            isWorkingStudent = isStudent
        )
    }

    private fun calculateWageTax(grossCents: Int, userSettings: UserSettings, year: Int): Int {
        val annualGross = grossCents * 12.0
        val grundfreibetrag = 1208400.0
        val vorsorgepauschale = minOf(annualGross * 0.18, 300000.0)

        val taxableAnnual = when (userSettings.taxClass) {
            1 -> (annualGross - grundfreibetrag - vorsorgepauschale - (userSettings.taxFreeAllowanceCents * 100.0)).coerceAtLeast(0.0)
            2 -> (annualGross - grundfreibetrag - 426000.0 - vorsorgepauschale - (userSettings.taxFreeAllowanceCents * 100.0)).coerceAtLeast(0.0)
            3 -> (annualGross - (grundfreibetrag * 2) - (vorsorgepauschale * 0.7) - (userSettings.taxFreeAllowanceCents * 100.0)).coerceAtLeast(0.0)
            4 -> (annualGross - grundfreibetrag - vorsorgepauschale - (userSettings.taxFreeAllowanceCents * 100.0)).coerceAtLeast(0.0)
            5 -> (annualGross - (userSettings.taxFreeAllowanceCents * 100.0)).coerceAtLeast(0.0)
            6 -> annualGross * 0.25
            else -> (annualGross - grundfreibetrag - vorsorgepauschale).coerceAtLeast(0.0)
        }

        val annualTax = when (userSettings.taxClass) {
            1, 4 -> estimateProgressiveTax(taxableAnnual)
            2 -> estimateProgressiveTax(taxableAnnual) * 0.9
            3 -> estimateProgressiveTax(taxableAnnual) * 0.5
            5 -> taxableAnnual * 0.28
            6 -> taxableAnnual * 0.32
            else -> estimateProgressiveTax(taxableAnnual)
        }

        return (annualTax / 12.0).toInt().coerceAtLeast(0)
    }

    private fun calculateMidijobPension(grossCents: Int, year: Int): Int {
        val limitCents = if (year >= 2027) 63300 else 60300
        val effectiveBase = if (grossCents in (limitCents + 1)..200000) {
            round(200000.0 / (200000.0 - limitCents) * (grossCents - limitCents)).toInt()
        } else {
            grossCents
        }
        return round(effectiveBase * 0.093).toInt()
    }

    private fun estimateProgressiveTax(taxableCents: Double): Double {
        val zvE = taxableCents / 100.0
        val taxEuros = when {
            zvE <= 0 -> 0.0
            zvE <= (17005 - 12084) -> {
                val y = zvE / 10000.0
                (995.21 * y + 1400.0) * y
            }
            zvE <= (66760 - 12084) -> {
                val z = (zvE - (17005 - 12084)) / 10000.0
                (208.85 * z + 2397.0) * z + 1158.21
            }
            zvE <= (277825 - 12084) -> {
                val absoluteZvE = zvE + 12084.0
                0.42 * absoluteZvE - 10602.83
            }
            else -> {
                val absoluteZvE = zvE + 12084.0
                0.45 * absoluteZvE - 18933.33
            }
        }
        return (taxEuros * 100.0).coerceAtLeast(0.0)
    }

    fun formatEuro(cents: Int): String {
        val formatter = DecimalFormat("#,##0.00 €", DecimalFormatSymbols(Locale.GERMANY))
        return formatter.format(cents / 100.0)
    }
}
