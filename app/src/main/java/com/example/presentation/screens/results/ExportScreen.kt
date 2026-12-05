package com.example.presentation.screens.results

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.di.appViewModel
import com.example.domain.model.ExportFormat
import com.example.domain.usecase.export.ExportReportUseCase
import com.example.presentation.common.components.AppTopBar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExportUiState(
    val isExporting: Boolean = false,
    val lastUri: String? = null
)

sealed interface ExportEvent {
    data class Ready(val uriString: String, val mimeType: String) : ExportEvent
    data class Error(val message: String) : ExportEvent
}

class ExportViewModel(
    private val exportReport: ExportReportUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ExportUiState())
    val state = _state.asStateFlow()

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun export(format: ExportFormat) {
        _state.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            exportReport(format)
                .onSuccess { uriString ->
                    _state.update { it.copy(isExporting = false, lastUri = uriString) }
                    val mime = when (format) {
                        ExportFormat.PDF -> "application/pdf"
                        ExportFormat.EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        ExportFormat.CSV -> "text/csv"
                        ExportFormat.JSON -> "application/json"
                    }
                    _events.send(ExportEvent.Ready(uriString, mime))
                }
                .onFailure { e ->
                    _state.update { it.copy(isExporting = false) }
                    val friendly = "فشل التصدير. تحقق من وجود مساحة كافية وأن التطبيق يملك صلاحية التخزين."
                    val detail = e.message?.takeIf { it.isNotBlank() }
                    _events.send(ExportEvent.Error(if (detail != null) "$friendly ($detail)" else friendly))
                }
        }
    }
}

@Composable
fun ExportScreen(
    onBackClick: () -> Unit,
    viewModel: ExportViewModel = appViewModel { ExportViewModel(it.useCases.exportReport) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ExportEvent.Ready -> {
                    val uri = Uri.parse(event.uriString)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "مشاركة التقرير"))
                }
                is ExportEvent.Error -> snackbar.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "تصدير التقرير", onBack = onBackClick) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.isExporting) {
                    CircularProgressIndicator()
                    Text("جارٍ إنشاء التقرير...")
                } else {
                    Text(
                        text = "اختر صيغة التقرير",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "يشمل التقرير ترتيب الفرق والمتسابقين وسجل حركات النقاط الكامل",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ExportFormatCard(
                        icon = Icons.Filled.Description,
                        title = "PDF",
                        description = "تقرير عربي أنيق متعدد الصفحات للطباعة والمشاركة",
                        testTag = "export_pdf_card",
                        onClick = { viewModel.export(ExportFormat.PDF) }
                    )
                    ExportFormatCard(
                        icon = Icons.Filled.TableChart,
                        title = "Excel (.xlsx)",
                        description = "مصنف بثلاث أوراق عمل: الفرق، المتسابقون، وحركات النقاط",
                        testTag = "export_excel_card",
                        onClick = { viewModel.export(ExportFormat.EXCEL) }
                    )
                    ExportFormatCard(
                        icon = Icons.Filled.GridOn,
                        title = "CSV (.csv)",
                        description = "جدول بيانات متوافق مع Excel و Google Sheets (UTF-8)",
                        testTag = "export_csv_card",
                        onClick = { viewModel.export(ExportFormat.CSV) }
                    )
                    ExportFormatCard(
                        icon = Icons.Filled.Code,
                        title = "JSON (.json)",
                        description = "تصدير منظم للبيانات والنتائج للأرشفة والتحليل",
                        testTag = "export_json_card",
                        onClick = { viewModel.export(ExportFormat.JSON) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportFormatCard(
    icon: ImageVector,
    title: String,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
