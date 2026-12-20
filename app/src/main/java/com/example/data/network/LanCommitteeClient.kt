package com.example.data.network

import com.example.data.remote.ArabicErrorMapper
import com.example.data.repository.CommitteeJoinResult
import com.example.domain.model.CommitteeActionType
import com.example.domain.model.CommitteePermissions
import com.example.domain.model.CommitteeSessionInfo
import com.example.domain.model.LiveBroadcastState
import com.example.domain.model.LiveTeamScore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class LanCommitteeClient {

    suspend fun fetchLanLiveState(
        baseUrl: String,
        tlsFingerprint: String? = null
    ): Result<LiveBroadcastState> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val cleanBase = normalizeHttpBaseUrl(baseUrl)
            val effectiveFp = tlsFingerprint ?: LocalTlsTrustRegistry.extractFpQueryParam(baseUrl)
            val targetUrl = "$cleanBase/api/state"
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                LocalTlsTrustRegistry.configureConnectionIfHttps(this, targetUrl, effectiveFp)
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                useCaches = false
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("تعذر الاتصال بالبث المحلي (رمز $code)")
            }

            val obj = JSONObject(body)
            val teamsArr = obj.optJSONArray("teams")
            val teams = buildList {
                if (teamsArr != null) {
                    for (i in 0 until teamsArr.length()) {
                        val t = teamsArr.optJSONObject(i) ?: continue
                        add(
                            LiveTeamScore(
                                id = t.optInt("id", i),
                                name = t.optString("name"),
                                color = t.optString("color", "#0B5D41"),
                                totalPoints = t.optInt("totalPoints", 0)
                            )
                        )
                    }
                }
            }
            val optsArr = obj.optJSONArray("options")
            val options = buildList {
                if (optsArr != null) {
                    for (i in 0 until optsArr.length()) {
                        add(optsArr.optString(i))
                    }
                }
            }
            val winnerObj = obj.optJSONObject("buzzerWinner")
            Result.success(
                LiveBroadcastState(
                    roomId = obj.optString("roomId"),
                    competitionName = obj.optString("competitionName", "المسابقة الرمضانية"),
                    organizerName = obj.optString("organizerName"),
                    isLive = obj.optBoolean("isLive", false),
                    dayId = obj.optInt("dayId", 1),
                    sectionNumber = obj.optInt("sectionNumber", 1),
                    sectionName = obj.optString("sectionName"),
                    questionText = if (obj.isNull("questionText")) "" else obj.optString("questionText"),
                    questionType = obj.optString("questionType", "DIRECT"),
                    options = options,
                    requiredLetter = if (obj.isNull("requiredLetter")) "" else obj.optString("requiredLetter"),
                    surahHint = if (obj.isNull("surahHint")) "" else obj.optString("surahHint"),
                    showAnswer = obj.optBoolean("showAnswer", false),
                    revealedAnswer = if (obj.isNull("revealedAnswer")) "" else obj.optString("revealedAnswer"),
                    timerSecondsLeft = obj.optInt("timerSecondsLeft", 0),
                    timerRunning = obj.optBoolean("timerRunning", false),
                    activeTeamName = if (obj.isNull("activeTeamName")) "" else obj.optString("activeTeamName"),
                    buzzerWinnerName = winnerObj?.optString("teamName").orEmpty(),
                    teams = teams,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(ArabicErrorMapper.describeLanError(e), e))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun joinLanCommittee(
        baseUrl: String,
        roomId: String,
        displayName: String,
        pin: String,
        tlsFingerprint: String? = null
    ): CommitteeJoinResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val cleanBase = normalizeHttpBaseUrl(baseUrl)
            val effectiveFp = tlsFingerprint ?: LocalTlsTrustRegistry.extractFpQueryParam(baseUrl)
            if (!effectiveFp.isNullOrBlank()) {
                LocalTlsTrustRegistry.rememberFromRawLink(cleanBase, effectiveFp)
            }
            val reqBody = JSONObject()
                .put("roomId", roomId.trim().uppercase())
                .put("displayName", displayName.trim())
                .put("pin", pin.trim())
                .toString()

            val targetUrl = "$cleanBase/api/committee/join"
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                LocalTlsTrustRegistry.configureConnectionIfHttps(this, targetUrl, effectiveFp)
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            val obj = runCatching { JSONObject(text) }.getOrNull()
            if (code !in 200..299 || obj?.optBoolean("ok", false) != true) {
                val err = obj?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: "تعذر التحقق من بيانات العضو عبر الشبكة المحلية"
                return@withContext CommitteeJoinResult.Error(err)
            }
            val pObj = obj.optJSONObject("permissions")
            val perms = CommitteePermissions(
                canManageSession = pObj?.optBoolean("canManageSession") ?: false,
                canSwitchQuestions = pObj?.optBoolean("canSwitchQuestions") ?: false,
                canControlTimer = pObj?.optBoolean("canControlTimer") ?: false,
                canRecordScores = pObj?.optBoolean("canRecordScores") ?: false,
                canRevealAnswer = pObj?.optBoolean("canRevealAnswer") ?: false
            )
            CommitteeJoinResult.Success(
                CommitteeSessionInfo(
                    roomId = obj.optString("roomId", roomId.trim().uppercase()),
                    broadcastUrl = cleanBase,
                    memberId = obj.optString("memberId"),
                    displayName = obj.optString("displayName", displayName.trim()),
                    pinProof = obj.optString("pinProof"),
                    isLanMode = true,
                    lanBaseUrl = cleanBase,
                    competitionName = obj.optString("competitionName"),
                    permissions = perms,
                    tlsFingerprint = effectiveFp
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CommitteeJoinResult.Error(ArabicErrorMapper.describeLanError(e))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun sendLanCommitteeAction(
        session: CommitteeSessionInfo,
        type: CommitteeActionType,
        targetTeamName: String = "",
        pointsDelta: Int = 0,
        note: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val cleanBase = normalizeHttpBaseUrl(session.lanBaseUrl)
            val reqBody = JSONObject()
                .put("memberId", session.memberId)
                .put("pinProof", session.pinProof)
                .put("type", type.name)
                .put("targetTeamName", targetTeamName)
                .put("pointsDelta", pointsDelta)
                .put("note", note)
                .toString()

            val targetUrl = "$cleanBase/api/committee/action"
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                LocalTlsTrustRegistry.configureConnectionIfHttps(this, targetUrl, session.tlsFingerprint)
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "فشل إرسال الأمر"
                throw IllegalStateException(msg)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(ArabicErrorMapper.describeLanError(e), e))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun normalizeHttpBaseUrl(raw: String): String {
        val cleanRaw = raw.trim().substringBefore('?').substringBefore('#').trimEnd('/')
        require(cleanRaw.isNotBlank()) { "رابط الشبكة المحلية فارغ." }
        val withScheme = if (cleanRaw.startsWith("http://", true) || cleanRaw.startsWith("https://", true)) {
            cleanRaw
        } else {
            "http://$cleanRaw"
        }
        val parsed = URL(withScheme)
        val protocol = parsed.protocol.lowercase()
        require(protocol == "http" || protocol == "https") { "صيغة رابط الشبكة المحلية غير مدعومة." }
        return withScheme
    }
}
