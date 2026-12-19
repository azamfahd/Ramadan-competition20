package com.example.data.io

import android.content.Context
import com.example.data.local.db.AppDatabase
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DatabaseBackupManager(
    private val context: Context,
    private val db: AppDatabase
) {

    fun backup(): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "ramadan_backup_$stamp.db")

        val sqlDb = db.openHelper.writableDatabase
        sqlDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }

        if (file.exists()) file.delete()
        val vacuumSucceeded = runCatching {
            sqlDb.query("VACUUM INTO ?", arrayOf(file.absolutePath)).use { it.moveToFirst() }
            file.exists() && file.length() > 0L
        }.getOrDefault(false)

        if (!vacuumSucceeded) {
            val liveDbFile = context.getDatabasePath("ramadan_quiz.db")
            require(liveDbFile.exists()) { "ملف قاعدة البيانات غير موجود" }
            liveDbFile.copyTo(file, overwrite = true)
        }

        return file
    }

    fun restore(backupFile: File): Boolean {
        if (!backupFile.exists() || backupFile.length() < 16) return false
        val header = ByteArray(16)
        backupFile.inputStream().use { input ->
            if (input.read(header) < 15) return false
        }
        val magic = String(header, 0, 15, Charsets.US_ASCII)
        if (magic != "SQLite format 3") return false

        return try {
            db.close()

            val dbPath = context.getDatabasePath("ramadan_quiz.db")
            dbPath.parentFile?.mkdirs()
            File("${dbPath.path}-wal").delete()
            File("${dbPath.path}-shm").delete()
            if (dbPath.exists()) dbPath.delete()

            backupFile.copyTo(dbPath, overwrite = true)
            true
        } catch (e: Exception) {
            android.util.Log.e("DatabaseBackupManager", "Failed to restore database backup", e)
            false
        }
    }
}
