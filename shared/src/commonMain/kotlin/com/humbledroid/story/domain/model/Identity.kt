package com.humbledroid.story.domain.model

import kotlinx.serialization.Serializable

/**
 * Local identity stored on device. Private keys are stored separately
 * in secure storage (Android Keystore / iOS Keychain).
 */
@Serializable
data class Identity(
    val boardId: String,
    val signingPublicKey: String,      // Base64-encoded DER public key (ECDSA P-256)
    val exchangePublicKey: String,     // Base64-encoded DER public key (ECDH P-256)
    val deviceId: String
)
