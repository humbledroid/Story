package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.CryptographyProvider

/**
 * Platform crypto provider. Each platform source set provides the concrete provider:
 *  - Android/JVM: CryptographyProvider.JDK
 *  - iOS: CryptographyProvider.Apple
 */
expect fun cryptographyProvider(): CryptographyProvider

data class CryptoKeyPair(
    val publicKeyBase64: String,
    val privateKeyBase64: String
)

data class GeneratedKeys(
    val signingKeyPair: CryptoKeyPair,
    val exchangeKeyPair: CryptoKeyPair
)
