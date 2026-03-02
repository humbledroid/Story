package com.humbledroid.story.crypto

/**
 * Platform-specific ECDH P-256 operations.
 * The Apple provider doesn't support ECDH, so we use expect/actual to
 * delegate to Apple Security APIs on iOS and JDK crypto on Android/JVM.
 *
 * Key format contract:
 *   - Public keys are always SPKI DER (cross-platform compatible)
 *   - Private keys are platform-native (only read back on the same platform)
 */
expect suspend fun ecdhGenerateKeyPair(): CryptoKeyPair

/**
 * Derives the raw ECDH shared secret (X-coordinate of the shared EC point).
 * The caller is responsible for any subsequent KDF (e.g. SHA-256).
 *
 * @param myPrivateBytes  Private key bytes as stored by [ecdhGenerateKeyPair]
 * @param theirPublicSpkiDer  Peer's public key in SPKI DER format
 */
expect suspend fun ecdhDeriveRawSecret(
    myPrivateBytes: ByteArray,
    theirPublicSpkiDer: ByteArray
): ByteArray
