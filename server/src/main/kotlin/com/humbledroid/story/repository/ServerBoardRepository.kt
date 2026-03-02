package com.humbledroid.story.repository

import com.humbledroid.story.model.Boards
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

data class BoardRecord(
    val id: String,
    val participant1SigningPublicKey: String,
    val participant1ExchangePublicKey: String,
    val participant2SigningPublicKey: String?,
    val participant2ExchangePublicKey: String?,
    val createdAt: Instant
)

class ServerBoardRepository {

    fun createBoard(
        boardId: String,
        participant1SigningPublicKey: String,
        participant1ExchangePublicKey: String
    ): BoardRecord = transaction {
        val existing = Boards.selectAll().where { Boards.id eq boardId }.singleOrNull()
        if (existing != null) error("Board already exists: $boardId")

        val now = Clock.System.now()
        Boards.insert {
            it[id] = boardId
            it[this.participant1SigningPublicKey] = participant1SigningPublicKey
            it[this.participant1ExchangePublicKey] = participant1ExchangePublicKey
            it[participant2SigningPublicKey] = null
            it[participant2ExchangePublicKey] = null
            it[createdAt] = now
        }
        BoardRecord(
            id = boardId,
            participant1SigningPublicKey = participant1SigningPublicKey,
            participant1ExchangePublicKey = participant1ExchangePublicKey,
            participant2SigningPublicKey = null,
            participant2ExchangePublicKey = null,
            createdAt = now
        )
    }

    fun joinBoard(
        boardId: String,
        participant2SigningPublicKey: String,
        participant2ExchangePublicKey: String
    ): BoardRecord = transaction {
        val existing = Boards.selectAll().where { Boards.id eq boardId }.singleOrNull()
            ?: error("Board not found: $boardId")

        if (existing[Boards.participant2SigningPublicKey] != null) {
            error("Board is already full. Cannot join.")
        }

        Boards.update({ Boards.id eq boardId }) {
            it[this.participant2SigningPublicKey] = participant2SigningPublicKey
            it[this.participant2ExchangePublicKey] = participant2ExchangePublicKey
        }

        BoardRecord(
            id = existing[Boards.id],
            participant1SigningPublicKey = existing[Boards.participant1SigningPublicKey],
            participant1ExchangePublicKey = existing[Boards.participant1ExchangePublicKey],
            participant2SigningPublicKey = participant2SigningPublicKey,
            participant2ExchangePublicKey = participant2ExchangePublicKey,
            createdAt = existing[Boards.createdAt]
        )
    }

    fun getBoardById(boardId: String): BoardRecord? = transaction {
        Boards.selectAll().where { Boards.id eq boardId }.singleOrNull()?.toRecord()
    }

    fun getParticipantSigningKeys(boardId: String): List<String> = transaction {
        val row = Boards.selectAll().where { Boards.id eq boardId }.singleOrNull()
            ?: return@transaction emptyList()
        listOfNotNull(
            row[Boards.participant1SigningPublicKey],
            row[Boards.participant2SigningPublicKey]
        )
    }

    private fun ResultRow.toRecord() = BoardRecord(
        id = this[Boards.id],
        participant1SigningPublicKey = this[Boards.participant1SigningPublicKey],
        participant1ExchangePublicKey = this[Boards.participant1ExchangePublicKey],
        participant2SigningPublicKey = this[Boards.participant2SigningPublicKey],
        participant2ExchangePublicKey = this[Boards.participant2ExchangePublicKey],
        createdAt = this[Boards.createdAt]
    )
}
