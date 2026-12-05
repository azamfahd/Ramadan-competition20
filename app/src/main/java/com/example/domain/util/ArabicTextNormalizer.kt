package com.example.domain.util

object ArabicTextNormalizer {
    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val punctuationRegex = Regex("[\\p{Punct}،؟؛ـ«»…\"'()\\[\\]{}:!\\-_/\\\\]+")
    private val multiSpaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        return input
            .trim()
            .replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(punctuationRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
            .lowercase()
    }

    fun isNearDuplicate(a: String, b: String): Boolean {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return false
        return na == nb
    }
}
