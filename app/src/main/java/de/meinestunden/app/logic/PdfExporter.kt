package de.meinestunden.app.logic

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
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

    fun generateShortPdf(
        context: Context,
        job: JobEntity,
        yearMonth: YearMonth,
        entries: List<DayEntryEntity>,
        figures: MonthFigures,
        userName: String? = null,
        taxClass: Int = 1
    ): File {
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

        val label = if (figures.fromPayslip) "From payslip" else "Estimate"

        val prevMonthName = if (yearMonth.monthValue == 1) {
            "December of previous year"
        } else {
            yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        }
        val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
            "Opening balance"
        } else {
            "Carry-in from $prevMonthName"
        }
        val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val carryOutLabel = "Carry-out to $nextMonthName"

        var y = 40f
        canvas.drawText("Simple Summary", 40f, y, titlePaint)
        y += 22f
        if (!userName.isNullOrBlank()) {
            canvas.drawText("Employee: $userName", 40f, y, paint)
            y += 18f
        }
        canvas.drawText("Employer: ${job.name}", 40f, y, paint)
        y += 18f
        canvas.drawText("Tax Class: $taxClass", 40f, y, paint)
        y += 20f
        canvas.drawText("Month: ${yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} ($label)", 40f, y, paint)
        y += 30f

        val validEntries = entries.filter { HoursCalculator.countsAsWorked(it) && !it.planned }

        canvas.drawText("Date", 40f, y, paint)
        canvas.drawText("Day", 140f, y, paint)
        canvas.drawText("Hours", 240f, y, paint)
        y += 15f
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 20f

        for (e in validEntries) {
            if (y > 640f) break
            val date = LocalDate.ofEpochDay(e.date)
            val dateStr = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            val dayOfWeek = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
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

        canvas.drawText("Hours this month: ${HoursCalculator.formatHm(figures.hoursMinutes)} h", 40f, y, paint)
        y += 18f

        val carryInColor = when {
            figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 40f, y, Paint(paint).apply { color = carryInColor })
        y += 18f

        canvas.drawText("Total hours: ${HoursCalculator.formatHm(figures.totalMinutes)} h", 40f, y, paint)
        y += 18f

        val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else "0 (not entered)"
        canvas.drawText("Paid hours: $paidStr", 40f, y, paint)
        y += 18f

        val carryOutColor = when {
            figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 40f, y, Paint(paint).apply { color = carryOutColor })
        y += 25f

        canvas.drawText("Gross: ${PayCalculator.formatEuro(figures.grossCents)}", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("Net: ${PayCalculator.formatEuro(figures.netCents)}", 40f, y, titlePaint)

        pdfDocument.finishPage(page)
        val file = File(context.cacheDir, "simple_summary_${job.id}_${yearMonth}.pdf")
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
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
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

        val prevMonthName = if (yearMonth.monthValue == 1) {
            "December of previous year"
        } else {
            yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        }
        val carryInLabel = if (figures.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
            "Opening balance"
        } else {
            "Carry-in from $prevMonthName"
        }
        val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val carryOutLabel = "Carry-out to $nextMonthName"

        var y = 40f
        canvas.drawText("Advanced Summary", 40f, y, titlePaint)
        y += 20f
        if (!userName.isNullOrBlank()) {
            canvas.drawText("Employee: $userName", 40f, y, paint)
            y += 18f
        }
        canvas.drawText("Employer: ${job.name}", 40f, y, paint)
        y += 18f
        canvas.drawText("Month: ${yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}", 40f, y, paint)
        y += 25f

        val validEntries = entries.filter { HoursCalculator.countsAsWorked(it) && !it.planned }

        canvas.drawText("Date", 30f, y, paint)
        canvas.drawText("Start", 110f, y, paint)
        canvas.drawText("Break", 170f, y, paint)
        canvas.drawText("End", 230f, y, paint)
        canvas.drawText("Hours", 290f, y, paint)
        y += 12f
        canvas.drawLine(30f, y, 565f, y, paint)
        y += 18f

        for (e in validEntries) {
            if (y > 560f) break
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
        y += 18f

        canvas.drawText("Hours this month: ${HoursCalculator.formatHm(figures.hoursMinutes)} h", 30f, y, paint)
        y += 16f

        val carryInColor = when {
            figures.carriedInMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.carriedInMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryInLabel: ${HoursCalculator.formatSignedHm(figures.carriedInMinutes)} h", 30f, y, Paint(paint).apply { color = carryInColor })
        y += 16f

        canvas.drawText("Total hours: ${HoursCalculator.formatHm(figures.totalMinutes)} h", 30f, y, paint)
        y += 16f

        val paidStr = if (figures.paidMinutes > 0) "${HoursCalculator.formatHm(figures.paidMinutes)} h" else "0 (not entered)"
        canvas.drawText("Paid hours: $paidStr", 30f, y, paint)
        y += 16f

        val carryOutColor = when {
            figures.unpaidMinutes > 0 -> Color.rgb(21, 128, 61)
            figures.unpaidMinutes < 0 -> Color.rgb(185, 28, 28)
            else -> Color.BLACK
        }
        canvas.drawText("$carryOutLabel: ${HoursCalculator.formatSignedHm(figures.unpaidMinutes)} h", 30f, y, Paint(paint).apply { color = carryOutColor })

        pdfDocument.finishPage(page)
        val file = File(context.cacheDir, "advanced_summary_${job.id}_${yearMonth}.pdf")
        FileOutputStream(file).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return file
    }
}
