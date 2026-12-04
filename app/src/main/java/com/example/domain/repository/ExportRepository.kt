package com.example.domain.repository

import com.example.domain.model.ExportFormat

interface ExportRepository {
    /**
     * يُصدِّر التقرير الكامل (الفرق + المتسابقون + حركات النقاط).
     * @return نص URI للملف الجاهز للمشاركة.
     */
    suspend fun exportFullReport(format: ExportFormat): Result<String>
}
