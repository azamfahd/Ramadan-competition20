package com.example.data.io

import com.example.domain.model.QuestionImport

data class ParseResult(
    val valid: List<ParsedQuestion>,
    val errors: List<ParseError>
) {
    val totalRows: Int get() = valid.size + errors.size
    val isValid: Boolean get() = errors.isEmpty() && valid.isNotEmpty()
}

data class ParsedQuestion(
    val rowNumber: Int,
    val data: QuestionImport
)

data class ParseError(
    val rowNumber: Int,
    val message: String
)

interface QuestionParser {
    val supportedExtensions: List<String>
    fun parse(content: String): ParseResult
}
