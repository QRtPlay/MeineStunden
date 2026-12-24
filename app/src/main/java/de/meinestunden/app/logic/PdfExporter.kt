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

    fun generateShortPdf(
        context: Context,
        job: JobEntity,
        yearMonth: YearMonth,
        entries: List<DayEntryEntity>,
        figures: MonthFigures,
        userName: String? = null,
        taxClass: Int = 1
    ): File {
        val locContext = getLocalizedContext(context)
        val locale = locContext.resources.configuration.locales.get(0) ?: Locale.getDefault()
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint().apply {
            textSize = 12f
            color = Color.BLACK
        }
        val titlePaint = Paint().apply {
            textSize = 18f
            isFakeBoldText = true
            color = Color.BLACK
        }

        val label = if (figures.fromPayslip) locContext.getString(R.string.from_payslip) else locContext.getString(R.string.estimate)

        val prevMonthName = if (yearMonth.monthValue == 1) {
            "December"
        } else {
            yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
        }
        val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
            locContext.getString(R.string.opening_balance)
        } else {
            locContext.getString(R.string.carry_in_from, prevMonthName)
        }
        val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
        val carryOutLabel = locContext.getString(R.string.carry_out_to, nextMonthName)

        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, locale)

        var y = 40f
        canvas.drawText(locContext.getString(R.string.simple_summary_title), 40f, y, titlePaint)
        y += 22f
        if (!userName.isNullOrBlank()) {
            canvas.drawText(locContext.getString(R.string.employee_label, userName), 40f, y, paint)
            y += 18f
        }
        canvas.drawText(locContext.getString(R.string.employer_label, job.name), 40f, y, paint)
        y += 18f
        canvas.drawText(locContext.getString(R.string.tax_class_label, taxClass), 40f, y, paint)
        y += 20f
        canvas.drawText("${locContext.getString(R.string.month_label, "$monthName ${yearMonth.year}")} ($label)", 40f, y, paint)
        y += 30f

        val validEntries = entries.filter { HoursCalculator.countsAsWorked(it) && !it.planned }

        canvas.drawText(locContext.getString(R.string.date_col), 40f, y, paint)
        canvas.drawText(locContext.getString(R.string.day_col), 140f, y, paint)
        canvas.drawText(locContext.getString(R.string.hours_col), 240f, y, paint)
        y += 15f
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 20f

        for (e in validEntries) {
            if (y > 640f) break
            val date = LocalDate.ofEpochDay(e.date)
            val dateStr = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            val dayOfWeek = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            val worked = HoursCalculator.entryMinutes(e)
            val hoursStr = HoursCalculator.formatHm(worked)

            canvas.drawText(dateStr, 40f, y, paint)
            canvas.drawText(dayOfWeek, 140f, y, paint)
            canvas.drawText(hoursStr, 240f, y, paint)
            y += 20f
        }

        y += 15f
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 22f

        canvas.drawText("${locContext.getString(R.string.hours_this_month)}: ${HoursCalculator.formatHm(figures.hoursMinutes)} h", 40f, y, paint)
        y += 18f

        val carryInColor = when {
            figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 40f, y, Paint(paint).apply { color = carryInColor })
        y += 18f

        canvas.drawText("${locContext.getString(R.string.total_incl_carry_in, HoursCalculator.formatHm(figures.totalMinutes))}", 40f, y, paint)
        y += 18f

        val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else locContext.getString(R.string.not_entered_zero)
        canvas.drawText(locContext.getString(R.string.paid_hours_label, paidStr), 40f, y, paint)
        y += 18f

        val carryOutColor = when {
            figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 40f, y, Paint(paint).apply { color = carryOutColor })
        y += 25f

        canvas.drawText("${locContext.getString(R.string.gross)}: ${PayCalculator.formatEuro(figures.grossCents)}", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("${locContext.getString(R.string.net)}: ${PayCalculator.formatEuro(figures.netCents)}", 40f, y, titlePaint)

        pdfDocument.finishPage(page)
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
        val rowsPerPage = 20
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
            canvas.drawText(locContext.getString(R.string.date_col), 30f, y, paint)
            canvas.drawText(locContext.getString(R.string.start_col), 110f, y, paint)
            canvas.drawText(locContext.getString(R.string.break_col), 170f, y, paint)
            canvas.drawText(locContext.getString(R.string.end_col), 230f, y, paint)
            canvas.drawText(locContext.getString(R.string.hours_col), 290f, y, paint)
            y += 12f
            canvas.drawLine(30f, y, 565f, y, paint)
            y += 18f

            val pageEntries = validEntries.drop(entryIndex).take(rowsPerPage)
            entryIndex += pageEntries.size

            for (e in pageEntries) {
                val dateStr = LocalDate.ofEpochDay(e.date).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                val startStr = e.startMinute?.let { HoursCalculator.formatHm(it) } ?: "-"
                val endStr = e.endMinute?.let { HoursCalculator.formatHm(it) } ?: "-"
                val breakStr = "${e.breakMinutes}m"
                val worked = HoursCalculator.entryMinutes(e)
                val hoursStr = HoursCalculator.formatHm(worked)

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

            // If last page, draw summary block
            if (pageIndex == actualTotalPages) {
                // Prominent boxed line: Total hours month
                val totalMonthText = locContext.getString(R.string.total_hours_month_format, monthName, yearMonth.year, HoursCalculator.formatHm(figures.hoursMinutes))
                val boxRect = RectF(30f, y, 565f, y + 32f)
                canvas.drawRect(boxRect, borderPaint)
                canvas.drawText(totalMonthText, 45f, y + 21f, boldBoxPaint)
                y += 42f

                val prevMonthName = if (yearMonth.monthValue == 1) {
                    "December"
                } else {
                    yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                }
                val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
                    locContext.getString(R.string.opening_balance)
                } else {
                    locContext.getString(R.string.carry_in_from, prevMonthName)
                }
                val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, locale)
                val carryOutLabel = locContext.getString(R.string.carry_out_to, nextMonthName)

                val carryInColor = when {
                    figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 30f, y, Paint(paint).apply { color = carryInColor })
                y += 18f

                canvas.drawText(locContext.getString(R.string.total_incl_carry_in, HoursCalculator.formatHm(figures.totalMinutes)), 30f, y, paint)
                y += 18f

                val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else locContext.getString(R.string.not_entered_zero)
                canvas.drawText(locContext.getString(R.string.paid_hours_label, paidStr), 30f, y, paint)
                y += 18f

                val carryOutColor = when {
                    figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
                    figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
                    else -> Color.BLACK
                }
                canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 30f, y, Paint(paint).apply { color = carryOutColor })
            }

            // Page numbers if > 1 page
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
