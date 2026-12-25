package de.meinestunden.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.documentfile.provider.DocumentFile
import de.meinestunden.app.R
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.BackupFrequency
import de.meinestunden.app.data.BackupManager
import de.meinestunden.app.data.BackupWorker
import de.meinestunden.app.data.CustomShiftEntity
import de.meinestunden.app.data.JobEntity
import de.meinestunden.app.data.UserProfileEntity
import de.meinestunden.app.data.UserSettings
import de.meinestunden.app.data.UserSettingsRepository
import de.meinestunden.app.data.WageEntity
import de.meinestunden.app.logic.HoursCalculator
import de.meinestunden.app.logic.PayCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val JOB_TYPES = listOf(
    "FULL_TIME" to "Full-time",
    "PART_TIME" to "Part-time",
    "MINI_JOB" to "Mini job",
    "STUDENT" to "Student job"
)

val ROMAN_NUMERALS = listOf("I", "II", "III", "IV", "V", "VI")

fun jobTypeLabel(key: String): String = JOB_TYPES.firstOrNull { it.first == key }?.second ?: key

/** "13,90" or "13.90" -> 1390 cents, or null if invalid. */
fun parseWageCents(text: String): Int? {
    val value = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return Math.round(value * 100).toInt()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel, onJobClick: (Long) -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val jobsWithFigures by viewModel.jobsWithFigures.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()

    var userProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var showInitialSetup by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val p = db.userProfileDao().get()
        userProfile = p
        if (p == null) {
            showInitialSetup = true
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var jobToEdit by remember { mutableStateOf<JobEntity?>(null) }
    var jobToDelete by remember { mutableStateOf<JobEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    BrandLogo(height = 36.dp)
                },
                actions = {
                    IconButton(onClick = { showSettingsScreen = true }) {
                        Text("⚙", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.add_employer))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            if (jobsWithFigures.isEmpty() && !showArchived) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.no_employers_yet), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.tap_add_employer_start), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(jobsWithFigures, key = { it.job.id }) { item ->
                        val job = item.job
                        val figures = item.figures
                        val hoursStr = figures?.let { HoursCalculator.formatHm(it.hoursMinutes) } ?: "0:00"
                        val netStr = figures?.let { PayCalculator.formatEuro(it.netCents) } ?: "0,00 €"
                        val label = if (figures?.fromPayslip == true) stringResource(R.string.from_payslip) else stringResource(R.string.estimate)

                        var menuExpanded by remember { mutableStateOf(false) }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJobClick(job.id) },
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(job.name, style = MaterialTheme.typography.titleMedium)
                                        Text(jobTypeLabel(job.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Box {
                                        IconButton(onClick = { menuExpanded = true }) {
                                            Text("⋮", style = MaterialTheme.typography.titleLarge)
                                        }
                                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.edit)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    jobToEdit = job
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (job.archived) stringResource(R.string.unarchive) else stringResource(R.string.archive)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    viewModel.archiveJob(job, !job.archived)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    menuExpanded = false
                                                    jobToDelete = job
                                                }
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${stringResource(R.string.this_month)}: $hoursStr h", style = MaterialTheme.typography.bodyMedium)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${stringResource(R.string.net)}: $netStr", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Show archived switch at the bottom
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.show_archived), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = showArchived, onCheckedChange = { viewModel.setShowArchived(it) })
            }
        }
    }

    if (showInitialSetup) {
        InitialSetupDialog(
            onSave = { name, dob, taxClass ->
                CoroutineScope(Dispatchers.IO).launch {
                    db.userProfileDao().upsert(
                        UserProfileEntity(
                            userName = name.trim(),
                            dateOfBirth = dob.trim(),
                            taxClass = taxClass
                        )
                    )
                    userProfile = db.userProfileDao().get()
                    showInitialSetup = false
                }
            }
        )
    }

    if (showAddDialog) {
        AddJobDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, type, cents, state, isMain ->
                viewModel.addJob(name, type, cents, state, isMain)
                showAddDialog = false
            }
        )
    }

    if (showSettingsScreen) {
        FullSettingsScreen(onDismiss = { showSettingsScreen = false })
    }

    jobToEdit?.let { job ->
        EditJobDialog(
            job = job,
            viewModel = viewModel,
            onDismiss = { jobToEdit = null }
        )
    }

    jobToDelete?.let { job ->
        AlertDialog(
            onDismissRequest = { jobToDelete = null },
            title = { Text(stringResource(R.string.delete_employer_confirm, job.name)) },
            text = { Text(stringResource(R.string.delete_employer_confirm, job.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteJob(job)
                        jobToDelete = null
                    }
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { jobToDelete = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun InitialSetupDialog(onSave: (String, String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dobDate by remember { mutableStateOf<LocalDate?>(null) }
    var taxClass by remember { mutableStateOf(1) }
    var showWheelDialog by remember { mutableStateOf(false) }

    val dobStr = dobDate?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) ?: ""
    val dbIsoStr = dobDate?.toString() ?: ""

    val valid = name.isNotBlank() && dbIsoStr.isNotBlank()

    AlertDialog(
        onDismissRequest = {}, // Non-dismissible
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                BrandLogo(height = 40.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.welcome_title))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.welcome_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.your_name_employee)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showWheelDialog = true }
                ) {
                    OutlinedTextField(
                        value = dobStr,
                        onValueChange = {},
                        label = { Text(stringResource(R.string.date_of_birth)) },
                        singleLine = true,
                        readOnly = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(stringResource(R.string.tax_class), style = MaterialTheme.typography.labelLarge)
                val rows = ROMAN_NUMERALS.chunked(3)
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { roman ->
                            val tc = ROMAN_NUMERALS.indexOf(roman) + 1
                            val isSelected = taxClass == tc
                            FilterChip(
                                selected = isSelected,
                                onClick = { taxClass = tc },
                                label = { Text(roman, modifier = Modifier.padding(horizontal = 8.dp)) },
                                modifier = Modifier.defaultMinSize(minWidth = 56.dp).weight(1f)
                            )
                        }
                    }
                }
                Text(stringResource(R.string.tax_class_helper), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(name, dbIsoStr, taxClass)
                }
            ) { Text(stringResource(R.string.save_continue)) }
        }
    )

    if (showWheelDialog) {
        DateWheelDialog(
            initialDate = dobDate,
            onConfirm = { date ->
                dobDate = date
                showWheelDialog = false
            },
            onDismiss = { showWheelDialog = false }
        )
    }
}

// -------------------------------------------------------------------------
// RESTRUCTURED SETTINGS (Full-screen grouped list + 7 dedicated sub-screens)
// -------------------------------------------------------------------------

sealed class SettingsRoute {
    object Main : SettingsRoute()
    object PersonalData : SettingsRoute()
    object BackupRestore : SettingsRoute()
    object Privacy : SettingsRoute()
    object Language : SettingsRoute()
    object About : SettingsRoute()
    object Help : SettingsRoute()
    object Contact : SettingsRoute()
    object CustomShifts : SettingsRoute()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullSettingsScreen(onDismiss: () -> Unit) {
    var route by remember { mutableStateOf<SettingsRoute>(SettingsRoute.Main) }

    BackHandler {
        if (route != SettingsRoute.Main) {
            route = SettingsRoute.Main
        } else {
            onDismiss()
        }
    }

    when (route) {
        SettingsRoute.Main -> SettingsMainList(
            onNavigate = { route = it },
            onBack = onDismiss
        )
        SettingsRoute.PersonalData -> PersonalDataScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.BackupRestore -> BackupRestoreScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.Privacy -> PrivacyScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.Language -> LanguageScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.About -> AboutScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.Help -> HelpScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.Contact -> ContactScreen(onBack = { route = SettingsRoute.Main })
        SettingsRoute.CustomShifts -> CustomShiftsScreen(onBack = { route = SettingsRoute.Main })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainList(onNavigate: (SettingsRoute) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val settingsRepo = remember { UserSettingsRepository(context) }
    val settings by settingsRepo.settingsFlow.collectAsState(initial = UserSettings())

    var lastBackupText by remember { mutableStateOf("") }
    val noBackupText = stringResource(R.string.no_backup_yet)
    val lastBackupPrefix = stringResource(R.string.last_backup_prefix)
    LaunchedEffect(settings.backupUri) {
        if (settings.backupUri != null) {
            withContext(Dispatchers.IO) {
                val list = BackupManager.listBackups(context, settings.backupUri!!.toUri())
                if (list.isNotEmpty()) {
                    val b = list.first()
                    val dateStr = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(Instant.ofEpochMilli(b.lastModified).atZone(ZoneId.systemDefault()))
                    lastBackupText = "$lastBackupPrefix $dateStr"
                } else {
                    lastBackupText = noBackupText
                }
            }
        } else {
            lastBackupText = noBackupText
        }
    }

    val currentLangLabel = when {
        AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("de") -> "Deutsch"
        AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en") -> "English"
        else -> stringResource(R.string.system_default)
    }

    val packageInfo = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (e: Exception) {
            null
        }
    }
    val versionName = packageInfo?.versionName ?: "1.1.0"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // PROFILE SECTION
            SettingsSectionHeader(text = stringResource(R.string.section_profile))
            SettingsRow(
                icon = Icons.Default.Person,
                title = stringResource(R.string.row_personal_data),
                subtitle = stringResource(R.string.row_personal_data_sub),
                onClick = { onNavigate(SettingsRoute.PersonalData) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // DATA SECTION
            SettingsSectionHeader(text = stringResource(R.string.section_data))
            SettingsRow(
                icon = painterResource(R.drawable.ic_backup_settings),
                title = stringResource(R.string.row_backup_restore),
                subtitle = lastBackupText,
                onClick = { onNavigate(SettingsRoute.BackupRestore) }
            )
            SettingsRow(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.row_privacy),
                subtitle = stringResource(R.string.row_privacy_sub),
                onClick = { onNavigate(SettingsRoute.Privacy) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // APP SECTION
            SettingsSectionHeader(text = stringResource(R.string.section_app))
            val customShiftsState by db.customShiftDao().observeAll().collectAsState(initial = emptyList())
            val customShiftsCountSub = when {
                customShiftsState.isEmpty() -> stringResource(R.string.row_custom_shifts_sub_empty)
                customShiftsState.size == 1 -> stringResource(R.string.row_custom_shifts_sub_count_one)
                else -> stringResource(R.string.row_custom_shifts_sub_count, customShiftsState.size)
            }
            SettingsRow(
                icon = painterResource(R.drawable.ic_clock),
                title = stringResource(R.string.row_custom_shifts),
                subtitle = customShiftsCountSub,
                onClick = { onNavigate(SettingsRoute.CustomShifts) }
            )
            SettingsRow(
                icon = painterResource(R.drawable.ic_globe),
                title = stringResource(R.string.row_language),
                subtitle = currentLangLabel,
                onClick = { onNavigate(SettingsRoute.Language) }
            )
            SettingsRow(
                icon = Icons.Default.Info,
                title = stringResource(R.string.row_about),
                subtitle = "Version $versionName",
                onClick = { onNavigate(SettingsRoute.About) }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // SUPPORT SECTION
            SettingsSectionHeader(text = stringResource(R.string.section_support))
            SettingsRow(
                icon = painterResource(R.drawable.ic_help),
                title = stringResource(R.string.row_help),
                subtitle = stringResource(R.string.row_help_sub),
                onClick = { onNavigate(SettingsRoute.Help) }
            )
            SettingsRow(
                icon = Icons.Default.Email,
                title = stringResource(R.string.row_contact),
                subtitle = stringResource(R.string.row_contact_sub),
                onClick = { onNavigate(SettingsRoute.Contact) }
            )
        }
    }
}

@Composable
fun SettingsSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
fun SettingsRow(
    icon: Any,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (icon) {
            is androidx.compose.ui.graphics.vector.ImageVector -> {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            is androidx.compose.ui.graphics.painter.Painter -> {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.outline)
    }
}

// -------------------------------------------------------------------------
// 7 SUB-SCREENS
// -------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalDataScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val savedStr = stringResource(R.string.saved)

    var userProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var dobInput by remember { mutableStateOf("") }
    var taxClassInput by remember { mutableStateOf(1) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val p = db.userProfileDao().get()
        userProfile = p
        if (p != null) {
            nameInput = p.userName
            dobInput = p.dateOfBirth
            taxClassInput = p.taxClass
        }
    }

    val isChanged = userProfile != null && userProfile!!.taxClass != taxClassInput

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_personal_data)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { },
                label = { Text(stringResource(R.string.your_name_employee)) },
                singleLine = true,
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = dobInput,
                onValueChange = { },
                label = { Text(stringResource(R.string.date_of_birth)) },
                singleLine = true,
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.locked_profile_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

            Text(stringResource(R.string.tax_class), style = MaterialTheme.typography.labelLarge)
            val rows = ROMAN_NUMERALS.chunked(3)
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { roman ->
                        val tc = ROMAN_NUMERALS.indexOf(roman) + 1
                        val isSelected = taxClassInput == tc
                        FilterChip(
                            selected = isSelected,
                            onClick = { taxClassInput = tc },
                            label = { Text(roman, modifier = Modifier.padding(horizontal = 8.dp)) },
                            modifier = Modifier.defaultMinSize(minWidth = 56.dp).weight(1f)
                        )
                    }
                }
            }
            Text(stringResource(R.string.tax_class_helper), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        if (userProfile != null) {
                            CoroutineScope(Dispatchers.IO).launch {
                                db.userProfileDao().upsert(
                                    userProfile!!.copy(taxClass = taxClassInput)
                                )
                                userProfile = db.userProfileDao().get()
                                statusMessage = savedStr
                            }
                        }
                    },
                    enabled = isChanged,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.save))
                }
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.delete_profile), color = MaterialTheme.colorScheme.error)
                }
            }

            statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_profile)) },
            text = { Text("Delete profile? All personal profile data will be removed and you can re-enter from the start.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        CoroutineScope(Dispatchers.IO).launch {
                            db.userProfileDao().delete()
                            userProfile = null
                            nameInput = ""
                            dobInput = ""
                            taxClassInput = 1
                            statusMessage = "Profile deleted"
                        }
                    }
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val settingsRepo = remember { UserSettingsRepository(context) }
    val settings by settingsRepo.settingsFlow.collectAsState(initial = UserSettings())

    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }
    var availableBackups by remember { mutableStateOf<List<BackupManager.BackupInfo>>(emptyList()) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings.backupUri) {
        if (settings.backupUri != null) {
            withContext(Dispatchers.IO) {
                availableBackups = BackupManager.listBackups(context, settings.backupUri!!.toUri())
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val targetDir = DocumentFile.fromTreeUri(context, uri)
                if (targetDir == null || !targetDir.canWrite()) {
                    Toast.makeText(context, "This folder cannot be used. Please choose or create a subfolder.", Toast.LENGTH_LONG).show()
                } else {
                    CoroutineScope(Dispatchers.IO).launch {
                        settingsRepo.saveBackupUri(uri.toString())
                        BackupWorker.schedule(context, settings.backupFrequency)
                        availableBackups = BackupManager.listBackups(context, uri)
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Could not persist permissions for this folder.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreConfirm = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_backup_restore)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.backup_frequency), style = MaterialTheme.typography.titleSmall)
            BackupFrequency.entries.forEach { freq ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        CoroutineScope(Dispatchers.IO).launch {
                            settingsRepo.saveBackupFrequency(freq)
                            BackupWorker.schedule(context, freq)
                        }
                    }
                ) {
                    RadioButton(
                        selected = settings.backupFrequency == freq,
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepo.saveBackupFrequency(freq)
                                BackupWorker.schedule(context, freq)
                            }
                        }
                    )
                    Text(freq.label)
                }
            }

            Text(stringResource(R.string.backup_folder), style = MaterialTheme.typography.titleSmall)
            val folderName = settings.backupUri?.let { uriStr ->
                DocumentFile.fromTreeUri(context, uriStr.toUri())?.name ?: uriStr
            } ?: stringResource(R.string.no_folder_selected)
            Text(
                text = stringResource(R.string.folder_selected, folderName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
            TextButton(onClick = { folderPickerLauncher.launch(null) }) {
                Text(stringResource(R.string.choose_backup_folder))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        val uriStr = settings.backupUri
                        if (uriStr == null) {
                            backupStatusMessage = "Choose a backup folder first."
                        } else {
                            isBackingUp = true
                            backupStatusMessage = null
                            CoroutineScope(Dispatchers.IO).launch {
                                val profile = db.userProfileDao().get()
                                val profileJson = if (profile != null) {
                                    JSONObject().apply {
                                        put("user_name", profile.userName)
                                        put("date_of_birth", profile.dateOfBirth)
                                        put("tax_class", profile.taxClass)
                                    }.toString()
                                } else null
                                val result = BackupManager.performBackup(context, uriStr.toUri(), profileJson)
                                isBackingUp = false
                                if (result.isSuccess) {
                                    val file = result.getOrNull()
                                    backupStatusMessage = "Backup saved: ${file?.name} (${file?.length()?.div(1024)} KB)"
                                    availableBackups = BackupManager.listBackups(context, uriStr.toUri())
                                } else {
                                    backupStatusMessage = "${result.exceptionOrNull()?.message}"
                                }
                            }
                        }
                    },
                    enabled = !isBackingUp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isBackingUp) stringResource(R.string.backing_up) else stringResource(R.string.back_up_now))
                }

                TextButton(
                    onClick = {
                        CoroutineScope(Dispatchers.IO).launch {
                            val profile = db.userProfileDao().get()
                            val profileJson = if (profile != null) {
                                JSONObject().apply {
                                    put("user_name", profile.userName)
                                    put("date_of_birth", profile.dateOfBirth)
                                    put("tax_class", profile.taxClass)
                                }.toString()
                            } else null
                            val result = BackupManager.performBackup(context, context.cacheDir.toUri(), profileJson)
                            if (result.isSuccess) {
                                val file = result.getOrNull()
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/octet-stream"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Backup"))
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.share_backup))
                }
            }

            backupStatusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = if (msg.startsWith("Backup saved")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }

            Text(stringResource(R.string.available_backups), style = MaterialTheme.typography.titleSmall)
            if (availableBackups.isEmpty()) {
                Text(stringResource(R.string.no_backups_found), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            } else {
                availableBackups.take(5).forEach { b ->
                    val dateStr = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(Instant.ofEpochMilli(b.lastModified).atZone(ZoneId.systemDefault()))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(b.name, style = MaterialTheme.typography.bodySmall)
                            Text("$dateStr (${b.sizeBytes / 1024} KB)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        TextButton(onClick = {
                            pendingRestoreUri = b.uri
                            showRestoreConfirm = true
                        }) {
                            Text(stringResource(R.string.restore))
                        }
                    }
                }
            }

            Text(stringResource(R.string.restore_data), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            TextButton(onClick = { restoreFileLauncher.launch(arrayOf("*/*")) }) {
                Text(stringResource(R.string.restore_from_file))
            }
        }
    }

    if (showRestoreConfirm && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirm = false
                        val uri = pendingRestoreUri
                        if (uri != null) {
                            val success = BackupManager.restoreBackup(context, uri)
                            if (success) {
                                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                }
                                if (intent != null) {
                                    context.startActivity(intent)
                                    Runtime.getRuntime().exit(0)
                                } else {
                                    (context as? android.app.Activity)?.recreate()
                                }
                            } else {
                                Toast.makeText(context, "Restore failed. File may be corrupt or invalid.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text(stringResource(R.string.restore), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_privacy)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodyLarge)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.app_lock_coming_soon), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                Switch(checked = false, onCheckedChange = {}, enabled = false)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settingsRepo = remember { UserSettingsRepository(context) }
    val settings by settingsRepo.settingsFlow.collectAsState(initial = UserSettings())

    var selectedTag by remember(settings.language) {
        mutableStateOf(settings.language)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_language)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val options = listOf(
                "" to stringResource(R.string.system_default),
                "de" to "Deutsch",
                "en" to "English"
            )
            options.forEach { (tag, label) ->
                val isSelected = selectedTag == tag
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedTag = tag
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepo.saveLanguage(tag)
                            }
                            (context as? android.app.Activity)?.recreate()
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = {
                            selectedTag = tag
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                            CoroutineScope(Dispatchers.IO).launch {
                                settingsRepo.saveLanguage(tag)
                            }
                            (context as? android.app.Activity)?.recreate()
                        }
                    )
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val packageInfo = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (e: Exception) {
            null
        }
    }
    val versionName = packageInfo?.versionName ?: "1.1.0"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_about)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text("Version $versionName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            Text(stringResource(R.string.made_with_ai), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_help)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(stringResource(R.string.help_placeholder), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.row_contact)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Text(stringResource(R.string.contact_placeholder), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun EditJobDialog(
    job: JobEntity,
    viewModel: HomeViewModel,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(job.name) }
    var type by remember { mutableStateOf(job.type) }
    var state by remember { mutableStateOf(job.federalState) }
    var isMain by remember { mutableStateOf(job.isMainJob) }
    var contractHours by remember { mutableStateOf(job.weeklyContractHours?.toString() ?: "") }
    var daysPerWeek by remember { mutableStateOf(job.workingDaysPerWeek.toString()) }
    var openingBalance by remember { mutableStateOf(job.openingBalanceMinutes.toString()) }

    var miniJobOptOut by remember { mutableStateOf(job.miniJobPensionOptOut) }
    var miniJobFlatTax by remember { mutableStateOf(job.miniJobEmployerFlatTax) }
    var student20h by remember { mutableStateOf(job.studentWithin20Hours) }

    var wages by remember { mutableStateOf<List<WageEntity>>(emptyList()) }
    var newWageDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var newWageAmount by remember { mutableStateOf("") }

    LaunchedEffect(job.id) {
        wages = viewModel.getWagesForJob(job.id)
    }

    val typeChanged = type != job.type
    val valid = name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_employer)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.employer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.type), style = MaterialTheme.typography.labelLarge)
                JOB_TYPES.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == key, onClick = { type = key })
                        Text(label)
                    }
                }
                if (typeChanged) {
                    Text(stringResource(R.string.type_change_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                if (type == "MINI_JOB") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.opt_out_pension), modifier = Modifier.weight(1f))
                        Switch(checked = miniJobOptOut, onCheckedChange = { miniJobOptOut = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.employer_pays_flat_tax), modifier = Modifier.weight(1f))
                        Switch(checked = miniJobFlatTax, onCheckedChange = { miniJobFlatTax = it })
                    }
                }
                if (type == "STUDENT") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.student_20h_limit), modifier = Modifier.weight(1f))
                        Switch(checked = student20h, onCheckedChange = { student20h = it })
                    }
                }

                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text(stringResource(R.string.federal_state)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.main_job), modifier = Modifier.weight(1f))
                    Switch(checked = isMain, onCheckedChange = { isMain = it })
                }
                OutlinedTextField(
                    value = contractHours,
                    onValueChange = { contractHours = it },
                    label = { Text(stringResource(R.string.weekly_contract_hours)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysPerWeek,
                    onValueChange = { daysPerWeek = it },
                    label = { Text(stringResource(R.string.working_days_per_week)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingBalance,
                    onValueChange = { openingBalance = it },
                    label = { Text(stringResource(R.string.opening_balance_minutes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(stringResource(R.string.wage_history), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                wages.forEach { w ->
                    val dateStr = LocalDate.ofEpochDay(w.validFrom).toString()
                    val euroStr = PayCalculator.formatEuro(w.hourlyWageCents)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("From $dateStr: $euroStr", style = MaterialTheme.typography.bodyMedium)
                        if (wages.size > 1) {
                            TextButton(onClick = {
                                viewModel.deleteWage(w)
                                CoroutineScope(Dispatchers.Main).launch {
                                    wages = viewModel.getWagesForJob(job.id)
                                }
                            }) {
                                Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newWageDate,
                        onValueChange = { newWageDate = it },
                        label = { Text(stringResource(R.string.valid_from_date)) },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newWageAmount,
                        onValueChange = { newWageAmount = it },
                        label = { Text(stringResource(R.string.wage_eur)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                TextButton(
                    onClick = {
                        val parsedDate = runCatching { LocalDate.parse(newWageDate) }.getOrNull()
                        val parsedCents = parseWageCents(newWageAmount)
                        if (parsedDate != null && parsedCents != null) {
                            viewModel.addWage(job.id, parsedDate, parsedCents)
                            newWageAmount = ""
                            CoroutineScope(Dispatchers.Main).launch {
                                wages = viewModel.getWagesForJob(job.id)
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.add_wage_entry))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val cHours = contractHours.toDoubleOrNull()
                    val dWeek = daysPerWeek.toIntOrNull() ?: 5
                    val opBal = openingBalance.toIntOrNull() ?: 0
                    viewModel.updateJob(
                        job = job,
                        name = name,
                        type = type,
                        federalState = state,
                        isMainJob = isMain,
                        weeklyContractHours = cHours,
                        workingDaysPerWeek = dWeek,
                        openingBalanceMinutes = opBal,
                        miniJobPensionOptOut = miniJobOptOut,
                        miniJobEmployerFlatTax = miniJobFlatTax,
                        studentWithin20Hours = student20h
                    )
                    onDismiss()
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun AddJobDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("FULL_TIME") }
    var wage by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("NRW") }
    var isMain by remember { mutableStateOf(true) }

    val cents = if (wage.isBlank()) 1390 else (parseWageCents(wage) ?: 1390)
    val valid = name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_employer)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.employer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.type), style = MaterialTheme.typography.labelLarge)
                JOB_TYPES.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == key, onClick = { type = key })
                        Text(label)
                    }
                }
                OutlinedTextField(
                    value = wage,
                    onValueChange = { wage = it },
                    label = { Text(stringResource(R.string.hourly_wage_prompt)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text(stringResource(R.string.federal_state)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.main_job), modifier = Modifier.weight(1f))
                    Switch(checked = isMain, onCheckedChange = { isMain = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(name, type, cents, state, isMain) }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomShiftsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val shifts by db.customShiftDao().observeAll().collectAsState(initial = emptyList())
    val coroutineScope = rememberCoroutineScope()

    var showAddEditDialog by remember { mutableStateOf(false) }
    var shiftToEdit by remember { mutableStateOf<CustomShiftEntity?>(null) }
    var shiftToDelete by remember { mutableStateOf<CustomShiftEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.custom_shifts_screen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            val maxReached = shifts.size >= 20
            Column(horizontalAlignment = Alignment.End) {
                if (maxReached) {
                    Text(
                        stringResource(R.string.max_shifts_reached),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                FloatingActionButton(
                    onClick = {
                        if (!maxReached) {
                            shiftToEdit = null
                            showAddEditDialog = true
                        }
                    },
                    containerColor = if (maxReached) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_custom_shift))
                }
            }
        }
    ) { padding ->
        if (shifts.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.no_custom_shifts_yet),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shifts) { shift ->
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shift.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val startStr = HoursCalculator.formatHm(shift.startMinute)
                                val endStr = HoursCalculator.formatHm(shift.endMinute)
                                val summaryText = if (shift.breakMinutes > 0) {
                                    stringResource(R.string.shift_summary_format, startStr, endStr, shift.breakMinutes)
                                } else {
                                    stringResource(R.string.shift_summary_format_no_break, startStr, endStr)
                                }
                                Text(
                                    text = summaryText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = {
                                    shiftToEdit = shift
                                    showAddEditDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = {
                                    shiftToDelete = shift
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        CustomShiftDialog(
            shiftToEdit = shiftToEdit,
            onDismiss = { showAddEditDialog = false },
            onSave = { name, startMin, endMin, breakMins ->
                coroutineScope.launch(Dispatchers.IO) {
                    val dao = db.customShiftDao()
                    val existing = dao.getAll()
                    if (shiftToEdit == null) {
                        val newSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
                        dao.insert(
                            CustomShiftEntity(
                                name = name,
                                startMinute = startMin,
                                endMinute = endMin,
                                breakMinutes = breakMins,
                                sortOrder = newSortOrder
                            )
                        )
                    } else {
                        dao.update(
                            shiftToEdit!!.copy(
                                name = name,
                                startMinute = startMin,
                                endMinute = endMin,
                                breakMinutes = breakMins
                            )
                        )
                    }
                }
                showAddEditDialog = false
            }
        )
    }

    shiftToDelete?.let { shift ->
        AlertDialog(
            onDismissRequest = { shiftToDelete = null },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.delete_shift_confirm, shift.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = shift
                        shiftToDelete = null
                        coroutineScope.launch(Dispatchers.IO) {
                            db.customShiftDao().delete(s)
                        }
                    }
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { shiftToDelete = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomShiftDialog(
    shiftToEdit: CustomShiftEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Int) -> Unit
) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }

    var name by remember { mutableStateOf(shiftToEdit?.name ?: "") }
    var startMin by remember { mutableStateOf(shiftToEdit?.startMinute ?: 540) }
    var endMin by remember { mutableStateOf(shiftToEdit?.endMinute ?: 1020) }
    var breakMins by remember { mutableStateOf(shiftToEdit?.breakMinutes ?: 0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showStartWheel by remember { mutableStateOf(false) }
    var showEndWheel by remember { mutableStateOf(false) }
    var showBreakWheel by remember { mutableStateOf(false) }

    val startLabel = stringResource(R.string.start_time_label)
    val endLabel = stringResource(R.string.end_time_label)
    val emptyErr = stringResource(R.string.shift_name_empty_error)
    val tooLongErr = stringResource(R.string.shift_name_too_long_error)
    val duplicateErr = stringResource(R.string.shift_name_duplicate_error)

    val coroutineScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (shiftToEdit == null) stringResource(R.string.add_custom_shift) else stringResource(R.string.edit_custom_shift)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.shift_name)) },
                    singleLine = true,
                    isError = errorMessage != null,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMessage?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showStartWheel = true }
                ) {
                    OutlinedTextField(
                        value = HoursCalculator.formatHm(startMin),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.start_time_label)) },
                        readOnly = true,
                        enabled = false,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEndWheel = true }
                ) {
                    OutlinedTextField(
                        value = HoursCalculator.formatHm(endMin),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.end_time_label)) },
                        readOnly = true,
                        enabled = false,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBreakWheel = true }
                ) {
                    OutlinedTextField(
                        value = stringResource(R.string.break_minute_unit, breakMins),
                        onValueChange = {},
                        label = { Text(stringResource(R.string.break_minutes)) },
                        readOnly = true,
                        enabled = false,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorMessage = emptyErr
                        return@TextButton
                    }
                    if (trimmed.length > 30) {
                        errorMessage = tooLongErr
                        return@TextButton
                    }
                    coroutineScope.launch(Dispatchers.IO) {
                        val existing = db.customShiftDao().getAll()
                        val isDuplicate = existing.any { it.name.equals(trimmed, ignoreCase = true) && it.id != (shiftToEdit?.id ?: 0L) }
                        if (isDuplicate) {
                            withContext(Dispatchers.Main) {
                                errorMessage = duplicateErr
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                onSave(trimmed, startMin, endMin, breakMins)
                            }
                        }
                    }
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
}
