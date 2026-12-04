package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.io.DatabaseBackupManager
import com.example.domain.repository.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class BackupRepositoryImpl(
    private val context: Context,
    private val manager: DatabaseBackupManager
) : BackupRepository {

    override suspend fun backup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = manager.backup()
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            ).toString()
        }
    }

    override suspend fun restore(uriString: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val tmp = File(context.cacheDir, "restore_tmp.db")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                } ?: error("تعذر فتح ملف النسخة الاحتياطية")

                require(manager.restore(tmp)) {
                    "فشلت الاستعادة: تأكد من اختيار ملف نسخة احتياطية صالح (.db)"
                }
            } finally {
                tmp.delete()
            }
        }
    }
}
