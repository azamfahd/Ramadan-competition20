package com.example.domain.model

import com.example.domain.util.ArabicTextNormalizer
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom

enum class RoomStatus(val titleAr: String) {
    ACTIVE("نشطة"),
    SUSPENDED("موقوفة من المالك"),
    ENDED("منتهية");

    companion object {
        fun fromCode(code: String?): RoomStatus =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

data class CommitteePermissions(
    val canManageSession: Boolean = true,
    val canSwitchQuestions: Boolean = true,
    val canControlTimer: Boolean = true,
    val canRecordScores: Boolean = true,
    val canRevealAnswer: Boolean = false
) {
    fun toMap(): Map<String, Boolean> = mapOf(
        "canManageSession" to canManageSession,
        "canSwitchQuestions" to canSwitchQuestions,
        "canControlTimer" to canControlTimer,
        "canRecordScores" to canRecordScores,
        "canRevealAnswer" to canRevealAnswer
    )

    fun summaryArabic(): String {
        val labels = buildList {
            if (canManageSession) add("إدارة الجلسة")
            if (canSwitchQuestions) add("تغيير الأسئلة")
            if (canControlTimer) add("المؤقت")
            if (canRecordScores) add("رصد النقاط")
            if (canRevealAnswer) add("كشف الإجابة")
        }
        return if (labels.isEmpty()) "عرض فقط" else labels.joinToString(" • ")
    }

    fun allows(type: CommitteeActionType): Boolean = when (type) {
        CommitteeActionType.SCORE_ADJUST -> canRecordScores
        CommitteeActionType.NEXT_QUESTION,
        CommitteeActionType.PREV_QUESTION -> canSwitchQuestions
        CommitteeActionType.TIMER_START,
        CommitteeActionType.TIMER_PAUSE,
        CommitteeActionType.TIMER_RESET -> canControlTimer
        CommitteeActionType.REVEAL_ANSWER,
        CommitteeActionType.HIDE_ANSWER -> canRevealAnswer
        CommitteeActionType.SWITCH_TEAM -> canManageSession
    }

    companion object {
        fun fromMap(map: Map<*, *>?): CommitteePermissions = CommitteePermissions(
            canManageSession = (map?.get("canManageSession") as? Boolean) ?: false,
            canSwitchQuestions = (map?.get("canSwitchQuestions") as? Boolean) ?: false,
            canControlTimer = (map?.get("canControlTimer") as? Boolean) ?: false,
            canRecordScores = (map?.get("canRecordScores") as? Boolean) ?: false,
            canRevealAnswer = (map?.get("canRevealAnswer") as? Boolean) ?: false
        )

        fun defaultJudge(): CommitteePermissions = CommitteePermissions(
            canManageSession = true,
            canSwitchQuestions = true,
            canControlTimer = true,
            canRecordScores = true,
            canRevealAnswer = false
        )

        fun scoreKeeperOnly(): CommitteePermissions = CommitteePermissions(
            canManageSession = false,
            canSwitchQuestions = false,
            canControlTimer = false,
            canRecordScores = true,
            canRevealAnswer = false
        )
    }
}

data class CompetitionRoom(
    val roomId: String,
    val managerUid: String,
    val managerName: String,
    val competitionName: String,
    val organizerName: String = "",
    val broadcastToken: String,
    val cloudBroadcastUrl: String,
    val lanBroadcastUrl: String = "",
    val isLive: Boolean = false,
    val status: RoomStatus = RoomStatus.ACTIVE,
    val suspensionReason: String = "",
    val allowCommitteeJoin: Boolean = true,
    val committeeCount: Int = 0,
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null
)

data class LiveTeamScore(
    val id: Int = 0,
    val name: String = "",
    val color: String = "#0B5D41",
    val totalPoints: Int = 0
)

data class LiveBroadcastState(
    val roomId: String = "",
    val managerUid: String = "",
    val competitionName: String = "المسابقة الرمضانية",
    val organizerName: String = "",
    val isLive: Boolean = false,
    val dayId: Int = 1,
    val sectionNumber: Int = 1,
    val sectionName: String = "الفقرة الجماعية",
    val questionText: String = "",
    val questionType: String = "DIRECT",
    val options: List<String> = emptyList(),
    val requiredLetter: String = "",
    val surahHint: String = "",
    val showAnswer: Boolean = false,
    val revealedAnswer: String = "",
    val timerSecondsLeft: Int = 0,
    val timerRunning: Boolean = false,
    val activeTeamName: String = "",
    val buzzerWinnerName: String = "",
    val teams: List<LiveTeamScore> = emptyList(),
    val updatedAtMillis: Long? = null
)

data class CommitteeMember(
    val memberId: String,
    val roomId: String,
    val managerUid: String,
    val displayName: String,
    val normalizedName: String,
    val pinSalt: String,
    val pinHash: String,
    val isActive: Boolean = true,
    val permissions: CommitteePermissions = CommitteePermissions.defaultJudge(),
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null
)

enum class CommitteeActionType(val titleAr: String) {
    SCORE_ADJUST("تعديل نقاط"),
    NEXT_QUESTION("السؤال التالي"),
    PREV_QUESTION("السؤال السابق"),
    TIMER_START("تشغيل المؤقت"),
    TIMER_PAUSE("إيقاف المؤقت"),
    TIMER_RESET("إعادة ضبط المؤقت"),
    REVEAL_ANSWER("كشف الإجابة"),
    HIDE_ANSWER("إخفاء الإجابة"),
    SWITCH_TEAM("تبديل الفريق");

    companion object {
        fun fromCode(code: String?): CommitteeActionType? =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class CommitteeActionStatus(val titleAr: String) {
    PENDING("قيد التنفيذ"),
    APPLIED("مُنفّذ"),
    REJECTED("مرفوض");

    companion object {
        fun fromCode(code: String?): CommitteeActionStatus =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class CommitteeAction(
    val actionId: String,
    val roomId: String,
    val memberId: String,
    val memberName: String,
    val pinProof: String,
    val type: CommitteeActionType,
    val targetTeamName: String = "",
    val pointsDelta: Int = 0,
    val note: String = "",
    val status: CommitteeActionStatus = CommitteeActionStatus.PENDING,
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null
)

sealed interface ParsedBroadcastLink {
    data class CloudRoom(val roomId: String, val token: String) : ParsedBroadcastLink
    data class LocalLan(
        val baseUrl: String,
        val tlsFingerprint: String? = null
    ) : ParsedBroadcastLink
    data object Invalid : ParsedBroadcastLink
}

data class CommitteeSessionInfo(
    val roomId: String,
    val broadcastUrl: String,
    val memberId: String,
    val displayName: String,
    val pinProof: String,
    val isLanMode: Boolean,
    val lanBaseUrl: String = "",
    val competitionName: String = "",
    val permissions: CommitteePermissions,
    val tlsFingerprint: String? = null
)

data class TeamLeaderAccount(
    val slot: Int, // 1 or 2
    val teamName: String,
    val leaderName: String,
    val normalizedLeaderName: String,
    val passwordSalt: String,
    val passwordHash: String,
    val isActive: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class TeamLeaderSessionInfo(
    val baseUrl: String,
    val localCode: String,
    val teamId: Int,
    val teamName: String,
    val leaderName: String,
    val authProof: String,
    val hostPin: String,
    val competitionName: String = "",
    val tlsFingerprint: String? = null
)

object LocalBroadcastCodeCodec {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // 32 chars (no 0/O/1/I)
    private const val PREFIX = "LB"
    private const val PREFIX_HTTPS = "LS"

    fun encode(ipAddress: String, port: Int, useHttps: Boolean = false): String? {
        val parts = ipAddress.trim().split('.')
        if (parts.size != 4) return null
        val octets = parts.map { it.toIntOrNull() ?: return null }
        if (octets.any { it !in 0..255 }) return null
        if (port !in 1..65535) return null

        val ipBits = (octets[0].toLong() shl 24) or
            (octets[1].toLong() shl 16) or
            (octets[2].toLong() shl 8) or
            octets[3].toLong()
        val payload48 = (ipBits shl 16) or (port.toLong() and 0xFFFFL)
        val checksum12 = computeChecksum12(payload48)
        val combined60 = (payload48 shl 12) or checksum12

        val chars = CharArray(12)
        var value = combined60
        for (i in 11 downTo 0) {
            chars[i] = ALPHABET[(value and 0x1FL).toInt()]
            value = value ushr 5
        }
        val body = String(chars)
        val activePrefix = if (useHttps) PREFIX_HTTPS else PREFIX
        return "$activePrefix-${body.substring(0, 4)}-${body.substring(4, 8)}-${body.substring(8, 12)}"
    }

    fun decodeToBaseUrl(rawInput: String): String? {
        val clean = rawInput.trim().uppercase()
            .replace(" ", "")
            .replace("-", "")
            .replace("_", "")
        val (scheme, body) = when {
            clean.startsWith(PREFIX) && clean.length == 14 -> "http" to clean.substring(2)
            clean.startsWith(PREFIX_HTTPS) && clean.length == 14 -> "https" to clean.substring(2)
            else -> return null
        }
        var combined60 = 0L
        for (ch in body) {
            val idx = ALPHABET.indexOf(ch)
            if (idx < 0) return null
            combined60 = (combined60 shl 5) or idx.toLong()
        }
        val payload48 = combined60 ushr 12
        val checksum12 = combined60 and 0xFFFL
        if (computeChecksum12(payload48) != checksum12) return null

        val port = (payload48 and 0xFFFFL).toInt()
        val ipBits = payload48 ushr 16
        val o0 = ((ipBits ushr 24) and 0xFFL).toInt()
        val o1 = ((ipBits ushr 16) and 0xFFL).toInt()
        val o2 = ((ipBits ushr 8) and 0xFFL).toInt()
        val o3 = (ipBits and 0xFFL).toInt()
        if (port !in 1..65535) return null
        return "$scheme://$o0.$o1.$o2.$o3:$port"
    }

    fun looksLikeLocalCode(rawInput: String): Boolean {
        val clean = rawInput.trim().uppercase().replace(" ", "").replace("-", "")
        return (clean.startsWith(PREFIX) || clean.startsWith(PREFIX_HTTPS)) && clean.length >= 6
    }

    private fun computeChecksum12(payload48: Long): Long {
        // Simple stable 12-bit mix checksum for instant typo detection
        var h = payload48 xor (payload48 ushr 17)
        h = (h * 0x45D9F3BL) and 0xFFFFFFFFFFFFL
        h = h xor (h ushr 13) xor (h ushr 29)
        return h and 0xFFFL
    }
}

object BroadcastLinkParser {
    const val DEEP_LINK_SCHEME = "ramadanquiz"
    const val DEFAULT_WATCH_HOST = "ramadanquiz-watch.web.app"

    fun buildCloudBroadcastUrl(roomId: String, token: String): String =
        "https://$DEFAULT_WATCH_HOST/watch?room=${roomId.trim()}&token=${token.trim()}"

    fun buildDeepLinkUrl(roomId: String, token: String): String =
        "$DEEP_LINK_SCHEME://watch?room=${roomId.trim()}&token=${token.trim()}"

    fun parse(rawInput: String): ParsedBroadcastLink {
        val raw = rawInput.trim()
        if (raw.isBlank()) return ParsedBroadcastLink.Invalid

        // Compact offline local broadcast code (LB-... for HTTP, LS-... for HTTPS)
        LocalBroadcastCodeCodec.decodeToBaseUrl(raw)?.let { baseUrl ->
            return ParsedBroadcastLink.LocalLan(baseUrl = baseUrl)
        }

        // Raw competition Room ID entered directly
        if (raw.matches(Regex("^RQ-[A-Za-z0-9\\-]{3,36}$"))) {
            return ParsedBroadcastLink.CloudRoom(roomId = raw.uppercase(), token = "")
        }

        // Local LAN URL (Wi-Fi / hotspot IP, including /tv, /team or ?fp=... paths)
        val uri = runCatching { URI(if (raw.contains("://")) raw else "http://$raw") }.getOrNull()
        val host = uri?.host.orEmpty().lowercase()
        if (uri != null && (isLocalHost(host) || raw.startsWith("http://192.168.") || raw.startsWith("https://192.168.") || raw.startsWith("http://10.") || raw.startsWith("https://10.") || raw.startsWith("http://172.") || raw.startsWith("https://172."))) {
            val port = if (uri.port > 0) ":${uri.port}" else ""
            val scheme = if (uri.scheme.equals("https", true)) "https" else "http"
            val fp = uri.rawQuery
                ?.let { parseQueryParams(it)["fp"] }
                ?.trim()
                ?.replace(":", "")
                ?.lowercase()
                ?.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
            return ParsedBroadcastLink.LocalLan(baseUrl = "$scheme://$host$port", tlsFingerprint = fp)
        }

        // Cloud link or app deep link with query params (?room=...&token=...)
        val query = uri?.rawQuery.orEmpty()
        if (query.isNotBlank()) {
            val params = parseQueryParams(query)
            val roomId = (params["room"] ?: params["roomId"] ?: params["id"]).orEmpty().trim().uppercase()
            val token = (params["token"] ?: params["t"]).orEmpty().trim()
            if (roomId.matches(Regex("^RQ-[A-Z0-9\\-]{3,36}$"))) {
                return ParsedBroadcastLink.CloudRoom(roomId = roomId, token = token)
            }
        }

        // Fallback: extract RQ-XXXX pattern inside any pasted message/URL
        val match = Regex("(RQ-[A-Z0-9\\-]{4,36})", RegexOption.IGNORE_CASE).find(raw)
        if (match != null) {
            return ParsedBroadcastLink.CloudRoom(roomId = match.groupValues[1].uppercase(), token = "")
        }

        return ParsedBroadcastLink.Invalid
    }

    private fun isLocalHost(host: String): Boolean {
        if (host.isBlank()) return false
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.matches(Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*"))
    }

    private fun parseQueryParams(query: String): Map<String, String> =
        query.split("&")
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else {
                    val key = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
                    val value = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
                    key to value
                }
            }
            .toMap()
}

object RoomSecurityCrypto {
    private const val ROOM_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val TOKEN_CHARS = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun generateRoomId(): String {
        val part1 = randomChars(ROOM_CHARS, 4)
        val part2 = randomChars(ROOM_CHARS, 4)
        return "RQ-$part1-$part2"
    }

    fun generateBroadcastToken(length: Int = 16): String =
        randomChars(TOKEN_CHARS, length)

    fun generatePin(digits: Int = 6): String {
        val safeDigits = digits.coerceIn(4, 6)
        repeat(64) {
            val pool = ('0'..'9').toMutableList()
            val firstIdx = 1 + secureRandom.nextInt(9) // non-zero leading digit
            val firstChar = pool.removeAt(firstIdx)
            val sb = StringBuilder(safeDigits).append(firstChar)
            repeat(safeDigits - 1) {
                val nextIdx = secureRandom.nextInt(pool.size)
                sb.append(pool.removeAt(nextIdx))
            }
            val candidate = sb.toString()
            if (!isSequentialDigits(candidate)) {
                return candidate
            }
        }
        return if (safeDigits == 6) "482915" else "4829"
    }

    fun validateStrongSixDigitPin(pin: String): String? {
        val clean = pin.trim()
        if (!clean.matches(Regex("^\\d{6}$"))) {
            return "يجب أن يتكون الرمز من 6 أرقام."
        }
        if (clean.toSet().size < 6) {
            return "يجب أن تكون أرقام الرمز الـ 6 غير مكررة (مثال: 482915)."
        }
        if (isSequentialDigits(clean)) {
            return "اختر رمزاً غير متسلسل (تجنب الأرقام المتتالية مثل 123456)."
        }
        return null
    }

    fun validateTeamLeaderPassword(raw: String): String? {
        val clean = raw.trim()
        if (clean.length < 6) {
            return "كلمة المرور يجب أن تتكون من 6 أرقام أو أحرف على الأقل."
        }
        if (clean.all { it.isDigit() }) {
            return validateStrongSixDigitPin(clean)
        }
        if (clean.toSet().size < 5) {
            return "استخدم كلمة مرور غير مكررة (5 رموز مختلفة على الأقل)."
        }
        return null
    }

    private fun isSequentialDigits(digits: String): Boolean =
        "0123456789".contains(digits) || "9876543210".contains(digits)

    fun generateLeaderPassword(length: Int = 6): String =
        if (length == 6) generatePin(6)
        else randomChars("23456789ABCDEFGHJKLMNPQRSTUVWXYZ", length.coerceIn(6, 12))

    fun generateSalt(length: Int = 16): String =
        randomChars(TOKEN_CHARS, length)

    fun normalizeMemberName(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        return ArabicTextNormalizer.normalize(trimmed).ifBlank { trimmed.lowercase() }
    }

    fun deriveMemberId(roomId: String, displayName: String): String {
        val norm = normalizeMemberName(displayName)
        val digest = sha256Hex("${roomId.trim().uppercase()}:$norm")
        return "cm_${digest.take(24)}"
    }

    fun hashPin(salt: String, pin: String): String =
        sha256Hex("${salt.trim()}:${pin.trim()}")

    fun sha256Hex(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return buildString(bytes.size * 2) {
            for (b in bytes) {
                append("%02x".format(b.toInt() and 0xff))
            }
        }
    }

    private fun randomChars(alphabet: String, count: Int): String = buildString(count) {
        repeat(count) {
            append(alphabet[secureRandom.nextInt(alphabet.length)])
        }
    }
}
