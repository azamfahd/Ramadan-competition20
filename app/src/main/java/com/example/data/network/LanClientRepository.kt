package com.example.data.network

import com.example.domain.model.Team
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
    val pressedTeamIds: Set<Int> = emptySet()
)

class LanClientRepository {

    fun normalizeBaseUrl(rawInput: String): String {
        val trimmed = rawInput.trim().removeSuffix("/")
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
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

    suspend fun fetchState(baseUrl: String): Result<LanRemoteSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("${normalizeBaseUrl(baseUrl)}/api/state").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3000
            }
            try {
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.readText().orEmpty()
                if (code !in 200..299) error("خطأ في الاتصال ($code)")
                parseSnapshot(JSONObject(body))
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun join(
        baseUrl: String,
        pin: String,
        teamId: Int,
        deviceName: String
    ): Result<String> = postJson(
        url = "${normalizeBaseUrl(baseUrl)}/api/join",
        payload = JSONObject().put("pin", pin).put("teamId", teamId).put("deviceName", deviceName)
    ).map { obj -> obj.optString("teamName", "الفريق") }

    suspend fun buzz(
        baseUrl: String,
        pin: String,
        teamId: Int
    ): Result<Pair<Boolean, Int>> = postJson(
        url = "${normalizeBaseUrl(baseUrl)}/api/buzz",
        payload = JSONObject().put("pin", pin).put("teamId", teamId)
    ).map { obj -> obj.optBoolean("isFirst", false) to obj.optInt("rank", 1) }

    suspend fun submitAnswer(
        baseUrl: String,
        pin: String,
        teamId: Int,
        answerText: String,
        optionIndex: Int? = null
    ): Result<Unit> = postJson(
        url = "${normalizeBaseUrl(baseUrl)}/api/answer",
        payload = JSONObject().apply {
            put("pin", pin)
            put("teamId", teamId)
            put("answerText", answerText)
            if (optionIndex != null) put("optionIndex", optionIndex)
        }
    ).map { }

    private suspend fun postJson(url: String, payload: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 3000
                    readTimeout = 3000
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                try {
                    conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.readText().orEmpty()
                    val json = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
                    if (code !in 200..299) {
                        error(json.optString("error", "تعذر تنفيذ الطلب ($code)"))
                    }
                    json
                } finally {
                    conn.disconnect()
                }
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
            pressedTeamIds = pressedIds
        )
    }
}
