package com.humbledroid.story.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class JoinBoardRequest(
    val boardId: String,
    val participant2SigningPublicKey: String,
    val participant2ExchangePublicKey: String,
    /** Signature of boardId bytes using participant2's signing private key. */
    val signature: String
)
