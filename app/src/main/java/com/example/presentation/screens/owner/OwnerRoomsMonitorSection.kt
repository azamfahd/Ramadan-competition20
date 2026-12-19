package com.example.presentation.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.RamadanQuizApp
import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.CompetitionRoom
import com.example.domain.model.RoomStatus
import com.example.presentation.common.components.EmptyState
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private enum class OwnerRoomFilter(val label: String) {
    ALL("الكل"),
    LIVE("مباشر الآن"),
    OFFLINE("متوقف"),
    SUSPENDED("موقوف من المالك")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerRoomsMonitorSection(
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) {
        (context.applicationContext as? RamadanQuizApp)?.container?.competitionRoomRepository
    } ?: return

    var rooms by remember { mutableStateOf<List<CompetitionRoom>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf(OwnerRoomFilter.ALL) }
    var suspendTarget by remember { mutableStateOf<CompetitionRoom?>(null) }

    LaunchedEffect(Unit) {
        repo.observeAllRoomsForOwner()
            .catch { err ->
                errorMsg = ArabicErrorMapper.describe(err)
            }
            .collect {
                errorMsg = null
                rooms = it
            }
    }

    val filtered = remember(rooms, selectedFilter) {
        when (selectedFilter) {
            OwnerRoomFilter.ALL -> rooms
            OwnerRoomFilter.LIVE -> rooms.filter { it.isLive && it.status == RoomStatus.ACTIVE }
            OwnerRoomFilter.OFFLINE -> rooms.filter { !it.isLive && it.status == RoomStatus.ACTIVE }
            OwnerRoomFilter.SUSPENDED -> rooms.filter { it.status == RoomStatus.SUSPENDED }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RoomMetric("إجمالي الغرف", rooms.size.toString())
                    RoomMetric("مباشر الآن", rooms.count { it.isLive && it.status == RoomStatus.ACTIVE }.toString(), SuccessGreen)
                    RoomMetric("موقوفة", rooms.count { it.status == RoomStatus.SUSPENDED }.toString(), ErrorCrimson)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OwnerRoomFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            item {
                Text(errorMsg.orEmpty(), color = ErrorCrimson, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.Storage,
                    title = "لا توجد غرف مطابقة",
                    subtitle = "عندما يولّد مديرو المسابقات معرف قاعدة البيانات ورابط البث ستظهر جميع الغرف هنا للمراقبة والتحكم."
                )
            }
        } else {
            items(filtered, key = { it.roomId }) { room ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(
                        1.dp,
                        when {
                            room.status == RoomStatus.SUSPENDED -> ErrorCrimson.copy(alpha = 0.55f)
                            room.isLive -> SuccessGreen.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.competitionName.ifBlank { "مسابقة بدون عنوان" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "المدير: ${room.managerName} • أعضاء اللجنة: ${room.committeeCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = when {
                                    room.status == RoomStatus.SUSPENDED -> ErrorCrimson
                                    room.isLive -> SuccessGreen
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = when {
                                        room.status == RoomStatus.SUSPENDED -> "موقوفة"
                                        room.isLive -> "مباشر"
                                        else -> "متوقفة"
                                    },
                                    color = if (room.isLive || room.status == RoomStatus.SUSPENDED)
                                        MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = room.roomId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(room.cloudBroadcastUrl.ifBlank { room.roomId }))
                                        onMessage("تم نسخ رابط الغرفة ${room.roomId}")
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ رابط الغرفة")
                                }
                            }
                        }

                        if (room.suspensionReason.isNotBlank() && room.status == RoomStatus.SUSPENDED) {
                            Text(
                                text = "سبب الإيقاف: ${room.suspensionReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorCrimson
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (room.isLive && room.status == RoomStatus.ACTIVE) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            repo.ownerSetRoomStatus(room.roomId, RoomStatus.ACTIVE, forceStopLive = true)
                                                .onSuccess { onMessage("تم إيقاف البث للغرفة ${room.roomId}") }
                                                .onFailure { onMessage(ArabicErrorMapper.describe(it)) }
                                        }
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إيقاف البث")
                                }
                            }

                            if (room.status == RoomStatus.SUSPENDED) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            repo.ownerSetRoomStatus(room.roomId, RoomStatus.ACTIVE, reason = "")
                                                .onSuccess { onMessage("تم إعادة تفعيل الغرفة ${room.roomId}") }
                                                .onFailure { onMessage(ArabicErrorMapper.describe(it)) }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("فك التجميد")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { suspendTarget = room },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                                    modifier = Modifier.height(48.dp).testTag("owner_suspend_room_${room.roomId}")
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تجميد الغرفة")
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        repo.ownerRegenerateToken(room.roomId)
                                            .onSuccess { onMessage("تم تجديد رمز رابط البث للغرفة ${room.roomId}") }
                                            .onFailure { onMessage(ArabicErrorMapper.describe(it)) }
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تجديد الرابط")
                            }
                        }
                    }
                }
            }
        }
    }

    suspendTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { suspendTarget = null },
            title = { Text("تجميد غرفة ${target.roomId}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("سبب الإيقاف (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    onClick = {
                        suspendTarget = null
                        scope.launch {
                            repo.ownerSetRoomStatus(
                                roomId = target.roomId,
                                status = RoomStatus.SUSPENDED,
                                reason = reason.ifBlank { "تم إيقاف الغرفة من قِبل مالك البرنامج" },
                                forceStopLive = true
                            ).onSuccess {
                                onMessage("تم تجميد الغرفة ${target.roomId} وإيقاف البث")
                            }.onFailure {
                                onMessage(ArabicErrorMapper.describe(it))
                            }
                        }
                    }
                ) {
                    Text("تجميد الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { suspendTarget = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun RoomMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
