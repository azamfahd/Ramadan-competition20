package com.example.presentation.screens.display

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.RamadanQuizApp
import com.example.data.preferences.LocalBroadcastRoomState
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.TeamLeaderAccount
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.GoldBurnished
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun TeamLeadersManagerCard(
    localBroadcastCode: String?,
    localBaseUrl: String?,
    isServerRunning: Boolean,
    defaultTeam1Name: String,
    defaultTeam2Name: String,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val container = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container
    } ?: return

    val roomPrefs = container.localBroadcastRoomPrefs
    val lanManager = container.lanSessionManager
    val localState by roomPrefs.stateFlow.collectAsStateWithLifecycle(initialValue = LocalBroadcastRoomState())

    val savedSlot1 = localState.cachedTeamLeaders.firstOrNull { it.slot == 1 }
    val savedSlot2 = localState.cachedTeamLeaders.firstOrNull { it.slot == 2 }

    var lastSavedCredentials by remember { mutableStateOf<Map<Int, Triple<String, String, String>>>(emptyMap()) }

    fun saveLeader(
        slot: Int,
        teamName: String,
        leaderName: String,
        rawPassword: String
    ): String? {
        val cleanTeam = teamName.trim().ifBlank { "الفريق $slot" }
        val cleanLeader = leaderName.trim()
        val cleanPass = rawPassword.trim()
        val existing = localState.cachedTeamLeaders.firstOrNull { it.slot == slot }

        if (cleanLeader.length < 2) {
            return "أدخل اسم رئيس الفريق (حرفين على الأقل)."
        }
        if (existing == null) {
            RoomSecurityCrypto.validateTeamLeaderPassword(cleanPass)?.let { return it }
        }
        if (existing != null && cleanPass.isNotBlank()) {
            RoomSecurityCrypto.validateTeamLeaderPassword(cleanPass)?.let { return it }
        }

        val salt: String
        val hash: String
        if (cleanPass.isNotBlank()) {
            salt = RoomSecurityCrypto.generateSalt()
            hash = RoomSecurityCrypto.hashPin(salt, cleanPass)
        } else if (existing != null) {
            salt = existing.passwordSalt
            hash = existing.passwordHash
        } else {
            return "كلمة المرور مطلوبة عند إنشاء حساب رئيس فريق جديد."
        }

        val newAccount = TeamLeaderAccount(
            slot = slot,
            teamName = cleanTeam,
            leaderName = cleanLeader,
            normalizedLeaderName = RoomSecurityCrypto.normalizeMemberName(cleanLeader),
            passwordSalt = salt,
            passwordHash = hash,
            isActive = true,
            updatedAtMillis = System.currentTimeMillis()
        )
        val updatedList = localState.cachedTeamLeaders
            .filterNot { it.slot == slot }
            .plus(newAccount)
            .sortedBy { it.slot }

        scope.launch {
            roomPrefs.saveTeamLeaders(updatedList)
            lanManager.syncTeamLeaders(updatedList)
            if (cleanPass.isNotBlank()) {
                lastSavedCredentials = lastSavedCredentials + (slot to Triple(cleanTeam, cleanLeader, cleanPass))
            }
            onMessage("تم حفظ بيانات رئيس $cleanTeam ($cleanLeader) بنجاح")
        }
        return null
    }

    fun buildInviteText(teamName: String, leaderName: String, password: String): String = buildString {
        appendLine("🏆 بيانات دخول رئيس الفريق — المسابقة الرمضانية")
        appendLine("الفريق: $teamName")
        appendLine("اسم رئيس الفريق: $leaderName")
        if (password.isNotBlank()) appendLine("كلمة المرور: $password")
        if (!localBroadcastCode.isNullOrBlank()) appendLine("رمز البث المحلي: $localBroadcastCode")
        if (!localBaseUrl.isNullOrBlank()) appendLine("رابط البث المحلي: $localBaseUrl")
        appendLine("طريقة الدخول: ثبّت التطبيق ثم اختر تبويبة (رئيس الفريق) وأدخل الرمز والاسم وكلمة المرور.")
        appendLine("⚠️ تنبيه: هذه البيانات والرابط خاصة بالقاعة فقط — يُمنع مشاركتها علناً.")
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, GoldBurnished.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GoldBurnished.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = GoldBurnished,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "حسابات رؤساء الفرق (دخول محلي)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "أنشئ اسماً وكلمة مرور لرئيس كل فريق ليدخلا من تبويبة (رئيس الفريق) على أجهزتهم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isServerRunning && !localBroadcastCode.isNullOrBlank()) {
                Surface(
                    color = SuccessGreen.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "رمز البث المحلي الجاهز للفرق والمشاهدين",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = localBroadcastCode,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(localBroadcastCode))
                                onMessage("تم نسخ رمز البث المحلي: $localBroadcastCode")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("team_leaders_copy_local_code_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ رمز البث المحلي")
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "شغّل البث المحلي بالأعلى لتوليد رمز البث المحلي (LB-...) الخاص برؤساء الفرق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider()

            TeamLeaderSlotEditor(
                slot = 1,
                slotLabel = "رئيس الفريق الأول",
                defaultTeamName = savedSlot1?.teamName?.ifBlank { defaultTeam1Name } ?: defaultTeam1Name.ifBlank { "الفريق الأول" },
                savedAccount = savedSlot1,
                lastSavedCredential = lastSavedCredentials[1],
                onSave = { team, leader, pass -> saveLeader(1, team, leader, pass) },
                onCopyInvite = { team, leader, pass ->
                    clipboard.setText(AnnotatedString(buildInviteText(team, leader, pass)))
                    onMessage("تم نسخ بطاقة دخول رئيس $team")
                },
                onShareInvite = { team, leader, pass ->
                    val text = buildInviteText(team, leader, pass)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "مشاركة بيانات رئيس $team"))
                    }.onFailure {
                        clipboard.setText(AnnotatedString(text))
                        onMessage("تم نسخ بطاقة الدخول إلى الحافظة")
                    }
                }
            )

            HorizontalDivider()

            TeamLeaderSlotEditor(
                slot = 2,
                slotLabel = "رئيس الفريق الثاني",
                defaultTeamName = savedSlot2?.teamName?.ifBlank { defaultTeam2Name } ?: defaultTeam2Name.ifBlank { "الفريق الثاني" },
                savedAccount = savedSlot2,
                lastSavedCredential = lastSavedCredentials[2],
                onSave = { team, leader, pass -> saveLeader(2, team, leader, pass) },
                onCopyInvite = { team, leader, pass ->
                    clipboard.setText(AnnotatedString(buildInviteText(team, leader, pass)))
                    onMessage("تم نسخ بطاقة دخول رئيس $team")
                },
                onShareInvite = { team, leader, pass ->
                    val text = buildInviteText(team, leader, pass)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, "مشاركة بيانات رئيس $team"))
                    }.onFailure {
                        clipboard.setText(AnnotatedString(text))
                        onMessage("تم نسخ بطاقة الدخول إلى الحافظة")
                    }
                }
            )
        }
    }
}

@Composable
private fun TeamLeaderSlotEditor(
    slot: Int,
    slotLabel: String,
    defaultTeamName: String,
    savedAccount: TeamLeaderAccount?,
    lastSavedCredential: Triple<String, String, String>?,
    onSave: (teamName: String, leaderName: String, password: String) -> String?,
    onCopyInvite: (teamName: String, leaderName: String, password: String) -> Unit,
    onShareInvite: (teamName: String, leaderName: String, password: String) -> Unit
) {
    var teamName by remember(defaultTeamName) { mutableStateOf(defaultTeamName) }
    var leaderName by remember(savedAccount?.leaderName) { mutableStateOf(savedAccount?.leaderName.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(savedAccount?.teamName) {
        savedAccount?.teamName?.takeIf { it.isNotBlank() }?.let { updated ->
            teamName = updated
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = slotLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (savedAccount != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SuccessGreen.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "مفعّل",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = teamName,
            onValueChange = { teamName = it.take(50); errorMsg = null },
            label = { Text("اسم الفريق") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("team_leader_slot_${slot}_team_input")
        )

        OutlinedTextField(
            value = leaderName,
            onValueChange = { leaderName = it.take(60); errorMsg = null },
            label = { Text("اسم رئيس الفريق (يستخدمه للدخول)") },
            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("team_leader_slot_${slot}_name_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(16); errorMsg = null },
                label = {
                    Text(if (savedAccount == null) "رمز الدخول (6 أرقام غير مكررة)" else "رمز دخول جديد (6 أرقام، اختياري)")
                },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showPassword = !showPassword },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPassword) "إخفاء" else "إظهار"
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("team_leader_slot_${slot}_password_input")
            )
            OutlinedButton(
                onClick = {
                    password = RoomSecurityCrypto.generatePin(6)
                    showPassword = true
                    errorMsg = null
                },
                modifier = Modifier
                    .height(56.dp)
                    .testTag("team_leader_slot_${slot}_generate_password_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "توليد رمز قوي", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("توليد")
            }
        }

        AnimatedVisibility(visible = !errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = ErrorCrimson
            )
        }

        Button(
            onClick = { errorMsg = onSave(teamName, leaderName, password) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("team_leader_slot_${slot}_save_button")
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (savedAccount == null) "حفظ بيانات $slotLabel" else "تحديث بيانات $slotLabel")
        }

        lastSavedCredential?.let { (tName, lName, pass) ->
            Surface(
                color = SuccessGreen.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "بطاقة دخول $tName",
                            style = MaterialTheme.typography.labelLarge,
                            color = SuccessGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الاسم: $lName • كلمة المرور: $pass",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row {
                        IconButton(
                            onClick = { onCopyInvite(tName, lName, pass) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ بطاقة الدخول")
                        }
                        IconButton(
                            onClick = { onShareInvite(tName, lName, pass) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة بطاقة الدخول")
                        }
                    }
                }
            }
        }
    }
}
