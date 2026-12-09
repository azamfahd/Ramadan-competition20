package com.example.presentation.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.presentation.auth.GoogleContinueButton
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.LocalTrialState
import com.example.domain.model.AccessRole
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.SubscriptionPlan
import com.example.presentation.theme.EmeraldDeep
import com.example.presentation.theme.GoldLuminous

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    trialState: LocalTrialState,
    deviceSignatureKey: String = "",
    onStartDirectTrial: (AccessRole) -> Unit,
    onResumeDirectTrial: () -> Unit,
    onContinueWithRequest: (PendingActivationDraft) -> Unit,
    onDirectGoogleSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedRoleName by rememberSaveable { mutableStateOf(AccessRole.MANAGER.name) }
    var selectedPlanName by rememberSaveable { mutableStateOf(SubscriptionPlan.ONE_MONTH.name) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var organizationName by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var requestPrepared by rememberSaveable { mutableStateOf(false) }

    val selectedRole = AccessRole.fromCode(selectedRoleName)
        .takeIf { it in AccessRole.requestableRoles } ?: AccessRole.MANAGER
    val selectedPlan = SubscriptionPlan.fromCode(selectedPlanName)
        .takeIf { !it.isTrial } ?: SubscriptionPlan.ONE_MONTH

    val nowMillis = System.currentTimeMillis()
    val isTrialActive = trialState.isActiveNow(nowMillis)
    val isTrialExpired = trialState.isExpiredNow(nowMillis)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        EmeraldDeep,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = CircleShape,
                color = GoldLuminous.copy(alpha = 0.16f),
                border = BorderStroke(2.dp, GoldLuminous.copy(alpha = 0.65f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ramadan_banner),
                        contentDescription = stringResource(id = R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "يمكنك الدخول مباشرة بالتجربة المجانية لمدة 3 أيام، أو إرسال طلب التفعيل ثم المتابعة عبر حساب جوجل",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
            }

            // Card 1: Instant 3-Day Free Trial (Direct Entry without login or approval)
            DirectTrialCard(
                trialState = trialState,
                isTrialActive = isTrialActive,
                isTrialExpired = isTrialExpired,
                selectedRole = selectedRole,
                isLoading = isLoading,
                nowMillis = nowMillis,
                onStartDirectTrial = { onStartDirectTrial(selectedRole) },
                onResumeDirectTrial = onResumeDirectTrial
            )

            // Card 2: Step 1 (Send Activation Request) -> Step 2 (Continue with Google)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!requestPrepared) {
                        Text(
                            text = "طلب التفعيل الرسمي",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "أكمل بيانات الطلب واضغط «إرسال طلب التفعيل»، ثم ستظهر لك خطوة المتابعة عبر حساب جوجل لإرسال الطلب للمالك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "1. حدد الصلاحية المطلوبة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        AccessRole.requestableRoles.forEach { role ->
                            val isSelected = selectedRole == role
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isLoading) { selectedRoleName = role.name }
                                    .testTag("auth_role_${role.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        enabled = !isLoading,
                                        onClick = { selectedRoleName = role.name }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = role.titleAr,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = role.descriptionAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "2. اختر مدة الاشتراك المطلوبة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubscriptionPlan.paidPlans.forEach { plan ->
                                val selected = selectedPlan == plan
                                FilterChip(
                                    selected = selected,
                                    enabled = !isLoading,
                                    onClick = { selectedPlanName = plan.name },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text("${plan.titleAr} (${plan.subtitleAr})") },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("auth_plan_${plan.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "3. بيانات مقدم الطلب",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(80) },
                            enabled = !isLoading,
                            label = { Text("الاسم الكامل (أو يُؤخذ من جوجل لاحقاً)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_name_input")
                        )

                        OutlinedTextField(
                            value = organizationName,
                            onValueChange = { organizationName = it.take(100) },
                            enabled = !isLoading,
                            label = { Text("اسم المسابقة أو الجهة (اختياري)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_org_input")
                        )

                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(300) },
                            enabled = !isLoading,
                            label = { Text("ملاحظات للمالك (اختياري)") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_note_input")
                        )

                        if (deviceSignatureKey.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "مفتاح توقيع الجهاز المرفق تلقائياً: $deviceSignatureKey",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            AuthErrorBanner(errorMessage = errorMessage)
                        }

                        Button(
                            onClick = { requestPrepared = true },
                            enabled = !isLoading,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_prepare_request_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.activation_submit),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        // Step 2: Shown AFTER user clicks "إرسال طلب التفعيل"
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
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
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "تم تجهيز طلب التفعيل — المتابعة عبر جوجل",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "الصلاحية المطلوبة: ${selectedRole.titleAr}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "مدة الاشتراك: ${selectedPlan.titleAr} (${selectedPlan.subtitleAr})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (displayName.isNotBlank()) {
                                    Text(
                                        text = "الاسم: $displayName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (organizationName.isNotBlank()) {
                                    Text(
                                        text = "الجهة: $organizationName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = "اضغط الآن على «المتابعة عبر حساب جوجل» لربط بريدك وإرسال هذا الطلب مباشرة إلى قاعدة بيانات المالك.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            AuthErrorBanner(errorMessage = errorMessage)
                        }

                        GoogleContinueButton(
                            isLoading = isLoading,
                            onClick = {
                                onContinueWithRequest(
                                    PendingActivationDraft(
                                        displayName = displayName,
                                        organizationName = organizationName,
                                        note = note,
                                        requestedRole = selectedRole,
                                        requestedPlan = selectedPlan
                                    )
                                )
                            }
                        )

                        TextButton(
                            onClick = { requestPrepared = false },
                            enabled = !isLoading,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("auth_edit_request_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تعديل بيانات الطلب")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "أو",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = onDirectGoogleSignInClick,
                        enabled = !isLoading,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_direct_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "لدي حساب مفعّل مسبقاً / دخول المالك عبر جوجل",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "مصادقة آمنة عبر Google Identity و Firebase",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DirectTrialCard(
    trialState: LocalTrialState,
    isTrialActive: Boolean,
    isTrialExpired: Boolean,
    selectedRole: AccessRole,
    isLoading: Boolean,
    nowMillis: Long,
    onStartDirectTrial: () -> Unit,
    onResumeDirectTrial: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isTrialExpired) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isTrialExpired) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            } else {
                GoldLuminous
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                isTrialExpired -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TimerOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "انتهت مدة التجربة المجانية (3 أيام)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Text(
                        text = "شكراً لتجربة البرنامج! للاستمرار، يرجى إرسال طلب التفعيل أدناه ثم المتابعة عبر حساب جوجل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                isTrialActive -> {
                    val remaining = trialState.remainingDaysAt(nowMillis)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "تجربتك المجانية فعالة (متبقي $remaining يوم)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "يمكنك الدخول مباشرة للاستمرار في التجربة بصلاحية ${trialState.role.titleAr}، أو إرسال طلب التفعيل الدائم بالأسفل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onResumeDirectTrial,
                        enabled = !isLoading,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auth_resume_trial_button")
                    ) {
                        Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استكمال الدخول المباشر للتجربة", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "تجربة مجانية 3 أيام — دخول مباشر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "ادخل التطبيق فوراً لمدة 3 أيام بصلاحية (${selectedRole.titleAr}) بدون انتظار موافقة أو تسجيل دخول (تُمنح لمرة واحدة على هذا الجهاز).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onStartDirectTrial,
                        enabled = !isLoading,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_direct_trial_button")
                    ) {
                        Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("دخول مباشر (تجربة مجانية 3 أيام)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(errorMessage: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}
