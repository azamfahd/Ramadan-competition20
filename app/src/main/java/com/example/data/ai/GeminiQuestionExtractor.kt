package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.io.QuestionQualityAndDedupEngine
import com.example.data.io.SmartQuestionClassifier
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.QuestionSuggestedPatch
import com.example.domain.model.QuestionType
import com.example.domain.model.ReviewOriginEngine
import com.example.domain.model.SectionOptionInfo
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiQuestionExtractor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Optional cloud AI extractor backed by Firebase AI Logic (no API key required; App Check protected).
 * Uses gemini-4-hydrogen (LOW) with split-timeout automatic failover to gemini-3.5-flash-lite (MINIMAL)
 * strictly for transient availability failures.
 */
class GeminiQuestionExtractor {

    private val extractedQuestionsSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Arabic question text cleaned without numbering prefix"),
                        "answer" to Schema.string(description = "Correct answer text, or empty string if missing/unclear"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "MCQ options without أ/ب/ج/د labels (0 to 4 items)"
                        ),
                        "correctOptionIndex" to Schema.integer(
                            description = "0-based index of the correct option, or -1 if unknown",
                            nullable = true
                        ),
                        "questionType" to Schema.enumeration(
                            values = QuestionType.entries.map { it.name },
                            description = "Best matching question type"
                        ),
                        "sectionId" to Schema.integer(description = "Best matching section number from 1 to 9"),
                        "category" to Schema.string(description = "Short Arabic topic category"),
                        "surahName" to Schema.string(description = "Quran surah name if applicable", nullable = true),
                        "ayahNumber" to Schema.string(description = "Quran ayah number if applicable", nullable = true),
                        "requiredLetter" to Schema.string(description = "Single Arabic required letter if applicable", nullable = true),
                        "confidence" to Schema.integer(description = "Confidence score 0..100 for accuracy and legibility"),
                        "lowOcr" to Schema.boolean(description = "True if handwriting or image text is blurry/uncertain"),
                        "sectionUncertain" to Schema.boolean(description = "True if section classification is uncertain"),
                        "noteAr" to Schema.string(description = "Brief Arabic note if something is missing or unclear", nullable = true)
                    ),
                    optionalProperties = listOf("correctOptionIndex", "surahName", "ayahNumber", "requiredLetter", "noteAr")
                )
            )
        )
    )

    private val repairSuggestionsSchema = Schema.obj(
        properties = mapOf(
            "repairs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Exact item id from input"),
                        "text" to Schema.string(description = "Cleaned question text", nullable = true),
                        "answer" to Schema.string(description = "Proposed accurate Arabic answer", nullable = true),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Proposed options if MCQ",
                            nullable = true
                        ),
                        "correctOptionIndex" to Schema.integer(
                            description = "0-based correct option index or -1",
                            nullable = true
                        ),
                        "questionType" to Schema.enumeration(
                            values = QuestionType.entries.map { it.name },
                            description = "Best matching question type"
                        ),
                        "sectionId" to Schema.integer(description = "Best matching section 1..9"),
                        "category" to Schema.string(description = "Short Arabic category", nullable = true),
                        "surahName" to Schema.string(description = "Surah name if Quranic", nullable = true),
                        "ayahNumber" to Schema.string(description = "Ayah number if Quranic", nullable = true),
                        "requiredLetter" to Schema.string(description = "Required starting letter if LETTER type", nullable = true),
                        "confidence" to Schema.integer(description = "Confidence 0..100"),
                        "reasonAr" to Schema.string(description = "Brief Arabic explanation of what was fixed/suggested")
                    ),
                    optionalProperties = listOf(
                        "text", "answer", "options", "correctOptionIndex",
                        "category", "surahName", "ayahNumber", "requiredLetter"
                    )
                )
            )
        )
    )

    private val extractionSystemPrompt = content {
        text(
            """
            أنت محرك خبير لاستخراج وتصنيف أسئلة المسابقات العربية (بما فيها المطبوعة والمصوّرة والمكتوبة بخط اليد والجداول).
            قواعد صارمة:
            1. استخرج كل سؤال موجود بدقة دون اختلاق أسئلة غير موجودة.
            2. إذا كانت الإجابة غير موجودة أو غير واضحة، اترك answer فارغاً "" و correctOptionIndex = -1 ولا تخمّن عشوائياً كإجابة مؤكدة.
            3. إذا كان النص من صورة مهزوزة أو خط يد صعب القراءة، اضبط lowOcr = true وقلّل confidence.
            4. اختر أفضل نوع من: DIRECT, MCQ, TRUE_FALSE, LETTER, QURAN, ORDERING, GUESSING, OPEN, SHARED.
            5. صنّف sectionId من 1 إلى 9 وفق الدليل المرفق، واضبط sectionUncertain = true إذا ترددت.
            6. لأسئلة القرآن استخرج surahName و ayahNumber متى ظهرت، ولأسئلة الحروف استخرج requiredLetter.
            7. أخرج JSON خاماً مطابقاً للمخطط فقط.
            """.trimIndent()
        )
    }

    private val repairSystemPrompt = content {
        text(
            """
            أنت مساعد مراجعة ذكي لبنك أسئلة مسابقات عربية.
            ستصلك قائمة أسئلة ناقصة أو غير واضحة مع معرّف id لكل سؤال.
            لكل سؤال: اقترح إصلاحاً دقيقاً وموثوقاً (إجابة صحيحة مؤكدة فقط، أو تصحيح النص/الفقرة/النوع/السورة والآية/الحرف).
            إذا لم تكن متأكداً من الإجابة اتركها فارغة واكتب السبب في reasonAr.
            أعد نفس id بالضبط لكل عنصر.
            """.trimIndent()
        )
    }

    private fun buildExtractionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = extractedQuestionsSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = extractionSystemPrompt
        )

    private fun buildRepairModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = repairSuggestionsSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = repairSystemPrompt
        )

    private val primaryExtractionModel by lazy {
        buildExtractionModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackExtractionModel by lazy {
        buildExtractionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }
    private val primaryRepairModel by lazy {
        buildRepairModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackRepairModel by lazy {
        buildRepairModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun extractFromImage(
        bitmap: Bitmap,
        sourceLabel: String,
        fixedSectionId: Int? = null
    ): List<QuestionReviewItem> {
        val sectionGuide = buildSectionGuideText()
        val fixedHint = fixedSectionId?.takeIf { it in 1..9 }
            ?.let { "\nملاحظة: يفضّل المستخدم تثبيت جميع الأسئلة المستخرجة في الفقرة رقم $it." }
            .orEmpty()

        val prompt = content {
            image(bitmap)
            text(
                "استخرج جميع الأسئلة من هذه الصورة ($sourceLabel) وصنّفها وفق الفقرات التالية:\n$sectionGuide$fixedHint"
            )
        }

        val jsonText = runStreamWithFallback(
            primary = primaryExtractionModel,
            fallback = fallbackExtractionModel
        ) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buf.append(delta)
            }
            buf.toString()
        }
        return parseExtractedJson(jsonText, sourceLabel, fixedSectionId)
    }

    suspend fun extractFromTextChunk(
        textChunk: String,
        sourceLabel: String,
        fixedSectionId: Int? = null
    ): List<QuestionReviewItem> {
        val sectionGuide = buildSectionGuideText()
        val fixedHint = fixedSectionId?.takeIf { it in 1..9 }
            ?.let { "\nثبّت الفقرة على الرقم $it عند عدم تحديد فقرة صريحة داخل النص." }
            .orEmpty()

        val prompt = content {
            text(
                """
                استخرج جميع الأسئلة من النص التالي ($sourceLabel) حتى لو كانت غير مرقّمة أو متلاصقة أو ناقصة الإجابة.
                دليل الفقرات:
                $sectionGuide$fixedHint

                النص:
                $textChunk
                """.trimIndent()
            )
        }

        val jsonText = runStreamWithFallback(
            primary = primaryExtractionModel,
            fallback = fallbackExtractionModel
        ) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buf.append(delta)
            }
            buf.toString()
        }
        return parseExtractedJson(jsonText, sourceLabel, fixedSectionId)
    }

    suspend fun suggestRepairsForIncomplete(
        items: List<QuestionReviewItem>
    ): Map<String, QuestionSuggestedPatch> {
        if (items.isEmpty()) return emptyMap()
        val sectionGuide = buildSectionGuideText()
        val payloadArr = JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("text", item.data.text)
                    put("answer", item.data.correctAnswer)
                    put("options", JSONArray(item.data.options))
                    put("questionType", item.data.questionType.name)
                    put("sectionId", item.data.sectionId)
                    put("issues", JSONArray(item.issues.map { it.labelAr }))
                })
            }
        }
        val prompt = content {
            text(
                "دليل الفقرات:\n$sectionGuide\n\nالأسئلة المطلوب مراجعتها واقتراح إصلاحها:\n$payloadArr"
            )
        }

        val jsonText = runStreamWithFallback(
            primary = primaryRepairModel,
            fallback = fallbackRepairModel
        ) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buf.append(delta)
            }
            buf.toString()
        }
        if (jsonText.isBlank()) return emptyMap()

        val root = JSONObject(jsonText)
        val repairs = root.optJSONArray("repairs") ?: return emptyMap()
        val map = mutableMapOf<String, QuestionSuggestedPatch>()
        for (i in 0 until repairs.length()) {
            val r = repairs.optJSONObject(i) ?: continue
            val id = r.optString("id").trim()
            if (id.isEmpty()) continue
            val optsArr = r.optJSONArray("options")
            val opts = optsArr?.let { a -> (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() } }
            val idx = if (r.has("correctOptionIndex") && !r.isNull("correctOptionIndex")) {
                r.optInt("correctOptionIndex", -1).takeIf { it >= 0 }
            } else null
            map[id] = QuestionSuggestedPatch(
                text = r.optNullableString("text"),
                correctAnswer = r.optNullableString("answer"),
                options = opts?.takeIf { it.isNotEmpty() },
                correctOptionIndex = idx,
                questionType = r.optNullableString("questionType")?.let { QuestionType.fromDb(it) },
                sectionId = r.optInt("sectionId", 0).takeIf { it in 1..9 },
                category = r.optNullableString("category"),
                surahName = r.optNullableString("surahName"),
                ayahNumber = r.optNullableString("ayahNumber"),
                requiredLetter = r.optNullableString("requiredLetter"),
                confidence = r.optInt("confidence", 75).coerceIn(10, 100),
                reasonAr = r.optString("reasonAr", "اقتراح إصلاح من Gemini").trim()
            )
        }
        return map
    }

    private fun parseExtractedJson(
        jsonText: String,
        sourceLabel: String,
        fixedSectionId: Int?
    ): List<QuestionReviewItem> {
        if (jsonText.isBlank()) {
            throw IllegalStateException("أعاد محرك Gemini استجابة فارغة.")
        }
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("questions") ?: JSONArray()
        val out = ArrayList<QuestionReviewItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("text", "").trim()
            val qAns = obj.optString("answer", "").trim()
            val optsArr = obj.optJSONArray("options") ?: JSONArray()
            val options = (0 until optsArr.length())
                .map { optsArr.optString(it, "").trim() }
                .filter { it.isNotEmpty() }
                .take(4)
            val rawIdx = if (obj.has("correctOptionIndex") && !obj.isNull("correctOptionIndex")) {
                obj.optInt("correctOptionIndex", -1).takeIf { it in options.indices }
            } else null
            val resolvedType = QuestionType.fromDb(obj.optString("questionType", "DIRECT"))
            val resolvedSection = fixedSectionId?.takeIf { it in 1..9 }
                ?: obj.optInt("sectionId", 1).takeIf { it in 1..9 }
                ?: SmartQuestionClassifier.inferSection(resolvedType, obj.optString("category", ""))

            val rawImport = QuestionImport(
                sectionId = resolvedSection,
                text = qText,
                correctAnswer = qAns,
                points = defaultPointsFor(resolvedSection),
                questionType = resolvedType,
                category = obj.optString("category", "منوعات").ifBlank { "منوعات" },
                options = if (resolvedType == QuestionType.TRUE_FALSE && options.isEmpty()) listOf("صح", "خطأ") else options,
                correctOptionIndex = rawIdx,
                requiredLetter = obj.optNullableString("requiredLetter"),
                surahName = obj.optNullableString("surahName"),
                ayahNumber = obj.optNullableString("ayahNumber"),
                sourceReference = sourceLabel
            )
            val enriched = SmartQuestionClassifier.enrich(
                raw = rawImport,
                allowInferSection = (fixedSectionId == null && obj.optInt("sectionId", 0) !in 1..9),
                smartClassify = true
            ).let { it.copy(points = defaultPointsFor(it.sectionId)) }

            val conf = obj.optInt("confidence", 80).coerceIn(5, 100)
            val lowOcr = obj.optBoolean("lowOcr", false) || conf < 55
            val secUncertain = fixedSectionId == null && obj.optBoolean("sectionUncertain", false)

            out += QuestionQualityAndDedupEngine.evaluateItem(
                raw = enriched,
                sourceLabel = sourceLabel,
                originEngine = ReviewOriginEngine.GEMINI,
                lowOcrFlag = lowOcr,
                sectionUncertainFlag = secUncertain,
                explicitConfidence = conf
            )
        }
        return out
    }

    private suspend fun <T> runStreamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Non-transient Firebase AI failure", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private fun buildSectionGuideText(): String =
        SectionOptionInfo.defaults.joinToString("\n") { "${it.id}: ${it.name} — ${it.description}" }

    private fun defaultPointsFor(sectionId: Int): Int = when (sectionId) {
        1 -> 2
        2 -> 1
        3 -> 3
        4 -> 5
        5 -> 1
        6 -> 5
        7 -> 2
        8 -> 3
        9 -> 10
        else -> 1
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).trim().takeIf { it.isNotEmpty() } else null

    companion object {
        fun describeAiErrorArabic(e: Throwable): String {
            val raw = e.message.orEmpty().lowercase()
            return when {
                e is TimeoutCancellationException || e is RequestTimeoutException ->
                    "انتهت مهلة الاتصال بـ Gemini. حاول مرة أخرى أو قلل حجم الدفعة."
                "app check" in raw || "403" in raw ->
                    "تعذر التحقق الأمني (App Check) من خدمة Gemini. يمكنك المتابعة بالوضع المحلي مؤقتاً."
                e is QuotaExceededException || "429" in raw || "quota" in raw ->
                    "تم بلوغ حد الطلبات المؤقت لـ Gemini. انتظر قليلاً ثم أعد المحاولة."
                "network" in raw || "unable to resolve" in raw || "unknownhost" in raw || "connect" in raw ->
                    "لا يوجد اتصال بالإنترنت حالياً. يمكنك استخدام المحرك المحلي بدون إنترنت."
                else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "تعذر إكمال التحليل عبر Gemini. حاول مجدداً."
            }
        }
    }
}
