package com.humbledroid.story.presentation.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.humbledroid.story.domain.repository.BoardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

data class DayItem(
    val dayNumber: Int,
    val date: LocalDate,
    val isToday: Boolean
)

data class TimelineState(
    val days: List<DayItem> = emptyList(),
    val boardId: String = "",
    val isLoading: Boolean = true
)

class TimelineViewModel(
    private val boardRepository: BoardRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TimelineState())
    val state: StateFlow<TimelineState> = _state.asStateFlow()

    fun init() {
        viewModelScope.launch {
            val identity = boardRepository.getIdentity() ?: return@launch
            val board = boardRepository.getBoard(identity.boardId) ?: return@launch

            val startDate = board.createdAt.toLocalDateTime(TimeZone.UTC).date
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

            val days = mutableListOf<DayItem>()
            var current = startDate
            var dayNumber = 1
            while (current <= today) {
                days.add(DayItem(dayNumber = dayNumber, date = current, isToday = current == today))
                current = current.plus(1, DateTimeUnit.DAY)
                dayNumber++
            }

            _state.update {
                it.copy(
                    // Newest day at top so "today" is the first thing the user sees
                    days = days.reversed(),
                    boardId = identity.boardId,
                    isLoading = false
                )
            }
        }
    }
}
