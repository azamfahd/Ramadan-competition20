package com.example.data.network

import com.example.domain.model.LocalBroadcastCodeCodec
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.Team
import com.example.domain.model.TeamLeaderAccount
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanSessionAndClientTest {

    private lateinit var audienceHolder: AudienceDisplayStateHolder
    private lateinit var manager: LanSessionManager
    private lateinit var client: LanClientRepository
    private lateinit var baseUrl: String
    private lateinit var pin: String

    @Before
    fun setup() {
        audienceHolder = AudienceDisplayStateHolder()
        audienceHolder.update {
            it.copy(
                dayId = 3,
                sectionNumber = 7,
                sectionName = "السؤال المشترك",
                questionText = "ما هي أول عاصمة في الإسلام؟",
                questionType = "MCQ",
                options = listOf("مكة", "المدينة المنورة", "دمشق"),
                revealedAnswer = "المدينة المنورة",
                showAnswer = false,
                timerSecondsLeft = 20,
                teams = listOf(
                    Team(id = 1, name = "فريق الصقور", color = "#0B6E4F", totalPoints = 12),
                    Team(id = 2, name = "فريق النجوم", color = "#B8860B", totalPoints = 10)
                )
            )
        }
        manager = LanSessionManager(audienceHolder = audienceHolder)
        val salt1 = "salt_team_1"
        val salt2 = "salt_team_2"
        manager.syncTeamLeaders(
            listOf(
                TeamLeaderAccount(
                    slot = 1,
                    teamName = "فريق الصقور",
                    leaderName = "قائد الصقور",
                    normalizedLeaderName = RoomSecurityCrypto.normalizeMemberName("قائد الصقور"),
                    passwordSalt = salt1,
                    passwordHash = RoomSecurityCrypto.hashPin(salt1, "1122"),
                    isActive = true
                ),
                TeamLeaderAccount(
                    slot = 2,
                    teamName = "فريق النجوم",
                    leaderName = "قائد النجوم",
                    normalizedLeaderName = RoomSecurityCrypto.normalizeMemberName("قائد النجوم"),
                    passwordSalt = salt2,
                    passwordHash = RoomSecurityCrypto.hashPin(salt2, "3344"),
                    isActive = true
                )
            )
        )
        val status = manager.startServer(preferredPort = 18910).getOrThrow()
        baseUrl = "http://127.0.0.1:${status.port}"
        pin = status.pinCode
        client = LanClientRepository()
    }

    @After
    fun tearDown() {
        manager.stopServer()
    }

    @Test
    fun webRoutes_servePortalTvAndTeamHtml() {
        listOf("/", "/tv", "/team").forEach { path ->
            val conn = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2000
                readTimeout = 2000
            }
            assertEquals(200, conn.responseCode)
            val html = conn.inputStream.bufferedReader().readText()
            assertTrue(html.contains("<html"))
            conn.disconnect()
        }
    }

    @Test
    fun clientFlow_hidesAnswerUntilRevealed_handlesPinBuzzerAndAnswer() = runTest {
        val hiddenSnap = client.fetchState(baseUrl).getOrThrow()
        assertEquals("ما هي أول عاصمة في الإسلام؟", hiddenSnap.questionText)
        assertNull(hiddenSnap.revealedAnswer)
        assertEquals(3, hiddenSnap.options.size)

        // Wrong password rejected
        val localCode = LocalBroadcastCodeCodec.encode("127.0.0.1", manager.status.value.port) ?: baseUrl
        val badJoin = client.joinAsTeamLeader(
            hostOrCode = localCode,
            leaderName = "قائد الصقور",
            password = "0000",
            deviceName = "Galaxy"
        )
        assertTrue(badJoin.isFailure)

        // Correct Team Leader credentials join via local broadcast code
        val goodJoin = client.joinAsTeamLeader(
            hostOrCode = localCode,
            leaderName = "قائد الصقور",
            password = "1122",
            deviceName = "Galaxy"
        ).getOrThrow()
        assertEquals("فريق الصقور", goodJoin.teamName)
        assertEquals(1, goodJoin.teamId)
        assertEquals(1, manager.status.value.connectedClients.size)

        // First buzzer wins rank 1, second gets rank 2
        val firstBuzz = client.buzz(baseUrl, pin = pin, teamId = 1, leaderAuthProof = goodJoin.authProof).getOrThrow()
        assertTrue(firstBuzz.first)
        assertEquals(1, firstBuzz.second)

        val secondBuzz = client.buzz(baseUrl, pin = pin, teamId = 2).getOrThrow()
        assertFalse(secondBuzz.first)
        assertEquals(2, secondBuzz.second)
        assertEquals(1, manager.status.value.buzzerWinner?.teamId)

        // Submit team answer
        client.submitAnswer(
            baseUrl = baseUrl,
            pin = pin,
            teamId = 1,
            answerText = "المدينة المنورة",
            optionIndex = 1,
            leaderAuthProof = goodJoin.authProof
        ).getOrThrow()
        assertEquals("المدينة المنورة", manager.status.value.teamSubmissions[1]?.answerText)

        // Reveal answer now exposes it in snapshot
        audienceHolder.update { it.copy(showAnswer = true) }
        val revealedSnap = client.fetchState(baseUrl).getOrThrow()
        assertEquals("المدينة المنورة", revealedSnap.revealedAnswer)

        // Reset clears buzzer and answers
        manager.resetQuestionRound()
        assertTrue(manager.status.value.buzzerQueue.isEmpty())
        assertTrue(manager.status.value.teamSubmissions.isEmpty())
    }
}
