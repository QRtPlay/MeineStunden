package de.meinestunden.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.meinestunden.app.R
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.CustomShiftEntity
import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.UserProfileEntity
import de.meinestunden.app.data.UserSettings
import de.meinestunden.app.data.WageEntity
import de.meinestunden.app.logic.HoursCalculator
import de.meinestunden.app.logic.MonthFigures
import de.meinestunden.app.logic.PayCalculator
import de.meinestunden.app.logic.PdfExporter
import de.meinestunden.app.ui.theme.CarryNegativeDark
import de.meinestunden.app.ui.theme.CarryNegativeLight
import de.meinestunden.app.ui.theme.CarryPositiveDark
import de.meinestunden.app.ui.theme.CarryPositiveLight
import de.meinestunden.app.ui.theme.PlannedBlueDark
import de.meinestunden.app.ui.theme.PlannedBlueLight
import de.meinestunden.app.ui.theme.PlannedBlueTextDark
import de.meinestunden.app.ui.theme.PlannedBlueTextLight
import de.meinestunden.app.ui.theme.WorkedGreenDark
import de.meinestunden.app.ui.theme.WorkedGreenLight
import de.meinestunden.app.ui.theme.WorkedGreenTextDark
import de.meinestunden.app.ui.theme.WorkedGreenTextLight
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun parseDecimalMinutes(text: String): Int? {
    val value = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return Math.round(value * 60).toInt()
}

fun parseEuroCentsOpt(text: String): Int? {
    val clean = text.trim().replace(',', '.')
    if (clean.isEmpty()) return null
    val value = clean.toDoubleOrNull() ?: return null
    return Math.round(value * 100).toInt()
}

@Composable
fun carryColor(minutes: Int): Color {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    return when {
        minutes > 0 -> if (isDark) CarryPositiveDark else CarryPositiveLight
        minutes < 0 -> if (isDark) CarryNegativeDark else CarryNegativeLight
        else -> MaterialTheme.colorScheme.onSurface
    }
}

fun dayPriority(entry: DayEntryEntity): Int {
    if (entry.dayType == "WORK" && HoursCalculator.countsAsWorked(entry)) return 5
    if (entry.dayType == "SICK") return 4
    if (entry.dayType == "VACATION") return 3
    if (entry.dayType == "PUBLIC_HOLIDAY") return 2
    if (entry.dayType == "WORK" && !HoursCalculator.countsAsWorked(entry)) return 1
    return 0
}

@Composable
fun dayTypeColor(type: String, isWorked: Boolean, isDark: Boolean): Color {
    return when (type) {
        "SICK" -> if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        "VACATION" -> if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)
        "PUBLIC_HOLIDAY" -> if (isDark) Color(0xFF80CBC4) else Color(0xFF00695C)
        else -> {
            if (isWorked) {
                if (isDark) WorkedGreenDark else WorkedGreenLight
            } else {
                if (isDark) PlannedBlueDark else PlannedBlueLight
            }
        }
    }
}

@Composable
fun dayTypeContentColor(type: String, isWorked: Boolean, isDark: Boolean): Color {
    return when (type) {
        "SICK", "VACATION", "PUBLIC_HOLIDAY" -> {
            if (isDark) Color.Black else Color.White
        }
        else -> {
            if (isWorked) {
                if (isDark) WorkedGreenTextDark else WorkedGreenTextLight
            } else {
                if (isDark) PlannedBlueTextDark else PlannedBlueTextLight
            }
        }
    }
}

fun dayTypeLetter(type: String): String {
    val isDe = Locale.getDefault().language.equals("de", ignoreCase = true)
    return when (type) {
        "SICK" -> if (isDe) "K" else "S"
        "VACATION" -> if (isDe) "U" else "V"
        "PUBLIC_HOLIDAY" -> if (isDe) "F" else "H"
        else -> ""
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobScreen(viewModel: JobViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val job by viewModel.job.collectAsState()
    val wages by viewModel.wages.collectAsState()
    val yearMonth by viewModel.yearMonth.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val figures by viewModel.monthFigures.collectAsState()
    val payslip by viewModel.monthPayslip.collectAsState()
    val customShifts by db.customShiftDao().observeAll().collectAsState(initial = emptyList())

    var userProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    LaunchedEffect(Unit) {
        userProfile = db.userProfileDao().get()
    }

    var selectedDateForEntry by remember { mutableStateOf<LocalDate?>(null) }
    var entryToEditState by remember { mutableStateOf<DayEntryEntity?>(null) }
    var selectedDateForDetail by remember { mutableStateOf<LocalDate?>(null) }
    var showPayslipDialog by remember { mutableStateOf(false) }
    var showPdfDialog by remember { mutableStateOf(false) }

    val prevMonthName = if (yearMonth.monthValue == 1) {
        "December of previous year"
    } else {
        yearMonth.minusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    }
    val carryInLabel = if (figures?.carriedInMinutes != 0 && yearMonth == YearMonth.of(2026, 1)) {
        "Opening balance"
    } else {
        "Carry-in from $prevMonthName"
    }

    val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val carryOutLabel = "Carry-out to $nextMonthName"

    val entryMap = entries.groupBy { LocalDate.ofEpochDay(it.date) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppIconBadge(size = 32.dp)
                        Text(job?.name ?: "Job", style = MaterialTheme.typography.titleLarge)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", style = MaterialTheme.typography.titleLarge)
                    }
                },
                actions = {
                    TextButton(onClick = { showPdfDialog = true }) { Text("PDF") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            // Month selector
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.setYearMonth(yearMonth.minusMonths(1)) }) {
                    Text("‹", style = MaterialTheme.typography.headlineMedium)
                }
                Text(
                    text = yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = { viewModel.setYearMonth(yearMonth.plusMonths(1)) }) {
                    Text("›", style = MaterialTheme.typography.headlineMedium)
                }
            }

            figures?.let { fig ->
                val label = if (fig.fromPayslip) stringResource(R.string.from_payslip) else stringResource(R.string.estimate)
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Hours this month
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.hours_this_month), style = MaterialTheme.typography.bodyMedium)
                            Text("${HoursCalculator.formatHm(fig.hoursMinutes)} h", style = MaterialTheme.typography.bodyMedium)
                        }
                        // 2. Carry-in (signed, colored)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(carryInLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${HoursCalculator.formatSignedHm(fig.carriedInMinutes)} h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = carryColor(fig.carriedInMinutes)
                            )
                        }
                        // 3. Total hours (worked + carry-in)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.total_hours_worked_carry), style = MaterialTheme.typography.bodyMedium)
                            Text("${HoursCalculator.formatHm(fig.totalMinutes)} h", style = MaterialTheme.typography.bodyMedium)
                        }
                        // 4. Paid hours
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val paidStr = if (fig.paidMinutes > 0) "${HoursCalculator.formatHm(fig.paidMinutes)} h" else stringResource(R.string.not_entered_zero)
                            Text(stringResource(R.string.paid_hours), style = MaterialTheme.typography.bodyMedium)
                            Text(paidStr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        // 5. Carry-out (signed, colored)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(carryOutLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${HoursCalculator.formatSignedHm(fig.unpaidMinutes)} h",
                                style = MaterialTheme.typography.bodyMedium,
                                color = carryColor(fig.unpaidMinutes)
                            )
                        }

                        // Financial Summary & Actions
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${stringResource(R.string.gross)}: ${PayCalculator.formatEuro(fig.grossCents)} | ${stringResource(R.string.deductions)}: -${PayCalculator.formatEuro(fig.deductionsCents)}", style = MaterialTheme.typography.bodySmall)
                            Text("${stringResource(R.string.net)}: ${PayCalculator.formatEuro(fig.netCents)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }

                        val p = payslip
                        val hasNoDeductionsTyped = p == null || (p.wageTaxCents == null && p.soliCents == null && p.churchTaxCents == null && p.healthCents == null && p.careCents == null && p.pensionCents == null && p.unemploymentCents == null)
                        if (fig.fromPayslip && hasNoDeductionsTyped) {
                            Text(
                                stringResource(R.string.no_deductions_entered_yet),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Row {
                                if (fig.fromPayslip) {
                                    TextButton(onClick = { viewModel.removePayslip(yearMonth.year, yearMonth.monthValue) }, contentPadding = PaddingValues(4.dp)) {
                                        Text(stringResource(R.string.remove_payslip_data), color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                TextButton(onClick = { showPayslipDialog = true }, contentPadding = PaddingValues(4.dp)) {
                                    Text(if (fig.fromPayslip) stringResource(R.string.edit_payslip) else stringResource(R.string.enter_payslip))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.tap_date_add_view), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))

            // Calendar View of the Month
            MonthCalendarView(
                yearMonth = yearMonth,
                entries = entries,
                onDateClick = { date ->
                    val dayEntries = entryMap[date] ?: emptyList()
                    if (dayEntries.isEmpty()) {
                        entryToEditState = null
                        selectedDateForEntry = date
                    } else {
                        selectedDateForDetail = date
                    }
                }
            )
        }
    }

    if (selectedDateForEntry != null) {
        AddEntryDialog(
            defaultDate = selectedDateForEntry!!,
            job = job,
            customShifts = customShifts,
            onDismiss = {
                selectedDateForEntry = null
                entryToEditState = null
            },
            onSave = { date, start, end, breakMins, type, credited, planned, note ->
                entryToEditState?.let { old ->
                    viewModel.deleteDayEntry(old)
                }
                viewModel.addDayEntry(date, start, end, breakMins, type, credited, planned, note)
                selectedDateForEntry = null
                entryToEditState = null
            },
            entryToEdit = entryToEditState
        )
    }

    selectedDateForDetail?.let { date ->
        val dayEntries = entryMap[date] ?: emptyList()
        DayDetailDialog(
            date = date,
            entries = dayEntries,
            onDismiss = { selectedDateForDetail = null },
            onEdit = { entry ->
                entryToEditState = entry
                selectedDateForEntry = date
                selectedDateForDetail = null
            },
            onDelete = { entry ->
                viewModel.deleteDayEntry(entry)
            },
            onAddAnother = {
                entryToEditState = null
                selectedDateForDetail = null
                selectedDateForEntry = date
            }
        )
    }

    if (showPdfDialog) {
        val fig = figures
        if (fig != null) {
            val payslipBtnText = if (fig.fromPayslip) stringResource(R.string.payslip_button) else stringResource(R.string.estimated_payslip)
            val timesheetBtnText = stringResource(R.string.timesheet_button)
            val cancelBtnText = stringResource(R.string.cancel)

            AlertDialog(
                onDismissRequest = { showPdfDialog = false },
                title = { Text(stringResource(R.string.export_pdf_title)) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(stringResource(R.string.export_pdf_choose))
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = {
                                showPdfDialog = false
                                job?.let { j ->
                                    val file = PdfExporter.generateShortPdf(
                                        context = context,
                                        job = j,
                                        yearMonth = yearMonth,
                                        entries = entries,
                                        wages = wages,
                                        figures = fig,
                                        payslip = payslip,
                                        userName = userProfile?.userName,
                                        taxClass = userProfile?.taxClass ?: 1,
                                        dateOfBirth = userProfile?.dateOfBirth,
                                        churchMember = false,
                                        childrenUnder25 = 0,
                                        healthInsuranceType = "STATUTORY"
                                    )
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, payslipBtnText))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(payslipBtnText, style = MaterialTheme.typography.bodyLarge)
                        }
                        TextButton(
                            onClick = {
                                showPdfDialog = false
                                job?.let { j ->
                                    val file = PdfExporter.generateExtensivePdf(context, j, yearMonth, entries, wages, fig, userProfile?.userName, userProfile?.taxClass ?: 1)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(android.content.Intent.createChooser(intent, timesheetBtnText))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(timesheetBtnText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showPdfDialog = false }) {
                        Text(cancelBtnText)
                    }
                }
            )
        }
    }

    if (showPayslipDialog) {
        EditPayslipDialog(
            payslip = payslip,
            figures = figures,
            job = job,
            wages = wages,
            yearMonth = yearMonth,
            onDismiss = { showPayslipDialog = false },
            onSave = { paidMins, gross, tax, soli, church, health, care, pension, unemployment ->
                viewModel.savePayslip(
                    year = yearMonth.year,
                    month = yearMonth.monthValue,
                    paidMinutes = paidMins,
                    gross = gross,
                    tax = tax,
                    soli = soli,
                    church = church,
                    health = health,
                    care = care,
                    pension = pension,
                    unemployment = unemployment
                )
                showPayslipDialog = false
            }
        )
    }
}

@Composable
fun MonthCalendarView(
    yearMonth: YearMonth,
    entries: List<DayEntryEntity>,
    onDateClick: (LocalDate) -> Unit
) {
    val firstDayOfMonth = yearMonth.atDay(1)
    val daysInMonth = yearMonth.lengthOfMonth()
    val firstDayOfWeek = firstDayOfMonth.dayOfWeek.value // 1 = Monday, 7 = Sunday
    val entryMap = entries.groupBy { LocalDate.ofEpochDay(it.date) }
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                Text(day, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val totalCells = ((firstDayOfWeek - 1) + daysInMonth + 6) / 7 * 7
        val daysList = (1..totalCells).map { index ->
            val dayNumber = index - (firstDayOfWeek - 1)
            if (dayNumber in 1..daysInMonth) yearMonth.atDay(dayNumber) else null
        }

        daysList.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
                week.forEach { date ->
                    if (date != null) {
                        val dayEntries = entryMap[date] ?: emptyList()
                        val dominantEntry = dayEntries.maxByOrNull { dayPriority(it) }
                        val dayType = dominantEntry?.dayType ?: "WORK"
                        val isWorked = dominantEntry?.let { HoursCalculator.countsAsWorked(it) } ?: false
                        val hasEntries = dayEntries.isNotEmpty()

                        val containerColor = if (hasEntries) {
                            dayTypeColor(dayType, isWorked, isDark)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                        val contentColor = if (hasEntries) {
                            dayTypeContentColor(dayType, isWorked, isDark)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }

                        val displayMinutes = if (hasEntries) {
                            if (dayType == "WORK") {
                                dayEntries.filter { HoursCalculator.countsAsWorked(it) }.sumOf { HoursCalculator.entryMinutes(it) }
                            } else {
                                dominantEntry?.creditedMinutes ?: 0
                            }
                        } else {
                            0
                        }

                        val letter = if (hasEntries && dayType != "WORK") dayTypeLetter(dayType) else ""

                        Card(
                            modifier = Modifier
                                .size(42.dp)
                                .clickable { onDateClick(date) },
                            colors = CardDefaults.cardColors(containerColor = containerColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (hasEntries) 2.dp else 0.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(2.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor
                                )
                                if (hasEntries) {
                                    val textLine = if (dayType != "WORK") {
                                        if (displayMinutes > 0) "$letter ${HoursCalculator.formatHm(displayMinutes)}" else letter
                                    } else {
                                        if (displayMinutes > 0) HoursCalculator.formatHm(displayMinutes) else ""
                                    }
                                    if (textLine.isNotEmpty()) {
                                        Text(
                                            text = textLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = contentColor
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(42.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        // Legend with all 5 entries
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(10.dp).background(if (isDark) WorkedGreenDark else WorkedGreenLight))
                Text(stringResource(R.string.legend_worked), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(10.dp).background(if (isDark) PlannedBlueDark else PlannedBlueLight))
                Text(stringResource(R.string.legend_planned), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(10.dp).background(if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)))
                Text(stringResource(R.string.legend_sick), style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(10.dp).background(if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)))
                Text(stringResource(R.string.legend_vacation), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(10.dp).background(if (isDark) Color(0xFF80CBC4) else Color(0xFF00695C)))
                Text(stringResource(R.string.legend_holiday), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEntryDialog(
    defaultDate: LocalDate,
    job: JobEntity?,
    customShifts: List<CustomShiftEntity>,
    onDismiss: () -> Unit,
    onSave: (LocalDate, Int?, Int?, Int, String, Int?, Boolean, String) -> Unit,
    entryToEdit: DayEntryEntity? = null
) {
    var date by remember { mutableStateOf(defaultDate) }
    var startMin by remember { mutableStateOf(entryToEdit?.startMinute ?: 540) } // 09:00 default
    var endMin by remember { mutableStateOf(entryToEdit?.endMinute ?: 1020) }  // 17:00 default
    var breakMins by remember { mutableStateOf(entryToEdit?.breakMinutes ?: 0) }
    var dayType by remember { mutableStateOf(entryToEdit?.dayType ?: "WORK") }
    var selectedShift by remember { mutableStateOf<CustomShiftEntity?>(null) }

    val defaultCredited = if (entryToEdit != null) {
        entryToEdit.creditedMinutes ?: 0
    } else {
        if (job?.weeklyContractHours != null && job.weeklyContractHours > 0 && job.workingDaysPerWeek > 0) {
            ((job.weeklyContractHours * 60) / job.workingDaysPerWeek).toInt()
        } else {
            0
        }
    }
    var creditedMin by remember { mutableStateOf(entryToEdit?.creditedMinutes ?: defaultCredited) }

    var planned by remember { mutableStateOf(entryToEdit?.planned ?: false) }
    var note by remember { mutableStateOf(entryToEdit?.note ?: "") }

    var showStartWheel by remember { mutableStateOf(false) }
    var showEndWheel by remember { mutableStateOf(false) }
    var showBreakWheel by remember { mutableStateOf(false) }
    var showCreditedWheel by remember { mutableStateOf(false) }

    val startLabel = stringResource(R.string.start_time_label)
    val endLabel = stringResource(R.string.end_time_label)
    val creditedLabel = stringResource(R.string.credited_hours_optional)
    val titleDateStr = date.format(DateTimeFormatter.ofPattern("EEE, dd.MM.yyyy", Locale.getDefault()))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_hours_for, titleDateStr)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dayType == "WORK" && customShifts.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        customShifts.forEach { shift ->
                            val isSelected = selectedShift?.id == shift.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        selectedShift = null
                                    } else {
                                        selectedShift = shift
                                        startMin = shift.startMinute
                                        endMin = shift.endMinute
                                        breakMins = shift.breakMinutes
                                    }
                                },
                                label = { Text(stringResource(R.string.chip_shift_format, shift.name, formatClockTime(shift.startMinute), formatClockTime(shift.endMinute))) }
                            )
                        }
                    }
                } else if (dayType == "WORK" && customShifts.isEmpty()) {
                    Text(stringResource(R.string.create_shifts_in_settings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(selected = dayType == "WORK", onClick = { dayType = "WORK" }, label = { Text(stringResource(R.string.day_type_work)) })
                    FilterChip(selected = dayType == "VACATION", onClick = {
                        dayType = "VACATION"
                        selectedShift = null
                    }, label = { Text(stringResource(R.string.day_type_vacation)) })
                    FilterChip(selected = dayType == "SICK", onClick = {
                        dayType = "SICK"
                        selectedShift = null
                    }, label = { Text(stringResource(R.string.day_type_sick)) })
                    FilterChip(selected = dayType == "PUBLIC_HOLIDAY", onClick = {
                        dayType = "PUBLIC_HOLIDAY"
                        selectedShift = null
                    }, label = { Text(stringResource(R.string.day_type_holiday)) })
                }

                if (dayType == "WORK") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeTile(
                            label = stringResource(R.string.start_time_label),
                            value = formatClockTime(startMin),
                            onClick = {
                                selectedShift = null
                                showStartWheel = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TimeTile(
                            label = stringResource(R.string.end_time_label),
                            value = formatClockTime(endMin),
                            onClick = {
                                selectedShift = null
                                showEndWheel = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TimeTile(
                        label = stringResource(R.string.break_minutes),
                        value = stringResource(R.string.break_minute_unit, breakMins),
                        onClick = {
                            selectedShift = null
                            showBreakWheel = true
                        }
                    )

                    val workedMins = HoursCalculator.workedMinutes(startMin, endMin, breakMins)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.worked_hours_live, "${HoursCalculator.formatHm(workedMins)} h"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (endMin < startMin) {
                            Text(
                                stringResource(R.string.ends_next_day),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                } else {
                    TimeTile(
                        label = stringResource(R.string.credited_hours_optional),
                        value = HoursCalculator.formatHm(creditedMin),
                        onClick = { showCreditedWheel = true }
                    )
                    val helperText = when (dayType) {
                        "SICK" -> stringResource(R.string.credited_hours_helper_sick)
                        "VACATION" -> stringResource(R.string.credited_hours_helper_vacation)
                        else -> stringResource(R.string.credited_hours_helper_holiday)
                    }
                    Text(helperText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (dayType == "WORK" || dayType == "VACATION") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.planned_shift), modifier = Modifier.weight(1f))
                        Switch(checked = planned, onCheckedChange = { planned = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startMinVal = if (dayType == "WORK") startMin else null
                    val endMinVal = if (dayType == "WORK") endMin else null
                    val breakMinsVal = if (dayType == "WORK") breakMins else 0
                    val creditedMinsVal = if (dayType != "WORK") creditedMin else null
                    onSave(date, startMinVal, endMinVal, breakMinsVal, dayType, creditedMinsVal, planned, note)
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )

    if (showStartWheel) {
        TimeWheelDialog(
            initialMinutes = startMin,
            title = startLabel,
            onConfirm = {
                startMin = it
                showStartWheel = false
            },
            onDismiss = { showStartWheel = false }
        )
    }

    if (showEndWheel) {
        TimeWheelDialog(
            initialMinutes = endMin,
            title = endLabel,
            onConfirm = {
                endMin = it
                showEndWheel = false
            },
            onDismiss = { showEndWheel = false }
        )
    }

    if (showBreakWheel) {
        BreakWheelDialog(
            initialBreakMinutes = breakMins,
            onConfirm = {
                breakMins = it
                showBreakWheel = false
            },
            onDismiss = { showBreakWheel = false }
        )
    }

    if (showCreditedWheel) {
        TimeWheelDialog(
            initialMinutes = creditedMin,
            title = creditedLabel,
            onConfirm = {
                creditedMin = it
                showCreditedWheel = false
            },
            onDismiss = { showCreditedWheel = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailDialog(
    date: LocalDate,
    entries: List<DayEntryEntity>,
    onDismiss: () -> Unit,
    onEdit: (DayEntryEntity) -> Unit,
    onDelete: (DayEntryEntity) -> Unit,
    onAddAnother: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hours for " + date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                entries.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            val isWorked = HoursCalculator.countsAsWorked(entry)
                            val typeLabel = when (entry.dayType) {
                                "SICK" -> stringResource(R.string.day_type_sick)
                                "VACATION" -> stringResource(R.string.day_type_vacation)
                                "PUBLIC_HOLIDAY" -> stringResource(R.string.day_type_holiday)
                                else -> if (isWorked) stringResource(R.string.worked_label) else stringResource(R.string.planned_label)
                            }
                            val entryMins = HoursCalculator.rawEntryMinutes(entry)

                            val timeStr = if (entry.startMinute != null && entry.endMinute != null) {
                                "${formatClockTime(entry.startMinute)} - ${formatClockTime(entry.endMinute)}"
                            } else if (entry.dayType != "WORK") {
                                if (entryMins > 0) HoursCalculator.formatHm(entryMins) else ""
                            } else {
                                entry.dayType
                            }
                            Text(timeStr, style = MaterialTheme.typography.bodyMedium)
                            val hoursDisplay = if (entryMins > 0) "${HoursCalculator.formatHm(entryMins)} h" else stringResource(R.string.day_detail_no_hours, typeLabel)
                            val displayPrefix = if (entry.dayType != "WORK") "$typeLabel:" else "$typeLabel:"
                            Text("$displayPrefix $hoursDisplay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            if (!entry.note.isNullOrBlank()) {
                                Text(entry.note.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                        Row {
                            TextButton(onClick = { onEdit(entry) }) { Text("Edit") }
                            TextButton(onClick = { onDelete(entry) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
                TextButton(onClick = onAddAnother) { Text("+ Add another shift") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun EditPayslipDialog(
    payslip: MonthPayslipEntity?,
    figures: MonthFigures?,
    job: JobEntity?,
    wages: List<WageEntity>,
    yearMonth: YearMonth,
    onDismiss: () -> Unit,
    onSave: (Int?, Int?, Int?, Int?, Int?, Int?, Int?, Int?, Int?) -> Unit
) {
    val totalMins = figures?.totalMinutes ?: 0
    val totalHoursStr = HoursCalculator.formatHm(totalMins)

    var paidHoursStr by remember {
        mutableStateOf(
            payslip?.paidMinutes?.let { HoursCalculator.formatDecimal(it) } ?: HoursCalculator.formatDecimal(totalMins)
        )
    }

    val wageCents = HoursCalculator.wageForDate(wages, yearMonth.atDay(1).toEpochDay()) ?: 0
    val parsedPaidMins = parseDecimalMinutes(paidHoursStr) ?: totalMins
    val calculatedGrossCents = (parsedPaidMins.toLong() * wageCents / 60L).toInt()

    var isManualGross by remember { mutableStateOf(payslip?.grossCents != null) }
    var grossStr by remember {
        mutableStateOf(
            payslip?.grossCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) }
                ?: String.format(Locale.GERMANY, "%.2f", calculatedGrossCents / 100.0)
        )
    }

    val currentGrossCents = if (isManualGross) {
        parseEuroCentsOpt(grossStr) ?: calculatedGrossCents
    } else {
        calculatedGrossCents
    }

    val userSettings = UserSettings(taxClass = 1, federalState = job?.federalState ?: "NW")
    val estimate = PayCalculator.calculate(currentGrossCents, year = yearMonth.year, userSettings = userSettings, job = job)

    var taxStr by remember { mutableStateOf(payslip?.wageTaxCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var soliStr by remember { mutableStateOf(payslip?.soliCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var churchStr by remember { mutableStateOf(payslip?.churchTaxCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var healthStr by remember { mutableStateOf(payslip?.healthCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var careStr by remember { mutableStateOf(payslip?.careCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var pensionStr by remember { mutableStateOf(payslip?.pensionCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var unemploymentStr by remember { mutableStateOf(payslip?.unemploymentCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }

    val jobType = job?.type ?: "FULL_TIME"
    val showPension = true
    val showTax = jobType != "MINI_JOB" || (job?.miniJobEmployerFlatTax == false)
    val showAll = jobType == "FULL_TIME" || jobType == "PART_TIME"

    val taxVal = parseEuroCentsOpt(taxStr) ?: 0
    val soliVal = parseEuroCentsOpt(soliStr) ?: 0
    val churchVal = parseEuroCentsOpt(churchStr) ?: 0
    val healthVal = parseEuroCentsOpt(healthStr) ?: 0
    val careVal = parseEuroCentsOpt(careStr) ?: 0
    val pensionVal = parseEuroCentsOpt(pensionStr) ?: 0
    val unemploymentVal = parseEuroCentsOpt(unemploymentStr) ?: 0

    val totalDeductions = (if (showAll || showTax) taxVal else 0) +
            (if (showAll) soliVal + churchVal + healthVal + careVal + unemploymentVal else 0) +
            (if (showPension) pensionVal else 0)

    val netCents = (currentGrossCents - totalDeductions).coerceAtLeast(0)

    val unpaidMinutes = totalMins - parsedPaidMins
    val nextMonthName = yearMonth.plusMonths(1).month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    val carryOutStr = HoursCalculator.formatHm(Math.abs(unpaidMinutes))
    val carryOutColor = when {
        unpaidMinutes > 0 -> MaterialTheme.colorScheme.primary
        unpaidMinutes < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val carryOutSign = if (unpaidMinutes > 0) "+" else if (unpaidMinutes < 0) "-" else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.enter_payslip_data)) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.hours_available_msg, "$totalHoursStr h"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )

                OutlinedTextField(
                    value = paidHoursStr,
                    onValueChange = {
                        paidHoursStr = it
                        val newMins = parseDecimalMinutes(it) ?: totalMins
                        if (!isManualGross) {
                            val newGross = (newMins.toLong() * wageCents / 60L).toInt()
                            grossStr = String.format(Locale.GERMANY, "%.2f", newGross / 100.0)
                        }
                    },
                    label = { Text(stringResource(R.string.paid_hours)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.carry_out_msg, nextMonthName, "$carryOutSign$carryOutStr h"),
                    style = MaterialTheme.typography.bodySmall,
                    color = carryOutColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = grossStr,
                        onValueChange = {
                            isManualGross = true
                            grossStr = it
                        },
                        label = { Text(stringResource(R.string.gross_calculated)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    if (isManualGross) {
                        TextButton(onClick = {
                            isManualGross = false
                            val newGross = (parsedPaidMins.toLong() * wageCents / 60L).toInt()
                            grossStr = String.format(Locale.GERMANY, "%.2f", newGross / 100.0)
                        }) {
                            Text(stringResource(R.string.reset_to_calculated), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                TextButton(
                    onClick = {
                        if (taxStr.isBlank() && (showAll || showTax)) taxStr = String.format(Locale.GERMANY, "%.2f", estimate.wageTaxCents / 100.0)
                        if (soliStr.isBlank() && showAll) soliStr = String.format(Locale.GERMANY, "%.2f", estimate.soliCents / 100.0)
                        if (churchStr.isBlank() && showAll) churchStr = String.format(Locale.GERMANY, "%.2f", estimate.churchTaxCents / 100.0)
                        if (healthStr.isBlank() && showAll) healthStr = String.format(Locale.GERMANY, "%.2f", estimate.healthCents / 100.0)
                        if (careStr.isBlank() && showAll) careStr = String.format(Locale.GERMANY, "%.2f", estimate.careCents / 100.0)
                        if (pensionStr.isBlank() && showPension) pensionStr = String.format(Locale.GERMANY, "%.2f", estimate.pensionCents / 100.0)
                        if (unemploymentStr.isBlank() && showAll) unemploymentStr = String.format(Locale.GERMANY, "%.2f", estimate.unemploymentCents / 100.0)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.fill_empty_lines_estimate))
                }

                if (showAll || showTax) {
                    DeductionField(
                        label = stringResource(R.string.wage_tax),
                        value = taxStr,
                        onValueChange = { taxStr = it }
                    )
                }
                if (showAll) {
                    DeductionField(
                        label = stringResource(R.string.soli_surcharge),
                        value = soliStr,
                        onValueChange = { soliStr = it }
                    )
                    DeductionField(
                        label = stringResource(R.string.church_tax),
                        value = churchStr,
                        onValueChange = { churchStr = it }
                    )
                    DeductionField(
                        label = stringResource(R.string.health_insurance),
                        value = healthStr,
                        onValueChange = { healthStr = it }
                    )
                    DeductionField(
                        label = stringResource(R.string.care_insurance),
                        value = careStr,
                        onValueChange = { careStr = it }
                    )
                }
                if (showPension) {
                    DeductionField(
                        label = stringResource(R.string.pension_insurance),
                        value = pensionStr,
                        onValueChange = { pensionStr = it }
                    )
                }
                if (showAll) {
                    DeductionField(
                        label = stringResource(R.string.unemployment_insurance),
                        value = unemploymentStr,
                        onValueChange = { unemploymentStr = it }
                    )
                }

                if (totalDeductions > currentGrossCents) {
                    Text(
                        stringResource(R.string.deductions_exceed_gross),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.gross), style = MaterialTheme.typography.bodyMedium)
                        Text(PayCalculator.formatEuro(currentGrossCents), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.deductions), style = MaterialTheme.typography.bodyMedium)
                        Text(PayCalculator.formatEuro(totalDeductions), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.net), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text(PayCalculator.formatEuro(netCents), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        stringResource(R.string.net_minus_deductions_caption),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val paidMins = parseDecimalMinutes(paidHoursStr)
                    val g = if (isManualGross) parseEuroCentsOpt(grossStr) else null
                    val t = parseEuroCentsOpt(taxStr)
                    val soli = parseEuroCentsOpt(soliStr)
                    val church = parseEuroCentsOpt(churchStr)
                    val h = parseEuroCentsOpt(healthStr)
                    val c = parseEuroCentsOpt(careStr)
                    val p = parseEuroCentsOpt(pensionStr)
                    val u = parseEuroCentsOpt(unemploymentStr)
                    onSave(paidMins, g, t, soli, church, h, c, p, u)
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun DeductionField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text("0,00", color = MaterialTheme.colorScheme.outline) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}
