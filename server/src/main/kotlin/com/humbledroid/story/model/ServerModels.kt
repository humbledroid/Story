package com.humbledroid.story.model

import kotlinx.datetime.Instant
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.kotlin.datetime.timestamp

/** Exposed table definitions — append-only by design (no update/delete routes). */

object Boards : Table("boards") {
    val id = varchar("id", 255)
    val participant1SigningPublicKey = text("participant1_signing_public_key")
    val participant1ExchangePublicKey = text("participant1_exchange_public_key")
    val participant2SigningPublicKey = text("participant2_signing_public_key").nullable()
    val participant2ExchangePublicKey = text("participant2_exchange_public_key").nullable()
    val createdAt = timestamp("created_at")

    override val primaryKey = PrimaryKey(id)
}

object Entries : Table("entries") {
    val id = varchar("id", 255)
    val boardId = varchar("board_id", 255).references(Boards.id)
    val authorPublicKey = text("author_public_key")
    val encryptedContent = text("encrypted_content")
    val createdAt = timestamp("created_at")
    val signature = text("signature")

    override val primaryKey = PrimaryKey(id)
}
