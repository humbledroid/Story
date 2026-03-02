package com.humbledroid.story.crypto

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.interpretObjCPointerOrNull
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.rawValue
import kotlinx.cinterop.toCValues
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * iOS Keychain-backed secure storage using CF-native APIs throughout.
 *
 * Critical: always pass kCFTypeDictionaryKeyCallBacks / kCFTypeDictionaryValueCallBacks
 * to CFDictionaryCreateMutable. Passing null callbacks is undefined behaviour per Apple
 * docs — the dictionary won't retain its values, causing dangling pointers and crashes.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosSecureKeyStorage : SecureKeyStorage {

    private val serviceName = "com.humbledroid.story"

    override suspend fun storeSigningPrivateKey(keyBase64: String) = store(KEY_SIGNING_PRIVATE, keyBase64)
    override suspend fun getSigningPrivateKey(): String? = retrieve(KEY_SIGNING_PRIVATE)
    override suspend fun storeExchangePrivateKey(keyBase64: String) = store(KEY_EXCHANGE_PRIVATE, keyBase64)
    override suspend fun getExchangePrivateKey(): String? = retrieve(KEY_EXCHANGE_PRIVATE)

    override suspend fun clear() {
        delete(KEY_SIGNING_PRIVATE)
        delete(KEY_EXCHANGE_PRIVATE)
    }

    private fun store(account: String, value: String) {
        val bytes = value.encodeToByteArray()
        val cfData = CFDataCreate(null, bytes.asUByteArray().toCValues(), bytes.size.toLong()) ?: return

        val updateQuery = buildQuery(account) ?: run { CFRelease(cfData); return }
        val attrs = CFDictionaryCreateMutable(
            null, 1,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )!!
        CFDictionaryAddValue(attrs, kSecValueData, cfData)
        val updateStatus = SecItemUpdate(updateQuery, attrs)
        CFRelease(attrs)
        CFRelease(updateQuery)

        if (updateStatus != errSecSuccess) {
            val addQuery = buildQuery(account, cfData) ?: run { CFRelease(cfData); return }
            SecItemAdd(addQuery, null)
            CFRelease(addQuery)
        }
        CFRelease(cfData)
    }

    private fun retrieve(account: String): String? {
        val query = buildQuery(account) ?: return null
        CFDictionaryAddValue(query, kSecMatchLimit, kSecMatchLimitOne)
        CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)

        // rawResult is a +1 retained object from SecItemCopyMatching — we must CFRelease it
        val rawResult = memScoped {
            val ref = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query, ref.ptr)
            CFRelease(query)
            if (status == errSecSuccess) ref.value else null
        } ?: return null

        // Bridge the raw CF pointer to a typed ObjC NSData reference (toll-free bridged)
        val data: NSData = interpretObjCPointerOrNull(rawResult.rawValue)
            ?: run { CFRelease(rawResult); return null }
        val decoded = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
        CFRelease(rawResult)
        return decoded
    }

    private fun delete(account: String) {
        val query = buildQuery(account) ?: return
        SecItemDelete(query)
        CFRelease(query)
    }

    /**
     * Builds a Keychain query dict. Uses kCFTypeDictionary*CallBacks so the dict
     * properly retains its keys/values — making it safe to CFRelease cfService and
     * cfAccount after adding them (the dict's retain keeps them alive).
     * Caller must CFRelease the returned dict.
     */
    private fun buildQuery(account: String, valueData: CFDataRef? = null): CFMutableDictionaryRef? {
        val cfService = CFStringCreateWithCString(null, serviceName, kCFStringEncodingUTF8)
            ?: return null
        val cfAccount = CFStringCreateWithCString(null, account, kCFStringEncodingUTF8)
            ?: run { CFRelease(cfService); return null }

        val dict = CFDictionaryCreateMutable(
            null, 5,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )!!
        CFDictionaryAddValue(dict, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(dict, kSecAttrService, cfService)
        CFDictionaryAddValue(dict, kSecAttrAccount, cfAccount)
        // dict retains cfService and cfAccount via kCFTypeDictionaryValueCallBacks
        CFRelease(cfService)
        CFRelease(cfAccount)

        if (valueData != null) CFDictionaryAddValue(dict, kSecValueData, valueData)
        return dict
    }

    companion object {
        private const val KEY_SIGNING_PRIVATE = "signing_private_key"
        private const val KEY_EXCHANGE_PRIVATE = "exchange_private_key"
    }
}

actual fun createSecureKeyStorage(): SecureKeyStorage = IosSecureKeyStorage()
