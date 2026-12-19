package com.example.data.network

import com.example.data.audio.QuizAudioPlayer
import com.example.domain.repository.SettingsRepository
import com.example.presentation.screens.display.AudienceDisplaySnapshot
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import com.example.domain.model.CommitteeAction
import com.example.domain.model.CommitteeActionStatus
import com.example.domain.model.CommitteeActionType
import com.example.domain.model.CommitteeMember
import com.example.domain.model.LocalBroadcastCodeCodec
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.TeamLeaderAccount
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class ConnectedTeamClient(
    val teamId: Int,
    val teamName: String,
    val deviceName: String,
    val joinedAtMs: Long
)

data class BuzzerPress(
    val teamId: Int,
    val teamName: String,
    val pressedAtMs: Long,
    val deltaMs: Long
)

data class TeamAnswerSubmission(
    val teamId: Int,
    val teamName: String,
    val answerText: String,
    val optionIndex: Int?,
    val submittedAtMs: Long
)

data class LanHostStatus(
    val isRunning: Boolean = false,
    val isBroadcastLive: Boolean = false,
    val roomId: String = "",
    val broadcastToken: String = "",
    val hostIp: String? = null,
    val port: Int = 8080,
    val pinCode: String = "1447",
    val connectedClients: List<ConnectedTeamClient> = emptyList(),
    val committeeConnectedNames: List<String> = emptyList(),
    val buzzerLocked: Boolean = false,
    val buzzerQueue: List<BuzzerPress> = emptyList(),
    val teamSubmissions: Map<Int, TeamAnswerSubmission> = emptyMap(),
    val errorMessage: String? = null
) {
    val baseUrl: String? get() = hostIp?.let { "http://$it:$port" }
    val tvUrl: String? get() = baseUrl?.let { "$it/tv" }
    val teamUrl: String? get() = baseUrl?.let { "$it/team" }
    val localBroadcastCode: String? get() = hostIp?.let { LocalBroadcastCodeCodec.encode(it, port) }
    val buzzerWinner: BuzzerPress? get() = buzzerQueue.firstOrNull()
}

class LanSessionManager(
    private val audienceHolder: AudienceDisplayStateHolder,
    private val audioPlayer: QuizAudioPlayer? = null,
    private val settingsRepository: SettingsRepository? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(LanHostStatus(pinCode = generatePin()))
    val status: StateFlow<LanHostStatus> = _status.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var executor: ExecutorService? = null
    private var snapshotCollectorJob: Job? = null
    private var sseDispatchJob: Job? = null
    private val sseBroadcastSignal = Channel<Unit>(Channel.CONFLATED)
    private val sseClients = CopyOnWriteArrayList<SseClient>()
    private val stateLock = Any()
    @Volatile
    private var localCommitteeMembers: List<CommitteeMember> = emptyList()
    @Volatile
    private var teamLeaderAccounts: List<TeamLeaderAccount> = emptyList()
    @Volatile
    private var roomSuspensionReason: String? = null
    @Volatile
    private var accountSuspensionReason: String? = null
    private val committeeFailedAttempts = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
    private val teamLeaderFailedAttempts = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
    private val _incomingCommitteeActions = MutableSharedFlow<CommitteeAction>(extraBufferCapacity = 32)
    val incomingCommitteeActions: SharedFlow<CommitteeAction> = _incomingCommitteeActions.asSharedFlow()

    private fun activeSuspensionReason(): String? = accountSuspensionReason ?: roomSuspensionReason

    fun setRoomSuspensionLock(locked: Boolean, reason: String = "") {
        roomSuspensionReason = if (locked) {
            reason.trim().ifBlank { "تم إيقاف غرفة البث مؤقتاً من قِبل مالك البرنامج." }
        } else {
            null
        }
        applySuspensionLockState()
    }

    fun setAccountSuspensionLock(locked: Boolean, reason: String = "") {
        accountSuspensionReason = if (locked) {
            reason.trim().ifBlank { "تم إيقاف صلاحية مدير المسابقة من قِبل مالك البرنامج." }
        } else {
            null
        }
        applySuspensionLockState()
    }

    private fun applySuspensionLockState() {
        val reason = activeSuspensionReason()
        if (reason != null) {
            setBroadcastLive(false)
            stopServer()
            _status.update { it.copy(errorMessage = reason) }
        } else {
            _status.update { current ->
                if (current.errorMessage != null && !current.isRunning) {
                    current.copy(errorMessage = null)
                } else {
                    current
                }
            }
        }
    }

    fun setBroadcastLive(live: Boolean) {
        val effectiveLive = live && activeSuspensionReason() == null
        _status.update { it.copy(isBroadcastLive = effectiveLive) }
        broadcastSse()
    }

    fun syncRoomConfig(roomId: String, broadcastToken: String, members: List<CommitteeMember>) {
        localCommitteeMembers = members
        _status.update {
            it.copy(
                roomId = roomId.trim().uppercase(),
                broadcastToken = broadcastToken.trim()
            )
        }
    }

    fun syncTeamLeaders(accounts: List<TeamLeaderAccount>) {
        teamLeaderAccounts = accounts
    }

    fun startServer(preferredPort: Int = 8080): Result<LanHostStatus> {
        activeSuspensionReason()?.let { reason ->
            _status.update { it.copy(isRunning = false, isBroadcastLive = false, errorMessage = reason) }
            return Result.failure(IllegalStateException(reason))
        }
        val currentSocket = serverSocket
        if (_status.value.isRunning && currentSocket != null && !currentSocket.isClosed) {
            val refreshedIp = detectLocalIpAddress() ?: _status.value.hostIp
            _status.update { it.copy(hostIp = refreshedIp, errorMessage = null) }
            return Result.success(_status.value)
        }

        return runCatching {
            val boundSocket = openSocket(preferredPort)
            val ip = detectLocalIpAddress() ?: "127.0.0.1"
            serverSocket = boundSocket
            executor = ThreadPoolExecutor(
                4,
                24,
                30L,
                TimeUnit.SECONDS,
                LinkedBlockingQueue(64),
                ThreadPoolExecutor.DiscardOldestPolicy()
            )

            _status.update {
                it.copy(
                    isRunning = true,
                    hostIp = ip,
                    port = boundSocket.localPort,
                    errorMessage = if (ip == "127.0.0.1") {
                        "لم يتم العثور على شبكة Wi-Fi أو نقطة اتصال نشطة"
                    } else null
                )
            }

            sseDispatchJob?.cancel()
            sseDispatchJob = scope.launch {
                for (unused in sseBroadcastSignal) {
                    flushSseClients()
                }
            }

            snapshotCollectorJob?.cancel()
            snapshotCollectorJob = scope.launch {
                audienceHolder.snapshot.collect {
                    broadcastSse()
                }
            }

            acceptThread = Thread {
                while (!boundSocket.isClosed) {
                    try {
                        val client = boundSocket.accept()
                        executor?.submit { handleClient(client) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }.apply {
                isDaemon = true
                name = "LanSessionAcceptThread"
                start()
            }
            _status.value
        }.onFailure { e ->
            _status.update { it.copy(isRunning = false, errorMessage = e.message ?: "تعذر بدء الخادم المحلي") }
        }
    }

    fun stopServer() {
        snapshotCollectorJob?.cancel()
        snapshotCollectorJob = null
        sseDispatchJob?.cancel()
        sseDispatchJob = null
        sseClients.forEach { it.close() }
        sseClients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor?.shutdownNow()
        executor = null
        acceptThread = null
        _status.update { it.copy(isRunning = false) }
    }

    fun regeneratePin() {
        _status.update { it.copy(pinCode = generatePin()) }
    }

    fun resetQuestionRound() {
        synchronized(stateLock) {
            _status.update {
                it.copy(
                    buzzerLocked = false,
                    buzzerQueue = emptyList(),
                    teamSubmissions = emptyMap()
                )
            }
        }
        broadcastSse()
    }

    fun unlockBuzzerOnly() {
        synchronized(stateLock) {
            _status.update { it.copy(buzzerLocked = false, buzzerQueue = emptyList()) }
        }
        broadcastSse()
    }

    fun refreshLocalIp() {
        val ip = detectLocalIpAddress() ?: _status.value.hostIp
        _status.update { it.copy(hostIp = ip) }
    }

    private fun openSocket(preferredPort: Int): ServerSocket {
        for (p in preferredPort..(preferredPort + 10)) {
            try {
                return ServerSocket(p).apply { reuseAddress = true }
            } catch (_: Exception) {
                // try next port
            }
        }
        return ServerSocket(0)
    }

    fun detectLocalIpAddress(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<String>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            candidates += ip
                        }
                    }
                }
            }
            candidates.firstOrNull { it.startsWith("192.168.") } ?: candidates.firstOrNull()
        }.getOrNull()
    }

    private fun handleClient(socket: Socket) {
        var keepAliveSse = false
        try {
            socket.soTimeout = 15_000
            val input = BufferedInputStream(socket.getInputStream())
            val rawHeader = readHeaders(input) ?: return
            val lines = rawHeader.split("\r\n")
            val requestLine = lines.firstOrNull() ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase() ?: return
            val path = parts.getOrNull(1)?.substringBefore('?') ?: "/"

            val contentLength = lines.drop(1)
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toIntOrNull()
                ?.coerceIn(0, 64_000) ?: 0

            val body = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val r = input.read(buf, read, contentLength - read)
                    if (r == -1) break
                    read += r
                }
                String(buf, 0, read, Charsets.UTF_8)
            } else ""

            val out = socket.getOutputStream()
            when {
                method == "GET" && path == "/" -> writeHtml(out, LanWebTemplates.portalHtml())
                method == "GET" && path == "/tv" -> writeHtml(out, LanWebTemplates.tvDisplayHtml())
                method == "GET" && path == "/team" -> writeHtml(out, LanWebTemplates.teamLeaderHtml())
                method == "GET" && path == "/api/state" -> writeJson(out, 200, buildStateJson().toString())
                method == "GET" && path == "/api/events" -> {
                    keepAliveSse = true
                    socket.soTimeout = 0
                    registerSseClient(socket, out)
                }
                method == "POST" && path == "/api/join" -> handleJoin(out, body)
                method == "POST" && path == "/api/team-leader/join" -> handleTeamLeaderJoin(out, body, socket.inetAddress?.hostAddress.orEmpty())
                method == "POST" && path == "/api/buzz" -> handleBuzz(out, body)
                method == "POST" && path == "/api/answer" -> handleAnswer(out, body)
                method == "POST" && path == "/api/committee/join" -> handleCommitteeJoin(out, body, socket.inetAddress?.hostAddress.orEmpty())
                method == "POST" && path == "/api/committee/action" -> handleCommitteeAction(out, body)
                method == "OPTIONS" -> writeCorsPreflight(out)
                else -> writeJson(out, 404, """{"error":"Not found"}""")
            }
        } catch (_: Exception) {
            // client closed
        } finally {
            if (!keepAliveSse) {
                runCatching { socket.close() }
            }
        }
    }

    private fun readHeaders(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        while (sb.length < 8192) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            sb.append(b.toChar())
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        return sb.toString()
    }

    private fun handleJoin(out: OutputStream, body: String) {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val pin = obj.optString("pin", "").trim()
        val teamId = obj.optInt("teamId", -1)
        val deviceName = obj.optString("deviceName", "جهاز فريق").trim().ifBlank { "جهاز فريق" }
        val st = _status.value
        if (pin != st.pinCode) {
            writeJson(out, 403, """{"error":"رمز الجلسة غير صحيح"}""")
            return
        }
        val teamName = audienceHolder.snapshot.value.teams.firstOrNull { it.id == teamId }?.name
            ?: "فريق $teamId"
        val now = System.currentTimeMillis()
        synchronized(stateLock) {
            _status.update { current ->
                val filtered = current.connectedClients.filterNot { it.teamId == teamId && it.deviceName == deviceName }
                current.copy(
                    connectedClients = filtered + ConnectedTeamClient(
                        teamId = teamId,
                        teamName = teamName,
                        deviceName = deviceName,
                        joinedAtMs = now
                    )
                )
            }
        }
        broadcastSse()
        writeJson(out, 200, JSONObject().put("ok", true).put("teamName", teamName).toString())
    }

    private fun isAuthorizedTeamClient(pin: String, leaderAuthProof: String): Boolean {
        if (pin.isNotBlank() && pin == _status.value.pinCode) return true
        if (leaderAuthProof.isNotBlank()) {
            return teamLeaderAccounts.any {
                it.isActive && it.passwordHash.equals(leaderAuthProof, ignoreCase = true)
            }
        }
        return false
    }

    private fun handleTeamLeaderJoin(out: OutputStream, body: String, clientIp: String = "") {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val leaderName = obj.optString("leaderName", "").trim()
        val password = obj.optString("password", "").trim()
        val deviceName = obj.optString("deviceName", "هاتف رئيس الفريق").trim().ifBlank { "هاتف رئيس الفريق" }

        if (leaderName.isBlank() || password.isBlank()) {
            writeJson(out, 400, """{"error":"أدخل اسم رئيس الفريق وكلمة المرور."}""")
            return
        }

        val activeLeaders = teamLeaderAccounts.filter { it.isActive && it.leaderName.isNotBlank() && it.passwordHash.isNotBlank() }
        if (activeLeaders.isEmpty()) {
            writeJson(
                out,
                403,
                """{"error":"لم يقم مدير المسابقة بإنشاء حسابات رؤساء الفرق بعد في قسم وضع رئيس الفريق."}"""
            )
            return
        }

        val normName = RoomSecurityCrypto.normalizeMemberName(leaderName)
        val attemptKey = "${clientIp.ifBlank { "lan" }}:$normName"
        val now = System.currentTimeMillis()
        val attemptState = teamLeaderFailedAttempts[attemptKey]
        if (attemptState != null && attemptState.second > now) {
            val waitSec = ((attemptState.second - now) / 1000L).coerceAtLeast(1L)
            writeJson(
                out,
                429,
                """{"error":"محاولات خاطئة متكررة. يرجى الانتظار $waitSec ثانية قبل المحاولة مجدداً."}"""
            )
            return
        }

        val account = activeLeaders.firstOrNull { it.normalizedLeaderName == normName }
        if (account == null) {
            registerFailure(teamLeaderFailedAttempts, attemptKey, now)
            writeJson(out, 403, """{"error":"اسم رئيس الفريق غير مطابق لأي فريق مسجل لدى المدير."}""")
            return
        }

        val computedHash = RoomSecurityCrypto.hashPin(account.passwordSalt, password)
        if (!computedHash.equals(account.passwordHash, ignoreCase = true)) {
            registerFailure(teamLeaderFailedAttempts, attemptKey, now)
            writeJson(out, 403, """{"error":"كلمة المرور غير صحيحة."}""")
            return
        }

        teamLeaderFailedAttempts.remove(attemptKey)
        val snap = audienceHolder.snapshot.value
        val matchedTeam = snap.teams.firstOrNull {
            RoomSecurityCrypto.normalizeMemberName(it.name) == RoomSecurityCrypto.normalizeMemberName(account.teamName)
        } ?: snap.teams.getOrNull((account.slot - 1).coerceAtLeast(0))

        val resolvedTeamId = matchedTeam?.id ?: account.slot
        val resolvedTeamName = matchedTeam?.name?.ifBlank { account.teamName } ?: account.teamName.ifBlank { "الفريق ${account.slot}" }

        synchronized(stateLock) {
            _status.update { current ->
                val filtered = current.connectedClients.filterNot { it.teamId == resolvedTeamId && it.deviceName == deviceName }
                current.copy(
                    connectedClients = filtered + ConnectedTeamClient(
                        teamId = resolvedTeamId,
                        teamName = resolvedTeamName,
                        deviceName = "${account.leaderName} ($deviceName)",
                        joinedAtMs = now
                    )
                )
            }
        }
        broadcastSse()

        val res = JSONObject()
            .put("ok", true)
            .put("teamId", resolvedTeamId)
            .put("teamName", resolvedTeamName)
            .put("leaderName", account.leaderName)
            .put("sessionPin", _status.value.pinCode)
            .put("authProof", computedHash)
            .put("competitionName", snap.competitionName)
        writeJson(out, 200, res.toString())
    }

    private fun handleBuzz(out: OutputStream, body: String) {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val pin = obj.optString("pin", "").trim()
        val leaderAuthProof = obj.optString("leaderAuthProof", "").trim()
        val teamId = obj.optInt("teamId", -1)
        if (!isAuthorizedTeamClient(pin, leaderAuthProof)) {
            writeJson(out, 403, """{"error":"رمز الجلسة أو صلاحية رئيس الفريق غير صالحة"}""")
            return
        }

        val now = System.currentTimeMillis()
        val teamName = audienceHolder.snapshot.value.teams.firstOrNull { it.id == teamId }?.name
            ?: teamLeaderAccounts.firstOrNull { it.slot == teamId }?.teamName?.ifBlank { null }
            ?: "فريق $teamId"

        var rank = 1
        var isFirst = false
        synchronized(stateLock) {
            val current = _status.value
            val existingIdx = current.buzzerQueue.indexOfFirst { it.teamId == teamId }
            if (existingIdx >= 0) {
                rank = existingIdx + 1
                isFirst = existingIdx == 0
            } else {
                val firstTs = current.buzzerQueue.firstOrNull()?.pressedAtMs ?: now
                isFirst = current.buzzerQueue.isEmpty()
                val press = BuzzerPress(
                    teamId = teamId,
                    teamName = teamName,
                    pressedAtMs = now,
                    deltaMs = if (isFirst) 0L else (now - firstTs).coerceAtLeast(1L)
                )
                val nextQueue = current.buzzerQueue + press
                rank = nextQueue.size
                _status.update {
                    it.copy(
                        buzzerLocked = true,
                        buzzerQueue = nextQueue
                    )
                }
            }
        }
        if (isFirst) {
            scope.launch {
                val soundEnabled = runCatching { settingsRepository?.observeSettings()?.first()?.soundEnabled }.getOrNull() ?: true
                if (soundEnabled) {
                    audioPlayer?.playBuzzerChime()
                }
            }
        }
        broadcastSse()
        writeJson(out, 200, JSONObject().put("ok", true).put("isFirst", isFirst).put("rank", rank).toString())
    }

    private fun handleAnswer(out: OutputStream, body: String) {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val pin = obj.optString("pin", "").trim()
        val leaderAuthProof = obj.optString("leaderAuthProof", "").trim()
        val teamId = obj.optInt("teamId", -1)
        val answerText = obj.optString("answerText", "").trim()
        val optionIndex = if (obj.isNull("optionIndex")) null else obj.optInt("optionIndex")
        if (!isAuthorizedTeamClient(pin, leaderAuthProof)) {
            writeJson(out, 403, """{"error":"رمز الجلسة أو صلاحية رئيس الفريق غير صالحة"}""")
            return
        }
        if (answerText.isBlank()) {
            writeJson(out, 400, """{"error":"نص الإجابة فارغ"}""")
            return
        }
        val teamName = audienceHolder.snapshot.value.teams.firstOrNull { it.id == teamId }?.name
            ?: "فريق $teamId"
        val sub = TeamAnswerSubmission(
            teamId = teamId,
            teamName = teamName,
            answerText = answerText,
            optionIndex = optionIndex,
            submittedAtMs = System.currentTimeMillis()
        )
        synchronized(stateLock) {
            _status.update { current ->
                current.copy(teamSubmissions = current.teamSubmissions + (teamId to sub))
            }
        }
        broadcastSse()
        writeJson(out, 200, JSONObject().put("ok", true).toString())
    }

    private fun handleCommitteeJoin(out: OutputStream, body: String, clientIp: String = "") {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val roomId = obj.optString("roomId", "").trim().uppercase()
        val memberName = obj.optString("displayName", "").trim()
        val pin = obj.optString("pin", "").trim()
        val st = _status.value

        if (st.roomId.isNotBlank() && roomId.isNotBlank() && !st.roomId.equals(roomId, ignoreCase = true)) {
            writeJson(out, 403, """{"error":"معرف قاعدة البيانات لا يطابق المسابقة النشطة على الشبكة المحلية"}""")
            return
        }
        if (localCommitteeMembers.isEmpty()) {
            writeJson(
                out,
                403,
                """{"error":"ميزة لجنة التحكيم اختيارية ولم يضف مدير المسابقة أي أعضاء على هذا الجهاز بعد."}"""
            )
            return
        }
        val normName = RoomSecurityCrypto.normalizeMemberName(memberName)
        val attemptKey = "${clientIp.ifBlank { "lan" }}:$normName"
        val now = System.currentTimeMillis()
        val attemptState = committeeFailedAttempts[attemptKey]
        if (attemptState != null && attemptState.second > now) {
            val waitSec = ((attemptState.second - now) / 1000L).coerceAtLeast(1L)
            writeJson(
                out,
                429,
                """{"error":"محاولات خاطئة متكررة. يرجى الانتظار $waitSec ثانية قبل المحاولة مجدداً."}"""
            )
            return
        }

        val member = localCommitteeMembers.firstOrNull { it.normalizedName == normName }
        if (member == null) {
            registerCommitteeFailure(attemptKey, now)
            writeJson(out, 403, """{"error":"الاسم غير مسجل في قائمة لجنة التحكيم"}""")
            return
        }
        if (!member.isActive) {
            writeJson(out, 403, """{"error":"تم تعطيل حساب هذا العضو من المدير"}""")
            return
        }
        val computed = RoomSecurityCrypto.hashPin(member.pinSalt, pin)
        if (!computed.equals(member.pinHash, ignoreCase = true)) {
            registerCommitteeFailure(attemptKey, now)
            writeJson(out, 403, """{"error":"رمز التحقق (PIN) غير صحيح"}""")
            return
        }
        committeeFailedAttempts.remove(attemptKey)
        synchronized(stateLock) {
            _status.update { current ->
                if (current.committeeConnectedNames.contains(member.displayName)) current
                else current.copy(committeeConnectedNames = current.committeeConnectedNames + member.displayName)
            }
        }
        val snap = audienceHolder.snapshot.value
        val res = JSONObject()
            .put("ok", true)
            .put("memberId", member.memberId)
            .put("roomId", member.roomId.ifBlank { st.roomId })
            .put("displayName", member.displayName)
            .put("pinProof", computed)
            .put("competitionName", snap.competitionName)
            .put("permissions", JSONObject(member.permissions.toMap()))
        writeJson(out, 200, res.toString())
    }

    private fun registerCommitteeFailure(key: String, now: Long) =
        registerFailure(committeeFailedAttempts, key, now)

    private fun registerFailure(
        map: java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>,
        key: String,
        now: Long
    ) {
        if (map.size > 128) {
            map.entries.removeIf { it.value.second in 1..now }
        }
        val current = map[key]
        val nextCount = if (current == null || (current.second > 0 && current.second <= now)) 1 else current.first + 1
        val lockUntil = if (nextCount >= 5) now + 30_000L else 0L
        map[key] = nextCount to lockUntil
    }

    private fun handleCommitteeAction(out: OutputStream, body: String) {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val memberId = obj.optString("memberId", "").trim()
        val pinProof = obj.optString("pinProof", "").trim()
        val typeStr = obj.optString("type", "").trim()
        val targetTeamName = obj.optString("targetTeamName", "").trim()
        val pointsDelta = obj.optInt("pointsDelta", 0).coerceIn(-500, 500)
        val note = obj.optString("note", "").trim()

        val actionType = CommitteeActionType.fromCode(typeStr)
        if (actionType == null) {
            writeJson(out, 400, """{"error":"نوع الإجراء غير معروف"}""")
            return
        }
        val member = localCommitteeMembers.firstOrNull { it.memberId == memberId }
        if (member == null || !member.isActive || !member.pinHash.equals(pinProof, ignoreCase = true)) {
            writeJson(out, 403, """{"error":"تعذر التحقق من صلاحية العضو"}""")
            return
        }
        if (!member.permissions.allows(actionType)) {
            writeJson(out, 403, """{"error":"لا تملك صلاحية تنفيذ (${actionType.titleAr})"}""")
            return
        }
        val action = CommitteeAction(
            actionId = "lan_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            roomId = member.roomId,
            memberId = member.memberId,
            memberName = member.displayName,
            pinProof = pinProof,
            type = actionType,
            targetTeamName = targetTeamName,
            pointsDelta = pointsDelta,
            note = note,
            status = CommitteeActionStatus.PENDING,
            createdAtMillis = System.currentTimeMillis()
        )
        _incomingCommitteeActions.tryEmit(action)
        writeJson(out, 200, JSONObject().put("ok", true).put("actionId", action.actionId).toString())
    }

    private fun registerSseClient(socket: Socket, out: OutputStream) {
        if (sseClients.size >= 40) {
            val oldest = sseClients.removeFirstOrNull()
            oldest?.close()
        }
        val writer = BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8))
        writer.write(
            "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/event-stream; charset=UTF-8\r\n" +
                "Cache-Control: no-cache\r\n" +
                "Connection: keep-alive\r\n" +
                "Access-Control-Allow-Origin: *\r\n\r\n"
        )
        writer.write("data: ${buildStateJson()}\n\n")
        writer.flush()
        sseClients += SseClient(socket, writer)
    }

    private fun broadcastSse() {
        if (sseClients.isEmpty()) return
        // Non-blocking conflated signal so callers on Main thread NEVER perform socket I/O
        sseBroadcastSignal.trySend(Unit)
    }

    private fun flushSseClients() {
        if (sseClients.isEmpty()) return
        val payload = "data: ${buildStateJson()}\n\n"
        val dead = mutableListOf<SseClient>()
        for (client in sseClients) {
            if (!client.send(payload)) {
                dead += client
            }
        }
        if (dead.isNotEmpty()) {
            dead.forEach { it.close() }
            sseClients.removeAll(dead.toSet())
        }
    }

    fun buildStateJson(): JSONObject {
        val snap: AudienceDisplaySnapshot = audienceHolder.snapshot.value
        val st = _status.value
        return JSONObject().apply {
            put("isLive", st.isBroadcastLive)
            put("roomId", st.roomId)
            put("competitionName", snap.competitionName)
            put("organizerName", snap.organizerName)
            put("dayId", snap.dayId)
            put("sectionNumber", snap.sectionNumber)
            put("sectionName", snap.sectionName)
            put("questionText", snap.questionText ?: JSONObject.NULL)
            put("questionType", snap.questionType)
            put("options", JSONArray(snap.options))
            put("requiredLetter", snap.requiredLetter ?: JSONObject.NULL)
            put("surahHint", snap.surahHint ?: JSONObject.NULL)
            put("showAnswer", snap.showAnswer)
            put("revealedAnswer", if (snap.showAnswer) (snap.revealedAnswer ?: JSONObject.NULL) else JSONObject.NULL)
            put("timerSecondsLeft", snap.timerSecondsLeft)
            put("timerRunning", snap.timerRunning)
            put("activeTeamName", snap.activeTeamName ?: JSONObject.NULL)
            put("teams", JSONArray().apply {
                snap.teams.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("color", t.color)
                        put("totalPoints", t.totalPoints)
                    })
                }
            })
            put("buzzerLocked", st.buzzerLocked)
            put("buzzerWinner", st.buzzerWinner?.let { w ->
                JSONObject().apply {
                    put("teamId", w.teamId)
                    put("teamName", w.teamName)
                    put("pressedAtMs", w.pressedAtMs)
                    put("deltaMs", w.deltaMs)
                }
            } ?: JSONObject.NULL)
            put("buzzerQueue", JSONArray().apply {
                st.buzzerQueue.forEach { p ->
                    put(JSONObject().apply {
                        put("teamId", p.teamId)
                        put("teamName", p.teamName)
                        put("pressedAtMs", p.pressedAtMs)
                        put("deltaMs", p.deltaMs)
                    })
                }
            })
            put("teamSubmissions", JSONArray().apply {
                st.teamSubmissions.values.forEach { sub ->
                    put(JSONObject().apply {
                        put("teamId", sub.teamId)
                        put("teamName", sub.teamName)
                        put("answerText", sub.answerText)
                        put("optionIndex", sub.optionIndex ?: JSONObject.NULL)
                        put("submittedAtMs", sub.submittedAtMs)
                    })
                }
            })
            put("connectedCount", st.connectedClients.size)
        }
    }

    private fun writeHtml(out: OutputStream, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: text/html; charset=UTF-8\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun writeJson(out: OutputStream, statusCode: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val headers = "HTTP/1.1 $statusCode $statusText\r\n" +
            "Content-Type: application/json; charset=UTF-8\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun writeCorsPreflight(out: OutputStream) {
        val headers = "HTTP/1.1 204 No Content\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: Content-Type\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    private fun generatePin(): String = Random.nextInt(1000, 9999).toString()

    private class SseClient(
        private val socket: Socket,
        private val writer: BufferedWriter
    ) {
        @Synchronized
        fun send(text: String): Boolean = runCatching {
            writer.write(text)
            writer.flush()
            true
        }.getOrDefault(false)

        fun close() {
            runCatching { writer.close() }
            runCatching { socket.close() }
        }
    }
}
