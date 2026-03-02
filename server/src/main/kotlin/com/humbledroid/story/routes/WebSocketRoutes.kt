package com.humbledroid.story.routes

import com.humbledroid.story.plugins.BoardSessionManager
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText

fun Route.webSocketRoutes(sessionManager: BoardSessionManager) {

    webSocket("/board/{boardId}/ws") {
        val boardId = call.parameters["boardId"] ?: run { close(); return@webSocket }
        var publicKey: String? = null

        try {
            for (frame in incoming) {
                if (frame !is Frame.Text) continue
                val text = frame.readText()

                // First message must be HELLO:<publicKey> to register presence
                if (text.startsWith("HELLO:") && publicKey == null) {
                    publicKey = text.removePrefix("HELLO:")
                    sessionManager.add(boardId, publicKey!!, this)
                }
                // All other client frames are ignored (server is push-only for entries)
            }
        } catch (_: Exception) {
            // connection closed by client
        } finally {
            publicKey?.let { sessionManager.remove(boardId, it) }
        }
    }
}
