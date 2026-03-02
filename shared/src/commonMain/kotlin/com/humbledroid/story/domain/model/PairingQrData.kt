package com.humbledroid.story.domain.model

import kotlinx.serialization.Serializable

/** Data encoded in the QR code during pairing. */
@Serializable
data class PairingQrData(
    val boardId: String,
    val creatorSigningPublicKey: String,
    val creatorExchangePublicKey: String
)
