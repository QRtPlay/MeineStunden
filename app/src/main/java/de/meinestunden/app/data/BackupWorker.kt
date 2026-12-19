package de.meinestunden.app.data

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class BackupFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    MANUAL("Manual only")
}

class BackupWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val settingsRepo = UserSettingsRepository(applicationContext)
        val settings = settingsRepo.settingsFlow.first()
        val folderUriStr = settings.backupUri ?: return Result.success()
        val uri = Uri.parse(folderUriStr)

        val db = AppDatabase.getInstance(applicationContext)
        val profile = db.userProfileDao().get()
        val profileJson = if (profile != null) {
            JSONObject().apply {
                put("user_name", profile.userName)
                put("date_of_birth", profile.dateOfBirth)
                put("tax_class", profile.taxClass)
            }.toString()
        } else null

        val result = BackupManager.performBackup(applicationContext, uri, profileJson)
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        fun schedule(context: Context, frequency: BackupFrequency) {
            val workManager = WorkManager.getInstance(context)
            if (frequency == BackupFrequency.MANUAL) {
                workManager.cancelUniqueWork("periodic_backup")
                return
            }
            val repeatInterval = when (frequency) {
                BackupFrequency.DAILY -> 1L
                BackupFrequency.WEEKLY -> 7L
                BackupFrequency.MONTHLY -> 30L
                else -> 1L
            }
            val request = PeriodicWorkRequestBuilder<BackupWorker>(repeatInterval, TimeUnit.DAYS).build()
            workManager.enqueueUniquePeriodicWork(
                "periodic_backup",
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
