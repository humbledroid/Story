package com.humbledroid.story.sync

import com.humbledroid.story.data.repository.EntryRepositoryImpl
import com.humbledroid.story.database.StoryDatabase
import com.humbledroid.story.domain.repository.BoardRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class SyncEngine(
    private val entryRepository: EntryRepositoryImpl,
    private val boardRepository: BoardRepository,
    private val db: StoryDatabase,
    private val httpClient: HttpClient,
    private val baseUrl: String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isPartnerOnline = MutableStateFlow(false)
    val isPartnerOnline: StateFlow<Boolean> = _isPartnerOnline.asStateFlow()

    fun start() {
        scope.launch { runPendingQueueLoop() }
        scope.launch { runRemoteSyncLoop() }
        scope.launch { runWebSocketLoop() }
    }

    private suspend fun runPendingQueueLoop() {
        while (true) {
            runCatching { entryRepository.processPendingQueue() }
            delay(QUEUE_FLUSH_INTERVAL_MS)
        }
    }

    private suspend fun runRemoteSyncLoop() {
        while (true) {
            delay(REMOTE_SYNC_INTERVAL_MS)
            val identity = runCatching { boardRepository.getIdentity() }.getOrNull() ?: continue
            val today = Clock.System.now().toLocalDateTime(TimeZone.UTC).date
            runCatching { entryRepository.syncEntries(identity.boardId, today) }
        }
    }

    private suspend fun runWebSocketLoop() {
        val wsBase = baseUrl.replace("https://", "wss://").replace("http://", "ws://")
        while (true) {
            val identity = runCatching { boardRepository.getIdentity() }.getOrNull()
            if (identity == null) {
                delay(5_000)
                continue
            }
            runCatching {
                println("SyncEngine WS: connecting to $wsBase/board/${identity.boardId}/ws")
                httpClient.webSocket("$wsBase/board/${identity.boardId}/ws") {
                    println("SyncEngine WS: connected — sending HELLO")
                    outgoing.send(Frame.Text("HELLO:${identity.signingPublicKey}"))

                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        when (frame.readText()) {
                            "NEW_ENTRY" -> {
                                println("SyncEngine WS: NEW_ENTRY — syncing")
                                val today = Clock.System.now().toLocalDateTime(TimeZone.UTC).date
                                runCatching { entryRepository.syncEntries(identity.boardId, today) }
                            }
                            "PARTNER_ONLINE" -> {
                                println("SyncEngine WS: PARTNER_ONLINE")
                                _isPartnerOnline.value = true
                            }
                            "PARTNER_OFFLINE" -> {
                                println("SyncEngine WS: PARTNER_OFFLINE")
                                _isPartnerOnline.value = false
                            }
                        }
                    }
                }
            }.onFailure { e ->
                println("SyncEngine WS: disconnected (${e.message}), reconnecting in 5s")
            }
            // Partner is implicitly offline when our own connection drops
            _isPartnerOnline.value = false
            delay(5_000)
        }
    }

    companion object {
        private const val QUEUE_FLUSH_INTERVAL_MS = 10_000L
        private const val REMOTE_SYNC_INTERVAL_MS = 30_000L
    }
}
