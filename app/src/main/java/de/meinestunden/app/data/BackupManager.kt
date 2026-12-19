package de.meinestunden.app.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupManager {
    private const val TAG = "BackupManager"
    private const val DB_NAME = "meinestunden.db"

    data class BackupInfo(
        val name: String,
        val uri: Uri,
        val sizeBytes: Long,
        val lastModified: Long
    )

    fun listBackups(context: Context, folderUri: Uri): List<BackupInfo> {
        val list = mutableListOf<BackupInfo>()
        try {
            val targetDir = DocumentFile.fromTreeUri(context, folderUri) ?: return list
            if (!targetDir.canRead()) return list

            for (file in targetDir.listFiles()) {
                val name = file.name ?: continue
                if (name.endsWith(".msbackup", ignoreCase = true) || name.endsWith(".db", ignoreCase = true)) {
                    list.add(
                        BackupInfo(
                            name = name,
                            uri = file.uri,
                            sizeBytes = file.length(),
                            lastModified = file.lastModified()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "listBackups failed", e)
        }
        return list.sortedByDescending { it.lastModified }
    }

    fun performBackup(context: Context, folderUri: Uri, profileJson: String?): Result<File> {
        val cacheDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val tempDbFile = File(cacheDir, "vacuum_snapshot_${System.currentTimeMillis()}.db")
        if (tempDbFile.exists()) tempDbFile.delete()

        try {
            val db = AppDatabase.getInstance(context)
            if (db.isOpen) {
                try {
                    db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
                } catch (e: Exception) {
                    Log.w(TAG, "WAL checkpoint failed", e)
                }
            }

            var vacuumSuccess = false
            var vacuumErrorMsg: String? = null
            try {
                val escapedPath = tempDbFile.absolutePath.replace("'", "''")
                db.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath';")
                vacuumSuccess = tempDbFile.exists() && tempDbFile.length() > 0L
                if (vacuumSuccess) {
                    Log.i(TAG, "Successfully created vacuum snapshot")
                }
            } catch (e: Exception) {
                vacuumErrorMsg = e.message
                Log.w(TAG, "VACUUM INTO failed, attempting fallback copy", e)
            }

            // FALLBACK if VACUUM INTO failed
            if (!vacuumSuccess) {
                try {
                    db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
                    val liveDbFile = context.getDatabasePath(DB_NAME)
                    if (liveDbFile.exists()) {
                        liveDbFile.copyTo(tempDbFile, overwrite = true)
                        Log.w(TAG, "Fallback: used plain file copy after WAL checkpoint")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Fallback file copy failed", e)
                    return Result.failure(Exception("Backup failed: Snapshot creation error (${e.message} | Vacuum error: $vacuumErrorMsg)"))
                }
            }

            if (!tempDbFile.exists() || tempDbFile.length() == 0L) {
                return Result.failure(Exception("Backup failed: Failed to create database snapshot file. (Vacuum error: $vacuumErrorMsg)"))
            }

            // Validate temp snapshot with integrity check
            try {
                val testDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
                    .create(androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                        .name(tempDbFile.absolutePath)
                        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                        }).build())
                testDb.readableDatabase.query("PRAGMA integrity_check;").use { c ->
                    if (c.moveToFirst()) {
                        val res = c.getString(0)
                        if (!res.equals("ok", ignoreCase = true)) {
                            tempDbFile.delete()
                            return Result.failure(Exception("Backup failed: Snapshot integrity check failed ($res)."))
                        }
                    }
                }
                testDb.close()
            } catch (e: Exception) {
                Log.e(TAG, "Snapshot validation check error", e)
            }

            // Query row counts for manifest
            var jobCount = 0
            var entryCount = 0
            var wageCount = 0
            var dbVersion = 1
            try {
                db.openHelper.readableDatabase.query("SELECT count(*) FROM jobs").use { c -> if (c.moveToFirst()) jobCount = c.getInt(0) }
                db.openHelper.readableDatabase.query("SELECT count(*) FROM day_entries").use { c -> if (c.moveToFirst()) entryCount = c.getInt(0) }
                db.openHelper.readableDatabase.query("SELECT count(*) FROM wage_history").use { c -> if (c.moveToFirst()) wageCount = c.getInt(0) }
                db.openHelper.readableDatabase.query("PRAGMA user_version").use { c -> if (c.moveToFirst()) dbVersion = c.getInt(0) }
            } catch (e: Exception) {
                Log.e(TAG, "Error querying counts for manifest", e)
            }

            val manifest = JSONObject().apply {
                put("app_version", 1)
                put("db_version", dbVersion)
                put("created_date", LocalDateTime.now().toString())
                put("job_count", jobCount)
                put("entry_count", entryCount)
                put("wage_count", wageCount)
            }

            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm"))
            val baseName = "MeineStunden_$timestamp"
            var backupFileName = "$baseName.msbackup"
            val localBackupFile = File(cacheDir, backupFileName)

            ZipOutputStream(FileOutputStream(localBackupFile)).use { zos ->
                zos.putNextEntry(ZipEntry("database.db"))
                FileInputStream(tempDbFile).use { it.copyTo(zos) }
                zos.closeEntry()

                if (profileJson != null) {
                    zos.putNextEntry(ZipEntry("profile.json"))
                    zos.write(profileJson.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                zos.putNextEntry(ZipEntry("manifest.json"))
                zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            tempDbFile.delete()

            val targetDir = DocumentFile.fromTreeUri(context, folderUri)
            if (targetDir == null || !targetDir.canWrite()) {
                return Result.failure(Exception("Target backup folder cannot be written to."))
            }

            var counter = 2
            while (targetDir.findFile(backupFileName) != null) {
                backupFileName = "${baseName}_$counter.msbackup"
                counter++
            }

            val newFile = targetDir.createFile("application/octet-stream", backupFileName)
                ?: return Result.failure(Exception("Could not create backup file in the chosen folder."))

            context.contentResolver.openOutputStream(newFile.uri, "wt")?.use { output ->
                FileInputStream(localBackupFile).use { input ->
                    input.copyTo(output)
                }
                output.flush()
            } ?: return Result.failure(Exception("Could not open output stream for backup file."))

            val writtenDoc = targetDir.findFile(backupFileName)
            if (writtenDoc == null || writtenDoc.length() <= 0L) {
                return Result.failure(Exception("Verification failed: Backup file is missing or empty in destination folder."))
            }

            cleanupOldBackups(targetDir)
            return Result.success(localBackupFile)
        } catch (e: Exception) {
            Log.e(TAG, "performBackup failed", e)
            tempDbFile.delete()
            return Result.failure(e)
        }
    }

    private fun cleanupOldBackups(targetDir: DocumentFile) {
        try {
            val files = targetDir.listFiles()
                .filter { it.name?.startsWith("MeineStunden_") == true || it.name?.startsWith("meinestunden_backup_") == true }
                .sortedByDescending { it.lastModified() }

            if (files.size > 30) {
                files.drop(30).forEach { it.delete() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "cleanupOldBackups failed", e)
        }
    }

    fun restoreBackup(context: Context, fileUri: Uri): Boolean {
        val cacheDir = context.cacheDir
        val cacheFile = File(cacheDir, "restore_incoming.tmp")
        val safetyDb = File(cacheDir, "safety_meinestunden.db")
        val dbFile = context.getDatabasePath(DB_NAME)

        try {
            context.contentResolver.openInputStream(fileUri)?.use { input ->
                FileOutputStream(cacheFile).use { output ->
                    input.copyTo(output)
                }
            }

            val isZip = isZipFile(cacheFile)
            val isSqlite = isSqliteFile(cacheFile)
            if (!isZip && !isSqlite) {
                Log.e(TAG, "Invalid backup file format")
                cacheFile.delete()
                return false
            }

            if (dbFile.exists()) {
                dbFile.copyTo(safetyDb, overwrite = true)
            }

            AppDatabase.resetInstance()

            val walFile = File(dbFile.parent, "$DB_NAME-wal")
            val shmFile = File(dbFile.parent, "$DB_NAME-shm")
            val journalFile = File(dbFile.parent, "$DB_NAME-journal")

            if (dbFile.exists()) dbFile.delete()
            if (walFile.exists()) walFile.delete()
            if (shmFile.exists()) shmFile.delete()
            if (journalFile.exists()) journalFile.delete()

            if (isZip) {
                extractZipBackup(cacheFile, dbFile, context)
            } else {
                cacheFile.copyTo(dbFile, overwrite = true)
            }

            val db = AppDatabase.getInstance(context)
            var integrityOk = false
            db.openHelper.readableDatabase.query("PRAGMA integrity_check;").use { c ->
                if (c.moveToFirst()) {
                    val res = c.getString(0)
                    integrityOk = (res.equals("ok", ignoreCase = true))
                }
            }

            if (!integrityOk) {
                AppDatabase.resetInstance()
                if (safetyDb.exists()) {
                    safetyDb.copyTo(dbFile, overwrite = true)
                    safetyDb.delete()
                }
                cacheFile.delete()
                return false
            }

            db.openHelper.writableDatabase.execSQL("VACUUM;")
            safetyDb.delete()
            cacheFile.delete()
            return true
        } catch (e: Exception) {
            Log.e(TAG, "restoreBackup failed", e)
            try {
                AppDatabase.resetInstance()
                if (safetyDb.exists()) {
                    safetyDb.copyTo(dbFile, overwrite = true)
                    safetyDb.delete()
                }
            } catch (ex: Exception) {
                Log.e(TAG, "Rollback failed", ex)
            }
            cacheFile.delete()
            return false
        }
    }

    private fun isZipFile(file: File): Boolean {
        try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                if (fis.read(header) == 4) {
                    return header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                           header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "isZipFile check failed", e)
        }
        return false
    }

    private fun isSqliteFile(file: File): Boolean {
        try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(16)
                if (fis.read(header) == 16) {
                    val headerStr = String(header, Charsets.US_ASCII)
                    return headerStr.startsWith("SQLite format 3")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "isSqliteFile check failed", e)
        }
        return false
    }

    private fun extractZipBackup(zipFile: File, targetDbFile: File, context: Context) {
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "database.db") {
                    FileOutputStream(targetDbFile).use { fos ->
                        zis.copyTo(fos)
                    }
                } else if (entry.name == "profile.json") {
                    val jsonStr = zis.readBytes().toString(Charsets.UTF_8)
                    try {
                        val obj = JSONObject(jsonStr)
                        val name = obj.optString("user_name", "")
                        val dob = obj.optString("date_of_birth", "")
                        val taxClass = obj.optInt("tax_class", 1)
                        if (name.isNotBlank() && dob.isNotBlank()) {
                            val db = AppDatabase.getInstance(context)
                            kotlinx.coroutines.runBlocking {
                                db.userProfileDao().upsert(
                                    UserProfileEntity(userName = name, dateOfBirth = dob, taxClass = taxClass)
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error restoring profile.json", e)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}
