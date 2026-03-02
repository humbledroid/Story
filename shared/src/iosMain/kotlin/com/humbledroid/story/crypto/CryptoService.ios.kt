package com.humbledroid.story.crypto

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.providers.apple.Apple

actual fun cryptographyProvider(): CryptographyProvider = CryptographyProvider.Apple
