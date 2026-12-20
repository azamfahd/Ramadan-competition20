package com.example.presentation.screens.questions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ImportIssueSeverity
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.ReviewFilterTab
import com.example.domain.model.ReviewItemStatus
import com.example.domain.model.ReviewOriginEngine
import com.example.domain.model.SectionOptionInfo
import com.example.presentation.theme.ErrorCrimson
import com.example.presentation.theme.StepBlue
import com.example.presentation.theme.SuccessGreen
import com.example.presentation.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportReviewInboxView(
    state: ImportState.Review,
    distributionSummary: String,
    onSelectFilter: (ReviewFilterTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onSkipAllDuplicates: () -> Unit,
    onAcceptAllSuggestions: () -> Unit,
    onRepairIncompleteWithAi: () -> Unit,
    onRetryFailedUnits: () -> Unit,
    onAssignSectionToFiltered: (Set<String>, Int) -> Unit,
    onToggleSkip: (String) -> Unit,
    onKeepDuplicate: (String) -> Unit,
    onQuickCorrectOption: (String, Int) -> Unit,
    onApplySuggestion: (String) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onEditItem: (String, QuestionImport) -> Unit,
    onConfirmSave: (keepRemainingAsDraft: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    var editingItem by remember { mutableStateOf<QuestionReviewItem?>(null) }
    var showBulkSectionMenu by remember { mutableStateOf(false) }
    var showSaveIncompleteDialog by remember { mutableStateOf(false) }

    val filteredItems by remember(state.items, state.activeFilter, state.searchQuery) {
        derivedStateOf {
            val q = state.searchQuery.trim()
            state.items.filter { item ->
                val matchesTab = when (state.activeFilter) {
                    ReviewFilterTab.ALL -> true
                    ReviewFilterTab.READY -> item.status == ReviewItemStatus.READY
                    ReviewFilterTab.NEEDS_REVIEW -> item.status == ReviewItemStatus.NEEDS_REVIEW
                    ReviewFilterTab.DUPLICATE -> item.status == ReviewItemStatus.DUPLICATE
                    ReviewFilterTab.HAS_SUGGESTION -> item.suggestedPatch != null && !item.isUserSkipped
                    ReviewFilterTab.SKIPPED -> item.status == ReviewItemStatus.SKIPPED
                }
                if (!matchesTab) return@filter false
                if (q.isEmpty()) true
                else item.data.text.contains(q, ignoreCase = true) ||
                    item.data.correctAnswer.contains(q, ignoreCase = true) ||
                    item.sourceLabel.contains(q, ignoreCase = true) ||
                    item.data.category.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + stats counters
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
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
                            text = "صندوق المراجعة الذكية: ${state.sourceName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = distributionSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${state.items.size} سؤال",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Tappable KPI Counters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SummaryStatPill(
                        label = "جاهز",
                        count = state.readyCount,
                        color = SuccessGreen,
                        selected = state.activeFilter == ReviewFilterTab.READY,
                        onClick = { onSelectFilter(ReviewFilterTab.READY) },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatPill(
                        label = "ناقص",
                        count = state.needsReviewCount,
                        color = WarningAmber,
                        selected = state.activeFilter == ReviewFilterTab.NEEDS_REVIEW,
                        onClick = { onSelectFilter(ReviewFilterTab.NEEDS_REVIEW) },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatPill(
                        label = "مكرر",
                        count = state.duplicateCount,
                        color = ErrorCrimson,
                        selected = state.activeFilter == ReviewFilterTab.DUPLICATE,
                        onClick = { onSelectFilter(ReviewFilterTab.DUPLICATE) },
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatPill(
                        label = "اقتراحات",
                        count = state.suggestionCount,
                        color = StepBlue,
                        selected = state.activeFilter == ReviewFilterTab.HAS_SUGGESTION,
                        onClick = { onSelectFilter(ReviewFilterTab.HAS_SUGGESTION) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Failed pages/chunks retry banner
        if (state.failedUnits.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ErrorCrimson.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = ErrorCrimson)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تعذّرت قراءة ${state.failedUnits.size} وحدة/صفحة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ErrorCrimson
                        )
                        Text(
                            text = state.failedUnits.first().reason,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onRetryFailedUnits,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إعادة")
                    }
                }
            }
        }

        // AI Repair error banner
        AnimatedVisibility(visible = !state.aiErrorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = WarningAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.aiErrorMessage.orEmpty(),
                    color = WarningAmber,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Bulk action strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.duplicateCount > 0) {
                OutlinedButton(
                    onClick = onSkipAllDuplicates,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("review_skip_all_duplicates_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تخطي كل المكررات (${state.duplicateCount})")
                }
            }
            if (state.needsReviewCount > 0) {
                OutlinedButton(
                    onClick = onRepairIncompleteWithAi,
                    enabled = !state.isAiRepairing,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("review_ai_repair_button")
                ) {
                    if (state.isAiRepairing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.isAiRepairing) "جارٍ التحليل..." else "إصلاح الناقص بالذكاء (${state.needsReviewCount})")
                }
            }
            if (state.suggestionCount > 0) {
                OutlinedButton(
                    onClick = onAcceptAllSuggestions,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StepBlue),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("اعتماد الاقتراحات")
                }
            }
            Box {
                OutlinedButton(
                    onClick = { showBulkSectionMenu = true },
                    enabled = filteredItems.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("نقل المفلترة لفقرة")
                }
                DropdownMenu(
                    expanded = showBulkSectionMenu,
                    onDismissRequest = { showBulkSectionMenu = false }
                ) {
                    SectionOptionInfo.defaults.forEach { sec ->
                        DropdownMenuItem(
                            text = { Text("الفقرة ${sec.id}: ${sec.name}") },
                            onClick = {
                                showBulkSectionMenu = false
                                onAssignSectionToFiltered(filteredItems.map { it.id }.toSet(), sec.id)
                            }
                        )
                    }
                }
            }
        }

        // Filter chips + Search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReviewFilterTab.entries.forEach { tab ->
                FilterChip(
                    selected = state.activeFilter == tab,
                    onClick = { onSelectFilter(tab) },
                    label = { Text(tab.labelAr) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("بحث داخل الأسئلة المستوردة...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Review list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredItems.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(32.dp))
                            Text("لا توجد أسئلة مطابقة لهذا الفلتر.", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            items(items = filteredItems, key = { it.id }) { item ->
                ReviewQuestionCard(
                    item = item,
                    onEdit = { editingItem = item },
                    onToggleSkip = { onToggleSkip(item.id) },
                    onKeepDuplicate = { onKeepDuplicate(item.id) },
                    onQuickCorrectOption = { optIdx -> onQuickCorrectOption(item.id, optIdx) },
                    onApplySuggestion = { onApplySuggestion(item.id) },
                    onDismissSuggestion = { onDismissSuggestion(item.id) }
                )
            }
        }

        // Bottom actions bar
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(0.35f)
                    .heightIn(min = 48.dp)
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = {
                    if (state.needsReviewCount > 0 && state.readyCount > 0) {
                        showSaveIncompleteDialog = true
                    } else {
                        onConfirmSave(false)
                    }
                },
                enabled = state.readyCount > 0,
                modifier = Modifier
                    .weight(0.65f)
                    .heightIn(min = 48.dp)
                    .testTag("review_confirm_save_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("حفظ الجاهزة (${state.readyCount})", fontWeight = FontWeight.Bold)
            }
        }
    }

    editingItem?.let { item ->
        ImportQuestionEditDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                onEditItem(item.id, updated)
                editingItem = null
            }
        )
    }

    if (showSaveIncompleteDialog) {
        AlertDialog(
            onDismissRequest = { showSaveIncompleteDialog = false },
            title = { Text("توجد أسئلة ناقصة لم تُستكمل") },
            text = {
                Text(
                    "يوجد ${state.readyCount} سؤالاً جاهزاً للحفظ و${state.needsReviewCount} سؤالاً ما زال ناقصاً أو يحتاج مراجعة. ماذا تفضل؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSaveIncompleteDialog = false
                        onConfirmSave(true)
                    }
                ) {
                    Text("حفظ الجاهزة وإبقاء الناقصة كمسودة")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showSaveIncompleteDialog = false }) {
                        Text("العودة للمراجعة")
                    }
                    TextButton(
                        onClick = {
                            showSaveIncompleteDialog = false
                            onConfirmSave(false)
                        }
                    ) {
                        Text("حفظ الجاهزة فقط")
                    }
                }
            }
        )
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    count: Int,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color.copy(alpha = 0.22f) else color.copy(alpha = 0.08f),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, color.copy(alpha = if (selected) 0.9f else 0.35f)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewQuestionCard(
    item: QuestionReviewItem,
    onEdit: () -> Unit,
    onToggleSkip: () -> Unit,
    onKeepDuplicate: () -> Unit,
    onQuickCorrectOption: (Int) -> Unit,
    onApplySuggestion: () -> Unit,
    onDismissSuggestion: () -> Unit
) {
    val accent = when (item.status) {
        ReviewItemStatus.READY -> SuccessGreen
        ReviewItemStatus.NEEDS_REVIEW -> WarningAmber
        ReviewItemStatus.DUPLICATE -> ErrorCrimson
        ReviewItemStatus.SKIPPED -> MaterialTheme.colorScheme.outline
    }
    val d = item.data
    val secName = SectionOptionInfo.defaults.firstOrNull { it.id == d.sectionId }?.name ?: "فقرة ${d.sectionId}"

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (item.status == ReviewItemStatus.SKIPPED) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SmallTag("ف${d.sectionId} • $secName", MaterialTheme.colorScheme.primary)
                    SmallTag(d.questionType.labelAr, MaterialTheme.colorScheme.secondary)
                    SmallTag("ثقة ${item.confidence}%", accent)
                    if (item.originEngine != ReviewOriginEngine.LOCAL) {
                        SmallTag(item.originEngine.labelAr, StepBlue)
                    }
                    if (item.sourceLabel.isNotBlank()) {
                        SmallTag(item.sourceLabel, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل السؤال", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onToggleSkip) {
                        Icon(
                            imageVector = if (item.isUserSkipped) Icons.Filled.Restore else Icons.Filled.SkipNext,
                            contentDescription = if (item.isUserSkipped) "استرجاع السؤال" else "تخطي السؤال",
                            tint = if (item.isUserSkipped) SuccessGreen else ErrorCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Question text
            Text(
                text = d.text.ifBlank { "(نص السؤال مفقود — اضغط تعديل لكتابته)" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (d.text.isBlank()) ErrorCrimson else MaterialTheme.colorScheme.onSurface
            )

            // Options / quick MCQ answer pick
            if (d.options.isNotEmpty()) {
                val needsPick = d.correctOptionIndex == null || d.correctOptionIndex !in d.options.indices
                if (needsPick) {
                    Text(
                        text = "اضغط على الإجابة الصحيحة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    d.options.forEachIndexed { idx, opt ->
                        val isCorrect = d.correctOptionIndex == idx ||
                            (d.correctOptionIndex == null && d.correctAnswer.equals(opt, ignoreCase = true) && opt.isNotBlank())
                        FilterChip(
                            selected = isCorrect,
                            onClick = { onQuickCorrectOption(idx) },
                            label = { Text(opt, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = if (isCorrect) {
                                { Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = if (d.correctAnswer.isNotBlank()) "الإجابة: ${d.correctAnswer}" else "الإجابة: غير محددة بعد",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (d.correctAnswer.isNotBlank()) SuccessGreen else WarningAmber
                )
            }

            // Extra metadata hints
            if (!d.surahName.isNullOrBlank() || !d.ayahNumber.isNullOrBlank() || !d.requiredLetter.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!d.surahName.isNullOrBlank()) {
                        SmallTag("سورة ${d.surahName}${d.ayahNumber?.let { " • آية $it" }.orEmpty()}", MaterialTheme.colorScheme.tertiary)
                    }
                    if (!d.requiredLetter.isNullOrBlank()) {
                        SmallTag("حرف: ${d.requiredLetter}", MaterialTheme.colorScheme.tertiary)
                    }
                }
            }

            // Issue warning badges
            if (item.issues.isNotEmpty() && !item.isUserSkipped) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.issues.forEach { issue ->
                        val c = when (issue.severity) {
                            ImportIssueSeverity.CRITICAL -> ErrorCrimson
                            ImportIssueSeverity.WARNING -> WarningAmber
                            ImportIssueSeverity.INFO -> StepBlue
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = c.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = c, modifier = Modifier.size(12.dp))
                                Text(issue.labelAr, style = MaterialTheme.typography.labelSmall, color = c, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Duplicate comparison panel
            item.duplicateMatch?.let { match ->
                if (!item.isUserSkipped) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ErrorCrimson.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "تطابق ${match.similarityPercent}% مع ${if (match.fromCurrentBatch) "سؤال آخر في نفس الدفعة" else "سؤال موجود في البنك"}:",
                                style = MaterialTheme.typography.labelSmall,
                                color = ErrorCrimson,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = match.matchedQuestionText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onToggleSkip,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("تخطي") }
                                if (item.status == ReviewItemStatus.DUPLICATE) {
                                    TextButton(
                                        onClick = onKeepDuplicate,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("إبقاء رغم التشابه") }
                                }
                            }
                        }
                    }
                }
            }

            // Suggested fix / split card
            item.suggestedPatch?.let { patch ->
                if (!item.isUserSkipped) {
                    val isSplit = !patch.splitCandidates.isNullOrEmpty()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StepBlue.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, StepBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSplit) Icons.AutoMirrored.Filled.CallSplit else Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = StepBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isSplit) "اقتراح تقسيم (${patch.splitCandidates.orEmpty().size} أسئلة)"
                                    else "اقتراح إصلاح (ثقة ${patch.confidence}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StepBlue
                                )
                            }
                            if (patch.reasonAr.isNotBlank()) {
                                Text(patch.reasonAr, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!patch.correctAnswer.isNullOrBlank()) {
                                Text(
                                    "الإجابة المقترحة: ${patch.correctAnswer}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onApplySuggestion,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (isSplit) "تقسيم تلقائي" else "اعتماد الاقتراح")
                                }
                                TextButton(
                                    onClick = onDismissSuggestion,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("تجاهل") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
