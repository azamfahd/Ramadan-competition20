package com.example.data.network

import com.example.data.remote.ArabicErrorMapper
import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.LocalBroadcastCodeCodec
import com.example.domain.model.ParsedBroadcastLink
import com.example.domain.model.Team
import com.example.domain.model.TeamLeaderSessionInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class LanRemoteSnapshot(
    val competitionName: String = "المسابقة الرمضانية",
    val dayId: Int = 1,
    val sectionNumber: Int = 1,
    val sectionName: String = "",
    val questionText: String? = null,
    val questionType: String = "DIRECT",
    val options: List<String> = emptyList(),
    val requiredLetter: String? = null,
    val surahHint: String? = null,
    val showAnswer: Boolean = false,
    val revealedAnswer: String? = null,
    val timerSecondsLeft: Int = 0,
    val teams: List<Team> = emptyList(),
    val buzzerLocked: Boolean = false,
    val buzzerWinnerTeamId: Int? = null,
    val buzzerWinnerName: String? = null,
    val pressedTeamIds: Set<Int> = emptySet(),
    val isLive: Boolean = true
)

class LanClientRepository {

    fun normalizeBaseUrl(rawInput: String): String {
        val parsed = BroadcastLinkParser.parse(rawInput)
        if (parsed is ParsedBroadcastLink.LocalLan) {
            if (!parsed.tlsFingerprint.isNullOrBlank()) {
                LocalTlsTrustRegistry.rememberFromRawLink(parsed.baseUrl, parsed.tlsFingerprint)
            }
            val base = parsed.baseUrl.removeSuffix("/")
            return if (base.substringAfter("://").contains(":")) base else "$base:8080"
        }
        val trimmed = rawInput.trim().removeSuffix("/")
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.substringAfter("://").contains(":")) {
            withScheme
        } else {
            "$withScheme:8080"
        }
    }

    suspend fun fetchState(
        baseUrl: String,
        tlsFingerprint: String? = null
    ): Result<LanRemoteSnapshot> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val cleanBase = normalizeBaseUrl(baseUrl)
            val fullUrl = "$cleanBase/api/state"
            conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
                LocalTlsTrustRegistry.configureConnectionIfHttps(this, fullUrl, tlsFingerprint)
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
            Result.success(parseSnapshot(JSONObject(body)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(ArabicErrorMapper.describeLanError(e), e))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun joinAsTeamLeader(
        hostOrCode: String,
        leaderName: String,
        password: String,
        deviceName: String,
        tlsFingerprint: String? = null
    ): Result<TeamLeaderSessionInfo> {
        val cleanInput = hostOrCode.trim()
        val parsed = BroadcastLinkParser.parse(cleanInput)
        if (parsed !is ParsedBroadcastLink.LocalLan) {
            return Result.failure(
                IllegalArgumentException(
                    if (LocalBroadcastCodeCodec.looksLikeLocalCode(cleanInput)) {
                        "رمز البث المحلي غير صحيح. تأكد من جميع الحروف والأرقام."
                    } else {
                        "أدخل رمز البث المحلي (LB-... / LS-...) أو رابط الشبكة المحلية."
                    }
                )
            )
        }
        val cleanBase = parsed.baseUrl
        val resolvedFp = tlsFingerprint ?: parsed.tlsFingerprint
        if (!resolvedFp.isNullOrBlank()) {
            LocalTlsTrustRegistry.rememberFromRawLink(cleanBase, resolvedFp)
        }
        val localCode = cleanInput.takeIf { LocalBroadcastCodeCodec.decodeToBaseUrl(it) != null }
            ?.uppercase()
            .orEmpty()
        return postJson(
            url = "$cleanBase/api/team-leader/join",
            payload = JSONObject()
                .put("leaderName", leaderName.trim())
                .put("password", password.trim())
                .put("deviceName", deviceName.trim()),
            tlsFingerprint = resolvedFp
        ).map { obj ->
            TeamLeaderSessionInfo(
                baseUrl = cleanBase,
                localCode = localCode,
                teamId = obj.optInt("teamId", 1),
                teamName = obj.optString("teamName", "الفريق"),
                leaderName = obj.optString("leaderName", leaderName.trim()),
                authProof = obj.optString("authProof"),
                hostPin = obj.optString("sessionPin"),
                competitionName = obj.optString("competitionName", "المسابقة الرمضانية"),
                tlsFingerprint = resolvedFp
            )
        }
    }

    suspend fun buzz(
        baseUrl: String,
        pin: String,
        teamId: Int,
        leaderAuthProof: String? = null,
        tlsFingerprint: String? = null
    ): Result<Pair<Boolean, Int>> = postJson(
        url = "${normalizeBaseUrl(baseUrl)}/api/buzz",
        payload = JSONObject().apply {
            put("pin", pin)
            put("teamId", teamId)
            if (!leaderAuthProof.isNullOrBlank()) put("leaderAuthProof", leaderAuthProof)
        },
        tlsFingerprint = tlsFingerprint
    ).map { obj -> obj.optBoolean("isFirst", false) to obj.optInt("rank", 1) }

    suspend fun submitAnswer(
        baseUrl: String,
        pin: String,
        teamId: Int,
        answerText: String,
        optionIndex: Int? = null,
        leaderAuthProof: String? = null,
        tlsFingerprint: String? = null
    ): Result<Unit> = postJson(
        url = "${normalizeBaseUrl(baseUrl)}/api/answer",
        payload = JSONObject().apply {
            put("pin", pin)
            put("teamId", teamId)
            put("answerText", answerText)
            if (optionIndex != null) put("optionIndex", optionIndex)
            if (!leaderAuthProof.isNullOrBlank()) put("leaderAuthProof", leaderAuthProof)
        },
        tlsFingerprint = tlsFingerprint
    ).map { }

    private suspend fun postJson(
        url: String,
        payload: JSONObject,
        tlsFingerprint: String? = null
    ): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    LocalTlsTrustRegistry.configureConnectionIfHttps(this, url, tlsFingerprint)
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 4000
                    readTimeout = 4000
                    useCaches = false
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
                if (code !in 200..299) {
                    throw IllegalStateException(json.optString("error", "تعذر تنفيذ الطلب ($code)"))
                }
                Result.success(json)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(ArabicErrorMapper.describeLanError(e), e))
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

    private fun parseSnapshot(obj: JSONObject): LanRemoteSnapshot {
        val teamsArr = obj.optJSONArray("teams") ?: org.json.JSONArray()
        val teams = (0 until teamsArr.length()).map { idx ->
            val t = teamsArr.getJSONObject(idx)
            Team(
                id = t.optInt("id"),
                name = t.optString("name"),
                color = t.optString("color", "#0B6E4F"),
                totalPoints = t.optInt("totalPoints", 0)
            )
        }
        val optsArr = obj.optJSONArray("options") ?: org.json.JSONArray()
        val options = (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }

        val qArr = obj.optJSONArray("buzzerQueue") ?: org.json.JSONArray()
        val pressedIds = (0 until qArr.length()).map { qArr.getJSONObject(it).optInt("teamId") }.toSet()

        val winnerObj = obj.optJSONObject("buzzerWinner")
        return LanRemoteSnapshot(
            competitionName = obj.optString("competitionName", "المسابقة الرمضانية"),
            dayId = obj.optInt("dayId", 1),
            sectionNumber = obj.optInt("sectionNumber", 1),
            sectionName = obj.optString("sectionName", ""),
            questionText = if (obj.isNull("questionText")) null else obj.optString("questionText"),
            questionType = obj.optString("questionType", "DIRECT"),
            options = options,
            requiredLetter = if (obj.isNull("requiredLetter")) null else obj.optString("requiredLetter"),
            surahHint = if (obj.isNull("surahHint")) null else obj.optString("surahHint"),
            showAnswer = obj.optBoolean("showAnswer", false),
            revealedAnswer = if (obj.isNull("revealedAnswer")) null else obj.optString("revealedAnswer"),
            timerSecondsLeft = obj.optInt("timerSecondsLeft", 0),
            teams = teams,
            buzzerLocked = obj.optBoolean("buzzerLocked", false),
            buzzerWinnerTeamId = winnerObj?.optInt("teamId"),
            buzzerWinnerName = winnerObj?.optString("teamName"),
            pressedTeamIds = pressedIds,
            isLive = obj.optBoolean("isLive", true)
        )
    }
}
