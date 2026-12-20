package com.example.data.io

import com.example.domain.model.DuplicateMatchInfo
import com.example.domain.model.ImportIssueType
import com.example.domain.model.QuestionImport
import com.example.domain.model.QuestionReviewItem
import com.example.domain.model.QuestionSuggestedPatch
import com.example.domain.model.QuestionType
import com.example.domain.model.ReviewItemStatus
import com.example.domain.model.ReviewOriginEngine
import com.example.domain.util.ArabicTextNormalizer
import java.util.UUID

/**
 * High-speed O(N) duplicate detector using:
 *  - Exact normalized HashSet lookup O(1)
 *  - Token inverted index + Jaccard similarity for near-duplicates (scales cleanly to thousands of questions)
 */
class QuestionDuplicateIndex(
    existingTexts: List<String> = emptyList(),
    private val nearThreshold: Double = 0.78
) {
    private val stopWords = setOf(
        "ما", "هو", "هي", "من", "في", "على", "الى", "إلى", "عن", "مع", "هل",
        "كم", "اين", "أين", "متى", "كيف", "لماذا", "التي", "الذي", "الذين", "هذا",
        "هذه", "ذلك", "تلك", "كان", "كانت", "يكون", "بين", "عند", "كل", "اي", "أي"
    )

    private data class IndexedEntry(
        val rawText: String,
        val normalized: String,
        val tokens: Set<String>,
        val fromCurrentBatch: Boolean
    )

    private val entries = ArrayList<IndexedEntry>(existingTexts.size + 64)
    private val exactMap = HashMap<String, Int>(existingTexts.size + 64)
    private val invertedIndex = HashMap<String, MutableList<Int>>()

    init {
        existingTexts.forEach { add(it, fromCurrentBatch = false) }
    }

    fun add(rawText: String, fromCurrentBatch: Boolean) {
        val norm = ArabicTextNormalizer.normalize(rawText)
        if (norm.isEmpty()) return
        val existingIdx = exactMap[norm]
        if (existingIdx != null) return

        val tokens = tokenize(norm)
        val idx = entries.size
        entries += IndexedEntry(
            rawText = rawText.trim(),
            normalized = norm,
            tokens = tokens,
            fromCurrentBatch = fromCurrentBatch
        )
        exactMap[norm] = idx
        // Index up to 8 rarest/longest informative tokens to keep memory and lookup fast
        val indexTokens = tokens.sortedByDescending { it.length }.take(8)
        for (tok in indexTokens) {
            val bucket = invertedIndex.getOrPut(tok) { ArrayList(4) }
            if (bucket.size < 64) {
                bucket += idx
            }
        }
    }

    fun findBestMatch(rawText: String): DuplicateMatchInfo? {
        val norm = ArabicTextNormalizer.normalize(rawText)
        if (norm.length < 4) return null

        val exactIdx = exactMap[norm]
        if (exactIdx != null) {
            val hit = entries[exactIdx]
            return DuplicateMatchInfo(
                matchedQuestionText = hit.rawText,
                similarityPercent = 100,
                fromCurrentBatch = hit.fromCurrentBatch
            )
        }

        val queryTokens = tokenize(norm)
        if (queryTokens.size < 3) return null

        val candidateCounts = HashMap<Int, Int>()
        val probeTokens = queryTokens.sortedByDescending { it.length }.take(8)
        for (tok in probeTokens) {
            val bucket = invertedIndex[tok] ?: continue
            for (idx in bucket) {
                candidateCounts[idx] = (candidateCounts[idx] ?: 0) + 1
            }
        }
        if (candidateCounts.isEmpty()) return null

        var bestScore = 0.0
        var bestEntry: IndexedEntry? = null
        // Evaluate only top overlapping candidates
        val topCandidates = candidateCounts.entries
            .filter { it.value >= 2 }
            .sortedByDescending { it.value }
            .take(16)

        for ((idx, _) in topCandidates) {
            val entry = entries[idx]
            val unionSize = (queryTokens.size + entry.tokens.size) -
                queryTokens.count { it in entry.tokens }
            if (unionSize <= 0) continue
            val interSize = queryTokens.count { it in entry.tokens }
            val jaccard = interSize.toDouble() / unionSize.toDouble()
            if (jaccard >= nearThreshold && jaccard > bestScore) {
                bestScore = jaccard
                bestEntry = entry
            }
        }

        val matched = bestEntry ?: return null
        return DuplicateMatchInfo(
            matchedQuestionText = matched.rawText,
            similarityPercent = (bestScore * 100.0).toInt().coerceIn(78, 99),
            fromCurrentBatch = matched.fromCurrentBatch
        )
    }

    private fun tokenize(normalized: String): Set<String> =
        normalized.split(' ')
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()
}

/**
 * Evaluates extracted questions for missing fields, ambiguity, duplicates, OCR risk,
 * and merged multi-question blocks, without ever silently inventing missing answers.
 */
object QuestionQualityAndDedupEngine {

    private val mergedQuestionRegex = Regex("""(?:؟|\?)\s*(?:س\s*[:\-]|سؤال\s*\d*\s*[:\-]|\d+\s*[).\-]\s+|\p{IsArabic}{2,})""")
    private val secondAnswerSplitRegex = Regex("""(?:\n|\s{2,})(?:س\s*[:\-]|سؤال\s*\d*\s*[:\-]|\d+\s*[).\-]\s+)""")

    fun evaluateItem(
        raw: QuestionImport,
        sourceLabel: String = "",
        originEngine: ReviewOriginEngine = ReviewOriginEngine.LOCAL,
        existingId: String = UUID.randomUUID().toString(),
        duplicateMatch: DuplicateMatchInfo? = null,
        lowOcrFlag: Boolean = false,
        sectionUncertainFlag: Boolean = false,
        explicitConfidence: Int? = null,
        existingPatch: QuestionSuggestedPatch? = null,
        isManuallyKeptDuplicate: Boolean = false,
        isUserSkipped: Boolean = false
    ): QuestionReviewItem {
        val issues = mutableListOf<ImportIssueType>()
        val cleanText = raw.text.trim()
        val cleanAnswer = raw.correctAnswer.trim()

        if (cleanText.length < 4) {
            issues += ImportIssueType.MISSING_QUESTION_TEXT
        }

        when {
            raw.questionType == QuestionType.MCQ -> {
                if (raw.options.size < 2) {
                    issues += ImportIssueType.TOO_FEW_OPTIONS
                }
                val hasValidIndex = raw.correctOptionIndex != null && raw.correctOptionIndex in raw.options.indices
                val answerMatchesOption = cleanAnswer.isNotBlank() &&
                    raw.options.any { it.trim().equals(cleanAnswer, ignoreCase = true) }
                if (!hasValidIndex && !answerMatchesOption) {
                    if (raw.options.size >= 2) {
                        issues += ImportIssueType.AMBIGUOUS_OPTION
                    } else if (cleanAnswer.isBlank()) {
                        issues += ImportIssueType.MISSING_ANSWER
                    }
                }
            }
            raw.questionType == QuestionType.TRUE_FALSE -> {
                if (cleanAnswer.isBlank()) {
                    issues += ImportIssueType.MISSING_ANSWER
                }
            }
            else -> {
                if (cleanAnswer.isBlank()) {
                    issues += ImportIssueType.MISSING_ANSWER
                }
            }
        }

        if (raw.questionType == QuestionType.QURAN &&
            raw.surahName.isNullOrBlank() &&
            raw.ayahNumber.isNullOrBlank()
        ) {
            issues += ImportIssueType.MISSING_SURAH_OR_AYAH
        }

        if (raw.questionType == QuestionType.LETTER && raw.requiredLetter.isNullOrBlank()) {
            issues += ImportIssueType.MISSING_REQUIRED_LETTER
        }

        if (raw.sectionId !in 1..9 || sectionUncertainFlag) {
            issues += ImportIssueType.SECTION_UNCERTAIN
        }

        if (lowOcrFlag) {
            issues += ImportIssueType.LOW_OCR_CONFIDENCE
        }

        val splitCandidates = detectSplitCandidates(cleanText, cleanAnswer)
        if (splitCandidates != null) {
            issues += ImportIssueType.MULTI_QUESTION_MERGED
        }

        if (duplicateMatch != null) {
            if (duplicateMatch.similarityPercent >= 100) {
                issues += ImportIssueType.EXACT_DUPLICATE
            } else {
                issues += ImportIssueType.NEAR_DUPLICATE
            }
        }

        val computedConfidence = explicitConfidence?.coerceIn(5, 100) ?: run {
            var score = 96
            for (issue in issues) {
                score -= when (issue) {
                    ImportIssueType.MISSING_QUESTION_TEXT -> 55
                    ImportIssueType.MISSING_ANSWER -> 40
                    ImportIssueType.AMBIGUOUS_OPTION -> 35
                    ImportIssueType.TOO_FEW_OPTIONS -> 25
                    ImportIssueType.LOW_OCR_CONFIDENCE -> 28
                    ImportIssueType.MULTI_QUESTION_MERGED -> 22
                    ImportIssueType.MISSING_SURAH_OR_AYAH -> 12
                    ImportIssueType.MISSING_REQUIRED_LETTER -> 15
                    ImportIssueType.SECTION_UNCERTAIN -> 10
                    ImportIssueType.EXACT_DUPLICATE -> 15
                    ImportIssueType.NEAR_DUPLICATE -> 10
                }
            }
            score.coerceIn(5, 100)
        }

        val status = when {
            isUserSkipped -> ReviewItemStatus.SKIPPED
            duplicateMatch != null && !isManuallyKeptDuplicate -> ReviewItemStatus.DUPLICATE
            issues.any {
                it == ImportIssueType.MISSING_QUESTION_TEXT ||
                    it == ImportIssueType.MISSING_ANSWER ||
                    it == ImportIssueType.AMBIGUOUS_OPTION ||
                    it == ImportIssueType.TOO_FEW_OPTIONS ||
                    it == ImportIssueType.LOW_OCR_CONFIDENCE ||
                    it == ImportIssueType.MULTI_QUESTION_MERGED ||
                    it == ImportIssueType.MISSING_SURAH_OR_AYAH ||
                    it == ImportIssueType.MISSING_REQUIRED_LETTER
            } -> ReviewItemStatus.NEEDS_REVIEW
            else -> ReviewItemStatus.READY
        }

        val effectivePatch = existingPatch ?: splitCandidates?.let {
            QuestionSuggestedPatch(
                splitCandidates = it,
                confidence = 80,
                reasonAr = "تم رصد أكثر من سؤال في نص واحد — يمكنك تقسيمهما تلقائياً."
            )
        }

        return QuestionReviewItem(
            id = existingId,
            data = raw.copy(
                sectionId = if (raw.sectionId in 1..9) raw.sectionId else 1,
                text = cleanText,
                correctAnswer = cleanAnswer
            ),
            sourceLabel = sourceLabel,
            originEngine = originEngine,
            confidence = computedConfidence,
            status = status,
            issues = issues.distinct(),
            duplicateMatch = duplicateMatch,
            suggestedPatch = effectivePatch,
            isManuallyKeptDuplicate = isManuallyKeptDuplicate,
            isUserSkipped = isUserSkipped,
            lowOcrFlag = lowOcrFlag,
            sectionUncertainFlag = sectionUncertainFlag
        )
    }

    /**
     * Re-indexes duplicates across the existing bank + current batch in O(N) time.
     */
    fun buildReviewBatch(
        candidates: List<QuestionReviewItem>,
        existingBankTexts: List<String>,
        detectDuplicates: Boolean = true
    ): List<QuestionReviewItem> {
        val index = QuestionDuplicateIndex(existingBankTexts)
        val out = ArrayList<QuestionReviewItem>(candidates.size)
        for (item in candidates) {
            val dup = if (detectDuplicates && !item.isUserSkipped) {
                index.findBestMatch(item.data.text)
            } else {
                null
            }
            val evaluated = evaluateItem(
                raw = item.data,
                sourceLabel = item.sourceLabel,
                originEngine = item.originEngine,
                existingId = item.id,
                duplicateMatch = dup,
                lowOcrFlag = item.lowOcrFlag,
                sectionUncertainFlag = item.sectionUncertainFlag,
                explicitConfidence = item.confidence.takeIf { item.originEngine != ReviewOriginEngine.LOCAL },
                existingPatch = item.suggestedPatch,
                isManuallyKeptDuplicate = item.isManuallyKeptDuplicate,
                isUserSkipped = item.isUserSkipped
            )
            out += evaluated
            if (!item.isUserSkipped && item.data.text.isNotBlank()) {
                index.add(item.data.text, fromCurrentBatch = true)
            }
        }
        return out
    }

    fun detectSplitCandidates(text: String, answer: String): List<Pair<String, String>>? {
        val qMarks = text.count { it == '؟' || it == '?' }
        val explicitSplit = secondAnswerSplitRegex.split(text).map { it.trim() }.filter { it.length >= 6 }
        if (explicitSplit.size >= 2) {
            return explicitSplit.take(4).map { part ->
                val splitAns = extractInlineQa(part)
                splitAns.first to splitAns.second
            }
        }
        if (qMarks >= 2 && mergedQuestionRegex.containsMatchIn(text)) {
            val parts = text.split(Regex("(?<=[؟?])")).map { it.trim() }.filter { it.length >= 5 }
            if (parts.size >= 2) {
                return parts.take(3).mapIndexed { idx, p ->
                    p to if (idx == parts.lastIndex && parts.size == 2) answer else ""
                }
            }
        }
        return null
    }

    private fun extractInlineQa(part: String): Pair<String, String> {
        val ansMatch = Regex("""(?:ج|جواب|الإجابة|الاجابة)\s*[:\-]\s*(.+)$""").find(part)
        return if (ansMatch != null) {
            part.substring(0, ansMatch.range.first).trim() to ansMatch.groupValues[1].trim()
        } else {
            part.trim() to ""
        }
    }
}
