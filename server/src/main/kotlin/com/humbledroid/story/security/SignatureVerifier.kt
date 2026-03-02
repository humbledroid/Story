package com.humbledroid.story.security

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Server-side ECDSA P-256 + SHA-256 signature verification.
 * Must match the mobile implementation exactly.
 */
class SignatureVerifier {

    private val keyFactory = KeyFactory.getInstance("EC")
    private val base64Decoder = Base64.getDecoder()

    /**
     * Verify a DER-encoded ECDSA P-256 signature.
     * @param publicKeyBase64 Base64-encoded X.509/DER public key
     * @param data            Raw bytes that were signed
     * @param signatureBase64 Base64-encoded DER signature
     */
    fun verify(publicKeyBase64: String, data: ByteArray, signatureBase64: String): Boolean {
        return try {
            val pubKeyBytes = base64Decoder.decode(publicKeyBase64)
            val sigBytes = base64Decoder.decode(signatureBase64)

            val publicKey = keyFactory.generatePublic(X509EncodedKeySpec(pubKeyBytes))
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(publicKey)
            sig.update(data)
            sig.verify(sigBytes)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Build the canonical signature payload for an entry.
     * Must match [com.humbledroid.story.data.repository.EntryRepositoryImpl.buildSignaturePayload].
     */
    fun buildEntryPayload(id: String, boardId: String, encryptedContent: String, createdAt: String): ByteArray {
        return "$id|$boardId|$encryptedContent|$createdAt".toByteArray(Charsets.UTF_8)
    }
}
