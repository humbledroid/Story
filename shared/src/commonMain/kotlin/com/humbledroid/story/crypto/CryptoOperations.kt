package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.algorithms.ECDSA
import dev.whyoleg.cryptography.algorithms.EC
import dev.whyoleg.cryptography.algorithms.SHA256
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * All cryptographic operations for the app.
 * Uses ECDSA P-256 for signing, ECDH P-256 for key agreement, AES-GCM-256 for encryption.
 *
 * ECDH and AES-GCM are handled via expect/actual because the Apple provider
 * (cryptography-provider-apple 0.4.0) does not support them.
 */
@OptIn(ExperimentalEncodingApi::class)
class CryptoOperations {

    private val provider = cryptographyProvider()
    private val ecdsaAlgorithm = provider.get(ECDSA)

    /** Generate a new ECDSA P-256 signing keypair. */
    suspend fun generateSigningKeyPair(): CryptoKeyPair {
        val keyPair = ecdsaAlgorithm.keyPairGenerator(EC.Curve.P256).generateKey()
        val pubBytes = keyPair.publicKey.encodeToByteArray(EC.PublicKey.Format.DER)
        val privBytes = keyPair.privateKey.encodeToByteArray(EC.PrivateKey.Format.DER)
        return CryptoKeyPair(
            publicKeyBase64 = Base64.encode(pubBytes),
            privateKeyBase64 = Base64.encode(privBytes)
        )
    }

    /** Generate a new ECDH P-256 key exchange keypair (platform-native implementation). */
    suspend fun generateExchangeKeyPair(): CryptoKeyPair = ecdhGenerateKeyPair()

    /** Generate both signing and exchange keypairs at once (first launch). */
    suspend fun generateAllKeys(): GeneratedKeys = GeneratedKeys(
        signingKeyPair = generateSigningKeyPair(),
        exchangeKeyPair = generateExchangeKeyPair()
    )

    /**
     * Sign data using ECDSA P-256 + SHA-256.
     * Returns Base64-encoded DER signature.
     */
    suspend fun sign(privateKeyBase64: String, data: ByteArray): String {
        val privBytes = Base64.decode(privateKeyBase64)
        val privateKey = ecdsaAlgorithm.privateKeyDecoder(EC.Curve.P256)
            .decodeFromByteArray(EC.PrivateKey.Format.DER, privBytes)
        val signature = privateKey.signatureGenerator(SHA256, ECDSA.SignatureFormat.DER)
            .generateSignature(data)
        return Base64.encode(signature)
    }

    /**
     * Verify an ECDSA P-256 + SHA-256 signature.
     */
    suspend fun verify(publicKeyBase64: String, data: ByteArray, signatureBase64: String): Boolean {
        return try {
            val pubBytes = Base64.decode(publicKeyBase64)
            val sigBytes = Base64.decode(signatureBase64)
            val publicKey = ecdsaAlgorithm.publicKeyDecoder(EC.Curve.P256)
                .decodeFromByteArray(EC.PublicKey.Format.DER, pubBytes)
            publicKey.signatureVerifier(SHA256, ECDSA.SignatureFormat.DER)
                .verifySignature(data, sigBytes)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Derive a 32-byte AES symmetric key using ECDH key agreement + SHA-256.
     * myExchangePrivateBase64: stored private key bytes (platform-native format)
     * theirExchangePublicBase64: peer's public key in SPKI DER format
     */
    suspend fun deriveSharedSymmetricKey(
        myExchangePrivateBase64: String,
        theirExchangePublicBase64: String
    ): ByteArray {
        val privBytes = Base64.decode(myExchangePrivateBase64)
        val pubBytes = Base64.decode(theirExchangePublicBase64)

        val sharedSecret = ecdhDeriveRawSecret(privBytes, pubBytes)

        // Hash the shared secret with SHA-256 to produce a 32-byte AES key
        return provider.get(SHA256).hasher().hash(sharedSecret)
    }

    /**
     * Encrypt plaintext using AES-GCM-256.
     * Returns Base64-encoded ciphertext (IV || ciphertext || tag).
     */
    suspend fun encrypt(symmetricKey: ByteArray, plaintext: String): String {
        val ciphertext = aesGcmEncrypt(symmetricKey, plaintext.encodeToByteArray())
        return Base64.encode(ciphertext)
    }

    /**
     * Decrypt AES-GCM-256 ciphertext.
     * Input is Base64-encoded ciphertext as produced by [encrypt].
     */
    suspend fun decrypt(symmetricKey: ByteArray, ciphertextBase64: String): String {
        val cipherBytes = Base64.decode(ciphertextBase64)
        return aesGcmDecrypt(symmetricKey, cipherBytes).decodeToString()
    }
}
