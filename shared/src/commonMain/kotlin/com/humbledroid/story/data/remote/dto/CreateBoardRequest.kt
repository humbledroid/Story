package com.humbledroid.story.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class CreateBoardRequest(
    val boardId: String,
    val participant1SigningPublicKey: String,
    val participant1ExchangePublicKey: String
)
