package com.humbledroid.story.crypto

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toCValues
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFNumberSInt32Type
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.SecKeyCopyKeyExchangeResult
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateRandomKey
import platform.Security.SecKeyCreateWithData
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeyClassPublic
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecKeyAlgorithmECDHKeyExchangeStandard
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Fixed 26-byte SPKI header for P-256 EC public keys (DER encoded).
 * Wraps Apple's 65-byte X9.63 uncompressed point (04 || X || Y) into a
 * 91-byte SPKI DER that is compatible with Android/JDK key decoding.
 */
private val P256_SPKI_HEADER = byteArrayOf(
    0x30, 0x59,
    0x30, 0x13,
    0x06, 0x07, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x02, 0x01,
    0x06, 0x08, 0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x03, 0x01, 0x07,
    0x03, 0x42,
    0x00  // 0 unused bits in BIT STRING
)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalEncodingApi::class)
actual suspend fun ecdhGenerateKeyPair(): CryptoKeyPair {
    val keyAttrs = CFDictionaryCreateMutable(
        null, 2,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr
    )!!
    CFDictionaryAddValue(keyAttrs, kSecAttrKeyType, kSecAttrKeyTypeECSECPrimeRandom)
    memScoped {
        val keySize = alloc<IntVar>().also { it.value = 256 }
        val cfKeySize = CFNumberCreate(null, kCFNumberSInt32Type, keySize.ptr)!!
        CFDictionaryAddValue(keyAttrs, kSecAttrKeySizeInBits, cfKeySize)
        CFRelease(cfKeySize)
    }

    val privateKey = memScoped {
        val errorRef = alloc<CFErrorRefVar>()
        SecKeyCreateRandomKey(keyAttrs, errorRef.ptr)
    }
    CFRelease(keyAttrs)
    checkNotNull(privateKey) { "ECDH key generation failed" }

    val publicKey = SecKeyCopyPublicKey(privateKey)
    checkNotNull(publicKey) { "Failed to derive ECDH public key" }

    // Export public key as X9.63 uncompressed point (04 || X || Y, 65 bytes for P-256)
    val pubX963Ref = SecKeyCopyExternalRepresentation(publicKey, null)
    CFRelease(publicKey)
    checkNotNull(pubX963Ref) { "Failed to export ECDH public key" }
    val pubX963 = cfDataToByteArray(pubX963Ref)
    CFRelease(pubX963Ref)

    // Export private key as Apple X9.63+d (04 || X || Y || d, 97 bytes for P-256)
    val privRawRef = SecKeyCopyExternalRepresentation(privateKey, null)
    CFRelease(privateKey)
    checkNotNull(privRawRef) { "Failed to export ECDH private key" }
    val privRaw = cfDataToByteArray(privRawRef)
    CFRelease(privRawRef)

    return CryptoKeyPair(
        publicKeyBase64 = Base64.encode(P256_SPKI_HEADER + pubX963),
        privateKeyBase64 = Base64.encode(privRaw)
    )
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalEncodingApi::class)
actual suspend fun ecdhDeriveRawSecret(
    myPrivateBytes: ByteArray,
    theirPublicSpkiDer: ByteArray
): ByteArray {
    // Import private key — stored as Apple X9.63+d (97 bytes: 04 || X || Y || d)
    val privAttrs = CFDictionaryCreateMutable(
        null, 2,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr
    )!!
    CFDictionaryAddValue(privAttrs, kSecAttrKeyType, kSecAttrKeyTypeECSECPrimeRandom)
    CFDictionaryAddValue(privAttrs, kSecAttrKeyClass, kSecAttrKeyClassPrivate)
    val privDataRef = byteArrayToCFData(myPrivateBytes)
    checkNotNull(privDataRef) { "Failed to create CFData for private key" }
    val privateKey = memScoped {
        val errorRef = alloc<CFErrorRefVar>()
        SecKeyCreateWithData(privDataRef, privAttrs, errorRef.ptr)
    }
    CFRelease(privDataRef)
    CFRelease(privAttrs)
    checkNotNull(privateKey) { "Failed to import ECDH private key" }

    // Import public key — strip 26-byte SPKI header to get X9.63 point (65 bytes: 04 || X || Y)
    val pubX963 = theirPublicSpkiDer.drop(26).toByteArray()
    val pubAttrs = CFDictionaryCreateMutable(
        null, 2,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr
    )!!
    CFDictionaryAddValue(pubAttrs, kSecAttrKeyType, kSecAttrKeyTypeECSECPrimeRandom)
    CFDictionaryAddValue(pubAttrs, kSecAttrKeyClass, kSecAttrKeyClassPublic)
    val pubDataRef = byteArrayToCFData(pubX963)
    checkNotNull(pubDataRef) { "Failed to create CFData for public key" }
    val publicKey = memScoped {
        val errorRef = alloc<CFErrorRefVar>()
        SecKeyCreateWithData(pubDataRef, pubAttrs, errorRef.ptr)
    }
    CFRelease(pubDataRef)
    CFRelease(pubAttrs)
    checkNotNull(publicKey) { "Failed to import ECDH public key" }

    // ECDH key agreement — kSecKeyAlgorithmECDHKeyExchangeStandard returns raw X-coordinate
    val emptyParams = CFDictionaryCreateMutable(
        null, 0,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr
    )!!
    val sharedSecretRef = memScoped {
        val errorRef = alloc<CFErrorRefVar>()
        SecKeyCopyKeyExchangeResult(
            privateKey,
            kSecKeyAlgorithmECDHKeyExchangeStandard,
            publicKey,
            emptyParams,
            errorRef.ptr
        )
    }
    CFRelease(emptyParams)
    CFRelease(privateKey)
    CFRelease(publicKey)
    checkNotNull(sharedSecretRef) { "ECDH key exchange failed" }

    val secret = cfDataToByteArray(sharedSecretRef)
    CFRelease(sharedSecretRef)
    return secret
}

@OptIn(ExperimentalForeignApi::class)
private fun cfDataToByteArray(data: CFDataRef): ByteArray {
    val length = CFDataGetLength(data).toInt()
    val ptr = CFDataGetBytePtr(data) ?: return ByteArray(0)
    return ByteArray(length) { i -> (ptr + i)!!.pointed.value.toByte() }
}

@OptIn(ExperimentalForeignApi::class)
private fun byteArrayToCFData(bytes: ByteArray): CFDataRef? =
    CFDataCreate(null, bytes.asUByteArray().toCValues(), bytes.size.toLong())
