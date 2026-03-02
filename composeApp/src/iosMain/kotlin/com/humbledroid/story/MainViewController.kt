package com.humbledroid.story

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import com.humbledroid.story.crypto.IosSecureKeyStorage
import com.humbledroid.story.crypto.SecureKeyStorage
import com.humbledroid.story.data.local.DatabaseDriverFactory
import com.humbledroid.story.di.sharedModule
import com.humbledroid.story.domain.repository.BoardRepository
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.dsl.bind
import org.koin.dsl.module

private var koin: Koin? = null

fun MainViewController() = ComposeUIViewController {
    // Koin init — guard against re-init on recomposition
    if (koin == null) {
        koin = startKoin {
            modules(
                sharedModule(),
                module {
                    single { DatabaseDriverFactory() }
                    single { IosSecureKeyStorage() } bind SecureKeyStorage::class
                }
            )
        }.koin
    }

    // Use koin.get() inside remember{} so we can catch and print the full
    // exception chain — Compose's error handler swallows "Caused by:" lines.
    val boardRepository: BoardRepository? = remember {
        runCatching {
            koin!!.get<BoardRepository>()
        }.onFailure { e ->
            println("=== STORY KOIN ERROR: could not create BoardRepository ===")
            var t: Throwable? = e
            var depth = 0
            while (t != null && depth < 10) {
                println("  [$depth] ${t::class.simpleName}: ${t.message}")
                t = t.cause
                depth++
            }
            println("=== END STORY KOIN ERROR ===")
        }.getOrNull()
    }

    var hasIdentity by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(boardRepository) {
        if (boardRepository != null) {
            hasIdentity = boardRepository.getIdentity() != null
        }
    }

    App(
        hasIdentity = hasIdentity,
        qrScannerContent = { onResult, scanKey ->
            IosQrScannerView(onResult = onResult, scanKey = scanKey)
        }
    )
}
