package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.algorithms.AES

actual suspend fun aesGcmEncrypt(key: ByteArray, plaintext: ByteArray): ByteArray {
    val aesGcm = cryptographyProvider().get(AES.GCM)
    val aesKey = aesGcm.keyDecoder().decodeFromByteArray(AES.Key.Format.RAW, key)
    return aesKey.cipher().encrypt(plaintext)
}

actual suspend fun aesGcmDecrypt(key: ByteArray, ciphertextWithIvAndTag: ByteArray): ByteArray {
    val aesGcm = cryptographyProvider().get(AES.GCM)
    val aesKey = aesGcm.keyDecoder().decodeFromByteArray(AES.Key.Format.RAW, key)
    return aesKey.cipher().decrypt(ciphertextWithIvAndTag)
}
