package com.example.data.io

import android.content.Context
import com.example.domain.model.DuplicateMatchInfo
import com.example.domain.model.FailedImportUnit
import com.example.domain.model.ImportDraftSession
import com.example.domain.model.ImportIssueType
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.QuestionSuggestedPatch
import com.example.domain.model.QuestionType
import com.example.domain.model.ReviewItemStatus
import com.example.domain.model.ReviewOriginEngine
import com.example.domain.model.SavedDraftSummary
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic local JSON persistence for large import draft sessions so managers never lose progress
 * when pausing, switching apps, or handling thousands of questions.
 */
class ImportDraftStorage(private val context: Context) {

    private val draftFile: File
        get() = File(File(context.filesDir, "import_drafts").apply { mkdirs() }, "active_draft.json")

    fun saveDraft(session: ImportDraftSession) {
        val root = JSONObject().apply {
            put("draftId", session.draftId)
            put("sourceName", session.sourceName)
            put("savedAtMillis", session.savedAtMillis)
            put("items", JSONArray().apply { session.items.forEach { put(itemToJson(it)) } })
            put("failedUnits", JSONArray().apply { session.failedUnits.forEach { put(failedToJson(it)) } })
        }
        val target = draftFile
        val tmp = File(target.parentFile, "active_draft.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun loadSummary(): SavedDraftSummary? {
        val session = loadDraft() ?: return null
        if (session.items.isEmpty() && session.failedUnits.isEmpty()) return null
        return SavedDraftSummary(
            sourceName = session.sourceName,
            savedAtMillis = session.savedAtMillis,
            totalCount = session.items.size,
            readyCount = session.items.count { it.status == ReviewItemStatus.READY },
            needsReviewCount = session.items.count { it.status == ReviewItemStatus.NEEDS_REVIEW }
        )
    }

    fun loadDraft(): ImportDraftSession? {
        val file = draftFile
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val itemsArr = root.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).mapNotNull { i ->
                runCatching { jsonToItem(itemsArr.getJSONObject(i)) }.getOrNull()
            }
            val failedArr = root.optJSONArray("failedUnits") ?: JSONArray()
            val failed = (0 until failedArr.length()).mapNotNull { i ->
                runCatching { jsonToFailed(failedArr.getJSONObject(i)) }.getOrNull()
            }
            ImportDraftSession(
                draftId = root.optString("draftId", "draft"),
                sourceName = root.optString("sourceName", "مسودة استيراد"),
                savedAtMillis = root.optLong("savedAtMillis", System.currentTimeMillis()),
                items = items,
                failedUnits = failed
            )
        }.getOrNull()
    }

    fun clearDraft() {
        runCatching { draftFile.delete() }
    }

    private fun itemToJson(item: QuestionReviewItem): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("sourceLabel", item.sourceLabel)
        put("originEngine", item.originEngine.name)
        put("confidence", item.confidence)
        put("status", item.status.name)
        put("isManuallyKeptDuplicate", item.isManuallyKeptDuplicate)
        put("isUserSkipped", item.isUserSkipped)
        put("lowOcrFlag", item.lowOcrFlag)
        put("sectionUncertainFlag", item.sectionUncertainFlag)
        put("issues", JSONArray(item.issues.map { it.name }))
        put("data", JSONObject().apply {
            val d = item.data
            put("sectionId", d.sectionId)
            putOpt("axisName", d.axisName)
            put("text", d.text)
            put("correctAnswer", d.correctAnswer)
            put("difficulty", d.difficulty)
            put("points", d.points)
            put("questionType", d.questionType.name)
            put("category", d.category)
            put("options", JSONArray(d.options))
            if (d.correctOptionIndex != null) put("correctOptionIndex", d.correctOptionIndex)
            putOpt("requiredLetter", d.requiredLetter)
            putOpt("surahName", d.surahName)
            putOpt("ayahNumber", d.ayahNumber)
            putOpt("explanation", d.explanation)
            putOpt("sourceReference", d.sourceReference)
            if (d.targetDayId != null) put("targetDayId", d.targetDayId)
        })
        item.duplicateMatch?.let { m ->
            put("duplicateMatch", JSONObject().apply {
                put("matchedQuestionText", m.matchedQuestionText)
                put("similarityPercent", m.similarityPercent)
                put("fromCurrentBatch", m.fromCurrentBatch)
            })
        }
        item.suggestedPatch?.let { p ->
            put("suggestedPatch", JSONObject().apply {
                putOpt("text", p.text)
                putOpt("correctAnswer", p.correctAnswer)
                p.options?.let { put("options", JSONArray(it)) }
                if (p.correctOptionIndex != null) put("correctOptionIndex", p.correctOptionIndex)
                p.questionType?.let { put("questionType", it.name) }
                if (p.sectionId != null) put("sectionId", p.sectionId)
                putOpt("category", p.category)
                putOpt("surahName", p.surahName)
                putOpt("ayahNumber", p.ayahNumber)
                putOpt("requiredLetter", p.requiredLetter)
                put("confidence", p.confidence)
                put("reasonAr", p.reasonAr)
                p.splitCandidates?.let { list ->
                    put("splitCandidates", JSONArray().apply {
                        list.forEach { (q, a) ->
                            put(JSONObject().put("q", q).put("a", a))
                        }
                    })
                }
            })
        }
    }

    private fun jsonToItem(obj: JSONObject): QuestionReviewItem {
        val d = obj.getJSONObject("data")
        val optsArr = d.optJSONArray("options") ?: JSONArray()
        val opts = (0 until optsArr.length()).map { optsArr.optString(it) }
        val data = QuestionImport(
            sectionId = d.optInt("sectionId", 1).coerceIn(1, 9),
            axisName = d.optStringOrNull("axisName"),
            text = d.optString("text", ""),
            correctAnswer = d.optString("correctAnswer", ""),
            difficulty = d.optInt("difficulty", 1).coerceIn(1, 3),
            points = d.optInt("points", 1).coerceAtLeast(1),
            questionType = QuestionType.fromDb(d.optString("questionType", "DIRECT")),
            category = d.optString("category", "منوعات"),
            options = opts,
            correctOptionIndex = if (d.has("correctOptionIndex")) d.optInt("correctOptionIndex") else null,
            requiredLetter = d.optStringOrNull("requiredLetter"),
            surahName = d.optStringOrNull("surahName"),
            ayahNumber = d.optStringOrNull("ayahNumber"),
            explanation = d.optStringOrNull("explanation"),
            sourceReference = d.optStringOrNull("sourceReference"),
            targetDayId = if (d.has("targetDayId")) d.optInt("targetDayId") else null
        )
        val issuesArr = obj.optJSONArray("issues") ?: JSONArray()
        val issues = (0 until issuesArr.length()).mapNotNull { i ->
            runCatching { ImportIssueType.valueOf(issuesArr.getString(i)) }.getOrNull()
        }
        val dupObj = obj.optJSONObject("duplicateMatch")
        val dup = dupObj?.let {
            DuplicateMatchInfo(
                matchedQuestionText = it.optString("matchedQuestionText", ""),
                similarityPercent = it.optInt("similarityPercent", 100),
                fromCurrentBatch = it.optBoolean("fromCurrentBatch", false)
            )
        }
        val patchObj = obj.optJSONObject("suggestedPatch")
        val patch = patchObj?.let { p ->
            val pOptsArr = p.optJSONArray("options")
            val splitArr = p.optJSONArray("splitCandidates")
            QuestionSuggestedPatch(
                text = p.optStringOrNull("text"),
                correctAnswer = p.optStringOrNull("correctAnswer"),
                options = pOptsArr?.let { a -> (0 until a.length()).map { a.optString(it) } },
                correctOptionIndex = if (p.has("correctOptionIndex")) p.optInt("correctOptionIndex") else null,
                questionType = p.optStringOrNull("questionType")?.let { QuestionType.fromDb(it) },
                sectionId = if (p.has("sectionId")) p.optInt("sectionId") else null,
                category = p.optStringOrNull("category"),
                surahName = p.optStringOrNull("surahName"),
                ayahNumber = p.optStringOrNull("ayahNumber"),
                requiredLetter = p.optStringOrNull("requiredLetter"),
                splitCandidates = splitArr?.let { a ->
                    (0 until a.length()).map { i ->
                        val pair = a.getJSONObject(i)
                        pair.optString("q", "") to pair.optString("a", "")
                    }
                },
                confidence = p.optInt("confidence", 75),
                reasonAr = p.optString("reasonAr", "")
            )
        }
        return QuestionReviewItem(
            id = obj.optString("id"),
            data = data,
            sourceLabel = obj.optString("sourceLabel", ""),
            originEngine = runCatching { ReviewOriginEngine.valueOf(obj.optString("originEngine")) }
                .getOrDefault(ReviewOriginEngine.LOCAL),
            confidence = obj.optInt("confidence", 85),
            status = runCatching { ReviewItemStatus.valueOf(obj.optString("status")) }
                .getOrDefault(ReviewItemStatus.READY),
            issues = issues,
            duplicateMatch = dup,
            suggestedPatch = patch,
            isManuallyKeptDuplicate = obj.optBoolean("isManuallyKeptDuplicate", false),
            isUserSkipped = obj.optBoolean("isUserSkipped", false),
            lowOcrFlag = obj.optBoolean("lowOcrFlag", false),
            sectionUncertainFlag = obj.optBoolean("sectionUncertainFlag", false)
        )
    }

    private fun failedToJson(f: FailedImportUnit): JSONObject = JSONObject().apply {
        put("label", f.label)
        put("reason", f.reason)
        put("kind", f.kind)
        if (f.pageNumber != null) put("pageNumber", f.pageNumber)
        putOpt("uriString", f.uriString)
        putOpt("rawTextChunk", f.rawTextChunk)
    }

    private fun jsonToFailed(obj: JSONObject): FailedImportUnit = FailedImportUnit(
        label = obj.optString("label", ""),
        reason = obj.optString("reason", ""),
        kind = obj.optString("kind", "PAGE"),
        pageNumber = if (obj.has("pageNumber")) obj.optInt("pageNumber") else null,
        uriString = obj.optStringOrNull("uriString"),
        rawTextChunk = obj.optStringOrNull("rawTextChunk")
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}
