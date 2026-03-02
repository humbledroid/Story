package com.humbledroid.story.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class BoardResponse(
    val id: String,
    val participant1SigningPublicKey: String,
    val participant1ExchangePublicKey: String,
    val participant2SigningPublicKey: String? = null,
    val participant2ExchangePublicKey: String? = null,
    val createdAt: String
)

@Serializable
data class EntryResponse(
    val id: String,
    val boardId: String,
    val authorPublicKey: String,
    val encryptedContent: String,
    val createdAt: String,
    val signature: String
)

@Serializable
data class ApiError(
    val error: String,
    val message: String
)
