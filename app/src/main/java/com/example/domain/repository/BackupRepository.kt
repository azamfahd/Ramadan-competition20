package com.example.domain.repository

interface BackupRepository {
    /** يُنشئ ملف نسخة احتياطية ويُعيد نص URI له. */
    suspend fun backup(): Result<String>

    /** يستعيد قاعدة البيانات من نص URI ويُعيد نجاحًا إذا تم. */
    suspend fun restore(uriString: String): Result<Unit>
}
