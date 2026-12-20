package com.example.presentation.screens.questions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.QuestionType
import com.example.domain.model.SectionOptionInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportQuestionEditDialog(
    item: QuestionReviewItem,
    onDismiss: () -> Unit,
    onSave: (QuestionImport) -> Unit
) {
    val orig = item.data
    var text by remember(item.id) { mutableStateOf(orig.text) }
    var answer by remember(item.id) { mutableStateOf(orig.correctAnswer) }
    var sectionId by remember(item.id) { mutableIntStateOf(orig.sectionId.coerceIn(1, 9)) }
    var questionType by remember(item.id) { mutableStateOf(orig.questionType) }
    var category by remember(item.id) { mutableStateOf(orig.category) }
    var axisName by remember(item.id) { mutableStateOf(orig.axisName.orEmpty()) }
    var surahName by remember(item.id) { mutableStateOf(orig.surahName.orEmpty()) }
    var ayahNumber by remember(item.id) { mutableStateOf(orig.ayahNumber.orEmpty()) }
    var requiredLetter by remember(item.id) { mutableStateOf(orig.requiredLetter.orEmpty()) }
    var selectedOptIdx by remember(item.id) { mutableStateOf(orig.correctOptionIndex) }
    val optionFields = remember(item.id) {
        mutableStateListOf(
            orig.options.getOrElse(0) { "" },
            orig.options.getOrElse(1) { "" },
            orig.options.getOrElse(2) { "" },
            orig.options.getOrElse(3) { "" }
        )
    }

    var secExpanded by remember { mutableStateOf(false) }
    var typeExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل السؤال (${item.sourceLabel})", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("نص السؤال") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                // Type selector
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = questionType.labelAr,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نوع السؤال") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        QuestionType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.labelAr) },
                                onClick = {
                                    questionType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                // Section selector
                val secLabel = SectionOptionInfo.defaults.firstOrNull { it.id == sectionId }
                    ?.let { "الفقرة ${it.id}: ${it.name}" } ?: "الفقرة $sectionId"
                ExposedDropdownMenuBox(expanded = secExpanded, onExpandedChange = { secExpanded = it }) {
                    OutlinedTextField(
                        value = secLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("الفقرة (1–9)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(secExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = secExpanded, onDismissRequest = { secExpanded = false }) {
                        SectionOptionInfo.defaults.forEach { sec ->
                            DropdownMenuItem(
                                text = { Text("الفقرة ${sec.id}: ${sec.name}") },
                                onClick = {
                                    sectionId = sec.id
                                    secExpanded = false
                                }
                            )
                        }
                    }
                }

                if (questionType == QuestionType.MCQ || orig.options.isNotEmpty()) {
                    Text(
                        "الخيارات (اختر الدائرة بجانب الإجابة الصحيحة):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    optionFields.forEachIndexed { idx, value ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedOptIdx == idx,
                                onClick = {
                                    selectedOptIdx = idx
                                    if (value.isNotBlank()) answer = value.trim()
                                }
                            )
                            OutlinedTextField(
                                value = value,
                                onValueChange = {
                                    optionFields[idx] = it
                                    if (selectedOptIdx == idx) answer = it.trim()
                                },
                                label = { Text("خيار ${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    label = { Text("الإجابة الصحيحة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (questionType == QuestionType.QURAN) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = surahName,
                            onValueChange = { surahName = it },
                            label = { Text("السورة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ayahNumber,
                            onValueChange = { ayahNumber = it },
                            label = { Text("الآية") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (questionType == QuestionType.LETTER) {
                    OutlinedTextField(
                        value = requiredLetter,
                        onValueChange = { requiredLetter = it.take(2) },
                        label = { Text("الحرف المطلوب") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("التصنيف") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (sectionId == 1) {
                        OutlinedTextField(
                            value = axisName,
                            onValueChange = { axisName = it },
                            label = { Text("المحور") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanOpts = if (questionType == QuestionType.MCQ || optionFields.any { it.isNotBlank() }) {
                        optionFields.map { it.trim() }.filter { it.isNotEmpty() }
                    } else emptyList()
                    val resolvedIdx = selectedOptIdx?.takeIf { it in cleanOpts.indices }
                    val resolvedAnswer = answer.trim().ifBlank {
                        resolvedIdx?.let { cleanOpts[it] }.orEmpty()
                    }
                    onSave(
                        orig.copy(
                            text = text.trim(),
                            correctAnswer = resolvedAnswer,
                            sectionId = sectionId,
                            questionType = questionType,
                            category = category.trim().ifBlank { "منوعات" },
                            axisName = axisName.trim().takeIf { it.isNotEmpty() },
                            options = cleanOpts,
                            correctOptionIndex = resolvedIdx,
                            surahName = surahName.trim().takeIf { it.isNotEmpty() },
                            ayahNumber = ayahNumber.trim().takeIf { it.isNotEmpty() },
                            requiredLetter = requiredLetter.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                },
                modifier = Modifier.testTag("review_edit_save_button")
            ) {
                Text("حفظ التعديل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
