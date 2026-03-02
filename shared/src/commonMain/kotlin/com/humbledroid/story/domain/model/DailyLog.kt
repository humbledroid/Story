package com.humbledroid.story.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data class DailyLog(
    val boardId: String,
    val date: LocalDate,
    val entries: List<Entry>,
    val locked: Boolean
)
