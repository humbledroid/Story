package com.humbledroid.story.routes

import com.humbledroid.story.data.remote.dto.BoardResponse
import com.humbledroid.story.data.remote.dto.CreateBoardRequest
import com.humbledroid.story.data.remote.dto.JoinBoardRequest
import com.humbledroid.story.plugins.ErrorResponse
import com.humbledroid.story.repository.BoardRecord
import com.humbledroid.story.repository.ServerBoardRepository
import com.humbledroid.story.security.SignatureVerifier
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

fun Route.boardRoutes(boardRepo: ServerBoardRepository) {

    post("/board/create") {
        val request = call.receive<CreateBoardRequest>()

        if (request.boardId.isBlank()) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("INVALID", "boardId is required"))
            return@post
        }

        val board = boardRepo.createBoard(
            boardId = request.boardId,
            participant1SigningPublicKey = request.participant1SigningPublicKey,
            participant1ExchangePublicKey = request.participant1ExchangePublicKey
        )
        call.respond(HttpStatusCode.Created, board.toResponse())
    }

    post("/board/join") {
        val request = call.receive<JoinBoardRequest>()
        println("SERVER /board/join: boardId=${request.boardId}")
        val verifier = SignatureVerifier()

        val signatureValid = verifier.verify(
            publicKeyBase64 = request.participant2SigningPublicKey,
            data = request.boardId.toByteArray(Charsets.UTF_8),
            signatureBase64 = request.signature
        )
        println("SERVER /board/join: signatureValid=$signatureValid")
        if (!signatureValid) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ErrorResponse("INVALID_SIGNATURE", "Join signature verification failed")
            )
            return@post
        }

        try {
            val board = boardRepo.joinBoard(
                boardId = request.boardId,
                participant2SigningPublicKey = request.participant2SigningPublicKey,
                participant2ExchangePublicKey = request.participant2ExchangePublicKey
            )
            println("SERVER /board/join: success, responding OK")
            call.respond(HttpStatusCode.OK, board.toResponse())
        } catch (e: Exception) {
            println("SERVER /board/join: error: ${e.message}")
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("ERROR", e.message ?: "Unknown error"))
        }
    }

    get("/board/{boardId}") {
        val boardId = call.parameters["boardId"]
            ?: return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse("MISSING_PARAM", "boardId missing"))
        val board = boardRepo.getBoardById(boardId)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("NOT_FOUND", "Board not found"))
        call.respond(board.toResponse())
    }
}

private fun BoardRecord.toResponse() = BoardResponse(
    id = id,
    participant1SigningPublicKey = participant1SigningPublicKey,
    participant1ExchangePublicKey = participant1ExchangePublicKey,
    participant2SigningPublicKey = participant2SigningPublicKey,
    participant2ExchangePublicKey = participant2ExchangePublicKey,
    createdAt = createdAt.toString()
)
