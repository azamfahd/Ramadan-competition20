package com.example.data.network

import com.example.domain.model.BroadcastLinkParser
import com.example.domain.model.CommitteeMember
import com.example.domain.model.CommitteePermissions
import com.example.domain.model.LocalBroadcastCodeCodec
import com.example.domain.model.ParsedBroadcastLink
import com.example.domain.model.RoomSecurityCrypto
import com.example.domain.model.Team
import com.example.domain.model.TeamLeaderAccount
import com.example.presentation.screens.display.AudienceDisplayStateHolder
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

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

        // Cross-team impersonation with Team 1's authProof targeting Team 2 must be rejected
        val spoofedBuzz = client.buzz(baseUrl, pin = "", teamId = 2, leaderAuthProof = goodJoin.authProof)
        assertTrue(spoofedBuzz.isFailure)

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

    @Test
    fun securityHardening_blocksPinBruteForceAndAvoidsDomXssSinks() {
        val tvHtml = LanWebTemplates.tvDisplayHtml()
        val teamHtml = LanWebTemplates.teamLeaderHtml()
        assertFalse(tvHtml.contains("escapeHtml("))
        assertFalse(teamHtml.contains("localStorage"))
        assertTrue(teamHtml.contains("sessionStorage"))
        assertFalse(teamHtml.contains("'<div style=\"font-weight:700\">' + t.name"))

        // Generated session PIN must be 6 non-repeating, non-sequential digits and hidden by default
        assertNull(RoomSecurityCrypto.validateStrongSixDigitPin(pin))
        assertFalse(manager.status.value.allowTeamJoin)
        assertFalse(manager.status.value.isPinRevealed)

        // /api/join is rejected with 403 while allowTeamJoin is closed
        val closedConn = (URL("$baseUrl/api/join").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 2000
            readTimeout = 2000
            setRequestProperty("Content-Type", "application/json")
        }
        closedConn.outputStream.use { it.write("""{"pin":"$pin","teamId":1}""".toByteArray()) }
        assertEquals(403, closedConn.responseCode)
        closedConn.disconnect()

        // Open joining, reveal PIN, and verify weak PIN rules + brute-force 429 lockout
        manager.setAllowTeamJoin(true)
        assertTrue(manager.status.value.isPinRevealed)

        assertTrue(RoomSecurityCrypto.validateStrongSixDigitPin("123456") != null)
        assertTrue(RoomSecurityCrypto.validateStrongSixDigitPin("112233") != null)
        assertTrue(RoomSecurityCrypto.validateStrongSixDigitPin("1234") != null)

        var lastCode = 0
        repeat(6) {
            val conn = (URL("$baseUrl/api/join").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 2000
                readTimeout = 2000
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write("""{"pin":"000000","teamId":1}""".toByteArray()) }
            lastCode = conn.responseCode
            conn.disconnect()
        }
        assertEquals(429, lastCode)
    }

    @Test
    fun unifiedFeed_localServerAutoLivesAndCommitteeJoinsWithoutRoomId() = runTest {
        assertTrue(manager.status.value.isBroadcastLive)
        // Turning off external cloud flag keeps local Wi-Fi broadcast live while local server runs
        manager.setBroadcastLive(false)
        assertTrue(manager.status.value.isBroadcastLive)

        val salt = "cm_salt_test"
        val pin6 = RoomSecurityCrypto.generatePin(6)
        manager.syncRoomConfig(
            roomId = "RQ-ABCD-1234",
            broadcastToken = "tok123",
            members = listOf(
                CommitteeMember(
                    memberId = RoomSecurityCrypto.deriveMemberId("RQ-ABCD-1234", "الحكم الأول"),
                    roomId = "RQ-ABCD-1234",
                    managerUid = "uid_1",
                    displayName = "الحكم الأول",
                    normalizedName = RoomSecurityCrypto.normalizeMemberName("الحكم الأول"),
                    pinSalt = salt,
                    pinHash = RoomSecurityCrypto.hashPin(salt, pin6),
                    isActive = true,
                    permissions = CommitteePermissions.defaultJudge()
                )
            )
        )

        val cmClient = LanCommitteeClient()
        val liveState = cmClient.fetchLanLiveState(baseUrl).getOrThrow()
        assertTrue(liveState.isLive)
        assertEquals("ما هي أول عاصمة في الإسلام؟", liveState.questionText)

        // Joining with empty roomId succeeds when using local broadcast URL/code
        val joinRes = cmClient.joinLanCommittee(
            baseUrl = baseUrl,
            roomId = "",
            displayName = "الحكم الأول",
            pin = pin6
        )
        assertTrue(joinRes is com.example.data.repository.CommitteeJoinResult.Success)
    }

    @Test
    fun httpsOptionalMode_servesPinnedTlsAndCertificateDownloadAndRejectsWrongFingerprint() = runTest {
        LocalTlsTrustRegistry.clearAllForTesting()
        val httpsManager = LanSessionManager(audienceHolder = audienceHolder)
        try {
            val status = httpsManager.startServer(preferredPort = 18940, useHttps = true).getOrThrow()
            assertTrue(status.isRunning)
            assertTrue(status.useHttps)
            val fp = status.tlsFingerprint
            assertNotNull(fp)
            val httpsBase = "https://127.0.0.1:${status.port}"

            // Compact LS-... code encodes HTTPS scheme
            val lsCode = LocalBroadcastCodeCodec.encode("127.0.0.1", status.port, useHttps = true)!!
            assertTrue(lsCode.startsWith("LS-"))
            assertEquals(httpsBase, LocalBroadcastCodeCodec.decodeToBaseUrl(lsCode))
            val parsedWithFp = BroadcastLinkParser.parse("$httpsBase/tv?fp=$fp") as ParsedBroadcastLink.LocalLan
            assertEquals(httpsBase, parsedWithFp.baseUrl)
            assertEquals(fp, parsedWithFp.tlsFingerprint)

            // Fetching /cert.crt with pinned fingerprint returns valid PEM cert
            val certUrl = "$httpsBase/cert.crt"
            val certConn = (URL(certUrl).openConnection() as HttpsURLConnection).apply {
                LocalTlsTrustRegistry.configureConnectionIfHttps(this, certUrl, fp)
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3000
            }
            assertEquals(200, certConn.responseCode)
            val pem = certConn.inputStream.bufferedReader().readText()
            assertTrue(pem.contains("BEGIN CERTIFICATE"))
            certConn.disconnect()

            // Fetching live state over HTTPS succeeds when pinned
            val remote = client.fetchState(httpsBase, fp).getOrThrow()
            assertEquals("ما هي أول عاصمة في الإسلام؟", remote.questionText)

            // Sync team leaders & committee on HTTPS host and test full interactive actions over HTTPS
            val salt1 = "https_team_salt"
            httpsManager.syncTeamLeaders(
                listOf(
                    TeamLeaderAccount(
                        slot = 1,
                        teamName = "فريق الصقور",
                        leaderName = "قائد الصقور",
                        normalizedLeaderName = RoomSecurityCrypto.normalizeMemberName("قائد الصقور"),
                        passwordSalt = salt1,
                        passwordHash = RoomSecurityCrypto.hashPin(salt1, "1122"),
                        isActive = true
                    )
                )
            )
            val cmSalt = "https_cm_salt"
            val cmPin = RoomSecurityCrypto.generatePin(6)
            httpsManager.syncRoomConfig(
                roomId = "RQ-HTTPS-1",
                broadcastToken = "tokH",
                members = listOf(
                    CommitteeMember(
                        memberId = RoomSecurityCrypto.deriveMemberId("RQ-HTTPS-1", "حكم HTTPS"),
                        roomId = "RQ-HTTPS-1",
                        managerUid = "uid_h",
                        displayName = "حكم HTTPS",
                        normalizedName = RoomSecurityCrypto.normalizeMemberName("حكم HTTPS"),
                        pinSalt = cmSalt,
                        pinHash = RoomSecurityCrypto.hashPin(cmSalt, cmPin),
                        isActive = true,
                        permissions = CommitteePermissions.defaultJudge()
                    )
                )
            )

            val httpsLeaderJoin = client.joinAsTeamLeader(
                hostOrCode = lsCode,
                leaderName = "قائد الصقور",
                password = "1122",
                deviceName = "Tablet",
                tlsFingerprint = fp
            ).getOrThrow()
            assertEquals("فريق الصقور", httpsLeaderJoin.teamName)

            val httpsBuzz = client.buzz(
                baseUrl = httpsBase,
                pin = status.pinCode,
                teamId = httpsLeaderJoin.teamId,
                leaderAuthProof = httpsLeaderJoin.authProof,
                tlsFingerprint = fp
            ).getOrThrow()
            assertTrue(httpsBuzz.first)

            client.submitAnswer(
                baseUrl = httpsBase,
                pin = status.pinCode,
                teamId = httpsLeaderJoin.teamId,
                answerText = "المدينة المنورة",
                optionIndex = 1,
                leaderAuthProof = httpsLeaderJoin.authProof,
                tlsFingerprint = fp
            ).getOrThrow()
            assertEquals("المدينة المنورة", httpsManager.status.value.teamSubmissions[1]?.answerText)

            val httpsCmClient = LanCommitteeClient()
            val httpsCmJoin = httpsCmClient.joinLanCommittee(
                baseUrl = httpsBase,
                roomId = "",
                displayName = "حكم HTTPS",
                pin = cmPin,
                tlsFingerprint = fp
            )
            assertTrue(httpsCmJoin is com.example.data.repository.CommitteeJoinResult.Success)

            // Mismatched SHA-256 fingerprint MUST fail verification
            val wrongFp = "0".repeat(64)
            val rejected = client.fetchState(httpsBase, wrongFp)
            assertTrue(rejected.isFailure)
        } finally {
            httpsManager.stopServer()
            LocalTlsTrustRegistry.clearAllForTesting()
        }
    }

    @Test
    fun webSocket_connectsOverWsAndWssAndStreamsInitialStateFrame() {
        // 1) WS over plain HTTP
        Socket("127.0.0.1", manager.status.value.port).use { socket ->
            socket.soTimeout = 3000
            val json = performWsHandshakeAndReadTextFrame(socket, "127.0.0.1:${manager.status.value.port}")
            val obj = JSONObject(json)
            assertEquals("ما هي أول عاصمة في الإسلام؟", obj.optString("questionText"))
        }

        // 2) WSS over HTTPS
        LocalTlsTrustRegistry.clearAllForTesting()
        val wssManager = LanSessionManager(audienceHolder = audienceHolder)
        try {
            val st = wssManager.startServer(preferredPort = 18955, useHttps = true).getOrThrow()
            val (sslFactory, _) = LocalTlsTrustRegistry.createScopedLanTlsConfig(
                host = "127.0.0.1",
                port = st.port,
                expectedFingerprint = st.tlsFingerprint
            )
            (sslFactory.createSocket("127.0.0.1", st.port) as SSLSocket).use { sslSocket ->
                sslSocket.soTimeout = 3000
                sslSocket.startHandshake()
                val json = performWsHandshakeAndReadTextFrame(sslSocket, "127.0.0.1:${st.port}")
                val obj = JSONObject(json)
                assertTrue(obj.optBoolean("isLive"))
                assertEquals(3, obj.optInt("dayId"))
            }
        } finally {
            wssManager.stopServer()
            LocalTlsTrustRegistry.clearAllForTesting()
        }
    }

    @Test
    fun nsdDiscoveryParser_mapsTxtAttributesToDiscoveredRoom() {
        val sampleFp = "a1b2c3d4".repeat(8)
        val room = LanNsdDiscoveryManager.parseServiceRecord(
            serviceName = "RamadanComp",
            hostIp = "192.168.1.42",
            fallbackPort = 8080,
            attributes = mapOf(
                "name" to "مسابقة جامع النور".toByteArray(Charsets.UTF_8),
                "proto" to "https".toByteArray(Charsets.UTF_8),
                "port" to "8443".toByteArray(Charsets.UTF_8),
                "fp" to sampleFp.toByteArray(Charsets.UTF_8)
            )
        )
        assertNotNull(room)
        assertEquals("مسابقة جامع النور", room!!.competitionName)
        assertEquals("https://192.168.1.42:8443", room.baseUrl)
        assertTrue(room.useHttps)
        assertEquals(sampleFp, room.tlsFingerprint)
        assertTrue(room.localBroadcastCode!!.startsWith("LS-"))
        assertEquals("https://192.168.1.42:8443?fp=$sampleFp", room.connectTargetUrl)
    }

    private fun performWsHandshakeAndReadTextFrame(socket: Socket, hostHeader: String): String {
        val wsKey = "dGhlIHNhbXBsZSBub25jZQ=="
        val out = socket.getOutputStream()
        val req = "GET /api/ws HTTP/1.1\r\n" +
            "Host: $hostHeader\r\n" +
            "Upgrade: websocket\r\n" +
            "Connection: Upgrade\r\n" +
            "Sec-WebSocket-Key: $wsKey\r\n" +
            "Sec-WebSocket-Version: 13\r\n\r\n"
        out.write(req.toByteArray(Charsets.US_ASCII))
        out.flush()

        val input = socket.getInputStream()
        val headers = readHttpHeaders(input)
        assertTrue("Expected 101 Switching Protocols, got:\n$headers", headers.startsWith("HTTP/1.1 101"))
        val expectedAccept = LocalTlsCertificateManager.encodeBase64Pure(
            MessageDigest.getInstance("SHA-1")
                .digest((wsKey + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII))
        )
        assertTrue(headers.contains(expectedAccept))

        val b0 = input.read()
        val b1 = input.read()
        assertEquals(0x81, b0) // FIN + text frame
        var len = b1 and 0x7F
        if (len == 126) {
            len = (input.read() shl 8) or input.read()
        }
        val payload = ByteArray(len)
        var read = 0
        while (read < len) {
            val r = input.read(payload, read, len - read)
            assertTrue(r > 0)
            read += r
        }
        return String(payload, Charsets.UTF_8)
    }

    private fun readHttpHeaders(input: InputStream): String {
        val sb = StringBuilder()
        var p3 = 0
        var p2 = 0
        var p1 = 0
        while (true) {
            val b = input.read()
            if (b == -1) break
            sb.append(b.toChar())
            if (p3 == '\r'.code && p2 == '\n'.code && p1 == '\r'.code && b == '\n'.code) break
            p3 = p2
            p2 = p1
            p1 = b
        }
        return sb.toString()
    }
}
