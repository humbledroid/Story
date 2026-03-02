package com.humbledroid.story.presentation.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.humbledroid.story.data.repository.EntryRepositoryImpl
import com.humbledroid.story.domain.model.DailyLog
import com.humbledroid.story.domain.model.Entry
import com.humbledroid.story.domain.repository.BoardRepository
import com.humbledroid.story.domain.repository.EntryRepository
import com.humbledroid.story.sync.SyncEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class BoardState(
    val boardId: String = "",
    val myPublicKey: String = "",
    val dayNumber: Int = 1,
    val date: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val dailyLog: DailyLog? = null,
    val decryptedEntries: Map<String, String> = emptyMap(),
    val isLocked: Boolean = false,
    val inputText: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val isSyncing: Boolean = false,
    val isPartnerOnline: Boolean = false
)

class BoardViewModel(
    private val entryRepository: EntryRepositoryImpl,
    private val boardRepository: BoardRepository,
    private val syncEngine: SyncEngine
) : ViewModel() {

    private val _state = MutableStateFlow(BoardState())
    val state: StateFlow<BoardState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            syncEngine.isPartnerOnline.collectLatest { online ->
                _state.update { it.copy(isPartnerOnline = online) }
            }
        }
    }

    fun init(date: LocalDate, dayNumber: Int) {
        viewModelScope.launch {
            val identity = boardRepository.getIdentity() ?: return@launch
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            _state.update {
                it.copy(
                    boardId = identity.boardId,
                    myPublicKey = identity.signingPublicKey,
                    date = date,
                    dayNumber = dayNumber,
                    // Past days are always read-only
                    isLocked = date < today
                )
            }
            boardRepository.syncBoard(identity.boardId).onFailure { e ->
                println("BoardVM init: syncBoard failed: ${e.message}")
            }
            observeLog(identity.boardId, date)
            syncRemote(identity.boardId, date)
        }
    }

    private fun observeLog(boardId: String, date: LocalDate) {
        viewModelScope.launch {
            entryRepository.observeDailyLog(boardId, date).collectLatest { log ->
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                _state.update { it.copy(dailyLog = log, isLocked = date < today || log.locked) }
                decryptAll(log.entries)
            }
        }
    }

    private fun syncRemote(boardId: String, date: LocalDate) {
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true) }
            entryRepository.syncEntries(boardId, date)
            _state.update { it.copy(isSyncing = false) }
            // Re-observe after sync
            observeLog(boardId, date)
        }
    }

    private fun decryptAll(entries: List<Entry>) {
        viewModelScope.launch {
            val decrypted = mutableMapOf<String, String>()
            for (entry in entries) {
                val plaintext = entryRepository.decryptEntry(entry)
                if (plaintext != null) {
                    decrypted[entry.id] = plaintext
                }
            }
            _state.update { it.copy(decryptedEntries = decrypted) }
        }
    }

    fun onInputChanged(text: String) {
        _state.update { it.copy(inputText = text) }
    }

    fun submitEntry() {
        val current = _state.value
        val text = current.inputText.trim()
        println("BoardVM submitEntry: text='$text' boardId='${current.boardId}' isLocked=${current.isLocked} isSubmitting=${current.isSubmitting}")
        if (text.isBlank() || current.isLocked || current.isSubmitting) return

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, error = null) }
            entryRepository.appendEntry(current.boardId, text)
                .fold(
                    onSuccess = {
                        println("BoardVM submitEntry: SUCCESS")
                        _state.update { s ->
                            s.copy(isSubmitting = false, inputText = "")
                        }
                        observeLog(current.boardId, current.date)
                    },
                    onFailure = { e ->
                        println("BoardVM submitEntry: FAILED ${e::class.simpleName}: ${e.message}")
                        _state.update { s ->
                            s.copy(isSubmitting = false, error = e.message ?: e::class.simpleName ?: "Unknown error")
                        }
                    }
                )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun refresh() {
        val s = _state.value
        if (s.boardId.isNotBlank()) {
            syncRemote(s.boardId, s.date)
        }
    }
}
