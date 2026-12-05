package com.example.data.network

import com.example.data.audio.QuizAudioPlayer
import com.example.domain.repository.SettingsRepository
import com.example.presentation.screens.display.AudienceDisplaySnapshot
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
import java.util.concurrent.Executors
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
    val hostIp: String? = null,
    val port: Int = 8080,
    val pinCode: String = "1447",
    val connectedClients: List<ConnectedTeamClient> = emptyList(),
    val buzzerLocked: Boolean = false,
    val buzzerQueue: List<BuzzerPress> = emptyList(),
    val teamSubmissions: Map<Int, TeamAnswerSubmission> = emptyMap(),
    val errorMessage: String? = null
) {
    val baseUrl: String? get() = hostIp?.let { "http://$it:$port" }
    val tvUrl: String? get() = baseUrl?.let { "$it/tv" }
    val teamUrl: String? get() = baseUrl?.let { "$it/team" }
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
    private val sseClients = CopyOnWriteArrayList<SseClient>()
    private val stateLock = Any()

    fun startServer(preferredPort: Int = 8080): Result<LanHostStatus> {
        if (_status.value.isRunning && serverSocket != null && !serverSocket!!.isClosed) {
            val refreshedIp = detectLocalIpAddress() ?: _status.value.hostIp
            _status.update { it.copy(hostIp = refreshedIp, errorMessage = null) }
            return Result.success(_status.value)
        }

        return runCatching {
            val boundSocket = openSocket(preferredPort)
            val ip = detectLocalIpAddress() ?: "127.0.0.1"
            serverSocket = boundSocket
            executor = Executors.newCachedThreadPool()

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
                method == "POST" && path == "/api/buzz" -> handleBuzz(out, body)
                method == "POST" && path == "/api/answer" -> handleAnswer(out, body)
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

    private fun handleBuzz(out: OutputStream, body: String) {
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj == null) {
            writeJson(out, 400, """{"error":"بيانات غير صالحة"}""")
            return
        }
        val pin = obj.optString("pin", "").trim()
        val teamId = obj.optInt("teamId", -1)
        if (pin != _status.value.pinCode) {
            writeJson(out, 403, """{"error":"رمز الجلسة غير صحيح"}""")
            return
        }

        val now = System.currentTimeMillis()
        val teamName = audienceHolder.snapshot.value.teams.firstOrNull { it.id == teamId }?.name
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
        val teamId = obj.optInt("teamId", -1)
        val answerText = obj.optString("answerText", "").trim()
        val optionIndex = if (obj.isNull("optionIndex")) null else obj.optInt("optionIndex")
        if (pin != _status.value.pinCode) {
            writeJson(out, 403, """{"error":"رمز الجلسة غير صحيح"}""")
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

    private fun registerSseClient(socket: Socket, out: OutputStream) {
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
