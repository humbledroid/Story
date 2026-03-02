package com.humbledroid.story.crypto

import java.util.prefs.Preferences

/**
 * JVM fallback for tests/server. Not used in production mobile builds.
 */
class JvmSecureKeyStorage : SecureKeyStorage {
    private val prefs = Preferences.userRoot().node("com/humbledroid/story/keys")

    override suspend fun storeSigningPrivateKey(keyBase64: String) {
        prefs.put(KEY_SIGNING, keyBase64)
    }

    override suspend fun getSigningPrivateKey(): String? =
        prefs.get(KEY_SIGNING, null)

    override suspend fun storeExchangePrivateKey(keyBase64: String) {
        prefs.put(KEY_EXCHANGE, keyBase64)
    }

    override suspend fun getExchangePrivateKey(): String? =
        prefs.get(KEY_EXCHANGE, null)

    override suspend fun clear() {
        prefs.remove(KEY_SIGNING)
        prefs.remove(KEY_EXCHANGE)
    }

    companion object {
        private const val KEY_SIGNING = "signing_private_key"
        private const val KEY_EXCHANGE = "exchange_private_key"
    }
}

actual fun createSecureKeyStorage(): SecureKeyStorage = JvmSecureKeyStorage()
