package com.example.presentation.screens.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.di.appViewModel
import com.example.domain.model.AppSettings
import com.example.domain.model.Section
import com.example.domain.model.SectionDefaults
import com.example.domain.usecase.session.GetSectionsUseCase
import com.example.domain.usecase.settings.GetSettingsUseCase
import com.example.presentation.common.components.AppTopBar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CompetitionGuideUiState(
    val settings: AppSettings = AppSettings(),
    val sections: List<Section> = SectionDefaults.defaultSections
)

class CompetitionGuideViewModel(
    getSettings: GetSettingsUseCase,
    getSections: GetSectionsUseCase
) : ViewModel() {
    val state: StateFlow<CompetitionGuideUiState> = combine(
        getSettings(),
        getSections()
    ) { settings, sections ->
        CompetitionGuideUiState(
            settings = settings,
            sections = if (sections.isNotEmpty()) {
                sections.sortedWith(compareBy<Section> { it.sortOrder }.thenBy { it.id })
            } else {
                SectionDefaults.defaultSections
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CompetitionGuideUiState()
    )
}

@Composable
fun CompetitionGuideScreen(
    onBack: () -> Unit,
    onManageSections: (() -> Unit)? = null,
    viewModel: CompetitionGuideViewModel = appViewModel {
        CompetitionGuideViewModel(
            getSettings = it.useCases.getSettings,
            getSections = it.useCases.getSections
        )
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { AppTopBar(title = "دليل المسابقة والشروط", onBack = onBack) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero / Competition Identity Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${state.settings.competitionName} — لعام ${state.settings.hijriYear}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "إعداد: ${state.settings.organizerName} • المدة: 30 يوماً رمضانياً",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "مسابقة يومية تنافسية بين فريقين متكاملين بنظام مزدوج يحتسب نقاط الفريق الجماعية ونقاط كل متسابق الفردية بشكل متزامن.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (onManageSections != null) {
                                OutlinedButton(
                                    onClick = onManageSections,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("guide_manage_sections_button")
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null)
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text("فتح شاشة ترتيب وتخصيص الفقرات")
                                }
                            }
                        }
                    }
                }

                // Teams & Contestants Setup Guide
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text(
                                    text = "هيكل الفرق والمتسابقين",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("• يتنافس فريقان: الفريق الأول والفريق الثاني (قابلان للتسمية والتلوين).", style = MaterialTheme.typography.bodySmall)
                            Text("• العدد المعتمد: 12 إلى 14 متسابقاً (6 أو 7 متسابقين في كل فريق) مع تحديد رئيس لكل فريق.", style = MaterialTheme.typography.bodySmall)
                            Text("• يُرقم المتسابقون من 1 إلى 14 لاختيار الأرقام في الفقرة الفردية بوضوح.", style = MaterialTheme.typography.bodySmall)
                            Text("• تحتسب المسابقة رصيداً تراكمياً لكل فريق ورصيداً فردياً مستقلاً لكل متسابق.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                item {
                    Text(
                        text = "تفاصيل الفقرات المعتمدة (${state.sections.size} فقرات)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                itemsIndexed(state.sections, key = { _, s -> s.id }) { index, section ->
                    val penaltyStr = if (section.wrongPenalty == 0) "0 (لا يوجد خصم)" else "${section.wrongPenalty}"
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (section.isEnabled) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_section_card_${section.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}. ${section.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (section.isEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    }
                                ) {
                                    Text(
                                        text = if (section.isEnabled) section.participationMode.labelAr else "معطلة حالياً",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = section.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (section.guideText.isNotBlank()) {
                                Text(
                                    text = "الآلية: ${section.guideText}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (section.requirementsText.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Rule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "المطلوب: ${section.requirementsText}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = "النقاط المعتمدة: +${section.correctPoints} للصحيح • الخصم عند الخطأ: $penaltyStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // LAN & Broadcast Guide Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "دليل البث الجماهيري والربط المحلي (LAN)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("• مدير المسابقة: يتحكم في طرح الأسئلة والوقت وتقييم الإجابات، وتُبث النتائج لحظياً عبر الإنترنت أو Wi-Fi.", style = MaterialTheme.typography.bodySmall)
                            Text("• البث للمشاهدين والتلفاز (TV): من قسم (البث المحلي والمباشر) يفتح المشاهدون رابط التلفاز أو يلصقون رمز البث المحلي (LB-...) في تبويبة (مشاهد البث).", style = MaterialTheme.typography.bodySmall)
                            Text("• رؤساء الفرق: يُنشئ المدير حساباتهم وكلمات مرورهم في قسم (وضع رئيس الفريق)، ويدخلون من تبويبة (رئيس الفريق) في بوابة الدخول الرئيسية لإرسال الجرس والإجابات.", style = MaterialTheme.typography.bodySmall)
                            Text("• لجنة التحكيم (اختياري): تُدار من تبويبة (لجنة التحكيم) في قسم البث، ويدخل العضو عبر زر (طلب التفعيل والإدارة) بالأعلى.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
