package com.humbledroid.story.domain.repository

import com.humbledroid.story.domain.model.DailyLog
import com.humbledroid.story.domain.model.Entry
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface EntryRepository {
    suspend fun appendEntry(boardId: String, plaintext: String): Result<Entry>
    fun observeDailyLog(boardId: String, date: LocalDate): Flow<DailyLog>
    suspend fun syncEntries(boardId: String, date: LocalDate): Result<Unit>
    suspend fun processPendingQueue(): Result<Unit>
    suspend fun isDateLocked(boardId: String, date: LocalDate): Boolean
}
