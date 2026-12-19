package de.meinestunden.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.meinestunden.app.R
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.DayEntryEntity
import de.meinestunden.app.data.MonthPayslipEntity
import de.meinestunden.app.data.UserProfileEntity
import de.meinestunden.app.logic.HoursCalculator
import de.meinestunden.app.logic.PayCalculator
import de.meinestunden.app.logic.PdfExporter
import de.meinestunden.app.ui.theme.CarryNegativeDark
import de.meinestunden.app.ui.theme.CarryNegativeLight
import de.meinestunden.app.ui.theme.CarryPositiveDark
import de.meinestunden.app.ui.theme.CarryPositiveLight
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun parseTimeMinutes(text: String): Int? {
    val clean = text.trim()
    val parts = if (clean.contains(":")) clean.split(":") else listOf(clean, "0")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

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

    var userProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    LaunchedEffect(Unit) {
        userProfile = db.userProfileDao().get()
    }

    var selectedDateForEntry by remember { mutableStateOf<LocalDate?>(null) }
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
                val label = if (fig.fromPayslip) "From payslip" else "Estimate"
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
                            Text("Hours this month", style = MaterialTheme.typography.bodyMedium)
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
                            Text("Total hours (worked + carry-in)", style = MaterialTheme.typography.bodyMedium)
                            Text("${HoursCalculator.formatHm(fig.totalMinutes)} h", style = MaterialTheme.typography.bodyMedium)
                        }
                        // 4. Paid hours
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val paidStr = if (fig.paidMinutes > 0) "${HoursCalculator.formatHm(fig.paidMinutes)} h" else "0 (not entered)"
                            Text("Paid hours", style = MaterialTheme.typography.bodyMedium)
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
                            Text("Gross: ${PayCalculator.formatEuro(fig.grossCents)} | Ded.: -${PayCalculator.formatEuro(fig.deductionsCents)}", style = MaterialTheme.typography.bodySmall)
                            Text("Net: ${PayCalculator.formatEuro(fig.netCents)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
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
                                        Text("Remove payslip data", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                TextButton(onClick = { showPayslipDialog = true }, contentPadding = PaddingValues(4.dp)) {
                                    Text(if (fig.fromPayslip) "Edit Payslip" else "Enter Payslip")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Tap a date to add or view hours:", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp))

            // Calendar View of the Month
            MonthCalendarView(
                yearMonth = yearMonth,
                entries = entries,
                onDateClick = { date ->
                    val dayEntries = entryMap[date] ?: emptyList()
                    if (dayEntries.isEmpty()) {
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
            onDismiss = { selectedDateForEntry = null },
            onSave = { date, start, end, breakMins, type, credited, planned, note ->
                viewModel.addDayEntry(date, start, end, breakMins, type, credited, planned, note)
                selectedDateForEntry = null
            }
        )
    }

    selectedDateForDetail?.let { date ->
        val dayEntries = entryMap[date] ?: emptyList()
        DayDetailDialog(
            date = date,
            entries = dayEntries,
            onDismiss = { selectedDateForDetail = null },
            onEdit = { entry ->
                viewModel.deleteDayEntry(entry)
                selectedDateForEntry = date
                selectedDateForDetail = null
            },
            onDelete = { entry ->
                viewModel.deleteDayEntry(entry)
            },
            onAddAnother = {
                selectedDateForDetail = null
                selectedDateForEntry = date
            }
        )
    }

    if (showPdfDialog && figures != null) {
        AlertDialog(
            onDismissRequest = { showPdfDialog = false },
            title = { Text("Export PDF Summary") },
            text = { Text("Choose the type of summary PDF to generate:") },
            confirmButton = {
                TextButton(onClick = {
                    showPdfDialog = false
                    job?.let { j ->
                        val file = PdfExporter.generateShortPdf(context, j, yearMonth, entries, figures!!, userProfile?.userName, userProfile?.taxClass ?: 1)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Simple PDF Summary"))
                    }
                }) { Text("Simple Summary") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPdfDialog = false
                    job?.let { j ->
                        val file = PdfExporter.generateExtensivePdf(context, j, yearMonth, entries, wages, figures!!, userProfile?.userName, userProfile?.taxClass ?: 1)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Advanced PDF Summary"))
                    }
                }) { Text("Advanced Summary") }
            }
        )
    }

    if (showPayslipDialog) {
        EditPayslipDialog(
            payslip = payslip,
            onDismiss = { showPayslipDialog = false },
            onSave = { paidMins, gross, tax, soli, church, health, care, pension, unemployment, net ->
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
                    unemployment = unemployment,
                    net = net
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

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                Text(day, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        // Grid of days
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
                        val totalMinutes = dayEntries.sumOf { HoursCalculator.entryMinutes(it) }
                        val hasHours = totalMinutes > 0

                        Card(
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { onDateClick(date) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (hasHours) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(2.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (hasHours) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasHours) {
                                    Text(
                                        text = HoursCalculator.formatHm(totalMinutes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.size(44.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDetailDialog(
    date: LocalDate,
    entries: List<DayEntryEntity>,
    onDismiss: () -> Unit,
    onEdit: (DayEntryEntity) -> Unit,
    onDelete: (DayEntryEntity) -> Unit,
    onAddAnother: () -> Unit
) {
    var entryToDelete by remember { mutableStateOf<DayEntryEntity?>(null) }
    var entryToEdit by remember { mutableStateOf<DayEntryEntity?>(null) }
    val formattedDate = date.format(DateTimeFormatter.ofPattern("EEE, dd.MM.yyyy", Locale.ENGLISH))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hours for $formattedDate") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (entries.isEmpty()) {
                    Text("No shifts recorded for this day.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    entries.forEach { entry ->
                        val startStr = entry.startMinute?.let { HoursCalculator.formatHm(it) } ?: "-"
                        val endStr = entry.endMinute?.let { HoursCalculator.formatHm(it) } ?: "-"
                        val worked = HoursCalculator.entryMinutes(entry)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Start: $startStr | End: $endStr", style = MaterialTheme.typography.bodyMedium)
                                Text("Break: ${entry.breakMinutes}m | Worked: ${HoursCalculator.formatHm(worked)} h", style = MaterialTheme.typography.bodySmall)
                                if (entry.planned) Text("Planned shift", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                if (!entry.note.isNullOrBlank()) Text("Note: ${entry.note}", style = MaterialTheme.typography.bodySmall)

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { entryToEdit = entry }) {
                                        Text("Edit")
                                    }
                                    TextButton(onClick = { entryToDelete = entry }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onAddAnother) {
                    Text("Add another shift")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )

    entryToDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            title = { Text("Delete the hours for $formattedDate?") },
            text = { Text("Delete the hours for $formattedDate?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(entry)
                        entryToDelete = null
                        if (entries.size <= 1) onDismiss()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) { Text("Cancel") }
            }
        )
    }

    entryToEdit?.let { entry ->
        EditEntryDialog(
            entry = entry,
            onDismiss = { entryToEdit = null },
            onSave = { updatedEntry ->
                onEdit(updatedEntry)
                entryToEdit = null
                onDismiss()
            }
        )
    }
}

@Composable
private fun AddEntryDialog(
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (LocalDate, Int?, Int?, Int, String, Int?, Boolean, String?) -> Unit
) {
    var startStr by remember { mutableStateOf("09:00") }
    var endStr by remember { mutableStateOf("17:00") }
    var breakStr by remember { mutableStateOf("0") }
    var planned by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val start = parseTimeMinutes(startStr)
    val end = parseTimeMinutes(endStr)
    val breakMins = breakStr.toIntOrNull() ?: 0
    val valid = start != null && end != null

    val formattedTitleDate = defaultDate.format(DateTimeFormatter.ofPattern("EEE, dd.MM.yyyy", Locale.ENGLISH))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add hours for $formattedTitleDate") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = startStr,
                    onValueChange = { startStr = it },
                    label = { Text("Start time (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endStr,
                    onValueChange = { endStr = it },
                    label = { Text("End time (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = breakStr,
                    onValueChange = { breakStr = it },
                    label = { Text("Break in minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Planned shift", modifier = Modifier.weight(1f))
                    Switch(checked = planned, onCheckedChange = { planned = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(defaultDate, start, end, breakMins, "WORK", null, planned, note.ifBlank { null })
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditEntryDialog(
    entry: DayEntryEntity,
    onDismiss: () -> Unit,
    onSave: (DayEntryEntity) -> Unit
) {
    var startStr by remember { mutableStateOf(entry.startMinute?.let { HoursCalculator.formatHm(it) } ?: "09:00") }
    var endStr by remember { mutableStateOf(entry.endMinute?.let { HoursCalculator.formatHm(it) } ?: "17:00") }
    var breakStr by remember { mutableStateOf(entry.breakMinutes.toString()) }
    var planned by remember { mutableStateOf(entry.planned) }
    var note by remember { mutableStateOf(entry.note ?: "") }

    val start = parseTimeMinutes(startStr)
    val end = parseTimeMinutes(endStr)
    val breakMins = breakStr.toIntOrNull() ?: 0
    val valid = start != null && end != null

    val date = LocalDate.ofEpochDay(entry.date)
    val formattedDate = date.format(DateTimeFormatter.ofPattern("EEE, dd.MM.yyyy", Locale.ENGLISH))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit hours for $formattedDate") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = startStr,
                    onValueChange = { startStr = it },
                    label = { Text("Start time (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endStr,
                    onValueChange = { endStr = it },
                    label = { Text("End time (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = breakStr,
                    onValueChange = { breakStr = it },
                    label = { Text("Break in minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Planned shift", modifier = Modifier.weight(1f))
                    Switch(checked = planned, onCheckedChange = { planned = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (start != null && end != null) {
                        onSave(
                            entry.copy(
                                startMinute = start,
                                endMinute = end,
                                breakMinutes = breakMins,
                                planned = planned,
                                confirmed = !planned,
                                note = note.ifBlank { null }
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditPayslipDialog(
    payslip: MonthPayslipEntity?,
    onDismiss: () -> Unit,
    onSave: (Int?, Int?, Int?, Int?, Int?, Int?, Int?, Int?, Int?, Int?) -> Unit
) {
    var paidHoursStr by remember { mutableStateOf(payslip?.paidMinutes?.let { HoursCalculator.formatDecimal(it) } ?: "") }
    var grossStr by remember { mutableStateOf(payslip?.grossCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var taxStr by remember { mutableStateOf(payslip?.wageTaxCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var soliStr by remember { mutableStateOf(payslip?.soliCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var churchStr by remember { mutableStateOf(payslip?.churchTaxCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var healthStr by remember { mutableStateOf(payslip?.healthCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var careStr by remember { mutableStateOf(payslip?.careCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var pensionStr by remember { mutableStateOf(payslip?.pensionCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var unemploymentStr by remember { mutableStateOf(payslip?.unemploymentCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }
    var netStr by remember { mutableStateOf(payslip?.netCents?.let { String.format(Locale.GERMANY, "%.2f", it / 100.0) } ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter Payslip Data") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = paidHoursStr,
                    onValueChange = { paidHoursStr = it },
                    label = { Text("Paid hours (optional, decimal)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = grossStr,
                    onValueChange = { grossStr = it },
                    label = { Text("Gross (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = taxStr,
                    onValueChange = { taxStr = it },
                    label = { Text("Wage Tax (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = soliStr,
                    onValueChange = { soliStr = it },
                    label = { Text("Solidarity Surcharge (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = churchStr,
                    onValueChange = { churchStr = it },
                    label = { Text("Church Tax (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = healthStr,
                    onValueChange = { healthStr = it },
                    label = { Text("Health Insurance (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = careStr,
                    onValueChange = { careStr = it },
                    label = { Text("Care Insurance (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pensionStr,
                    onValueChange = { pensionStr = it },
                    label = { Text("Pension Insurance (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unemploymentStr,
                    onValueChange = { unemploymentStr = it },
                    label = { Text("Unemployment Ins. (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = netStr,
                    onValueChange = { netStr = it },
                    label = { Text("Net (€, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val paidMins = parseDecimalMinutes(paidHoursStr)
                    val g = parseEuroCentsOpt(grossStr)
                    val t = parseEuroCentsOpt(taxStr)
                    val soli = parseEuroCentsOpt(soliStr)
                    val church = parseEuroCentsOpt(churchStr)
                    val h = parseEuroCentsOpt(healthStr)
                    val c = parseEuroCentsOpt(careStr)
                    val p = parseEuroCentsOpt(pensionStr)
                    val u = parseEuroCentsOpt(unemploymentStr)
                    val n = parseEuroCentsOpt(netStr)
                    onSave(paidMins, g, t, soli, church, h, c, p, u, n)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
