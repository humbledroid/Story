#pragma once
#include <stddef.h>

/* AES-GCM-256 wrappers exposed to Kotlin/Native.
   key   : 32 bytes
   iv    : 12 bytes (nonce)
   tag   : 16 bytes (GCM authentication tag, output for encrypt / input for decrypt)
   Returns 0 on success. */

int story_aes_gcm_encrypt(
    const void *key,   size_t keyLen,
    const void *iv,
    const void *plaintext,  size_t plaintextLen,
    void       *ciphertext,
    void       *tag
);

int story_aes_gcm_decrypt(
    const void *key,   size_t keyLen,
    const void *iv,
    const void *ciphertext, size_t ciphertextLen,
    void       *plaintext,
    const void *tag
);
