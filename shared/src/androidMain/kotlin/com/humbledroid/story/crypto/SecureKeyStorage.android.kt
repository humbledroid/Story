package com.humbledroid.story.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android Keystore-backed secure storage using EncryptedSharedPreferences.
 * The master encryption key is stored in the Android Keystore (hardware-backed where available).
 */
class AndroidSecureKeyStorage(private val context: Context) : SecureKeyStorage {

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "story_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override suspend fun storeSigningPrivateKey(keyBase64: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_SIGNING_PRIVATE, keyBase64).apply()
    }

    override suspend fun getSigningPrivateKey(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_SIGNING_PRIVATE, null)
    }

    override suspend fun storeExchangePrivateKey(keyBase64: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_EXCHANGE_PRIVATE, keyBase64).apply()
    }

    override suspend fun getExchangePrivateKey(): String? = withContext(Dispatchers.IO) {
        prefs.getString(KEY_EXCHANGE_PRIVATE, null)
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_SIGNING_PRIVATE = "signing_private_key"
        private const val KEY_EXCHANGE_PRIVATE = "exchange_private_key"
    }
}

actual fun createSecureKeyStorage(): SecureKeyStorage {
    throw NotImplementedError(
        "AndroidSecureKeyStorage requires Context. Use AppModule to inject it via Koin."
    )
}
