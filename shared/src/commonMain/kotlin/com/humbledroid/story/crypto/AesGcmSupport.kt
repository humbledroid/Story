package com.humbledroid.story.crypto

/**
 * Platform-specific AES-GCM-256 operations.
 * The Apple provider (cryptography-provider-apple 0.4.0) does not support AES.GCM,
 * so we use expect/actual: CommonCrypto on iOS, cryptography-kotlin on Android/JVM.
 *
 * Wire format (must match across platforms):
 *   [IV: 12 bytes] [ciphertext: N bytes] [GCM tag: 16 bytes]
 */

/** Encrypt plaintext with AES-GCM-256. Returns IV || ciphertext || tag. */
expect suspend fun aesGcmEncrypt(key: ByteArray, plaintext: ByteArray): ByteArray

/** Decrypt AES-GCM-256 ciphertext. Input must be IV || ciphertext || tag. */
expect suspend fun aesGcmDecrypt(key: ByteArray, ciphertextWithIvAndTag: ByteArray): ByteArray
