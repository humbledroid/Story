package com.humbledroid.story.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class AppendEntryRequest(
    val id: String,
    val boardId: String,
    val authorPublicKey: String,
    val encryptedContent: String,
    val createdAt: String,
    /** Signature of (id + boardId + encryptedContent + createdAt) using author's signing private key. */
    val signature: String
)
