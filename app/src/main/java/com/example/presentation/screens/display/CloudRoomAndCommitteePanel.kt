package com.example.presentation.screens.display

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.data.preferences.LocalBroadcastRoomState
import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.CommitteeActionStatus
import com.example.domain.model.CommitteeMember
import com.example.domain.model.CommitteePermissions
import com.example.domain.model.CompetitionRoom
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.RoomStatus
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.GoldBurnished
import com.example.presentation.theme.SuccessGreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class CloudPanelSection {
    BROADCAST_ONLY,
    COMMITTEE_ONLY
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudRoomAndCommitteePanel(
    lanTvUrl: String?,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    section: CloudPanelSection = CloudPanelSection.BROADCAST_ONLY,
    onOpenBroadcastTab: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val container = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container
    } ?: return

    val roomRepo = container.competitionRoomRepository
    val roomPrefs = container.localBroadcastRoomPrefs
    val lanManager = container.lanSessionManager
    val localState by roomPrefs.stateFlow.collectAsStateWithLifecycle(initialValue = LocalBroadcastRoomState())
    val settingsRepo = container.repositories.settingsRepository

    val firebaseUser = remember { runCatching { Firebase.auth.currentUser }.getOrNull() }
    val managerUid = firebaseUser?.uid
        ?: "device_${container.deviceSignatureInfo.deviceSignatureKey}"
    val managerName = firebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: "مدير المسابقة"

    var remoteRoom by remember { mutableStateOf<CompetitionRoom?>(null) }
    var committeeMembers by remember { mutableStateOf<List<CommitteeMember>>(emptyList()) }
    var isWorking by remember { mutableStateOf(false) }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<CommitteeMember?>(null) }
    var lastIssuedPin by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<CommitteeMember?>(null) }

    val activeRoomId = localState.activeRoomId
    val isLive = remoteRoom?.isLive ?: localState.isCloudLive
    val isSuspended = remoteRoom?.status == RoomStatus.SUSPENDED

    LaunchedEffect(activeRoomId) {
        if (activeRoomId.isNotBlank()) {
            roomRepo.observeRoom(activeRoomId)
                .catch { emit(null) }
                .collect { room ->
                    remoteRoom = room
                    if (room != null) {
                        val isRoomSuspended = room.status == RoomStatus.SUSPENDED
                        roomPrefs.saveRoom(
                            roomId = room.roomId,
                            token = room.broadcastToken,
                            cloudUrl = room.cloudBroadcastUrl,
                            isLive = if (isRoomSuspended) false else room.isLive,
                            allowCommitteeJoin = if (isRoomSuspended) false else room.allowCommitteeJoin
                        )
                        lanManager.setRoomSuspensionLock(
                            locked = isRoomSuspended,
                            reason = room.suspensionReason
                        )
                        if (!isRoomSuspended) {
                            lanManager.setBroadcastLive(room.isLive)
                        }
                    }
                }
        }
    }

    LaunchedEffect(activeRoomId) {
        if (activeRoomId.isNotBlank()) {
            roomRepo.observeCommitteeMembers(activeRoomId)
                .catch { emit(localState.cachedCommitteeMembers) }
                .collect { list ->
                    committeeMembers = list
                    roomPrefs.saveCachedCommitteeMembers(list)
                }
        } else {
            committeeMembers = localState.cachedCommitteeMembers
        }
    }

    fun generateNewRoom() {
        if (isWorking) return
        scope.launch {
            isWorking = true
            val settings = runCatching { settingsRepo.observeSettings().first() }.getOrNull()
            val result = roomRepo.createRoom(
                managerUid = managerUid,
                managerName = managerName,
                competitionName = settings?.competitionName ?: "المسابقة الرمضانية",
                organizerName = settings?.organizerName.orEmpty(),
                lanBroadcastUrl = lanTvUrl.orEmpty()
            )
            result.fold(
                onSuccess = { room ->
                    roomPrefs.saveRoom(
                        roomId = room.roomId,
                        token = room.broadcastToken,
                        cloudUrl = room.cloudBroadcastUrl,
                        isLive = false,
                        allowCommitteeJoin = true
                    )
                    lanManager.syncRoomConfig(room.roomId, room.broadcastToken, committeeMembers)
                    lanManager.setBroadcastLive(false)
                    remoteRoom = room
                    onMessage("تم توليد معرف المسابقة الجديد: ${room.roomId}")
                },
                onFailure = { err ->
                    onMessage(ArabicErrorMapper.describe(err, "room_create"))
                }
            )
            isWorking = false
        }
    }

    fun toggleLiveBroadcast() {
        if (isWorking) return
        if (activeRoomId.isBlank()) {
            onMessage("ولّد معرف قاعدة البيانات ورابط البث أولاً.")
            return
        }
        if (isSuspended) {
            onMessage("هذه الغرفة موقوفة من مالك البرنامج حالياً.")
            return
        }
        val nextLive = !isLive
        scope.launch {
            isWorking = true
            lanManager.setBroadcastLive(nextLive || lanManager.status.value.isRunning)
            roomPrefs.setCloudLive(nextLive)
            val snap = container.audienceDisplayHolder.snapshot.value
            val updateRes = roomRepo.updateRoomBroadcastState(
                roomId = activeRoomId,
                isLive = nextLive,
                lanBroadcastUrl = lanTvUrl
            )
            if (nextLive) {
                roomRepo.publishLiveSnapshot(
                    roomId = activeRoomId,
                    managerUid = managerUid,
                    isLive = true,
                    snapshot = snap,
                    buzzerWinnerName = lanManager.status.value.buzzerWinner?.teamName
                )
            }
            updateRes.fold(
                onSuccess = {
                    onMessage(
                        if (nextLive) "تم تشغيل البث المباشر للمشاهدين الآن!"
                        else "تم إيقاف البث — سيظهر للمشاهدين رسالة (البث لم يتم بعد)."
                    )
                },
                onFailure = {
                    onMessage(
                        if (nextLive) "تم تشغيل البث المحلي؛ تعذر تحديث الحالة السحابية مؤقتاً."
                        else "تم إيقاف البث المحلي."
                    )
                }
            )
            isWorking = false
        }
    }

    fun shareBroadcastBundle() {
        val cloudUrl = remoteRoom?.cloudBroadcastUrl?.ifBlank { localState.cloudBroadcastUrl }
            ?: localState.cloudBroadcastUrl
        val deepLink = if (activeRoomId.isNotBlank() && localState.broadcastToken.isNotBlank()) {
            BroadcastLinkParser.buildDeepLinkUrl(activeRoomId, localState.broadcastToken)
        } else ""
        val shareText = buildString {
            appendLine("🌙 بيانات البث المباشر الخارجي — المسابقة الرمضانية")
            if (activeRoomId.isNotBlank()) appendLine("معرف الغرفة: $activeRoomId")
            if (cloudUrl.isNotBlank()) appendLine("رابط البث الخارجي (عبر الإنترنت): $cloudUrl")
            if (deepLink.isNotBlank()) appendLine("رابط فتح مباشر داخل التطبيق: $deepLink")
            appendLine("⚠️ تنبيه أمني: رابط الغرفة خاص بالحضور والمصرّح لهم فقط — لا تشاركه علناً.")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "مشاركة رابط البث"))
        }.onFailure {
            clipboard.setText(AnnotatedString(shareText))
            onMessage("تم نسخ بيانات البث إلى الحافظة.")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Cloud Room ID, Broadcast Link, and Live Broadcast Toggle
        if (section == CloudPanelSection.BROADCAST_ONLY) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isLive && !isSuspended) {
                    SuccessGreen.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            border = BorderStroke(
                1.dp,
                when {
                    isSuspended -> ErrorCrimson.copy(alpha = 0.6f)
                    isLive -> SuccessGreen.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = if (isLive) SuccessGreen else MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "البث الخارجي السحابي (عبر الإنترنت)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "بث متزامن لحظياً مع العرض المحلي ويشرف عليه مالك البرنامج",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = when {
                            isSuspended -> ErrorCrimson
                            isLive -> SuccessGreen
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when {
                                isSuspended -> "موقوفة"
                                isLive -> "مباشر"
                                else -> "غير متصل"
                            },
                            color = if (isLive || isSuspended) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (isSuspended) {
                    Surface(
                        color = ErrorCrimson.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = remoteRoom?.suspensionReason?.ifBlank {
                                "تم إيقاف هذه الغرفة من قِبل مالك البرنامج."
                            } ?: "تم إيقاف هذه الغرفة من قِبل مالك البرنامج.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (activeRoomId.isBlank()) {
                    Text(
                        text = "لم يتم توليد معرف خاص بمسابقتك بعد. اضغط بالأسفل لتوليد معرف عشوائي ورابط بث للمشاهدين وأعضاء لجنة التحكيم.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { generateNewRoom() },
                        enabled = !isWorking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_room_id_button")
                    ) {
                        if (isWorking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("توليد معرف المسابقة ورابط البث", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("معرف قاعدة البيانات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = activeRoomId,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeRoomId))
                                    onMessage("تم نسخ معرف قاعدة البيانات")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ المعرف")
                            }
                        }
                    }

                    val effectiveCloudUrl = remoteRoom?.cloudBroadcastUrl?.ifBlank { localState.cloudBroadcastUrl }
                        ?: localState.cloudBroadcastUrl
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("رابط البث للمشاهدين (السحابي)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = effectiveCloudUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 2
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(effectiveCloudUrl))
                                    onMessage("تم نسخ رابط البث")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ رابط البث")
                            }
                        }
                    }

                    Button(
                        onClick = { toggleLiveBroadcast() },
                        enabled = !isWorking && !isSuspended,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) ErrorCrimson else SuccessGreen
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("toggle_cloud_live_button")
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLive) "إيقاف البث المباشر" else "تشغيل البث المباشر للمشاهدين",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { shareBroadcastBundle() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_cloud_broadcast_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة الرابط")
                        }
                        OutlinedButton(
                            onClick = { showRegenerateConfirm = true },
                            enabled = !isWorking,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("regenerate_room_id_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("معرف جديد")
                        }
                    }
                }
            }
        }

        }

        // Card 2: Committee Members & Granular Permissions
        if (section == CloudPanelSection.COMMITTEE_ONLY) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = GoldBurnished)
                        Column {
                            Text(
                                text = "لجنة التحكيم وصلاحيات الأعضاء (اختياري)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يمكنك تشغيل المسابقة والبث بمفردك أو إضافة أعضاء اللجنة مع PIN وصلاحيات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (activeRoomId.isBlank()) {
                                onMessage("قم بتوليد معرف قاعدة البيانات أولاً قبل إضافة أعضاء اللجنة.")
                            } else {
                                editingMember = null
                                showAddEditDialog = true
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_committee_member_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة عضو")
                    }
                }

                if (activeRoomId.isBlank() && onOpenBroadcastTab != null) {
                    Surface(
                        color = GoldBurnished.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, GoldBurnished.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "لإضافة أعضاء لجنة التحكيم السحابية، ولّد معرف المسابقة أولاً من تبويبة (البث المباشر للمشاهدين).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onOpenBroadcastTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("committee_go_to_broadcast_tab_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("الانتقال لتبويبة البث المباشر لتوليد المعرف")
                            }
                        }
                    }
                }

                if (activeRoomId.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "السماح بدخول أعضاء اللجنة الآن",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = remoteRoom?.allowCommitteeJoin ?: localState.allowCommitteeJoin,
                            onCheckedChange = { allowed ->
                                scope.launch {
                                    roomPrefs.setAllowCommitteeJoin(allowed)
                                    roomRepo.updateAllowCommitteeJoin(activeRoomId, allowed)
                                        .onSuccess {
                                            onMessage(if (allowed) "تم فتح دخول لجنة التحكيم" else "تم إغلاق دخول لجنة التحكيم مؤقتاً")
                                        }
                                        .onFailure { err ->
                                            roomPrefs.setAllowCommitteeJoin(!allowed)
                                            onMessage(ArabicErrorMapper.describe(err))
                                        }
                                }
                            },
                            modifier = Modifier.testTag("allow_committee_join_switch")
                        )
                    }
                }

                lastIssuedPin?.let { (memberName, pinCode) ->
                    Surface(
                        color = SuccessGreen.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تم حفظ العضو: $memberName",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen
                                )
                                Text(
                                    text = "رمز PIN: $pinCode • شارك بطاقة الدخول معه الآن",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cloudUrl = remoteRoom?.cloudBroadcastUrl?.ifBlank { localState.cloudBroadcastUrl }
                                        ?: localState.cloudBroadcastUrl
                                    val invite = buildString {
                                        appendLine("⚖️ بطاقة دخول عضو لجنة التحكيم")
                                        appendLine("الاسم: $memberName")
                                        appendLine("معرف قاعدة البيانات: $activeRoomId")
                                        appendLine("رابط البث: $cloudUrl")
                                        if (!lanTvUrl.isNullOrBlank()) appendLine("رابط الشبكة المحلية: $lanTvUrl")
                                        appendLine("رمز التحقق (PIN): $pinCode")
                                        appendLine("⚠️ تنبيه: احتفظ برمز التحقق ورابط الغرفة داخل نطاق القاعة فقط.")
                                    }
                                    clipboard.setText(AnnotatedString(invite))
                                    onMessage("تم نسخ بطاقة دخول $memberName")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ بطاقة الدخول")
                            }
                        }
                    }
                }

                HorizontalDivider()

                if (committeeMembers.isEmpty()) {
                    Text(
                        text = "لا يوجد أعضاء في لجنة التحكيم حالياً — هذه الميزة اختيارية ويمكنك إدارة المسابقة والبث المباشر مباشرة بدون إضافة أي عضو.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        committeeMembers.forEach { member ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (member.isActive) MaterialTheme.colorScheme.outlineVariant
                                    else ErrorCrimson.copy(alpha = 0.4f)
                                ),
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
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = member.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = member.permissions.summaryArabic(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = if (member.isActive) SuccessGreen.copy(alpha = 0.15f)
                                            else ErrorCrimson.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (member.isActive) "مفعّل" else "معطّل",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (member.isActive) SuccessGreen else ErrorCrimson,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                editingMember = member
                                                showAddEditDialog = true
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تعديل الصلاحيات")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    roomRepo.setCommitteeMemberActive(activeRoomId, member, !member.isActive)
                                                        .onSuccess {
                                                            onMessage(
                                                                if (!member.isActive) "تم تفعيل ${member.displayName}"
                                                                else "تم تعطيل ${member.displayName}"
                                                            )
                                                        }
                                                        .onFailure { err ->
                                                            onMessage(ArabicErrorMapper.describe(err))
                                                        }
                                                }
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(if (member.isActive) "تعطيل" else "تفعيل")
                                        }
                                        IconButton(
                                            onClick = { deleteTarget = member },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف العضو", tint = ErrorCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showRegenerateConfirm) {
        ConfirmDialog(
            title = "توليد معرف جديد؟",
            message = "سيتم إنشاء معرف قاعدة بيانات ورابط بث جديدَين، ولن يعمل الرابط القديم للمشاهدين أو لجنة التحكيم.",
            confirmText = "توليد الآن",
            onConfirm = {
                showRegenerateConfirm = false
                generateNewRoom()
            },
            onDismiss = { showRegenerateConfirm = false }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "حذف عضو اللجنة؟",
            message = "سيتم حذف «${target.displayName}» وإلغاء صلاحيته فوراً.",
            confirmText = "حذف",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    roomRepo.deleteCommitteeMember(activeRoomId, target.memberId)
                        .onSuccess { onMessage("تم حذف ${target.displayName}") }
                        .onFailure { err -> onMessage(ArabicErrorMapper.describe(err)) }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showAddEditDialog) {
        CommitteeMemberDialog(
            existing = editingMember,
            onDismiss = { showAddEditDialog = false },
            onSave = { name, pin, perms ->
                showAddEditDialog = false
                scope.launch {
                    val res = roomRepo.upsertCommitteeMember(
                        roomId = activeRoomId,
                        managerUid = managerUid,
                        displayName = name,
                        rawPin = pin,
                        permissions = perms,
                        isActive = editingMember?.isActive ?: true,
                        existingMember = editingMember
                    )
                    res.fold(
                        onSuccess = { saved ->
                            if (pin.isNotBlank()) {
                                lastIssuedPin = saved.displayName to pin
                            }
                            onMessage("تم حفظ صلاحيات العضو: ${saved.displayName}")
                        },
                        onFailure = { err ->
                            onMessage(ArabicErrorMapper.describe(err))
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun CommitteeMemberDialog(
    existing: CommitteeMember?,
    onDismiss: () -> Unit,
    onSave: (name: String, pin: String, permissions: CommitteePermissions) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.displayName.orEmpty()) }
    var pin by remember(existing) {
        mutableStateOf(if (existing == null) RoomSecurityCrypto.generatePin(6) else "")
    }
    var perms by remember(existing) {
        mutableStateOf(existing?.permissions ?: CommitteePermissions.defaultJudge())
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "إضافة عضو لجنة التحكيم" else "تعديل عضو وصلاحيات",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); error = null },
                    label = { Text("اسم العضو") },
                    enabled = existing == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_committee_name_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { v ->
                            if (v.length <= 6 && v.all { it.isDigit() }) {
                                pin = v
                                error = null
                            }
                        },
                        label = {
                            Text(if (existing == null) "رمز PIN (6 أرقام غير مكررة)" else "تغيير PIN إلى 6 أرقام غير مكررة (اختياري)")
                        },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("dialog_committee_pin_input")
                    )
                    IconButton(
                        onClick = { pin = RoomSecurityCrypto.generatePin(6); error = null },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "توليد PIN عشوائي")
                    }
                }

                Text(
                    text = "يُفضّل استخدام رمز من 6 أرقام غير مكررة وعدم مشاركة رابط الغرفة علناً خارج القاعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("الصلاحيات الممنوحة لهذا العضو:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                PermissionSwitchRow("إدارة الجلسة وتبديل الفريق", perms.canManageSession) {
                    perms = perms.copy(canManageSession = it)
                }
                PermissionSwitchRow("التنقل وتغيير الأسئلة", perms.canSwitchQuestions) {
                    perms = perms.copy(canSwitchQuestions = it)
                }
                PermissionSwitchRow("التحكم بالمؤقت الزمني", perms.canControlTimer) {
                    perms = perms.copy(canControlTimer = it)
                }
                PermissionSwitchRow("رصد وتعديل النقاط", perms.canRecordScores) {
                    perms = perms.copy(canRecordScores = it)
                }
                PermissionSwitchRow("كشف أو إخفاء الإجابة للجمهور", perms.canRevealAnswer) {
                    perms = perms.copy(canRevealAnswer = it)
                }

                if (!error.isNullOrBlank()) {
                    Text(error.orEmpty(), color = ErrorCrimson, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanPin = pin.trim()
                    val pinError = when {
                        existing == null -> RoomSecurityCrypto.validateStrongSixDigitPin(cleanPin)
                        cleanPin.isNotBlank() -> RoomSecurityCrypto.validateStrongSixDigitPin(cleanPin)
                        else -> null
                    }
                    when {
                        cleanName.isBlank() -> error = "أدخل اسم العضو."
                        pinError != null -> error = pinError
                        else -> onSave(cleanName, cleanPin, perms)
                    }
                },
                modifier = Modifier.testTag("dialog_committee_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
