package com.humbledroid.story.plugins

import com.humbledroid.story.repository.ServerBoardRepository
import com.humbledroid.story.repository.ServerEntryRepository
import com.humbledroid.story.routes.boardRoutes
import com.humbledroid.story.routes.entryRoutes
import com.humbledroid.story.routes.webSocketRoutes
import com.humbledroid.story.security.SignatureVerifier
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val error: String, val message: String)

fun Application.configureRouting() {
    install(CORS) {
        anyHost()
    }

    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse("BAD_REQUEST", cause.message ?: "Invalid request")
            )
        }
        exception<IllegalStateException> { call, cause ->
            call.respond(
                HttpStatusCode.Conflict,
                ErrorResponse("CONFLICT", cause.message ?: "State conflict")
            )
        }
        exception<Throwable> { call, cause ->
            call.respond(
                HttpStatusCode.InternalServerError,
                ErrorResponse("INTERNAL_ERROR", cause.message ?: "Unexpected error")
            )
        }
    }

    val boardRepo = ServerBoardRepository()
    val entryRepo = ServerEntryRepository()
    val signatureVerifier = SignatureVerifier()
    val sessionManager = BoardSessionManager()

    routing {
        boardRoutes(boardRepo)
        entryRoutes(entryRepo, boardRepo, signatureVerifier, sessionManager)
        webSocketRoutes(sessionManager)
    }
}
