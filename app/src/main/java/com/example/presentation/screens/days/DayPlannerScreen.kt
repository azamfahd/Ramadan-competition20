package com.example.presentation.screens.days

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.di.appViewModel
import com.example.domain.model.Question
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenHelpIconButton
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPlannerScreen(
    initialDayId: Int? = null,
    onBackClick: () -> Unit,
    viewModel: DayPlannerViewModel = appViewModel {
        DayPlannerViewModel(
            initialDayId = initialDayId,
            getDays = it.useCases.getDays,
            getSections = it.useCases.getSections,
            getQuestions = it.useCases.getQuestions,
            plannerRepository = it.repositories.plannerRepository,
            auditRepository = it.repositories.auditRepository
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAutoDistributeDialog by remember { mutableStateOf(false) }
    var assignForDayId by remember { mutableStateOf<Int?>(null) }

    val selectedDayId = state.selectedDayId
    val secMap = remember(state.sections) { state.sections.associateBy { it.id } }
    val orderedSections = remember(state.sections) {
        if (state.sections.isNotEmpty()) {
            state.sections.sortedBy { it.sortOrder }.map { it.id to it.name }
        } else {
            (1..9).map { it to "فقرة $it" }
        }
    }
    BackHandler(enabled = selectedDayId != null) {
        viewModel.selectDay(null)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DayPlannerEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (selectedDayId != null) "خطة اليوم $selectedDayId" else "المخطط الشهري (30 يوماً)",
                onBack = {
                    if (selectedDayId != null) viewModel.selectDay(null) else onBackClick()
                },
                actions = {
                    ScreenHelpIconButton(
                        title = "دليل المخطط الشهري (30 يوماً)",
                        description = "يتيح لك المخطط تجهيز أسئلة كل يوم من أيام رمضان الـ 30 مسبقاً أو استخدام التوزيع الذكي.",
                        bullets = listOf(
                            "اختر أي يوم (1–30) لإضافة أسئلة محددة لكل فقرة فيه.",
                            "تُظهر الشاشة تنبيهاً تلقائياً إذا كان السؤال مكرراً أو مستخدماً في يوم آخر.",
                            "في حال عدم تخصيص أسئلة ليوم معين، تسحب الجلسة أسئلة جديدة من البنك العام تلقائياً."
                        ),
                        testTag = "planner_help_button"
                    )
                    if (selectedDayId != null) {
                        IconButton(onClick = { viewModel.clearDay(selectedDayId) }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "تفريغ اليوم")
                        }
                    } else {
                        IconButton(
                            onClick = { showAutoDistributeDialog = true },
                            modifier = Modifier.testTag("planner_auto_distribute_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "توزيع تلقائي")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (selectedDayId != null) {
                FloatingActionButton(
                    onClick = { assignForDayId = selectedDayId },
                    modifier = Modifier.testTag("planner_add_question_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "تخصيص سؤال لليوم")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.isLoading) {
                LoadingIndicator()
            } else if (selectedDayId == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    val preparedDays = (1..30).count { state.countForDay(it) >= 3 }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("جاهزية أيام الشهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("$preparedDays / 30 يوم", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { preparedDays / 30f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "اضغط على أي يوم لتخصيص أسئلته أو استخدم (✨) للتوزيع الذكي التلقائي على الأيام.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 148.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items((1..30).toList(), key = { it }) { dayNum ->
                            val count = state.countForDay(dayNum)
                            val (statusLabel, badgeColor) = when {
                                count >= 5 -> "جاهز" to SuccessGreen
                                count >= 1 -> "جزئي" to MaterialTheme.colorScheme.secondary
                                else -> "فارغ" to MaterialTheme.colorScheme.outline
                            }
                            Card(
                                onClick = { viewModel.selectDay(dayNum) },
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("planner_day_card_$dayNum")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("اليوم $dayNum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = badgeColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$count سؤال مخصص",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val dayAssignments = state.assignmentsForDay(selectedDayId)
                val qMap = remember(state.questions) { state.questions.associateBy { it.id } }

                if (dayAssignments.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("لا توجد أسئلة مخصصة لليوم $selectedDayId بعد", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "عند عدم وجود تخصيص، تستخدم الجلسة أسئلة البنك العامة تلقائياً. يمكنك تخصيص أسئلة محددة لهذا اليوم الآن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { assignForDayId = selectedDayId }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("تخصيص سؤال لليوم $selectedDayId")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp),
                        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(dayAssignments, key = { "${it.dayId}-${it.sectionId}-${it.questionId}" }) { a ->
                            val q = qMap[a.questionId]
                            val secName = secMap[a.sectionId]?.name ?: "فقرة ${a.sectionId}"
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "الفقرة ${a.sectionId}: $secName",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = q?.text ?: "سؤال #${a.questionId}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (q != null) {
                                            Text(
                                                text = "${q.questionType.labelAr} • ${q.answer}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeAssignment(a.dayId, a.sectionId, a.questionId) }
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "إزالة من اليوم", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog: Auto-Distribute Across Days
    if (showAutoDistributeDialog) {
        var perDay by remember { mutableIntStateOf(5) }
        var fixedSectionId by remember { mutableStateOf<Int?>(null) }
        var onlyEmptyDays by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAutoDistributeDialog = false },
            title = { Text("توزيع ذكي على الشهر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الأسئلة لكل يوم:")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { perDay = (perDay - 1).coerceAtLeast(1) }) {
                                Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                            }
                            Text("$perDay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { perDay = (perDay + 1).coerceAtMost(20) }) {
                                Icon(Icons.Filled.Add, contentDescription = "زيادة")
                            }
                        }
                    }

                    var secExp by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = secExp,
                        onExpandedChange = { secExp = !secExp }
                    ) {
                        OutlinedTextField(
                            value = fixedSectionId?.let { id ->
                                val secName = secMap[id]?.name?.takeIf { it.isNotBlank() }
                                if (secName != null) "الفقرة $id: $secName" else "الفقرة $id فقط"
                            } ?: "جميع الفقرات تلقائياً",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text("نطاق الفقرات") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = secExp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = secExp, onDismissRequest = { secExp = false }) {
                            DropdownMenuItem(
                                text = { Text("جميع الفقرات تلقائياً") },
                                onClick = {
                                    fixedSectionId = null
                                    secExp = false
                                }
                            )
                            orderedSections.forEach { (id, name) ->
                                val label = if (name.isNotBlank() && name != "فقرة $id") "الفقرة $id: $name" else "الفقرة $id"
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        fixedSectionId = id
                                        secExp = false
                                    }
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = onlyEmptyDays, onCheckedChange = { onlyEmptyDays = it })
                        Text("توزيع على الأيام الفارغة فقط", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val targets = if (onlyEmptyDays) {
                        (1..30).filter { state.countForDay(it) == 0 }
                    } else {
                        (1..30).toList()
                    }
                    showAutoDistributeDialog = false
                    viewModel.autoDistribute(targets, perDay, fixedSectionId)
                }) {
                    Text("توزيع الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoDistributeDialog = false }) { Text("إلغاء") }
            }
        )
    }

    // Dialog: Pick Question from Bank for Specific Day
    assignForDayId?.let { targetDay ->
        var filterSecId by remember { mutableStateOf<Int?>(null) }
        var search by remember { mutableStateOf("") }
        var pendingDuplicateQuestion by remember { mutableStateOf<Question?>(null) }
        val filtered = remember(state.questions, filterSecId, search) {
            state.questions.filter { q ->
                (filterSecId == null || q.sectionId == filterSecId) &&
                    (search.isBlank() || q.text.contains(search, ignoreCase = true) || q.answer.contains(search, ignoreCase = true))
            }.take(40)
        }

        AlertDialog(
            onDismissRequest = { assignForDayId = null },
            title = { Text("تخصيص سؤال لليوم $targetDay") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("بحث في البنك...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    var secExp by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = secExp,
                        onExpandedChange = { secExp = !secExp }
                    ) {
                        OutlinedTextField(
                            value = filterSecId?.let { id ->
                                val secName = secMap[id]?.name?.takeIf { it.isNotBlank() }
                                if (secName != null) "الفقرة $id: $secName" else "الفقرة $id"
                            } ?: "كل الفقرات",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text("تصفية بالفقرة") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = secExp) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("planner_section_filter_dropdown")
                        )
                        ExposedDropdownMenu(expanded = secExp, onDismissRequest = { secExp = false }) {
                            DropdownMenuItem(
                                text = { Text("كل الفقرات") },
                                onClick = {
                                    filterSecId = null
                                    secExp = false
                                }
                            )
                            orderedSections.forEach { (id, name) ->
                                val label = if (name.isNotBlank() && name != "فقرة $id") "الفقرة $id: $name" else "الفقرة $id"
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        filterSecId = id
                                        secExp = false
                                    },
                                    modifier = Modifier.testTag("planner_section_filter_option_$id")
                                )
                            }
                        }
                    }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { q ->
                            val assignedDays = state.assignedDaysByQuestionId[q.id].orEmpty()
                            val otherDays = assignedDays.filter { it != targetDay }
                            val alreadyInThisDay = targetDay in assignedDays
                            val hasConflict = q.isUsed || otherDays.isNotEmpty() || alreadyInThisDay

                            OutlinedButton(
                                onClick = {
                                    if (hasConflict) {
                                        pendingDuplicateQuestion = q
                                    } else {
                                        viewModel.assignQuestionToDay(targetDay, q.sectionId, q.id)
                                        assignForDayId = null
                                    }
                                },
                                border = if (hasConflict) BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.65f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("planner_bank_question_${q.id}")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = q.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    val qSecName = secMap[q.sectionId]?.name?.takeIf { it.isNotBlank() }
                                    val secText = if (qSecName != null) "فقرة ${q.sectionId}: $qSecName" else "فقرة ${q.sectionId}"
                                    Text(
                                        text = "$secText • ${q.questionType.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasConflict) {
                                        val warnParts = buildList {
                                            if (alreadyInThisDay) add("موجود في هذا اليوم")
                                            if (otherDays.isNotEmpty()) add("مجدول في اليوم: ${otherDays.joinToString("، ")}")
                                            if (q.isUsed) add("استُخدم مسبقاً")
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Warning,
                                                contentDescription = null,
                                                tint = ErrorCrimson,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = warnParts.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ErrorCrimson,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignForDayId = null }) { Text("إغلاق") }
            }
        )

        pendingDuplicateQuestion?.let { dupQ ->
            val otherDays = state.assignedDaysByQuestionId[dupQ.id].orEmpty().filter { it != targetDay }
            val reasons = buildList {
                if (targetDay in state.assignedDaysByQuestionId[dupQ.id].orEmpty()) {
                    add("هذا السؤال مضاف بالفعل في خطة اليوم $targetDay.")
                }
                if (otherDays.isNotEmpty()) {
                    add("هذا السؤال مجدول مسبقاً في: اليوم ${otherDays.joinToString("، ")}.")
                }
                if (dupQ.isUsed) {
                    add("تم استخدام هذا السؤال مسبقاً في جلسة سابقة.")
                }
            }.joinToString("\n")

            AlertDialog(
                onDismissRequest = { pendingDuplicateQuestion = null },
                title = { Text("تنبيه: سؤال مكرر أو مستخدم") },
                text = { Text("$reasons\n\nهل تريد تخصيصه لليوم $targetDay على أي حال؟") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.assignQuestionToDay(targetDay, dupQ.sectionId, dupQ.id)
                            pendingDuplicateQuestion = null
                            assignForDayId = null
                        },
                        modifier = Modifier.testTag("planner_confirm_duplicate_button")
                    ) {
                        Text("تخصيص على أي حال")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDuplicateQuestion = null }) {
                        Text("إلغاء")
                    }
                }
            )
        }
    }
}
