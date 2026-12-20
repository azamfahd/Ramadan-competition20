package com.example.presentation.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.DiscoveredLanRoom
import com.example.data.network.LocalTlsTrustRegistry
import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.LocalBroadcastCodeCodec
import com.example.domain.model.ParsedBroadcastLink
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

enum class EntryPortalMode {
    VIEWER,
    TEAM_LEADER
}

enum class AdminPanelTab {
    ACTIVATION,
    COMMITTEE
}

@Composable
fun RoleEntryModeSelector(
    selectedMode: EntryPortalMode,
    onModeSelected: (EntryPortalMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "اختر طريقة الدخول إلى المسابقة",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EntryModePill(
                label = "مشاهد البث",
                subtitle = "سحابي أو محلي",
                icon = Icons.Filled.Tv,
                selected = selectedMode == EntryPortalMode.VIEWER,
                onClick = { onModeSelected(EntryPortalMode.VIEWER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("entry_mode_viewer")
            )
            EntryModePill(
                label = "رئيس الفريق",
                subtitle = "بث محلي وجرس",
                icon = Icons.Filled.Groups,
                selected = selectedMode == EntryPortalMode.TEAM_LEADER,
                onClick = { onModeSelected(EntryPortalMode.TEAM_LEADER) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("entry_mode_team_leader")
            )
        }
    }
}

@Composable
fun AdminPanelModeSelector(
    selectedTab: AdminPanelTab,
    onTabSelected: (AdminPanelTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EntryModePill(
            label = "التفعيل والتجربة",
            subtitle = "3 أيام أو كمدير",
            icon = Icons.Filled.AdminPanelSettings,
            selected = selectedTab == AdminPanelTab.ACTIVATION,
            onClick = { onTabSelected(AdminPanelTab.ACTIVATION) },
            modifier = Modifier
                .weight(1f)
                .testTag("entry_mode_activation")
        )
        EntryModePill(
            label = "لجنة التحكيم",
            subtitle = "سحابي أو محلي",
            icon = Icons.Filled.Gavel,
            selected = selectedTab == AdminPanelTab.COMMITTEE,
            onClick = { onTabSelected(AdminPanelTab.COMMITTEE) },
            modifier = Modifier
                .weight(1f)
                .testTag("entry_mode_committee")
        )
    }
}

@Composable
private fun EntryModePill(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(64.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        shadowElevation = if (selected) 4.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TeamLeaderEntryCard(
    initialHostOrCode: String = "",
    discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    isDiscoveringRooms: Boolean = false,
    onRefreshDiscovery: () -> Unit = {},
    isLoading: Boolean,
    errorMessage: String?,
    onJoinTeamLeader: (hostOrCode: String, leaderName: String, password: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var hostOrCode by rememberSaveable(initialHostOrCode) { mutableStateOf(initialHostOrCode) }
    var leaderName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val parsedPreview = remember(hostOrCode) { BroadcastLinkParser.parse(hostOrCode) }
    val isLocalValid = parsedPreview is ParsedBroadcastLink.LocalLan

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "دخول رئيس الفريق (بث محلي)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "متصل مباشرة بجهاز مدير المسابقة عبر Wi-Fi دون الحاجة للإنترنت",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DiscoveredLanRoomsPanel(
                rooms = discoveredRooms,
                isDiscovering = isDiscoveringRooms,
                roleTag = "team_leader",
                selectedTarget = hostOrCode,
                onRefresh = onRefreshDiscovery,
                onSelectRoom = { room ->
                    if (room.useHttps && !room.tlsFingerprint.isNullOrBlank()) {
                        LocalTlsTrustRegistry.rememberHostFingerprint(room.hostIp, room.port, room.tlsFingerprint)
                    }
                    hostOrCode = room.localBroadcastCode ?: room.connectTargetUrl
                    localError = null
                }
            )

            OutlinedTextField(
                value = hostOrCode,
                onValueChange = {
                    hostOrCode = it
                    localError = null
                },
                label = { Text("رمز البث المحلي أو الرابط") },
                placeholder = { Text("LB-XXXX-XXXX-XXXX أو http://192.168.1.x:8080") },
                leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                hostOrCode = pasted.trim()
                                localError = null
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "لصق الرمز أو الرابط")
                    }
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_leader_host_input")
            )

            AnimatedVisibility(visible = isLocalValid) {
                DetectedLocalBadge(
                    text = "تم التعرف على عنوان البث المحلي (${(parsedPreview as? ParsedBroadcastLink.LocalLan)?.baseUrl.orEmpty()})"
                )
            }

            OutlinedTextField(
                value = leaderName,
                onValueChange = {
                    leaderName = it
                    localError = null
                },
                label = { Text("اسم رئيس الفريق") },
                placeholder = { Text("مطابق للاسم الذي أنشأه المدير") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_leader_name_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    localError = null
                },
                label = { Text("كلمة المرور الخاصة برئيس الفريق") },
                placeholder = { Text("أدخل كلمة المرور الصادرة من المدير") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_leader_password_input")
            )

            val shownError = localError ?: errorMessage
            AnimatedVisibility(visible = !shownError.isNullOrBlank()) {
                Surface(
                    color = ErrorCrimson.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = shownError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCrimson,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cleanHost = hostOrCode.trim()
                    val cleanName = leaderName.trim()
                    val cleanPass = password.trim()
                    when {
                        cleanHost.isBlank() -> localError = "أدخل رمز البث المحلي أو الرابط من شاشة المدير."
                        BroadcastLinkParser.parse(cleanHost) !is ParsedBroadcastLink.LocalLan -> {
                            localError = if (LocalBroadcastCodeCodec.looksLikeLocalCode(cleanHost)) {
                                "رمز البث المحلي غير مكتمل أو به خطأ. تأكد من الحروف والأرقام."
                            } else {
                                "أدخل رمز بث محلي صحيح (LB-...) أو رابطاً محلياً (http://192.168.x.x:8080)."
                            }
                        }
                        cleanName.isBlank() -> localError = "أدخل اسم رئيس الفريق."
                        cleanPass.isBlank() -> localError = "أدخل كلمة المرور الخاصة بك."
                        else -> {
                            localError = null
                            onJoinTeamLeader(cleanHost, cleanName, cleanPass)
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("team_leader_join_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ التحقق والاتصال محلياً…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Filled.Groups, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("دخول إلى شاشة رئيس الفريق", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ViewerEntryCard(
    initialUrl: String = "",
    discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    isDiscoveringRooms: Boolean = false,
    onRefreshDiscovery: () -> Unit = {},
    onOpenBroadcast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var broadcastUrl by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val parsed = remember(broadcastUrl) { BroadcastLinkParser.parse(broadcastUrl) }
    val isLocalDetected = parsed is ParsedBroadcastLink.LocalLan

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "الدخول كمشاهد للبث المباشر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اختر مسابقة مكتشفة على Wi-Fi أو أدخل الرابط/الرمز",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DiscoveredLanRoomsPanel(
                rooms = discoveredRooms,
                isDiscovering = isDiscoveringRooms,
                roleTag = "viewer",
                selectedTarget = broadcastUrl,
                onRefresh = onRefreshDiscovery,
                onSelectRoom = { room ->
                    if (room.useHttps && !room.tlsFingerprint.isNullOrBlank()) {
                        LocalTlsTrustRegistry.rememberHostFingerprint(room.hostIp, room.port, room.tlsFingerprint)
                    }
                    broadcastUrl = room.localBroadcastCode ?: room.connectTargetUrl
                    localError = null
                }
            )

            OutlinedTextField(
                value = broadcastUrl,
                onValueChange = {
                    broadcastUrl = it
                    localError = null
                },
                label = { Text("رابط البث أو رمز البث المحلي") },
                placeholder = { Text("LB-... أو http://192.168.1.x:8080/tv أو https://...") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                broadcastUrl = pasted.trim()
                                localError = null
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "لصق الرابط أو الرمز")
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("viewer_link_input")
            )

            AnimatedVisibility(visible = isLocalDetected) {
                DetectedLocalBadge(
                    text = "تم التعرف على البث المحلي (Wi-Fi) — سيتصل مباشرة بدون إنترنت"
                )
            }

            AnimatedVisibility(visible = !localError.isNullOrBlank()) {
                Text(
                    text = localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorCrimson
                )
            }

            Button(
                onClick = {
                    when (BroadcastLinkParser.parse(broadcastUrl)) {
                        ParsedBroadcastLink.Invalid -> {
                            localError = if (LocalBroadcastCodeCodec.looksLikeLocalCode(broadcastUrl)) {
                                "رمز البث المحلي غير صحيح. تأكد من جميع الحروف والأرقام."
                            } else {
                                "يرجى إدخال رابط بث صحيح أو رمز بث محلي (LB-...) أو معرف (RQ-XXXX)."
                            }
                        }
                        else -> {
                            localError = null
                            onOpenBroadcast(broadcastUrl.trim())
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("viewer_open_stream_button")
            ) {
                Icon(if (isLocalDetected) Icons.Filled.Wifi else Icons.Filled.Tv, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isLocalDetected) "دخول للبث المحلي الآن" else "دخول إلى البث المباشر",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CommitteeEntryCard(
    discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    isDiscoveringRooms: Boolean = false,
    onRefreshDiscovery: () -> Unit = {},
    isLoading: Boolean,
    errorMessage: String?,
    onJoinCommittee: (roomId: String, broadcastUrl: String, memberName: String, pin: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var roomId by rememberSaveable { mutableStateOf("") }
    var broadcastUrl by rememberSaveable { mutableStateOf("") }
    var memberName by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }

    val parsedUrl = remember(broadcastUrl) { BroadcastLinkParser.parse(broadcastUrl) }
    val isLocalMode = parsedUrl is ParsedBroadcastLink.LocalLan

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "دخول عضو إدارة المسابقة (لجنة التحكيم — اختياري)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اختر المسابقة المكتشفة على Wi-Fi أو الصق الرابط/الرمز (LB-...)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DiscoveredLanRoomsPanel(
                rooms = discoveredRooms,
                isDiscovering = isDiscoveringRooms,
                roleTag = "committee",
                selectedTarget = broadcastUrl,
                onRefresh = onRefreshDiscovery,
                onSelectRoom = { room ->
                    if (room.useHttps && !room.tlsFingerprint.isNullOrBlank()) {
                        LocalTlsTrustRegistry.rememberHostFingerprint(room.hostIp, room.port, room.tlsFingerprint)
                    }
                    broadcastUrl = room.localBroadcastCode ?: room.connectTargetUrl
                }
            )

            OutlinedTextField(
                value = broadcastUrl,
                onValueChange = {
                    broadcastUrl = it
                    val parsed = BroadcastLinkParser.parse(it)
                    if (roomId.isBlank() && parsed is ParsedBroadcastLink.CloudRoom) {
                        roomId = parsed.roomId
                    }
                },
                label = { Text("رابط البث أو رمز البث المحلي") },
                placeholder = { Text("رابط السحابة أو LB-... أو http://192.168.1.x:8080") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                broadcastUrl = pasted.trim()
                                val parsed = BroadcastLinkParser.parse(pasted)
                                if (roomId.isBlank() && parsed is ParsedBroadcastLink.CloudRoom) {
                                    roomId = parsed.roomId
                                }
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "لصق رابط أو رمز البث")
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("committee_broadcast_url_input")
            )

            AnimatedVisibility(visible = isLocalMode) {
                DetectedLocalBadge(
                    text = "اتصال محلي مباشر (Wi-Fi) — لا حاجة لإدخال معرف قاعدة البيانات"
                )
            }

            AnimatedVisibility(visible = !isLocalMode) {
                OutlinedTextField(
                    value = roomId,
                    onValueChange = { roomId = it.uppercase() },
                    label = { Text("معرف قاعدة البيانات") },
                    placeholder = { Text("RQ-7K4M-9X2P") },
                    leadingIcon = { Icon(Icons.Filled.Storage, contentDescription = null) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("committee_room_id_input")
                )
            }

            OutlinedTextField(
                value = memberName,
                onValueChange = { memberName = it },
                label = { Text("اسم عضو لجنة التحكيم") },
                placeholder = { Text("مطابق للاسم الذي أنشأه المدير") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("committee_member_name_input")
            )

            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    if (value.length <= 6 && value.all { it.isDigit() }) {
                        pin = value
                    }
                },
                label = { Text("رمز التحقق الشخصي (PIN)") },
                placeholder = { Text("6 أرقام غير مكررة") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("committee_pin_input")
            )

            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    color = ErrorCrimson.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCrimson,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val effectiveRoomId = if (isLocalMode) "" else roomId.trim()
                    onJoinCommittee(effectiveRoomId, broadcastUrl.trim(), memberName.trim(), pin.trim())
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("committee_join_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ التحقق والاتصال…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(if (isLocalMode) Icons.Filled.Wifi else Icons.Filled.Gavel, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLocalMode) "دخول محلي إلى لجنة التحكيم" else "دخول إلى لوحة لجنة التحكيم",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveredLanRoomsPanel(
    rooms: List<DiscoveredLanRoom>,
    isDiscovering: Boolean,
    roleTag: String,
    selectedTarget: String,
    onRefresh: () -> Unit,
    onSelectRoom: (DiscoveredLanRoom) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "الاكتشاف التلقائي على Wi-Fi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isDiscovering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${roleTag}_nsd_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "تحديث البحث التلقائي على Wi-Fi",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (rooms.isEmpty()) {
                Text(
                    text = "يبحث تلقائياً عن المسابقات النشطة في نفس شبكة Wi-Fi للانضمام بنقرة واحدة، أو أدخل الرمز (LB-...) يدوياً أدناه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rooms.forEachIndexed { index, room ->
                    val roomCode = room.localBroadcastCode
                    val isSelected = selectedTarget.isNotBlank() && (
                        selectedTarget.equals(roomCode, ignoreCase = true) ||
                            selectedTarget.startsWith(room.baseUrl, ignoreCase = true)
                        )
                    Surface(
                        onClick = { onSelectRoom(room) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            SuccessGreen.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("${roleTag}_nsd_room_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.competitionName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${room.hostIp}:${room.port}" +
                                        if (roomCode != null) " • $roomCode" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (room.useHttps) {
                                    SuccessGreen.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ) {
                                Text(
                                    text = if (room.useHttps) "HTTPS+WSS" else "HTTP سريع",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (room.useHttps) SuccessGreen else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectedLocalBadge(text: String) {
    Surface(
        color = SuccessGreen.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = SuccessGreen,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
