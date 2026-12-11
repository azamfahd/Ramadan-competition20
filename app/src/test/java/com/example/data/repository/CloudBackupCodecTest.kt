package com.example.data.repository

import com.example.data.local.dao.LocalDatabaseSnapshot
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.AxisEntity
import com.example.data.local.entity.ContestantEntity
import com.example.data.local.entity.DayEntity
import com.example.data.local.entity.OrderSubmissionEntity
import com.example.data.local.entity.QuestionAssignmentEntity
import com.example.data.local.entity.QuestionEntity
import com.example.data.local.entity.ScoreTransactionEntity
import com.example.data.local.entity.SectionEntity
import com.example.data.local.entity.SessionAnswerEntity
import com.example.data.local.entity.TeamEntity
import com.example.data.local.entity.TransferEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudBackupCodecTest {

    @Test
    fun `encodeSnapshotToSlices and decodeSnapshotFromSlices preserve all 12 tables and chunk cleanly`() {
        val teams = listOf(
            TeamEntity(id = 1, name = "فريق النور", color = "#1565C0", totalPoints = 45),
            TeamEntity(id = 2, name = "فريق الهدى", color = "#2E7D32", totalPoints = 38)
        )
        val contestants = listOf(
            ContestantEntity(id = 10, name = "أحمد", teamId = 1, displayNumber = 1, isLeader = true, totalPoints = 12, isActive = true),
            ContestantEntity(id = 11, name = "خالد", teamId = 2, displayNumber = 2, isLeader = false, totalPoints = 9, isActive = true)
        )
        val sections = listOf(
            SectionEntity(
                id = 1,
                name = "قرآن",
                description = "فقرة القرآن الكريم",
                type = "QURAN",
                sortOrder = 1,
                isEnabled = true,
                participationMode = "COLLECTIVE",
                correctPoints = 3,
                wrongPenalty = -1,
                guideText = "إرشاد",
                requirementsText = "شروط"
            )
        )
        val axes = listOf(AxisEntity(id = 100, name = "جزء عم", sectionId = 1))
        val days = listOf(
            DayEntity(
                id = 1,
                title = "اليوم الأول",
                status = "completed",
                currentSection = 1,
                sessionAxisId = 100,
                startedAt = 1000L,
                finishedAt = 2000L
            )
        )
        // 105 questions -> verifies chunking into 2 slices (> 100 items)
        val questions = (1..105).map { idx ->
            QuestionEntity(
                id = idx,
                sectionId = 1,
                axisId = 100,
                text = "سؤال رقم $idx",
                answer = "جواب $idx",
                options = listOf("أ", "ب", "ج"),
                difficulty = 2,
                points = 3,
                isUsed = idx <= 5,
                questionType = "MCQ",
                category = "قرآن كريم",
                correctOptionIndex = 0,
                requiredLetter = null,
                surahName = "الفاتحة",
                ayahNumber = "1",
                explanation = "شرح",
                sourceReference = "تفسير",
                isArchived = false
            )
        }
        val answers = listOf(
            SessionAnswerEntity(
                id = 500L,
                dayId = 1,
                sectionId = 1,
                questionId = 1,
                teamId = 1,
                contestantId = 10,
                isCorrect = true,
                pointsAwarded = 3,
                createdAt = 1500L
            )
        )
        val transactions = listOf(
            ScoreTransactionEntity(
                id = 600L,
                dayId = 1,
                sectionId = 1,
                teamId = 1,
                contestantId = 10,
                delta = 3,
                reason = "إجابة صحيحة",
                relatedAnswerId = 500L,
                isReversed = false,
                createdAt = 1501L
            )
        )
        val transfers = listOf(
            TransferEntity(
                id = 700L,
                dayId = 1,
                sectionId = 1,
                fromTeamId = 2,
                toTeamId = 1,
                points = 2,
                reason = "تحويل",
                relatedAnswerId = null,
                createdAt = 1600L
            )
        )
        val submissions = listOf(
            OrderSubmissionEntity(
                id = 800L,
                dayId = 1,
                sectionId = 1,
                teamId = 1,
                submittedOrder = listOf("أ", "ب", "ج"),
                isCorrect = true,
                rank = 1,
                pointsAwarded = 5,
                createdAt = 1700L
            )
        )
        val assignments = listOf(
            QuestionAssignmentEntity(
                id = 900L,
                dayId = 1,
                sectionId = 1,
                questionId = 1,
                sequenceOrder = 1,
                isReserve = false
            )
        )
        val auditLogs = listOf(
            AuditLogEntity(
                id = 1000L,
                operation = "IMPORT",
                entityType = "QUESTION",
                entityId = "1",
                details = "استيراد تجريبي",
                createdAt = 1800L
            )
        )

        val snapshot = LocalDatabaseSnapshot(
            teams = teams,
            contestants = contestants,
            sections = sections,
            axes = axes,
            days = days,
            questions = questions,
            sessionAnswers = answers,
            scoreTransactions = transactions,
            transfers = transfers,
            orderSubmissions = submissions,
            questionAssignments = assignments,
            auditLogs = auditLogs
        )

        val slices = CloudBackupCodec.encodeSnapshotToSlices(snapshot)
        val questionSlices = slices.filter { it.tableName == CloudBackupCodec.TABLE_QUESTIONS }
        assertEquals(2, questionSlices.size)
        assertEquals(100, questionSlices[0].items.size)
        assertEquals(5, questionSlices[1].items.size)

        // Simulate Firestore returning integers as Long
        val rawDocs = slices.reversed().map { s ->
            mapOf<String, Any?>(
                "userId" to "uid_test",
                "tableName" to s.tableName,
                "sliceIndex" to s.sliceIndex.toLong(),
                "items" to s.items
            )
        }

        val decoded = CloudBackupCodec.decodeSnapshotFromSlices(rawDocs)
        assertEquals(snapshot, decoded)
    }

    @Test
    fun `encodeSettings and decodeSettings clamp values within security rules bounds`() {
        val rawSettings = AppSettings(
            themeMode = ThemeMode.DARK,
            isDarkTheme = true,
            contestantCount = 99,
            soundEnabled = false,
            defaultTimerSeconds = 2,
            competitionName = "مسابقة رمضان المبارك",
            organizerName = "أبو خالد",
            hijriYear = "1448هـ"
        )
        val encoded = CloudBackupCodec.encodeSettings(rawSettings)
        assertTrue((encoded["contestantCount"] as Int) in 2..30)
        assertTrue((encoded["defaultTimerSeconds"] as Int) in 5..600)

        val decoded = CloudBackupCodec.decodeSettings(encoded)
        assertEquals(ThemeMode.DARK, decoded.themeMode)
        assertEquals(true, decoded.isDarkTheme)
        assertEquals(30, decoded.contestantCount)
        assertEquals(false, decoded.soundEnabled)
        assertEquals(5, decoded.defaultTimerSeconds)
        assertEquals("مسابقة رمضان المبارك", decoded.competitionName)
        assertEquals("أبو خالد", decoded.organizerName)
        assertEquals("1448هـ", decoded.hijriYear)
    }
}
