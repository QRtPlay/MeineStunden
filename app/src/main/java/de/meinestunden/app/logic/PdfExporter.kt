package de.meinestunden.app.logic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.appcompat.app.AppCompatDelegate
import de.meinestunden.app.R
import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.WageEntity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object PdfExporter {

    private fun getLocalizedContext(context: Context): Context {
        val locales = AppCompatDelegate.getApplicationLocales()
        val locale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
        val config = android.content.res.Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    private fun romanTaxClass(tc: Int): String {
        return when (tc) {
            1 -> "I"
            2 -> "II"
            3 -> "III"
            4 -> "IV"
            5 -> "V"
            6 -> "VI"
            else -> tc.toString()
        }
    }

    private fun jobTypeLocalized(type: String, locContext: Context): String {
        return when (type) {
            "FULL_TIME" -> locContext.getString(R.string.full_time)
            "PART_TIME" -> locContext.getString(R.string.part_time)
            "MINI_JOB" -> locContext.getString(R.string.mini_job)
            "STUDENT" -> locContext.getString(R.string.student_job)
            else -> type
        }
    }

    fun generateShortPdf(
        context: Context,
        job: JobEntity,
        yearMonth: YearMonth,
        entries: List<DayEntryEntity>,
        wages: List<WageEntity>,
        figures: MonthFigures,
        payslip: MonthPayslipEntity? = null,
        userName: String? = null,
        taxClass: Int = 1,
        dateOfBirth: String? = null,
        churchMember: Boolean = false,
        childrenUnder25: Int = 0,
        healthInsuranceType: String = "STATUTORY"
    ): File {
        val locContext = getLocalizedContext(context)
        val locale = locContext.resources.configuration.locales.get(0) ?: Locale.getDefault()
        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, locale)
        val isPrivate = healthInsuranceType == "PRIVATE"

        val pdfDocument = PdfDocument()
        val rowsPerPage = 10
        val validEntries = entries.filter { HoursCalculator.countsAsWorked(it) && !it.planned }
        val totalPages = if (validEntries.isEmpty()) 1 else (validEntries.size + rowsPerPage - 1) / rowsPerPage
        val actualTotalPages = maxOf(1, totalPages)

        var entryIndex = 0
        for (pageIndex in 1..actualTotalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIndex).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            val paint = Paint().apply {
                textSize = 11f
                color = Color.BLACK
            }
            val titlePaint = Paint().apply {
                textSize = 16f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val boldPaint = Paint().apply {
                textSize = 12f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val netPaint = Paint().apply {
                textSize = 14f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val rightPaint = Paint(paint).apply { textAlign = Paint.Align.RIGHT }
            val boldRightPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
            val netRightPaint = Paint(netPaint).apply { textAlign = Paint.Align.RIGHT }
            val borderPaint = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = Color.BLACK
            }

            var y = 35f
            val titleText = if (figures.fromPayslip) locContext.getString(R.string.payslip_title) else locContext.getString(R.string.estimated_payslip_title)
            canvas.drawText("$titleText - $monthName ${yearMonth.year}", 40f, y, titlePaint)
            y += 18f
            if (figures.fromPayslip) {
                canvas.drawText(locContext.getString(R.string.based_on_entered_payslip), 40f, y, Paint(paint).apply { textSize = 10f; color = Color.DKGRAY })
                y += 16f
            }

            if (!userName.isNullOrBlank()) {
                canvas.drawText(locContext.getString(R.string.employee_label, userName), 40f, y, paint)
                y += 16f
            }
            if (!dateOfBirth.isNullOrBlank()) {
                val formattedDob = try {
                    LocalDate.parse(dateOfBirth).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                } catch (e: Exception) {
                    dateOfBirth
                }
                canvas.drawText(locContext.getString(R.string.dob_header_label, formattedDob), 40f, y, paint)
                y += 16f
            }
            canvas.drawText(locContext.getString(R.string.employer_label, job.name), 40f, y, paint)
            y += 16f
            canvas.drawText(locContext.getString(R.string.job_type_label, jobTypeLocalized(job.type, locContext)), 40f, y, paint)
            y += 16f
            canvas.drawText(locContext.getString(R.string.tax_class_header_label, romanTaxClass(taxClass)), 40f, y, paint)
            y += 16f
            val churchStr = if (churchMember) locContext.getString(R.string.church_tax_yes) else locContext.getString(R.string.church_tax_no)
            canvas.drawText(churchStr, 40f, y, paint)
            if (childrenUnder25 > 0) {
                y += 16f
                canvas.drawText(locContext.getString(R.string.children_count, childrenUnder25), 40f, y, paint)
            }
            y += 20f

            if (pageIndex == 1) {
                val prevMonthName = if (yearMonth.monthValue == 1) "December" else yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) locContext.getString(R.string.opening_balance) else locContext.getString(R.string.carry_in_from, prevMonthName)
                val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                val carryOutLabel = locContext.getString(R.string.carry_out_to, nextMonthName)

                canvas.drawText("${locContext.getString(R.string.hours_this_month)}: ${HoursCalculator.formatHm(figures.hoursMinutes)} h", 40f, y, paint)
                y += 15f
                val carryInColor = when {
                    figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 40f, y, Paint(paint).apply { color = carryInColor })
                y += 15f
                canvas.drawText(locContext.getString(R.string.total_incl_carry_in, HoursCalculator.formatHm(figures.totalMinutes)), 40f, y, paint)
                y += 15f
                val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else locContext.getString(R.string.not_entered_zero)
                canvas.drawText(locContext.getString(R.string.paid_hours_label, paidStr), 40f, y, paint)
                y += 15f
                val carryOutColor = when {
                    figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 40f, y, Paint(paint).apply { color = carryOutColor })
                y += 20f

                // Earnings block (Bezüge)
                canvas.drawText(locContext.getString(R.string.earnings_header), 40f, y, boldPaint)
                y += 16f
                val hoursForGross = if (figures.paidMinutes > 0) figures.paidMinutes else figures.totalMinutes
                val wageCents = HoursCalculator.wageForDate(wages, yearMonth.atDay(1).toEpochDay()) ?: 1390
                val hoursStr = HoursCalculator.formatHm(hoursForGross)
                val wageEuro = PayCalculator.formatEuro(wageCents)
                canvas.drawText("$hoursStr h x $wageEuro/h", 50f, y, paint)
                canvas.drawText(PayCalculator.formatEuro(figures.grossCents), 450f, y, rightPaint)
                y += 18f
                canvas.drawText(locContext.getString(R.string.gross), 40f, y, boldPaint)
                canvas.drawText(PayCalculator.formatEuro(figures.grossCents), 450f, y, boldRightPaint)
                y += 20f

                // Deductions block (Abzüge)
                canvas.drawText(locContext.getString(R.string.deductions_header), 40f, y, boldPaint)
                y += 16f

                val jobType = job.type
                val isMiniJob = jobType == "MINI_JOB"
                val isStudent = jobType == "STUDENT"
                val flatTax = job.miniJobEmployerFlatTax

                val hasAnyTypedDeduction = payslip != null && (
                    payslip.wageTaxCents != null ||
                    payslip.soliCents != null ||
                    payslip.churchTaxCents != null ||
                    payslip.healthCents != null ||
                    payslip.careCents != null ||
                    payslip.pensionCents != null ||
                    payslip.unemploymentCents != null
                )

                fun drawTypedLine(label: String, amountCents: Int) {
                    canvas.drawText(label, 50f, y, paint)
                    canvas.drawText(PayCalculator.formatEuro(amountCents), 450f, y, rightPaint)
                    y += 16f
                }

                if (figures.fromPayslip && !hasAnyTypedDeduction) {
                    canvas.drawText(locContext.getString(R.string.no_deductions_entered), 50f, y, paint)
                    y += 16f
                } else if (!figures.fromPayslip) {
                    val estTax = figures.estimate.wageTaxCents
                    val estSoli = figures.estimate.soliCents
                    val estChurch = figures.estimate.churchTaxCents
                    val estHealth = figures.estimate.healthCents
                    val estCare = figures.estimate.careCents
                    val estPension = figures.estimate.pensionCents
                    val estUnemp = figures.estimate.unemploymentCents

                    if (!isMiniJob) {
                        if (estTax > 0) drawTypedLine(locContext.getString(R.string.wage_tax), estTax)
                        if (estSoli > 0) drawTypedLine(locContext.getString(R.string.soli_surcharge), estSoli)
                        if (estChurch > 0) drawTypedLine(locContext.getString(R.string.church_tax), estChurch)
                        if (isPrivate) {
                            drawTypedLine(locContext.getString(R.string.private_insurance_entered), figures.estimate.privateInsuranceCents)
                        } else {
                            if (estHealth > 0) drawTypedLine(locContext.getString(R.string.health_insurance), estHealth)
                            if (estCare > 0) drawTypedLine(locContext.getString(R.string.care_insurance), estCare)
                        }
                        if (estPension > 0) drawTypedLine(locContext.getString(R.string.pension_insurance), estPension)
                        if (!isStudent && estUnemp > 0) drawTypedLine(locContext.getString(R.string.unemployment_insurance), estUnemp)
                    } else {
                        if (!flatTax && estTax > 0) drawTypedLine(locContext.getString(R.string.wage_tax), estTax)
                        if (!job.miniJobPensionOptOut && estPension > 0) drawTypedLine(locContext.getString(R.string.pension_insurance), estPension)
                    }
                } else {
                    payslip?.wageTaxCents?.let { drawTypedLine(locContext.getString(R.string.wage_tax), it) }
                    payslip?.soliCents?.let { drawTypedLine(locContext.getString(R.string.soli_surcharge), it) }
                    payslip?.churchTaxCents?.let { drawTypedLine(locContext.getString(R.string.church_tax), it) }
                    if (isPrivate) {
                        payslip?.healthCents?.let { drawTypedLine(locContext.getString(R.string.private_insurance_entered), it) }
                    } else {
                        payslip?.healthCents?.let { drawTypedLine(locContext.getString(R.string.health_insurance), it) }
                        payslip?.careCents?.let { drawTypedLine(locContext.getString(R.string.care_insurance), it) }
                    }
                    payslip?.pensionCents?.let { drawTypedLine(locContext.getString(R.string.pension_insurance), it) }
                    payslip?.unemploymentCents?.let { drawTypedLine(locContext.getString(R.string.unemployment_insurance), it) }
                }

                canvas.drawText(locContext.getString(R.string.total_deductions), 40f, y, boldPaint)
                canvas.drawText(PayCalculator.formatEuro(figures.deductionsCents), 450f, y, boldRightPaint)
                y += 24f

                // Result block (Net pay framed with at least 16 pt space below)
                val netBoxRect = RectF(40f, y, 460f, y + 36f)
                canvas.drawRect(netBoxRect, borderPaint)
                canvas.drawText(locContext.getString(R.string.net_pay), 50f, y + 23f, netPaint)
                canvas.drawText(PayCalculator.formatEuro(figures.netCents), 445f, y + 23f, netRightPaint)
                y += 36f + 20f // at least 16 pt space below net box
            }

            // Table of entries below
            canvas.drawText(locContext.getString(R.string.date_col), 40f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.day_col), 140f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.hours_col), 240f, y, boldPaint)
            y += 12f
            canvas.drawLine(40f, y, 460f, y, paint)
            y += 18f

            val pageEntries = validEntries.drop(entryIndex).take(rowsPerPage)
            entryIndex += pageEntries.size

            for (e in pageEntries) {
                val date = LocalDate.ofEpochDay(e.date)
                val dateStr = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                val dayOfWeek = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                val worked = HoursCalculator.entryMinutes(e)
                val hoursStr = if (e.dayType == "WORK") {
                    HoursCalculator.formatHm(worked)
                } else {
                    val typeLabel = when (e.dayType) {
                        "SICK" -> locContext.getString(R.string.pdf_type_sick)
                        "VACATION" -> locContext.getString(R.string.pdf_type_vacation)
                        "PUBLIC_HOLIDAY" -> locContext.getString(R.string.pdf_type_holiday)
                        else -> ""
                    }
                    "${HoursCalculator.formatHm(worked)} $typeLabel"
                }

                canvas.drawText(dateStr, 40f, y, paint)
                canvas.drawText(dayOfWeek, 140f, y, paint)
                canvas.drawText(hoursStr, 240f, y, paint)
                y += 18f
            }

            if (pageIndex == actualTotalPages) {
                y = maxOf(y + 10f, 740f)
                canvas.drawLine(40f, y, 460f, y, paint)
                y += 14f
                val footer1 = if (figures.fromPayslip) locContext.getString(R.string.based_on_payslip_not_official) else locContext.getString(R.string.estimate_not_official_payslip)
                canvas.drawText(footer1, 40f, y, Paint(paint).apply { textSize = 9f; color = Color.DKGRAY })
                y += 14f
                val insText = if (isPrivate) locContext.getString(R.string.private_insurance) else locContext.getString(R.string.statutory_insurance)
                val churchBasis = if (churchMember) locContext.getString(R.string.church_tax_yes) else locContext.getString(R.string.church_tax_no)
                val footer2 = locContext.getString(R.string.footer_basis_format, romanTaxClass(taxClass), job.federalState, churchBasis, childrenUnder25, insText)
                canvas.drawText(footer2, 40f, y, Paint(paint).apply { textSize = 9f; color = Color.DKGRAY })
            }

            if (actualTotalPages > 1) {
                canvas.drawText("$pageIndex/$actualTotalPages", 440f, 810f, paint)
            }

            pdfDocument.finishPage(page)
        }

        val file = File(context.cacheDir, "Payslip_${job.name}_${yearMonth}.pdf")
        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return file
    }

    fun generateExtensivePdf(
        context: Context,
        job: JobEntity,
        yearMonth: YearMonth,
        entries: List<DayEntryEntity>,
        wages: List<WageEntity>,
        figures: MonthFigures,
        userName: String? = null,
        taxClass: Int = 1
    ): File {
        val locContext = getLocalizedContext(context)
        val locale = locContext.resources.configuration.locales.get(0) ?: Locale.getDefault()
        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, locale)
        val validEntries = entries.filter { HoursCalculator.countsAsWorked(it) && !it.planned }

        val pdfDocument = PdfDocument()
        val rowsPerPage = 14
        val totalPages = if (validEntries.isEmpty()) 1 else (validEntries.size + rowsPerPage - 1) / rowsPerPage
        val actualTotalPages = maxOf(1, totalPages)

        var entryIndex = 0
        for (pageIndex in 1..actualTotalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIndex).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas
            val paint = Paint().apply {
                textSize = 11f
                color = Color.BLACK
            }
            val titlePaint = Paint().apply {
                textSize = 16f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val boldPaint = Paint().apply {
                textSize = 12f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val boldBoxPaint = Paint().apply {
                textSize = 14f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val borderPaint = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = Color.BLACK
            }

            var y = 40f
            canvas.drawText(locContext.getString(R.string.timesheet_title), 40f, y, titlePaint)
            y += 20f
            if (!userName.isNullOrBlank()) {
                canvas.drawText(locContext.getString(R.string.employee_label, userName), 40f, y, paint)
                y += 18f
            }
            canvas.drawText(locContext.getString(R.string.employer_label, job.name), 40f, y, paint)
            y += 18f
            canvas.drawText(locContext.getString(R.string.month_label, "$monthName ${yearMonth.year}"), 40f, y, paint)
            y += 25f

            // Table Header
            canvas.drawText(locContext.getString(R.string.date_col), 30f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.start_col), 110f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.break_col), 170f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.end_col), 230f, y, boldPaint)
            canvas.drawText(locContext.getString(R.string.hours_col), 290f, y, boldPaint)
            y += 12f
            canvas.drawLine(30f, y, 565f, y, paint)
            y += 18f

            val pageEntries = validEntries.drop(entryIndex).take(rowsPerPage)
            entryIndex += pageEntries.size

            for (e in pageEntries) {
                val dateStr = LocalDate.ofEpochDay(e.date).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                val startStr = if (e.dayType == "WORK") e.startMinute?.let { HoursCalculator.formatHm(it) } ?: "-" else "-"
                val endStr = if (e.dayType == "WORK") e.endMinute?.let { HoursCalculator.formatHm(it) } ?: "-" else "-"
                val breakStr = if (e.dayType == "WORK") "${e.breakMinutes}m" else "-"
                val worked = HoursCalculator.entryMinutes(e)
                val typeLabel = when (e.dayType) {
                    "SICK" -> locContext.getString(R.string.pdf_type_sick)
                    "VACATION" -> locContext.getString(R.string.pdf_type_vacation)
                    "PUBLIC_HOLIDAY" -> locContext.getString(R.string.pdf_type_holiday)
                    else -> ""
                }
                val hoursStr = if (e.dayType == "WORK") HoursCalculator.formatHm(worked) else "${HoursCalculator.formatHm(worked)} $typeLabel"

                canvas.drawText(dateStr, 30f, y, paint)
                canvas.drawText(startStr, 110f, y, paint)
                canvas.drawText(breakStr, 170f, y, paint)
                canvas.drawText(endStr, 230f, y, paint)
                canvas.drawText(hoursStr, 290f, y, paint)
                y += 18f
            }

            y += 10f
            canvas.drawLine(30f, y, 565f, y, paint)
            y += 20f

            // If last page, draw Timesheet Summary Block (Part A) with at least 10 pt space below box and same font size for of-which lines
            if (pageIndex == actualTotalPages) {
                // 1. Hours month
                val hoursMonthStr = locContext.getString(R.string.hours_month_label, monthName, yearMonth.year, "${HoursCalculator.formatHm(figures.hoursMinutes)} h")
                canvas.drawText(hoursMonthStr, 30f, y, paint)
                y += 18f

                // 2. Carry-in
                val prevMonthName = if (yearMonth.monthValue == 1) "December" else yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
                    locContext.getString(R.string.opening_balance)
                } else {
                    locContext.getString(R.string.carry_in_from, prevMonthName)
                }
                val carryInColor = when {
                    figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 30f, y, Paint(paint).apply { color = carryInColor })
                y += 18f

                // 3. Thin separator line
                canvas.drawLine(30f, y, 565f, y, Paint(paint).apply { strokeWidth = 0.5f; color = Color.GRAY })
                y += 8f

                // 4. Boxed total hours incl. carry-in (BOLD, larger font, 1.5 pt black border, 8 pt padding, full text width 30f to 565f)
                val totalInclText = locContext.getString(R.string.total_hours_incl_carry_in_label, "${HoursCalculator.formatHm(figures.totalMinutes)} h")
                val boxHeight = 32f
                val boxRect = RectF(30f, y, 565f, y + boxHeight)
                canvas.drawRect(boxRect, borderPaint)
                canvas.drawText(totalInclText, 42f, y + 21f, boldBoxPaint)
                y += boxHeight + 10f // at least 10 pt space below the box

                // 5. of which sick/vacation/holiday lines in the SAME font size as other summary lines (paint)
                val sickEntries = entries.filter { it.dayType == "SICK" }
                val vacationEntries = entries.filter { it.dayType == "VACATION" }
                val holidayEntries = entries.filter { it.dayType == "PUBLIC_HOLIDAY" }

                fun drawOfWhich(list: List<DayEntryEntity>, templateResId: Int) {
                    if (list.isNotEmpty()) {
                        val totalMins = list.sumOf { HoursCalculator.entryMinutes(it) }
                        val count = list.size
                        val dayWord = if (count == 1) locContext.getString(R.string.day_singular) else locContext.getString(R.string.day_plural)
                        val line = locContext.getString(templateResId, "${HoursCalculator.formatHm(totalMins)} h", count, dayWord)
                        canvas.drawText(line, 30f, y, paint) // same font size as paint
                        y += 18f
                    }
                }
                drawOfWhich(sickEntries, R.string.of_which_sick)
                drawOfWhich(vacationEntries, R.string.of_which_vacation)
                drawOfWhich(holidayEntries, R.string.of_which_holiday)

                y += 4f

                // 6. Paid hours
                val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else locContext.getString(R.string.not_entered_zero)
                canvas.drawText(locContext.getString(R.string.paid_hours_label, paidStr), 30f, y, paint)
                y += 18f

                // 7. Carry-out
                val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                val carryOutLabel = locContext.getString(R.string.carry_out_to, nextMonthName)
                val carryOutColor = when {
                    figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 30f, y, Paint(paint).apply { color = carryOutColor })
            }

            if (actualTotalPages > 1) {
                canvas.drawText("$pageIndex/$actualTotalPages", 530f, 810f, paint)
            }

            pdfDocument.finishPage(page)
        }

        val file = File(context.cacheDir, "Timesheet_${job.name}_${yearMonth}.pdf")
        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return file
    }
}
