package com.humbledroid.story.repository

import com.humbledroid.story.model.Entries
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

data class EntryRecord(
    val id: String,
    val boardId: String,
    val authorPublicKey: String,
    val encryptedContent: String,
    val createdAt: Instant,
    val signature: String
)

class ServerEntryRepository {

    fun appendEntry(
        id: String,
        boardId: String,
        authorPublicKey: String,
        encryptedContent: String,
        createdAt: Instant,
        signature: String
    ): EntryRecord = transaction {
        val existing = Entries.selectAll().where { Entries.id eq id }.singleOrNull()
        if (existing != null) return@transaction existing.toRecord()

        Entries.insert {
            it[Entries.id] = id
            it[Entries.boardId] = boardId
            it[Entries.authorPublicKey] = authorPublicKey
            it[Entries.encryptedContent] = encryptedContent
            it[Entries.createdAt] = createdAt
            it[Entries.signature] = signature
        }

        EntryRecord(id, boardId, authorPublicKey, encryptedContent, createdAt, signature)
    }

    fun getEntriesForDate(boardId: String, date: LocalDate): List<EntryRecord> = transaction {
        val startOfDay = date.atStartOfDayIn(TimeZone.UTC)
        val endOfDay = date.plusDays(1).atStartOfDayIn(TimeZone.UTC)

        Entries.selectAll().where {
            (Entries.boardId eq boardId) and
            (Entries.createdAt greaterEq startOfDay) and
            (Entries.createdAt less endOfDay)
        }.orderBy(Entries.createdAt).map { it.toRecord() }
    }

    fun entryExistsOnDate(boardId: String, date: LocalDate): Boolean = transaction {
        val startOfDay = date.atStartOfDayIn(TimeZone.UTC)
        val endOfDay = date.plusDays(1).atStartOfDayIn(TimeZone.UTC)
        !Entries.selectAll().where {
            (Entries.boardId eq boardId) and
            (Entries.createdAt greaterEq startOfDay) and
            (Entries.createdAt less endOfDay)
        }.empty()
    }

    private fun ResultRow.toRecord() = EntryRecord(
        id = this[Entries.id],
        boardId = this[Entries.boardId],
        authorPublicKey = this[Entries.authorPublicKey],
        encryptedContent = this[Entries.encryptedContent],
        createdAt = this[Entries.createdAt],
        signature = this[Entries.signature]
    )
}

private fun LocalDate.plusDays(days: Int): LocalDate {
    val epochDay = this.toEpochDays() + days
    return LocalDate.fromEpochDays(epochDay)
}

private fun LocalDate.atStartOfDayIn(tz: TimeZone): Instant {
    return LocalDateTime(this, LocalTime(0, 0, 0)).toInstant(tz)
}
