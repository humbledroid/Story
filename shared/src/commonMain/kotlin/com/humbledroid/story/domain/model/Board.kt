package com.humbledroid.story.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
data class Board(
    val id: String,
    val participant1PublicKey: String,
    val participant1ExchangePublicKey: String,
    val participant2PublicKey: String? = null,
    val participant2ExchangePublicKey: String? = null,
    val createdAt: Instant
) {
    val isPaired: Boolean get() = participant2PublicKey != null
}
