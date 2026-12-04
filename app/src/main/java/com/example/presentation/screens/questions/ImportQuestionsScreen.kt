package com.example.presentation.screens.questions

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.io.ParseError
import com.example.data.io.ParsedQuestion
import com.example.di.appViewModel
import com.example.presentation.common.components.AppTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ImportQuestionsScreen(
    onBackClick: () -> Unit,
    onDone: () -> Unit,
    viewModel: ImportQuestionsViewModel = appViewModel {
        ImportQuestionsViewModel(
            parsers = it.repositories.questionParsers,
            importQuestions = it.useCases.importQuestions
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)
                ?.use { it.bufferedReader().readText() }
                ?: throw IllegalStateException("تعذر فتح الملف")
            val name = getDisplayName(context, uri) ?: "questions.csv"
            viewModel.parseFile(name, content)
        } catch (e: Exception) {
            scope.launch {
                snackbarHostState.showSnackbar(e.message ?: "فشل قراءة الملف")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ImportEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    LaunchedEffect(state) {
        if (state is ImportState.Done) {
            delay(1_200)
            onDone()
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "استيراد أسئلة", onBack = onBackClick) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .padding(16.dp)
            ) {
                when (val s = state) {
                    is ImportState.Idle -> IdleView(
                        onPickFile = {
                            picker.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream"
                                )
                            )
                        }
                    )
                    is ImportState.Preview -> PreviewView(
                        fileName = s.fileName,
                        valid = s.valid,
                        errors = s.errors,
                        onConfirm = viewModel::confirmImport,
                        onCancel = viewModel::reset
                    )
                    is ImportState.Importing -> LoadingView("جارٍ استيراد الأسئلة...")
                    is ImportState.Done -> SuccessView(s.count)
                    is ImportState.Failed -> FailedView(s.message, onRetry = viewModel::reset)
                }
            }
        }
    }
}

@Composable
private fun IdleView(onPickFile: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.UploadFile,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text("اختر ملف CSV أو JSON", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "الأعمدة المطلوبة: section_id, text, correct_answer",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "الأعمدة الاختيارية: axis (للفقرة 1 فقط), difficulty (1..3), points",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onPickFile,
            modifier = Modifier
                .height(52.dp)
                .testTag("pick_import_file_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("اختيار ملف", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PreviewView(
    fileName: String,
    valid: List<ParsedQuestion>,
    errors: List<ParseError>,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = fileName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                label = "أسئلة صالحة",
                value = valid.size,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "أخطاء",
                value = errors.size,
                color = if (errors.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (errors.isNotEmpty()) {
                item { SectionHeader("الأخطاء المكتشفة") }
                items(errors) { err ->
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Filled.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        headlineContent = { Text("سطر ${err.rowNumber}") },
                        supportingContent = { Text(err.message) }
                    )
                }
            }
            if (valid.isNotEmpty()) {
                item { SectionHeader("معاينة الأسئلة الصالحة") }
                items(valid.take(25)) { parsed ->
                    ListItem(
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        headlineContent = {
                            Text(
                                text = parsed.data.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            val axisText = parsed.data.axisName?.let { " • $it" } ?: ""
                            Text("فقرة ${parsed.data.sectionId}$axisText • ${parsed.data.points} نقطة")
                        }
                    )
                }
                if (valid.size > 25) {
                    item {
                        Text(
                            text = "و ${valid.size - 25} سؤالاً آخر...",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("cancel_import_button")
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = onConfirm,
                enabled = valid.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("confirm_import_button")
            ) {
                Text("استيراد ${valid.size}")
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = color
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun LoadingView(msg: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(msg, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SuccessView(count: Int) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "تم استيراد $count سؤالاً بنجاح",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FailedView(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .height(48.dp)
                .testTag("retry_import_button")
        ) {
            Text("حاول مرة أخرى")
        }
    }
}

private fun getDisplayName(context: Context, uri: Uri): String? {
    var name: String? = null
    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = c.getString(idx)
        }
    }
    return name
}
