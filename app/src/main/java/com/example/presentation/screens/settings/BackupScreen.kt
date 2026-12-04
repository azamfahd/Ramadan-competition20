package com.example.presentation.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.di.appViewModel
import com.example.domain.usecase.backup.BackupDatabaseUseCase
import com.example.domain.usecase.backup.RestoreDatabaseUseCase
import com.example.presentation.common.components.AppTopBar
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val isWorking: Boolean = false,
    val lastBackupUri: String? = null
)

sealed interface BackupEvent {
    data class BackupReady(val uriString: String) : BackupEvent
    data object RestoreSuccess : BackupEvent
    data class Error(val message: String) : BackupEvent
}

class BackupViewModel(
    private val backupUseCase: BackupDatabaseUseCase,
    private val restoreUseCase: RestoreDatabaseUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state = _state.asStateFlow()

    private val _events = Channel<BackupEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun backup() {
        _state.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            backupUseCase()
                .onSuccess { uriString ->
                    _state.update { it.copy(isWorking = false, lastBackupUri = uriString) }
                    _events.send(BackupEvent.BackupReady(uriString))
                }
                .onFailure { e ->
                    _state.update { it.copy(isWorking = false) }
                    _events.send(BackupEvent.Error(e.message ?: "فشل إنشاء النسخة الاحتياطية"))
                }
        }
    }

    fun restore(uriString: String) {
        _state.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            restoreUseCase(uriString)
                .onSuccess {
                    _state.update { it.copy(isWorking = false) }
                    _events.send(BackupEvent.RestoreSuccess)
                }
                .onFailure { e ->
                    _state.update { it.copy(isWorking = false) }
                    _events.send(BackupEvent.Error(e.message ?: "فشلت استعادة النسخة الاحتياطية"))
                }
        }
    }
}

@Composable
fun BackupScreen(
    onBackClick: () -> Unit,
    viewModel: BackupViewModel = appViewModel {
        BackupViewModel(
            backupUseCase = it.useCases.backupDatabase,
            restoreUseCase = it.useCases.restoreDatabase
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showRestartDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.restore(uri.toString())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BackupEvent.BackupReady -> {
                    val uri = Uri.parse(event.uriString)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/octet-stream"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "مشاركة النسخة الاحتياطية"))
                }
                is BackupEvent.RestoreSuccess -> showRestartDialog = true
                is BackupEvent.Error -> snackbar.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "النسخ الاحتياطي", onBack = onBackClick) },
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
                    .widthIn(max = 560.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (state.isWorking) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("جارٍ التنفيذ...")
                } else {
                    Button(
                        onClick = { viewModel.backup() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("backup_create_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("إنشاء نسخة احتياطية")
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                arrayOf("application/octet-stream", "application/x-sqlite3", "*/*")
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("backup_restore_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استعادة من ملف")
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "ملاحظة: بعد استعادة قاعدة البيانات سيُعاد تشغيل التطبيق لتحميل البيانات المستعادة بأمان.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("تمت الاستعادة بنجاح") },
            text = { Text("سيُعاد فتح التطبيق الآن لتحميل البيانات المستعادة.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartDialog = false
                        val intent = context.packageManager
                            .getLaunchIntentForPackage(context.packageName)
                        intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (intent != null) context.startActivity(intent)
                        Runtime.getRuntime().exit(0)
                    }
                ) {
                    Text("موافق")
                }
            }
        )
    }
}
