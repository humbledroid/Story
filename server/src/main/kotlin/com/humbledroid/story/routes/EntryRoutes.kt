package com.humbledroid.story.routes

import com.humbledroid.story.data.remote.dto.AppendEntryRequest
import com.humbledroid.story.data.remote.dto.EntryResponse
import com.humbledroid.story.plugins.BoardSessionManager
import com.humbledroid.story.plugins.ErrorResponse
import com.humbledroid.story.repository.EntryRecord
import com.humbledroid.story.repository.ServerBoardRepository
import com.humbledroid.story.repository.ServerEntryRepository
import com.humbledroid.story.security.SignatureVerifier
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun Route.entryRoutes(
    entryRepo: ServerEntryRepository,
    boardRepo: ServerBoardRepository,
    signatureVerifier: SignatureVerifier,
    sessionManager: BoardSessionManager
) {

    post("/entry/append") {
        val request = call.receive<AppendEntryRequest>()

        // 1. Validate that the board exists and is paired
        val board = boardRepo.getBoardById(request.boardId)
        if (board == null) {
            call.respond(HttpStatusCode.NotFound, ErrorResponse("NOT_FOUND", "Board not found"))
            return@post
        }
        if (board.participant2SigningPublicKey == null) {
            call.respond(HttpStatusCode.Forbidden, ErrorResponse("NOT_PAIRED", "Board has only one participant"))
            return@post
        }

        // 2. Verify author is a participant
        val validAuthors = listOf(
            board.participant1SigningPublicKey,
            board.participant2SigningPublicKey
        )
        if (request.authorPublicKey !in validAuthors) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ErrorResponse("UNAUTHORIZED", "Author is not a participant of this board")
            )
            return@post
        }

        // 3. Verify signature
        val payload = signatureVerifier.buildEntryPayload(
            id = request.id,
            boardId = request.boardId,
            encryptedContent = request.encryptedContent,
            createdAt = request.createdAt
        )
        if (!signatureVerifier.verify(request.authorPublicKey, payload, request.signature)) {
            call.respond(
                HttpStatusCode.Unauthorized,
                ErrorResponse("INVALID_SIGNATURE", "Entry signature verification failed")
            )
            return@post
        }

        // 4. Validate that entry date matches canonical server UTC date
        val entryInstant = runCatching { Instant.parse(request.createdAt) }.getOrElse {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("INVALID_DATE", "Invalid createdAt format"))
            return@post
        }
        val entryDate = entryInstant.toLocalDateTime(TimeZone.UTC).date
        val serverDate = Clock.System.now().toLocalDateTime(TimeZone.UTC).date

        // Only reject if entry date is from a PAST day (locked). Allow today.
        if (entryDate < serverDate) {
            call.respond(
                HttpStatusCode.Gone,
                ErrorResponse("DAY_LOCKED", "Entries for $entryDate are locked. Server date is $serverDate.")
            )
            return@post
        }

        // 5. Append entry (idempotent)
        val entry = entryRepo.appendEntry(
            id = request.id,
            boardId = request.boardId,
            authorPublicKey = request.authorPublicKey,
            encryptedContent = request.encryptedContent,
            createdAt = entryInstant,
            signature = request.signature
        )

        sessionManager.notifyNewEntry(request.boardId)
        call.respond(HttpStatusCode.Created, entry.toResponse())
    }

    get("/board/{boardId}/entries") {
        val boardId = call.parameters["boardId"]
            ?: return@get call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse("MISSING_PARAM", "boardId is required")
            )
        val dateStr = call.request.queryParameters["date"]
            ?: return@get call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse("MISSING_PARAM", "date query parameter is required (YYYY-MM-DD)")
            )

        val date = runCatching { LocalDate.parse(dateStr) }.getOrElse {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("INVALID_DATE", "Date must be YYYY-MM-DD"))
            return@get
        }

        // Verify board exists
        boardRepo.getBoardById(boardId)
            ?: return@get call.respond(HttpStatusCode.NotFound, ErrorResponse("NOT_FOUND", "Board not found"))

        val entries = entryRepo.getEntriesForDate(boardId, date)
        call.respond(entries.map { it.toResponse() })
    }
}

private fun EntryRecord.toResponse() = EntryResponse(
    id = id,
    boardId = boardId,
    authorPublicKey = authorPublicKey,
    encryptedContent = encryptedContent,
    createdAt = createdAt.toString(),
    signature = signature
)
