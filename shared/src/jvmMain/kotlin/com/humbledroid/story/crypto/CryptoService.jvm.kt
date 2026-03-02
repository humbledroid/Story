package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.providers.jdk.JDK

actual fun cryptographyProvider(): CryptographyProvider = CryptographyProvider.JDK
