package com.example.presentation.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ActivationRepository
import com.example.data.repository.SubmitActivationOutcome
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.PendingActivationDraft
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserAccessSession
import com.example.domain.model.UserActivation
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AccessGateUiState {
    data object Loading : AccessGateUiState

    data class NeedsRequest(
        val email: String,
        val defaultName: String
    ) : AccessGateUiState

    data class WaitingApproval(
        val activation: UserActivation
    ) : AccessGateUiState

    data class Rejected(
        val activation: UserActivation
    ) : AccessGateUiState

    data class SuspendedOrExpired(
        val activation: UserActivation,
        val isExpired: Boolean
    ) : AccessGateUiState

    data class DeviceMismatch(
        val activation: UserActivation,
        val currentDeviceKey: String,
        val currentDeviceModel: String
    ) : AccessGateUiState

    data class Unlocked(
        val session: UserAccessSession
    ) : AccessGateUiState

    data class Error(
        val message: String
    ) : AccessGateUiState
}

sealed interface ActivationFormEvent {
    data class Info(val message: String) : ActivationFormEvent
    data class Error(val message: String) : ActivationFormEvent
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AccessGateViewModel(
    private val user: FirebaseUser,
    private val activationRepository: ActivationRepository,
    initialPendingDraft: PendingActivationDraft? = null,
    private val onDraftConsumed: () -> Unit = {}
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val _submissionError = MutableStateFlow<String?>(null)
    val submissionError: StateFlow<String?> = _submissionError

    val currentDeviceInfo = activationRepository.currentDeviceSignatureInfo()

    private val isDirectOwner = ActivationRepository.isOwnerUser(user)
    private val isHandlingInitialDraft = MutableStateFlow(
        initialPendingDraft != null && !isDirectOwner
    )
    private var draftHandled = false
    private var deviceAutoBindTriggered = false

    private val _events = Channel<ActivationFormEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        if (initialPendingDraft != null) {
            if (isDirectOwner) {
                draftHandled = true
                onDraftConsumed()
            } else {
                processInitialPendingDraft(initialPendingDraft)
            }
        }
    }

    private fun processInitialPendingDraft(draft: PendingActivationDraft) {
        if (draftHandled) return
        draftHandled = true
        onDraftConsumed()

        viewModelScope.launch {
            try {
                val (activation, isDelegatedAdmin) = combine(
                    activationRepository.observeMyActivation(user.uid),
                    activationRepository.observeIsDelegatedAdmin(user.uid)
                ) { act, admin -> act to admin }
                    .catch { emit(null to false) }
                    .first()

                val now = System.currentTimeMillis()
                when {
                    isDelegatedAdmin || (activation != null && activation.isActiveAt(now)) -> {
                        // Already has active access — do not overwrite
                    }
                    activation != null && activation.status == ActivationStatus.SUSPENDED -> {
                        _events.send(
                            ActivationFormEvent.Error("تم إيقاف هذا الاشتراك مؤقتاً من قِبل مالك البرنامج.")
                        )
                    }
                    draft.isTrialRequest -> {
                        val canUseTrial = activation == null || (
                            !activation.usedTrial &&
                                activation.status in listOf(ActivationStatus.PENDING, ActivationStatus.REJECTED)
                            )
                        if (!canUseTrial) {
                            _events.send(
                                ActivationFormEvent.Error(
                                    "تم استخدام التجربة المجانية (3 أيام) لهذا الحساب مسبقاً. اختر إحدى الباقات لإرسال طلب التفعيل."
                                )
                            )
                        } else {
                            val result = activationRepository.activateThreeDayTrial(
                                user = user,
                                displayName = draft.displayName.ifBlank { user.displayName.orEmpty() },
                                organizationName = draft.organizationName,
                                note = draft.note,
                                requestedRole = draft.requestedRole
                            )
                            result.onFailure { err ->
                                _events.send(
                                    ActivationFormEvent.Error(
                                        "تعذر تفعيل التجربة المجانية: ${err.localizedMessage ?: "تحقق من الإنترنت"}"
                                    )
                                )
                            }
                        }
                    }
                    else -> {
                        val result = activationRepository.submitOrUpdateRequest(
                            user = user,
                            displayName = draft.displayName.ifBlank { user.displayName.orEmpty() },
                            organizationName = draft.organizationName,
                            note = draft.note,
                            requestedRole = draft.requestedRole,
                            requestedPlan = draft.requestedPlan
                        )
                        result.fold(
                            onSuccess = { outcome ->
                                _submissionError.value = null
                                val infoMsg = when (outcome) {
                                    SubmitActivationOutcome.SUBMITTED ->
                                        "تم إرسال طلب التفعيل وحفظه في قاعدة البيانات بنجاح، وسيتم فتح البرنامج تلقائياً عند موافقة المالك."
                                    SubmitActivationOutcome.ALREADY_PENDING ->
                                        "لديك طلب تفعيل قيد المراجعة في قاعدة البيانات بالفعل، ولا حاجة لإعادة الإرسال."
                                    SubmitActivationOutcome.ALREADY_APPROVED ->
                                        "حسابك مفعّل بالفعل، تم فتح البرنامج."
                                }
                                _events.send(ActivationFormEvent.Info(infoMsg))
                            },
                            onFailure = { err ->
                                val detail = activationRepository.describeFirestoreFailure(err)
                                _submissionError.value = "تعذر إرسال الطلب إلى قاعدة البيانات: $detail"
                                _events.send(
                                    ActivationFormEvent.Error(
                                        "تعذر إرسال الطلب: $detail"
                                    )
                                )
                            }
                        )
                    }
                }
            } finally {
                isHandlingInitialDraft.value = false
            }
        }
    }

    val uiState: StateFlow<AccessGateUiState> = retryTrigger
        .flatMapLatest {
            if (isDirectOwner) {
                activationRepository.observePendingRequestsCount()
                    .combine(flowOf(Unit)) { pendingCount, _ ->
                        AccessGateUiState.Unlocked(
                            UserAccessSession(
                                uid = user.uid,
                                email = user.email.orEmpty(),
                                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "مالك البرنامج",
                                role = AccessRole.OWNER,
                                expiresAtMillis = null,
                                isLifetime = true,
                                pendingRequestsCount = pendingCount
                            )
                        )
                    }
                    .catch {
                        emit(
                            AccessGateUiState.Unlocked(
                                UserAccessSession(
                                    uid = user.uid,
                                    email = user.email.orEmpty(),
                                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "مالك البرنامج",
                                    role = AccessRole.OWNER,
                                    expiresAtMillis = null,
                                    isLifetime = true
                                )
                            )
                        )
                    }
            } else {
                combine(
                    activationRepository.observeMyActivationForUser(user, currentDeviceInfo.deviceSignatureKey),
                    activationRepository.observeIsDelegatedAdmin(user.uid),
                    isHandlingInitialDraft
                ) { activation, isDelegatedAdmin, handlingDraft ->
                    if (handlingDraft) {
                        AccessGateUiState.Loading
                    } else {
                        val state = resolveAccessState(
                            user = user,
                            activation = activation,
                            isDelegatedAdmin = isDelegatedAdmin,
                            currentDeviceKey = currentDeviceInfo.deviceSignatureKey,
                            currentDeviceModel = currentDeviceInfo.deviceModel
                        )
                        if (state is AccessGateUiState.Unlocked &&
                            !isDelegatedAdmin &&
                            activation != null &&
                            !activation.isDeviceBound &&
                            currentDeviceInfo.deviceSignatureKey.length >= 8 &&
                            !deviceAutoBindTriggered
                        ) {
                            deviceAutoBindTriggered = true
                            viewModelScope.launch {
                                activationRepository.bindCurrentDeviceIfUnbound(activation.userId)
                            }
                        }
                        state
                    }
                }.catch { error ->
                    val msg = activationRepository.describeFirestoreFailure(error)
                    emit(AccessGateUiState.Error(msg))
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AccessGateUiState.Loading
        )

    fun retry() {
        _submissionError.value = null
        retryTrigger.value++
    }

    fun submitActivationRequest(
        displayName: String,
        organizationName: String,
        note: String,
        requestedRole: AccessRole,
        requestedPlan: SubscriptionPlan
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            _submissionError.value = null
            val result = activationRepository.submitOrUpdateRequest(
                user = user,
                displayName = displayName,
                organizationName = organizationName,
                note = note,
                requestedRole = requestedRole,
                requestedPlan = requestedPlan
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { outcome ->
                    _submissionError.value = null
                    val infoMsg = when (outcome) {
                        SubmitActivationOutcome.SUBMITTED ->
                            "تم إرسال طلب التفعيل وحفظه في قاعدة البيانات بنجاح، وسيتم فتح البرنامج تلقائياً عند موافقة المالك."
                        SubmitActivationOutcome.ALREADY_PENDING ->
                            "لديك طلب تفعيل قيد المراجعة في قاعدة البيانات بالفعل، ولا حاجة لإعادة الإرسال."
                        SubmitActivationOutcome.ALREADY_APPROVED ->
                            "حسابك مفعّل بالفعل."
                    }
                    _events.send(ActivationFormEvent.Info(infoMsg))
                },
                onFailure = { error ->
                    val detail = activationRepository.describeFirestoreFailure(error)
                    _submissionError.value = "فشل إرسال الطلب إلى قاعدة البيانات: $detail"
                    _events.send(
                        ActivationFormEvent.Error(
                            "تعذر إرسال الطلب: $detail"
                        )
                    )
                }
            )
        }
    }

    fun activateThreeDayTrial(
        displayName: String,
        organizationName: String,
        note: String,
        requestedRole: AccessRole
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = activationRepository.activateThreeDayTrial(
                user = user,
                displayName = displayName,
                organizationName = organizationName,
                note = note,
                requestedRole = requestedRole
            )
            _isSubmitting.value = false
            result.onFailure { error ->
                _events.send(
                    ActivationFormEvent.Error(
                        "تعذر تفعيل التجربة المجانية: ${error.localizedMessage ?: "تحقق من الاتصال بالإنترنت"}"
                    )
                )
            }
        }
    }

    companion object {
        fun resolveAccessState(
            user: FirebaseUser,
            activation: UserActivation?,
            isDelegatedAdmin: Boolean,
            nowMillis: Long = System.currentTimeMillis(),
            currentDeviceKey: String = "",
            currentDeviceModel: String = ""
        ): AccessGateUiState = resolveAccessStateForAccount(
            uid = user.uid,
            email = user.email.orEmpty(),
            isEmailVerified = user.isEmailVerified,
            displayName = user.displayName.orEmpty(),
            activation = activation,
            isDelegatedAdmin = isDelegatedAdmin,
            nowMillis = nowMillis,
            currentDeviceKey = currentDeviceKey,
            currentDeviceModel = currentDeviceModel
        )

        fun resolveAccessStateForAccount(
            uid: String,
            email: String,
            isEmailVerified: Boolean,
            displayName: String = "",
            activation: UserActivation?,
            isDelegatedAdmin: Boolean = false,
            nowMillis: Long = System.currentTimeMillis(),
            currentDeviceKey: String = "",
            currentDeviceModel: String = ""
        ): AccessGateUiState {
            if (ActivationRepository.isOwnerEmail(email, isEmailVerified) || isDelegatedAdmin) {
                return AccessGateUiState.Unlocked(
                    UserAccessSession(
                        uid = uid,
                        email = email,
                        displayName = displayName.takeIf { it.isNotBlank() } ?: "مالك البرنامج",
                        role = AccessRole.OWNER,
                        expiresAtMillis = null,
                        isLifetime = true,
                        activation = activation
                    )
                )
            }

            if (activation == null) {
                return AccessGateUiState.NeedsRequest(
                    email = email,
                    defaultName = displayName.takeIf { it.isNotBlank() }
                        ?: email.substringBefore('@')
                )
            }

            return when (activation.status) {
                ActivationStatus.PENDING -> AccessGateUiState.WaitingApproval(activation)
                ActivationStatus.REJECTED -> AccessGateUiState.Rejected(activation)
                ActivationStatus.SUSPENDED ->
                    AccessGateUiState.SuspendedOrExpired(activation, isExpired = false)
                ActivationStatus.APPROVED -> {
                    if (activation.approvedRole == AccessRole.NONE) {
                        AccessGateUiState.WaitingApproval(activation)
                    } else if (activation.isExpiredAt(nowMillis)) {
                        AccessGateUiState.SuspendedOrExpired(activation, isExpired = true)
                    } else if (
                        currentDeviceKey.isNotBlank() &&
                        !activation.isAllowedOnDevice(currentDeviceKey)
                    ) {
                        AccessGateUiState.DeviceMismatch(
                            activation = activation,
                            currentDeviceKey = currentDeviceKey,
                            currentDeviceModel = currentDeviceModel
                        )
                    } else {
                        AccessGateUiState.Unlocked(
                            UserAccessSession(
                                uid = uid,
                                email = activation.email.ifBlank { email },
                                displayName = activation.displayName.ifBlank { displayName },
                                role = activation.approvedRole,
                                expiresAtMillis = activation.expiresAtMillis,
                                isLifetime = activation.isLifetimeApproval,
                                isTrial = activation.isTrialSubscription,
                                activation = activation
                            )
                        )
                    }
                }
            }
        }
    }
}
