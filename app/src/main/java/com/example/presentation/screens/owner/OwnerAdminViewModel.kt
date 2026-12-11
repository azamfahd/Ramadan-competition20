package com.example.presentation.screens.owner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ActivationRepository
import com.example.data.repository.DatabaseConnectionReport
import com.example.domain.model.AccessRole
import com.example.domain.model.ActivationStatus
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserActivation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OwnerFilter(val labelAr: String) {
    PENDING("قيد الانتظار"),
    ACTIVE("المفعّلون"),
    INACTIVE("المرفوضة / المنتهية"),
    ALL("الكل")
}

data class OwnerAdminUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val filter: OwnerFilter = OwnerFilter.PENDING,
    val searchQuery: String = "",
    val allItems: List<UserActivation> = emptyList(),
    val filteredItems: List<UserActivation> = emptyList(),
    val pendingCount: Int = 0,
    val activeCount: Int = 0,
    val inactiveCount: Int = 0,
    val isActionInProgress: Boolean = false
)

sealed interface OwnerAdminEvent {
    data class Info(val message: String) : OwnerAdminEvent
    data class Error(val message: String) : OwnerAdminEvent
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class OwnerAdminViewModel(
    private val activationRepository: ActivationRepository
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val filterFlow = MutableStateFlow(OwnerFilter.PENDING)
    private val searchFlow = MutableStateFlow("")
    private val actionInProgressFlow = MutableStateFlow(false)

    private val _events = MutableSharedFlow<OwnerAdminEvent>()
    val events = _events.asSharedFlow()

    private val _connectionReport = MutableStateFlow<DatabaseConnectionReport?>(null)
    val connectionReport: StateFlow<DatabaseConnectionReport?> = _connectionReport.asStateFlow()

    private val _isCheckingConnection = MutableStateFlow(false)
    val isCheckingConnection: StateFlow<Boolean> = _isCheckingConnection.asStateFlow()

    val uiState: StateFlow<OwnerAdminUiState> = retryTrigger
        .flatMapLatest {
            combine(
                activationRepository.observeAllActivations(),
                filterFlow,
                searchFlow,
                actionInProgressFlow
            ) { items, filter, query, busy ->
                val now = System.currentTimeMillis()
                val pending = items.count { it.status == ActivationStatus.PENDING }
                val active = items.count { it.isActiveAt(now) }
                val inactive = items.count {
                    it.status == ActivationStatus.REJECTED ||
                        it.status == ActivationStatus.SUSPENDED ||
                        it.isExpiredAt(now)
                }

                val trimmedQuery = query.trim()
                val filtered = items.filter { item ->
                    val matchesFilter = when (filter) {
                        OwnerFilter.PENDING -> item.status == ActivationStatus.PENDING
                        OwnerFilter.ACTIVE -> item.isActiveAt(now)
                        OwnerFilter.INACTIVE -> item.status == ActivationStatus.REJECTED ||
                            item.status == ActivationStatus.SUSPENDED ||
                            item.isExpiredAt(now)
                        OwnerFilter.ALL -> true
                    }
                    val matchesSearch = trimmedQuery.isEmpty() ||
                        item.displayName.contains(trimmedQuery, ignoreCase = true) ||
                        item.email.contains(trimmedQuery, ignoreCase = true) ||
                        item.organizationName.contains(trimmedQuery, ignoreCase = true) ||
                        item.deviceSignatureKey.contains(trimmedQuery, ignoreCase = true) ||
                        item.boundDeviceKey.contains(trimmedQuery, ignoreCase = true) ||
                        item.deviceModel.contains(trimmedQuery, ignoreCase = true)
                    matchesFilter && matchesSearch
                }

                OwnerAdminUiState(
                    isLoading = false,
                    errorMessage = null,
                    filter = filter,
                    searchQuery = query,
                    allItems = items,
                    filteredItems = filtered,
                    pendingCount = pending,
                    activeCount = active,
                    inactiveCount = inactive,
                    isActionInProgress = busy
                )
            }.catch { error ->
                val msg = activationRepository.describeFirestoreFailure(error)
                emit(
                    OwnerAdminUiState(
                        isLoading = false,
                        errorMessage = msg,
                        filter = filterFlow.value,
                        searchQuery = searchFlow.value
                    )
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = OwnerAdminUiState()
        )

    fun setFilter(filter: OwnerFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchFlow.value = query
    }

    fun retry() {
        activationRepository.triggerOwnerListRefresh()
        retryTrigger.value++
    }

    fun checkDatabaseConnection() {
        if (_isCheckingConnection.value) return
        viewModelScope.launch {
            _isCheckingConnection.value = true
            val report = activationRepository.testServerConnection()
            _connectionReport.value = report
            _isCheckingConnection.value = false
        }
    }

    fun dismissConnectionReport() {
        _connectionReport.value = null
    }

    fun approveRequest(
        item: UserActivation,
        role: AccessRole,
        plan: SubscriptionPlan,
        lockToDevice: Boolean = true
    ) {
        val deviceKeyToBind = if (lockToDevice) item.deviceSignatureKey else ""
        runAction("تم تفعيل حساب ${item.displayName} بصلاحية ${role.titleAr}.") {
            activationRepository.approveActivation(
                targetUid = item.userId,
                approvedRole = role,
                approvedDays = plan.days,
                isLifetime = plan.isLifetimePlan,
                boundDeviceKey = deviceKeyToBind
            )
        }
    }

    fun approveWithCustomDays(
        item: UserActivation,
        role: AccessRole,
        days: Int,
        isLifetime: Boolean,
        lockToDevice: Boolean = true
    ) {
        val deviceKeyToBind = if (lockToDevice) item.deviceSignatureKey else ""
        runAction("تم تفعيل حساب ${item.displayName} بنجاح.") {
            activationRepository.approveActivation(
                targetUid = item.userId,
                approvedRole = role,
                approvedDays = days,
                isLifetime = isLifetime,
                boundDeviceKey = deviceKeyToBind
            )
        }
    }

    fun resetDeviceBinding(item: UserActivation) {
        runAction("تم فك ربط الجهاز لحساب ${item.displayName}. سيتم الربط بالجهاز الجديد عند فتح التطبيق.") {
            activationRepository.updateDeviceBinding(
                targetUid = item.userId,
                boundDeviceKey = ""
            )
        }
    }

    fun bindToRequestDevice(item: UserActivation) {
        val key = item.deviceSignatureKey.trim()
        if (key.isBlank()) return
        runAction("تم ربط حساب ${item.displayName} بمفتاح الجهاز المسجل.") {
            activationRepository.updateDeviceBinding(
                targetUid = item.userId,
                boundDeviceKey = key
            )
        }
    }

    fun extendSubscription(item: UserActivation, extraDays: Int) {
        runAction("تم تمديد اشتراك ${item.displayName} لمدة $extraDays يوماً.") {
            activationRepository.extendSubscription(
                targetUid = item.userId,
                currentExpiresAtMillis = item.expiresAtMillis,
                currentApprovedDays = item.approvedDays,
                extraDays = extraDays
            )
        }
    }

    fun updateRole(item: UserActivation, newRole: AccessRole) {
        runAction("تم تحديث صلاحية ${item.displayName} إلى ${newRole.titleAr}.") {
            activationRepository.updateUserRole(
                targetUid = item.userId,
                newRole = newRole
            )
        }
    }

    fun rejectRequest(item: UserActivation, reason: String) {
        runAction("تم رفض طلب ${item.displayName}.") {
            activationRepository.rejectOrSuspendActivation(
                targetUid = item.userId,
                newStatus = ActivationStatus.REJECTED,
                reason = reason
            )
        }
    }

    fun suspendUser(item: UserActivation, reason: String) {
        runAction("تم إيقاف حساب ${item.displayName}.") {
            activationRepository.rejectOrSuspendActivation(
                targetUid = item.userId,
                newStatus = ActivationStatus.SUSPENDED,
                reason = reason
            )
        }
    }

    fun deleteUserRecord(item: UserActivation) {
        runAction("تم حذف سجل ${item.displayName}.") {
            activationRepository.deleteActivation(item.userId)
        }
    }

    private fun runAction(
        successMessage: String,
        block: suspend () -> Result<Unit>
    ) {
        if (actionInProgressFlow.value) return
        viewModelScope.launch {
            actionInProgressFlow.value = true
            val result = block()
            actionInProgressFlow.value = false
            result.fold(
                onSuccess = { _events.emit(OwnerAdminEvent.Info(successMessage)) },
                onFailure = { err ->
                    _events.emit(
                        OwnerAdminEvent.Error(
                            "فشل تنفيذ العملية: ${activationRepository.describeFirestoreFailure(err)}"
                        )
                    )
                }
            )
        }
    }
}
