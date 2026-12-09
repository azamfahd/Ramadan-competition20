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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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

    val openDownload: (AvailableReleaseUpdate) -> Unit = { release ->
        dialogExplicitlyOpened = false
        ReleaseUpdateMonitor.dismissInAppPrompt(context, release.fingerprint)
        val launched = ReleaseUpdateMonitor.openUpdateDownload(context, release)
        if (!launched) {
            Toast.makeText(
                context,
                context.getString(R.string.in_app_update_download_failed),
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                context,
                "بدأ تنزيل التحديث في الخلفية — عند اكتماله من إشعار الهاتف اضغط تثبيت فوق النسخة الحالية.",
                Toast.LENGTH_LONG
            ).show()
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
                    onOpenDetails = { dialogExplicitlyOpened = true },
                    onUpdateNow = { openDownload(bannerUpdate) },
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
            onUpdateNow = { openDownload(dialogUpdate) },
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
    onOpenDetails: () -> Unit,
    onUpdateNow: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val sizeText = remember(release.apkSizeBytes) { release.formattedSizeArabic() }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("in_app_update_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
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
                    imageVector = Icons.Filled.NewReleases,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (sizeText != null) {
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
                    text = stringResource(
                        R.string.in_app_update_banner_subtitle,
                        BuildConfig.VERSION_NAME
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onUpdateNow,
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
    }
}

@Composable
fun InAppUpdateDialog(
    release: AvailableReleaseUpdate,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit
) {
    val formattedNotes = remember(release.releaseNotes) {
        formatReleaseNotesForUi(release.releaseNotes)
    }
    val sizeText = remember(release.apkSizeBytes) { release.formattedSizeArabic() }

    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.in_app_update_dialog_title),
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
                        .heightIn(min = 64.dp, max = 210.dp)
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

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("عند الضغط على «تحديث البرنامج الآن» سيتم تنزيل حزمة التحديث")
                        if (sizeText != null) append(" ($sizeText)")
                        append(" في الخلفية عبر متصفح الجهاز، وعند اكتمال التنزيل من شريط الإشعارات اضغط تثبيت ليُدمج التحديث فوق النسخة الحالية بدون تكرار التطبيق أو فقدان بياناتك.")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                modifier = Modifier.testTag("in_app_update_download_button")
            ) {
                Text(stringResource(R.string.in_app_update_now))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLater,
                modifier = Modifier.testTag("in_app_update_later_button")
            ) {
                Text(stringResource(R.string.in_app_update_later))
            }
        }
    )
}
