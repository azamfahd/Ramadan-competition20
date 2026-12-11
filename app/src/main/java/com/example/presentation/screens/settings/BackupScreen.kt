package com.example.presentation.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.CloudBackupPrefsState
import com.example.data.repository.CloudBackupRepository
import com.example.data.repository.CloudBackupSummary
import com.example.di.appViewModel
import com.example.domain.usecase.backup.BackupDatabaseUseCase
import com.example.domain.usecase.backup.RestoreDatabaseUseCase
import com.example.presentation.auth.GoogleAuthHelper
import com.example.presentation.auth.GoogleAuthHelper.authStateFlow
import com.example.presentation.auth.GoogleContinueButton
import com.example.presentation.common.components.AppTopBar
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupUiState(
    val isWorking: Boolean = false,
    val lastBackupUri: String? = null,
    val isCloudLoadingSummary: Boolean = false,
    val isCloudUploading: Boolean = false,
    val isCloudRestoring: Boolean = false,
    val isCloudDeleting: Boolean = false,
    val cloudSummary: CloudBackupSummary? = null,
    val cloudError: String? = null,
    val prefsState: CloudBackupPrefsState = CloudBackupPrefsState()
) {
    val isCloudBusy: Boolean
        get() = isCloudLoadingSummary || isCloudUploading || isCloudRestoring || isCloudDeleting
}

sealed interface BackupEvent {
    data class BackupReady(val uriString: String) : BackupEvent
    data object RestoreSuccess : BackupEvent
    data class Info(val message: String) : BackupEvent
    data class Error(val message: String) : BackupEvent
}

class BackupViewModel(
    private val backupUseCase: BackupDatabaseUseCase,
    private val restoreUseCase: RestoreDatabaseUseCase,
    private val cloudBackupRepository: CloudBackupRepository
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state = _state.asStateFlow()

    private val _events = Channel<BackupEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            cloudBackupRepository.prefsFlow.collect { prefs ->
                _state.update { it.copy(prefsState = prefs) }
            }
        }
    }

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

    fun refreshCloudSummary(user: FirebaseUser) {
        _state.update { it.copy(isCloudLoadingSummary = true, cloudError = null) }
        viewModelScope.launch {
            cloudBackupRepository.getCloudBackupSummary(user)
                .onSuccess { summary ->
                    _state.update {
                        it.copy(
                            isCloudLoadingSummary = false,
                            cloudSummary = summary,
                            cloudError = null
                        )
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(
                            isCloudLoadingSummary = false,
                            cloudError = cloudBackupRepository.readableErrorMessage(e)
                        )
                    }
                }
        }
    }

    fun uploadToCloud(user: FirebaseUser) {
        _state.update { it.copy(isCloudUploading = true, cloudError = null) }
        viewModelScope.launch {
            cloudBackupRepository.uploadCloudBackup(user)
                .onSuccess { summary ->
                    _state.update {
                        it.copy(
                            isCloudUploading = false,
                            cloudSummary = summary,
                            cloudError = null
                        )
                    }
                    _events.send(BackupEvent.Info("تم حفظ نسخة قاعدة البيانات والإعدادات في حساب جوجل بنجاح."))
                }
                .onFailure { e ->
                    val msg = cloudBackupRepository.readableErrorMessage(e)
                    _state.update { it.copy(isCloudUploading = false, cloudError = msg) }
                    _events.send(BackupEvent.Error(msg))
                }
        }
    }

    fun restoreFromCloud(user: FirebaseUser) {
        _state.update { it.copy(isCloudRestoring = true, cloudError = null) }
        viewModelScope.launch {
            cloudBackupRepository.restoreCloudBackup(user)
                .onSuccess { summary ->
                    _state.update {
                        it.copy(
                            isCloudRestoring = false,
                            cloudSummary = summary,
                            cloudError = null
                        )
                    }
                    _events.send(
                        BackupEvent.Info(
                            "تمت استعادة البيانات (${summary.shortLabel()}) والإعدادات بنجاح."
                        )
                    )
                }
                .onFailure { e ->
                    val msg = cloudBackupRepository.readableErrorMessage(e)
                    _state.update { it.copy(isCloudRestoring = false, cloudError = msg) }
                    _events.send(BackupEvent.Error(msg))
                }
        }
    }

    fun deleteCloudBackup(user: FirebaseUser) {
        _state.update { it.copy(isCloudDeleting = true, cloudError = null) }
        viewModelScope.launch {
            cloudBackupRepository.deleteCloudBackup(user)
                .onSuccess {
                    _state.update {
                        it.copy(
                            isCloudDeleting = false,
                            cloudSummary = null,
                            cloudError = null
                        )
                    }
                    _events.send(BackupEvent.Info("تم حذف النسخة السحابية من حسابك."))
                }
                .onFailure { e ->
                    val msg = cloudBackupRepository.readableErrorMessage(e)
                    _state.update { it.copy(isCloudDeleting = false, cloudError = msg) }
                    _events.send(BackupEvent.Error(msg))
                }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            cloudBackupRepository.setAutoBackupEnabled(enabled)
        }
    }
}

@Composable
fun BackupScreen(
    onBackClick: () -> Unit,
    onBeforeGoogleSignIn: () -> Unit = {},
    viewModel: BackupViewModel = appViewModel {
        BackupViewModel(
            backupUseCase = it.useCases.backupDatabase,
            restoreUseCase = it.useCases.restoreDatabase,
            cloudBackupRepository = it.cloudBackupRepository
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showRestartDialog by remember { mutableStateOf(false) }
    var showCloudRestoreConfirmDialog by remember { mutableStateOf(false) }
    var showCloudDeleteConfirmDialog by remember { mutableStateOf(false) }
    var isGoogleSignInLoading by remember { mutableStateOf(false) }
    var googleSignInError by remember { mutableStateOf<String?>(null) }

    val firebaseUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = runCatching { Firebase.auth.currentUser }.getOrNull())

    LaunchedEffect(firebaseUser?.uid) {
        val current = firebaseUser
        if (current != null) {
            googleSignInError = null
            viewModel.refreshCloudSummary(current)
        }
    }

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
                is BackupEvent.Info -> snackbar.showSnackbar(event.message)
                is BackupEvent.Error -> snackbar.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = "النسخ الاحتياطي والاستعادة", onBack = onBackClick) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    CloudBackupCard(
                        firebaseUser = firebaseUser,
                        state = state,
                        isGoogleSignInLoading = isGoogleSignInLoading,
                        googleSignInError = googleSignInError,
                        onGoogleSignInClick = {
                            googleSignInError = null
                            onBeforeGoogleSignIn()
                            scope.launch {
                                GoogleAuthHelper.onGoogleSignInClicked(
                                    context = context,
                                    onLoading = { isGoogleSignInLoading = it },
                                    onError = { googleSignInError = it }
                                )
                            }
                        },
                        onRefreshClick = {
                            firebaseUser?.let { viewModel.refreshCloudSummary(it) }
                        },
                        onUploadClick = {
                            firebaseUser?.let { viewModel.uploadToCloud(it) }
                        },
                        onRestoreClick = {
                            showCloudRestoreConfirmDialog = true
                        },
                        onDeleteClick = {
                            showCloudDeleteConfirmDialog = true
                        },
                        onAutoBackupToggle = viewModel::setAutoBackupEnabled
                    )
                }

                item {
                    LocalFileBackupCard(
                        isWorking = state.isWorking,
                        onBackupClick = { viewModel.backup() },
                        onRestoreClick = {
                            picker.launch(
                                arrayOf("application/octet-stream", "application/x-sqlite3", "*/*")
                            )
                        }
                    )
                }
            }
        }
    }

    if (showCloudRestoreConfirmDialog) {
        val currentUser = firebaseUser
        val summary = state.cloudSummary
        AlertDialog(
            onDismissRequest = { showCloudRestoreConfirmDialog = false },
            title = { Text("استعادة النسخة السحابية") },
            text = {
                val stats = summary?.shortLabel().orEmpty()
                Text(
                    "سيتم استبدال بيانات المسابقة الحالية على هذا الجهاز (الفرق، المتسابقين، الأسئلة، النتائج، والإعدادات) بالنسخة المحفوظة في حسابك (${currentUser?.email.orEmpty()}).\n\n$stats\n\nهل تريد المتابعة؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloudRestoreConfirmDialog = false
                        currentUser?.let { viewModel.restoreFromCloud(it) }
                    },
                    modifier = Modifier.testTag("backup_cloud_confirm_restore_button")
                ) {
                    Text("استعادة الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloudRestoreConfirmDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showCloudDeleteConfirmDialog) {
        val currentUser = firebaseUser
        AlertDialog(
            onDismissRequest = { showCloudDeleteConfirmDialog = false },
            title = { Text("حذف النسخة السحابية") },
            text = {
                Text("هل أنت متأكد من حذف النسخة الاحتياطية المحفوظة في السحابة لهذا الحساب؟ لن تتأثر البيانات الموجودة حالياً على جهازك.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCloudDeleteConfirmDialog = false
                        currentUser?.let { viewModel.deleteCloudBackup(it) }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("backup_cloud_confirm_delete_button")
                ) {
                    Text("حذف من السحابة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloudDeleteConfirmDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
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

@Composable
private fun CloudBackupCard(
    firebaseUser: FirebaseUser?,
    state: BackupUiState,
    isGoogleSignInLoading: Boolean,
    googleSignInError: String?,
    onGoogleSignInClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onUploadClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onAutoBackupToggle: (Boolean) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_cloud_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "النسخ الاحتياطي السحابي لحساب جوجل",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (firebaseUser != null) {
                            "الحساب المرتبط: ${firebaseUser.email.orEmpty().ifBlank { firebaseUser.uid }}"
                        } else {
                            "احفظ بياناتك في حسابك لاستعادتها بعد حذف التطبيق أو على أي جهاز"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (firebaseUser != null) {
                    IconButton(
                        enabled = !state.isCloudBusy,
                        onClick = onRefreshClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("backup_cloud_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "تحديث حالة السحابة"
                        )
                    }
                }
            }

            if (firebaseUser == null) {
                Text(
                    text = "بعد المتابعة بحساب جوجل، يمكنك حفظ نسخة كاملة من المسابقة (الفرق، المتسابقون، بنك الأسئلة، الأيام، النتائج، والإعدادات) واسترجاعها من أي جهاز في أي وقت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!googleSignInError.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = googleSignInError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                GoogleContinueButton(
                    isLoading = isGoogleSignInLoading,
                    onClick = onGoogleSignInClick,
                    text = "ربط حساب جوجل للنسخ السحابي",
                    testTag = "backup_google_sign_in_button"
                )
            } else {
                val activeError = state.cloudError ?: googleSignInError
                if (!activeError.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (state.isCloudLoadingSummary) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("جارٍ التحقق من النسخة السحابية…", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    val summary = state.cloudSummary
                    if (summary != null) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_cloud_summary_box")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = summary.competitionName.ifBlank { "المسابقة الرمضانية" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = summary.shortLabel(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                val dateText = summary.updatedAtMillis?.let { formatArabicDateTime(it) } ?: "الآن"
                                val deviceText = summary.deviceModel.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "آخر حفظ سحابي: $dateText$deviceText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا توجد نسخة سحابية محفوظة لهذا الحساب حتى الآن. اضغط «حفظ في السحابة» لرفع بياناتك الحالية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("المزامنة التلقائية مع الحساب", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "حفظ تلقائي دوري عند فتح التطبيق بعد الربط (دون الكتابة فوق نسخة قديمة قبل استعادتها)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = state.prefsState.autoBackupEnabled,
                        onCheckedChange = onAutoBackupToggle,
                        modifier = Modifier.testTag("backup_cloud_auto_switch")
                    )
                }

                Button(
                    enabled = !state.isCloudBusy,
                    onClick = onUploadClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("backup_cloud_upload_button")
                ) {
                    if (state.isCloudUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ الرفع إلى السحابة…")
                    } else {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (state.cloudSummary != null) {
                                "تحديث النسخة المحفوظة في السحابة"
                            } else {
                                "حفظ قاعدة البيانات في السحابة"
                            }
                        )
                    }
                }

                FilledTonalButton(
                    enabled = !state.isCloudBusy && state.cloudSummary != null,
                    onClick = onRestoreClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("backup_cloud_restore_button")
                ) {
                    if (state.isCloudRestoring) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ استعادة البيانات…")
                    } else {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استعادة بياناتي من السحابة")
                    }
                }

                if (state.cloudSummary != null) {
                    OutlinedButton(
                        enabled = !state.isCloudBusy,
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("backup_cloud_delete_button")
                    ) {
                        if (state.isCloudDeleting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جارٍ الحذف…")
                        } else {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حذف النسخة السحابية")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFileBackupCard(
    isWorking: Boolean,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "النسخ الاحتياطي المحلي (ملف على الجهاز)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider()
            if (isWorking) {
                CircularProgressIndicator()
                Text("جارٍ التنفيذ…", style = MaterialTheme.typography.bodySmall)
            } else {
                OutlinedButton(
                    onClick = onBackupClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("backup_create_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إنشاء ومشاركة ملف نسخة احتياطية")
                }
                OutlinedButton(
                    onClick = onRestoreClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("backup_restore_button")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("استعادة من ملف محلي")
                }
                Text(
                    text = "ملاحظة: بعد استعادة قاعدة البيانات من ملف محلي سيُعاد تشغيل التطبيق لتحميل الملف بأمان.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatArabicDateTime(millis: Long): String {
    return runCatching {
        SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar")).format(Date(millis))
    }.getOrDefault("")
}
