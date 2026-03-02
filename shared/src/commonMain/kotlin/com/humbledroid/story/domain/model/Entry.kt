package com.humbledroid.story.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data class Entry(
    val id: String,
    val boardId: String,
    val authorPublicKey: String,
    val encryptedContent: String,
    val createdAt: Instant,
    val signature: String,
    val localDate: LocalDate,
    val isPending: Boolean = false
)
