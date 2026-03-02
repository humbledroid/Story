package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.algorithms.ECDH
import dev.whyoleg.cryptography.algorithms.EC
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
actual suspend fun ecdhGenerateKeyPair(): CryptoKeyPair {
    val ecdhAlgorithm = cryptographyProvider().get(ECDH)
    val keyPair = ecdhAlgorithm.keyPairGenerator(EC.Curve.P256).generateKey()
    val pubBytes = keyPair.publicKey.encodeToByteArray(EC.PublicKey.Format.DER)
    val privBytes = keyPair.privateKey.encodeToByteArray(EC.PrivateKey.Format.DER)
    return CryptoKeyPair(
        publicKeyBase64 = Base64.encode(pubBytes),
        privateKeyBase64 = Base64.encode(privBytes)
    )
}

@OptIn(ExperimentalEncodingApi::class)
actual suspend fun ecdhDeriveRawSecret(
    myPrivateBytes: ByteArray,
    theirPublicSpkiDer: ByteArray
): ByteArray {
    val ecdhAlgorithm = cryptographyProvider().get(ECDH)
    val myPrivate = ecdhAlgorithm.privateKeyDecoder(EC.Curve.P256)
        .decodeFromByteArray(EC.PrivateKey.Format.DER, myPrivateBytes)
    val theirPublic = ecdhAlgorithm.publicKeyDecoder(EC.Curve.P256)
        .decodeFromByteArray(EC.PublicKey.Format.DER, theirPublicSpkiDer)
    return myPrivate.sharedSecretGenerator().generateSharedSecretToByteArray(theirPublic)
}
