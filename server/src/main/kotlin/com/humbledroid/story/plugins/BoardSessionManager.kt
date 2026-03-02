package com.humbledroid.story.plugins

import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.websocket.Frame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

private data class SessionEntry(
    val publicKey: String,
    val session: DefaultWebSocketServerSession
)

class BoardSessionManager {

    private val sessions = ConcurrentHashMap<String, CopyOnWriteArraySet<SessionEntry>>()
    private val scope = CoroutineScope(Dispatchers.IO)

    suspend fun add(boardId: String, publicKey: String, session: DefaultWebSocketServerSession) {
        val board = sessions.getOrPut(boardId) { CopyOnWriteArraySet() }
        board.add(SessionEntry(publicKey, session))

        val others = board.filter { it.publicKey != publicKey }

        // Tell the arriving user their partner is already online
        if (others.isNotEmpty()) {
            runCatching { session.send(Frame.Text("PARTNER_ONLINE")) }
        }
        // Tell everyone else this user just came online
        others.forEach { runCatching { it.session.send(Frame.Text("PARTNER_ONLINE")) } }

        println("WS add: boardId=$boardId key=${publicKey.take(8)}… total=${board.size}")
    }

    suspend fun remove(boardId: String, publicKey: String) {
        val board = sessions[boardId] ?: return
        board.removeIf { it.publicKey == publicKey }

        // Tell remaining session(s) their partner went offline
        board.forEach { runCatching { it.session.send(Frame.Text("PARTNER_OFFLINE")) } }

        println("WS remove: boardId=$boardId key=${publicKey.take(8)}… total=${board.size}")
    }

    fun notifyNewEntry(boardId: String) {
        scope.launch {
            sessions[boardId]?.forEach { entry ->
                runCatching { entry.session.send(Frame.Text("NEW_ENTRY")) }
            }
            println("WS notify: boardId=$boardId sessions=${sessions[boardId]?.size ?: 0}")
        }
    }
}
