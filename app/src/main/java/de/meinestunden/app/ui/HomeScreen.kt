package de.meinestunden.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import de.meinestunden.app.data.AppDatabase
import de.meinestunden.app.data.BackupFrequency
import de.meinestunden.app.data.BackupManager
import de.meinestunden.app.data.BackupWorker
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
    var showSettingsDialog by remember { mutableStateOf(false) }
    var jobToEdit by remember { mutableStateOf<JobEntity?>(null) }
    var jobToDelete by remember { mutableStateOf<JobEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    BrandLogo(height = 36.dp)
                },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Text("⚙", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showAddDialog = true }) {
                Text("Add employer")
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
                    Text("No employers yet.", style = MaterialTheme.typography.titleMedium)
                    Text("Tap \"Add employer\" to start tracking working hours.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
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
                        val label = if (figures?.fromPayslip == true) "From payslip" else "Estimate"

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
                                                text = { Text("Edit") },
                                                onClick = {
                                                    menuExpanded = false
                                                    jobToEdit = job
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (job.archived) "Unarchive" else "Archive") },
                                                onClick = {
                                                    menuExpanded = false
                                                    viewModel.archiveJob(job, !job.archived)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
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
                                    Text("This month: $hoursStr h", style = MaterialTheme.typography.bodyMedium)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Net: $netStr", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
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
                Text("Show archived", style = MaterialTheme.typography.bodyMedium)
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

    if (showSettingsDialog) {
        SettingsDialog(onDismiss = { showSettingsDialog = false })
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
            title = { Text("Delete ${job.name}?") },
            text = { Text("Delete ${job.name}? All hours, payslip data and wages for this employer will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteJob(job)
                        jobToDelete = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { jobToDelete = null }) { Text("Cancel") }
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
                Text("Welcome! Please enter your details")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Please enter your name, date of birth, and tax class. Once saved, name and date of birth cannot be changed (only deleted and re-entered).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your Name (Employee)") },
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
                        label = { Text("Date of Birth") },
                        singleLine = true,
                        readOnly = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Tax Class", style = MaterialTheme.typography.labelLarge)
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
                Text("I single, II single parent, III/IV/V married, VI second job", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(name, dbIsoStr, taxClass)
                }
            ) { Text("Save & Continue") }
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

@Composable
private fun SettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getInstance(context) }
    val settingsRepo = remember { UserSettingsRepository(context) }
    val settings by settingsRepo.settingsFlow.collectAsState(initial = UserSettings())

    var userProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var dobInput by remember { mutableStateOf("") }
    var taxClassInput by remember { mutableStateOf(1) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }
    var availableBackups by remember { mutableStateOf<List<BackupManager.BackupInfo>>(emptyList()) }

    LaunchedEffect(settings.backupUri) {
        val p = db.userProfileDao().get()
        userProfile = p
        if (p != null) {
            nameInput = p.userName
            dobInput = p.dateOfBirth
            taxClassInput = p.taxClass
        }
        if (settings.backupUri != null) {
            withContext(Dispatchers.IO) {
                availableBackups = BackupManager.listBackups(context, settings.backupUri!!.toUri())
            }
        }
    }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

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
                    Toast.makeText(context, "This folder cannot be used. Please choose or create a subfolder, for example Documents/MeineStunden.", Toast.LENGTH_LONG).show()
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings & Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Personal Data (Employee Profile)", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Your Name (Employee)") },
                    singleLine = true,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dobInput,
                    onValueChange = { dobInput = it },
                    label = { Text("Date of Birth (YYYY-MM-DD)") },
                    singleLine = true,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Name and Date of Birth are locked. You can delete the profile to re-enter from the start.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

                Text("Tax Class", style = MaterialTheme.typography.labelLarge)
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
                Text("I single, II single parent, III/IV/V married, VI second job", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val tc = taxClassInput
                            if (userProfile != null) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    db.userProfileDao().upsert(
                                        userProfile!!.copy(taxClass = tc)
                                    )
                                    userProfile = db.userProfileDao().get()
                                    backupStatusMessage = "Tax class updated."
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Update Tax Class")
                    }
                    TextButton(
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                db.userProfileDao().delete()
                                userProfile = null
                                nameInput = ""
                                dobInput = ""
                                taxClassInput = 1
                                backupStatusMessage = "Profile deleted."
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Delete Profile", color = MaterialTheme.colorScheme.error)
                    }
                }

                Text("Backup Frequency", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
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

                Text("Backup Folder", style = MaterialTheme.typography.titleSmall)
                val folderName = settings.backupUri?.let { uriStr ->
                    DocumentFile.fromTreeUri(context, uriStr.toUri())?.name ?: uriStr
                } ?: "No backup folder selected."
                Text(
                    text = "Folder selected: $folderName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                TextButton(onClick = { folderPickerLauncher.launch(null) }) {
                    Text("Choose Backup Folder")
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
                        Text(if (isBackingUp) "Backing up..." else "Back up now")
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
                        Text("Share backup...")
                    }
                }

                backupStatusMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = if (msg.startsWith("Backup saved")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                }

                Text("Available Backups", style = MaterialTheme.typography.titleSmall)
                if (availableBackups.isEmpty()) {
                    Text("No backups found in folder.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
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
                                Text("Restore")
                            }
                        }
                    }
                }

                Text("Restore Data", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                TextButton(onClick = { restoreFileLauncher.launch(arrayOf("*/*")) }) {
                    Text("Restore from file...")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    if (showRestoreConfirm && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Restore from backup?") },
            text = { Text("Restore from backup? Current data will be replaced by the backup. Proceed?") },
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
                ) { Text("Restore", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel") }
            }
        )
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
        title = { Text("Edit employer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Employer name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                JOB_TYPES.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == key, onClick = { type = key })
                        Text(label)
                    }
                }
                if (typeChanged) {
                    Text("Changing the type changes how the estimate is calculated.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                if (type == "MINI_JOB") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("I opted out of pension insurance", modifier = Modifier.weight(1f))
                        Switch(checked = miniJobOptOut, onCheckedChange = { miniJobOptOut = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("My employer pays the flat tax", modifier = Modifier.weight(1f))
                        Switch(checked = miniJobFlatTax, onCheckedChange = { miniJobFlatTax = it })
                    }
                }
                if (type == "STUDENT") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Within the 20-hours-per-week limit (lecture period)", modifier = Modifier.weight(1f))
                        Switch(checked = student20h, onCheckedChange = { student20h = it })
                    }
                }

                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("Federal state") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Main job", modifier = Modifier.weight(1f))
                    Switch(checked = isMain, onCheckedChange = { isMain = it })
                }
                OutlinedTextField(
                    value = contractHours,
                    onValueChange = { contractHours = it },
                    label = { Text("Weekly contract hours (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysPerWeek,
                    onValueChange = { daysPerWeek = it },
                    label = { Text("Working days per week") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingBalance,
                    onValueChange = { openingBalance = it },
                    label = { Text("Opening balance of unpaid hours (minutes)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Wage History", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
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
                                Text("Remove", color = MaterialTheme.colorScheme.error)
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
                        label = { Text("Valid from (YYYY-MM-DD)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newWageAmount,
                        onValueChange = { newWageAmount = it },
                        label = { Text("Wage (€)") },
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
                    Text("Add Wage Entry")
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
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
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
        title = { Text("Add employer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Employer name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                JOB_TYPES.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == key, onClick = { type = key })
                        Text(label)
                    }
                }
                OutlinedTextField(
                    value = wage,
                    onValueChange = { wage = it },
                    label = { Text("Hourly wage in euros (default 13,90)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("Federal state") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Main job", modifier = Modifier.weight(1f))
                    Switch(checked = isMain, onCheckedChange = { isMain = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(name, type, cents, state, isMain) }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
