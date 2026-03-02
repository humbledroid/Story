package com.humbledroid.story.crypto

/**
 * Secure key storage interface. Private keys must NEVER leave the device.
 * - Android: Android Keystore
 * - iOS: Keychain Services
 */
interface SecureKeyStorage {
    suspend fun storeSigningPrivateKey(keyBase64: String)
    suspend fun getSigningPrivateKey(): String?
    suspend fun storeExchangePrivateKey(keyBase64: String)
    suspend fun getExchangePrivateKey(): String?
    suspend fun clear()
}

expect fun createSecureKeyStorage(): SecureKeyStorage
