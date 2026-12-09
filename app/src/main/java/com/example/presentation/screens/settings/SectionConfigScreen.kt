package com.example.presentation.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.model.Section
import com.example.domain.model.SectionParticipationMode
import com.example.presentation.common.components.AppTopBar
import com.example.presentation.common.components.ConfirmDialog
import com.example.presentation.common.components.LoadingIndicator
import com.example.presentation.common.components.ScreenGuideCard
import com.example.presentation.common.components.ScreenHelpIconButton
import kotlin.math.abs

@Composable
fun SectionConfigScreen(
    onBack: () -> Unit,
    viewModel: SectionConfigViewModel = appViewModel {
        SectionConfigViewModel(
            getSections = it.useCases.getSections,
            updateSection = it.useCases.updateSection,
            reorderSections = it.useCases.reorderSections,
            resetSectionsToDefault = it.useCases.resetSectionsToDefault
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SectionConfigEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "ترتيب وتخصيص الفقرات",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = viewModel::requestResetDefaults,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("section_config_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "استعادة إعدادات خطة حمزة الفهيدي"
                        )
                    }
                    ScreenHelpIconButton(
                        title = "إدارة الفقرات والترتيب",
                        description = "تتيح لك هذه الشاشة التحكم الكامل بفقرات المسابقة قبل وأثناء الجلسات اليومية.",
                        bullets = listOf(
                            "استخدم أسهم الأعلى والأسفل لتغيير ترتيب تنفيذ الفقرات في الجلسة.",
                            "بدّل المفتاح لتفعيل أو إخفاء أي فقرة من جلسة اليوم.",
                            "اختر نمط المشاركة: جماعية (نقاط للفريق)، فردية (نقاط للمتسابق والفريق)، أو متنوعة.",
                            "اضغط أيقونة التعديل لتغيير الاسم والنقاط والإرشادات الخاصة بكل فقرة."
                        ),
                        testTag = "section_config_help_button"
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (state.isLoading) {
                LoadingIndicator()
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScreenGuideCard(
                            title = "مرونة كاملة لإدارة الفقرات",
                            summary = "رتّب الفقرات التسع كما يناسبك، حوّل بين الفردية والجماعية، خصّص النقاط، أو استعد خطة حمزة الفهيدي بضغطة زر.",
                            bullets = listOf(
                                "الترتيب ينعكس فوراً في شاشة إدارة الجلسة وفي تقارير النتائج.",
                                "عند تعطيل فقرة، يتم تجاوزها تلقائياً عند الانتقال بين الفقرات.",
                                "يظل الترقيم الأصلي للفقرة محفوظاً لضمان تطابق الأسئلة المخزنة في البنك."
                            )
                        )
                    }

                    itemsIndexed(
                        items = state.sections,
                        key = { _, item -> item.id }
                    ) { index, section ->
                        SectionConfigCard(
                            index = index,
                            totalCount = state.sections.size,
                            section = section,
                            onMoveUp = { viewModel.moveUp(section.id) },
                            onMoveDown = { viewModel.moveDown(section.id) },
                            onToggleEnabled = { viewModel.toggleEnabled(section) },
                            onSelectMode = { mode -> viewModel.setParticipationMode(section, mode) },
                            onEditClick = { viewModel.openEditDialog(section) }
                        )
                    }

                    item {
                        OutlinedButton(
                            onClick = viewModel::requestResetDefaults,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("section_config_reset_footer_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("استعادة إعدادات خطة حمزة الفهيدي الافتراضية")
                        }
                    }
                }
            }
        }
    }

    state.editingSection?.let { editing ->
        EditSectionDialog(
            section = editing,
            onDismiss = viewModel::dismissEditDialog,
            onSave = viewModel::saveEditedSection
        )
    }

    if (state.showResetConfirm) {
        ConfirmDialog(
            title = "استعادة إعدادات الخطة المعتمدة",
            message = "هل تريد إعادة ترتيب الفقرات التسع وأنماطها (جماعية/فردية) ونقاطها وإرشاداتها إلى خطة حمزة الفهيدي الأصلية؟ لن يتأثر بنك الأسئلة أو النقاط المسجلة.",
            confirmText = "استعادة الافتراضي",
            isDestructive = false,
            onConfirm = viewModel::confirmResetDefaults,
            onDismiss = viewModel::dismissResetDefaults
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionConfigCard(
    index: Int,
    totalCount: Int,
    section: Section,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: () -> Unit,
    onSelectMode: (SectionParticipationMode) -> Unit,
    onEditClick: () -> Unit
) {
    val containerColor = if (section.isEnabled) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val penaltyLabel = if (section.wrongPenalty == 0) "بدون خصم (0)" else "${section.wrongPenalty}"

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            width = 1.dp,
            color = if (section.isEnabled) {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_config_card_${section.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (section.isEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (section.isEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = section.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (section.sortOrder != section.id) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "الأصل #${section.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = section.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = section.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    modifier = Modifier.testTag("section_enable_switch_${section.id}")
                )
            }

            // Participation mode selector
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SectionParticipationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = section.participationMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.labelAr) },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("section_mode_${section.id}_${mode.name.lowercase()}")
                    )
                }
            }

            if (section.requirementsText.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "المطلوب: ${section.requirementsText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "النقاط: +${section.correctPoints} / الخطأ: $penaltyLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("section_move_up_${section.id}")
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "تحريك للأعلى")
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("section_move_down_${section.id}")
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "تحريك للأسفل")
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("section_edit_button_${section.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل إعدادات ${section.name}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSectionDialog(
    section: Section,
    onDismiss: () -> Unit,
    onSave: (Section) -> Unit
) {
    var name by remember(section.id) { mutableStateOf(section.name) }
    var description by remember(section.id) { mutableStateOf(section.description) }
    var mode by remember(section.id) { mutableStateOf(section.participationMode) }
    var correctPoints by remember(section.id) { mutableIntStateOf(section.correctPoints) }
    var penaltyMagnitude by remember(section.id) { mutableIntStateOf(abs(section.wrongPenalty)) }
    var guideText by remember(section.id) { mutableStateOf(section.guideText) }
    var requirementsText by remember(section.id) { mutableStateOf(section.requirementsText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تخصيص الفقرة #${section.id}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الفقرة *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_section_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("الوصف المختصر") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("نمط المشاركة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionParticipationMode.entries.forEach { entry ->
                        FilterChip(
                            selected = mode == entry,
                            onClick = { mode = entry },
                            label = { Text(entry.labelAr) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("نقاط الإجابة الصحيحة:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { correctPoints = (correctPoints - 1).coerceAtLeast(0) }) {
                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                        }
                        Text("+$correctPoints", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { correctPoints = (correctPoints + 1).coerceAtMost(20) }) {
                            Icon(Icons.Filled.Add, contentDescription = "زيادة")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("خصم الإجابة الخاطئة:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { penaltyMagnitude = (penaltyMagnitude - 1).coerceAtLeast(0) }) {
                            Icon(Icons.Filled.Remove, contentDescription = "إنقاص")
                        }
                        Text(
                            text = if (penaltyMagnitude == 0) "0 (بدون خصم)" else "-$penaltyMagnitude",
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { penaltyMagnitude = (penaltyMagnitude + 1).coerceAtMost(20) }) {
                            Icon(Icons.Filled.Add, contentDescription = "زيادة")
                        }
                    }
                }

                OutlinedTextField(
                    value = guideText,
                    onValueChange = { guideText = it },
                    label = { Text("شرح آلية الفقرة") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = requirementsText,
                    onValueChange = { requirementsText = it },
                    label = { Text("المتطلبات") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        section.copy(
                            name = name,
                            description = description,
                            participationMode = mode,
                            correctPoints = correctPoints,
                            wrongPenalty = -penaltyMagnitude,
                            guideText = guideText,
                            requirementsText = requirementsText
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("edit_section_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
