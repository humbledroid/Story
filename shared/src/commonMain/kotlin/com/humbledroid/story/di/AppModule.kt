package com.humbledroid.story.di

import com.humbledroid.story.crypto.CryptoOperations
import com.humbledroid.story.crypto.SecureKeyStorage
import com.humbledroid.story.data.local.DatabaseDriverFactory
import com.humbledroid.story.data.local.createDatabase
import com.humbledroid.story.data.remote.StoryApiService
import com.humbledroid.story.data.repository.BoardRepositoryImpl
import com.humbledroid.story.data.repository.EntryRepositoryImpl
import com.humbledroid.story.domain.repository.BoardRepository
import com.humbledroid.story.domain.repository.EntryRepository
import com.humbledroid.story.presentation.board.BoardViewModel
import com.humbledroid.story.presentation.onboarding.OnboardingViewModel
import com.humbledroid.story.presentation.timeline.TimelineViewModel
import com.humbledroid.story.sync.SyncEngine
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

// Base URL can be overridden by platform modules
const val STORY_SERVER_BASE_URL = "http://192.168.29.65:8080"  // Mac LAN IP (physical device)

fun sharedModule(baseUrl: String = STORY_SERVER_BASE_URL) = module {

    single {
        HttpClient {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                })
            }
            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) = println("KTOR: $message")
                }
                level = LogLevel.ALL
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 10_000
            }
            install(WebSockets)
        }
    }

    single { StoryApiService(get(), baseUrl) }

    single { CryptoOperations() }

    // StoryDatabase — requires DatabaseDriverFactory to be provided by the platform module
    single { createDatabase(get<DatabaseDriverFactory>()) }

    single<BoardRepository> {
        BoardRepositoryImpl(
            db = get(),
            api = get(),
            crypto = get(),
            secureStorage = get<SecureKeyStorage>()
        )
    }

    single<EntryRepository> {
        EntryRepositoryImpl(
            db = get(),
            api = get(),
            crypto = get(),
            boardRepository = get()
        )
    }

    // Expose concrete type for SyncEngine and BoardScreen
    single {
        EntryRepositoryImpl(
            db = get(),
            api = get(),
            crypto = get(),
            boardRepository = get()
        )
    }

    single {
        SyncEngine(
            entryRepository = get<EntryRepositoryImpl>(),
            boardRepository = get(),
            db = get(),
            httpClient = get(),
            baseUrl = baseUrl
        )
    }

    factoryOf(::OnboardingViewModel)
    factoryOf(::BoardViewModel)
    factoryOf(::TimelineViewModel)
}
