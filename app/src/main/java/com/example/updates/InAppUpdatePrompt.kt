package com.example.updates

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.presentation.theme.GoldLuminous
import kotlinx.coroutines.launch

@Composable
fun InAppUpdateHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val availableUpdate by ReleaseUpdateMonitor.availableUpdateFlow.collectAsStateWithLifecycle()
    val dismissedFingerprint by ReleaseUpdateMonitor.dismissedFingerprintFlow.collectAsStateWithLifecycle()
    val downloadStatus by InAppUpdateDownloader.downloadStatusFlow.collectAsStateWithLifecycle()

    var hiddenBannerFingerprint by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogExplicitlyOpened by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ReleaseUpdateMonitor.checkOnForegroundIfNeeded(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    ReleaseUpdateMonitor.checkOnForegroundIfNeeded(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeUpdate = availableUpdate
    val bannerUpdate = activeUpdate?.takeIf { hiddenBannerFingerprint != it.fingerprint }
    val dialogUpdate = activeUpdate?.takeIf {
        dialogExplicitlyOpened || dismissedFingerprint != it.fingerprint
    }

    val handleStartDownload: (AvailableReleaseUpdate) -> Unit = { release ->
        val cachedApk = InAppUpdateDownloader.getDownloadedApk(context, release.version)
        if (cachedApk != null) {
            val installed = InAppUpdateDownloader.installApk(context, cachedApk)
            if (!installed && !InAppUpdateDownloader.canInstallPackages(context)) {
                Toast.makeText(
                    context,
                    context.getString(R.string.in_app_update_permission_required),
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(
                context,
                "بدأ تحميل التحديث في الخلفية داخل التطبيق…",
                Toast.LENGTH_SHORT
            ).show()
            InAppUpdateDownloader.startDownload(context, release)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = bannerUpdate != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            if (bannerUpdate != null) {
                InAppUpdateBanner(
                    release = bannerUpdate,
                    downloadStatus = downloadStatus,
                    onOpenDetails = { dialogExplicitlyOpened = true },
                    onStartDownload = { handleStartDownload(bannerUpdate) },
                    onInstall = {
                        val apk = (downloadStatus as? InAppDownloadStatus.Downloaded)?.apkFile
                            ?: InAppUpdateDownloader.getDownloadedApk(context, bannerUpdate.version)
                        if (apk != null) {
                            InAppUpdateDownloader.installApk(context, apk)
                        } else {
                            handleStartDownload(bannerUpdate)
                        }
                    },
                    onDismissBanner = {
                        hiddenBannerFingerprint = bannerUpdate.fingerprint
                    }
                )
            }
        }

        val contentModifier = if (bannerUpdate != null) {
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .consumeWindowInsets(WindowInsets.statusBars)
        } else {
            Modifier
                .weight(1f)
                .fillMaxWidth()
        }

        Box(modifier = contentModifier) {
            content()
        }
    }

    if (dialogUpdate != null) {
        InAppUpdateDialog(
            release = dialogUpdate,
            onUpdateNow = { handleStartDownload(dialogUpdate) },
            onLater = {
                dialogExplicitlyOpened = false
                ReleaseUpdateMonitor.dismissInAppPrompt(context, dialogUpdate.fingerprint)
            }
        )
    }
}

@Composable
private fun InAppUpdateBanner(
    release: AvailableReleaseUpdate,
    downloadStatus: InAppDownloadStatus,
    onOpenDetails: () -> Unit,
    onStartDownload: () -> Unit,
    onInstall: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val sizeText = remember(release.apkSizeBytes) { release.formattedSizeArabic() }
    val isDownloading = downloadStatus is InAppDownloadStatus.Downloading && downloadStatus.version == release.version
    val isDownloaded = downloadStatus is InAppDownloadStatus.Downloaded && downloadStatus.version == release.version

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("in_app_update_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDetails)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(GoldLuminous.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDownloaded) Icons.Filled.CheckCircle
                        else if (isDownloading) Icons.Filled.Downloading
                        else Icons.Filled.NewReleases,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isDownloaded) {
                            "اكتمل تحميل التحديث v${release.version} — اضغط للتثبيت"
                        } else if (isDownloading) {
                            val percent = (downloadStatus as InAppDownloadStatus.Downloading).progressPercent
                            "جارٍ تحميل التحديث v${release.version} ($percent%)"
                        } else if (sizeText != null) {
                            "${stringResource(R.string.in_app_update_banner_title, release.version)} • $sizeText"
                        } else {
                            stringResource(R.string.in_app_update_banner_title, release.version)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isDownloading) {
                            val dl = downloadStatus as InAppDownloadStatus.Downloading
                            "${formatApkSizeArabic(dl.bytesDownloaded) ?: "0"} من ${formatApkSizeArabic(dl.totalBytes) ?: ""}"
                        } else {
                            stringResource(
                                R.string.in_app_update_banner_subtitle,
                                BuildConfig.VERSION_NAME
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isDownloaded) {
                    Button(
                        onClick = onInstall,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("in_app_update_banner_install_button")
                    ) {
                        Text(
                            text = stringResource(R.string.in_app_update_install_now),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (isDownloading) {
                    OutlinedButton(
                        onClick = onOpenDetails,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "عرض",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                } else {
                    Button(
                        onClick = onStartDownload,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("in_app_update_banner_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_notification_action),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onDismissBanner,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag("in_app_update_banner_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cancel)
                    )
                }
            }

            if (isDownloading) {
                val dl = downloadStatus as InAppDownloadStatus.Downloading
                val progressFloat = if (dl.totalBytes > 0L) {
                    (dl.bytesDownloaded.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else null

                if (progressFloat != null) {
                    LinearProgressIndicator(
                        progress = { progressFloat },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InAppUpdateDialog(
    release: AvailableReleaseUpdate,
    onUpdateNow: (() -> Unit)? = null,
    onLater: () -> Unit
) {
    val context = LocalContext.current
    val downloadStatus by InAppUpdateDownloader.downloadStatusFlow.collectAsStateWithLifecycle()

    val formattedNotes = remember(release.releaseNotes) {
        formatReleaseNotesForUi(release.releaseNotes)
    }
    val sizeText = remember(release.apkSizeBytes) { release.formattedSizeArabic() }

    val canInstall = remember { InAppUpdateDownloader.canInstallPackages(context) }
    val cachedApk = remember(release.version) {
        InAppUpdateDownloader.getDownloadedApk(context, release.version)
    }

    val isDownloading = downloadStatus is InAppDownloadStatus.Downloading &&
        (downloadStatus as InAppDownloadStatus.Downloading).version == release.version
    val isDownloaded = (downloadStatus is InAppDownloadStatus.Downloaded &&
        (downloadStatus as InAppDownloadStatus.Downloaded).version == release.version) || cachedApk != null
    val isError = downloadStatus is InAppDownloadStatus.Error &&
        (downloadStatus as InAppDownloadStatus.Error).version == release.version

    val downloadedFile = (downloadStatus as? InAppDownloadStatus.Downloaded)?.apkFile ?: cachedApk

    // Auto-launch install if download just finished and app already has install permission
    LaunchedEffect(downloadStatus) {
        if (downloadStatus is InAppDownloadStatus.Downloaded) {
            val status = downloadStatus as InAppDownloadStatus.Downloaded
            if (status.version == release.version && InAppUpdateDownloader.canInstallPackages(context)) {
                InAppUpdateDownloader.installApk(context, status.apkFile)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isDownloaded -> MaterialTheme.colorScheme.primaryContainer
                            isError -> MaterialTheme.colorScheme.errorContainer
                            isDownloading -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isDownloaded -> Icons.Filled.CheckCircle
                        isError -> Icons.Filled.ErrorOutline
                        isDownloading -> Icons.Filled.Download
                        else -> Icons.Filled.SystemUpdate
                    },
                    contentDescription = null,
                    tint = when {
                        isDownloaded -> MaterialTheme.colorScheme.primary
                        isError -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when {
                        isDownloaded -> stringResource(R.string.in_app_update_install_now)
                        isDownloading -> stringResource(R.string.in_app_update_downloading)
                        isError -> "تعذر تحميل التحديث"
                        else -> stringResource(R.string.in_app_update_dialog_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Version comparison pill
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, GoldLuminous.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "الإصدار الحالي",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = "←",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "الإصدار الجديد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "v${release.version}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Download Progress / Status section
                if (isDownloading) {
                    val dl = downloadStatus as InAppDownloadStatus.Downloading
                    val downloadedStr = formatApkSizeArabic(dl.bytesDownloaded) ?: "0"
                    val totalStr = formatApkSizeArabic(dl.totalBytes) ?: ""

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "جارٍ التحميل المباشر داخل التطبيق…",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${dl.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (dl.totalBytes > 0L) {
                                val progressFloat = (dl.bytesDownloaded.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progressFloat },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                                Text(
                                    text = "$downloadedStr من $totalStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                            }

                            Text(
                                text = "يتم التحميل في الخلفية وسيبدأ التثبيت تلقائياً فور الاكتمال.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (isDownloaded) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.in_app_update_download_completed),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Text(
                                text = "حزمة التحديث جاهزة للتثبيت المباشر فوق النسخة الحالية دون فقدان أي بيانات أو إعدادات.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!canInstall) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Security,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.in_app_update_permission_required),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (isError) {
                    val errMsg = (downloadStatus as InAppDownloadStatus.Error).message
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "فشل التحميل المباشر",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // What's new changelog
                Text(
                    text = "ما الجديد في هذا التحديث:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 180.dp)
                ) {
                    Text(
                        text = formattedNotes.ifBlank {
                            stringResource(R.string.in_app_update_no_notes)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }

                if (!isDownloading && !isDownloaded) {
                    Text(
                        text = buildString {
                            append("عند الضغط على «تحديث البرنامج الآن» سيتم تنزيل التحديث مباشرة")
                            if (sizeText != null) append(" ($sizeText)")
                            append(" داخل التطبيق في الخلفية، وفور انتهائه يُعرض عليك شاشة التثبيت للتحديث فوق النسخة الحالية دون فقدان بياناتك.")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            when {
                isDownloading -> {
                    Button(
                        onClick = { InAppUpdateDownloader.cancelDownload() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("in_app_update_cancel_button")
                    ) {
                        Text("إلغاء التحميل")
                    }
                }
                isDownloaded && downloadedFile != null -> {
                    if (!InAppUpdateDownloader.canInstallPackages(context)) {
                        Button(
                            onClick = { InAppUpdateDownloader.openInstallPermissionSettings(context) },
                            modifier = Modifier.testTag("in_app_update_grant_permission_button")
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.in_app_update_grant_permission))
                        }
                    } else {
                        Button(
                            onClick = { InAppUpdateDownloader.installApk(context, downloadedFile) },
                            modifier = Modifier.testTag("in_app_update_install_button")
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.in_app_update_install_now))
                        }
                    }
                }
                isError -> {
                    Button(
                        onClick = { InAppUpdateDownloader.startDownload(context, release) },
                        modifier = Modifier.testTag("in_app_update_retry_button")
                    ) {
                        Text(stringResource(R.string.in_app_update_retry))
                    }
                }
                else -> {
                    Button(
                        onClick = {
                            if (onUpdateNow != null) {
                                onUpdateNow()
                            } else {
                                InAppUpdateDownloader.startDownload(context, release)
                            }
                        },
                        modifier = Modifier.testTag("in_app_update_download_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.in_app_update_now))
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isError) {
                    TextButton(
                        onClick = {
                            ReleaseUpdateMonitor.openUpdateDownload(context, release)
                        }
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("عبر المتصفح")
                    }
                }
                TextButton(
                    onClick = onLater,
                    modifier = Modifier.testTag("in_app_update_later_button")
                ) {
                    Text(
                        if (isDownloading) "متابعة في الخلفية" else stringResource(R.string.in_app_update_later)
                    )
                }
            }
        }
    )
}
