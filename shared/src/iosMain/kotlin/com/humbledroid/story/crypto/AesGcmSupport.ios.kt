package com.humbledroid.story.crypto

import kotlinx.cinterop.*
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault
import platform.commoncrypto.story_aes_gcm_decrypt
import platform.commoncrypto.story_aes_gcm_encrypt

private const val IV_SIZE = 12
private const val TAG_SIZE = 16

/**
 * AES-GCM-256 encryption via CommonCrypto (forward-declared in cinterop).
 * Wire format: [IV: 12] [ciphertext: N] [GCM tag: 16] — same as cryptography-kotlin on Android.
 */
@OptIn(ExperimentalForeignApi::class)
actual suspend fun aesGcmEncrypt(key: ByteArray, plaintext: ByteArray): ByteArray {
    val iv = ByteArray(IV_SIZE)
    SecRandomCopyBytes(kSecRandomDefault, IV_SIZE.convert(), iv.usePinned { it.addressOf(0) })

    val ciphertext = ByteArray(plaintext.size)
    val tag = ByteArray(TAG_SIZE)

    key.usePinned { pk ->
        iv.usePinned { pi ->
            plaintext.usePinned { pp ->
                ciphertext.usePinned { pc ->
                    tag.usePinned { pt ->
                        story_aes_gcm_encrypt(
                            pk.addressOf(0), key.size.convert(),
                            pi.addressOf(0),
                            pp.addressOf(0), plaintext.size.convert(),
                            pc.addressOf(0),
                            pt.addressOf(0)
                        )
                    }
                }
            }
        }
    }

    return iv + ciphertext + tag
}

/**
 * AES-GCM-256 decryption via CommonCrypto.
 * Input format: [IV: 12] [ciphertext: N] [GCM tag: 16]
 */
@OptIn(ExperimentalForeignApi::class)
actual suspend fun aesGcmDecrypt(key: ByteArray, ciphertextWithIvAndTag: ByteArray): ByteArray {
    require(ciphertextWithIvAndTag.size >= IV_SIZE + TAG_SIZE) {
        "Ciphertext too short: ${ciphertextWithIvAndTag.size}"
    }
    val iv = ciphertextWithIvAndTag.copyOfRange(0, IV_SIZE)
    val ciphertext = ciphertextWithIvAndTag.copyOfRange(IV_SIZE, ciphertextWithIvAndTag.size - TAG_SIZE)
    val tag = ciphertextWithIvAndTag.copyOfRange(ciphertextWithIvAndTag.size - TAG_SIZE, ciphertextWithIvAndTag.size)

    val plaintext = ByteArray(ciphertext.size)

    key.usePinned { pk ->
        iv.usePinned { pi ->
            ciphertext.usePinned { pc ->
                plaintext.usePinned { pp ->
                    tag.usePinned { pt ->
                        story_aes_gcm_decrypt(
                            pk.addressOf(0), key.size.convert(),
                            pi.addressOf(0),
                            pc.addressOf(0), ciphertext.size.convert(),
                            pp.addressOf(0),
                            pt.addressOf(0)
                        )
                    }
                }
            }
        }
    }

    return plaintext
}
