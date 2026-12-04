package com.example.presentation.screens.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.io.ParseError
import com.example.data.io.ParsedQuestion
import com.example.data.io.QuestionParser
import com.example.domain.usecase.question.ImportQuestionsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState
    data class Preview(
        val fileName: String,
        val valid: List<ParsedQuestion>,
        val errors: List<ParseError>
    ) : ImportState {
        val canImport: Boolean get() = valid.isNotEmpty()
    }
    data object Importing : ImportState
    data class Done(val count: Int) : ImportState
    data class Failed(val message: String) : ImportState
}

sealed interface ImportEvent {
    data class Message(val text: String) : ImportEvent
}

class ImportQuestionsViewModel(
    parsers: Set<QuestionParser>,
    private val importQuestions: ImportQuestionsUseCase
) : ViewModel() {

    private val parserByExt: Map<String, QuestionParser> =
        parsers.flatMap { p -> p.supportedExtensions.map { it.lowercase() to p } }.toMap()

    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state.asStateFlow()

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun parseFile(fileName: String, content: String) {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val parser = parserByExt[ext]
        if (parser == null) {
            _state.value = ImportState.Failed(
                "صيغة غير مدعومة: .$ext (الصيغ المدعومة: ${parserByExt.keys.joinToString("، ")})"
            )
            return
        }
        val result = parser.parse(content)
        _state.value = ImportState.Preview(
            fileName = fileName,
            valid = result.valid,
            errors = result.errors
        )
    }

    fun confirmImport() {
        val preview = _state.value as? ImportState.Preview ?: return
        if (!preview.canImport) return

        _state.value = ImportState.Importing
        viewModelScope.launch {
            importQuestions(preview.valid.map { it.data })
                .onSuccess { count ->
                    _state.value = ImportState.Done(count)
                    _events.send(ImportEvent.Message("تم استيراد $count سؤالاً بنجاح"))
                }
                .onFailure { err ->
                    _state.value = ImportState.Failed(err.message ?: "فشل الاستيراد")
                }
        }
    }

    fun reset() {
        _state.value = ImportState.Idle
    }
}
