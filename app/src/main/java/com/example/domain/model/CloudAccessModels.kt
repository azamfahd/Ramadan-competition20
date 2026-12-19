package com.example.domain.model

enum class AccessRole(
    val titleAr: String,
    val descriptionAr: String
) {
    OWNER(
        titleAr = "مالك البرنامج",
        descriptionAr = "كامل الصلاحيات وإدارة طلبات التفعيل ومراقبة الغرف"
    ),
    MANAGER(
        titleAr = "مدير المسابقة",
        descriptionAr = "إدارة الفرق والأسئلة والجلسات والشبكة والبث ولجنة التحكيم"
    ),
    COMMITTEE_MEMBER(
        titleAr = "عضو لجنة التحكيم",
        descriptionAr = "إدارة الجلسة المباشرة والأسئلة والنقاط وفق الصلاحيات المحددة"
    ),
    TEAM_LEADER(
        titleAr = "رئيس فريق (الفرق)",
        descriptionAr = "الربط عبر الشبكة المحلية وإرسال سرعة الجرس والإجابة"
    ),
    CONTESTANT(
        titleAr = "متسابق / مشاهد",
        descriptionAr = "متابعة البث المباشر للجمهور وترتيب الفرق والنتائج"
    ),
    VIEWER(
        titleAr = "مشاهد البث",
        descriptionAr = "متابعة البث الحي عبر رابط المسابقة دون صلاحيات تحكم"
    ),
    NONE(
        titleAr = "غير مفعل",
        descriptionAr = "بانتظار موافقة المالك"
    );

    val canOperateOwnerConsole: Boolean
        get() = this == OWNER

    val canManageCompetition: Boolean
        get() = this == OWNER || this == MANAGER

    val canOperateLiveSession: Boolean
        get() = this == OWNER || this == MANAGER || this == COMMITTEE_MEMBER

    val canViewAudienceDisplay: Boolean
        get() = this != NONE

    companion object {
        fun fromCode(code: String?): AccessRole =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: NONE

        val requestableRoles: List<AccessRole>
            get() = listOf(MANAGER, TEAM_LEADER, CONTESTANT)

        val assignableRoles: List<AccessRole>
            get() = listOf(MANAGER, TEAM_LEADER, CONTESTANT)
    }
}

enum class SubscriptionPlan(
    val titleAr: String,
    val subtitleAr: String,
    val days: Int,
    val isLifetimePlan: Boolean = false,
    val isTrial: Boolean = false
) {
    TRIAL_3_DAYS(
        titleAr = "تجربة مجانية 3 أيام",
        subtitleAr = "تفعيل فوري لـ 3 أيام",
        days = 3,
        isTrial = true
    ),
    ONE_MONTH(
        titleAr = "شهر واحد",
        subtitleAr = "30 يوماً",
        days = 30
    ),
    SIX_MONTHS(
        titleAr = "6 أشهر",
        subtitleAr = "180 يوماً",
        days = 180
    ),
    ONE_YEAR(
        titleAr = "سنة كاملة",
        subtitleAr = "365 يوماً",
        days = 365
    ),
    TWO_YEARS(
        titleAr = "سنتان",
        subtitleAr = "730 يوماً",
        days = 730
    ),
    LIFETIME(
        titleAr = "أكثر / مفتوح",
        subtitleAr = "تفعيل طويل الأمد بدون انتهاء",
        days = 36500,
        isLifetimePlan = true
    );

    companion object {
        val paidPlans: List<SubscriptionPlan>
            get() = entries.filter { !it.isTrial }

        fun fromCode(code: String?): SubscriptionPlan =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: ONE_MONTH
    }
}

enum class ActivationStatus(val titleAr: String) {
    PENDING("قيد المراجعة"),
    APPROVED("مفعل"),
    REJECTED("مرفوض"),
    SUSPENDED("موقوف");

    companion object {
        fun fromCode(code: String?): ActivationStatus =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class PendingActivationDraft(
    val displayName: String,
    val organizationName: String,
    val note: String,
    val requestedRole: AccessRole,
    val requestedPlan: SubscriptionPlan,
    val email: String = ""
) {
    val isTrialRequest: Boolean
        get() = requestedPlan.isTrial
}

data class UserActivation(
    val userId: String,
    val displayName: String,
    val email: String,
    val organizationName: String,
    val note: String,
    val requestedRole: AccessRole,
    val approvedRole: AccessRole,
    val requestedPlan: SubscriptionPlan,
    val requestedDays: Int,
    val approvedDays: Int,
    val status: ActivationStatus,
    val rejectionReason: String,
    val usedTrial: Boolean = false,
    val deviceSignatureKey: String = "",
    val boundDeviceKey: String = "",
    val deviceModel: String = "",
    val createdAtMillis: Long?,
    val updatedAtMillis: Long?,
    val activatedAtMillis: Long?,
    val expiresAtMillis: Long?
) {
    val isTrialSubscription: Boolean
        get() = requestedPlan.isTrial || (usedTrial && approvedDays in 1..3 && requestedDays == 3)

    val isLifetimeApproval: Boolean
        get() = status == ActivationStatus.APPROVED && expiresAtMillis == null && approvedDays >= 36500

    val isDeviceBound: Boolean
        get() = boundDeviceKey.isNotBlank()

    val hasPendingDeviceChange: Boolean
        get() = boundDeviceKey.isNotBlank() &&
            deviceSignatureKey.isNotBlank() &&
            !boundDeviceKey.equals(deviceSignatureKey, ignoreCase = true)

    fun isAllowedOnDevice(currentDeviceKey: String): Boolean {
        val lockedKey = boundDeviceKey.trim()
        if (lockedKey.isBlank()) return true
        val current = currentDeviceKey.trim()
        if (current.isBlank()) return false
        return lockedKey.equals(current, ignoreCase = true)
    }

    fun isExpiredAt(nowMillis: Long): Boolean {
        val exp = expiresAtMillis ?: return false
        return status == ActivationStatus.APPROVED && exp <= nowMillis
    }

    fun isActiveAt(nowMillis: Long): Boolean =
        status == ActivationStatus.APPROVED &&
            approvedRole != AccessRole.NONE &&
            !isExpiredAt(nowMillis)

    fun remainingDaysAt(nowMillis: Long): Int? {
        if (isLifetimeApproval) return null
        val exp = expiresAtMillis ?: return null
        val diff = exp - nowMillis
        if (diff <= 0L) return 0
        return ((diff + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY).toInt()
    }

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L
        const val TRIAL_DURATION_DAYS = 3
    }
}

data class UserAccessSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val role: AccessRole,
    val expiresAtMillis: Long? = null,
    val isLifetime: Boolean = false,
    val isTrial: Boolean = false,
    val activation: UserActivation? = null,
    val pendingRequestsCount: Int = 0,
    val activeRoomId: String? = null,
    val activeBroadcastUrl: String? = null,
    val memberId: String? = null,
    val memberPinProof: String? = null,
    val committeePermissions: CommitteePermissions? = null
) {
    fun remainingDaysAt(nowMillis: Long): Int? {
        if (role == AccessRole.OWNER || isLifetime) return null
        val exp = expiresAtMillis ?: return null
        val diff = exp - nowMillis
        if (diff <= 0L) return 0
        return ((diff + UserActivation.MILLIS_PER_DAY - 1L) / UserActivation.MILLIS_PER_DAY).toInt()
    }

    companion object {
        fun previewManager(): UserAccessSession = UserAccessSession(
            uid = "preview",
            email = "",
            displayName = "مدير المسابقة",
            role = AccessRole.MANAGER,
            expiresAtMillis = null,
            isLifetime = true
        )
    }
}
